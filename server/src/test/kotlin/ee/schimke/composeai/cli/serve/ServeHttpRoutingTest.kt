package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.daemon.protocol.PreviewOverrideValue
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.RemoteComposePlayerKind
import ee.schimke.composeai.daemon.protocol.RemoteNamedValue
import ee.schimke.composeai.daemon.protocol.StreamCodec
import ee.schimke.composeai.daemon.protocol.StreamFrameParams
import ee.schimke.composeai.data.overrides.PreviewOverrideDeclaration
import ee.schimke.composeai.data.overrides.PreviewOverrideType
import ee.schimke.composeai.data.overrides.PreviewOverridesPayload
import ee.schimke.composeai.data.remotecompose.RemoteComposeDeclarationsPayload
import ee.schimke.composeai.data.remotecompose.RemoteComposeKnobDeclaration
import ee.schimke.composeai.remotecompose.json.RemoteComposeJson
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * End-to-end routing check for [ServeHttpServer]: a real embedded server fronting two static
 * [ServeBundleHost] sessions. Covers the `?session=` and path (`/<system>/…`) forms, and that the
 * constant routes (`/healthz`, `/readyz`, `/version`) outscore the `/{system}` catch-all. Runs
 * public so assertions are about routing, not auth ([ServeAuthTest]).
 */
