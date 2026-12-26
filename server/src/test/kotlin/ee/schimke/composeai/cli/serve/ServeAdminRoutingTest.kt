package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.bundle.BundleSigning
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/**
 * The runtime catalog-admin surface over real HTTP: publish (`POST /admin/catalogs`), list (`GET`),
 * retire (`DELETE`), gated by the admin token even on a `--public` server, and a newly published
 * catalog appears on the front page without a restart. The catalog fetch is stubbed.
 */
val ServeAdminRoutingTest by testSuite {
  testFixture {
    object {
      val dwfCacheDir =
        Files.createTempDirectory("admin-dwf-runtime").toFile().also { it.deleteOnExit() }

      val dwfRuntimeAdmin =
        ServeDwfRuntimeAdmin(
          cacheRoot = dwfCacheDir,
          env = { null },
          sysProp = { null },
          onLog = {},
        )

      val refreshes = mutableListOf<String>()

      /** A real pool, so the cache-clearing route is exercised against actual blobs on disk. */
      val blobPool =
        CatalogBlobPool(
          Files.createTempDirectory("admin-blobs").toFile().also { it.deleteOnExit() },
        )

      val fs = FakeFileSystem()

      val configFile = ServeCatalogsConfigFile(configPath, fs)

      val registry = ServeSessionRegistry(open = { null })

      val tracker =
        CatalogLoadTracker(
          listOf(
            CatalogLoadTracker.Config(
              system = "compose-m3",
              listed = true,
              repo = "yschimke/compose-ai-tools",
              branch = "design-artifacts/compose-m3",
            ),
          ),
        )

      /** Systems the stubbed "fetch" refuses, so the failure path is reachable from a request. */
      val unfetchable = mutableSetOf("ghost")

      val admin =
        ServeCatalogAdmin(
          tracker = tracker,
          defaultRepo = "yschimke/compose-ai-tools",
          branchPrefix = "design-artifacts/",
          configFile = configFile,
          groups = listOf(ServeCatalogsConfig.Group("ds", "Design Systems", "design system(s)")),
          load = { system, _ ->
            if (system in unfetchable) {
              "branch not found"
            } else {
              registry.register(system, host = bundle(system), pinned = true)
              tracker.recordSuccess(system)
              null
            }
          },
          unload = { registry.unregister(it) },
          onLog = {},
        )

      /**
       * The delivery branches each repository publishes, keyed by `<owner>/<repo>`. An absent
       * repository is one `git ls-remote` couldn't read, which differs from one publishing nothing
       * (see [ServeOnboarding]).
       */
      val remoteBranches =
        mutableMapOf(
          "yschimke/cadence" to listOf("main", "design-artifacts/cadence"),
          "yschimke/empty" to listOf("main"),
        )

      val onboarding =
        ServeOnboarding(
          admin = admin,
          branchPrefix = "design-artifacts/",
          listDeliveryBranches = { remoteBranches[it] },
          onLog = {},
        )

      /**
       * The source-onboarding lane only reads a pasted repository; imports are built elsewhere and
       * arrive as `design-artifacts/` branches.
       */
      val sourceOnboarding =
        ServeSourceOnboarding(
          checkouts =
            ServeSourceCheckouts(
              cacheRoot =
                Files.createTempDirectory("admin-onboard-src").toFile().also {
                  it.deleteOnExit()
                },
              git =
                GitRunner { _, args ->
                  when (args.first()) {
                    "clone" ->
                      if (args[args.size - 2].contains("joreilly/PeopleInSpace")) {
                        File(args.last(), ".git").apply { mkdirs() }
                        GitResult(0, "")
                      } else {
                        GitResult(128, "repository not found")
                      }
                    "rev-parse" -> GitResult(0, "deadbee\n")
                    "symbolic-ref" -> GitResult(0, "origin/main\n")
                    else -> GitResult(0, "")
                  }
                },
              onLog = {},
            ),
          scanner = {
            ServeSourceScanResult(
              listOf(
                ServeSourceModule(
                  gradlePath = "shared",
                  relativePath = "shared",
                  previewCount = 4,
                  previewFunctions = listOf("HomePreview"),
                  hostPlugins = listOf("org.jetbrains.compose"),
                  pluginPreApplied = false,
                  buildable = true,
                  skipReason = null,
                ),
              ),
            )
          },
          onLog = {},
        )

      /**
       * The Wasm apps as a live map, empty at boot: a runtime-published catalog can carry one, so
       * `/wasm/` must read the current contents.
       */
      val wasmCatalogs = java.util.concurrent.ConcurrentHashMap<String, File>()

      /**
       * The live trust store and its admin, empty at start, so a producer trusted over HTTP is
       * shown to take effect on the running server.
       */
      val trustStoreFile = ServeTrustStoreFile("/config/producers.json".toPath(), fs)

      val trust = MutableTrustStore()

      val trustAdmin = ServeTrustAdmin(trust, trustStoreFile, onLog = {})

      /**
       * The live site map, empty on purpose: the request-path interceptor must exist on a server
       * configured with no hostnames.
       */
      val siteRegistry = ServeSiteRegistry.empty()

      val siteAdmin =
        ServeSiteAdmin(
          registry = siteRegistry,
          servedSystems = { tracker.snapshot().map { it.config.system }.toSet() },
          configFile = configFile,
          onLog = {},
        )

      val optimizerWork = ServeBackgroundWork()

      /**
       * The UI builder's catalog settings over an environment serving `m3-catalog` and `remote-m3`.
       */
      val uiBuilderEnvironment =
        ServeUiBuilderSettings.Effective(
          catalogs = setOf("m3-catalog", "remote-m3"),
          publishedCatalogs = setOf("m3-catalog", "remote-m3"),
          nativeCatalogs = emptyMap(),
          packs = emptyMap(),
          widgetPlayer = UiBuilderWidgetPlayer.DEFAULT,
        )

      val uiBuilderSettingsAdmin =
        ServeUiBuilderSettingsAdmin(
          configFile = configFile,
          environment = uiBuilderEnvironment,
          serving = uiBuilderEnvironment,
          unavailable = { mapOf("wear-m3" to "unavailable: no published ui-builder.json") },
        )

      /**
       * The deployment's settings as the entrypoint leaves them: the guidelines model is live, the
       * catalog MCP is bound at startup.
       */
      val liveModels = mutableListOf<String?>()

      val settingsAdmin =
        ServeSettingsAdmin(
          "/config/settings.json".toPath(),
          environment =
            mapOf(
              "SERVE_UI_BUILDER_GUIDELINES_MODEL" to "typesafe/jev-router",
              "SERVE_CATALOG_MCP" to "1",
              ServeSettings.SOURCES_ENV to
                "SERVE_UI_BUILDER_GUIDELINES_MODEL=settings.json,SERVE_CATALOG_MCP=environment",
            ),
          live =
            listOf(
              object : ServeLiveSettings {
                override val envs = setOf("SERVE_UI_BUILDER_GUIDELINES_MODEL")

                override fun apply(values: Map<String, String?>) {
                  liveModels += values.values.single()
                }
              },
            ),
          fileSystem = fs,
        )

      val server: ServeHttpServer by lazy {
        registry.register("compose-m3", host = bundle("compose-m3"), pinned = true)
        tracker.recordSuccess("compose-m3")
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = "unused-in-public",
            sessions = registry,
            defaultSessionId = "compose-m3",
            // Public browsing — the admin routes must STILL require their own token.
            isPublic = true,
            catalogSessions = listOf("compose-m3"),
            catalogLoads = tracker,
            catalogAdmin = admin,
            onboarding = onboarding,
            sourceOnboarding = sourceOnboarding,
            trustAdmin = trustAdmin,
            sites = siteRegistry,
            siteAdmin = siteAdmin,
            uiBuilderSettingsAdmin = uiBuilderSettingsAdmin,
            settingsAdmin = settingsAdmin,
            dwfRuntimeAdmin = dwfRuntimeAdmin,
            themeOptimizerAdmin = optimizerWork,
            catalogCacheStats = { blobPool.snapshot() },
            catalogCacheClear = { blobPool.clear() },
            catalogRefresh = { system, force ->
              refreshes += if (force) "$system!force" else system
              CatalogRefreshResult.CURRENT
            },
            adminToken = adminToken,
            adminReadToken = adminReadToken,
            wasmCatalogs = wasmCatalogs,
          )
          .also { it.start() }
      }

      val client = OkHttpClient()

      fun url(path: String) = "http://127.0.0.1:${server.port}$path"

      fun send(
        path: String,
        method: String = "GET",
        body: String? = null,
        token: String? = adminToken,
        /** A `Host` header to send as, for driving a top-level site through the loopback port. */
        host: String? = null,
        followRedirects: Boolean = true,
      ): Pair<Int, String> {
        val req =
          Request.Builder()
            .url(url(path))
            .apply {
              if (host != null) header("Host", host)
              if (token != null) header(ServeHttpServer.ADMIN_TOKEN_HEADER, token)
              when (method) {
                "GET" -> get()
                "DELETE" -> delete()
                else -> method(method, (body ?: "").toRequestBody("application/json".toMediaType()))
              }
            }
            .build()
        val http =
          if (followRedirects) client else client.newBuilder().followRedirects(false).build()
        http.newCall(req).execute().use { r ->
          return r.code to (r.headers["Location"] ?: r.body.string())
        }
      }

      fun sendBytes(
        path: String,
        method: String = "PUT",
        body: ByteArray,
        token: String? = adminToken,
      ): Pair<Int, String> {
        val req =
          Request.Builder()
            .url(url(path))
            .apply {
              if (token != null) header(ServeHttpServer.ADMIN_TOKEN_HEADER, token)
              method(
                method,
                body.toRequestBody("application/vnd.android.package-archive".toMediaType()),
              )
            }
            .build()
        client.newCall(req).execute().use { r ->
          return r.code to r.body.string()
        }
      }

      fun tearDown() {
        server.stop()
        registry.close()
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("UI-builder settings are written to catalogs json and apply at the next start") {
        // Gated like every other admin route: without the token it does not exist.
        assertEquals(404, send("/admin/ui-builder/config", "PUT", "{}", token = null).first)
        assertEquals(404, send("/admin/ui-builder/config", token = "wrong").first)

        val (code, body) =
          send(
            "/admin/ui-builder/config",
            "PUT",
            """{"catalogs": {"remote-widgets": {"serve": true}}}""",
          )
        assertEquals(200, code, body)
        assertTrue(""""restartRequired":true""" in body, body)
        // Newly served, and published by default as the entrypoint would publish it.
        assertEquals(
          setOf("m3-catalog", "remote-m3", "remote-widgets"),
          configFile.load().uiBuilder!!.let {
            ServeUiBuilderSettings.resolve(uiBuilderEnvironment, it).effective.catalogs
          },
        )
        val (_, report) = send("/admin/ui-builder/config")
        assertTrue(""""remote-widgets"""" in report, report)
        // An owned catalog this process withheld, and why: there is no built-in fallback to hide
        // it.
        assertTrue(
          """"unavailable":{"wear-m3":"unavailable: no published ui-builder.json"}""" in report,
          report,
        )

        // A malformed block is refused and leaves the file alone.
        val (bad, reason) =
          send("/admin/ui-builder/config", "PUT", """{"packs": {"confetti-mobile": "toaster"}}""")
        assertEquals(400, bad, reason)
        assertTrue(configFile.load().uiBuilder!!.catalogs.containsKey("remote-widgets"))

        // Clearing hands every setting back to the environment.
        assertEquals(200, send("/admin/ui-builder/config", "DELETE").first)
        assertNull(configFile.load().uiBuilder)
      }

      test("the config publish route rejects retired ownership without changing saved settings") {
        val original = configFile.load()
        for (owned in listOf(true, false)) {
          val (code, body) =
            send(
              "/admin/ui-builder/config",
              "PUT",
              """{"catalogs":{"remote-m3":{"owned":$owned}}}""",
            )
          assertEquals(400, code, body)
          assertTrue("unknown key 'owned'" in body, body)
          assertEquals(original, configFile.load())
          assertEquals(
            uiBuilderEnvironment,
            ServeUiBuilderSettings.resolve(uiBuilderEnvironment, configFile.load().uiBuilder)
              .effective,
          )
        }
        val (code, body) =
          send("/admin/ui-builder/config", "PUT", """{"catalogs":{"remote-m3":{}}}""")
        assertEquals(200, code, body)
        assertEquals(
          uiBuilderEnvironment,
          ServeUiBuilderSettings.resolve(uiBuilderEnvironment, configFile.load().uiBuilder)
            .effective,
        )
      }

      test("settings json is published over HTTP, live settings apply and the rest wait") {
        assertEquals(404, send("/admin/settings", "PUT", "{}", token = null).first)
        assertEquals(404, send("/admin/settings", token = "wrong").first)

        val (code, body) =
          send(
            "/admin/settings",
            "PUT",
            """{"uiBuilder": {"guidelines": {"model": "deepseek/deepseek-v4.1-flash"}},
            "uploads": {"acceptDocs": true}, "catalogs": {"mcp": false}}""",
          )
        assertEquals(200, code, body)
        assertTrue(""""applied":["uiBuilder.guidelines.model"]""" in body, body)
        assertTrue(""""pending":["uploads.acceptDocs"]""" in body, body)
        assertTrue(""""overridden":["catalogs.mcp"]""" in body, body)
        assertEquals(listOf<String?>("deepseek/deepseek-v4.1-flash"), liveModels)
        assertTrue(fs.exists("/config/settings.json".toPath()))

        // Each setting says what it serves and where that came from.
        val (_, report) = send("/admin/settings")
        val settings =
          kotlinx.serialization.json.Json.parseToJsonElement(report)
            .let { it as kotlinx.serialization.json.JsonObject }["settings"]
            .let { it as kotlinx.serialization.json.JsonArray }
            .associate { entry ->
              val o = entry as kotlinx.serialization.json.JsonObject
              o["key"].toString().trim('"') to o
            }
        assertEquals(
          "\"settings.json\"",
          settings.getValue("uiBuilder.guidelines.model")["source"].toString(),
        )
        assertEquals("\"environment\"", settings.getValue("catalogs.mcp")["source"].toString())
        assertEquals("true", settings.getValue("catalogs.mcp")["overridden"].toString())

        // A typo is refused with the key it meant, and the stored file is left alone.
        val (bad, reason) = send("/admin/settings", "PUT", """{"uploads": {"acceptDoc": true}}""")
        assertEquals(400, bad, reason)
        assertTrue("uploads.acceptDocs" in reason, reason)

        assertEquals(200, send("/admin/settings", "DELETE").first)
        assertTrue(!fs.exists("/config/settings.json".toPath()))
      }

      test("the admin routes are gated by the admin token even on a public server") {
        // A public box is open for browsing, so the admin surface needs its own credential — and a
        // bad
        // one 404s (like the browse gate) rather than confirming the route exists.
        assertEquals(404, send("/admin/catalogs", token = null).first)
        assertEquals(404, send("/admin/catalogs", token = "wrong").first)
        assertEquals(404, send("/admin/catalogs", method = "POST", body = "{}", token = null).first)
        assertEquals(200, send("/admin/catalogs").first)
      }

      test("the admin token is read from the header, never from the query string") {
        // A query string lands in proxy access logs and browser history; the header does not. The
        // right token in `?token=` is therefore no token at all, on reads and writes alike.
        assertEquals(404, send("/admin/catalogs?token=$adminToken", token = null).first)
        assertEquals(
          404,
          send("/admin/groups?token=$adminToken", method = "POST", body = "{}", token = null).first,
        )
        assertEquals(200, send("/admin/catalogs?token=wrong").first, "the header alone decides")
      }

      test("onboarding a project publishes the catalogs its repository already delivers") {
        // The whole point of the flow: a URL, and nothing about the delivery contract.
        val (code, body) =
          send(
            "/admin/onboard",
            method = "POST",
            body = """{"url":"https://github.com/yschimke/cadence"}""",
          )

        assertEquals(200, code)
        assertTrue(body.contains("\"system\":\"cadence\""), body)
        assertTrue(body.contains("\"status\":\"published\""), body)
        // It is an ordinary catalog from here on: listed by the admin API, and on the front page.
        assertTrue(send("/admin/catalogs").second.contains("\"system\":\"cadence\""))
        assertEquals(200, send("/", token = null).first)

        // Re-posting the same URL converges rather than erroring — the property that makes it safe
        // to
        // paste a link twice, or to re-run a deployment reconcile.
        val (again, againBody) =
          send(
            "/admin/onboard",
            method = "POST",
            body = """{"url":"yschimke/cadence"}""",
          )
        assertEquals(200, again)
        assertTrue(againBody.contains("already-published"), againBody)
      }

      test("onboarding is gated by the admin token, and reports repository trouble upstream") {
        assertEquals(
          404,
          send(
              "/admin/onboard",
              method = "POST",
              body = """{"url":"yschimke/cadence"}""",
              token = null,
            )
            .first,
        )
        // Not a GitHub project at all — the caller's mistake.
        assertEquals(
          400,
          send("/admin/onboard", method = "POST", body = """{"url":"https://gitlab.com/a/b"}""")
            .first,
        )
        // Readable, but nothing published yet: a 404 that says what to run.
        val (emptyCode, emptyBody) =
          send("/admin/onboard", method = "POST", body = """{"url":"yschimke/empty"}""")
        assertEquals(404, emptyCode)
        assertTrue(emptyBody.contains("design-artifacts/"), emptyBody)
        // Unreadable: upstream, not the caller.
        assertEquals(
          502,
          send("/admin/onboard", method = "POST", body = """{"url":"yschimke/gone"}""").first,
        )
      }

      test("scanning a project that publishes nothing reports its modules") {
        // `POST /admin/onboard` 404s for a repository with no delivery branch (every repository at
        // first); scanning answers what the person pasting the URL wants to know.
        val (code, body) =
          send(
            "/admin/onboard/scan",
            method = "POST",
            body = """{"url":"https://github.com/joreilly/PeopleInSpace"}""",
          )

        assertEquals(200, code)
        assertTrue(body.contains("\"gradlePath\":\"shared\""), body)
        assertTrue(body.contains("\"previewCount\":4"), body)
        // Gated like every other admin route, and upstream trouble is still upstream.
        assertEquals(
          404,
          send("/admin/onboard/scan", method = "POST", body = """{"url":"a/b"}""", token = null)
            .first,
        )
        assertEquals(
          502,
          send("/admin/onboard/scan", method = "POST", body = """{"url":"someone/private"}""")
            .first,
        )
      }

      test("forcing a refresh needs the admin token, and without it does no work") {
        // With the admin credential `?force=1` reaches the refresher; without it it's refused like
        // any
        // admin action.
        assertEquals(404, send("/compose-m3/refresh?force=1", method = "POST", token = null).first)
        assertEquals(
          404,
          send("/compose-m3/refresh?force=1", method = "POST", token = "wrong").first,
        )
        assertTrue(refreshes.isEmpty(), "a refused force must do no remote work: $refreshes")

        assertEquals(200, send("/compose-m3/refresh?force=1", method = "POST").first)
        assertEquals(listOf("compose-m3!force"), refreshes)

        // An ordinary refresh stays open to any browser on this public box.
        assertEquals(200, send("/compose-m3/refresh", method = "POST", token = null).first)
        assertEquals(listOf("compose-m3!force", "compose-m3"), refreshes)
      }

      test("clearing the catalog cache drops its blobs and reports what is left") {
        val url = "https://raw.githubusercontent.com/o/r/${"a".repeat(40)}/images/button.png"
        blobPool.write(url, "some cached bytes".toByteArray())
        assertEquals(1, blobPool.snapshot().blobs)

        val (code, body) = send("/admin/catalog-cache", method = "DELETE")

        assertEquals(200, code)
        assertTrue(body.contains("\"blobs\":0"), body)
        assertEquals(0, blobPool.snapshot().blobs)
        assertNull(blobPool.read(url), "the bytes are gone, not merely unreferenced")
      }

      for (action in listOf("regenerate", "drop")) {
        test(
          "the per-catalog theme-cache actions are gated like every other admin route: $action",
        ) {
          val path = "/admin/catalogs/compose-m3/theme-cache/$action"
          assertEquals(404, send(path, method = "POST", token = null).first, action)
          assertEquals(404, send(path, method = "POST", token = "wrong").first, action)
        }
      }

      test("a theme-cache action on an unknown catalog is a not-found, not a silent success") {
        // With the credential, so this is the route answering rather than the gate: an operator who
        // mistypes a system must be told, not left believing a cache was regenerated.
        val (code, body) =
          send("/admin/catalogs/no-such-catalog/theme-cache/regenerate", method = "POST")
        assertEquals(404, code)
        assertTrue(body.contains("no-such-catalog"), body)
      }

      test("clearing the catalog cache needs the admin token like every other admin route") {
        blobPool.write(
          "https://raw.githubusercontent.com/o/r/${"b".repeat(40)}/images/button.png",
          "kept".toByteArray(),
        )

        assertEquals(404, send("/admin/catalog-cache", method = "DELETE", token = null).first)
        assertEquals(404, send("/admin/catalog-cache", method = "DELETE", token = "wrong").first)
        assertEquals(
          1,
          blobPool.snapshot().blobs,
          "a refused request must not have cleared anything",
        )
      }

      test("listing reports the configured catalogs and their load state") {
        val (code, body) = send("/admin/catalogs")

        assertEquals(200, code)
        assertTrue(body.contains("compose-preview-serve/admin-catalogs/v1"), body)
        assertTrue(body.contains("\"system\":\"compose-m3\""), body)
        assertTrue(body.contains("\"state\":\"loaded\""), body)
      }

      test("publishing a catalog serves it immediately and persists it") {
        val body = """{"system":"cadence","repo":"yschimke/cadence","listed":false}"""

        val (code, response) = send("/admin/catalogs", method = "POST", body = body)

        assertEquals(200, code, response)
        assertTrue(response.contains("\"status\":\"ok\""), response)
        // Served right away — no restart, no re-deploy.
        assertEquals(
          200,
          Request.Builder().url(url("/cadence/")).build().let { req ->
            client.newCall(req).execute().use { it.code }
          },
        )
        assertTrue(send("/admin/catalogs").second.contains("cadence"))
        assertEquals(listOf("cadence"), configFile.load().catalogs.map { it.system })
      }

      test("a published catalog appears on the front page without a restart") {
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"newcat","repo":"someorg/newcat"}""",
        )

        val home =
          Request.Builder().url(url("/")).build().let { req ->
            client.newCall(req).execute().use { it.body.string() }
          }

        assertTrue(home.contains("href=\"/newcat/\""), "the new catalog is indexed: $home")
      }

      test("a malformed entry is a bad request and an unfetchable one a bad gateway") {
        assertEquals(400, send("/admin/catalogs", method = "POST", body = "not json").first)
        assertEquals(
          400,
          send("/admin/catalogs", method = "POST", body = """{"system":"../escape"}""").first,
        )
        assertEquals(
          502,
          send("/admin/catalogs", method = "POST", body = """{"system":"ghost"}""").first,
        )
        // A duplicate of a served catalog is a conflict once the config file agrees; when it
        // doesn't,
        // the same request is the retry that repairs a failed persistence (200).
        configFile.save(
          configFile
            .load()
            .withEntry(ServeCatalogsConfig.Entry("compose-m3", repo = "yschimke/compose-ai-tools")),
        )
        assertEquals(
          409,
          send("/admin/catalogs", method = "POST", body = """{"system":"compose-m3"}""").first,
        )
      }

      test("a malformed optimizer pause duration is rejected instead of using the default") {
        val (code, body) = send("/admin/theme-optimization/pause?minutes=144O", method = "POST")

        assertEquals(400, code)
        assertTrue(body.contains("minutes must be an integer"), body)
        assertFalse(
          optimizerWork.optimizersPaused(),
          "a typo must not silently pause for 30 minutes",
        )
      }

      test("a Wasm app registered after boot is served, and unregistering stops it") {
        // The `/wasm/` route must be registered even with no apps at boot, resolving against the
        // live
        // map.
        assertEquals(404, send("/wasm/latecomer/index.html", token = null).first)

        val dir = Files.createTempDirectory("admin-wasm").toFile().also { it.deleteOnExit() }
        File(dir, "index.html").writeText("<html>wasm</html>")
        wasmCatalogs["latecomer"] = dir

        val (code, body) = send("/wasm/latecomer/index.html", token = null)
        assertEquals(200, code)
        assertTrue(body.contains("wasm"), body)

        // …and a retired catalog's assets stop being served rather than lingering.
        wasmCatalogs.remove("latecomer")
        assertEquals(404, send("/wasm/latecomer/index.html", token = null).first)
      }

      test("retiring a catalog stops serving it") {
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"temp","repo":"someorg/temp"}""",
        )

        val (code, response) = send("/admin/catalogs/temp", method = "DELETE")

        assertEquals(200, code, response)
        assertFalse(send("/admin/catalogs").second.contains("\"system\":\"temp\""))
        // Retiring it twice is a conflict — the second call has nothing to retire.
        assertEquals(409, send("/admin/catalogs/temp", method = "DELETE").first)
      }

      // --- front-page groups
      // -------------------------------------------------------------------------
      test("the group routes are gated by the admin token even on a public server") {
        assertEquals(404, send("/admin/groups", token = null).first)
        assertEquals(404, send("/admin/groups", token = "wrong").first)
        assertEquals(200, send("/admin/groups").first)
      }

      test("a group defined after its catalogs still collects them") {
        // The whole reason /admin/groups exists. Publish first, ungrouped...
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"pocketcasts","repo":"someorg/pocket-casts-android"}""",
        )
        assertEquals(null, tracker.configFor("pocketcasts")?.group)

        // ...then define the section and re-post the entry claiming it.
        val group =
          """{"id":"pocket-casts","heading":"Automattic/pocket-casts-android","noun":"app(s)"}"""
        assertEquals(200, send("/admin/groups", method = "POST", body = group).first)
        val (code, _) =
          send(
            "/admin/catalogs",
            method = "POST",
            body =
              """{"system":"pocketcasts","repo":"someorg/pocket-casts-android","group":"pocket-casts"}""",
          )

        // Converged in place: no re-fetch, no retire, and the card moves.
        assertEquals(200, code)
        assertEquals(
          "Automattic/pocket-casts-android",
          tracker.configFor("pocketcasts")?.group?.heading,
        )
      }

      test("defining a group regroups an already-claiming catalog with no second post") {
        // A catalog whose config entry ALREADY claims a group the server doesn't know yet: rejected
        // on
        // publish, so publish it plain, persist the claim, then define the group.
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"newcat","repo":"someorg/newcat"}""",
        )
        configFile.save(
          configFile
            .load()
            .withEntry(
              ServeCatalogsConfig.Entry(
                system = "newcat",
                repo = "someorg/newcat",
                group = "later",
              ),
            ),
        )

        val (code, _) =
          send(
            "/admin/groups",
            method = "POST",
            body = """{"id":"later","heading":"Defined Later","noun":"thing(s)"}""",
          )

        assertEquals(200, code)
        assertEquals("Defined Later", tracker.configFor("newcat")?.group?.heading)
      }

      test("removing a group drops its catalogs back to the owner fallback") {
        send(
          "/admin/groups",
          method = "POST",
          body = """{"id":"ds2","heading":"Temporary","noun":"thing(s)"}""",
        )
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"grouped","repo":"someorg/grouped","group":"ds2"}""",
        )
        assertEquals("Temporary", tracker.configFor("grouped")?.group?.heading)

        assertEquals(200, send("/admin/groups/ds2", method = "DELETE").first)

        assertEquals(null, tracker.configFor("grouped")?.group)
        assertFalse(send("/admin/groups").second.contains("Temporary"))
      }

      test("an unchanged group is a conflict and an unknown one cannot be removed") {
        val body = """{"id":"dupe","heading":"Dupe","noun":"x"}"""
        assertEquals(200, send("/admin/groups", method = "POST", body = body).first)
        assertEquals(409, send("/admin/groups", method = "POST", body = body).first)
        assertEquals(409, send("/admin/groups/nosuch", method = "DELETE").first)
      }

      test("a group heading can be restyled without touching its catalogs") {
        send(
          "/admin/groups",
          method = "POST",
          body = """{"id":"ds3","heading":"Before","noun":"x"}""",
        )
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"restyled","repo":"someorg/restyled","group":"ds3"}""",
        )

        assertEquals(
          200,
          send(
              "/admin/groups",
              method = "POST",
              body = """{"id":"ds3","heading":"After","noun":"x"}""",
            )
            .first,
        )

        assertEquals("After", tracker.configFor("restyled")?.group?.heading)
        assertEquals(
          "loaded",
          tracker.snapshot().first { it.config.system == "restyled" }.loadState,
        )
      }

      test("a group priority is reported and converges on an already-published catalog") {
        send(
          "/admin/groups",
          method = "POST",
          body = """{"id":"ds4","heading":"Design Systems","noun":"x"}""",
        )
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"ordered","repo":"someorg/ordered","group":"ds4"}""",
        )
        assertEquals(0, tracker.configFor("ordered")?.group?.priority)

        // Re-posting the section with an order is how a reconcile lifts it on a live box: the
        // change
        // has to reach catalogs that were registered under the old priority, not just the config
        // file.
        assertEquals(
          200,
          send(
              "/admin/groups",
              method = "POST",
              body = """{"id":"ds4","heading":"Design Systems","noun":"x","priority":100}""",
            )
            .first,
        )

        assertEquals(100, tracker.configFor("ordered")?.group?.priority)
        assertTrue(send("/admin/groups").second.contains("\"priority\":100"))
      }

      test("a malformed group is refused") {
        assertEquals(
          400,
          send("/admin/groups", method = "POST", body = """{"id":"bad id","heading":"H"}""").first,
        )
        assertEquals(
          400,
          send("/admin/groups", method = "POST", body = """{"id":"ok","heading":""}""").first,
        )
      }

      test("re-publishing an unchanged catalog is still a conflict") {
        val body = """{"system":"same","repo":"someorg/same","listed":true}"""
        assertEquals(200, send("/admin/catalogs", method = "POST", body = body).first)
        // Convergence must not turn a genuine duplicate into a silent success.
        assertEquals(409, send("/admin/catalogs", method = "POST", body = body).first)
      }

      test("re-publishing from a different repo re-points it in place") {
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"moved","repo":"someorg/one"}""",
        )

        val (code, msg) =
          send(
            "/admin/catalogs",
            method = "POST",
            body = """{"system":"moved","repo":"someorg/two"}""",
          )

        // A repo change is one atomic swap (fetch the new source, record its origin), not a 409
        // demanding a retire first.
        assertEquals(200, code, msg)
        assertEquals("someorg/two", tracker.configFor("moved")?.repo)
        assertTrue(send("/admin/catalogs").second.contains("someorg/two"))
        // Still served, and still there — the swap replaced content rather than dropping a session.
        assertEquals(
          200,
          Request.Builder().url(url("/moved/")).build().let { req ->
            client.newCall(req).execute().use { it.code }
          },
        )
        // And it survives a restart under the new provenance.
        assertEquals("someorg/two", configFile.load().catalogs.single { it.system == "moved" }.repo)
      }

      test("a re-point that cannot be fetched leaves the catalog on its old repo") {
        send(
          "/admin/catalogs",
          method = "POST",
          body = """{"system":"stays","repo":"someorg/one"}""",
        )
        unfetchable += "stays"

        val (code, msg) =
          send(
            "/admin/catalogs",
            method = "POST",
            body = """{"system":"stays","repo":"someorg/two"}""",
          )

        // The load runs BEFORE anything is dropped, so a source that cannot be fetched costs
        // nothing
        // but the attempt. Under retire-then-publish this is where the catalog disappeared.
        assertEquals(502, code, msg)
        assertTrue(msg.contains("still serving someorg/one"), msg)
        assertEquals("someorg/one", tracker.configFor("stays")?.repo)
        assertEquals(
          200,
          Request.Builder().url(url("/stays/")).build().let { req ->
            client.newCall(req).execute().use { it.code }
          },
        )
        assertEquals("someorg/one", configFile.load().catalogs.single { it.system == "stays" }.repo)
      }

      // --- producer trust
      // ----------------------------------------------------------------------------
      test("the trust routes are gated by the admin token even on a public server") {
        assertEquals(404, send("/admin/trust", token = null).first)
        assertEquals(404, send("/admin/trust", token = "wrong").first)
        assertEquals(404, send("/admin/trust", method = "POST", body = "{}", token = null).first)
        assertEquals(200, send("/admin/trust").first)
      }

      test("trusting a branch takes effect on the running server and persists") {
        val body =
          """{"kind":"branch","repo":"yschimke/horologist","branch":"design-artifacts/*"}"""

        val (code, response) = send("/admin/trust", method = "POST", body = body)

        assertEquals(200, code, response)
        assertTrue(response.contains("\"status\":\"ok\""), response)
        // The whole point: no image rebuild, no restart — the next catalog fetch sees this.
        assertTrue(trust.get().trustsBranch("yschimke/horologist", "design-artifacts/horologist"))
        assertTrue(trustStoreFile.load().trustsBranch("yschimke/horologist", "design-artifacts/x"))
        assertTrue(send("/admin/trust").second.contains("yschimke/horologist"))
      }

      test("the list route shows a branch's runner, and nothing for one without") {
        val guest =
          """{"kind":"branch","repo":"yschimke/compose-preview-imports-out",""" +
            """"branch":"design-artifacts/*","runner":"guest"}"""
        assertEquals(200, send("/admin/trust", method = "POST", body = guest).first)
        assertEquals(
          200,
          send(
              "/admin/trust",
              method = "POST",
              body =
                """{"kind":"branch","repo":"yschimke/horologist","branch":"design-artifacts/*"}""",
            )
            .first,
        )

        val branches =
          Json.parseToJsonElement(send("/admin/trust").second)
            .jsonObject["branches"]!!
            .jsonArray
            .map {
              it.jsonObject
            }
        val imports = branches.single { it["repo"]!!.jsonPrimitive.content.endsWith("imports-out") }
        assertEquals("guest", imports["runner"]!!.jsonPrimitive.content, "$imports")
        val plain = branches.single { it["repo"]!!.jsonPrimitive.content == "yschimke/horologist" }
        assertFalse("runner" in plain, "an unrestricted branch lists no runner: $plain")
      }

      test("an untrusted branch stays untrusted until it is added") {
        assertFalse(trust.get().trustsBranch("yschimke/horologist", "design-artifacts/horologist"))
        assertFalse(send("/admin/trust").second.contains("yschimke/horologist"))
      }

      test("a match-everything repo pattern is rejected over HTTP") {
        val (code, _) =
          send("/admin/trust", method = "POST", body = """{"kind":"branch","repo":"*/*"}""")

        assertEquals(400, code)
        assertTrue(trust.get().branches.isEmpty())
      }

      test("an unknown trust kind is a bad request") {
        assertEquals(
          400,
          send("/admin/trust", method = "POST", body = """{"kind":"banana"}""").first,
        )
      }

      test("a producer can be retired by query parameter") {
        send(
          "/admin/trust",
          method = "POST",
          body = """{"kind":"branch","repo":"yschimke/horologist","branch":"design-artifacts/*"}""",
        )
        assertTrue(trust.get().trustsBranch("yschimke/horologist", "design-artifacts/horologist"))

        // The repo slug carries a slash, which is why the selector rides the query string.
        val (code, _) =
          send(
            "/admin/trust?kind=branch&repo=yschimke%2Fhorologist&branch=design-artifacts%2F*",
            method = "DELETE",
          )

        assertEquals(200, code)
        assertFalse(trust.get().trustsBranch("yschimke/horologist", "design-artifacts/horologist"))
        // Retiring it twice is a conflict.
        assertEquals(
          409,
          send(
              "/admin/trust?kind=branch&repo=yschimke%2Fhorologist&branch=design-artifacts%2F*",
              method = "DELETE",
            )
            .first,
        )
      }

      test("pinned key material is never echoed back by the list route") {
        val keys = BundleSigning.generateKeyPair()
        val body = """{"kind":"key","keyId":"ci","name":"CI","publicKey":"${keys.publicKeyB64}"}"""
        assertEquals(200, send("/admin/trust", method = "POST", body = body).first)

        val listed = send("/admin/trust").second

        assertTrue(listed.contains("\"keyId\":\"ci\""), listed)
        assertFalse(
          listed.contains(keys.publicKeyB64),
          "public key material must not be echoed back",
        )
      }

      test("the site routes are gated by the admin token like every other admin surface") {
        assertEquals(404, send("/admin/sites", token = null).first)
        assertEquals(404, send("/admin/sites", token = "wrong").first)
        assertEquals(200, send("/admin/sites").first)
      }

      test("a site published over HTTP serves that hostname immediately") {
        // This server booted with no sites, so adding one over HTTP must take effect without a
        // restart.
        assertEquals(
          200,
          send("/compose-m3/", host = "m3.example.com", followRedirects = false).first,
        )

        val (code, body) =
          send(
            "/admin/sites",
            method = "POST",
            body = """{"host":"m3.example.com","system":"compose-m3"}""",
          )
        assertEquals(200, code)
        assertTrue(body.contains("compose-preview-serve/admin-site-result/v1"), body)

        // Now the canonical path redirects to the rooted spelling on that host — the interceptor is
        // live on a server that started with no sites at all.
        val (redirect, location) =
          send("/compose-m3/", host = "m3.example.com", followRedirects = false)
        assertEquals(308, redirect)
        assertEquals("/", location)
        // …and the hostname was written back, so a restart keeps serving it.
        assertEquals(
          listOf(ServeCatalogsConfig.Site("m3.example.com", "compose-m3")),
          configFile.load().sites,
        )
        assertTrue(send("/admin/sites").second.contains("m3.example.com"))
      }

      test("a site naming an unserved catalog is rejected with a reason") {
        val (code, body) =
          send(
            "/admin/sites",
            method = "POST",
            body = """{"host":"ghost.example.com","system":"never-published"}""",
          )
        assertEquals(400, code)
        assertTrue(body.contains("never-published"), body)
      }

      test("retiring a site over HTTP gives the hostname back to the front door") {
        send(
          "/admin/sites",
          method = "POST",
          body = """{"host":"m3.example.com","system":"compose-m3"}""",
        )
        assertEquals(200, send("/admin/sites/m3.example.com", method = "DELETE").first)
        assertEquals(
          200,
          send("/compose-m3/", host = "m3.example.com", followRedirects = false).first,
        )
        assertEquals(emptyList(), configFile.load().sites)
      }

      test("dwf runtime admin routes enforce token gating and support GET PUT DELETE") {
        assertEquals(404, send("/admin/dwf-runtime", token = null).first)
        assertEquals(404, send("/admin/dwf-runtime", token = "wrong").first)
        assertEquals(
          404,
          sendBytes("/admin/dwf-runtime", "PUT", byteArrayOf(1), token = null).first,
        )
        assertEquals(
          404,
          sendBytes("/admin/dwf-runtime", "PUT", byteArrayOf(1), token = adminReadToken).first,
        )
        assertEquals(404, send("/admin/dwf-runtime", "DELETE", token = adminReadToken).first)

        // GET accepts read token and reports uncached state.
        val (initialCode, initialBody) = send("/admin/dwf-runtime", token = adminReadToken)
        assertEquals(200, initialCode, initialBody)
        assertTrue(""""cached":false""" in initialBody, initialBody)
        assertTrue(""""activeSource":"none"""" in initialBody, initialBody)
        assertTrue(""""restartRequired":false""" in initialBody, initialBody)

        // Invalid APK payloads are rejected with 400.
        assertEquals(400, sendBytes("/admin/dwf-runtime", "PUT", byteArrayOf()).first)
        assertEquals(
          400,
          sendBytes("/admin/dwf-runtime", "PUT", "not-a-zip".toByteArray()).first,
        )
        assertEquals(
          400,
          sendBytes("/admin/dwf-runtime", "PUT", fakeDwfRuntimeApk(includeDex = false)).first,
        )
        assertEquals(
          400,
          sendBytes(
              "/admin/dwf-runtime",
              "PUT",
              fakeDwfRuntimeApk(packageName = "com.example.other", includeAction = false),
            )
            .first,
        )

        // Valid APK installs DeclarativeWatchFaceRuntime.apk + metadata.json atomically.
        val apkBytes = fakeDwfRuntimeApk(dexPayload = "dex-v1".toByteArray())
        val (putCode, putBody) = sendBytes("/admin/dwf-runtime", "PUT", apkBytes)
        assertEquals(200, putCode, putBody)
        assertTrue(""""status":"installed"""" in putBody, putBody)
        assertTrue(""""cached":true""" in putBody, putBody)
        assertTrue(""""restartRequired":false""" in putBody, putBody)
        assertTrue(File(dwfCacheDir, ServeDwfRuntimeAdmin.APK_FILE_NAME).isFile)
        val metaFile = File(dwfCacheDir, ServeDwfRuntimeAdmin.METADATA_FILE_NAME)
        assertTrue(metaFile.isFile)
        assertTrue("com.google.wear.watchface.runtime" in metaFile.readText())

        // Same SHA-256 returns 409 Conflict.
        assertEquals(409, sendBytes("/admin/dwf-runtime", "PUT", apkBytes).first)

        // GET reports cached state and metadata.
        val (cachedCode, cachedBody) = send("/admin/dwf-runtime", token = adminReadToken)
        assertEquals(200, cachedCode, cachedBody)
        assertTrue(""""cached":true""" in cachedBody, cachedBody)
        assertTrue(""""activeSource":"cache"""" in cachedBody, cachedBody)
        assertTrue(""""source":"admin-api"""" in cachedBody, cachedBody)

        // DELETE removes both files; second DELETE returns 409.
        val (delCode, delBody) = send("/admin/dwf-runtime", "DELETE")
        assertEquals(200, delCode, delBody)
        assertTrue(""""status":"deleted"""" in delBody, delBody)
        assertTrue(""""cached":false""" in delBody, delBody)
        assertFalse(File(dwfCacheDir, ServeDwfRuntimeAdmin.APK_FILE_NAME).exists())
        assertFalse(metaFile.exists())
        assertEquals(409, send("/admin/dwf-runtime", "DELETE").first)
      }

      test("dwf runtime restartRequired tracks startup serving SHA and env overrides") {
        val cacheDir =
          Files.createTempDirectory("dwf-restart-test").toFile().also { it.deleteOnExit() }
        val apkA = fakeDwfRuntimeApk(dexPayload = "dex-a".toByteArray())
        val apkB = fakeDwfRuntimeApk(dexPayload = "dex-b".toByteArray())

        // Seed cache before creating admin (simulates server starting with A cached).
        ServeDwfRuntimeAdmin(cacheRoot = cacheDir, env = { null }, sysProp = { null }).install(apkA)

        val admin = ServeDwfRuntimeAdmin(cacheRoot = cacheDir, env = { null }, sysProp = { null })
        assertFalse(admin.status().restartRequired)

        // Replacing A with B requires restart; rolling back to A clears restartRequired.
        val replaceRes = admin.install(apkB) as ServeDwfRuntimeAdmin.Result.Ok
        assertTrue(replaceRes.restartRequired)
        assertTrue(admin.status().restartRequired)

        val rollbackRes = admin.install(apkA) as ServeDwfRuntimeAdmin.Result.Ok
        assertFalse(rollbackRes.restartRequired)
        assertFalse(admin.status().restartRequired)

        val deleteRes = admin.delete() as ServeDwfRuntimeAdmin.Result.Ok
        assertTrue(deleteRes.restartRequired)

        // When an env override is active, cache mutations never require a restart.
        val envApkFile = File(cacheDir.parentFile, "env-runtime.apk").apply { writeBytes(apkA) }
        val envAdmin =
          ServeDwfRuntimeAdmin(
            cacheRoot =
              Files.createTempDirectory("dwf-env-cache").toFile().also { it.deleteOnExit() },
            env = {
              if (it == ServeDwfRuntimeAdmin.APK_PATH_ENV) envApkFile.absolutePath else null
            },
            sysProp = { null },
          )
        assertEquals("env", envAdmin.status().activeSource)
        assertFalse((envAdmin.install(apkB) as ServeDwfRuntimeAdmin.Result.Ok).restartRequired)
        assertFalse((envAdmin.delete() as ServeDwfRuntimeAdmin.Result.Ok).restartRequired)
      }

      test("dwf runtime accepts binary AXML AndroidManifest") {
        val binaryApk =
          ByteArrayOutputStream()
            .also { out ->
              ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zip.write(
                  minimalBinaryManifest(
                    "com.google.android.wearable.watchface.rwf",
                    ServeDwfRuntimeAdmin.WATCH_FACE_CONTROL_ACTION,
                  ),
                )
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("classes.dex"))
                zip.write("dex-bin".toByteArray())
                zip.closeEntry()
              }
            }
            .toByteArray()
        val cacheDir =
          Files.createTempDirectory("dwf-bin-manifest").toFile().also { it.deleteOnExit() }
        val admin = ServeDwfRuntimeAdmin(cacheRoot = cacheDir, env = { null }, sysProp = { null })
        val res = admin.install(binaryApk) as ServeDwfRuntimeAdmin.Result.Ok
        assertEquals("com.google.android.wearable.watchface.rwf", res.metadata?.packageName)
      }
    }
}

private val adminToken = "admin-secret"

private val adminReadToken = "admin-read-secret"

private val configPath = "/config/catalogs.json".toPath()

private fun png(): ByteArray =
  ByteArrayOutputStream()
    .also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it) }
    .toByteArray()

