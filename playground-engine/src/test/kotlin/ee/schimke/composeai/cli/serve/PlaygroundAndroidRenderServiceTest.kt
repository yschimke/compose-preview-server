package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.daemon.protocol.DataFetchResult
import ee.schimke.composeai.daemon.protocol.PreviewOverrideValue
import ee.schimke.composeai.data.overrides.PreviewOverrideDeclaration
import ee.schimke.composeai.data.overrides.PreviewOverridesPayload
import ee.schimke.composeai.previewdata.PreviewManifest
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.Path.Companion.toPath

/**
 * The Android first-frame render orchestrator: previews.json synthesis, render→await, and reading
 * the daemon's `renderFinished` PNG — driven against a fake render session (no real daemon
 * subprocess).
 */
val PlaygroundAndroidRenderServiceTest by testSuite {
  testFixture {
    object {
      val tmpDirs = mutableListOf<File>()

      fun tmp(): File =
        java.nio.file.Files.createTempDirectory("android-render-test").toFile().also {
          tmpDirs += it
        }

      fun cleanup() {
        tmpDirs.forEach { it.deleteRecursively() }
      }
    }
  }
    .closeWith { cleanup() }
    .asContextForEach {
      test(
        "a rendered snippet's first frame is returned, and previews_json is synthesized from its id",
      ) {
        val fake = FakeRenderSession(renderRoot = tmp())
        var seenManifest: PreviewManifest? = null
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { classesDir, previewsJson, _, userClasspath ->
              assertTrue(previewsJson.exists(), "the manifest is written before the session opens")
              seenManifest =
                json.decodeFromString(PreviewManifest.serializer(), previewsJson.readText())
              assertEquals("/work/classes", classesDir.path)
              assertTrue(
                userClasspath.any { it.endsWith("app.jar") },
                "catalog jars ride userClasspath",
              )
              fake
            },
            newWorkDir = { tmp() },
          )

        val png = svc.render(snippet())

        // The fake writes "png:<uiMode>:<locale>:<device>" as the frame; a no-overrides first frame
        // is
        // all-null. That the bytes come back at all proves we read the `renderFinished` pngPath
        // file.
        assertEquals("png:null:null:null", png?.decodeToString())
        val preview = seenManifest!!.previews.single()
        assertEquals("com.example.SnippetKt.AndroidPreview", preview.id)
        assertEquals("com.example.SnippetKt", preview.className)
        assertEquals("AndroidPreview", preview.functionName)
      }

      test("the knobs the preview declared are persisted as the snippet's override sidecar") {
        val work = tmp()
        val fake =
          FakeRenderSession(
            renderRoot = tmp(),
            fetchDataHook = { previewId, kind ->
              if (kind != PlaygroundAndroidRenderService.OVERRIDES_KIND) null
              else
                DataFetchResult(
                  kind = kind,
                  schemaVersion = 1,
                  payload =
                    json.encodeToJsonElement(
                      PreviewOverridesPayload.serializer(),
                      PreviewOverridesPayload(
                        declarations =
                          listOf(
                            PreviewOverrideDeclaration(
                              key = "label",
                              type = "string",
                              default = PreviewOverrideValue.StringValue(previewId),
                            ),
                          ),
                      ),
                    ),
                )
            },
          )
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
          )

        val id = "com.example.SnippetKt.AndroidPreview"
        assertTrue(svc.render(snippet(id, workDir = work.absolutePath)) != null)

        // The connector has to be armed before the render — the declarations are collected during
        // it.
        assertTrue(
          PlaygroundAndroidRenderService.OVERRIDES_EXTENSION_ID in fake.enabledExtensionIds,
          "the named-override connector is enabled before rendering",
        )
        // The sidecar lands in the SNIPPET's work dir (not this service's throwaway one), under the
        // exact name ServeBundleDaemon.readPreviews folds into ServePreview.overrides — which is
        // what
        // gives a redeemed /pg/ session the viewer's live knob drawer.
        val sidecar = File(work, "previews/$id.overrides.json")
        assertTrue(sidecar.isFile, "the declarations are persisted for the redeemed live session")
        val payload =
          json.decodeFromString(PreviewOverridesPayload.serializer(), sidecar.readText())
        assertEquals(listOf("label"), payload.declarations.map { it.key })
      }

      test("a preview that declared no knobs writes no sidecar") {
        val work = tmp()
        val fake =
          FakeRenderSession(
            renderRoot = tmp(),
            fetchDataHook = { _, kind ->
              if (kind != PlaygroundAndroidRenderService.OVERRIDES_KIND) null
              else
                DataFetchResult(
                  kind = kind,
                  schemaVersion = 1,
                  payload =
                    json.encodeToJsonElement(
                      PreviewOverridesPayload.serializer(),
                      PreviewOverridesPayload(),
                    ),
                )
            },
          )
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
          )

        assertTrue(svc.render(snippet(workDir = work.absolutePath)) != null)
        // An empty payload is the common case; writing it would leave a file that parses to
        // nothing.
        assertTrue(
          File(work, "previews").listFiles().isNullOrEmpty(),
          "no empty sidecar is written",
        )
      }

      test("a backend without the override connector still renders its first frame") {
        val work = tmp()
        val fake =
          FakeRenderSession(
            renderRoot = tmp(),
            unknownExtensionIds = setOf(PlaygroundAndroidRenderService.OVERRIDES_EXTENSION_ID),
          )
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
          )

        // The knob drain is strictly additive: a daemon that doesn't carry `data/overrides` must
        // still
        // produce the still image the Stage-1 response shows.
        assertEquals(
          "png:null:null:null",
          svc.render(snippet(workDir = work.absolutePath))?.decodeToString(),
        )
        assertTrue(File(work, "previews").listFiles().isNullOrEmpty())
      }

      test("a render that never finishes times out to null") {
        // A renderHook that emits nothing models a render whose terminal event never arrives.
        val fake = FakeRenderSession(renderRoot = tmp(), renderHook = { _, _ -> })
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
            renderBudget = 200.milliseconds,
            ackTimeout = 1.seconds,
          )

        assertNull(svc.render(snippet()))
      }

      test("a rejected render yields null") {
        val fake = FakeRenderSession(renderRoot = tmp(), rejectAll = true)
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
          )

        assertNull(svc.render(snippet()))
      }

      test("a render the daemon reports failed yields null") {
        val previewId = "com.example.SnippetKt.AndroidPreview"
        lateinit var fake: FakeRenderSession
        fake =
          FakeRenderSession(
            renderRoot = tmp(),
            // The daemon reports the render body threw instead of emitting a frame.
            renderHook = { _, _ -> fake.emitFailed(previewId, "boom") },
          )
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
            renderBudget = 2.seconds,
          )

        assertNull(svc.render(snippet(previewId)))
      }

      test("a failed render ends the wait at once and carries the daemon's cause") {
        val previewId = "com.example.SnippetKt.AndroidPreview"
        lateinit var fake: FakeRenderSession
        fake =
          FakeRenderSession(
            renderRoot = tmp(),
            renderHook = { _, _ ->
              fake.emitFailed(
                previewId,
                "UnsatisfiedLinkError: ParagraphKt._nGetUnresolvedCodepoints",
              )
            },
          )
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> fake },
            newWorkDir = { tmp() },
            // Long enough that riding it out would fail the elapsed check below.
            renderBudget = 60.seconds,
          )

        val started = System.nanoTime()
        val frame = svc.renderFrame(snippet(previewId))
        val elapsedMs = (System.nanoTime() - started) / 1_000_000

        assertNull(frame.png)
        assertEquals(
          "daemon reported renderFailed: [renderBody] UnsatisfiedLinkError: " +
            "ParagraphKt._nGetUnresolvedCodepoints",
          frame.failure,
          "the daemon's own words, not a budget that expired",
        )
        assertTrue(
          elapsedMs < 10_000,
          "a failure must not wait out the render budget: ${elapsedMs}ms",
        )
      }

      test("a frame that rendered carries no failure") {
        val svc =
          PlaygroundAndroidRenderService(
            openSession = { _, _, _, _ -> FakeRenderSession(renderRoot = tmp()) },
            newWorkDir = { tmp() },
          )

        val frame = svc.renderFrame(snippet())
        assertEquals("png:null:null:null", frame.png?.decodeToString())
        assertNull(frame.failure)
      }

      test("the daemon's RenderError keeps its kind and its suggestion") {
        val params = buildJsonObject {
          put("id", "p")
          put(
            "error",
            buildJsonObject {
              put("kind", "classpathSkew")
              put("message", "UnsatisfiedLinkError: _nMake")
              put("suggestion", "Pair skiko-awt with its runtime.")
            },
          )
        }
        assertEquals(
          "[classpathSkew] UnsatisfiedLinkError: _nMake — Pair skiko-awt with its runtime.",
          PlaygroundAndroidRenderService.renderFailureDetail(params),
        )
      }

      test("a bare string cause is still read, and a payload with none yields null") {
        assertEquals(
          "boom",
          PlaygroundAndroidRenderService.renderFailureDetail(
            buildJsonObject {
              put("id", "p")
              put("message", "boom")
            },
          ),
        )
        assertEquals(
          "kaput",
          PlaygroundAndroidRenderService.renderFailureDetail(
            buildJsonObject { put("error", "kaput") },
          ),
        )
        assertNull(
          PlaygroundAndroidRenderService.renderFailureDetail(buildJsonObject { put("id", "p") }),
        )
        assertNull(
          PlaygroundAndroidRenderService.renderFailureDetail(
            buildJsonObject { put("error", buildJsonObject { put("kind", "runtime") }) },
          ),
          "a kind alone names no cause",
        )
      }

      // The cold-start budget. Every render on this lane opens its own daemon and closes it again,
      // so
      // the number that governs it is the cold one — and until #481 it was a constant no deployment
      // could reach, while `ServeRenderHost` read `renderTimeoutSeconds` for the same quantity.
      test("the render budget follows the cold-start property") {
        assertEquals(
          900.seconds,
          PlaygroundAndroidRenderService.renderBudgetFrom("900"),
          "an operator who raises renderTimeoutSeconds is answering this budget's question too",
        )
      }

      listOf(null, "", "   ", "soon", "12.5", "-").forEach { property ->
        test("an absent or unusable property keeps the value this budget always had: '$property'") {
          assertEquals(
            PlaygroundAndroidRenderService.FALLBACK_RENDER_BUDGET,
            PlaygroundAndroidRenderService.renderBudgetFrom(property),
            "a host that sets nothing usable renders exactly as it did before: $property",
          )
        }
      }

      for (property in listOf("0", "-1", "-900")) {
        test("a zero or negative budget is clamped rather than expiring instantly: $property") {
          assertEquals(
            1.seconds,
            PlaygroundAndroidRenderService.renderBudgetFrom(property),
            "a non-positive budget would report an expiry it never waited for: $property",
          )
        }
      }

      test("the default reads the property the deploy image already sets") {
        assertEquals(
          "composeai.serve.renderTimeoutSeconds",
          PlaygroundAndroidRenderService.RENDER_BUDGET_PROPERTY,
          "the same name ServeRenderHost reads, so one setting governs both cold budgets",
        )
        val previous = System.getProperty(PlaygroundAndroidRenderService.RENDER_BUDGET_PROPERTY)
        try {
          System.setProperty(PlaygroundAndroidRenderService.RENDER_BUDGET_PROPERTY, "900")
          assertEquals(900.seconds, PlaygroundAndroidRenderService.DEFAULT_RENDER_BUDGET)
        } finally {
          if (previous == null) {
            System.clearProperty(PlaygroundAndroidRenderService.RENDER_BUDGET_PROPERTY)
          } else {
            System.setProperty(PlaygroundAndroidRenderService.RENDER_BUDGET_PROPERTY, previous)
          }
        }
      }
    }
}

private val json = Json { ignoreUnknownKeys = true }

private fun snippet(
  previewId: String = "com.example.SnippetKt.AndroidPreview",
  workDir: String = "/work",
) =
  PlaygroundTokenStore.PlaygroundSnippet(
    mode = PlaygroundMode.ANDROID,
    workDir = workDir.toPath(),
    classesDir = "$workDir/classes".toPath(),
    classpath = listOf("/catalog/app.jar".toPath(), "$workDir/classes".toPath()),
    moduleName = "playground-android",
    previewId = previewId,
  )
