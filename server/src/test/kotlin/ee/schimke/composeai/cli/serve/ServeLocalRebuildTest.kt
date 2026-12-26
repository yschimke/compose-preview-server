package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.TestCompartment
import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantScope
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.StreamCodec
import ee.schimke.composeai.daemon.protocol.StreamFrameParams
import ee.schimke.composeai.previewdata.PreviewInfo
import ee.schimke.composeai.previewdata.PreviewManifest
import ee.schimke.composeai.previewdata.PreviewModule
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Rebuild after an edit, for a local project session: compile through the build host, then either
 * reload the classes in the running daemon or, when the daemon cannot pick the change up, restart
 * it. The compile is a fake; the module's `build/compose-previews/` is real files.
 */
val ServeLocalRebuildTest by
  testSuite(compartment = { TestCompartment.Sequential }) {
    testFixture {
      object {
        val projectDir: File =
          Files.createTempDirectory("local-rebuild").toFile().also { it.deleteOnExit() }

        val output = File(projectDir, "build/compose-previews").apply { mkdirs() }

        val module = PreviewModule("app", projectDir)

        /**
         * A live host that records reloads and closes; [reloads] false models a host that cannot.
         */
        inner class FakeHost(
          override val previews: List<ServePreview>,
          private val reloads: Boolean = true,
        ) : ServeHost {
          val sourcesChanges = CopyOnWriteArrayList<List<String>>()
          val closed = AtomicBoolean(false)
          override val label = "app"

          override fun sourcesChanged(paths: List<String>): Boolean {
            sourcesChanges += paths
            return reloads
          }

          override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
            RenderOutcome.Ok(byteArrayOf(1))

          override fun subscribeStream(
            previewId: String,
            overrides: PreviewOverrides,
            codec: StreamCodec?,
            maxFps: Int?,
            onUnavailable: ((String) -> Unit)?,
            onFrame: (StreamFrameParams) -> Unit,
          ): StreamHandle? = null

          override fun activeStreamCount(): Int = 0

          override fun close() {
            closed.set(true)
          }
        }

        val opened = CopyOnWriteArrayList<ServeSessionState>()

        val registry =
          ServeSessionRegistry(
            open = { state ->
              opened += state
              FakeHost(state.previews)
            },
          )

        fun writeOutput(
          descriptor: String = "{\"classpath\":[\"a.jar\"]}",
          previews: List<String>,
        ) {
          File(output, "daemon-launch.json").writeText(descriptor)
          File(output, "previews.json")
            .writeText(
              Json.encodeToString(
                PreviewManifest.serializer(),
                PreviewManifest(
                  module = "app",
                  variant = "",
                  previews =
                    previews.map { PreviewInfo(id = it, functionName = it, className = "Kt") },
                ),
              ),
            )
        }

        fun register(
          previews: List<String>,
          host: FakeHost = FakeHost(previews.map { ServePreview(it, it) }),
        ): FakeHost {
          writeOutput(previews = previews)
          registry.register(
            "app",
            ServeSessionState(
              descriptor = File(output, "daemon-launch.json"),
              workspaceRoot = projectDir,
              workspaceName = "app",
              previews = previews.map { ServePreview(it, it) },
              label = "app",
            ),
            host = host,
          )
          return host
        }

        fun rebuild(compile: (PreviewModule) -> Boolean) =
          ServeLocalRebuild(
            registry = registry,
            modules = mapOf("app" to module),
            compile = compile,
            previewsOf = { _, manifest -> manifest.previews.map { ServePreview(it.id, it.id) } },
          )

        fun tearDown() {
          registry.close()
        }

        /**
         * A watch-face session whose module descriptor names [res] as a resource directory, with
         * fake DWF sidecars so [ServeBundleDaemon.dwfModuleDescriptor] can build its launch.
         */
        fun registerWatchFaces(res: File, previewIds: List<String>): FakeHost {
          val sidecars =
            Files.createTempDirectory("dwf-sidecars").toFile().also { it.deleteOnExit() }
          for (name in listOf("lib-rcjvm", "lib-daemon-desktop")) {
            File(sidecars, "$name/$name.jar").apply { parentFile.mkdirs() }.writeText("")
          }
          System.setProperty("composeai.cli.libRcjvmDir", File(sidecars, "lib-rcjvm").path)
          System.setProperty(
            "composeai.cli.libDaemonDesktopDir",
            File(sidecars, "lib-daemon-desktop").path,
          )
          val previewsJson = File(output, "previews.json")
          File(output, "daemon-launch.json")
            .writeText(
              """
        {"schemaVersion":2,"modulePath":":app","variant":"debug","enabled":true,
         "mainClass":"ee.schimke.composeai.daemon.DaemonMain","classpath":["a.jar"],"jvmArgs":[],
         "systemProperties":{"composeai.daemon.previewsJsonPath":"${previewsJson.path}"},
         "workingDirectory":"${projectDir.path}","manifestPath":"${previewsJson.path}",
         "sourceWatch":{"sourceDirs":[],"resourceDirs":["${res.path}"],"buildFiles":[]}}
        """
                .trimIndent(),
            )
          previewsJson.writeText(
            """{"module":"app","variant":"debug","previews":[""" +
              previewIds.joinToString(",") { id ->
                """{"id":"$id","functionName":"$id","className":"",""" +
                  """"params":{"name":"$id","dwfAssetPath":"raw/$id.xml"},"captures":[]}"""
              } +
              "]}",
          )
          val previews = previewIds.map { ServePreview(it, it, dwfAssetPath = "raw/$it.xml") }
          val host = FakeHost(previews)
          registry.register(
            "app",
            ServeSessionState(
              descriptor = File(output, "daemon-launch.json"),
              workspaceRoot = projectDir,
              workspaceName = "app",
              previews = previews,
              label = "app",
            ),
            host = host,
          )
          return host
        }
      }
    }
      .closeWith { tearDown() }
      .asContextForEach {
        test("an edit that compiles reloads the classes in the running daemon") {
          val host = register(listOf("Red"))

          val result = rebuild { true }.rebuild("app")

          assertIs<LocalRebuildResult.Reloaded>(result)
          assertEquals(listOf(emptyList<String>()), host.sourcesChanges)
          assertSame(host, registry.peekHost("app"), "the daemon keeps running")
          assertFalse(host.closed.get())
        }

        test("a changed classpath restarts the daemon from the new descriptor") {
          val host = register(listOf("Red"))

          val result = rebuild {
            File(output, "daemon-launch.json").writeText("{\"classpath\":[\"a.jar\",\"b.jar\"]}")
            true
          }
            .rebuild("app")

          val restarted = assertIs<LocalRebuildResult.Restarted>(result)
          assertTrue(restarted.reason.contains("classpath"), restarted.reason)
          assertTrue(host.sourcesChanges.isEmpty(), "a swap cannot pick up a new classpath")
          assertTrue(host.closed.get(), "the old daemon is closed")
          assertNull(registry.peekHost("app"))
          assertNotNull(
            registry.acquire("app"),
            "the next request starts a daemon from the descriptor",
          )
        }

        test("an added preview restarts the session with the new preview set") {
          val host = register(listOf("Red"))

          val result = rebuild {
            writeOutput(previews = listOf("Red", "Blue"))
            true
          }
            .rebuild("app")

          val restarted = assertIs<LocalRebuildResult.Restarted>(result)
          assertTrue(restarted.reason.contains("preview set"), restarted.reason)
          assertTrue(host.closed.get())
          assertEquals(listOf("Red", "Blue"), registry.peekState("app")!!.previews.map { it.id })
        }

        test("a failed build keeps the last good classes") {
          val host = register(listOf("Red"))

          val result = rebuild { false }.rebuild("app")

          val failed = assertIs<LocalRebuildResult.Failed>(result)
          assertTrue(failed.reason.contains("composePreviewCompile"), failed.reason)
          assertTrue(host.sourcesChanges.isEmpty())
          assertFalse(host.closed.get())
          assertSame(host, registry.peekHost("app"))
        }

        test("a host that cannot reload in place is restarted instead") {
          val host =
            register(listOf("Red"), FakeHost(listOf(ServePreview("Red", "Red")), reloads = false))

          val result = rebuild { true }.rebuild("app")

          assertIs<LocalRebuildResult.Restarted>(result)
          assertTrue(host.closed.get())
        }

        test("only local sessions rebuild, one at a time") {
          register(listOf("Red"))
          val compiling = CountDownLatch(1)
          val release = CountDownLatch(1)
          val local = rebuild {
            compiling.countDown()
            release.await(10, TimeUnit.SECONDS)
          }
          assertEquals(LocalRebuildResult.NotFound, local.rebuild("compose-m3"))
          assertFalse(local.canRebuild("compose-m3"))

          val executor = Executors.newSingleThreadExecutor()
          try {
            val first = executor.submit<LocalRebuildResult> { local.rebuild("app") }
            assertTrue(compiling.await(10, TimeUnit.SECONDS))
            assertEquals(LocalRebuildResult.Busy, local.rebuild("app"))
            release.countDown()
            assertIs<LocalRebuildResult.Reloaded>(first.get(10, TimeUnit.SECONDS))
          } finally {
            executor.shutdownNow()
          }
        }

        test("a changed label or theme on the same preview restarts with the new metadata") {
          val host = register(listOf("Red"))

          val result = rebuild {
            true
          }
            .let {
              ServeLocalRebuild(
                registry = registry,
                modules = mapOf("app" to module),
                compile = { true },
                previewsOf = { _, manifest ->
                  manifest.previews.map { ServePreview(it.id, "${it.id} (renamed)") }
                },
              )
            }
            .rebuild("app")

          val restarted = assertIs<LocalRebuildResult.Restarted>(result)
          assertTrue(restarted.reason.contains("metadata"), restarted.reason)
          assertTrue(host.closed.get())
          assertEquals("Red (renamed)", registry.peekState("app")!!.previews.single().label)
        }

        test("removing the last preview is a change, not an unreadable manifest") {
          val host = register(listOf("Red"))

          val result = rebuild {
            writeOutput(previews = emptyList())
            true
          }
            .rebuild("app")

          assertIs<LocalRebuildResult.Restarted>(result)
          assertTrue(host.closed.get())
          assertEquals(emptyList(), registry.peekState("app")!!.previews)
        }

        test("an unreadable manifest keeps the previews the session has") {
          val host = register(listOf("Red"))

          val result = rebuild {
            File(output, "previews.json").writeText("{ not json")
            true
          }
            .rebuild("app")

          assertIs<LocalRebuildResult.Reloaded>(result)
          assertEquals(listOf("Red"), registry.peekState("app")!!.previews.map { it.id })
          assertFalse(host.closed.get())
        }

        test("rebuilds of different modules never run together on the shared build host") {
          register(listOf("Red"))
          val compiling = CountDownLatch(1)
          val release = CountDownLatch(1)
          val other = PreviewModule("lib", Files.createTempDirectory("other").toFile())
          val local =
            ServeLocalRebuild(
              registry = registry,
              modules = mapOf("app" to module, "lib" to other),
              compile = {
                compiling.countDown()
                release.await(10, TimeUnit.SECONDS)
              },
              previewsOf = { _, manifest -> manifest.previews.map { ServePreview(it.id, it.id) } },
            )
          val executor = Executors.newSingleThreadExecutor()
          try {
            val first = executor.submit<LocalRebuildResult> { local.rebuild("app") }
            assertTrue(compiling.await(10, TimeUnit.SECONDS))
            assertEquals(LocalRebuildResult.Busy, local.rebuild("lib"))
            release.countDown()
            assertIs<LocalRebuildResult.Reloaded>(first.get(10, TimeUnit.SECONDS))
          } finally {
            executor.shutdownNow()
          }
        }

        test("building needs playground authority, not just the right to browse") {
          register(listOf("Red"))
          val grants =
            ServeAgentGrantStore(maxScope = AgentGrantScope.PLAYGROUND, maxGrantTtlSeconds = 3600)
          fun grant(scope: AgentGrantScope): String {
            val request = grants.openRequest("rebuild test", "127.0.0.1", scope, 600)!!
            return grants.approve(request.id, "operator", scope, 600)!!.token
          }
          val compiles = java.util.concurrent.atomic.AtomicInteger(0)
          fun serve(isPublic: Boolean) =
            ServeHttpServer(
                host = "127.0.0.1",
                requestedPort = 0,
                token = operatorToken,
                sessions = registry,
                defaultSessionId = "app",
                isPublic = isPublic,
                agentGrants = grants,
                machineAuthorization =
                  ServeMachineAuthorization(operatorToken, githubAuth = null, agentGrants = grants),
                localRebuild =
                  rebuild {
                    compiles.incrementAndGet()
                    true
                  },
              )
              .also { it.start() }
          val client = OkHttpClient()
          fun post(server: ServeHttpServer, token: String?): Int =
            client
              .newCall(
                Request.Builder()
                  .url("http://127.0.0.1:${server.port}/app/rebuild")
                  .apply { token?.let { header(ServeHttpServer.TOKEN_HEADER, it) } }
                  .post("".toRequestBody("application/json".toMediaType()))
                  .build(),
              )
              .execute()
              .use { it.code }

          val private = serve(isPublic = false)
          try {
            assertEquals(
              403,
              post(private, grant(AgentGrantScope.PREVIEW)),
              "a preview grant cannot build",
            )
            assertEquals(200, post(private, grant(AgentGrantScope.PLAYGROUND)))
            assertEquals(200, post(private, operatorToken))
          } finally {
            private.stop()
          }
          val public = serve(isPublic = true)
          try {
            assertEquals(403, post(public, null), "seeing a public page is not authority to build")
            assertEquals(200, post(public, operatorToken))
          } finally {
            public.stop()
          }
          assertEquals(3, compiles.get(), "only the authorised requests reached the build host")
        }

        test("the reload state moves on every rebuild and its generation on every one that shows") {
          register(listOf("Red"))
          val compiles = AtomicBoolean(true)
          val rebuild = rebuild { compiles.get() }
          assertEquals(LocalReloadState(), rebuild.reloadState("app"))
          assertNull(rebuild.reloadState("compose-m3"))

          rebuild.rebuild("app")
          assertEquals(
            LocalReloadState(version = 2, generation = 1, status = "reloaded"),
            rebuild.reloadState("app"),
          )

          compiles.set(false)
          rebuild.rebuild("app")
          val failed = assertNotNull(rebuild.reloadState("app"))
          assertEquals(4, failed.version)
          assertEquals(1, failed.generation, "a failed build shows nothing new")
          assertEquals("failed", failed.status)
          assertTrue(
            failed.reason.orEmpty().contains("composePreviewCompile failed"),
            failed.reason,
          )
        }

        test("a page waiting on the reload state hears the build start and finish") {
          runBlocking {
            register(listOf("Red"))
            val release = CountDownLatch(1)
            val rebuild = rebuild { release.await(10, TimeUnit.SECONDS) }
            val idle = rebuild.awaitReloadState("app", afterVersion = 0, timeoutMillis = 50)
            assertEquals(0, idle?.version, "nothing new times out with the current state")

            val waiting = async {
              rebuild.awaitReloadState("app", afterVersion = 0, timeoutMillis = 10_000)
            }
            val pool = Executors.newSingleThreadExecutor()
            try {
              val done = pool.submit<LocalRebuildResult> { rebuild.rebuild("app") }
              val started = assertNotNull(waiting.await())
              assertTrue(started.building, "$started")
              release.countDown()
              done.get(10, TimeUnit.SECONDS)
              val finished =
                assertNotNull(
                  rebuild.awaitReloadState("app", started.version, timeoutMillis = 10_000),
                )
              assertFalse(finished.building)
              assertEquals(1, finished.generation)
            } finally {
              pool.shutdownNow()
            }
          }
        }

        test("the rebuild route reports each outcome and the page offers the button") {
          val host = register(listOf("Red"))
          val compiles = AtomicBoolean(true)
          val server =
            ServeHttpServer(
                host = "127.0.0.1",
                requestedPort = 0,
                token = operatorToken,
                sessions = registry,
                defaultSessionId = "app",
                isPublic = false,
                localRebuild = rebuild { compiles.get() },
              )
              .also { it.start() }
          val client = OkHttpClient()
          fun call(path: String, post: Boolean): Pair<Int, String> {
            val request =
              Request.Builder()
                .url("http://127.0.0.1:${server.port}$path")
                .header(ServeHttpServer.TOKEN_HEADER, operatorToken)
                .apply { if (post) post("".toRequestBody("application/json".toMediaType())) }
                .build()
            return client.newCall(request).execute().use { it.code to it.body.string() }
          }
          try {
            val reloaded = call("/app/rebuild", post = true)
            assertEquals(200, reloaded.first, reloaded.second)
            assertTrue(reloaded.second.contains("\"status\":\"reloaded\""), reloaded.second)
            assertEquals(1, host.sourcesChanges.size)

            compiles.set(false)
            val failed = call("/rebuild?session=app", post = true)
            assertEquals(422, failed.first, failed.second)
            assertTrue(failed.second.contains("\"status\":\"failed\""), failed.second)

            assertEquals(404, call("/compose-m3/rebuild", post = true).first)

            val page = call("/app/", post = false)
            assertEquals(200, page.first)
            assertTrue(
              page.second.contains("data-rebuild-url=\"/app/rebuild"),
              page.second.take(3000),
            )
            assertTrue(
              page.second.contains("data-reload-url=\"/app/reload"),
              page.second.take(3000),
            )

            val viewer = call("/app/p/Red", post = false)
            assertEquals(200, viewer.first, viewer.second.take(3000))
            assertTrue(
              viewer.second.contains("data-reload-url=\"/app/reload"),
              "the viewer follows too",
            )

            val state = call("/app/reload?after=-1", post = false)
            assertEquals(200, state.first, state.second)
            assertTrue(state.second.contains("\"generation\":1"), state.second)
            assertTrue(state.second.contains("\"status\":\"failed\""), state.second)
            assertEquals(404, call("/compose-m3/reload", post = false).first)
          } finally {
            server.stop()
          }
        }

        test("a watch face resource edit reloads without a build") {
          val res = File(projectDir, "src/main/res").apply { mkdirs() }
          val face = File(res, "raw/face.xml").apply { parentFile.mkdirs() }
          face.writeText("<WatchFace/>")
          val strings = File(res, "values/strings.xml").apply { parentFile.mkdirs() }
          strings.writeText("<resources/>")
          try {
            val host = registerWatchFaces(res, listOf("face"))
            val result = rebuild {
              error("a resource edit must not build")
            }
              .rebuild("app", listOf(face, strings))
            assertIs<LocalRebuildResult.Reloaded>(result)
            assertEquals(
              listOf(listOf(face.absolutePath, strings.absolutePath)),
              host.sourcesChanges,
            )
          } finally {
            System.clearProperty("composeai.cli.libRcjvmDir")
            System.clearProperty("composeai.cli.libDaemonDesktopDir")
          }
        }

        test(
          "a watch face module still builds for a source edit, a new watch face or a removed one",
        ) {
          val res = File(projectDir, "src/main/res").apply { mkdirs() }
          File(res, "raw/face.xml").apply { parentFile.mkdirs() }.writeText("<WatchFace/>")
          val kotlin = File(projectDir, "src/main/kotlin/Face.kt").apply { parentFile.mkdirs() }
          kotlin.writeText("class Face")
          val added = File(res, "raw/second.xml").apply { writeText("<WatchFace width=\"450\"/>") }
          try {
            registerWatchFaces(res, listOf("face"))
            var builds = 0
            val rebuild = rebuild {
              builds++
              true
            }
            rebuild.rebuild("app", listOf(kotlin))
            rebuild.rebuild("app", listOf(added))
            // A directory reported as changed may hold a new watch face, so it builds too.
            rebuild.rebuild("app", listOf(File(res, "raw")))
            // Deleting a watch face the manifest names, or the directory holding it, needs
            // discovery.
            val face = File(res, "raw/face.xml")
            face.delete()
            rebuild.rebuild("app", listOf(face))
            File(res, "raw").deleteRecursively()
            rebuild.rebuild("app", listOf(File(res, "raw")))
            assertEquals(5, builds)
          } finally {
            System.clearProperty("composeai.cli.libRcjvmDir")
            System.clearProperty("composeai.cli.libDaemonDesktopDir")
          }
        }
      }
  }

private val operatorToken = "rebuild-test-token"