private fun bundle(label: String): ServeBundleHost {
  val dir = Files.createTempDirectory("admin-$label").toFile().also { it.deleteOnExit() }
  File(dir, "index.html").writeText("<html></html>")
  File(dir, "previews").apply { mkdirs() }
  File(dir, "previews/com.example.Red.png").writeBytes(png())
  return ServeBundleHost(dir, label = label)
}

private fun fakeDwfRuntimeApk(
  packageName: String = "com.google.wear.watchface.runtime",
  dexPayload: ByteArray = "dex-bytes".toByteArray(),
  includeDex: Boolean = true,
  includeAction: Boolean = true,
): ByteArray {
  val actionXml =
    if (includeAction) {
      """<action android:name="com.google.android.wearable.action.WATCH_FACE_CONTROL"/>"""
    } else {
      ""
    }
  val manifest =
    """<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$packageName"><application><service>$actionXml</service></application></manifest>"""
  return ByteArrayOutputStream()
    .also { out ->
      ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
        zip.write(manifest.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        if (includeDex) {
          zip.putNextEntry(ZipEntry("classes.dex"))
          zip.write(dexPayload)
          zip.closeEntry()
        }
      }
    }
    .toByteArray()
}

private fun minimalBinaryManifest(packageName: String, action: String): ByteArray {
  val strings = listOf("manifest", "package", packageName, action)
  val encodedStrings = strings.map { s ->
    val utf8 = s.toByteArray(Charsets.UTF_8)
    byteArrayOf(s.length.toByte(), utf8.size.toByte()) + utf8 + byteArrayOf(0)
  }
  val headerSize = 28
  val offsetsSize = strings.size * 4
  var stringDataSize = 0
  val offsets = IntArray(strings.size)
  for (i in encodedStrings.indices) {
    offsets[i] = stringDataSize
    stringDataSize += encodedStrings[i].size
  }
  val paddedStringDataSize = (stringDataSize + 3) and 3.inv()
  val stringPoolSize = headerSize + offsetsSize + paddedStringDataSize

  val startElemHeaderSize = 16
  val startElemBodySize = 20 + 20 // 20 bytes fixed + 1 attribute (20 bytes)
  val startElemSize = startElemHeaderSize + startElemBodySize
  val totalSize = 8 + stringPoolSize + startElemSize

  val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
  // RES_XML_TYPE header
  buf.putShort(0x0003)
  buf.putShort(8)
  buf.putInt(totalSize)
  // RES_STRING_POOL_TYPE
  buf.putShort(0x0001)
  buf.putShort(headerSize.toShort())
  buf.putInt(stringPoolSize)
  buf.putInt(strings.size)
  buf.putInt(0) // styleCount
  buf.putInt(0x100) // UTF8_FLAG
  buf.putInt(headerSize + offsetsSize) // stringsStart
  buf.putInt(0) // stylesStart
  offsets.forEach { buf.putInt(it) }
  encodedStrings.forEach { buf.put(it) }
  repeat(paddedStringDataSize - stringDataSize) { buf.put(0) }
  // RES_XML_START_ELEMENT_TYPE
  buf.putShort(0x0102)
  buf.putShort(startElemHeaderSize.toShort())
  buf.putInt(startElemSize)
  buf.putInt(1) // lineNumber
  buf.putInt(-1) // comment
  buf.putInt(-1) // ns
  buf.putInt(0) // name = "manifest"
  buf.putShort(20) // attributeStart
  buf.putShort(20) // attributeSize
  buf.putShort(1) // attributeCount
  buf.putShort(0) // idIndex
  buf.putShort(0) // classIndex
  buf.putShort(0) // styleIndex
  // attribute: package = packageName
  buf.putInt(-1) // ns
  buf.putInt(1) // name = "package"
  buf.putInt(2) // rawValue = packageName
  buf.putShort(8) // typedValue size
  buf.put(0) // res0
  buf.put(0x03) // TYPE_STRING
  buf.putInt(2) // data = packageName
  return buf.array()
}