val ServeHttpRoutingTest by testSuite {
  testFixture {
    object {
      val refreshes = mutableListOf<String>()

      @Volatile var blockRefresh = false

      val refreshStarted = CountDownLatch(1)

      val releaseRefresh = CountDownLatch(1)

      val ordinaryBurstHostRenders = AtomicInteger()

      val leasedBurstHostRenders = AtomicInteger()

      val burstHost =
        object : ServeHost {
          override val previews = listOf(ServePreview(previewId, previewId))
          override val label = "burst"
          override val declaredThemes = listOf(ServeTheme("Brand", "com.example.Brand"))
          override val themeRenderBurstCapacity = 5

          override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome {
            ordinaryBurstHostRenders.incrementAndGet()
            return RenderOutcome.Ok(png())
          }

          override fun renderLeased(
            previewId: String,
            overrides: PreviewOverrides,
          ): RenderOutcome {
            leasedBurstHostRenders.incrementAndGet()
            return RenderOutcome.Ok(png())
          }

          override fun subscribeStream(
            previewId: String,
            overrides: PreviewOverrides,
            codec: StreamCodec?,
            maxFps: Int?,
            onUnavailable: ((String) -> Unit)?,
            onFrame: (StreamFrameParams) -> Unit,
          ): StreamHandle? = null

          override fun activeStreamCount(): Int = 0

          override fun close() {}
        }

      /**
       * A session whose live lane exists but can't serve right now, so an override-bearing render
       * falls back to the baked PNG, which ignores the override.
       */
      val liveDownHost =
        object : ServeHost {
          override val previews = listOf(ServePreview(previewId, previewId))
          override val label = "live-down"
          override val canRenderOverrides = true

          override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
            RenderOutcome.Ok(png(), RenderOutcome.Generation.BAKED)

          override fun subscribeStream(
            previewId: String,
            overrides: PreviewOverrides,
            codec: StreamCodec?,
            maxFps: Int?,
            onUnavailable: ((String) -> Unit)?,
            onFrame: (StreamFrameParams) -> Unit,
          ): StreamHandle? = null

          override fun activeStreamCount(): Int = 0

          override fun close() {}
        }

      /**
       * [liveDownHost]'s Remote Compose twin: same transient state, on a preview replayed from a
       * captured `ir/<id>.rc`. Being replayed doesn't make a transient fallback terminal: only the
       * axes in [CatalogLiveRouting.irReplayDroppedOverrideNames] are (a `409` would permanently
       * disable the viewer's lane).
       */
      val liveDownRcHost =
        object : ServeHost {
          override val previews = listOf(ServePreview(previewId, previewId))
          override val label = "live-down-rc"
          override val canRenderOverrides = true

          override fun remoteComposeDoc(previewId: String): ByteArray? = rcDocBytes

          // This session can name its baked pixels' player; stated explicitly since the interface
          // default is "cannot say".
          override fun bakedRcPlayer(previewId: String): RemoteComposePlayerKind? =
            RemoteComposePlayerKind.EMBEDDED

          override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
            RenderOutcome.Ok(png(), RenderOutcome.Generation.BAKED)

          override fun subscribeStream(
            previewId: String,
            overrides: PreviewOverrides,
            codec: StreamCodec?,
            maxFps: Int?,
            onUnavailable: ((String) -> Unit)?,
            onFrame: (StreamFrameParams) -> Unit,
          ): StreamHandle? = null

          override fun activeStreamCount(): Int = 0

          override fun close() {}
        }

      /**
       * [liveDownRcHost] plus the catalog's published `rc-compare` staging. The daemon never
       * serves, so any published bytes answered here came without a renderer.
       */
      val rcPublishedHost =
        object : ServeHost {
          override val previews = listOf(ServePreview(previewId, previewId))
          override val label = "rc-published"
          override val canRenderOverrides = true

          override fun remoteComposeDoc(previewId: String): ByteArray? = rcDocBytes

          // This session can name its baked pixels' player; stated explicitly since the interface
          // default is "cannot say".
          override fun bakedRcPlayer(previewId: String): RemoteComposePlayerKind? =
            RemoteComposePlayerKind.EMBEDDED

          override fun rcCompare(): RcCompareManifest =
            RcCompareManifest(
              lanes =
                listOf(
                  RcCompareLane("embedded", "AndroidX Embedded", "emb"),
                  RcCompareLane("cmp-jvm", "rc-player JVM", "jvm"),
                ),
              rows =
                listOf(
                  RcCompareRow(
                    previewId = previewId,
                    width = 3,
                    height = 3,
                    lanes =
                      mapOf(
                        "embedded" to RcCompareCell(rendered = true, render = "embedded/0.png"),
                        "cmp-jvm" to RcCompareCell(rendered = true, render = "cmp-jvm/0.png"),
                      ),
                  ),
                ),
            )

          override fun rcCompareImage(name: String): ByteArray? =
            if (name == "embedded/0.png" || name == "cmp-jvm/0.png") publishedPng() else null

          override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
            RenderOutcome.Ok(png(), RenderOutcome.Generation.BAKED)

          /**
           * Local baked pixels, answered without consulting the overrides, like a real bundle host.
           * That is why the published lane must be consulted first (see the ordering test).
           */
          override fun bakedRender(
            previewId: String,
            overrides: PreviewOverrides,
          ): RenderOutcome.Ok? = RenderOutcome.Ok(png(), RenderOutcome.Generation.BAKED)

          override fun subscribeStream(
            previewId: String,
            overrides: PreviewOverrides,
            codec: StreamCodec?,
            maxFps: Int?,
            onUnavailable: ((String) -> Unit)?,
            onFrame: (StreamFrameParams) -> Unit,
          ): StreamHandle? = null

          override fun activeStreamCount(): Int = 0

          override fun close() {}
        }

      /** An author-declared string knob, carried into the bundle as an `overrides.json` sidecar. */
      val labelKnob =
        PreviewOverrideDeclaration(
          key = "label",
          type = PreviewOverrideType.STRING,
          label = "Label",
          default = PreviewOverrideValue.StringValue("Tap me"),
        )

      /**
       * A declared Remote Compose knob, carried into the bundle as a `remotecompose.json` sidecar.
       */
      val rcColorKnob =
        RemoteComposeKnobDeclaration("shaderColor", RemoteNamedValue.ColorValue("#FF7DE2FF"))

      /**
       * A real Remote Compose document carried as `ir/<id>.rc`, since `GET /render/<id>.rc.json`
       * inflates it. Compiled here so assertions read against the source (`bg` is why a
       * `ColorConstant` appears).
       */
      val rcDocBytes =
        RemoteComposeJson.compile(
          """
          {
            "header": { "width": 100, "height": 100, "contentDescription": "routing fixture" },
            "resources": { "colors": [ { "name": "bg", "value": "#FF102030" } ] },
            "root": [ { "box": { "modifiers": [ { "size": 100.0 }, { "background": "@colors.bg" } ] } } ]
          }
          """
            .trimIndent(),
        )

      /**
       * Past [PROJECTION_LIMIT], this suite's configured bound rather than the production 8 MB one,
       * so the fixture is a kilobyte instead of megabytes allocated per test method.
       */
      val oversizedDocument = ByteArray(PROJECTION_LIMIT + 1)

      val registry = ServeSessionRegistry(open = { null })

      val rcWasmDir =
        Files.createTempDirectory("routing-rc-wasm").toFile().also { dir ->
          dir.deleteOnExit()
          File(dir, "index.html").writeText("<html>cmp wasm</html>")
          File(dir, "rcPlayer.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d))
        }

      val server: ServeHttpServer by lazy {
        registry.register("default-mod", host = bundle("default-mod"), pinned = true)
        registry.register(
          "compose-m3",
          host =
            bundle(
              "compose-m3",
              "Compose Material 3",
              listOf(labelKnob),
              listOf(rcColorKnob),
              rcDoc = rcDocBytes,
              designReference = true,
              parityFeed = true,
              tagIndex = true,
              catalogVersion = "1.2.3",
            ),
          pinned = true,
        )
        registry.register(
          "spatial-view",
          host = bundle("spatial-view", spatial = true),
          pinned = true,
        )
        // A baked-only session carrying a degradation reason — reachable at /baked-only/… but
        // kept off
        // catalogSessions so the home-index test is unaffected. Exercises the /api/previews
        // surfacing.
        registry.register(
          "baked-only",
          host = bundle("baked-only", degradations = listOf(ServeDegradation.catalogBakedOnly())),
          pinned = true,
        )
        // A catalog whose background lane will stage a player comparison but hasn't yet (the only
        // shape
        // where `rcComparePending()` is true). Kept off `catalogSessions`.
        registry.register(
          "staging-rc",
          host = bundle("staging-rc", rcDoc = rcDocBytes, stagesRcCompare = true),
          pinned = true,
        )
        // A catalog whose `ir/<id>.rc` this server can't inflate (e.g. baked on a newer Remote
        // Compose
        // alpha). The `.rc` lane still serves the bytes; only the projection must answer. Kept
        // off
        // `catalogSessions`.
        registry.register(
          "broken-rc",
          host = bundle("broken-rc", rcDoc = notADocument),
          pinned = true,
        )
        // A document past the projection bound. Its bytes are never inflated, so they need not be
        // a
        // real document — the size check runs first, which is the property under test.
        registry.register(
          "huge-rc",
          host = bundle("huge-rc", rcDoc = oversizedDocument),
          pinned = true,
        )
        // A plain bundle (`--bundles` / upload shape): a `ServeBundleHost` without
        // `catalog.json`. Kept
        // off `catalogSessions`.
        registry.register(
          "plain-bundle",
          host = bundle("plain-bundle", isCatalog = false),
          pinned = true,
        )
        registry.register("burst", host = burstHost, pinned = true)
        registry.register("live-down", host = liveDownHost, pinned = true)
        registry.register("live-down-rc", host = liveDownRcHost, pinned = true)
        registry.register("rc-published", host = rcPublishedHost, pinned = true)
        registry.register("svg-catalog", host = svgBundle("svg-catalog"), pinned = true)
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = "unused-in-public",
            sessions = registry,
            defaultSessionId = "default-mod",
            isPublic = true,
            maxProjectableDocumentBytes = PROJECTION_LIMIT,
            rcPlayerWasmDir = rcWasmDir,
            catalogSessions = listOf("compose-m3"),
            // The unfurl tests send `X-Forwarded-Proto` the way the deployment's Caddy does.
            trustForwardedFor = true,
            catalogRefresh = { system, force ->
              refreshes += if (force) "$system!force" else system
              if (blockRefresh) {
                refreshStarted.countDown()
                releaseRefresh.await(5, TimeUnit.SECONDS)
              }
              CatalogRefreshResult.CURRENT
            },
          )
          .also { it.start() }
      }

      val client = OkHttpClient()

      fun get(path: String): Pair<Int, String> {
        val req = Request.Builder().url("http://127.0.0.1:${server.port}$path").build()
        client.newCall(req).execute().use { r ->
          return r.code to r.body.string()
        }
      }

      /** A `HEAD` for [path]: status plus the headers, which are the entire point of the method. */
      fun head(path: String): Pair<Int, okhttp3.Headers> {
        val req = Request.Builder().url("http://127.0.0.1:${server.port}$path").head().build()
        client.newCall(req).execute().use { r ->
          return r.code to r.headers
        }
      }

      /** [get], keeping the response headers — the baked-fallback signals ride there. */
      fun getFull(path: String): Triple<Int, String, okhttp3.Headers> {
        val req = Request.Builder().url("http://127.0.0.1:${server.port}$path").build()
        client.newCall(req).execute().use { r ->
          return Triple(r.code, r.body.string(), r.headers)
        }
      }

      /** [getFull] for a binary body — the published-raster lane is compared byte for byte. */
      fun getFullBytes(path: String): Triple<Int, ByteArray, okhttp3.Headers> {
        val req = Request.Builder().url("http://127.0.0.1:${server.port}$path").build()
        client.newCall(req).execute().use { r ->
          return Triple(r.code, r.body.bytes(), r.headers)
        }
      }

      fun post(path: String): Pair<Int, String> {
        val req =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}$path")
            .post(ByteArray(0).toRequestBody())
            .build()
        client.newCall(req).execute().use { r ->
          return r.code to r.body.string()
        }
      }

      /**
       * Poll `/readyz` until it latches ready (the prober renders off the request path), up to ~5s.
       */
      fun awaitReady(): Boolean {
        repeat(50) {
          if (get("/readyz") == 200 to "ready") return true
          Thread.sleep(100)
        }
        return false
      }

      fun tearDown() {
        server.stop()
        registry.close()
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      /**
       * `GET /tags/{name}`, the published element tag index. All three fixture shapes must survive
       * the wire.
       */
      test("the tag index lane serves one preview's published index, on both session forms") {
        for (path in
          listOf(
            "/compose-m3/tags/$previewId",
            "/compose-m3/tags/$previewId.json",
            "/tags/$previewId?session=compose-m3",
          )) {
          val (code, body) = get(path)
          assertEquals(200, code, "$path: $body")
          val payload = Json.parseToJsonElement(body).jsonObject
          assertEquals(previewId, payload["previewId"]?.jsonPrimitive?.content, path)
          val tags = payload["tags"]!!.jsonObject
          assertEquals(setOf("glyph", "plain-marker", "row"), tags.keys, path)
          val glyph = tags["glyph"]!!.jsonObject
          assertEquals(1, glyph["count"]?.jsonPrimitive?.content?.toInt(), path)
          // The plane must be named on every entry and reach the browser.
          assertEquals(
            ServeSemanticsTags.RENDER_PIXELS,
            glyph["space"]?.jsonPrimitive?.content,
            path,
          )
          assertEquals(18, glyph["bounds"]!!.jsonObject["x"]?.jsonPrimitive?.content?.toInt(), path)
          // Absent bounds are absent, not zeroed: a zero-area rectangle is a box a gate would
          // measure
          // against, and this tag has none.
          assertTrue(
            tags["plain-marker"]!!.jsonObject["bounds"].let {
              it == null || it.toString() == "null"
            },
            path,
          )
          assertEquals(2, tags["row"]!!.jsonObject["count"]?.jsonPrimitive?.content?.toInt(), path)
        }
      }

      test("a preview whose id ends in json keeps its own index rather than another preview's") {
        // Preview ids are arbitrary path-segment data; stripping `.json` unconditionally could 404
        // or
        // serve another preview's index.
        val host =
          object : ServeHost {
            override val previews =
              listOf(
                ServePreview("com.example.Red", "Red"),
                ServePreview("com.example.Red.json", "J"),
              )
            override val label = "dotted"

            // This lane never renders — it reads a published file — so the required member is a
            // stub.
            override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
              RenderOutcome.NotFound

            override fun subscribeStream(
              previewId: String,
              overrides: PreviewOverrides,
              codec: StreamCodec?,
              maxFps: Int?,
              onUnavailable: ((String) -> Unit)?,
              onFrame: (StreamFrameParams) -> Unit,
            ): StreamHandle? = null

            override fun activeStreamCount(): Int = 0

            override fun close() {}

            override fun tagIndexForPreview(previewId: String) =
              when (previewId) {
                "com.example.Red" -> mapOf("plain" to ServeSemanticsTags.TagEntry(count = 1))
                "com.example.Red.json" -> mapOf("dotted" to ServeSemanticsTags.TagEntry(count = 1))
                else -> emptyMap()
              }
          }
        registry.register("dotted", host = host, pinned = true)
        fun tagsOf(path: String): Set<String> {
          val (code, body) = get(path)
          assertEquals(200, code, "$path: $body")
          return Json.parseToJsonElement(body).jsonObject["tags"]!!.jsonObject.keys
        }
        // Verbatim wins: the id really ending in `.json` gets its own entry, not
        // `com.example.Red`'s.
        assertEquals(setOf("dotted"), tagsOf("/dotted/tags/com.example.Red.json"))
        // And the alias still resolves where no preview claims the literal name.
        assertEquals(setOf("plain"), tagsOf("/dotted/tags/com.example.Red"))
      }

      test("a session that publishes no index answers an empty one, and an unknown preview 404s") {
        // "No tags" and "cannot tell you" are different answers.
        val (code, body) = get("/default-mod/tags/$previewId")
        assertEquals(200, code, body)
        assertEquals(0, Json.parseToJsonElement(body).jsonObject["tags"]!!.jsonObject.size)
        assertEquals(404, get("/compose-m3/tags/com.example.NotHere").first)
      }

      test("constant top-level routes still win over the system catch-all") {
        assertEquals(200 to "ok", get("/healthz"))
        val (code, body) = get("/version")
        assertEquals(200, code)
        assertTrue(body.contains("compose-preview-serve/version/v1"), "version json: $body")
      }

      /**
       * The site icons at the three well-known paths (link unfurlers probe `/favicon.ico`).
       * Constant first segments must outscore the `/{system}` catch-all.
       */
      for ((path, contentType) in
        listOf(
          ServeSiteIcon.SVG_PATH to "image/svg+xml",
          ServeSiteIcon.ICO_PATH to "image/vnd.microsoft.icon",
          ServeSiteIcon.APPLE_TOUCH_PATH to "image/png",
        )) {
        test("the site icon routes are served and outscore the system catch-all: $path") {
          val (code, _, headers) = getFull(path)
          assertEquals(200, code, "$path should be served")
          assertTrue(
            headers["Content-Type"].orEmpty().startsWith(contentType),
            "$path content type: ${headers["Content-Type"]}",
          )
          assertTrue(headers["ETag"].orEmpty().isNotEmpty(), "$path carries an ETag")
        }
      }

      /**
       * The notification badge is cached like the other icons (a day, content ETag, 304), since the
       * push worker names it on every notification.
       */
      test("the badge icon is served with the site icons' caching") {
        val (code, bytes, headers) = getFullBytes(ServeSiteIcon.BADGE_PATH)
        assertEquals(200, code)
        assertTrue(bytes.contentEquals(ServeSiteIcon.badgeIcon.bytes), "serves the baked badge")
        assertTrue(headers["Content-Type"].orEmpty().startsWith("image/png"), "$headers")
        assertEquals("public, max-age=86400", headers["Cache-Control"])
        val etag = headers["ETag"].orEmpty()
        assertEquals(ServeSiteIcon.badgeIcon.etag, etag)

        val revalidated =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.port}${ServeSiteIcon.BADGE_PATH}")
                .header("If-None-Match", etag)
                .build(),
            )
            .execute()
        revalidated.use { assertEquals(304, it.code) }
      }

      /** The unfurl card lane: resolved purely by content hash, so an unknown name is a 404. */
      test("the social card lane serves a drawn card and refuses an unknown one") {
        val home = get("/")
        assertEquals(200, home.first)
        val cardPath =
          assertNotNull(
            Regex("<meta property=\"og:image\" content=\"[^\"]*(/social/[0-9a-f]+\\.png)\">")
              .find(home.second)
              ?.groupValues
              ?.get(1),
            "the front door advertises a drawn card: ${home.second.take(2000)}",
          )

        val (code, _, headers) = getFull(cardPath)
        assertEquals(200, code)
        assertTrue(
          headers["Content-Type"].orEmpty().startsWith("image/png"),
          "${headers["Content-Type"]}",
        )

        assertEquals(404, get("/social/0000000000000000.png").first)
      }

      /** The front door declares the card's real size, at the large-image unfurl aspect. */
      test("the front door declares a card shaped like a large-image unfurl") {
        val (code, body) = get("/")

        assertEquals(200, code)
        assertTrue(
          body.contains("<meta property=\"og:image:width\" content=\"1200\">"),
          body.take(2000),
        )
        assertTrue(
          body.contains("<meta property=\"og:image:height\" content=\"630\">"),
          body.take(2000),
        )
        assertTrue(
          body.contains("<meta name=\"twitter:card\" content=\"summary_large_image\">"),
          body.take(2000),
        )
      }

      test("catalog refresh supports path and query session routes") {
        assertEquals(200 to "{\"status\":\"current\"}", post("/compose-m3/refresh"))
        assertEquals(200 to "{\"status\":\"current\"}", post("/refresh?session=compose-m3"))
        assertEquals(listOf("compose-m3", "compose-m3"), refreshes)
      }

      test("forcing a refresh is refused on a public server with no admin token") {
        // A `--public` server with no admin token authorizes everyone to browse. An ordinary
        // refresh is
        // safe (it short-circuits on an unchanged head), but forcing isn't, so with no admin
        // credential
        // `force` is unavailable entirely.
        assertEquals(404, post("/compose-m3/refresh?force=1").first)
        assertEquals(404, post("/refresh?session=compose-m3&force=1").first)
        assertTrue(refreshes.isEmpty(), "a refused force must do no remote work: $refreshes")

        // Anything other than an explicit 1 is an ordinary refresh, which stays open.
        assertEquals(200 to "{\"status\":\"current\"}", post("/compose-m3/refresh?force=0"))
        assertEquals(listOf("compose-m3"), refreshes)
      }

      test("theme burst lease routes deny hosts that only support serial rendering") {
        assertEquals(409, post("/compose-m3/api/theme-render-lease").first)
        assertEquals(409, post("/api/theme-render-lease?session=compose-m3").first)
        assertEquals(400, post("/compose-m3/api/theme-render-lease/release").first)
      }

      test("a valid theme lease routes the render through the leased host lane") {
        val (grantCode, grantBody) = post("/burst/api/theme-render-lease")
        assertEquals(200, grantCode)
        val lease =
          Json.parseToJsonElement(grantBody).jsonObject.getValue("lease").jsonPrimitive.content

        val (renderCode, _) =
          get(
            "/burst/render/$previewId.png" + "?themeProvider=com.example.Brand&_themeLease=$lease",
          )

        assertEquals(200, renderCode)
        assertEquals(1, leasedBurstHostRenders.get())
        assertEquals(0, ordinaryBurstHostRenders.get())
      }

      /**
       * A pure declared-theme render is a fixed answer to a fixed URL, so the browser may cache it
       * rather than re-fetch on every chip toggle.
       */
      test("a pure declared-theme render is cacheable while a made-to-order one is not") {
        val (themed, _, themedHeaders) =
          getFullBytes("/burst/render/$previewId.png?themeProvider=com.example.Brand")
        assertEquals(200, themed)
        assertEquals(
          "public, max-age=300, stale-while-revalidate=3600",
          themedHeaders["Cache-Control"],
        )

        // Everything genuinely made to order keeps `no-store`: these pixels reflect no published
        // bytes
        // and belong in nobody's cache.
        for (query in listOf("?fontScale=1.5", "?themeProvider=com.example.Brand&fontScale=1.5")) {
          val (code, _, headers) = getFullBytes("/burst/render/$previewId.png$query")
          assertEquals(200, code, query)
          assertEquals("no-store", headers["Cache-Control"], query)
        }
      }

      test("a theme render whose lease has gone falls back to the serial lane, it is not refused") {
        // A render carrying a reaped claim token is treated like one with no token (rendered
        // serially),
        // rather than a `429` no retry could satisfy.
        val (renderCode, _) =
          get(
            "/burst/render/$previewId.png" + "?themeProvider=com.example.Brand&_themeLease=reaped",
          )

        assertEquals(200, renderCode)
        assertEquals(1, ordinaryBurstHostRenders.get(), "served by the unleased lane")
        assertEquals(0, leasedBurstHostRenders.get())
      }

      /**
       * A validated override that could not be applied must not return `200 image/png` with the
       * un-overridden snapshot, which would read as "this override changes nothing".
       */
      test("an override a static session cannot apply is refused, not answered with baked pixels") {
        val (plainCode, plainBody, plainHeaders) = getFull("/default-mod/render/$previewId.png")
        assertEquals(200, plainCode)
        assertTrue(plainBody.isNotEmpty(), "the un-overridden request still serves baked pixels")
        assertEquals("baked", plainHeaders[ServeHttpServer.GENERATION_HEADER])
        assertEquals(null, plainHeaders[ServeHttpServer.DROPPED_OVERRIDES_HEADER])

        // 409, not 503: a static bundle has no live lane at all, so retrying can never help.
        val (code, body, headers) = getFull("/default-mod/render/$previewId.png?fontScale=2.0")
        assertEquals(409, code)
        assertEquals("fontScale", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        assertTrue(body.contains("override not applied: fontScale"), "body names the param: $body")
      }

      test("every override kind agrees — uiMode and knobs are refused like fontScale") {
        assertEquals(409, get("/default-mod/render/$previewId.png?uiMode=dark").first)
        val (_, _, knobHeaders) =
          getFull("/compose-m3/render/$previewId.png?knob.label=Hi&fontScale=1.5")
        assertEquals("fontScale,knob.label", knobHeaders[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        // An unrecognised param is not an override, so it still serves the snapshot (unchanged).
        assertEquals(200, get("/default-mod/render/$previewId.png?zzzBogusParam=1").first)
      }

      /**
       * The vector lane drops overrides like the raster one (its SVG was exported at discovery-time
       * axes), so it refuses the same way.
       */
      test("the svg lane refuses an override it cannot apply, and marks an accepted fallback") {
        val (plainCode, plainBody, plainHeaders) = getFull("/svg-catalog/render/$previewId.svg")
        assertEquals(200, plainCode)
        assertTrue(plainBody.contains("<svg"), "the un-overridden request serves the baked vector")
        assertEquals("baked", plainHeaders[ServeHttpServer.GENERATION_HEADER])
        assertEquals(null, plainHeaders[ServeHttpServer.DROPPED_OVERRIDES_HEADER])

        val (code, body, headers) = getFull("/svg-catalog/render/$previewId.svg?fontScale=2.0")
        assertEquals(409, code)
        assertEquals("fontScale", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        assertTrue(body.contains("override not applied: fontScale"), "body names the param: $body")

        val (okCode, okBody, okHeaders) =
          getFull("/svg-catalog/render/$previewId.svg?fontScale=2.0&fallback=baked")
        assertEquals(200, okCode)
        assertEquals(plainBody, okBody, "the opted-in fallback is the baked vector")
        assertEquals(
          ServeHttpServer.RENDER_BAKED_FALLBACK,
          okHeaders[ServeHttpServer.RENDER_HEADER],
          "the fallback vector says it is one",
        )
        assertEquals("fontScale", okHeaders[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
      }

      /**
       * `?exploded=1` is a presentation of the vector export, not a render override: it works on a
       * fully static catalog and is not reported as dropped.
       */
      test("the svg lane serves an exploded view of the baked vector") {
        val (flatCode, flat, _) = getFull("/svg-catalog/render/$previewId.svg")
        assertEquals(200, flatCode)
        assertFalse(flat.contains("cp-exploded-plane"), "the default lane is unchanged")

        val (code, body, headers) = getFull("/svg-catalog/render/$previewId.svg?exploded=1")
        assertEquals(200, code)
        assertEquals(
          null,
          headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER],
          "a view axis is not an override the baked lane has to refuse",
        )
        assertTrue(body.contains("data-exploded=\"true\""), "served exploded: $body")
        // Card and Text paint; the structural-only frame depth is retained in context, not emitted
        // as
        // a full-size empty sheet.
        assertEquals(2, Regex("class=\"cp-exploded-plane\"").findAll(body).count())
        assertTrue(body.contains("data-layers=\"Card\""))

        // The knobs reshape the same bytes without a re-render. `explodeDepth=1` folds everything
        // below
        // the first level together, so the stack loses a plane.
        val (_, shallow, _) =
          getFull("/svg-catalog/render/$previewId.svg?exploded=1&explodeDepth=1")
        assertEquals(1, Regex("class=\"cp-exploded-plane\"").findAll(shallow).count())
        // An out-of-range or unparseable knob falls back to the default rather than 400ing a link.
        val (bogusCode, bogus, _) =
          getFull("/svg-catalog/render/$previewId.svg?exploded=1&explodeTilt=nope&explodeDepth=999")
        assertEquals(200, bogusCode)
        assertEquals(2, Regex("class=\"cp-exploded-plane\"").findAll(bogus).count())

        // An extreme separation is clamped: past ~2.1e6 the canvas numbers stop surviving
        // formatting.
        val (hugeCode, huge, _) =
          getFull("/svg-catalog/render/$previewId.svg?exploded=1&explodeGap=3000000")
        assertEquals(200, hugeCode)
        assertEquals(2, Regex("class=\"cp-exploded-plane\"").findAll(huge).count())
        val height =
          Regex("<svg[^>]*\\bheight=\"([\\d.]+)\"").find(huge)!!.groupValues[1].toDouble()
        assertTrue(height < 10_000, "the stack is bounded, not 3 million units tall: $height")
      }

      /** `?exploded=0` is the explicit off state a bookmarked URL can carry; it changes nothing. */
      test("the svg lane leaves an explicitly disabled exploded view flat") {
        val (_, flat, _) = getFull("/svg-catalog/render/$previewId.svg")
        val (code, body, _) = getFull("/svg-catalog/render/$previewId.svg?exploded=0")
        assertEquals(200, code)
        assertEquals(flat, body)
      }

      /**
       * Storybook isolation pages feed PNG-diffing tools and story args use the same override
       * params, so they refuse too; the page has no room for another signal, hence the status.
       */
      test("the storybook iframe lanes refuse a dropped override") {
        assertEquals(200, get("/compose-m3/iframe.html?id=$previewId").first)
        val (code, _, headers) = getFull("/compose-m3/iframe.html?id=$previewId&fontScale=2.0")
        assertEquals(409, code)
        assertEquals("fontScale", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])

        assertEquals(200, get("/svg-catalog/iframe.html?id=$previewId&format=svg").first)
        val (svgCode, _, svgHeaders) =
          getFull("/svg-catalog/iframe.html?id=$previewId&format=svg&fontScale=2.0")
        assertEquals(409, svgCode)
        assertEquals("fontScale", svgHeaders[ServeHttpServer.DROPPED_OVERRIDES_HEADER])

        // The opt-in still works here: the page is served, marked as carrying baked bytes.
        val (okCode, _, okHeaders) =
          getFull("/compose-m3/iframe.html?id=$previewId&fontScale=2.0&fallback=baked")
        assertEquals(200, okCode)
        assertEquals(
          ServeHttpServer.RENDER_BAKED_FALLBACK,
          okHeaders[ServeHttpServer.RENDER_HEADER],
        )
      }

      /**
       * Every rendered page carries the [ServePagePolicy] policy; non-pages don't. The Storybook
       * story render omits `frame-ancestors` because it is framed cross-origin by design.
       */
      test("html pages carry the content policy and other responses do not") {
        for (path in
          listOf(
            "/",
            "/compose-m3/",
            "/compose-m3/p/$previewId",
            "/playground",
            "/nope-not-a-page",
          )) {
          val (_, _, headers) = getFull(path)
          assertTrue(headers["Content-Type"].orEmpty().startsWith("text/html"), "$path is a page")
          val policy = assertNotNull(headers[ServePagePolicy.HEADER], "$path has no policy")
          assertFalse(policy.contains("unsafe-eval"), "$path: $policy")
          assertTrue(policy.contains("object-src 'none'"), "$path: $policy")
          assertTrue(policy.contains("base-uri 'self'"), "$path: $policy")
          assertTrue(policy.contains("frame-ancestors 'self'"), "$path: $policy")
        }

        val (storyCode, _, story) = getFull("/compose-m3/iframe.html?id=$previewId")
        assertEquals(200, storyCode)
        val storyPolicy = assertNotNull(story[ServePagePolicy.HEADER])
        assertFalse(storyPolicy.contains("frame-ancestors"), storyPolicy)
        assertFalse(storyPolicy.contains("unsafe-eval"), storyPolicy)

        for (path in listOf("/version", "/healthz", "/compose-m3/render/$previewId.png")) {
          val (code, _, headers) = getFullBytes(path)
          assertEquals(200, code, path)
          assertNull(headers[ServePagePolicy.HEADER], "$path is not a page")
        }
      }

      test("a live lane that is merely unavailable answers 503 with a retry hint") {
        val (code, body, headers) = getFull("/live-down/render/$previewId.png?fontScale=2.0")
        assertEquals(503, code)
        assertEquals("2", headers["Retry-After"])
        assertEquals("fontScale", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        assertTrue(body.contains("retry shortly"), "body offers a retry: $body")
      }

      /**
       * A replayed preview whose daemon is merely cold gets the same `503` as a recomposing one,
       * including `rcPlayer`, which the replay path reads. A `409` would tell the viewer to stop
       * asking.
       */
      for (query in
        listOf(
          "rcPlayer=androidx-view",
          "rcPlayer=java",
          "rcPlayer=cmp-android",
          "fontScale=2.0",
          "uiMode=dark",
        )) {
        test("a cold replayed preview is 503, not a terminal refusal — the axis decides: $query") {
          val (code, body, headers) = getFull("/live-down-rc/render/$previewId.png?$query")
          assertEquals(503, code, "$query is retryable on a replayed preview")
          assertEquals("2", headers["Retry-After"], "$query offers a retry")
          assertTrue(body.contains("retry shortly"), "$query body offers a retry: $body")
          assertEquals(
            query.substringBefore('='),
            headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER],
            "$query is still named as un-applied",
          )
        }
      }

      /**
       * ...the embedded player is answered from the snapshot even with the daemon down, so a bare
       * browse and `?rcPlayer=androidx-embedded` agree on every host.
       */
      test("a cold daemon still answers the embedded player, from the baked capture") {
        val bare = getFullBytes("/live-down-rc/render/$previewId.png")
        val (code, body, headers) =
          getFullBytes("/live-down-rc/render/$previewId.png?rcPlayer=androidx-embedded")
        assertEquals(200, code, "the snapshot answers it; no daemon needed")
        assertEquals("baked", headers[ServeHttpServer.GENERATION_HEADER])
        assertEquals(
          null,
          headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER],
          "nothing was dropped — the baked capture is exactly what was asked for",
        )
        assertContentEquals(bare.second, body, "identical to the bare browse")
      }

      /**
       * An axis a replay can never honour stays a terminal `409`: `localeTag` resolved at capture
       * and `RemoteContext` has no locale.
       */
      test("an axis no replay can honour stays a terminal 409 on the same host") {
        val (code, body, headers) = getFull("/live-down-rc/render/$previewId.png?localeTag=ar")
        assertEquals(409, code)
        assertEquals(null, headers["Retry-After"], "a terminal refusal offers no retry")
        assertEquals("localeTag", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        assertTrue(body.contains("can never apply"), "body explains the finality: $body")
      }

      /**
       * Mixed: one terminal axis makes the response terminal (no `Retry-After` loop). The message
       * names only the hopeless axis; the header names everything un-applied.
       */
      test("one terminal axis makes the whole refusal terminal, and names itself") {
        val (code, body, headers) =
          getFull("/live-down-rc/render/$previewId.png?localeTag=ar&rcPlayer=java")
        assertEquals(409, code)
        assertEquals("localeTag,rcPlayer", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        assertTrue(
          body.contains("override not applied: localeTag —"),
          "names the hopeless axis: $body",
        )
        assertFalse(body.contains("rcPlayer"), "does not blame the retryable axis: $body")
      }

      /** The opt-in still works on the replay lane, and still marks the pixels as a fallback. */
      test("fallback=baked works on a replayed preview too") {
        val (code, _, headers) =
          getFull("/live-down-rc/render/$previewId.png?rcPlayer=java&fallback=baked")
        assertEquals(200, code)
        assertEquals(ServeHttpServer.RENDER_BAKED_FALLBACK, headers[ServeHttpServer.RENDER_HEADER])
        assertEquals("rcPlayer", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
      }

      /**
       * A Remote Compose viewer on its default player is answered from the published parity
       * staging, with no renderer (this daemon never serves, so a `200` can only come from
       * staging). The baked PNG is only interchangeable when it happens to be the same player,
       * which routing must not rely on.
       */
      for (query in listOf("rcPlayer=cmp-jvm")) {
        test("a bare player selection is served from the published parity staging: $query") {
          val published = publishedPng()
          // androidx-embedded is NOT in this list: baked is already that player's capture, so it is
          // answered from baked rather than from the staged `embedded` column. See the test below.

          val (code, body, headers) = getFullBytes("/rc-published/render/$previewId.png?$query")
          assertEquals(200, code, "$query is answered")
          assertContentEquals(published, body, "$query serves the published raster")
          assertEquals("rc-published", headers[ServeHttpServer.GENERATION_HEADER])
          assertEquals(
            null,
            headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER],
            "the player WAS applied, so nothing is reported dropped",
          )
          // Published bytes cache like published bytes; the compare wall points a cell per row at
          // this
          // lane.
          assertEquals(
            "public, max-age=300, stale-while-revalidate=3600",
            headers["Cache-Control"],
            "$query is as cacheable as the bare render it is the player-selected twin of",
          )
        }
      }

      /**
       * The same replay on a token-gated box is cacheable but `private`: the URLs carry `?token=`
       * so they must not reach a shared cache, but `no-store` would defeat the browser's own cache
       * for every wall cell. Only the bare replay is affected; an ordinary browse stays `no-store`.
       */
      test("a bare player selection is privately cacheable on a token-gated box") {
        val gatedRegistry = ServeSessionRegistry(open = { null })
        gatedRegistry.register("rc-published", host = rcPublishedHost, pinned = true)
        val gated =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "t0ken",
              sessions = gatedRegistry,
              defaultSessionId = "rc-published",
              isPublic = false,
            )
            .also { it.start() }
        try {
          fun cacheControl(query: String): String? {
            val req =
              Request.Builder()
                .url("http://127.0.0.1:${gated.port}/rc-published/render/$previewId.png?$query")
                .build()
            return client.newCall(req).execute().use { r ->
              assertEquals(200, r.code, query)
              r.header("Cache-Control")
            }
          }
          assertEquals(
            "private, max-age=300, stale-while-revalidate=3600",
            cacheControl("token=t0ken&rcPlayer=cmp-jvm"),
          )
          assertEquals("no-store", cacheControl("token=t0ken"), "an ordinary browse is unchanged")
        } finally {
          gated.stop()
          gatedRegistry.close()
        }
      }

      /**
       * `swift-appkit` is a subprocess lane like `cmp-jvm`, never a daemon override, and there is
       * no published column to replay: it either renders through `rc-swift-render` or says why not.
       * Its SVG export is refused outright, since AppKit has none.
       */
      test("the swift-appkit lane is routed to its own renderer, PNG only") {
        val (svgCode, svgBody) =
          getFull("/rc-published/render/$previewId.svg?rcPlayer=swift-appkit")
        assertEquals(404, svgCode)
        assertTrue(svgBody.contains("PNG only"), svgBody)
        // This host carries the document but no render spec, so the lane has nothing to size
        // against.
        val (code, body) = getFull("/rc-published/render/$previewId.png?rcPlayer=swift-appkit")
        assertEquals(404, code)
        assertEquals("no swift-appkit render for this preview", body)
      }

      test("the rust-gpui lane is routed to its own renderer, PNG only") {
        val (svgCode, svgBody) = getFull("/rc-published/render/$previewId.svg?rcPlayer=rust-gpui")
        assertEquals(404, svgCode)
        assertTrue(svgBody.contains("PNG only"), svgBody)
        val (code, body) = getFull("/rc-published/render/$previewId.png?rcPlayer=rust-gpui")
        assertEquals(404, code)
        assertEquals("no rust-gpui render for this preview", body)
      }

      /**
       * A bare browse and `?rcPlayer=androidx-embedded` are the same request and must return the
       * same bytes. The staged `embedded` column is a different render (vendored player under
       * Robolectric, for comparison), whereas baked is the androidx-embedded capture itself.
       */
      test("androidx-embedded is answered from baked, not from the staged embedded column") {
        val bare = getFullBytes("/rc-published/render/$previewId.png")
        assertEquals(200, bare.first)
        assertEquals("baked", bare.third[ServeHttpServer.GENERATION_HEADER])

        for (query in listOf("rcPlayer=androidx-embedded", "rcPlayer=embedded")) {
          val (code, body, headers) = getFullBytes("/rc-published/render/$previewId.png?$query")
          assertEquals(200, code, "$query is answered")
          assertEquals(
            "baked",
            headers[ServeHttpServer.GENERATION_HEADER],
            "$query takes the baked artifact, which is already this player's capture",
          )
          assertContentEquals(body, bare.second, "$query is byte-identical to the bare browse")
          // …and the staged column really is a different artifact, so this asserts something.
          assertFalse(
            body.contentEquals(publishedPng()),
            "the staged embedded raster is distinguishable from baked",
          )
        }
      }

      /**
       * The safety condition: anything beyond the player selection asks for pixels the parity run
       * never drew, so it routes to the renderer (here the un-served daemon, hence a refusal).
       */
      for (query in
        listOf(
          "rcPlayer=androidx-embedded&fontScale=2.0",
          "rcPlayer=androidx-embedded&knob.label=Hi",
          "rcPlayer=androidx-embedded&localeTag=ar",
        )) {
        test(
          "a player selection with any other override does not take the published lane: $query",
        ) {
          val (code, _, headers) = getFull("/rc-published/render/$previewId.png?$query")
          assertNotEquals(200, code, "$query must not be answered from published bytes")
          assertNotEquals(
            "rc-published",
            headers[ServeHttpServer.GENERATION_HEADER],
            "$query did not take the published lane",
          )
          // …and it must not pick up the bare selection's cache lifetime either: these pixels DO
          // depend
          // on the request, which is the whole reason they are not answerable from published bytes.
          assertNotEquals(
            "public, max-age=300, stale-while-revalidate=3600",
            headers["Cache-Control"],
            "$query is made to order and must not be cached as a fixed answer",
          )
        }
      }

      /**
       * The published lane must be consulted before the baked snapshot, because `bakedRender`
       * ignores overrides; ordered second, the lane was dead code on every real host.
       */
      test("the published lane wins over baked pixels, which ignore the overrides") {
        val baked = getFullBytes("/rc-published/render/$previewId.png")
        assertEquals(200, baked.first)
        assertEquals("baked", baked.third[ServeHttpServer.GENERATION_HEADER])

        // Asked on cmp-jvm, where baked is another player's pixels; androidx-embedded has the
        // opposite
        // answer (see above).
        val (code, body, headers) =
          getFullBytes("/rc-published/render/$previewId.png?rcPlayer=cmp-jvm")
        assertEquals(200, code)
        assertEquals("rc-published", headers[ServeHttpServer.GENERATION_HEADER])
        assertContentEquals(
          publishedPng(),
          body,
          "the requested player's raster, not the baked PNG",
        )
        assertFalse(
          body.contentEquals(baked.second),
          "the two lanes are distinguishable, so this asserts something",
        )
      }

      /**
       * cmp-jvm reaches the published lane too; its short-circuit returns before the `cached`
       * chain's override parse, so it is caught there, avoiding a one-shot desktop JVM.
       */
      test("a bare cmp-jvm selection is served from the staging, not the subprocess") {
        val (code, body, headers) =
          getFullBytes("/rc-published/render/$previewId.png?rcPlayer=cmp-jvm")
        assertEquals(200, code)
        assertEquals("rc-published", headers[ServeHttpServer.GENERATION_HEADER])
        assertContentEquals(publishedPng(), body)

        // This path returns before the daemon lanes' cache decision, so it makes the same one.
        assertEquals(
          "public, max-age=300, stale-while-revalidate=3600",
          headers["Cache-Control"],
          "the staged raster caches like the published bytes it is",
        )

        // …and only when bare: anything more asks for pixels the parity run never drew.
        val (mixedCode, _, mixedHeaders) =
          getFull("/rc-published/render/$previewId.png?rcPlayer=cmp-jvm&fontScale=2.0")
        assertNotEquals("rc-published", mixedHeaders[ServeHttpServer.GENERATION_HEADER])
        assertNotEquals(200, mixedCode)
      }

      /**
       * `scroll=` is not an override, but a full-page capture is a different product the staged
       * raster can't answer. Both bare-player lanes exclude it: the short-circuit, and the cache
       * branch.
       */
      for (wire in listOf("cmp-jvm", "androidx-embedded")) {
        test("a scrolling capture is not a bare player selection, in either lane: $wire") {
          val (code, _, headers) =
            getFull("/rc-published/render/$previewId.png?rcPlayer=$wire&scroll=long")
          assertNotEquals(
            "rc-published",
            headers[ServeHttpServer.GENERATION_HEADER],
            "$wire + scroll must not be answered with the viewport raster",
          )
          assertNotEquals(
            "public, max-age=300, stale-while-revalidate=3600",
            headers["Cache-Control"],
            "$wire + scroll is made to order and must not be cached as a fixed answer",
          )
          assertNotEquals(200, code, "$wire + scroll routes to the renderer, which cannot serve it")
        }
      }

      /**
       * A host that can answer a player from published bytes must also offer it in its capability
       * list, or the viewer greys it out.
       */
      test("a staged player is advertised as enabled, not just answerable") {
        val (code, body) = get("/rc-published/p/$previewId")
        assertEquals(200, code)
        for (wire in listOf("androidx-embedded", "cmp-jvm")) {
          assertTrue(
            body.contains("<option value=\"rc:$wire\">"),
            "$wire is offered without a disabled attribute",
          )
          assertFalse(
            body.contains("<option value=\"rc:$wire\" disabled>"),
            "$wire is not greyed out",
          )
        }
        // …and the page opens on the embedded player rather than demoting to the JS canvas.
        assertTrue(
          body.contains("data-rc-default=\"androidx-embedded\""),
          "embedded is the default lane",
        )
        // The page reports which player the baked artifact carries, so the viewer drops
        // `?rcPlayer=`
        // for exactly that lane.
        assertTrue(
          body.contains("data-rc-baked-player=\"androidx-embedded\""),
          "the bare render names itself as androidx-embedded",
        )
        // A player nothing staged, and which no renderer here can produce, stays honestly
        // unavailable.
        assertTrue(
          body.contains("<option value=\"rc:androidx-view\" disabled>"),
          "unstaged androidx-view stays greyed",
        )
      }

      /** A lane the parity run staged nothing for falls through to the renderer, not to a 404. */
      test("an unstaged player falls through to the ordinary render path") {
        val (code, _, headers) =
          getFull("/rc-published/render/$previewId.png?rcPlayer=androidx-view")
        assertNotEquals("rc-published", headers[ServeHttpServer.GENERATION_HEADER])
        assertTrue(code == 503 || code == 409, "routed to the renderer, which cannot serve: $code")
      }

      test("fallback=baked opts back into the snapshot, marked unmissably") {
        val (code, body, headers) =
          getFull("/live-down/render/$previewId.png?fontScale=2.0&fallback=baked")
        assertEquals(200, code)
        assertTrue(body.isNotEmpty(), "the snapshot is served")
        assertEquals(
          ServeHttpServer.RENDER_BAKED_FALLBACK,
          headers[ServeHttpServer.RENDER_HEADER],
          "the response says the pixels are a fallback",
        )
        assertEquals("fontScale", headers[ServeHttpServer.DROPPED_OVERRIDES_HEADER])
        assertEquals("no-store", headers["Cache-Control"])
      }

      test("concurrent catalog refresh requests coalesce before remote work") {
        blockRefresh = true
        val executor = Executors.newSingleThreadExecutor()
        try {
          val first = executor.submit<Pair<Int, String>> { post("/compose-m3/refresh") }
          assertTrue(refreshStarted.await(5, TimeUnit.SECONDS), "the first refresh started")

          assertEquals(202 to "{\"status\":\"checking\"}", post("/compose-m3/refresh"))
          assertEquals(listOf("compose-m3"), refreshes, "the second request did no remote work")

          releaseRefresh.countDown()
          assertEquals(200 to "{\"status\":\"current\"}", first.get(5, TimeUnit.SECONDS))
        } finally {
          releaseRefresh.countDown()
          executor.shutdownNow()
        }
      }

      test("readyz goes green once the default session renders a preview") {
        // The first poll starts the readiness prober; the default session's baked render succeeds
        // off
        // the request path and latches ready (what docker-rollout gates on). Poll until green like
        // a
        // real healthcheck.
        assertTrue(awaitReady(), "readyz should latch ready after the default session renders")
        // Latched: it stays green.
        assertEquals(200 to "ready", get("/readyz"))
      }

      test("a suspended catalog still serves its published captures") {
        // The motion lane used `peekHost`, which is null for idle-suspended sessions, so captures
        // 404'd
        // for any catalog not touched recently. Fixtures are pinned and never suspend; this models
        // a
        // known, resumable entry with no live host.
        val motionId = "switch-on__ideal__default__light"
        val dir =
          Files.createTempDirectory("routing-suspended-motion").toFile().also { it.deleteOnExit() }
        File(dir, "previews").apply { mkdirs() }
        File(dir, "previews/switch-on.png").writeBytes(png())
        val bakedHost =
          ServeBundleHost(
            dir,
            label = "suspended-cat",
            title = "Suspended Catalog",
            declaredBaked = listOf("switch-on"),
            declaredMotion = listOf(motionId),
            fetchMotion = { id ->
              if (id == motionId) BranchFetch.Ok("capture".toByteArray()) else BranchFetch.NotFound
            },
            motionBranchPaths = mapOf(motionId to "motion/switch-on/ideal__default__light.apng"),
          )
        // The production shape: a trusted catalog resumes as a ServeCatalogLiveHost fronting its
        // baked
        // host, where the captures live.
        val resumed = ServeCatalogLiveHost(emptyMap(), bundle("suspended-live"), bakedHost)
        val suspendedRegistry = ServeSessionRegistry(open = { resumed })
        suspendedRegistry.register("default-mod", host = bundle("default-mod"), pinned = true)
        suspendedRegistry.register(
          "suspended-cat",
          state =
            ServeSessionState(
              descriptor = File("daemon-launch.json"),
              workspaceRoot = File("."),
              workspaceName = "w",
              previews = emptyList(),
              label = "suspended-cat",
            ),
        )
        // The precondition the bug lived on: nothing is resident, so a peek finds nothing to serve.
        assertEquals(null, suspendedRegistry.peekHost("suspended-cat"))

        val suspendedServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = suspendedRegistry,
              defaultSessionId = "default-mod",
              isPublic = true,
              catalogSessions = listOf("suspended-cat"),
            )
            .also { it.start() }
        try {
          val req =
            Request.Builder()
              .url("http://127.0.0.1:${suspendedServer.port}/suspended-cat/motion/$motionId.apng")
              .build()
          client.newCall(req).execute().use { r ->
            assertEquals(200, r.code, "a suspended catalog must resume to serve its capture")
            assertEquals("capture", r.body.string())
          }
        } finally {
          suspendedServer.stop()
          suspendedRegistry.close()
        }
      }

      test("a capture the branch is refusing is a 503, not a 404") {
        // A rate-limited capture must not look like a missing one (404).
        val motionId = "switch-on__ideal__default__light"
        val dir =
          Files.createTempDirectory("routing-motion-503").toFile().also { it.deleteOnExit() }
        File(dir, "previews").apply { mkdirs() }
        File(dir, "previews/switch-on.png").writeBytes(png())

        var answer: BranchFetch = BranchFetch.Throttled(retryAfterSeconds = 7)
        val motionRegistry = ServeSessionRegistry(open = { null })
        motionRegistry.register("default-mod", host = bundle("default-mod"), pinned = true)
        motionRegistry.register(
          "throttled-cat",
          host =
            ServeBundleHost(
              dir,
              label = "throttled-cat",
              title = "Throttled Catalog",
              declaredBaked = listOf("switch-on"),
              declaredMotion = listOf(motionId),
              fetchMotion = { answer },
              motionBranchPaths = mapOf(motionId to "motion/switch-on/ideal__default__light.apng"),
            ),
          pinned = true,
        )
        val motionServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = motionRegistry,
              defaultSessionId = "default-mod",
              isPublic = true,
              catalogSessions = listOf("throttled-cat"),
            )
            .also { it.start() }
        fun fetchMotion(): Pair<Int, String?> {
          val req =
            Request.Builder()
              .url("http://127.0.0.1:${motionServer.port}/throttled-cat/motion/$motionId.apng")
              .build()
          client.newCall(req).execute().use { r ->
            return r.code to r.header("Retry-After")
          }
        }
        try {
          // Throttled: 503, and the branch host's own interval is passed straight through.
          assertEquals(503 to "7", fetchMotion())

          // An outage that names no interval still gets a usable one rather than none.
          answer = BranchFetch.Unavailable(503)
          val (code, retryAfter) = fetchMotion()
          assertEquals(503, code)
          assertNotEquals(null, retryAfter, "a 503 without Retry-After tells the client nothing")

          // A capture the catalog genuinely never published stays a 404 — this is not a blanket
          // 503.
          answer = BranchFetch.NotFound
          assertEquals(404 to null, fetchMotion())

          // A capture past the transport's size envelope exists but won't come, and retrying won't
          // help: not 404 (it exists) and not 503 (`Retry-After` would be a false promise).
          answer = BranchFetch.TooLarge(25L * 1024 * 1024)
          assertEquals(413 to null, fetchMotion())

          // …and once the branch serves it, it serves.
          answer = BranchFetch.Ok("capture".toByteArray())
          assertEquals(200 to null, fetchMotion())
        } finally {
          motionServer.stop()
          motionRegistry.close()
        }
      }

      test("the motion lane resumes a known session but never forks an unknown one") {
        // Leasing an unknown id in project mode with `--revisions` checks out a ref and runs a
        // Gradle
        // build, yet a revision host publishes no captures. The lane must resume only registered
        // sessions.
        val forked = mutableListOf<String>()
        val factoryRegistry =
          ServeSessionRegistry(
            open = { null },
            factory =
              ServeSessionFactory { id ->
                forked += id
                null
              },
          )
        factoryRegistry.register("default-mod", host = bundle("default-mod"), pinned = true)
        val factoryServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = factoryRegistry,
              defaultSessionId = "default-mod",
              isPublic = true,
            )
            .also { it.start() }
        try {
          val req =
            Request.Builder()
              .url("http://127.0.0.1:${factoryServer.port}/some-unknown-ref/motion/anything.apng")
              .build()
          client.newCall(req).execute().use { r -> assertEquals(404, r.code) }
          assertTrue(forked.isEmpty(), "the lane must not fork a session to answer 404: $forked")
        } finally {
          factoryServer.stop()
          factoryRegistry.close()
        }
      }

      test("a failed optional catalog does not block readiness") {
        val partialRegistry = ServeSessionRegistry(open = { null })
        partialRegistry.register("default-mod", host = bundle("partial-default"), pinned = true)
        val loads =
          CatalogLoadTracker(
            listOf(
              CatalogLoadTracker.Config(
                system = "reply",
                listed = true,
                repo = "yschimke/compose-samples",
                branch = "design-artifacts/reply",
              ),
            ),
          )
        loads.recordFailure("reply", "could not parse catalog.json")
        val partialServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = partialRegistry,
              defaultSessionId = "default-mod",
              isPublic = true,
              catalogSessions = listOf("reply"),
              catalogLoads = loads,
            )
            .also { it.start() }
        try {
          var response = 503 to "warming"
          for (attempt in 0 until 50) {
            val req = Request.Builder().url("http://127.0.0.1:${partialServer.port}/readyz").build()
            client.newCall(req).execute().use { r -> response = r.code to r.body.string() }
            if (response.first == 200) break
            Thread.sleep(100)
          }
          assertEquals(200 to "ready", response)
        } finally {
          partialServer.stop()
          partialRegistry.close()
        }
      }

      test(
        "a catalog still loading keeps a loading card on the front page, a failed one does not",
      ) {
        val catalogRegistry = ServeSessionRegistry(open = { null })
        catalogRegistry.register(
          "compose-m3",
          host = bundle("compose-m3", "Compose Material 3"),
          pinned = true,
        )
        fun config(system: String) =
          CatalogLoadTracker.Config(
            system = system,
            listed = true,
            repo = "yschimke/compose-samples",
            branch = "design-artifacts/$system",
          )
        val loads =
          CatalogLoadTracker(listOf(config("compose-m3"), config("jetnews"), config("reply")))
        loads.recordFailure("reply", "could not parse catalog.json")
        val heroDir = java.nio.file.Files.createTempDirectory("pending-hero").toFile()
        val hero = assertNotNull(ServeHeroImages(heroDir).bake(png(), null))
        ServeHeroImages(heroDir).remember(config("jetnews"), hero)
        val heroPath = "/hero/jetnews/${hero.fileName}"
        val homeServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = catalogRegistry,
              defaultSessionId = "compose-m3",
              isPublic = true,
              catalogSessions = listOf("compose-m3", "jetnews", "reply"),
              catalogLoads = loads,
              heroCacheDir = heroDir,
            )
            .also { it.start() }
        try {
          // A previously minted immutable URL works before even opening the home page.
          client
            .newCall(Request.Builder().url("http://127.0.0.1:${homeServer.port}$heroPath").build())
            .execute()
            .use {
              assertEquals(200, it.code)
              assertTrue(hero.bytes.contentEquals(it.body.bytes()))
            }
          val body =
            client
              .newCall(Request.Builder().url("http://127.0.0.1:${homeServer.port}/").build())
              .execute()
              .use { it.body.string() }
          assertTrue(body.contains("src=\"$heroPath\""))
          val card =
            Regex(
              """<a href="/jetnews/" class="cp-card cp-sys cp-sys-loading"[^>]*data-cp-system="jetnews">""",
            )
          assertTrue(card.containsMatchIn(body), "the pending catalog keeps a loading card: $body")
          assertTrue(body.contains("href=\"/jetnews/"), "a pending catalog can be opened: $body")
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${homeServer.port}/jetnews/render/sample.png")
                .build(),
            )
            .execute()
            .use {
              assertEquals(503, it.code)
              assertEquals("3", it.header("Retry-After"))
              assertEquals("no-store", it.header("Cache-Control"))
              assertEquals("catalog loading", it.body.string())
            }
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${homeServer.port}/reply/render/sample.png")
                .build(),
            )
            .execute()
            .use { assertEquals(404, it.code) }
          assertEquals("jetnews", loads.nextInitialLoad()?.system)
          client
            .newCall(Request.Builder().url("http://127.0.0.1:${homeServer.port}/jetnews/").build())
            .execute()
            .use {
              assertEquals(503, it.code)
              assertEquals("3", it.header("Refresh"))
              assertTrue(it.body.string().contains("Loading catalog…"))
            }
          catalogRegistry.register("jetnews", host = bundle("jetnews"), pinned = true)
          loads.recordSuccess("jetnews")
          client
            .newCall(Request.Builder().url("http://127.0.0.1:${homeServer.port}/jetnews/").build())
            .execute()
            .use { assertEquals(200, it.code) }
          // The loaded catalog still renders as before.
          assertTrue(
            body.contains("href=\"/compose-m3/"),
            "the loaded catalog keeps its card: $body",
          )
          // A failed load is not on its way, so it gets no card.
          assertFalse(
            body.contains("data-cp-system=\"reply\""),
            "a failed catalog gets no card: $body",
          )
        } finally {
          homeServer.stop()
          catalogRegistry.close()
          heroDir.deleteRecursively()
        }
      }

      test("readyz falls through to a later loaded catalog when the configured default failed") {
        val catalogRegistry = ServeSessionRegistry(open = { null })
        catalogRegistry.register("reply", host = bundle("reply"), pinned = true)
        val loads =
          CatalogLoadTracker(
            listOf(
              CatalogLoadTracker.Config(
                system = "compose-m3",
                listed = true,
                repo = "yschimke/compose-ai-tools",
                branch = "design-artifacts/compose-m3",
              ),
              CatalogLoadTracker.Config(
                system = "reply",
                listed = true,
                repo = "yschimke/compose-samples",
                branch = "design-artifacts/reply",
              ),
            ),
          )
        loads.recordFailure("compose-m3", "could not parse catalog.json")
        loads.recordSuccess("reply")
        val catalogServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = catalogRegistry,
              defaultSessionId = "compose-m3",
              isPublic = true,
              catalogSessions = listOf("compose-m3", "reply"),
              catalogLoads = loads,
            )
            .also { it.start() }
        try {
          var response = 503 to "warming"
          for (attempt in 0 until 50) {
            val req = Request.Builder().url("http://127.0.0.1:${catalogServer.port}/readyz").build()
            client.newCall(req).execute().use { r -> response = r.code to r.body.string() }
            if (response.first == 200) break
            Thread.sleep(100)
          }
          assertEquals(200 to "ready", response)
        } finally {
          catalogServer.stop()
          catalogRegistry.close()
        }
      }

      test("readyz waits for an all-unlisted catalog server to load a catalog") {
        val catalogRegistry = ServeSessionRegistry(open = { null })
        val loads =
          CatalogLoadTracker(
            listOf(
              CatalogLoadTracker.Config(
                system = "meshcore-mobile",
                listed = false,
                repo = "yschimke/meshcore-mobile",
                branch = "design-artifacts/meshcore-mobile",
              ),
            ),
          )
        val catalogServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = catalogRegistry,
              defaultSessionId = "",
              isPublic = true,
              appCatalogSessions = listOf("meshcore-mobile"),
              catalogLoads = loads,
            )
            .also { it.start() }
        try {
          Request.Builder().url("http://127.0.0.1:${catalogServer.port}/readyz").build().let { req
            ->
            client.newCall(req).execute().use { r ->
              assertEquals(503, r.code)
              assertEquals("warming", r.body.string())
            }
          }

          catalogRegistry.register(
            "meshcore-mobile",
            host = bundle("meshcore-mobile"),
            pinned = true,
          )
          loads.recordSuccess("meshcore-mobile")

          var response = 503 to "warming"
          for (attempt in 0 until 50) {
            val req = Request.Builder().url("http://127.0.0.1:${catalogServer.port}/readyz").build()
            client.newCall(req).execute().use { r -> response = r.code to r.body.string() }
            if (response.first == 200) break
            Thread.sleep(100)
          }
          assertEquals(200 to "ready", response)
        } finally {
          catalogServer.stop()
          catalogRegistry.close()
        }
      }

      test("readyz withholds ready when the default session cannot render") {
        // A server whose default session resolves to nothing can't render, so /readyz must report
        // 503
        // "warming", not a false green. Uses its own server + registry.
        val emptyRegistry = ServeSessionRegistry(open = { null })
        val brokenServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = emptyRegistry,
              defaultSessionId = "no-such-session",
              isPublic = true,
            )
            .also { it.start() }
        try {
          val req = Request.Builder().url("http://127.0.0.1:${brokenServer.port}/readyz").build()
          client.newCall(req).execute().use { r ->
            assertEquals(503, r.code)
            assertEquals("warming", r.body.string())
          }
        } finally {
          brokenServer.stop()
          emptyRegistry.close()
        }
      }

      test("the wasm route serves an app registered after the listener bound") {
        // The listener binds before catalogs load, so `wasmCatalogs` is empty at route
        // installation.
        // The `/wasm/…` route must be installed unconditionally and consult the live map per
        // request.
        val appDir =
          Files.createTempDirectory("serve-wasm-late").toFile().also { it.deleteOnExit() }
        val wasmCatalogs = mutableMapOf<String, File>()
        val lateRegistry = ServeSessionRegistry(open = { null })
        lateRegistry.register("default-mod", host = bundle("late-default"), pinned = true)
        val lateServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = lateRegistry,
              defaultSessionId = "default-mod",
              isPublic = true,
              wasmCatalogs = wasmCatalogs,
            )
            .also { it.start() }
        fun fetch(path: String): Pair<Int, String> {
          val req = Request.Builder().url("http://127.0.0.1:${lateServer.port}$path").build()
          client.newCall(req).execute().use { r ->
            return r.code to r.body.string()
          }
        }
        try {
          // Nothing registered yet: 404 from inside the handler, not a missing route.
          assertEquals(404, fetch("/wasm/compose-m3/").first)
          // The catalog load finishes and publishes its app into the live map.
          File(appDir, "index.html").writeText("<!doctype html><title>wasm app</title>")
          wasmCatalogs["compose-m3"] = appDir
          val (code, body) = fetch("/wasm/compose-m3/")
          assertEquals(200, code, "the late-registered wasm app must be reachable")
          assertTrue(body.contains("wasm app"), "served index.html: $body")
          // An unknown system still 404s.
          assertEquals(404, fetch("/wasm/nope/").first)
        } finally {
          lateServer.stop()
          lateRegistry.close()
        }
      }

      test("the packaged wasm browser is projected per catalog and old links redirect") {
        val uiDir = Files.createTempDirectory("serve-wasm-ui").toFile().also { it.deleteOnExit() }
        File(uiDir, "index.html").writeText("<!doctype html><title>catalog browser</title>")
        File(uiDir, "app.js").writeText("window.catalogBrowser = true")
        val ownDir = Files.createTempDirectory("serve-wasm-own").toFile().also { it.deleteOnExit() }
        File(ownDir, "index.html").writeText("<!doctype html><title>catalog-owned app</title>")
        val registry = ServeSessionRegistry(open = { null })
        registry.register("compose-m3", host = bundle("m3"), pinned = true)
        registry.register("owned", host = bundle("owned"), pinned = true)
        val scopedServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = registry,
              defaultSessionId = "compose-m3",
              isPublic = true,
              wasmCatalogs = mapOf("owned" to ownDir),
              wasmUiDir = uiDir,
            )
            .also { it.start() }
        fun fetch(path: String): Pair<Int, String> {
          val req = Request.Builder().url("http://127.0.0.1:${scopedServer.port}$path").build()
          client.newCall(req).execute().use { response ->
            return response.code to response.body.string()
          }
        }
        try {
          assertTrue(fetch("/wasm/compose-m3/").second.contains("catalog browser"))
          assertTrue(
            fetch("/wasm/compose-m3/?preview=button&live=1").second.contains("catalog browser"),
            "a permalink returns the same dynamic Wasm document",
          )
          assertEquals("window.catalogBrowser = true", fetch("/wasm/compose-m3/app.js").second)
          assertTrue(fetch("/wasm/owned/").second.contains("catalog-owned app"))
          assertEquals(404, fetch("/wasm/not-a-catalog/").first)

          // Opened top-level, a catalog's own app runs in an opaque origin; the packaged frontend
          // is
          // this distribution's code, a top-level app by design, and keeps the origin.
          fun policy(path: String): String =
            client
              .newCall(
                Request.Builder()
                  .url("http://127.0.0.1:${scopedServer.port}$path")
                  .header("Sec-Fetch-Dest", "document")
                  .build(),
              )
              .execute()
              .use { assertNotNull(it.header(ServePagePolicy.HEADER), path) }
          assertTrue(policy("/wasm/owned/").endsWith("; sandbox allow-scripts"))
          assertFalse(policy("/wasm/compose-m3/").contains("sandbox"))

          val noRedirects = OkHttpClient.Builder().followRedirects(false).build()
          val oldUrl =
            Request.Builder()
              .url(
                "http://127.0.0.1:${scopedServer.port}/wasm/preview-ui/" +
                  "?session=compose-m3&token=secret&preview=button",
              )
              .build()
          noRedirects.newCall(oldUrl).execute().use { response ->
            assertEquals(302, response.code)
            assertEquals(
              "/wasm/compose-m3/?token=secret&preview=button",
              response.header("Location"),
            )
          }
        } finally {
          scopedServer.stop()
          registry.close()
        }
      }

      test("the standalone UI builder is additive to the catalog Wasm app") {
        val builderDir =
          Files.createTempDirectory("serve-ui-builder").toFile().also { it.deleteOnExit() }
        File(builderDir, "index.html")
          .writeText(
            "<!doctype html><title>Compose UI builder</title><script src=builder.mjs></script>",
          )
        File(builderDir, "builder.mjs").writeText("window.composeUiBuilder = true")
        File(builderDir, "builder.wasm").writeBytes(byteArrayOf(0, 97, 115, 109))
        File(builderDir, "builder.ttf").writeBytes(byteArrayOf(0, 1, 0, 0))
        val outsideSecret = Files.createTempFile("serve-ui-builder-secret", ".txt")
        Files.writeString(outsideSecret, "must not be public")
        Files.createSymbolicLink(builderDir.toPath().resolve("linked-secret.txt"), outsideSecret)
        val catalogDir =
          Files.createTempDirectory("serve-ui-builder-catalog").toFile().also { it.deleteOnExit() }
        File(catalogDir, "index.html").writeText("<!doctype html><title>existing Wasm app</title>")
        val registry = ServeSessionRegistry(open = { null })
        registry.register("compose-m3", host = bundle("m3"), pinned = true)
        val builderServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "private-token",
              sessions = registry,
              defaultSessionId = "compose-m3",
              isPublic = false,
              wasmCatalogs = mapOf("compose-m3" to catalogDir),
              uiBuilderDir = builderDir,
              uiBuilderCatalogs = setOf("m3-catalog", "remote-m3"),
            )
            .also { it.start() }
        val noRedirects = OkHttpClient.Builder().followRedirects(false).build()
        fun fetch(path: String, client: OkHttpClient = this.client): Pair<Int, okhttp3.Response> {
          val request = Request.Builder().url("http://127.0.0.1:${builderServer.port}$path").build()
          val response = client.newCall(request).execute()
          return response.code to response
        }
        try {
          fetch("/ui-builder", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/", response.header("Location"))
            }
          }
          // ...carrying the query: on a token-gated host the Wasm client reads `?token=` from
          // `location.search`.
          fetch("/ui-builder?token=private-token", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/?token=private-token", response.header("Location"))
            }
          }
          // The document stays where it is — the app reads its catalog and design id back out of
          // `location.pathname` — and the shell's own asset references carry the version instead.
          val versionedPrefix =
            fetch("/ui-builder/").let { (code, response) ->
              response.use {
                assertEquals(200, code)
                assertEquals("no-cache", response.header("Cache-Control"))
                val html = response.body.string()
                assertTrue(html.contains("Compose UI builder"))
                // The entry reference is absolute and versioned, including when the shell's
                // attribute
                // is unquoted; an unversioned reference would silently defeat caching.
                val match = Regex("""src="?(/ui-builder/v/[^"\s>]+/)builder\.mjs""").find(html)
                assertTrue(match != null, html)
                assertTrue(!html.contains("src=builder.mjs"), html)
                match!!.groupValues[1]
              }
            }
          // A versioned asset is immutable, and still answers a conditional request cheaply.
          val versionedAsset = versionedPrefix + "builder.mjs"
          val assetEtag =
            fetch(versionedAsset).let { (code, response) ->
              response.use {
                assertEquals(200, code)
                assertEquals("window.composeUiBuilder = true", response.body.string())
                assertEquals(
                  "public, max-age=31536000, immutable",
                  response.header("Cache-Control"),
                )
                response.header("ETag")!!
              }
            }
          Request.Builder()
            .url("http://127.0.0.1:${builderServer.port}$versionedAsset")
            .header("If-None-Match", assetEtag)
            .build()
            .let { client.newCall(it).execute() }
            .use { assertEquals(304, it.code) }
          // A prefix naming a bundle this server does not have has nothing to serve, and the prefix
          // carries assets only — it never answers with the shell.
          assertEquals(404, fetch("${versionedPrefix}missing.mjs").second.use { it.code })
          assertEquals(
            404,
            fetch("/ui-builder/v/0000000000000000/builder.mjs").second.use { it.code },
          )
          assertEquals(404, fetch("/ui-builder/v/0000000000000000/").second.use { it.code })
          fetch("/ui-builder/builder.mjs").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertEquals("window.composeUiBuilder = true", response.body.string())
              assertEquals("text/javascript", response.header("Content-Type"))
            }
          }
          fetch("/ui-builder/builder.wasm").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertEquals("application/wasm", response.header("Content-Type"))
            }
          }
          fetch("/ui-builder/builder.ttf").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertEquals("font/ttf", response.header("Content-Type"))
            }
          }
          fetch("/ui-builder/remote-m3", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/remote-m3/", response.header("Location"))
            }
          }
          fetch("/ui-builder/remote-m3/").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertTrue(response.body.string().contains("Compose UI builder"))
            }
          }
          fetch("/ui-builder/remote-m3/builder.mjs").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertEquals("window.composeUiBuilder = true", response.body.string())
            }
          }
          // Catalog-prefixed design URLs are compatibility inputs. The document owns its catalog
          // pin,
          // so both old spellings redirect to the design's catalog-free identity.
          fetch("/ui-builder/remote-m3/my-remote-screen", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/my-remote-screen", response.header("Location"))
            }
          }
          fetch("/ui-builder/m3-catalog/mywidget3", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/mywidget3", response.header("Location"))
            }
          }
          fetch("/ui-builder/m3-catalog/mywidget3/", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/mywidget3", response.header("Location"))
            }
          }
          // A real asset still wins over the design lane, and a missing one still 404s rather than
          // rendering the shell for a mistyped file name.
          fetch("/ui-builder/m3-catalog/builder.mjs").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertEquals("window.composeUiBuilder = true", response.body.string())
            }
          }
          // A design id may carry a dot, as the New design dialog allows; a static-asset extension
          // may not, so a mistyped asset still 404s instead of answering with the shell.
          fetch("/ui-builder/m3-catalog/my.widget", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/my.widget", response.header("Location"))
            }
          }
          assertEquals(404, fetch("/ui-builder/m3-catalog/missing.mjs").second.use { it.code })
          assertEquals(404, fetch("/ui-builder/m3-catalog/my/widget").second.use { it.code })
          // The shell is deliberately served before a design service is wired: a design created in
          // a
          // browser may arrive here while its authenticated API session is still being established.
          fetch("/ui-builder/mywidget3").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertTrue(response.body.string().contains("Compose UI builder"))
            }
          }
          fetch("/ui-builder/wear-m3-catalog/", noRedirects).let { (code, response) ->
            response.use {
              assertEquals(302, code)
              assertEquals("/ui-builder/wear-m3-catalog", response.header("Location"))
            }
          }
          assertEquals(404, fetch("/ui-builder/../secret").second.use { it.code })
          assertEquals(404, fetch("/ui-builder/linked-secret.txt").second.use { it.code })

          // The existing feature is still independently registered at its original route.
          fetch("/wasm/compose-m3/").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              assertTrue(response.body.string().contains("existing Wasm app"))
              // A Wasm app shell may compile Wasm, never evaluate strings, and is framable by the
              // viewer's sandboxed (opaque-origin) frame, so it names no frame-ancestors.
              val policy = assertNotNull(response.header(ServePagePolicy.HEADER))
              assertTrue(policy.contains("'wasm-unsafe-eval'"), policy)
              assertFalse(policy.contains("'unsafe-eval'"), policy)
              assertFalse(policy.contains("frame-ancestors"), policy)
              // Opened top-level it is sandboxed into an opaque origin, away from the editor's
              // localStorage; the answer depends on the request, so caches must key on it.
              assertTrue(policy.endsWith("; sandbox allow-scripts"), policy)
              assertTrue(response.headers("Vary").any { it.contains("Sec-Fetch-Dest") })
              assertEquals("*", response.header("Access-Control-Allow-Origin"))
            }
          }
          // Framed, the viewer's own `<iframe sandbox>` decides (a trusted catalog keeps its
          // origin).
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${builderServer.port}/wasm/compose-m3/")
                .header("Sec-Fetch-Dest", "iframe")
                .build(),
            )
            .execute()
            .use { response ->
              assertEquals(200, response.code)
              val policy = assertNotNull(response.header(ServePagePolicy.HEADER))
              assertFalse(policy.contains("sandbox"), policy)
            }
          // The editor shell is a Wasm app too, but not a framed one.
          fetch("/ui-builder/").let { (code, response) ->
            response.use {
              assertEquals(200, code)
              val policy = assertNotNull(response.header(ServePagePolicy.HEADER))
              assertTrue(policy.contains("'wasm-unsafe-eval'"), policy)
              assertFalse(policy.contains("'unsafe-eval'"), policy)
              assertTrue(policy.contains("frame-ancestors 'self'"), policy)
              // It holds the browser's OpenRouter key, so it keeps its origin and is never
              // sandboxed.
              assertFalse(policy.contains("sandbox"), policy)
            }
          }
        } finally {
          builderServer.stop()
          registry.close()
        }
      }

      test("private wasm route keeps auto-discovered local assets behind the path token") {
        val appDir =
          Files.createTempDirectory("serve-wasm-private").toFile().also { it.deleteOnExit() }
        File(appDir, "index.html").writeText("<!doctype html><script src=app.js></script>")
        File(appDir, "app.js").writeText("window.started = true")
        val registry = ServeSessionRegistry(open = { null })
        val privateServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "secret",
              sessions = registry,
              defaultSessionId = "local",
              wasmCatalogs = mapOf("local" to appDir),
              privateWasmCatalogs = setOf("local"),
            )
            .also { it.start() }
        fun fetch(path: String): Pair<Int, String> {
          val req = Request.Builder().url("http://127.0.0.1:${privateServer.port}$path").build()
          client.newCall(req).execute().use { response ->
            return response.code to response.body.string()
          }
        }
        try {
          assertEquals(404, fetch("/wasm/local/").first, "ordinary route must not bypass the token")
          assertEquals(404, fetch("/wasm-private/wrong/local/").first)
          assertEquals(200, fetch("/wasm-private/secret/local/").first)
          assertEquals("window.started = true", fetch("/wasm-private/secret/local/app.js").second)
        } finally {
          privateServer.stop()
          registry.close()
        }
      }

      test("a catalog is reachable under its canonical path") {
        val (landingCode, landing) = get("/compose-m3/")
        assertEquals(200, landingCode)
        // The landing's own links stay on the path (no &session=). Public mode is open, so the link
        // also carries no ?token — the route needs none.
        assertTrue(
          landing.contains("href=\"/compose-m3/p/$previewId\""),
          "path card link: $landing",
        )
        assertTrue(
          !landing.contains("token="),
          "public path landing links are token-free: $landing",
        )
        // The tally is wrapped in the marker that keeps it out of the page's ETag.
        assertTrue(
          landing.contains("1 preview · <span ${ServeWeb.VOLATILE_ATTR}>1 view</span>"),
          "catalog visit counted: $landing",
        )

        val (viewerCode, viewer) = get("/compose-m3/p/$previewId")
        assertEquals(200, viewerCode)
        assertTrue(viewer.contains("data-preview-id=\"$previewId\""), "viewer for the preview")

        // The path render lane returns the baked PNG bytes.
        val renderReq =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/compose-m3/render/$previewId.png")
            .build()
        client.newCall(renderReq).execute().use { r ->
          assertEquals(200, r.code)
          assertEquals("image/png", r.body.contentType()?.let { "${it.type}/${it.subtype}" })
        }

        val (apiCode, api) = get("/compose-m3/api/previews")
        assertEquals(200, apiCode)
        assertTrue(api.contains("\"module\":\"compose-m3\""), "api for the path session: $api")
        assertTrue(api.contains("\"views\":1"), "catalog and preview engagement in api: $api")

        val (componentsCode, components) = get("/api/components")
        assertEquals(200, componentsCode)
        assertTrue(
          components.contains("\"catalog\":\"compose-m3\"") &&
            components.contains("\"href\":\"/compose-m3/p/$previewId\""),
          "global component index names the catalog and canonical viewer: $components",
        )
      }

      test("the design-parity view serves under both session forms and links from the landing") {
        val (pathCode, page) = get("/compose-m3/parity")
        assertEquals(200, pathCode)
        assertTrue(page.contains("Design parity"), "parity heading: $page")
        // The code lane's commit link is rebuilt from the validated repo + sha, not taken verbatim.
        assertTrue(
          page.contains(
            "https://github.com/yschimke/compose-ai-tools/commit/4e73ec2b9f0a1c3d5e7f9a1b3c5d7e9f0a1b3c5d",
          ),
          "commit link: $page",
        )
        // …and the Figma comment deep-links to its node, in Figma's `-` URL form.
        assertTrue(
          page.contains("https://www.figma.com/design/abc123?node-id=51592-4768"),
          "figma node link: $page",
        )
        // The comment names a component with no code movement, so it lands in the drift band.
        assertTrue(page.contains("design only"), "one-sided design movement: $page")
        // A producer-declared gap the server could not have derived itself.
        assertTrue(page.contains("design node with no code"), "declared gap: $page")

        val (queryCode, _) = get("/parity?session=compose-m3")
        assertEquals(200, queryCode, "the legacy ?session= form serves the same view")

        val (jsonCode, json) = get("/compose-m3/parity.json")
        assertEquals(200, jsonCode)
        assertTrue(
          json.contains("\"schema\":\"compose-preview-serve/parity/v1\""),
          "json schema: $json",
        )
        assertTrue(json.contains("\"percent\":100"), "the one component is mapped: $json")
        assertTrue(json.contains("\"lane\":\"figma-comment\""), "the comment lane: $json")
        assertEquals(jsonCode to json, get("/compose-m3/parity?format=json"))

        val (_, landing) = get("/compose-m3")
        assertTrue(
          landing.contains("href=\"/compose-m3/parity\""),
          "landing links the view: $landing",
        )
      }

      test("a session with no references and no feed offers no parity view at all") {
        // `default-mod` maps nothing and publishes no feed — a page of zeroes helps nobody, so the
        // route 404s and the landing must not advertise it.
        val (code, _) = get("/parity")
        assertEquals(404, code)
        assertEquals(404, get("/parity.json").first)

        val (_, landing) = get("/")
        assertTrue(!landing.contains("/parity"), "no dead parity link on the landing: $landing")
      }

      test("a plain module's landing offers no catalog tracker") {
        // `burst` is a plain `ServeHost` with no catalog, so it must not offer a catalog report
        // (which
        // would have fallen back to the tool's own repo). Asserted on `/burst` because `/` is the
        // front
        // door here and carries no catalog report regardless. Only the catalog half is absent; the
        // launcher's server half legitimately points here.
        val (code, landing) = get("/burst")
        assertEquals(200, code, "the plain module's landing is served: $landing")
        assertTrue(
          !landing.contains("id=\"cp-report\""),
          "a plain module's landing carries no catalog report row: $landing",
        )
        assertTrue(
          !landing.contains("data-cp-subject=\"this catalog\""),
          "and nothing claims a catalog it does not have: $landing",
        )
      }

      test("a plain bundle is not a catalog and offers no catalog tracker") {
        // `ServeBundleHost` backs a published catalog, a `--bundles` directory, and an uploaded
        // bundle;
        // only the first has `catalog.json`, so only it gets a catalog report.
        val (code, landing) = get("/plain-bundle")
        assertEquals(200, code, "the plain bundle's landing is served: $landing")
        assertTrue(
          !landing.contains("id=\"cp-report\""),
          "a plain bundle carries no catalog report row: $landing",
        )
        assertTrue(
          !landing.contains("data-cp-subject=\"this catalog\""),
          "and claims no catalog it does not have: $landing",
        )
      }

      test("a page-scoped report pins the presentation mode it was filed from") {
        // The report link is read by a triager without the reporter's cookie, so it pins `?chrome=`
        // to
        // the mode the page was served in.
        val (_, dev) = get("/compose-m3")
        assertTrue(dev.contains("chrome%3Ddev") || dev.contains("chrome=dev"), "Dev pins dev: $dev")

        val (_, catalog) = get("/compose-m3?chrome=catalog")
        assertTrue(
          catalog.contains("chrome%3Dcatalog") || catalog.contains("chrome=catalog"),
          "Catalog mode pins catalog: $catalog",
        )
        // A URL that already pinned itself is left alone rather than pinned twice.
        assertTrue(
          !catalog.contains("chrome%3Dcatalog%26chrome") &&
            !catalog.contains("chrome=catalog&chrome"),
          "the pin is not appended to a URL that already carries one: $catalog",
        )

        // An unrecognised pin is replaced, not kept or duplicated.
        val (_, bogus) = get("/compose-m3?chrome=invalid")
        // Scoped to the report form: the raw query legitimately survives elsewhere on the page (the
        // canonical `og:url` is the URL as requested). What must not carry it is the report.
        val report = bogus.substringAfter("id=\"cp-report\"", "").substringBefore("</form>")
        assertTrue(report.isNotEmpty(), "the catalog report row is present: $bogus")
        assertTrue(
          report.contains("chrome%3Ddev") || report.contains("chrome=dev"),
          "an unrecognised pin is replaced with the resolved mode: $report",
        )
        assertTrue(
          !report.contains("chrome%3Dinvalid") && !report.contains("chrome=invalid"),
          "and the unrecognised value does not survive into the report: $report",
        )
      }

      test("a percent-encoded chrome pin is replaced, not doubled") {
        // Ktor decodes parameter names, so `?%63hrome=invalid` is `chrome` to the server. Dropping
        // it
        // must compare decoded names, or a second `chrome=` is appended and readers take the
        // invalid
        // first one.
        val (_, page) = get("/compose-m3?%63hrome=invalid")
        val report = page.substringAfter("id=\"cp-report\"", "").substringBefore("</form>")
        assertTrue(report.isNotEmpty(), "the catalog report row is present: $page")
        assertTrue(
          report.contains("chrome%3Ddev") || report.contains("chrome=dev"),
          "the resolved mode is pinned: $report",
        )
        // Neither spelling of the stale pin survives.
        assertTrue(
          !report.contains("%2563hrome") && !report.contains("%63hrome"),
          "the encoded pin is dropped rather than carried alongside the new one: $report",
        )
        assertTrue(
          !report.contains("chrome%3Dinvalid") && !report.contains("chrome=invalid"),
          "and its value does not reach the report by any spelling: $report",
        )
      }

      test("a query name that is not this pin survives the replacement") {
        // Only what the server reads as the chrome pin is dropped; unrelated (even malformed)
        // parameters pass through.
        val (_, page) = get("/compose-m3?locale=en-US&%7Anote=keep&chrome=invalid")
        val report = page.substringAfter("id=\"cp-report\"", "").substringBefore("</form>")
        assertTrue(report.isNotEmpty(), "the catalog report row is present: $page")
        assertTrue(
          report.contains("locale%3Den-US") || report.contains("locale=en-US"),
          "an ordinary parameter is kept: $report",
        )
        assertTrue(
          report.contains("note%3Dkeep") || report.contains("note=keep"),
          "so is an encoded one that is not the pin: $report",
        )
      }

      test("viewer unfurl metadata uses the external origin and preserves render overrides") {
        val request =
          Request.Builder()
            .url(
              "http://127.0.0.1:${server.port}/compose-m3/p/$previewId" +
                "?fontScale=1.5&locale=en-US",
            )
            .header("Host", "preview.coo.ee")
            .header("X-Forwarded-Proto", "https")
            .build()

        client.newCall(request).execute().use { response ->
          assertEquals(200, response.code)
          val html = response.body.string().orEmpty()
          assertTrue(
            html.contains(
              "<meta property=\"og:url\" content=\"https://preview.coo.ee/compose-m3/p/" +
                "$previewId?fontScale=1.5&amp;locale=en-US\">",
            ),
            "canonical external viewer URL: $html",
          )
          val imageUrl =
            "https://preview.coo.ee/compose-m3/render/$previewId.png?" +
              "fontScale=1.5&amp;locale=en-US"
          assertTrue(
            html.contains("<meta property=\"og:image\" content=\"$imageUrl\">"),
            "Open Graph points at the matching render: $html",
          )
          assertTrue(
            html.contains("<meta name=\"twitter:image\" content=\"$imageUrl\">"),
            "Twitter points at the matching render: $html",
          )
        }
      }

      test("each browse page unfurls the content expected for that page") {
        fun proxied(path: String): Pair<Int, String> {
          val request =
            Request.Builder()
              .url("http://127.0.0.1:${server.port}$path")
              .header("Host", "preview.coo.ee")
              .header("X-Forwarded-Proto", "https")
              .build()
          client.newCall(request).execute().use { response ->
            return response.code to response.body.string()
          }
        }

        // Both the index and a landing advertise a drawn card ([ServeSocialCard]) on `/social/` at
        // the
        // proxy's origin, not a portrait render.
        val cardImage =
          Regex(
            """<meta property="og:image" content="(https://preview\.coo\.ee/social/[a-f0-9]+\.png)">""",
          )

        val (homeCode, home) = proxied("/")
        assertEquals(200, homeCode)
        assertTrue(
          cardImage.containsMatchIn(home),
          "the server index advertises a drawn card: $home",
        )

        val (catalogCode, catalog) = proxied("/compose-m3/")
        assertEquals(200, catalogCode)
        assertTrue(
          cardImage.containsMatchIn(catalog),
          "a catalog landing advertises its own drawn card: $catalog",
        )
        assertNotEquals(
          cardImage.find(home)!!.groupValues[1],
          cardImage.find(catalog)!!.groupValues[1],
          "…and it is a different card from the index's — different heading, different picture",
        )

        val (statusCode, status) = proxied("/status")
        assertEquals(200, statusCode)
        assertTrue(
          status.contains("<meta name=\"twitter:card\" content=\"summary\">"),
          "the utility page gets an accurate text card",
        )
        assertTrue(
          !status.contains("<meta property=\"og:image\""),
          "status does not claim a component",
        )

        val (missingCode, missing) = proxied("/compose-m3/p/does-not-exist")
        assertEquals(404, missingCode)
        assertTrue(
          missing.contains("<meta property=\"og:title\" content=\"Not found — compose-preview\">"),
          "the error page describes itself",
        )
        assertTrue(
          !missing.contains("<meta property=\"og:image\""),
          "404 does not claim a component",
        )
      }

      test("public browse pages and baked previews advertise static generation") {
        val homeReq = Request.Builder().url("http://127.0.0.1:${server.port}/").build()
        client.newCall(homeReq).execute().use { response ->
          assertEquals("static-page", response.header(ServeHttpServer.GENERATION_HEADER))
          assertTrue(response.header("Cache-Control")?.startsWith("public, max-age=60") == true)
        }

        val landingReq =
          Request.Builder().url("http://127.0.0.1:${server.port}/compose-m3/").build()
        client.newCall(landingReq).execute().use { response ->
          assertEquals("static-page", response.header(ServeHttpServer.GENERATION_HEADER))
          assertTrue(response.header("Cache-Control")?.startsWith("public, max-age=60") == true)
        }

        val viewerReq =
          Request.Builder().url("http://127.0.0.1:${server.port}/rc-published/p/$previewId").build()
        client.newCall(viewerReq).execute().use { response ->
          assertEquals("static-page", response.header(ServeHttpServer.GENERATION_HEADER))
          assertTrue(
            response.header("Cache-Control")?.startsWith("public, max-age=60") == true,
            "viewer ${response.code} cache-control was ${response.header("Cache-Control")}",
          )
        }

        // compose-m3 has an RC document and no comparison manifest, but no lane will bring one, so
        // it
        // is fully baked and cacheable. Gating on the absent file alone kept laneless viewers out
        // of
        // the edge cache forever.
        val settledViewerReq =
          Request.Builder().url("http://127.0.0.1:${server.port}/compose-m3/p/$previewId").build()
        client.newCall(settledViewerReq).execute().use { response ->
          assertEquals("static-page", response.header(ServeHttpServer.GENERATION_HEADER))
          assertTrue(
            response.header("Cache-Control")?.startsWith("public, max-age=60") == true,
            "laneless viewer ${response.code} cache-control was ${response.header("Cache-Control")}",
          )
        }

        // ...the uncacheable case: a lane will stage a manifest that changes the page's shape.
        val pendingViewerReq =
          Request.Builder().url("http://127.0.0.1:${server.port}/staging-rc/p/$previewId").build()
        client.newCall(pendingViewerReq).execute().use { response ->
          assertEquals("static-page", response.header(ServeHttpServer.GENERATION_HEADER))
          assertEquals("no-store", response.header("Cache-Control"))
        }

        val missingViewerReq =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/compose-m3/p/not-published-yet")
            .build()
        client.newCall(missingViewerReq).execute().use { response ->
          assertEquals(404, response.code)
          assertEquals("no-store", response.header("Cache-Control"))
        }

        val renderReq =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/compose-m3/render/$previewId.png")
            .build()
        client.newCall(renderReq).execute().use { response ->
          assertEquals("baked", response.header(ServeHttpServer.GENERATION_HEADER))
          assertTrue(response.header("Cache-Control")?.startsWith("public, max-age=300") == true)
        }
      }

      test("variant render remains non cacheable") {
        // A static bundle returns baked bytes, so this is a refusal unless the caller opts into the
        // snapshot, and the opted-in variant response must never be cached for another query.
        val req =
          Request.Builder()
            .url(
              "http://127.0.0.1:${server.port}/compose-m3/render/$previewId.png" +
                "?fontScale=1.5&fallback=baked",
            )
            .build()
        client.newCall(req).execute().use { response ->
          assertEquals("baked", response.header(ServeHttpServer.GENERATION_HEADER))
          assertEquals("no-store", response.header("Cache-Control"))
        }
      }

      test("a static bundle 404s the svg render lane") {
        // The .svg lane is routed and dispatched, but a bundle host has no daemon to run the
        // figma-svg
        // export, so it resolves to NotFound (only a daemon-backed ServeRenderHost produces SVG).
        val (code, _) = get("/compose-m3/render/$previewId.svg")
        assertEquals(404, code)
      }

      test("a static bundle 404s the full-page svg render lane") {
        // `?scroll=long` routes to the full-page (compose/figma-svg-long) lane; a bundle host has
        // no
        // daemon to run the expanded re-render, so it resolves to NotFound like the viewport SVG
        // lane.
        val (code, _) = get("/compose-m3/render/$previewId.svg?scroll=long")
        assertEquals(404, code)
      }

      test("a static bundle 404s the slots render lane") {
        // `.slots` is routed, but a bundle host has no daemon to capture a semantics tree, so it is
        // NotFound.
        val (code, _) = get("/compose-m3/render/$previewId.slots")
        assertEquals(404, code)
      }

      test("the rc render lane serves the captured remote compose document bytes") {
        // compose-m3 carries an `ir/<id>.rc`, served verbatim (octet-stream) for the in-browser
        // player.
        val req =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/compose-m3/render/$previewId.rc")
            .build()
        client.newCall(req).execute().use { r ->
          assertEquals(200, r.code)
          assertEquals(
            "application/octet-stream",
            r.body.contentType()?.let { "${it.type}/${it.subtype}" },
          )
          assertTrue(rcDocBytes.contentEquals(r.body.bytes()), "rc bytes served verbatim")
        }
      }

      test("the rc json lane projects the captured document") {
        // The same document as the `.rc` lane above, projected rather than copied: text for a
        // person,
        // a `diff` in a review, or `jq` in a script, where `.rc` is bytes for the in-browser
        // player.
        val (code, body) = get("/compose-m3/render/$previewId.rc.json")

        assertEquals(200, code)
        // The declared size: no layout pass ran, and `CoreDocument.getWidth()` would be 0.
        assertTrue(body.contains("\"width\": 100"), "declared header size: $body")
        // The named colour survives compilation as a `ColorConstant` plus its `NamedVariable`,
        // proving
        // the projection is of the compiled document.
        assertTrue(body.contains("ColorConstant"), "operations projected: $body")
        assertTrue(body.contains("RootLayoutComponent"), "layout tree projected: $body")
      }

      test("the rc json lane 422s a document it cannot inflate") {
        // A bundle baked on a newer Remote Compose alpha than this server links is a statement
        // about
        // one document, so 422 (not 500), naming the document and why.
        val (code, body) = get("/render/$previewId.rc.json?session=broken-rc")

        assertEquals(422, code)
        assertTrue(body.contains("cannot project"), "names the failure: $body")
      }

      for (suffix in listOf(".rc", ".rc.json")) {
        test("the document lanes keep their bytes out of shared caches: $suffix") {
          val req =
            Request.Builder()
              .url("http://127.0.0.1:${server.port}/compose-m3/render/$previewId$suffix")
              .build()
          client.newCall(req).execute().use { r ->
            assertEquals(200, r.code, "$suffix")
            assertEquals(
              "public, max-age=300, stale-while-revalidate=3600",
              r.header("Cache-Control"),
              suffix,
            )
          }
        }
      }

      test("the rc json lane refuses a document too large to project") {
        // The projection holds input, operation graph and expanded JSON at once, and uploads may
        // carry
        // up to 100 MB, so oversized documents get the same 422.
        val (code, body) = get("/render/$previewId.rc.json?session=huge-rc")

        assertEquals(422, code)
        assertTrue(body.contains("projection limit"), "names the limit: $body")
        // The `.rc` lane still hands over the bytes — it reads the file either way, and a browser
        // player is welcome to them.
        val (rcCode, _) = get("/render/$previewId.rc?session=huge-rc")
        assertEquals(200, rcCode)
      }

      test("api previews says which previews publish a remote compose document") {
        // The flag the UI builder's RC palette reads, so clients needn't probe `.rc` per preview.
        // `modes` can't answer this (both sessions are snapshot-backed).
        val (code, api) = get("/compose-m3/api/previews")
        assertEquals(200, code)
        assertTrue(api.contains("\"remoteCompose\":true"), "rc document capability: $api")

        val (bareCode, bare) = get("/api/previews?session=default-mod")
        assertEquals(200, bareCode)
        assertFalse(bare.contains("\"remoteCompose\":true"), "no rc sidecar, no claim: $bare")
      }

      test("a bundle without an rc sidecar 404s the rc render lane") {
        // default-mod carries no `ir/` tree, so the client-side player lane resolves to NotFound
        // rather
        // than serving an empty document.
        val (code, _) = get("/render/$previewId.rc?session=default-mod")
        assertEquals(404, code)
      }

      test("the viewer offers the in-browser canvas lane when a preview carries an rc document") {
        // compose-m3's preview has an `ir/<id>.rc` sidecar, so its viewer page advertises the RC
        // canvas
        // lane: the flag the transport JS keys on, the canvas, the mode radio, and the toggle
        // button.
        val (code, html) = get("/compose-m3/p/$previewId")
        assertEquals(200, code)
        assertTrue(html.contains("data-has-rc-doc=\"1\""), "viewer flags the rc document: $html")
        assertTrue(html.contains("id=\"cp-rc-canvas\""), "rc canvas element present")
        // The renderer combo replaces the old row of chips: `rc:camaelon-js` is the canvas lane.
        assertTrue(html.contains("id=\"cp-lane-select\""), "renderer combo present")
        assertTrue(html.contains("value=\"rc:camaelon-js\""), "camaelon-js player option present")
        assertTrue(html.contains("value=\"rc:cmp-wasm\""), "cmp-wasm player option present")
        assertTrue(html.contains("id=\"cp-rc-wasm\""), "cmp-wasm iframe present")
        assertTrue(html.contains("value=\"rc\""), "rc mode radio present")
        // The client-side lane JS loads the player and applies knob edits without a daemon
        // round-trip.
        val viewerJs = viewerSource()
        assertTrue(viewerJs.contains("/rc-player/bundle.js"), "the lane loads the player bundle")
        assertTrue(viewerJs.contains("RcdPlayer"), "the lane creates the Rc player")
        assertTrue(viewerJs.contains("setNamedFloatOverride"), "rc knob edits apply client-side")
      }

      test("the cmp wasm player distribution is served with wasm content type") {
        assertEquals(200 to "<html>cmp wasm</html>", get("/rc-player-wasm/"))
        val req =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/rc-player-wasm/rcPlayer.wasm")
            .build()
        client.newCall(req).execute().use { response ->
          assertEquals(200, response.code)
          assertEquals("application/wasm", response.body.contentType().toString())
          assertEquals("no-cache", response.header("Cache-Control"))
          assertTrue(response.header("ETag")?.isNotBlank() == true, "wasm response carries an ETag")
          assertTrue(
            byteArrayOf(0x00, 0x61, 0x73, 0x6d).contentEquals(response.body.bytes()),
            "wasm bytes served verbatim",
          )
        }
      }

      test("the viewer omits the canvas lane when the preview has no rc document") {
        // default-mod carries no `.rc` document, so the RC canvas lane's HTML (flag, canvas,
        // toggle) is
        // absent and its Remote Compose knobs stay on the daemon path.
        val (code, html) = get("/p/$previewId?session=default-mod")
        assertEquals(200, code)
        // The transport JS always *reads* `data-has-rc-doc`, so assert the attribute form (`="1"`)
        // is
        // absent rather than the bare name, plus the lane's HTML elements.
        assertTrue(
          !html.contains("data-has-rc-doc=\"1\""),
          "no rc-doc flag on a docless preview: $html",
        )
        assertTrue(!html.contains("id=\"cp-rc-canvas\""), "no rc canvas on a docless preview")
        assertTrue(
          !html.contains("id=\"cp-lane-select\""),
          "no renderer combo on a docless single-lane preview",
        )
      }

      test("the rc player bundle is served as javascript with a conditional-request etag") {
        // The vendored Remote Compose player, served from the CLI jar at `/rc-player/bundle.js` as
        // JS
        // with a content-hash ETag, so the viewer's canvas lane can load the `RC` global.
        val etag: String
        val req =
          Request.Builder().url("http://127.0.0.1:${server.port}/rc-player/bundle.js").build()
        client.newCall(req).execute().use { r ->
          assertEquals(200, r.code)
          assertEquals("text/javascript", r.body.contentType()?.let { "${it.type}/${it.subtype}" })
          val body = r.body.string()
          assertTrue(body.contains("RcdPlayer"), "the bundle exposes the RcdPlayer entry point")
          // The bundle wires a live custom host into every document; this server plays documents it
          // didn't write, so the inert-host shim must come after the player class is defined.
          val shim = body.lastIndexOf("Object.defineProperty(Player.prototype, \"customHost\"")
          assertTrue(shim > body.indexOf("window.RC = {"), "the inert-host shim follows the bundle")
          etag = r.header("ETag") ?: ""
          assertTrue(etag.isNotEmpty(), "carries a content-hash ETag")
        }
        // A conditional GET carrying the matching ETag gets a cheap 304 instead of re-downloading
        // the
        // ~640 KB bundle.
        val conditional =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/rc-player/bundle.js")
            .header("If-None-Match", etag)
            .build()
        client.newCall(conditional).execute().use { r -> assertEquals(304, r.code) }
      }

      test("the rc typefaces are served as a stylesheet plus the faces it declares") {
        // Without the vendored fonts the client-side lane paints generic families in the visitor's
        // own
        // fonts, unlike the PNG beside it.
        val cssReq =
          Request.Builder().url("http://127.0.0.1:${server.port}/rc-fonts/fonts.css").build()
        val css =
          client.newCall(cssReq).execute().use { r ->
            assertEquals(200, r.code)
            assertEquals("text/css", r.body.contentType()?.let { "${it.type}/${it.subtype}" })
            r.body.string()
          }
        for (face in ServeRcFonts.FACES) {
          assertTrue(
            css.contains("font-family:\"${face.family}\""),
            "declares ${face.family}: $css",
          )
          assertTrue(css.contains("/rc-fonts/${face.file}"), "points at ${face.file}: $css")
        }

        val face = ServeRcFonts.FACES.first()
        val etag: String
        val faceReq =
          Request.Builder().url("http://127.0.0.1:${server.port}/rc-fonts/${face.file}").build()
        client.newCall(faceReq).execute().use { r ->
          assertEquals(200, r.code)
          assertEquals("font/ttf", r.body.contentType()?.let { "${it.type}/${it.subtype}" })
          assertTrue(r.body.contentLength() > 1024, "the face carries its bytes")
          etag = r.header("ETag") ?: ""
          assertTrue(etag.isNotEmpty(), "carries a content-hash ETag")
        }
        // A repeat visitor revalidates instead of re-downloading a few hundred KB per face.
        val conditional =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/rc-fonts/${face.file}")
            .header("If-None-Match", etag)
            .build()
        client.newCall(conditional).execute().use { r -> assertEquals(304, r.code) }

        // The route serves a declared set, not an arbitrary classpath path.
        val (undeclared, _) = get("/rc-fonts/Roboto-Black.ttf")
        assertEquals(404, undeclared)
      }

      test("serve web assets are versioned and conditionally cacheable") {
        val scripts =
          listOf(
            "vue-runtime.js",
            "catalog-components.js",
            "compare-components.js",
            "design-components.js",
            "parity-components.js",
            "viewer-components.js",
            "remote-compose.js",
            "known-differences.js",
            "viewer.js",
            "spatial-view.js",
          )
        scripts.forEach { name ->
          val asset = ServeWebAssets.load(name) ?: error("$name missing")
          val versionedPath = "/assets/serve/${asset.version}/$name"
          val req = Request.Builder().url("http://127.0.0.1:${server.port}$versionedPath").build()
          client.newCall(req).execute().use { r ->
            assertEquals(200, r.code, name)
            assertEquals(
              "text/javascript",
              r.body.contentType()?.let { "${it.type}/${it.subtype}" },
              name,
            )
            assertEquals("public, max-age=31536000, immutable", r.header("Cache-Control"), name)
            assertEquals(asset.etag, r.header("ETag"), name)
          }
        }

        val asset = ServeWebAssets.load("vue-runtime.js") ?: error("Vue runtime missing")
        val versionedPath = "/assets/serve/${asset.version}/vue-runtime.js"
        val conditional =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}$versionedPath")
            .header("If-None-Match", asset.etag)
            .build()
        client.newCall(conditional).execute().use { r -> assertEquals(304, r.code) }

        client
          .newCall(
            Request.Builder()
              .url("http://127.0.0.1:${server.port}/assets/serve/stale/vue-runtime.js")
              .build(),
          )
          .execute()
          .use { r -> assertEquals(404, r.code) }

        client
          .newCall(
            Request.Builder()
              .url("http://127.0.0.1:${server.port}/assets/serve/vue-runtime.js")
              .build(),
          )
          .execute()
          .use { r ->
            assertEquals(200, r.code)
            assertEquals("no-cache", r.header("Cache-Control"))
          }
      }

      test("api previews advertises v3 and carries catalog provenance plus author overrides") {
        val (code, api) = get("/compose-m3/api/previews")
        assertEquals(200, code)
        // v3 = the payload carries the snapshot producer version native clients must agree with.
        assertTrue(api.contains("\"schema\":\"compose-preview-serve/v3\""), "schema v3: $api")
        assertTrue(api.contains("\"catalogVersion\":\"1.2.3\""), "catalog provenance: $api")
        // The declared `label` knob (from the sidecar) surfaces to a programmatic client.
        assertTrue(api.contains("\"overrides\":["), "overrides array present: $api")
        assertTrue(api.contains("\"key\":\"label\""), "declared knob key: $api")
        assertTrue(api.contains("\"value\":\"Tap me\""), "declared knob default value: $api")
        // The declared Remote Compose knob (from the `.remotecompose.json` sidecar) surfaces too,
        // with
        // its typed default (the `kind` discriminator + argb the connector round-trips).
        assertTrue(api.contains("\"remoteComposeKnobs\":["), "rc knobs array present: $api")
        assertTrue(api.contains("\"name\":\"shaderColor\""), "declared rc knob name: $api")
        assertTrue(api.contains("\"kind\":\"color\""), "rc knob typed default kind: $api")
        assertTrue(api.contains("\"argb\":\"#FF7DE2FF\""), "rc knob default argb: $api")
        assertTrue(api.contains("\"spatial\":false"), "flat-preview capability: $api")
        // A fully-served (non-degraded) session carries an empty degradations array.
        assertTrue(
          api.contains("\"degradations\":[]"),
          "empty degradations for a live-capable session: $api",
        )
      }

      test("spatial scene assets are served from canonical and query session routes") {
        for (path in
          listOf(
            "/spatial-view/spatial/$previewId/scene.json",
            "/spatial/$previewId/scene.json?session=spatial-view",
          )) {
          val (code, body) = get(path)
          assertEquals(200, code, path)
          assertTrue(body.contains("\"version\":1"), "$path: $body")
        }
        assertEquals(404, get("/spatial-view/spatial/$previewId/../scene.json").first)
        assertEquals(404, get("/spatial-view/spatial/$previewId/script.js").first)

        val (apiCode, api) = get("/spatial-view/api/previews")
        assertEquals(200, apiCode)
        assertTrue(api.contains("\"spatial\":true"), "spatial capability: $api")

        val (pageCode, page) = get("/spatial-view/p/$previewId")
        assertEquals(200, pageCode)
        assertTrue(page.contains("<cp-spatial-view"), page)
        assertTrue(page.contains("spatial-view.js"), page)
      }

      test("api previews surfaces the degradation reason for a snapshot-only session") {
        val (code, api) = get("/baked-only/api/previews")
        assertEquals(200, code)
        // The session-level reason rides alongside `trust`, so a programmatic client (the Figma
        // plugin)
        // sees WHY the session is snapshot-only without scraping the viewer HTML.
        assertTrue(api.contains("\"code\":\"catalog-baked-only\""), "degradation code: $api")
        assertTrue(api.contains("publishes no live bundle"), "human detail: $api")
      }

      test("the bare root serves the design-systems home index, not the default module") {
        val (code, body) = get("/")
        assertEquals(200, code)
        assertTrue(body.contains("Design systems"), "root is the systems index: $body")
        // A card links to the catalog's canonical path and shows a hero from the prebaked `/hero/`
        // lane, so the front door costs no renders.
        assertTrue(body.contains("href=\"/compose-m3/\""), "index card links to the system: $body")
        assertTrue(
          heroSrc(body)?.startsWith("/hero/compose-m3/") == true,
          "index card shows a prebaked hero: $body",
        )
        // Nothing the browser fetches (`src`, `href`) may point at the render lane. The `og:image`
        // meta
        // tag is inert until an unfurler reads it.
        assertTrue(
          !Regex("""(src|href)="[^"]*/compose-m3/render/""").containsMatchIn(body),
          "the front door does not put a render request on the server: $body",
        )
        // The unfurl image is a drawn card from `/social/`, not the small hero or a portrait
        // render.
        // See [ServeSocialCard].
        assertTrue(
          body.contains("""<meta property="og:image" content="http://"""),
          "the front door advertises an unfurl image: $body",
        )
        assertTrue(
          Regex("""<meta property="og:image" content="[^"]*/social/[0-9a-f]+\.png"""")
            .containsMatchIn(body),
          "the unfurl image is a drawn card: $body",
        )
        assertTrue(
          !Regex("""<meta property="og:image" content="[^"]*/compose-m3/render/""")
            .containsMatchIn(body),
          "…and no longer a catalog render: $body",
        )
        // …and it carries the card's size, so a fetcher lays the card out without downloading the
        // image first.
        assertTrue(body.contains("<meta property=\"og:image:width\""), "declares its width: $body")
        assertTrue(
          body.contains("<meta property=\"og:image:height\""),
          "declares its height: $body",
        )
        // It is NOT the default module's own preview grid.
        assertTrue(
          !body.contains("default-mod"),
          "root is the index, not the default module: $body",
        )
      }

      test("the component-browser home index includes plain local module sessions") {
        val localRegistry = ServeSessionRegistry(open = { null })
        localRegistry.register("shared:ui", host = burstHost, pinned = true)
        val localServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused",
              sessions = localRegistry,
              defaultSessionId = "shared:ui",
              isPublic = true,
              componentBrowser = true,
              catalogSessions = listOf("shared:ui"),
            )
            .also { it.start() }
        try {
          val request = Request.Builder().url("http://127.0.0.1:${localServer.port}/").build()
          val body = client.newCall(request).execute().use { it.body.string().orEmpty() }
          assertTrue(body.contains("href=\"/shared%3Aui/\""), body)
          assertTrue(body.contains("burst"), body)
          assertTrue(body.contains("class=\"cp-component-browser\""), body)

          val devRequest =
            Request.Builder().url("http://127.0.0.1:${localServer.port}/?chrome=dev").build()
          val devBody = client.newCall(devRequest).execute().use { it.body.string().orEmpty() }
          assertFalse(devBody.contains("class=\"cp-component-browser\""), devBody)
          assertTrue(
            devBody.contains("data-cp-interface-mode=\"dev\" aria-pressed=\"true\""),
            devBody,
          )
        } finally {
          localServer.stop()
          localRegistry.close()
        }
      }

      /**
       * Catalog / Dev is a visitor mode carried by cookie. `?chrome=` pins one request's
       * presentation without changing the visitor's mode.
       */
      test("the interface mode comes from a cookie, and the chrome query outranks it") {
        val localRegistry = ServeSessionRegistry(open = { null })
        localRegistry.register("shared:ui", host = burstHost, pinned = true)
        val localServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused",
              sessions = localRegistry,
              defaultSessionId = "shared:ui",
              isPublic = true,
              componentBrowser = true,
              catalogSessions = listOf("shared:ui"),
            )
            .also { it.start() }

        fun get(path: String, cookie: String? = null): Pair<String, List<String>> {
          val request =
            Request.Builder()
              .url("http://127.0.0.1:${localServer.port}$path")
              .apply { cookie?.let { header("Cookie", it) } }
              .build()
          return client.newCall(request).execute().use {
            it.body.string().orEmpty() to it.headers("Vary")
          }
        }

        try {
          // No cookie: the command's own default (`browse` → Catalog) still decides.
          val (plain, plainVary) = get("/")
          assertTrue(plain.contains("class=\"cp-component-browser\""), plain)
          // The body was chosen by a header the request may or may not carry, so a shared cache
          // must
          // not key these bytes on the URL alone.
          assertTrue(plainVary.any { it.contains("Cookie", ignoreCase = true) }, "$plainVary")

          val (dev, _) = get("/", cookie = "${ServeWeb.INTERFACE_MODE_COOKIE}=dev")
          assertFalse(dev.contains("class=\"cp-component-browser\""), dev)
          assertTrue(dev.contains("data-cp-interface-mode=\"dev\" aria-pressed=\"true\""), dev)

          // Other cookies on the same host are none of this switch's business.
          val (unrelated, _) =
            get("/", cookie = "cp_gh_auth=x; ${ServeWeb.INTERFACE_MODE_COOKIE}=nonsense")
          assertTrue(unrelated.contains("class=\"cp-component-browser\""), unrelated)

          // A permalink pins the presentation for that one request…
          val (pinned, pinnedVary) =
            get("/?chrome=catalog", cookie = "${ServeWeb.INTERFACE_MODE_COOKIE}=dev")
          assertTrue(pinned.contains("class=\"cp-component-browser\""), pinned)
          // …and answers without reading the cookie at all, so it keeps the wider cache key.
          assertFalse(pinnedVary.any { it.contains("Cookie", ignoreCase = true) }, "$pinnedVary")

          // Following it does not re-mode the visitor: the next plain URL is Dev again.
          val (after, _) = get("/", cookie = "${ServeWeb.INTERFACE_MODE_COOKIE}=dev")
          assertFalse(after.contains("class=\"cp-component-browser\""), after)
        } finally {
          localServer.stop()
          localRegistry.close()
        }
      }

      /**
       * `uses:` is Dev-only, and its route is gated by the same switch (404 in Catalog mode).
       * Matching is [PreviewUsageIndexTest]'s subject; this host has no source fetcher, so it
       * answers `available: false` rather than an empty list.
       */
      test("the uses index is Dev-mode only, and says so when it cannot answer") {
        val localRegistry = ServeSessionRegistry(open = { null })
        localRegistry.register("shared:ui", host = burstHost, pinned = true)
        val localServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused",
              sessions = localRegistry,
              defaultSessionId = "shared:ui",
              isPublic = true,
              componentBrowser = true,
              catalogSessions = listOf("shared:ui"),
            )
            .also { it.start() }

        fun get(path: String): Pair<Int, String> {
          val request = Request.Builder().url("http://127.0.0.1:${localServer.port}$path").build()
          return client.newCall(request).execute().use { it.code to it.body.string().orEmpty() }
        }

        try {
          val (catalogCode, _) = get("/api/uses?q=Button&chrome=catalog")
          assertEquals(404, catalogCode)

          val (devCode, devBody) = get("/api/uses?q=Button&chrome=dev")
          assertEquals(200, devCode)
          val dto = Json.parseToJsonElement(devBody).jsonObject
          assertFalse(dto.getValue("available").jsonPrimitive.content.toBoolean(), devBody)

          // The path form of the same route is gated identically — a canonical `/<system>/` URL is
          // not
          // a way around the mode.
          assertEquals(404, get("/shared%3Aui/api/uses?q=Button&chrome=catalog").first)
          assertEquals(200, get("/shared%3Aui/api/uses?q=Button&chrome=dev").first)
        } finally {
          localServer.stop()
          localRegistry.close()
        }
      }

      /**
       * Every route answers HEAD, the probe link unfurlers send. Before
       * [io.ktor.server.plugins.autohead.AutoHeadResponse] these were 405 or 404.
       */
      test("HEAD answers wherever GET does, with the same headers") {
        val paths =
          listOf(
            "/",
            "/status",
            "/version",
            "/compose-m3/",
            "/compose-m3/p/$previewId",
            "/compose-m3/render/$previewId.png",
            "/robots.txt",
            "/sitemap.xml",
          )
        for (path in paths) {
          val (headCode, headHeaders) = head(path)
          val (getCode, _, getHeaders) = getFull(path)
          assertEquals(getCode, headCode, "HEAD and GET disagree on status for $path")
          assertEquals(200, headCode, "HEAD $path")
          // The headers are what the probe is asking about: a HEAD that reported a different
          // content
          // type than the GET would be worse than no HEAD at all.
          assertEquals(
            getHeaders["Content-Type"],
            headHeaders["Content-Type"],
            "HEAD and GET disagree on content type for $path",
          )
          assertEquals(
            getHeaders["Cache-Control"],
            headHeaders["Cache-Control"],
            "HEAD and GET disagree on cache-control for $path",
          )
        }
      }

      /**
       * `AutoHeadResponse` runs the whole GET handler for a HEAD, which would let `curl -I` on
       * `bundle.zip` burn render capacity. Work lanes refuse HEAD with `405` + `Allow: GET`.
       */
      test("HEAD is refused on the lanes whose GET does real work") {
        for (path in listOf("/compose-m3/bundle.zip", "/compose-m3/bundle/$previewId")) {
          val (code, headers) = head(path)
          assertEquals(405, code, "HEAD $path must not run the GET handler")
          assertEquals("GET", headers["Allow"], "refusal names the method that works: $path")
        }
        // An override-bearing render is a daemon render; the bare path is the baked file an
        // unfurler
        // probes for og:image and must keep answering.
        assertEquals(
          405,
          head("/compose-m3/render/$previewId.png?fontScale=1.5").first,
          "an override render must not be triggered by a bodyless probe",
        )
        // Non-PNG products are made on demand regardless of query, so the suffix alone refuses
        // HEAD.
        for (suffix in listOf(".svg", ".slots", ".a11y", ".annotations", ".rc")) {
          assertEquals(
            405,
            head("/compose-m3/render/$previewId$suffix").first,
            "a bodyless probe must not produce $suffix",
          )
        }
        // A chrome-less story frame has no baked lane at all.
        assertEquals(405, head("/compose-m3/iframe.html?id=$previewId").first)
        assertEquals(200, head("/compose-m3/render/$previewId.png").first, "the bake still answers")
      }

      /**
       * The token gate runs before the HEAD refusal: `rejectBadToken` 404s to conceal routes, and a
       * `405` would reveal optional ones like `/history/render`.
       */
      test("an unauthenticated HEAD on a gated lane is concealed, not refused") {
        val gated =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "the-secret",
              sessions = registry,
              defaultSessionId = "default-mod",
              isPublic = false,
            )
            .also { it.start() }
        try {
          fun headOn(path: String): Pair<Int, okhttp3.Headers> {
            val req = Request.Builder().url("http://127.0.0.1:${gated.port}$path").head().build()
            client.newCall(req).execute().use { r ->
              return r.code to r.headers
            }
          }
          for (path in listOf("/bundle.zip", "/bundle/$previewId", "/render/$previewId.svg")) {
            val (code, headers) = headOn(path)
            assertEquals(404, code, "HEAD $path must conceal the route, not advertise it")
            assertEquals(null, headers["Allow"], "a concealed route names no methods: $path")
          }
          // With the token, the refusal is the one the work-lane guard exists to give.
          assertEquals(405, headOn("/bundle.zip?token=the-secret").first)
        } finally {
          gated.stop()
        }
      }

      /** A HEAD is a probe, not a visit: don't count it in view tallies. */
      test("a HEAD probe does not count as a view") {
        val path = "/compose-m3/p/$previewId"
        // Establish a baseline, then probe repeatedly: the tally must not move.
        get(path)
        val (_, afterGet) = get(path)
        val baseline = viewCount(afterGet)
        repeat(3) { head(path) }
        val (_, afterHeads) = get(path)
        // One more than the baseline: the GET that read the tally back, and none of the three
        // HEADs.
        assertEquals(
          baseline + 1,
          viewCount(afterHeads),
          "HEAD probes were counted as views: $afterHeads",
        )
      }

      /**
       * A viewer's `og:image` inherits the page query, so for an overridden view the baked
       * dimensions would be wrong; omit them.
       */
      test("an overridden viewer link declares no image dimensions") {
        val (_, plain) = get("/compose-m3/p/$previewId")
        assertTrue(
          plain.contains("<meta property=\"og:image:width\""),
          "baked view is measured: $plain",
        )

        val (_, overridden) = get("/compose-m3/p/$previewId?fontScale=1.5")
        assertTrue(
          overridden.contains("fontScale=1.5\">"),
          "the card still points at the overridden render: $overridden",
        )
        assertFalse(
          overridden.contains("og:image:width"),
          "baked dimensions must not describe an overridden render: $overridden",
        )
      }

      /**
       * `robots.txt` keeps browsing pages crawlable (the sitemap's purpose) and blocks the costly
       * render-with-overrides lane.
       */
      test("robots txt opens the browse surface and closes the render and code lanes") {
        val (code, body) = get("/robots.txt")
        assertEquals(200, code)
        assertTrue(body.startsWith("# compose-preview"), "robots.txt is the real file: $body")
        // The expensive lanes.
        for (closed in
          listOf("/playground", "/bundle.zip", "/wasm/", "/*/render/*?", "/*/compare")) {
          assertTrue(body.contains("Disallow: $closed"), "closes $closed: $body")
        }
        // No rule may match a landing, viewer, or baked PNG. Compared line-exactly because
        // `/*/render/*?` has the open form as a prefix.
        val rules = body.lines().map { it.trim() }
        for (open in
          listOf(
            "Disallow: /",
            "Disallow: /$",
            "Disallow: /*/p/",
            "Disallow: /*/render/",
            "Disallow: /*?",
          )) {
          assertFalse(rules.contains(open), "must not close the browse surface ($open): $body")
        }
        // Link unfurlers get their own group, without the crawl delay and without wildcard rules
        // their
        // simple prefix parsers would misread.
        assertTrue(body.contains("User-agent: Slackbot-LinkExpanding"), "names Slackbot: $body")
        assertTrue(
          body.contains("User-agent: Slack-ImgProxy"),
          "names Slack's image fetcher: $body",
        )
        assertTrue(body.contains("Sitemap: http://"), "advertises the sitemap: $body")
      }

      /**
       * The sitemap lists landings and viewers from remembered catalog metadata, so suspended
       * catalogs still appear.
       */
      test("sitemap lists catalog landings and their preview viewers") {
        val (code, body) = get("/sitemap.xml")
        assertEquals(200, code)
        assertTrue(body.startsWith("<?xml"), "sitemap is XML: $body")
        assertTrue(
          body.contains("<loc>http://127.0.0.1:${server.port}/</loc>"),
          "front door: $body",
        )
        assertTrue(body.contains("/compose-m3/</loc>"), "catalog landing: $body")
        assertTrue(body.contains("/compose-m3/p/$previewId</loc>"), "preview viewer: $body")
        // Not the images, and not the lanes robots.txt just closed — a sitemap that advertises what
        // robots.txt forbids is a contradiction a crawler reports as an error.
        assertFalse(body.contains("/render/"), "sitemap lists pages, not images: $body")
        assertFalse(body.contains("/compare"), "sitemap does not list the closed lanes: $body")
        // Unlisted catalogs are served but not published; they stay off the sitemap like they stay
        // off
        // the front door.
        assertFalse(
          body.contains("/baked-only/"),
          "unlisted catalogs are not in the sitemap: $body",
        )
      }

      test("a prebaked hero is served immutable, and revalidates to 304") {
        val src = heroSrc(get("/").second) ?: error("no prebaked hero on the front door")
        val req = Request.Builder().url("http://127.0.0.1:${server.port}$src").build()
        val etag =
          client.newCall(req).execute().use { r ->
            assertEquals(200, r.code)
            assertEquals("image/png", r.header("Content-Type")?.substringBefore(';'))
            assertEquals(
              "public, max-age=31536000, immutable",
              r.header("Cache-Control"),
              "the content-hashed hero URL can be cached forever",
            )
            assertTrue(r.body.bytes().isNotEmpty(), "hero bytes are served")
            r.header("ETag") ?: error("hero carries no ETag")
          }
        // A conditional request (a cache that chose to revalidate anyway) costs bytes, not a
        // render.
        val conditional =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}$src")
            .header("If-None-Match", etag)
            .build()
        client.newCall(conditional).execute().use { assertEquals(304, it.code) }
      }

      test("a presence heartbeat keeps a session alive and answers with nothing") {
        // 204, no body: a heartbeat isn't something a page can act on. Leasing the session is the
        // point — that is what stops the reaper closing a daemon under a visitor who is still
        // reading.
        val (code, body) = post("/compose-m3/api/presence")
        assertEquals(204, code)
        assertEquals("", body)
        // A catalog this server doesn't have is not an error either: an open tab whose catalog was
        // since removed should go quiet, not start reporting failures at the visitor.
        assertEquals(204, post("/no-such-system/api/presence").first)
      }

      test("an unknown hero name 404s") {
        assertEquals(404, get("/hero/compose-m3/0000000000000000.png").first)
      }

      test("the legacy query session lane still works") {
        val (code, body) = get("/?session=compose-m3")
        assertEquals(200, code)
        assertTrue(body.contains("com.example"), "query-lane landing lists the preview")

        val (viewerCode, _) = get("/p/$previewId?session=compose-m3")
        assertEquals(200, viewerCode)
      }

      test("format comparison is available on canonical and query session lanes") {
        val (pathCode, pathBody) = get("/compose-m3/compare")
        assertEquals(200, pathCode)
        assertTrue(pathBody.contains("id=\"cp-compare\""), "canonical comparison page: $pathBody")
        assertTrue(
          pathBody.contains(
            ">Compose Material 3</a><span class=\"cp-crumb-sep\" aria-hidden=\"true\">/</span>" +
              "<span class=\"cp-crumb-current\">Compare formats</span>",
          ),
          "the comparison breadcrumb — now in the site header — uses the catalog's human title: " +
            pathBody,
        )
        assertTrue(
          pathBody.contains("data-compare-format=\"rc\"") &&
            !pathBody.contains("data-compare-format=\"svg\""),
          "the page exposes the carried RC format without a dead SVG tab: $pathBody",
        )
        assertTrue(
          pathBody.contains("data-compare-format=\"reference\"") &&
            pathBody.contains("data-reference-neutral=\"/compose-m3/reference/red-design.png\"") &&
            pathBody.contains(
              "data-reference-detail-neutral=\"/compose-m3/compare/$previewId?reference=red-design\"",
            ),
          "the native comparison gallery also exposes the exact design reference: $pathBody",
        )
        assertTrue(
          pathBody.contains("data-rc-neutral=\"/compose-m3/render/$previewId.rc\""),
          "the path-mounted page keeps its RC document URL under the catalog path: $pathBody",
        )
        // ...and the page carries `#cp-report`, so the launcher's catalog half is shown.
        assertTrue(
          pathBody.contains("id=\"cp-report\"") &&
            pathBody.contains("data-cp-subject=\"these comparisons\""),
          "the comparison wall offers the catalog tracker: $pathBody",
        )
        assertTrue(
          pathBody.contains("### Which page") && !pathBody.contains("| Preview |"),
          "the wall's report is page-scoped — it names no preview it cannot honestly single out: " +
            pathBody,
        )

        val (queryCode, queryBody) = get("/compare?session=compose-m3")
        assertEquals(200, queryCode)
        assertTrue(
          queryBody.contains("data-rc-neutral=\"/render/$previewId.rc?session=compose-m3\""),
          "the legacy page keeps its session query on the RC document URL: $queryBody",
        )
        // The landing links only comparisons it can offer: RC and design-tool, no SVG.
        val landing = get("/compose-m3/").second
        assertTrue(
          landing.contains("href=\"/compose-m3/compare?format=rc\">Remote Compose players</a>") &&
            !landing.contains("format=svg"),
          "the catalog landing links the comparison formats it carries: $landing",
        )
        assertTrue(
          landing.contains("href=\"/compose-m3/compare?format=reference\">Figma</a>") &&
            landing.contains("href=\"/compose-m3/parity\">design parity</a>"),
          "the catalog landing compares against the design tool its references come from: $landing",
        )
      }

      test("design reference detail and inert raster are served on canonical routes") {
        val (pageCode, page) = get("/compose-m3/compare/$previewId?reference=red-design")
        assertEquals(200, pageCode)
        assertTrue(page.contains("id=\"cp-reference-compare\""), "reference detail: $page")
        assertTrue(page.contains(">Reference</h2>"), "reference lane: $page")
        assertTrue(page.contains(">Diff</h2>"), "diff lane: $page")
        assertTrue(page.contains(">Actual</h2>"), "actual lane: $page")
        assertTrue(page.contains("Source:</strong> figma · revision 7"), "provenance: $page")
        assertTrue(page.contains(">Red design review</a>"), "reference selector: $page")
        assertTrue(
          page.contains("reference=red-design-review"),
          "selector links every reference for the preview: $page",
        )

        val (reviewCode, reviewPage) =
          get("/compose-m3/compare/$previewId?reference=red-design-review")
        assertEquals(200, reviewCode)
        assertTrue(reviewPage.contains("Source:</strong> penpot · revision 8"), reviewPage)

        val request =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/compose-m3/reference/red-design.png")
            .build()
        client.newCall(request).execute().use { response ->
          assertEquals(200, response.code)
          assertEquals("image/png", response.header("Content-Type")?.substringBefore(';'))
          assertTrue(response.body.bytes().isNotEmpty())
        }
        assertEquals(404, get("/compose-m3/reference/missing.png").first)
        assertEquals(404, get("/compose-m3/compare/$previewId?reference=missing").first)
      }

      test("format comparison 404s when a session carries no alternate format") {
        assertEquals(404, get("/baked-only/compare").first)
      }

      test("an unknown system path 404s like a bad session") {
        assertEquals(404, get("/no-such-system/").first)
        assertEquals(404, get("/no-such-system/p/$previewId").first)
      }

      test("local browse sessions expose source from their contained module root") {
        val root =
          Files.createTempDirectory("local-browse-source").toFile().also { it.deleteOnExit() }
        val relative = "src/commonMain/kotlin/example/LocalButton.kt"
        File(root, relative).apply {
          parentFile.mkdirs()
          writeText(
            """
            package example

            import androidx.compose.material3.Button
            import androidx.compose.runtime.Composable

            @Composable
            fun LocalButton() {
              Button(onClick = {}) {}
            }
            """
              .trimIndent(),
          )
        }
        val localId = "example.LocalButton"
        val localHost =
          object : ServeHost {
            override val previews =
              listOf(
                ServePreview(
                  id = localId,
                  label = "Local button",
                  sourceFile = relative,
                  bodyLine = 7,
                ),
              )
            override val label = "local"

            override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
              RenderOutcome.Ok(png())

            override fun subscribeStream(
              previewId: String,
              overrides: PreviewOverrides,
              codec: StreamCodec?,
              maxFps: Int?,
              onUnavailable: ((String) -> Unit)?,
              onFrame: (StreamFrameParams) -> Unit,
            ): StreamHandle? = null

            override fun activeStreamCount(): Int = 0

            override fun close() {}
          }
        val localRegistry = ServeSessionRegistry(open = { null })
        localRegistry.register("local", host = localHost, pinned = true)
        val localServer =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "unused-in-public",
              sessions = localRegistry,
              defaultSessionId = "local",
              isPublic = true,
              componentBrowser = true,
              catalogSessions = listOf("local"),
              localSourceRoots = mapOf("local" to root),
            )
            .also { it.start() }
        try {
          fun localGet(path: String): Pair<Int, String> {
            val request = Request.Builder().url("http://127.0.0.1:${localServer.port}$path").build()
            return client.newCall(request).execute().use { it.code to it.body.string() }
          }

          val (pageCode, page) = localGet("/local/p/$localId")
          assertEquals(200, pageCode)
          assertTrue(page.contains("data-usage-src=\"/local/usage/$localId\""), page)

          val (sourceCode, source) = localGet("/local/usage/$localId")
          assertEquals(200, sourceCode)
          assertTrue(source.contains("LocalButton"), source)
          assertTrue(source.contains("Button(onClick"), source)
        } finally {
          localServer.stop()
        }
      }

      test("index_json serves a storybook stories index") {
        val (code, body) = get("/compose-m3/index.json")
        assertEquals(200, code)
        assertTrue(body.contains("\"v\":${StorybookCompat.INDEX_VERSION}"), "index version: $body")
        assertTrue(body.contains("\"entries\":"), "entries map: $body")
        assertTrue(body.contains("\"type\":\"story\""), "story-typed entry: $body")
        // The synthetic importPath encodes the native preview id, so a reader can recover it.
        assertTrue(
          body.contains("virtual:compose-preview/$previewId"),
          "entry importPath carries the native id: $body",
        )
        // The legacy query-session lane serves the same index.
        val (queryCode, queryBody) = get("/index.json?session=compose-m3")
        assertEquals(200, queryCode)
        assertTrue(queryBody.contains("\"entries\":"), "query-lane index: $queryBody")
      }

      test("iframe_html renders one story in isolation as an html page embedding the png") {
        // The native preview id is accepted verbatim by iframe.html (the deep-link escape hatch),
        // so
        // this doesn't depend on how the story id is minted from the label.
        val req =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/compose-m3/iframe.html?id=$previewId")
            .build()
        client.newCall(req).execute().use { r ->
          assertEquals(200, r.code)
          assertEquals("text/html", r.body.contentType()?.let { "${it.type}/${it.subtype}" })
          val body = r.body.string()
          assertTrue(body.startsWith("<!doctype html>"), "is an html document: $body")
          assertTrue(body.contains("src=\"data:image/png;base64,"), "embeds the render png: $body")
        }
      }

      test("iframe_html 400s a missing id and 404s an unknown one") {
        assertEquals(400, get("/compose-m3/iframe.html").first)
        assertEquals(404, get("/compose-m3/iframe.html?id=no.such.Story").first)
      }

      test("iframe_html format svg 404s on a static bundle") {
        // The SVG lane inlines the figma-svg export, which only a daemon-backed host produces; a
        // static
        // ServeBundleHost 404s it just like the /render/<id>.svg lane does.
        assertEquals(404, get("/compose-m3/iframe.html?id=$previewId&format=svg").first)
      }
    }
}

/** The projection bound this suite configures, so its oversized fixture stays a kilobyte. */
private const val PROJECTION_LIMIT = 1024

private val previewId = "com.example.Red"

/** Distinct bytes so a test can tell a published player raster from the baked snapshot. */
private fun publishedPng(): ByteArray =
  ByteArrayOutputStream()
    .also { ImageIO.write(BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB), "png", it) }
    .toByteArray()

private fun png(): ByteArray =
  ByteArrayOutputStream()
    .also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it) }
    .toByteArray()

/** Bytes that are not a document at all — the 422 lane's fixture. */
private val notADocument = byteArrayOf(0x52, 0x43, 0x01, 0x02, 0x03)

private fun bundle(
  label: String,
  title: String? = null,
  overrides: List<PreviewOverrideDeclaration> = emptyList(),
  remoteComposeKnobs: List<RemoteComposeKnobDeclaration> = emptyList(),
  degradations: List<ServeDegradation> = emptyList(),
  rcDoc: ByteArray? = null,
  designReference: Boolean = false,
  parityFeed: Boolean = false,
  stagesRcCompare: Boolean = false,
  tagIndex: Boolean = false,
  spatial: Boolean = false,
  /** False builds the `--bundles` / upload shape: the same host type without `catalog.json`. */
  isCatalog: Boolean = true,
  catalogVersion: String? = null,
): ServeBundleHost {
  val dir = Files.createTempDirectory("routing-$label").toFile().also { it.deleteOnExit() }
  File(dir, "index.html").writeText("<html></html>")
  File(dir, "previews").apply { mkdirs() }
  File(dir, "previews/$previewId.png").writeBytes(png())
  if (spatial) {
    val spatialDir = File(dir, "previews/$previewId.spatial").apply { mkdirs() }
    File(spatialDir, "scene.json").writeText("""{"version":1,"units":"dp"}""")
    File(spatialDir, "panel.png").writeBytes(byteArrayOf(4, 5, 6))
  }
  if (rcDoc != null) {
    File(dir, "ir").apply { mkdirs() }
    File(dir, "ir/$previewId.rc").writeBytes(rcDoc)
  }
  if (designReference) {
    val references = File(dir, "references").apply { mkdirs() }
    File(references, "red-design.png").writeBytes(png())
    File(references, "index.json")
      .writeText(
        Json.encodeToString(
          DesignReferenceManifest.serializer(),
          DesignReferenceManifest(
            references =
              listOf(
                DesignReference(
                  id = "red-design",
                  previewId = previewId,
                  label = "Red design",
                  raster =
                    DesignReferenceRaster("references/red-design.png", width = 2, height = 2),
                  source = DesignReferenceSource(provider = "figma", revision = "7"),
                ),
                DesignReference(
                  id = "red-design-review",
                  previewId = previewId,
                  label = "Red design review",
                  raster =
                    DesignReferenceRaster("references/red-design.png", width = 2, height = 2),
                  source = DesignReferenceSource(provider = "penpot", revision = "8"),
                ),
              ),
          ),
        ),
      )
  }
  if (tagIndex) {
    // The published element index as `scripts/design-artifacts/tag-index.mjs` writes it: a unique
    // tag with a box, a unique tag with only zero-area boxes (still an identity), and a tag on
    // two nodes (not an identity).
    File(dir, ServeTagIndexStore.DIRECTORY).apply { mkdirs() }
    File(dir, "${ServeTagIndexStore.DIRECTORY}/${ServeTagIndexStore.INDEX_FILE}")
      .writeText(
        Json.encodeToString(
          TagIndexManifest.serializer(),
          TagIndexManifest(
            previews =
              mapOf(
                previewId to
                  mapOf(
                    "glyph" to
                      WireTagEntry(
                        count = 1,
                        bounds = AnnotationBounds(x = 18, y = 18, width = 24, height = 24),
                        space = ServeSemanticsTags.RENDER_PIXELS,
                      ),
                    "plain-marker" to
                      WireTagEntry(count = 1, space = ServeSemanticsTags.RENDER_PIXELS),
                    "row" to
                      WireTagEntry(
                        count = 2,
                        bounds = AnnotationBounds(x = 0, y = 0, width = 90, height = 20),
                        space = ServeSemanticsTags.RENDER_PIXELS,
                      ),
                  ),
              ),
          ),
        ),
      )
  }
  if (parityFeed) {
    File(dir, ParityActivity.DIRECTORY).apply { mkdirs() }
    File(dir, "${ParityActivity.DIRECTORY}/${ParityActivity.FILE}")
      .writeText(
        Json.encodeToString(
          ParityActivity.serializer(),
          ParityActivity(
            generatedAt = "2026-08-06T09:12:00Z",
            windowDays = 30,
            code =
              CodeLane(
                repo = "yschimke/compose-ai-tools",
                ref = "main",
                events =
                  listOf(
                    CodeEvent(
                      sha = "4e73ec2b9f0a1c3d5e7f9a1b3c5d7e9f0a1b3c5d",
                      subject = "fix: red is too red",
                      at = "2026-08-05T10:00:00Z",
                      previewIds = listOf(previewId),
                      components = listOf("Red"),
                    ),
                  ),
              ),
            figma =
              FigmaLane(
                fileKey = "abc123",
                fileName = "Compose M3",
                comments =
                  listOf(
                    FigmaCommentEvent(
                      id = "c1",
                      at = "2026-08-04T10:00:00Z",
                      message = "swatch is off",
                      nodeId = "51592:4768",
                      components = listOf("Blue"),
                    ),
                  ),
              ),
            gaps =
              listOf(
                MappingGap(
                  kind = MappingGap.Kind.UNMAPPED_DESIGN_NODE,
                  detail = "Figma component with no code entry",
                  ref = "figma:abc123/1:2",
                ),
              ),
          ),
        ),
      )
  }
  if (overrides.isNotEmpty()) {
    val sidecar =
      Json.encodeToString(
        PreviewOverridesPayload.serializer(),
        PreviewOverridesPayload(overrides),
      )
    File(dir, "previews/$previewId.overrides.json").writeText(sidecar)
  }
  if (remoteComposeKnobs.isNotEmpty()) {
    val sidecar =
      Json.encodeToString(
        RemoteComposeDeclarationsPayload.serializer(),
        RemoteComposeDeclarationsPayload(remoteComposeKnobs),
      )
    File(dir, "previews/$previewId.remotecompose.json").writeText(sidecar)
  }
  return ServeBundleHost(
    dir,
    label = label,
    isCatalog = isCatalog,
    title = title,
    provenance =
      catalogVersion?.let {
        ServeWeb.CatalogProvenance(
          repo = "yschimke/compose-ai-tools",
          branch = "design-artifacts/$label",
          toolVersion = it,
        )
      },
    degradations = degradations,
    stagesRcCompare = stagesRcCompare,
  )
}

/**
 * A baked catalog with the published `figma/<slug>.svg`, so the `.svg` lane serves something. It is
 * as static as the PNG, so an override on it is a silent drop.
 */
private fun svgBundle(label: String): ServeBundleHost {
  val dir = Files.createTempDirectory("routing-$label").toFile().also { it.deleteOnExit() }
  File(dir, "index.html").writeText("<html></html>")
  File(dir, "previews").apply { mkdirs() }
  File(dir, "previews/$previewId.png").writeBytes(png())
  val figma = File(dir, "figma").apply { mkdirs() }
  // Layered the way a real `compose/figma-svg` export is — a `<g id="…">` per composable, nested
  // as the composables nest — because that structure is what the `?exploded=1` lane splits on.
  File(figma, "$previewId.svg")
    .writeText(
      """
      <svg xmlns="http://www.w3.org/2000/svg" width="40" height="60" viewBox="0 0 40 60">
      <g transform="translate(0, 0)">
        <g id="Card">
          <rect x="0" y="0" width="40" height="60" fill="#FFFFFF"/>
          <g id="Text"><text x="4" y="20">hi</text></g>
        </g>
      </g>
      </svg>
      """
        .trimIndent(),
    )
  return ServeBundleHost(dir, label = label, figmaDir = figma, isCatalog = true)
}

/** The viewer's rendered view tally, or 0 when the page shows none. */
private fun viewCount(html: String): Int =
  // …through the marker element the tally is wrapped in (`ServeWeb.VOLATILE_ATTR`).
  Regex("""cp-viewer-engage[^>]*>(?:<[^>]*>)?([\d,]+)""")
    .find(html)
    ?.groupValues
    ?.get(1)
    ?.replace(",", "")
    ?.toIntOrNull() ?: 0

/** The `src` of the first hero `<img>` on the home index, or null when there is none. */
private fun heroSrc(html: String): String? =
  Regex("""<img[^>]*src="(/hero/[^"]+)"""").find(html)?.groupValues?.get(1)
