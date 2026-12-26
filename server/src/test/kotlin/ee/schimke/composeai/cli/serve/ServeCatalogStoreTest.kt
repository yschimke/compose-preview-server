package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.bundle.BundleReader
import ee.schimke.composeai.bundle.BundleVerifier
import ee.schimke.composeai.bundle.TrustStore
import ee.schimke.composeai.bundle.TrustedBranch
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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

/**
 * Coverage for [ServeCatalogStore]: fetching a published `design-artifacts/<system>` catalog and
 * registering it as a read-only session, trusted by origin when the branch is in the trust store.
 * The network is stubbed via the injected fetcher.
 */
val ServeCatalogStoreTest by testSuite {
  testFixture {
    object {
      val registered = LinkedHashMap<String, ServeBundleHost>()

      val registeredWasm = LinkedHashMap<String, File>()

      /** Loads [catalog] and returns the host's resolved hero. */
      fun heroOf(catalog: String): String? {
        assertTrue(
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                when {
                  url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
                  url.endsWith(".png") -> png()
                  else -> null
                }
              },
            )
            .load("glimmer-catalog") is ServeCatalogStore.Result.Ok,
        )
        return registered.getValue("glimmer-catalog").declaredHeroPreviewId
      }

      // `fetch` stays the LAST parameter so the trailing-lambda call sites below keep binding to
      // it.
      fun store(
        trust: TrustStore,
        maxImages: Int = 1000,
        // The baked vectors are filled off the publish path, so tests run that pass inline by
        // default
        // and assert against a settled catalog exactly as they did when it was synchronous.
        figmaExecutor: java.util.concurrent.Executor = java.util.concurrent.Executor { it.run() },
        root: File = tempRoot(),
        fetch: (String) -> ByteArray? = fetcher(),
      ): ServeCatalogStore =
        ServeCatalogStore(
          root = root,
          register = { n, h -> registered[n] = h },
          trust = { trust },
          fetch = fetch,
          registerWasm = { s, d ->
            if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
          },
          maxImages = maxImages,
          figmaExecutor = figmaExecutor,
        )

      /**
       * Loads [catalog] beside a published `rc-compare-summary.json` and returns the staged view.
       */
      fun stagedRcCompare(
        catalog: String,
        summary: String,
        requested: MutableList<String> = CopyOnWriteArrayList(),
        trust: TrustStore = TrustStore.EMPTY,
        rcDoc: ByteArray = byteArrayOf(0x52, 0x43, 0x01),
      ): ServeBundleHost {
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/catalog.json") -> catalog.toByteArray()
            url.endsWith("/${ServeRcCompare.SUMMARY_FILE}") -> summary.toByteArray()
            url.endsWith(".png") -> png()
            url.endsWith(".rc") -> rcDoc
            else -> null
          }
        }
        assertTrue(store(trust, fetch = fetch).load("compose-m3") is ServeCatalogStore.Result.Ok)
        return registered.getValue("compose-m3")
      }

      val trustedCompose =
        TrustStore(
          branches =
            listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/compose-m3")),
        )

      /**
       * remote-compose-examples' pressure gauge: a trusted `.rc` baked by a web player, no alias.
       */
      fun documentOnlyCatalog(rcDoc: ByteArray): ServeBundleHost =
        stagedRcCompare(
          """{"schema":"design-parity-catalog/v1","system":"compose-m3",
        "renderer":"Remote Compose web player 1:cb84224aae12e593","components":[
        {"componentId":"advanced-samples/pressure-gauge",
         "rcDocument":"documents/advanced-samples/pressure-gauge.rc",
         "images":[{"path":"images/advanced-samples/pressure-gauge.png"}]}]}""",
          harnessSummary(PRESSURE_GAUGE),
          trust = trustedCompose,
          rcDoc = rcDoc,
        )

      /**
       * Load a catalog whose known-difference document names two artifacts for `glyph`, with
       * [index] served (or not) as the published artifact list.
       */
      fun loadWithArtifactIndex(
        index: String?,
        document: String = DERIVATION_REJECTS,
      ): Pair<ServeHost, List<String>> {
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val requested = CopyOnWriteArrayList<String>()
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/known-differences-index.json") -> index?.encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.contains("/parity/known-differences/") -> "artifact".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        return registered.getValue("compose-m3") to requested.toList()
      }

      /**
       * A catalog whose only optional extra is its parity issue index, fetched through one seam.
       */
      fun loadWithIssueIndexOutcome(
        issues: BranchFetch,
      ): Pair<ServeCatalogStore.Result, List<String>> {
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val asked = CopyOnWriteArrayList<String>()
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            networkFetch = { url, _ ->
              asked += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  BranchFetch.Ok(catalog.encodeToByteArray())
                url.endsWith("/parity/issues.json") -> issues
                url.endsWith(".png") -> BranchFetch.Ok(png())
                else -> BranchFetch.NotFound
              }
            },
          )
        return store.load("compose-m3") to asked.toList()
      }

      val trustedBranch =
        TrustStore(
          branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
        )

      val liveBundleBytes: ByteArray by lazy {
        polyglotBundle(
          """{"schemaVersion":8,"backend":"desktop","previewIds":["FilledButton_Dark"],
         "coverPreviewId":"FilledButton_Dark","classpath":[{"kind":"module","path":"classes/app.jar"}],
         "modulePath":":app","producedBy":"test"}""",
        )
      }

      /**
       * A branch resolving one commit and serving the catalog and its liveBundle, counting bundle
       * reads. Answers under both pinned and branch-name bases.
       */
      fun liveBundleBranch(
        commit: String,
        bundleReads: java.util.concurrent.atomic.AtomicLong,
        serveFeed: Boolean = true,
      ): (String) -> ByteArray? = { url ->
        when {
          url ==
            ServeCatalogRevision.commitsFeedUrl(
              "yschimke/compose-ai-tools",
              "design-artifacts/compose-m3",
            ) -> if (serveFeed) feed(commit).encodeToByteArray() else null
          url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> liveBundleCatalogJson.toByteArray()
          url.endsWith("bundle/compose-m3-bundle.png") -> {
            bundleReads.incrementAndGet()
            liveBundleBytes
          }
          url.contains("bundle/previews/") -> null
          url.endsWith(".png") -> png()
          else -> null
        }
      }

      // --- Trusted server-side re-render (--allow-render-trusted) gating ---
      val buildCalls = mutableListOf<Pair<String, ServeCatalogStore.CatalogSource>>()

      val trustBranches =
        TrustStore(
          branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
        )

      fun storeWithBuilder(
        trust: TrustStore,
        catalog: String,
        builderResult: Boolean,
      ): ServeCatalogStore =
        ServeCatalogStore(
          root = tempRoot(),
          register = { n, h -> registered[n] = h },
          trust = { trust },
          fetch = { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
              url.endsWith(".png") -> png()
              else -> null
            }
          },
          buildTrustedSource = { system, source, _, _ ->
            buildCalls += system to source
            builderResult
          },
        )

      val trustedBranches =
        TrustStore(
          branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
        )
    }
  }
    .asContextForEach {
      test("a function-name hero resolves through the images' daemon preview ids") {
        // A @CatalogVariant function publishes under its parent's slug, so neither the exact-id nor
        // the
        // componentId-slug path finds it.
        assertEquals(
          "card__ideal__default__content-action",
          heroOf(glimmerCatalog("CardActionSticker")),
        )
        // A component's own function leads with its default render, not a `_VARIANT_` sibling.
        assertEquals("button__ideal__default", heroOf(glimmerCatalog("ButtonSticker")))
      }

      test("a componentId hero still wins over the function-name lookup") {
        assertEquals("card__ideal__default", heroOf(glimmerCatalog("Card")))
        assertEquals(null, heroOf(glimmerCatalog("NoSuchSticker")))
      }

      test("component parameters survive catalog loading") {
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Layout/Row","parameters":[
              {"name":"spacing","type":"Dp","hasDefault":true},
              {"name":"content","type":"RowScope.() -> Unit","composableSlot":true}],
             "images":[{"path":"images/layout-row/ideal__default.png"}]}]}
          """
            .trimIndent()

        assertTrue(
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                when {
                  url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
                  url.endsWith(".png") -> png()
                  else -> null
                }
              },
            )
            .load("compose-m3") is ServeCatalogStore.Result.Ok,
        )

        assertEquals(
          listOf(
            ServeComponentParameter("spacing", "Dp", hasDefault = true),
            ServeComponentParameter("content", "RowScope.() -> Unit", composableSlot = true),
          ),
          registered.getValue("compose-m3").previews.single().componentParameters,
        )
      }

      test("a declaration-only builder catalog registers without preview images") {
        val catalog =
          """{"schema":"design-parity-catalog/v1","system":"lovelace","components":[],"uiBuilderFile":"ui-builder.json"}"""
        val builder =
          """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":"lovelace"}}"""
        var declaration: String? = builder
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder.json") -> declaration?.encodeToByteArray()
              else -> null
            }
          }

        assertTrue(store.load("lovelace") is ServeCatalogStore.Result.Ok)
        assertTrue(registered.getValue("lovelace").previews.isEmpty())
        val served = assertNotNull(store.uiBuilderCatalog("lovelace"))
        assertEquals(builder, served.readText())

        // Losing the only usable asset cannot replace the working generation with an empty one.
        for (invalid in
          listOf(
            null,
            "{}",
            """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{}}""",
            """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":"  "}}""",
          )) {
          declaration = invalid
          assertTrue(store.load("lovelace") is ServeCatalogStore.Result.Failed)
          assertEquals(builder, assertNotNull(store.uiBuilderCatalog("lovelace")).readText())
        }
      }

      test("empty inventories require a usable builder declaration") {
        val catalog =
          """{"schema":"design-parity-catalog/v1","system":"lovelace","components":[],"uiBuilderFile":"ui-builder.json"}"""
        for (declaration in
          listOf(
            null,
            "not json",
            "{}",
            """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{}}""",
            """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":""}}""",
            """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":"  "}}""",
            """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":null}}""",
          )) {
          val store =
            store(TrustStore.EMPTY) { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/ui-builder.json") -> declaration?.encodeToByteArray()
                else -> null
              }
            }
          assertTrue(store.load("lovelace") is ServeCatalogStore.Result.Failed)
          assertNull(store.uiBuilderCatalog("lovelace"))
        }
      }

      test("invalid image declarations cannot replace the working preview generation") {
        var imagePath = "images/card.png"
        val builder =
          """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":"lovelace"}}"""
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                """{"schema":"design-parity-catalog/v1","system":"lovelace","uiBuilderFile":"ui-builder.json",
              "components":[{"componentId":"Card","images":[{"path":"$imagePath"}]}]}"""
                  .encodeToByteArray()
              url.endsWith("/ui-builder.json") -> builder.encodeToByteArray()
              url.endsWith("/images/card.png") -> png()
              else -> null
            }
          }
        assertTrue(store.load("lovelace") is ServeCatalogStore.Result.Ok)
        val servedDir = assertNotNull(store.liveDir("lovelace"))
        val servedPreview = registered.getValue("lovelace").previews.single().id

        for (invalid in listOf("outside/card.png", "images/card.jpg", "images/../card.png")) {
          imagePath = invalid
          assertTrue(store.load("lovelace") is ServeCatalogStore.Result.Failed, invalid)
          assertEquals(servedDir, store.liveDir("lovelace"))
          assertEquals(servedPreview, registered.getValue("lovelace").previews.single().id)
          assertEquals(builder, assertNotNull(store.uiBuilderCatalog("lovelace")).readText())
        }
      }

      test("a builder declaration cannot hide an outage of declared preview images") {
        val catalog =
          """{"schema":"design-parity-catalog/v1","system":"lovelace","uiBuilderFile":"ui-builder.json",
      "components":[{"componentId":"Card","images":[{"path":"images/card.png"}]}]}"""
        val builder =
          """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"platform":"lovelace"}}"""
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder.json") -> builder.encodeToByteArray()
              else -> null
            }
          }
        assertTrue(store.load("lovelace") is ServeCatalogStore.Result.Failed)
      }

      test("failure-only catalog registers visible diagnostic cards") {
        val broken =
          """
          {"schema":"design-parity-catalog/v1","system":"broken","components":[],"failures":[
            {"id":"render-failed--button-filled","componentId":"Button/Filled",
             "preview":"FilledButtonPreview","phase":"render",
             "errorClass":"java.lang.NoSuchMethodError","message":"boom","group":"Buttons"}]}
          """
            .trimIndent()
        val result =
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                if (url.endsWith("/${ServeCatalogStore.CATALOG_FILE}")) broken.toByteArray()
                else null
              },
            )
            .load("broken")

        assertEquals(ServeCatalogStore.Result.Ok("broken", 1, "unverified", 1), result)
        val preview = registered.getValue("broken").previews.single()
        assertEquals("Button/Filled", preview.componentId)
        assertEquals("java.lang.NoSuchMethodError", preview.renderFailure?.errorClass)
        assertEquals("boom", preview.renderFailure?.message)
      }

      test("failure ids are route safe and collision safe") {
        val broken =
          """
          {"schema":"design-parity-catalog/v1","system":"broken","components":[],"failures":[
            {"id":"../../outside","componentId":"Button/Filled","preview":"Button Preview",
             "errorClass":"First","message":"one"},
            {"id":"../outside","componentId":"Button/Filled","preview":"Button Preview",
             "errorClass":"Second","message":"two"}]}
          """
            .trimIndent()
        val result =
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                if (url.endsWith("/${ServeCatalogStore.CATALOG_FILE}")) broken.toByteArray()
                else null
              },
            )
            .load("broken")

        assertEquals(ServeCatalogStore.Result.Ok("broken", 2, "unverified", 2), result)
        assertEquals(
          listOf(
            "render-failed--button-filled--button-preview",
            "render-failed--button-filled--button-preview--2",
          ),
          registered.getValue("broken").previews.map { it.id },
        )
      }

      test("long failure ids stay within filesystem filename limits") {
        val sharedPrefix =
          "module_3a6d656469613a73616d706c65__module_6d656469613a73616d706c65__" +
            "com.google.android.horologist.media.sample.tile.MediaCollectionsTileRendererKt." +
            "MediaCollectionWidgetPreview." +
            "a".repeat(120)
        val broken =
          """
      {"schema":"design-parity-catalog/v1","system":"horologist","components":[],"failures":[
        {"id":"f1","componentId":"media-sample-mediacollectionwidgetrectangularpreview",
         "preview":"${sharedPrefix}Rectangular","errorClass":"First","message":"one"},
        {"id":"f2","componentId":"media-sample-mediacollectionwidgetrectangularpreview",
         "preview":"${sharedPrefix}Squircle","errorClass":"Second","message":"two"}]}
      """
            .trimIndent()
        val result =
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                if (url.endsWith("/${ServeCatalogStore.CATALOG_FILE}")) broken.toByteArray()
                else null
              },
            )
            .load("horologist")

        assertEquals(ServeCatalogStore.Result.Ok("horologist", 2, "unverified", 2), result)
        val ids = registered.getValue("horologist").previews.map { it.id }
        assertEquals(2, ids.toSet().size)
        ids.forEach { id ->
          assertTrue(id.startsWith("render-failed--"), "expected render-failed-- prefix: $id")
          assertTrue(
            id.length <= ServeCatalogStore.MAX_FAILURE_ROUTE_ID_LENGTH,
            "id too long (${id.length}): $id",
          )
        }
      }

      test("the image cap rejects a catalog instead of silently truncating it") {
        // Lazy fetching makes the ceiling count declared previews. A partial catalog isn't a safe
        // fallback (components silently vanish from navigation), so the generation is rejected
        // before
        // registration.
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val missing = "images/button-filled/ideal__default__dark.png"
        val result =
          store(
              trust,
              fetch = { url ->
                when {
                  url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                    threeImageCatalogJson.toByteArray()
                  url.endsWith(missing) -> null
                  url.endsWith(".png") -> png()
                  else -> null
                }
              },
              maxImages = 2,
            )
            .load("compose-m3")

        assertEquals(
          ServeCatalogStore.Result.Failed("compose-m3", "catalog exceeds the 2 image limit"),
          result,
        )
        assertFalse(registered.containsKey("compose-m3"))
      }

      test("a catalog publishes every declared preview before its images are fetched") {
        val requested = CopyOnWriteArrayList<String>()
        val fetcher: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
              eightImageCatalogJson.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val result = store(TrustStore.EMPTY, fetch = fetcher).load("compose-m3")

        // Every declared card is published…
        assertEquals(8, (result as ServeCatalogStore.Result.Ok).previewCount)
        val host = registered.getValue("compose-m3")
        assertEquals(8, host.previews.size)
        // …on a small sample of images, not all eight. This is the whole point: `catalog.json`
        // names
        // every card, so the grid is complete long before the pixels are.
        val imagesAtPublish = requested.count { it.endsWith(".png") }
        assertTrue(imagesAtPublish <= 3, "published after $imagesAtPublish image fetches")

        // A card whose pixels were never fetched still renders — the host fills it on first use.
        val cold = "button-filled__v8"
        assertTrue(host.previews.any { it.id == cold })
        assertTrue(host.render(cold, PreviewOverrides()) is RenderOutcome.Ok)
        assertEquals(imagesAtPublish + 1, requested.count { it.endsWith(".png") })

        // …and only once: the second read comes off disk.
        assertTrue(host.render(cold, PreviewOverrides()) is RenderOutcome.Ok)
        assertEquals(imagesAtPublish + 1, requested.count { it.endsWith(".png") })
      }

      test("a published capture is offered on its card and fetched only when watched") {
        val requested = CopyOnWriteArrayList<String>()
        val fetcher: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> motionCatalogJson.toByteArray()
            url.endsWith(".png") -> png()
            url.endsWith(".apng") -> byteArrayOf(1, 2, 3)
            else -> null
          }
        }
        store(TrustStore.EMPTY, fetch = fetcher).load("compose-m3")
        val host = registered.getValue("compose-m3")

        val preview = host.previews.single { it.id == "switch-on__ideal__default__dark" }
        // The traversal attempt is gone; the legitimate capture is offered with its caption intact.
        val motion = preview.motion.single()
        assertEquals("switch-on__ideal__default__dark", motion.id)
        assertEquals("interaction", motion.kind)
        assertEquals("Toggle off and back on.", motion.caption)
        assertEquals(".apng", motion.extension)

        // Nothing was fetched to publish it: captures are heavy and rarely opened.
        assertEquals(0, requested.count { it.endsWith(".apng") })

        // It lands on first watch, and only once — the second read comes off disk.
        assertContentEquals(byteArrayOf(1, 2, 3), host.motionBytes(motion.id, ".apng"))
        assertEquals(1, requested.count { it.endsWith(".apng") })
        assertContentEquals(byteArrayOf(1, 2, 3), host.motionBytes(motion.id, ".apng"))
        assertEquals(1, requested.count { it.endsWith(".apng") })
      }

      test("a capture request cannot choose an id or a type the catalog never published") {
        val fetcher: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> motionCatalogJson.toByteArray()
            url.endsWith(".png") -> png()
            else -> byteArrayOf(1, 2, 3)
          }
        }
        store(TrustStore.EMPTY, fetch = fetcher).load("compose-m3")
        val host = registered.getValue("compose-m3")
        val id = "switch-on__ideal__default__dark"

        // These bytes come off a delivery branch, so the suffix a request asks for must never be
        // what
        // decides how they are typed — the declared extension is, and this id declared `.apng`.
        assertNull(host.motionBytes(id, ".gif"))
        // Nor may a request name a capture the catalog never declared, however plausible the id.
        assertNull(host.motionBytes("switch-on__ideal__default__light", ".apng"))
        assertNull(host.motionBytes("../../etc/passwd", ".apng"))
      }

      test("a catalog publishes before its baked vectors are fetched") {
        // Vector fetches must not block publishing; the deferred pass fills them. Captured rather
        // than
        // run so the assertion is about ordering.
        val deferred = mutableListOf<Runnable>()
        val requested = CopyOnWriteArrayList<String>()
        val result =
          store(
              TrustStore.EMPTY,
              figmaExecutor = java.util.concurrent.Executor { deferred += it },
              fetch = { url ->
                requested += url
                when {
                  url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                    eightImageCatalogJson.toByteArray()
                  url.endsWith(".svg") -> "<svg/>".toByteArray()
                  url.endsWith(".png") -> png()
                  else -> null
                }
              },
            )
            .load("compose-m3")

        assertTrue(result is ServeCatalogStore.Result.Ok)
        // One probe (the component's per-variant vector plus the slug fallback) decided the lane
        // exists; the rest haven't been requested.
        assertEquals(
          2,
          requested.count { it.endsWith(".svg") },
          "only the probe runs before publishing",
        )
        assertEquals(1, deferred.size, "the rest is scheduled, not run")

        deferred.forEach { it.run() }

        assertTrue(
          requested.count { it.endsWith(".svg") } > 1,
          "the deferred pass fetches the remaining vectors",
        )
      }

      test("computing thumbnail crops never fetches a cold preview") {
        // The landing computes a crop for every card; filling missing pixels there would serially
        // download a cold catalog on the request thread.
        val requested = CopyOnWriteArrayList<String>()
        store(
            TrustStore.EMPTY,
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  eightImageCatalogJson.toByteArray()
                url.endsWith(".png") -> png()
                else -> null
              }
            },
          )
          .load("compose-m3")
        val host = registered.getValue("compose-m3")
        val afterPublish = requested.count { it.endsWith(".png") }

        host.previews.forEach { host.contentCrop(it.id) }

        assertEquals(afterPublish, requested.count { it.endsWith(".png") })
      }

      test("a branch that cannot serve any image does not replace a healthy catalog") {
        // Lazy images give up the old "declared images, none fetched" outage check, so the
        // publish-time
        // sample is what keeps a 404ing branch from swapping over a working catalog.
        val result =
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                if (url.endsWith("/${ServeCatalogStore.CATALOG_FILE}")) {
                  eightImageCatalogJson.toByteArray()
                } else null
              },
            )
            .load("compose-m3")

        assertTrue(result is ServeCatalogStore.Result.Failed, "expected failure, got $result")
      }

      test("a catalog from a trusted branch is served and attributed by origin") {
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val result = store(trust).load("compose-m3")

        assertEquals(
          ServeCatalogStore.Result.Ok(
            "compose-m3",
            2,
            "branch:yschimke/compose-ai-tools@design-artifacts/compose-m3",
          ),
          result,
        )
        val host = registered.getValue("compose-m3")
        assertTrue(host.trust is BundleVerifier.Verdict.Trusted)
        // This catalog carries no liveBundle, so it's registered baked-only and records WHY —
        // surfaced
        // by the viewer banner + /api/previews so a visitor sees it's snapshot-only, not guessing.
        assertEquals(listOf(ServeDegradation.CATALOG_BAKED_ONLY), host.degradations.map { it.code })
        // The traversal entry is rejected; the two image-dir PNGs land with ids flattened to one
        // route-safe segment ('/' → '__').
        assertEquals(
          setOf("button-filled__ideal__default__dark", "button-filled__ideal__default__light"),
          host.previews.map { it.id }.toSet(),
        )
      }

      test("trusted published RC documents replay lazily without a live bundle") {
        val document = byteArrayOf(0x52, 0x43, 0x01)
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """{"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
        {"componentId":"Example","rcDocument":"documents/example.rc",
         "images":[{"path":"images/example/ideal.png"}]}]}"""
        val trust =
          TrustStore(
            branches =
              listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/compose-m3")),
          )
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/catalog.json") -> catalog.toByteArray()
            url.endsWith("/documents/example.rc") -> document
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        assertTrue(store(trust, fetch = fetch).load("compose-m3") is ServeCatalogStore.Result.Ok)
        val host = registered.getValue("compose-m3")
        val id = host.previews.single().id
        assertTrue(host.hasRemoteComposeDoc(id))
        assertTrue(RcPlayerBackend.CAMAELON_JS in host.enabledRcPlayersFor(id))
        assertTrue(host.degradations.isEmpty(), "every baked preview has a browser replay lane")
        assertFalse(requested.any { it.endsWith(".rc") }, "document fetch waits for playback")
        assertContentEquals(document, host.remoteComposeDoc(id))
        assertContentEquals(document, host.remoteComposeDoc(id))
        assertEquals(1, requested.count { it.endsWith("/documents/example.rc") })

        assertTrue(
          store(TrustStore.EMPTY, fetch = fetch).load("compose-m3") is ServeCatalogStore.Result.Ok,
        )
        val untrusted = registered.getValue("compose-m3")
        assertFalse(untrusted.hasRemoteComposeDoc(untrusted.previews.single().id))
        assertTrue(untrusted.enabledRcPlayersFor(untrusted.previews.single().id).isEmpty())
        assertEquals(
          listOf(ServeDegradation.CATALOG_BAKED_ONLY),
          untrusted.degradations.map { it.code },
        )
      }

      test("a catalog of pure RC documents stages its comparison by served id") {
        // No `previewId`, so no daemon alias: the producer keys its summary by the served id
        // instead.
        val requested = CopyOnWriteArrayList<String>()
        val host =
          stagedRcCompare(
            """{"schema":"design-parity-catalog/v1","system":"compose-m3",
          "renderer":"Remote Compose web player 1:cb84224aae12e593","components":[
          {"componentId":"advanced-samples/2-vtext","rcDocument":"documents/advanced-samples/2-vtext.rc",
           "images":[{"path":"images/advanced-samples/2-vtext.png"}]},
          {"componentId":"Plain","images":[{"path":"images/plain.png"}]}]}""",
            """{"rows":[{"id":"advanced-samples__2-vtext","width":600,"height":600,
          "rendered":true,"mismatchPct":1.5},{"id":"plain","rendered":true}]}""",
            requested,
          )
        assertFalse(host.rcComparePending())
        val manifest = assertNotNull(host.rcCompare())
        // Only RC-backed ids are bridged; a baked-only image the summary also names stays out.
        assertEquals(listOf("advanced-samples__2-vtext"), manifest.rows.map { it.previewId })
        assertEquals(1.5, manifest.rows.single().lanes.getValue("js").mismatchPct)
        // Named for the catalog's declared player, not the AndroidX one the dependency assumes.
        assertEquals(
          "Remote Compose web player 1:cb84224aae12e593",
          manifest.lanes.single { it.id == "baked" }.label,
        )
        assertTrue(requested.any { it.endsWith("/rc-baked/advanced-samples__2-vtext.png") })
        assertTrue(requested.any { it.endsWith("/rc/advanced-samples__2-vtext.png") })
        // The fallback feeds only this lane: no player is claimed for the untrusted documents.
        assertTrue(host.previews.all { host.enabledRcPlayersFor(it.id).isEmpty() })
      }

      test("a document-only catalog's staged comparison is comparison data, not players") {
        // remote-compose-examples: trusted `.rc` documents baked by a web player, no `previewId`.
        // Its
        // harness lanes are keyed through the identity fallback and were never checked against that
        // capture, so they must not become players or answer `?rcPlayer=`.
        val id = "advanced-samples__pressure-gauge"
        val host =
          stagedRcCompare(
            """{"schema":"design-parity-catalog/v1","system":"compose-m3",
          "renderer":"Remote Compose web player 1:cb84224aae12e593","components":[
          {"componentId":"advanced-samples/pressure-gauge",
           "rcDocument":"documents/advanced-samples/pressure-gauge.rc",
           "images":[{"path":"images/advanced-samples/pressure-gauge.png"}]}]}""",
            harnessSummary(id),
            trust = trustedCompose,
          )
        val manifest = assertNotNull(host.rcCompare())
        val cell = manifest.rows.single().lanes.getValue("embedded")
        assertTrue(cell.rendered)
        assertNotNull(host.rcCompareImage(cell.render), "the lane's pixels are staged")
        // The bake's own player (plus host-available subprocess players); Android players come from
        // the server's player daemon instead.
        val expectedPlayers =
          if (RcGpuiServerRenderer.isAvailable())
            listOf(RcPlayerBackend.CAMAELON_JS, RcPlayerBackend.RUST_GPUI)
          else listOf(RcPlayerBackend.CAMAELON_JS)
        assertEquals(expectedPlayers, host.enabledRcPlayersFor(id))
        assertTrue(host.stagedRcPlayers(id).isEmpty())
        for (backend in listOf(RcPlayerBackend.ANDROIDX_EMBEDDED, RcPlayerBackend.CAMAELON_JS)) {
          assertNull(host.publishedRcPlayerRender(id, backend))
        }

        val registry =
          ServeSessionRegistry(open = { null }).also {
            it.register("compose-m3", host = host, pinned = true)
          }
        val playerDaemon =
          ServeRcPlayerDaemon(
            listOf(RcPlayerBackend.ANDROIDX_EMBEDDED, RcPlayerBackend.ANDROIDX_VIEW),
            // Never brought up: the test is about what the catalog answers, not what the daemon
            // draws.
            openHost = { error("player daemon unavailable in this test") },
          )
        val server =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "doc-only",
              sessions = registry,
              defaultSessionId = "compose-m3",
              isPublic = false,
              rcPlayerDaemon = playerDaemon,
            )
            .also { it.start() }
        val client = okhttp3.OkHttpClient()
        fun get(path: String) =
          client
            .newCall(
              okhttp3.Request.Builder()
                .url(
                  "http://127.0.0.1:${server.port}/compose-m3$path" +
                    "${if ('?' in path) "&" else "?"}token=doc-only",
                )
                .build(),
            )
            .execute()
        try {
          // The viewer opens on the bake's player, and offers the daemon-drawn AndroidX players.
          val viewer = get("/p/$id").use { it.body.string() }
          assertTrue("data-rc-default=\"camaelon-js\"" in viewer, viewer)
          assertTrue("<option value=\"rc:androidx-embedded\">" in viewer, viewer)
          // A bare player pick is never answered from the staged lane.
          get("/render/$id.png?rcPlayer=androidx-embedded").use {
            assertNotEquals(
              RenderOutcome.Generation.RC_PUBLISHED.wire,
              it.header(ServeHttpServer.GENERATION_HEADER),
            )
          }
          // The compare page still shows every published lane, its note included.
          val compare = get("/compare?format=rc").use { it.body.string() }
          assertTrue(manifest.lanes.single { it.id == "embedded" }.label in compare, compare)
          assertTrue("cropped" in compare, compare)
        } finally {
          server.stop()
          playerDaemon.close()
          registry.close()
        }
      }

      /**
       * A document-only catalog's documents are authored one unit per pixel (the baked PNG is that
       * draw) and declare no generation density, so a server-side replay is sized to the PNG at 1 —
       * not at the phone default, which magnified the gauge ~2.6x and pushed it off the canvas.
       */
      test("a document-only catalog replays its documents at density 1") {
        val host = documentOnlyCatalog(ServeDocFixtures.remoteComposeDoc(width = 2, height = 2))
        // The spec is asked after the document is read on every render path, which stages it.
        assertNotNull(host.remoteComposeDoc(PRESSURE_GAUGE))
        assertEquals(RcJvmRenderSpec(2, 2, 1.0f), host.remoteComposeRenderSpec(PRESSURE_GAUGE))
      }

      test("a document-only catalog's document that declares its density is replayed at it") {
        val host =
          documentOnlyCatalog(
            ServeDocFixtures.remoteComposeDoc(width = 2, height = 2, densityAtGeneration = 2.0f),
          )
        assertNotNull(host.remoteComposeDoc(PRESSURE_GAUGE))
        assertEquals(RcJvmRenderSpec(2, 2, 2.0f), host.remoteComposeRenderSpec(PRESSURE_GAUGE))
      }

      test("a catalog with daemon preview ids keeps the renderer default density") {
        val host =
          stagedRcCompare(
            """{"schema":"design-parity-catalog/v1","system":"compose-m3",
          "renderer":"compose-preview 2.46.0","components":[
          {"componentId":"Card","rcDocument":"documents/card.rc",
           "images":[{"path":"images/card/ideal.png","previewId":"ee.x.CardsKt.CardRemote"}]}]}""",
            harnessSummary("ee.x.CardsKt.CardRemote"),
            trust = trustedCompose,
            rcDoc = ServeDocFixtures.remoteComposeDoc(width = 2, height = 2),
          )
        assertNotNull(host.remoteComposeDoc("card__ideal"))
        // A compose capture: nothing here changes how its replay is scaled.
        assertEquals(2.625f, host.remoteComposeRenderSpec("card__ideal")?.density)
      }

      /**
       * End to end: `?rcPlayer=androidx-embedded` on a document-only preview reaches the server's
       * player daemon with the catalog's document, the baked PNG's pixel size and density 1.
       */
      test("a document-only preview's player daemon render carries density 1 and the baked size") {
        val doc = ServeDocFixtures.remoteComposeDoc(width = 2, height = 2)
        val host = documentOnlyCatalog(doc)
        val renders = CopyOnWriteArrayList<PreviewOverrides>()
        val playerPng = byteArrayOf(0x89.toByte(), 'R'.code.toByte(), 'C'.code.toByte())
        val registry =
          ServeSessionRegistry(open = { null }).also {
            it.register("compose-m3", host = host, pinned = true)
          }
        val playerDaemon =
          ServeRcPlayerDaemon(
            listOf(RcPlayerBackend.ANDROIDX_EMBEDDED, RcPlayerBackend.ANDROIDX_VIEW),
            openHost = {
              object : ServeHost {
                override val previews = listOf(ServeRcPlayerDaemon.PREVIEW)
                override val label = "Remote Compose players"

                override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome {
                  renders += overrides
                  return RenderOutcome.Ok(playerPng, RenderOutcome.Generation.DAEMON)
                }

                override fun subscribeStream(
                  previewId: String,
                  overrides: PreviewOverrides,
                  codec: ee.schimke.composeai.daemon.protocol.StreamCodec?,
                  maxFps: Int?,
                  onUnavailable: ((String) -> Unit)?,
                  onFrame: (ee.schimke.composeai.daemon.protocol.StreamFrameParams) -> Unit,
                ): StreamHandle? = null

                override fun activeStreamCount(): Int = 0

                override fun close() {}
              }
            },
          )
        val server =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "doc-only",
              sessions = registry,
              defaultSessionId = "compose-m3",
              isPublic = false,
              rcPlayerDaemon = playerDaemon,
            )
            .also { it.start() }
        val client = okhttp3.OkHttpClient()
        fun get(path: String) =
          client
            .newCall(
              okhttp3.Request.Builder()
                .url("http://127.0.0.1:${server.port}/compose-m3$path&token=doc-only")
                .build(),
            )
            .execute()
        try {
          val path = "/render/$PRESSURE_GAUGE.png?rcPlayer=androidx-embedded"
          // Cold: the request starts the daemon and is told to come back.
          get(path).use { assertEquals(503, it.code) }
          val deadline = System.currentTimeMillis() + 10_000
          while (playerDaemon.snapshot().state != "running") {
            check(System.currentTimeMillis() < deadline) {
              "never came up: ${playerDaemon.snapshot()}"
            }
            Thread.sleep(10)
          }
          get(path).use { response ->
            assertEquals(200, response.code)
            assertContentEquals(playerPng, response.body.bytes())
          }
          assertTrue(renders.isNotEmpty())
          for (rendered in renders) {
            assertEquals(
              java.util.Base64.getEncoder().encodeToString(doc),
              rendered.remoteCompose!!.documentBase64,
            )
            assertEquals(2, rendered.widthPx, "the baked PNG's width")
            assertEquals(2, rendered.heightPx, "the baked PNG's height")
            assertEquals(1.0f, rendered.density, "one document unit per pixel")
          }
        } finally {
          server.stop()
          playerDaemon.close()
          registry.close()
        }
      }

      test("a catalog with daemon preview ids keeps its staged lanes as players") {
        val host =
          stagedRcCompare(
            """{"schema":"design-parity-catalog/v1","system":"compose-m3",
          "renderer":"compose-preview 2.46.0","components":[
          {"componentId":"Card","rcDocument":"documents/card.rc",
           "images":[{"path":"images/card/ideal.png","previewId":"ee.x.CardsKt.CardRemote"}]}]}""",
            harnessSummary("ee.x.CardsKt.CardRemote"),
            trust = trustedCompose,
          )
        assertTrue(RcPlayerBackend.ANDROIDX_EMBEDDED in host.enabledRcPlayersFor("card__ideal"))
        assertNotNull(
          host.publishedRcPlayerRender("card__ideal", RcPlayerBackend.ANDROIDX_EMBEDDED),
        )
      }

      test("a catalog with daemon preview ids keeps re-keying its comparison through them") {
        val host =
          stagedRcCompare(
            """{"schema":"design-parity-catalog/v1","system":"compose-m3",
          "renderer":"compose-preview 2.46.0","components":[
          {"componentId":"Card","rcDocument":"documents/card.rc",
           "images":[{"path":"images/card/ideal.png","previewId":"ee.x.CardsKt.CardRemote"}]}]}""",
            """{"rows":[{"id":"ee.x.CardsKt.CardRemote","rendered":true},
          {"id":"card__ideal","rendered":true,"mismatchPct":99.0}]}""",
          )
        val manifest = assertNotNull(host.rcCompare())
        assertEquals(listOf("card__ideal"), manifest.rows.map { it.previewId })
        assertNull(manifest.rows.single().lanes.getValue("js").mismatchPct)
        assertEquals(
          ServeRcCompare.LANES.first().label,
          manifest.lanes.single { it.id == "baked" }.label,
        )
      }

      test("published RC paths cannot escape the documents directory") {
        val catalog =
          """{"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
        {"componentId":"Example","rcDocument":"documents/../../outside.rc",
         "images":[{"path":"images/example/ideal.png"}]},
        {"componentId":"Encoded","rcDocument":"documents/%2e%2e/outside.rc",
         "images":[{"path":"images/encoded/ideal.png"}]}]}"""
        val requested = CopyOnWriteArrayList<String>()
        val trust =
          TrustStore(
            branches =
              listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/compose-m3")),
          )
        assertTrue(
          store(trust) { url ->
              requested += url
              when {
                url.endsWith("/catalog.json") -> catalog.toByteArray()
                url.endsWith(".png") -> png()
                else -> null
              }
            }
            .load("compose-m3") is ServeCatalogStore.Result.Ok,
        )
        val host = registered.getValue("compose-m3")
        assertTrue(host.previews.none { host.hasRemoteComposeDoc(it.id) })
        assertFalse(requested.any { it.endsWith(".rc") })
      }

      test("catalog imports the published reference manifest and keeps source URLs inert") {
        val root = tempRoot()
        val referencePng = png()
        // Assets are fetched on a pool (ASSET_FETCH_CONCURRENCY), so this capture is written from
        // several threads at once — a plain ArrayList throws ConcurrentModificationException here.
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val manifest =
          """
          {"schema":"compose-preview-references/v1","references":[{
             "id":"button-figma","previewId":"button","label":"Figma button",
             "raster":{"path":"design-references/button.png","width":2,"height":2},
             "source":{"provider":"figma","uri":"https://api.figma.com/v1/files/private"},
             "artifact":{"kind":"html","path":"mocks/button.html"}
           }]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
            url.endsWith("/references/index.json") -> manifest.encodeToByteArray()
            url.endsWith("/design-references/button.png") -> referencePng
            url.endsWith("/images/button.png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = fetch,
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val host = registered.getValue("compose-m3")
        val reference = host.designReferencesFor("button").single()
        assertEquals("figma", reference.source.provider)
        assertEquals("https://api.figma.com/v1/files/private", reference.source.uri)
        assertContentEquals(referencePng, host.designReferenceRaster("button-figma"))
        assertTrue(requested.any { it.endsWith("/references/index.json") })
        assertFalse(requested.any { it.startsWith("https://api.figma.com") })
        assertFalse(requested.any { it.endsWith("mocks/button.html") })
      }

      /**
       * A served catalog is assembled from explicitly fetched parts, so an uncopied file is
       * invisible. The parity feed must be staged, or `/parity` silently renders coverage-only on
       * every published catalog.
       */
      test("catalog stages the published parity activity feed") {
        val root = tempRoot()
        // Assets are fetched on a pool (ASSET_FETCH_CONCURRENCY), so this capture is written from
        // several threads at once — a plain ArrayList throws ConcurrentModificationException here.
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val activity =
          """
          {"schema":"compose-preview-activity/v1","generatedAt":"2026-08-06T09:12:00Z",
           "windowDays":30,
           "code":{"repo":"yschimke/m3-catalog","ref":"main","events":[
             {"sha":"4e73ec2b9f0a1c3d5e7f9a1b3c5d7e9f0a1b3c5d","subject":"fix: padding",
              "at":"2026-08-05T10:00:00Z","previewIds":["button"],"components":["Button/Filled"]}]},
           "figma":{"fileKey":"abc123","comments":[
             {"id":"c1","at":"2026-08-04T08:00:00Z","message":"2dp short","nodeId":"51592:4768"}]},
           "gaps":[{"kind":"unmapped-design-node","detail":"nothing maps to it"}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
            url.endsWith("/parity/activity.json") -> activity.encodeToByteArray()
            url.endsWith("/images/button.png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = fetch,
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertTrue(requested.any { it.endsWith("/parity/activity.json") }, "the feed is fetched")
        val loaded = registered.getValue("compose-m3").parityActivity()
        assertNotNull(loaded, "the feed reached the host through the staging tree")
        assertEquals("yschimke/m3-catalog", loaded.code?.repo)
        assertEquals(1, loaded.code?.events?.size)
        assertEquals("51592:4768", loaded.figma?.comments?.single()?.nodeId)
        assertEquals(1, loaded.gaps.size)
      }

      test("catalog stages the published parity issue index") {
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val issues =
          """
          {"schema":"compose-preview-issues/v1","generatedAt":"2026-08-15T09:12:00Z",
           "issues":[{"repository":"yschimke/m3-catalog","number":40,"title":"Padding differs",
             "url":"https://github.com/yschimke/m3-catalog/issues/40","state":"open",
             "area":"component","parity":"known-difference","system":"compose-m3",
             "component":"Button/Filled","previewIds":["button"],"referenceIds":["button-figma"]}]}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/issues.json") -> issues.encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertTrue(requested.any { it.endsWith("/parity/issues.json") }, "the index is fetched")
        val loaded = registered.getValue("compose-m3").parityIssues()
        assertNotNull(loaded, "the index reached the host through the staging tree")
        assertEquals(40, loaded.issues.single().number)
        assertEquals("button-figma", loaded.issues.single().referenceIds.single())
      }

      test("catalog stages the published parity verdict") {
        // A manifest nothing fetches is correctly reported absent by the host, leaving the verdict
        // panel silently dark on published catalogs.
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val findings =
          """
          {"schema":"compose-preview-parity-findings/v1","previews":{"button":[
            {"referenceId":"button-figma","status":"fail","findings":[
              {"kind":"token","severity":"error","message":"spacing.padding: 24 vs spec 16",
               "detail":{"token":"spacing.padding","expected":16,"actual":24},
               "anchors":[{"side":"actual","bounds":{"x":2,"y":3,"width":40,"height":12}}]},
              {"kind":"invented","severity":"warn","message":"a kind this build cannot place"}]}]}}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/findings.json") -> findings.encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertTrue(requested.any { it.endsWith("/parity/findings.json") }, "the verdict is fetched")
        val loaded = registered.getValue("compose-m3").parityFindingsFor("button", "button-figma")
        assertEquals(1, loaded.size, "the verdict reached the host through the staging tree")
        assertEquals("fail", loaded.single().status)
        // Staging writes what the READER would keep, not what the branch said: the unplaceable kind
        // is
        // already gone from disk, and the numeric detail has been coerced once rather than per
        // request.
        val finding = loaded.single().findings.single()
        assertEquals("16", finding.detail["expected"])
        assertEquals(1, finding.anchors.size)
        // …and a set scoped to another reference is not shown against this one.
        assertTrue(
          registered.getValue("compose-m3").parityFindingsFor("button", "other").isEmpty(),
          "a scoped set stays scoped through staging",
        )
      }

      test("a published artifact index is copied, not derived from the contract") {
        // The index's point: deriving the fetch list means mirroring every engine refusal, and a
        // stricter mirror starves legal records. The document carries an unknown member, so
        // arriving
        // artifacts prove the index was used.
        val (host, requested) =
          loadWithArtifactIndex(
            """
            {"schema":"compose-preview-known-difference-artifacts/v1",
             "artifacts":["glyph/mask.png","glyph/accepted-candidate.png"]}
            """
              .trimIndent(),
          )

        assertTrue(
          host.knownDifferenceArtifact("glyph/mask.png") is ServeKnownDifferences.Artifact.Bytes,
          "the index's artifacts were not staged: $requested",
        )
        assertTrue(
          host.knownDifferenceArtifact("glyph/accepted-candidate.png")
            is ServeKnownDifferences.Artifact.Bytes,
        )
        // The document still reaches the host verbatim — the index says what to copy, never what
        // the
        // engine may read.
        assertTrue(host.knownDifferences() is ServeKnownDifferences.Document.Text)
      }

      test("a catalog without an index still derives the list") {
        // Purely additive: a catalog published before the index existed behaves exactly as it did.
        // The
        // same document, no index — and the derivation refuses it whole, so nothing is staged.
        val (host, _) = loadWithArtifactIndex(null)

        assertTrue(
          host.knownDifferenceArtifact("glyph/mask.png") !is ServeKnownDifferences.Artifact.Bytes,
          "the derivation must still refuse a document it rejects whole",
        )
      }

      test("without an index, that same document derives its artifacts") {
        // The other half of the empty-index test: it only means something if this document really
        // does
        // produce a fetch when the list is derived.
        val (_, requested) = loadWithArtifactIndex(index = null, document = DERIVATION_ACCEPTS)

        assertTrue(
          requested.any { it.endsWith("/parity/known-differences/glyph/mask.png") },
          "the derivation fetched nothing, so the empty-index test proves nothing: $requested",
        )
      }

      test("an index does not stage artifacts for a document past the byte ceiling") {
        // A document between the contract limit and the transport's 25x envelope arrives intact
        // with
        // its index, but the reader answers `TooLarge` and reads no artifact. The length guard must
        // apply before the index, or up to 512 files are fetched per refresh for nothing.
        val oversized =
          """{"schema":"compose-preview-known-differences/v1","acceptances":[],"pad":"""" +
            "x".repeat(ServeKnownDifferences.MAX_DOCUMENT_BYTES) +
            """"}"""
        val (_, requested) =
          loadWithArtifactIndex(
            """
            {"schema":"compose-preview-known-difference-artifacts/v1",
             "artifacts":["glyph/mask.png","glyph/accepted-candidate.png"]}
            """
              .trimIndent(),
            document = oversized,
          )

        assertTrue(
          requested.none { it.contains("/parity/known-differences/") },
          "artifacts were staged for a document the reader refuses whole: $requested",
        )
      }

      test("an index with a wrongly typed entry falls back rather than staging nothing") {
        // Skipping a malformed entry can reduce the list to empty, which reads as "carried nothing"
        // and
        // makes every record `artifact-unreadable`. `[null]` is the case where skipping and
        // rejecting
        // diverge.
        val (_, requested) =
          loadWithArtifactIndex(
            """{"schema":"compose-preview-known-difference-artifacts/v1","artifacts":[null]}""",
            document = DERIVATION_ACCEPTS,
          )

        // Fell back to the derivation, which this document supports — so the artifacts still
        // arrive.
        assertTrue(
          requested.any { it.endsWith("/parity/known-differences/glyph/mask.png") },
          "a wrongly-typed entry must reject the index, not silently empty it: $requested",
        )
      }

      test("an index naming two spellings of one file falls back") {
        // `glyph/mask.png` and `glyph/MASK.PNG` are one file on Windows / default macOS, and the
        // plan
        // runs concurrently, so staging both is last-writer-wins. Reachable through the index,
        // which
        // may name siblings the document doesn't.
        val (_, requested) =
          loadWithArtifactIndex(
            """
            {"schema":"compose-preview-known-difference-artifacts/v1",
             "artifacts":["glyph/mask.png","glyph/MASK.PNG"]}
            """
              .trimIndent(),
            document = DERIVATION_ACCEPTS,
          )

        // Fell back to the derivation, which names one spelling per field — so the staging plan is
        // executable again.
        assertTrue(
          requested.none { it.contains("MASK.PNG") },
          "a case-folded collision must reject the list, not race two writes: $requested",
        )
        assertTrue(
          requested.any { it.endsWith("/parity/known-differences/glyph/mask.png") },
          "the fallback should still stage the document's own artifacts: $requested",
        )
      }

      test("the derivation stages one write per file, and keeps the rest of the document") {
        // The same hazard via derivation. Rejecting the whole list isn't possible here (a refused
        // derivation leaves nothing), so the first spelling wins, making the outcome a function of
        // the
        // document, not fetch timing.
        val document =
          """
          {"schema":"compose-preview-known-differences/v1","acceptances":[
            {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
             "mask":"mask.png","acceptedCandidate":"MASK.PNG"},
            {"id":"other","issue":"https://github.com/yschimke/m3-catalog/issues/41",
             "mask":"mask.png","acceptedCandidate":"accepted-candidate.png"}]}
          """
            .trimIndent()
        val (_, requested) = loadWithArtifactIndex(index = null, document = document)

        val staged = requested.filter { it.contains("/parity/known-differences/") }
        assertTrue(
          staged.none { it.contains("MASK.PNG") },
          "the second spelling of one file must not be scheduled: $staged",
        )
        assertTrue(
          staged.any { it.endsWith("/parity/known-differences/glyph/mask.png") },
          "the first spelling is the one that wins, not neither: $staged",
        )
        // The point of not rejecting outright: a colliding record must not cost its neighbours
        // their
        // artifacts, which is exactly what returning an empty plan here would do.
        assertTrue(
          staged.any { it.endsWith("/parity/known-differences/other/mask.png") } &&
            staged.any { it.endsWith("/parity/known-differences/other/accepted-candidate.png") },
          "an unrelated record lost its artifacts to a sibling's collision: $staged",
        )
      }

      test("an index cannot name a path the reader would refuse to look up") {
        // A fetch plan, not a licence. The producer's list goes through exactly the lexical rule
        // the
        // document's paths do, so an index is never a way around it.
        val (_, requested) =
          loadWithArtifactIndex(
            """
            {"schema":"compose-preview-known-difference-artifacts/v1",
             "artifacts":["glyph/mask.png","../../secrets.png","glyph/../../escape.png"]}
            """
              .trimIndent(),
          )

        assertTrue(
          requested.none { it.contains("secrets.png") || it.contains("escape.png") },
          "a traversal path from the index was fetched: $requested",
        )
        assertTrue(requested.any { it.endsWith("glyph/mask.png") }, "the legal path was skipped")
      }

      test("a malformed index falls back to deriving rather than staging nothing") {
        // An unreadable index means "no usable index" (fall back), not an empty list, which would
        // strip
        // every record's artifacts.
        val (host, _) =
          loadWithArtifactIndex("""{"schema":"something-else/v1","artifacts":["glyph/mask.png"]}""")

        // Falls back to the derivation, which refuses this document whole — the same answer a
        // catalog
        // with no index at all gets.
        assertTrue(
          host.knownDifferenceArtifact("glyph/mask.png") !is ServeKnownDifferences.Artifact.Bytes,
        )
      }

      test("an index that names nothing stages nothing") {
        // An empty list is a statement ("nothing carried"), not an absence. The document is one the
        // derivation accepts, so any fetch under the artifact root would reveal a fallback.
        val (_, requested) =
          loadWithArtifactIndex(
            """{"schema":"compose-preview-known-difference-artifacts/v1","artifacts":[]}""",
            document = DERIVATION_ACCEPTS,
          )

        assertTrue(
          requested.none { it.contains("/parity/known-differences/") },
          "an empty index must not fall back to the derivation: $requested",
        )
      }

      test("catalog stages the published known differences, document and artifacts") {
        // `knownDifferences()` reads the staging tree, so an uncopied document silently looks like
        // a
        // catalog that accepts nothing.
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val document =
          """
          {"schema":"compose-preview-known-differences/v1","acceptances":[
            {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
             "mask":"mask.png","acceptedCandidate":"accepted-candidate.png"},
            {"id":"escapes","issue":"https://github.com/yschimke/m3-catalog/issues/41",
             "mask":"../../../secrets.png"}]}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.endsWith("/parity/known-differences/glyph/mask.png") ->
                  "mask".encodeToByteArray()
                url.endsWith("/parity/known-differences/glyph/accepted-candidate.png") ->
                  "accepted".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val host = registered.getValue("compose-m3")

        // The document reaches the host **verbatim** — the verdicts are the engine's, so the
        // staging
        // path copies bytes rather than judging records.
        val staged = host.knownDifferences()
        assertTrue(staged is ServeKnownDifferences.Document.Text, "the document reached the host")
        assertEquals(document, staged.text)

        // …and so do the artifacts it names, at the paths it names them.
        val mask = host.knownDifferenceArtifact("glyph/mask.png")
        assertTrue(mask is ServeKnownDifferences.Artifact.Bytes, "the mask reached the host: $mask")
        assertEquals("mask", mask.bytes.decodeToString())
        assertTrue(
          host.knownDifferenceArtifact("glyph/accepted-candidate.png")
            is ServeKnownDifferences.Artifact.Bytes,
        )

        // A path the reader would refuse to look up is never fetched, so it cannot be written
        // either.
        assertTrue(
          requested.none { it.contains("secrets.png") },
          "a traversal path was fetched: $requested",
        )
      }

      test("a document past the acceptance cap stages alone, fetching none of its artifacts") {
        // Past `maxAcceptances` the engine refuses the whole document, so no artifact should be
        // fetched; truncating would pull up to 4 GiB per refresh for nothing.
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val records =
          (0..ServeKnownDifferences.MAX_ACCEPTANCES).joinToString(",") { index ->
            """{"id":"glyph-$index","issue":"https://github.com/yschimke/m3-catalog/issues/40",""" +
              """"mask":"mask.png"}"""
          }
        val document =
          """{"schema":"compose-preview-known-differences/v1","acceptances":[$records]}"""
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.contains("/parity/known-differences/") -> "mask".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(
          requested.none { it.contains("/parity/known-differences/") },
          "artifacts were fetched for a document the engine refuses whole: $requested",
        )
        // The document itself is still staged: `too-many-acceptances` is the consumer's verdict to
        // voice, and it needs the bytes to voice it.
        assertTrue(
          registered.getValue("compose-m3").knownDifferences()
            is ServeKnownDifferences.Document.Text,
        )
      }

      test("an over-sized document stages alone, fetching none of its artifacts") {
        // Same for the document-size ceiling: the reader answers `TooLarge` (413) without
        // evaluating a
        // record.
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        // Legal in every other way — right schema, no unknown member, one record, one artifact —
        // and
        // simply too big, so the byte ceiling is the only thing refusing it.
        val padding = "x".repeat(ServeKnownDifferences.MAX_DOCUMENT_BYTES)
        val document =
          """{"schema":"compose-preview-known-differences/v1","acceptances":[
        {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40$padding",
         "mask":"mask.png"}]}"""
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.contains("/parity/known-differences/") -> "mask".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(
          requested.none { it.contains("/parity/known-differences/") },
          "artifacts were fetched for a document the reader refuses whole: $requested",
        )
        // Staged anyway, because `document-too-large` is a verdict the reader has to be able to
        // voice.
        assertTrue(
          registered.getValue("compose-m3").knownDifferences()
            is ServeKnownDifferences.Document.TooLarge,
        )
      }

      test("a document the transport refuses by size still reaches the reader as too-large") {
        // A document refused by the transport (25 MiB) must read as too large (413), not absent
        // (404):
        // a read with no bytes and an unpublished file were the same `null`. The marker is a
        // length, so
        // nothing materialises the megabytes.
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            networkFetch = { url, maxBytes ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  BranchFetch.Ok(catalog.encodeToByteArray())
                url.endsWith("/parity/known-differences.json") -> BranchFetch.TooLarge(maxBytes)
                url.endsWith("/images/button.png") -> BranchFetch.Ok(png())
                else -> BranchFetch.NotFound
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(
          registered.getValue("compose-m3").knownDifferences()
            is ServeKnownDifferences.Document.TooLarge,
          "a size refusal must not read as a document the producer never published",
        )
        assertTrue(
          File(store.liveDir("compose-m3")!!, "parity/known-differences.json").length() >
            ServeKnownDifferences.MAX_DOCUMENT_BYTES,
          "the marker's length alone is what the reader refuses from",
        )
      }

      test("an artifact the transport refuses by size still reaches the reader as too-large") {
        // The artifact half: a mask past the transport envelope was staged as nothing, so the
        // engine
        // reported `artifact-unreadable` for a file that was published.
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val document =
          """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[
        {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
         "mask":"mask.png"}]}"""
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            networkFetch = { url, maxBytes ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  BranchFetch.Ok(catalog.encodeToByteArray())
                url.endsWith("/parity/known-differences.json") ->
                  BranchFetch.Ok(document.encodeToByteArray())
                url.endsWith("/parity/known-differences/glyph/mask.png") ->
                  BranchFetch.TooLarge(maxBytes)
                url.endsWith("/images/button.png") -> BranchFetch.Ok(png())
                else -> BranchFetch.NotFound
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val host = registered.getValue("compose-m3")
        assertTrue(
          host.knownDifferences() is ServeKnownDifferences.Document.Text,
          "the document itself was readable",
        )
        assertEquals(
          ServeKnownDifferences.Artifact.TooLarge,
          host.knownDifferenceArtifact("glyph/mask.png"),
        )
      }

      test("an absent artifact stays absent — the marker is only for a size refusal") {
        // ...while a 404 must still answer `unreadable`; the marker is opt-in per lane.
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val document =
          """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[
        {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
         "mask":"mask.png"}]}"""
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            networkFetch = { url, _ ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  BranchFetch.Ok(catalog.encodeToByteArray())
                url.endsWith("/parity/known-differences.json") ->
                  BranchFetch.Ok(document.encodeToByteArray())
                url.endsWith("/images/button.png") -> BranchFetch.Ok(png())
                else -> BranchFetch.NotFound
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertEquals(
          ServeKnownDifferences.Artifact.Unreadable,
          registered.getValue("compose-m3").knownDifferenceArtifact("glyph/mask.png"),
        )
      }

      test("a refreshing catalog never serves one host against another generation's files") {
        // Generation-scoped live directories: a refresh assembles `g<n+1>` while the registered
        // host
        // keeps reading `g<n>`, so the serving host always reads the files it was built for. Read
        // through the outgoing host, which a shared directory got wrong.
        val root = tempRoot()
        val catalog = { marker: String ->
          """
      {"schema":"design-parity-catalog/v1","system":"compose-m3","title":"$marker",
       "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
      """
            .trimIndent()
        }
        val document = { marker: String ->
          """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[
        {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/$marker",
         "mask":"mask.png"}]}"""
        }
        var generation = "1"
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  catalog(generation).encodeToByteArray()
                url.endsWith("/parity/known-differences.json") ->
                  document(generation).encodeToByteArray()
                url.endsWith("/parity/known-differences/glyph/mask.png") ->
                  "mask-$generation".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val firstHost = registered.getValue("compose-m3")
        val firstDir = store.liveDir("compose-m3")!!

        generation = "2"
        // The second load's staged files land in their own generation directory; the first host's
        // remain exactly where they were until the new host takes over.
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val secondDir = store.liveDir("compose-m3")!!
        assertFalse(firstDir == secondDir, "a load publishes a new generation directory")
        assertTrue(firstDir.isDirectory, "the outgoing generation survives its successor's load")

        // The first host still reads its own generation's bytes, not the second's.
        assertEquals(
          "mask-1",
          (firstHost.knownDifferenceArtifact("glyph/mask.png")
              as ServeKnownDifferences.Artifact.Bytes)
            .bytes
            .decodeToString(),
        )
        // And the new host reads the new ones.
        assertEquals(
          "mask-2",
          (registered.getValue("compose-m3").knownDifferenceArtifact("glyph/mask.png")
              as ServeKnownDifferences.Artifact.Bytes)
            .bytes
            .decodeToString(),
        )

        // A third load retires the first generation: the grace period is one refresh, not forever.
        generation = "3"
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertFalse(firstDir.exists(), "the generation two loads back is swept")
        assertTrue(secondDir.isDirectory, "the generation one load back is still readable")
      }

      test("a document the engine refuses whole names nothing to fetch") {
        // Each is a rejection of the file, reached before `readArtifact`, with no `statuses`; a
        // stager
        // that fetched anyway would pull up to 256 × 2 × 8 MiB per refresh.
        val record =
          """{"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40","mask":"mask.png"}"""
        val refused =
          mapOf(
            "another schema" to
              """{"schema":"compose-preview-known-differences/v2","acceptances":[$record]}""",
            "an unknown document-level member" to
              """{"schema":"${ServeKnownDifferences.SCHEMA}","note":"hi","acceptances":[$record]}""",
            "a record that is not an object" to
              """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[$record,7]}""",
            "an unkeyable id" to
              """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[$record,{"id":"  ","mask":"m.png"}]}""",
            "a non-string id" to
              """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[$record,{"id":7,"mask":"m.png"}]}""",
            // Case-folded: `glyph` and `GLYPH` are two map keys and one directory on Windows and on
            // a
            // default macOS filesystem, so a document carrying both cannot be checked out intact.
            "a case-folded duplicate id" to
              """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[$record,{"id":"GLYPH","mask":"m.png"}]}""",
          )

        for ((why, document) in refused) {
          val root = tempRoot()
          val requested = CopyOnWriteArrayList<String>()
          val store =
            ServeCatalogStore(
              root = root,
              register = { n, h -> registered[n] = h },
              trust = { TrustStore.EMPTY },
              fetch = { url ->
                requested += url
                when {
                  url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                    """
                    {"schema":"design-parity-catalog/v1","system":"compose-m3",
                     "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
                    """
                      .trimIndent()
                      .encodeToByteArray()
                  url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                  url.contains("/parity/known-differences/") -> "mask".encodeToByteArray()
                  url.endsWith("/images/button.png") -> png()
                  else -> null
                }
              },
            )

          assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok, why)
          assertTrue(
            requested.none { it.contains("/parity/known-differences/") },
            "artifacts were fetched for a document refused for $why: $requested",
          )
          // Staged regardless: the refusal is the consumer's to voice, and it needs the bytes.
          assertTrue(
            registered.getValue("compose-m3").knownDifferences()
              is ServeKnownDifferences.Document.Text,
            why,
          )
        }
      }

      test("an id blank only to the JVM does not cost the other records their artifacts") {
        // The mirror must never claim a rejection the engine wouldn't make. JVM `isBlank()` treats
        // U+001C..U+001F as whitespace but ECMAScript `trim()` doesn't, so this id is keyable to
        // the
        // engine (that record fails as `id-not-safe`; the rest are read).
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val document =
          """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[
        {"id":"\u001C","mask":"m.png"},
        {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
         "mask":"mask.png"}]}"""
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  """
                  {"schema":"design-parity-catalog/v1","system":"compose-m3",
                   "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
                  """
                    .trimIndent()
                    .encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.endsWith("/parity/known-differences/glyph/mask.png") ->
                  "mask".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(
          requested.any { it.endsWith("/parity/known-differences/glyph/mask.png") },
          "the legal record's artifact was skipped: $requested",
        )
        assertTrue(
          registered.getValue("compose-m3").knownDifferenceArtifact("glyph/mask.png")
            is ServeKnownDifferences.Artifact.Bytes,
        )
      }

      test("an id blank to JavaScript still rejects the document") {
        // Conversely `trim()` removes U+00A0, which `Character.isWhitespace` doesn't: the engine
        // rejects the document, so nothing is worth fetching.
        val root = tempRoot()
        val requested = CopyOnWriteArrayList<String>()
        val document =
          """{"schema":"${ServeKnownDifferences.SCHEMA}","acceptances":[
        {"id":"\u00A0","mask":"m.png"},
        {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
         "mask":"mask.png"}]}"""
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  """
                  {"schema":"design-parity-catalog/v1","system":"compose-m3",
                   "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
                  """
                    .trimIndent()
                    .encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.contains("/parity/known-differences/") -> "mask".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(
          requested.none { it.contains("/parity/known-differences/") },
          "artifacts were fetched for a document the engine refuses whole: $requested",
        )
      }

      test("a throttled optional asset leaves the load incomplete") {
        // The load succeeds (optional writers are fail-soft) but is marked `incomplete`, so the
        // refresher re-reads this revision instead of treating it as settled.
        val (result, asked) =
          loadWithIssueIndexOutcome(BranchFetch.Throttled(retryAfterSeconds = 5))
        assertTrue(
          asked.any { it.endsWith("/parity/issues.json") },
          "the index was asked for: $asked",
        )
        val ok = result as ServeCatalogStore.Result.Ok
        assertTrue(ok.incomplete, "a throttled optional asset must not read as a settled revision")
      }

      test("an optional asset the branch does not have leaves the load complete") {
        // `404` is an answer: most catalogs publish no issue index, so it must not mark the load
        // incomplete.
        val (result, _) = loadWithIssueIndexOutcome(BranchFetch.NotFound)
        val ok = result as ServeCatalogStore.Result.Ok
        assertTrue(!ok.incomplete, "a genuinely absent optional asset is a settled answer")
      }

      test("a transport failure on an optional asset leaves the load incomplete") {
        val (result, _) = loadWithIssueIndexOutcome(BranchFetch.Transport("SocketTimeoutException"))
        assertTrue((result as ServeCatalogStore.Result.Ok).incomplete)
      }

      test("a transient failure on a request-time read does not un-settle a concurrent load") {
        // `incomplete` speaks for the operation that issued the read, not the store: lazy
        // request-time
        // reads run continuously, and a store-wide signal would force full reloads every poll while
        // the
        // host is unwell.
        val requested = CopyOnWriteArrayList<String>()
        var host: ServeBundleHost? = null
        val watched = java.util.concurrent.atomic.AtomicBoolean(false)
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            networkFetch = { url, _ ->
              requested += url
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> {
                  // Once the host exists, drive one lazy capture read from a thread that is inside
                  // no
                  // load at all, and let it finish before this load continues.
                  val h = host
                  if (h != null && watched.compareAndSet(false, true)) {
                    val t = Thread { h.motionBytes("switch-on__ideal__default__dark", ".apng") }
                    t.start()
                    t.join()
                  }
                  BranchFetch.Ok(motionCatalogJson.toByteArray())
                }
                url.endsWith(".png") -> BranchFetch.Ok(png())
                // The capture is the unwell asset. It is never staged at registration, so only the
                // request-time read below ever touches it.
                url.endsWith(".apng") -> BranchFetch.Throttled(retryAfterSeconds = 5)
                else -> BranchFetch.NotFound
              }
            },
          )

        assertTrue((store.load("compose-m3") as ServeCatalogStore.Result.Ok).incomplete.not())
        host = registered.getValue("compose-m3")

        val second = store.load("compose-m3") as ServeCatalogStore.Result.Ok
        assertTrue(watched.get(), "the request-time read ran during the second load")
        assertTrue(
          requested.any { it.endsWith(".apng") },
          "and it really was throttled: $requested",
        )
        assertFalse(
          second.incomplete,
          "a throttled read issued outside this load must not un-settle the revision it loaded",
        )
        assertNull(host.motionBytes("switch-on__ideal__default__dark", ".apng"))
      }

      test("a throttled post-publish vector fill un-settles the revision") {
        // `incomplete` covers only what the load read. Vector fills run on `figmaExecutor` after
        // publishing, so a throttle there must be reported separately or the vectors wait for the
        // next
        // commit.
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png",
             "figma":{"nodeId":"1:2"}}]}]}
          """
            .trimIndent()
        val unsettled = CopyOnWriteArrayList<String>()
        val deferred = mutableListOf<Runnable>()
        // The publish path fetches one or two vectors inline; throttling only after load returns
        // isolates a failure the load couldn't have counted.
        var published = false
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            // Deferred, so the load returns before the lane runs — which is the whole point.
            figmaExecutor = java.util.concurrent.Executor { deferred += it },
            onPostPublishIncomplete = { unsettled += it },
            networkFetch = { url, _ ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  BranchFetch.Ok(catalog.encodeToByteArray())
                url.endsWith(".png") -> BranchFetch.Ok(png())
                url.endsWith(".svg") ->
                  if (published) BranchFetch.Throttled(retryAfterSeconds = 5)
                  else BranchFetch.Ok("<svg/>".encodeToByteArray())
                else -> BranchFetch.NotFound
              }
            },
          )

        val result = store.load("compose-m3") as ServeCatalogStore.Result.Ok
        // The load itself read everything it needed: the vectors are not its business.
        assertTrue(!result.incomplete, "the publish path itself was complete")
        assertEquals(emptyList(), unsettled.toList(), "nothing is reported before the lane runs")

        published = true
        deferred.forEach { it.run() }

        assertEquals(
          listOf("compose-m3"),
          unsettled.toList(),
          "a throttled vector fill must un-settle the revision so the next tick re-reads it",
        )
      }

      test("a superseded post-publish lane does not un-settle the revision that replaced it") {
        // The lane checks the generation on entry but does I/O after, so a refresh can land
        // meanwhile;
        // it must not unsettle the fresh revision over the replaced one's throttle.
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png",
             "figma":{"nodeId":"1:2"}}]}]}
          """
            .trimIndent()
        val unsettled = CopyOnWriteArrayList<String>()
        val deferred = mutableListOf<Runnable>()
        lateinit var store: ServeCatalogStore
        // 0: first load. 1: the stale lane is reading. 2: the superseding load is running inside
        // it.
        var phase = 0
        var superseded = false
        store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            figmaExecutor = java.util.concurrent.Executor { deferred += it },
            onPostPublishIncomplete = { unsettled += it },
            networkFetch = { url, _ ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                  BranchFetch.Ok(catalog.encodeToByteArray())
                url.endsWith(".png") -> BranchFetch.Ok(png())
                url.endsWith(".svg") ->
                  if (phase != 1) BranchFetch.Ok("<svg/>".encodeToByteArray())
                  else {
                    // Mid-read, a refresh lands a whole new revision under a new generation — the
                    // thing the lane's entry check ran too early to see.
                    if (!superseded) {
                      superseded = true
                      phase = 2
                      store.load("compose-m3")
                      phase = 1
                    }
                    BranchFetch.Throttled(retryAfterSeconds = 5)
                  }
                else -> BranchFetch.NotFound
              }
            },
          )

        store.load("compose-m3")
        val stale = deferred.toList()
        deferred.clear()

        phase = 1
        stale.forEach { it.run() }
        assertTrue(superseded, "a newer revision really did land while the stale lane was reading")
        assertEquals(
          emptyList(),
          unsettled.toList(),
          "a lane whose revision has been superseded must not un-settle the one that replaced it",
        )
      }

      test("an over-sized artifact is staged, so the reader can refuse it as too large") {
        // Dropping it would leave a missing file, and a missing file is `artifact-unreadable`/404 —
        // a
        // different verdict from the contract's `artifact-too-large`/413, and one that hides why.
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val document =
          """
          {"schema":"compose-preview-known-differences/v1","acceptances":[
            {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
             "mask":"mask.png"}]}
          """
            .trimIndent()
        val oversized = ByteArray(ServeKnownDifferences.MAX_ARTIFACT_BYTES + 1)
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/parity/known-differences.json") -> document.encodeToByteArray()
                url.endsWith("/parity/known-differences/glyph/mask.png") -> oversized
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val artifact = registered.getValue("compose-m3").knownDifferenceArtifact("glyph/mask.png")
        assertTrue(
          artifact is ServeKnownDifferences.Artifact.TooLarge,
          "the reader refuses it from the file's length: $artifact",
        )
      }

      test("a catalog publishing no known differences serves without them") {
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        // Null, not an empty document: "this catalog accepts nothing" is the ordinary case, and the
        // band and the panel are both absent for it.
        assertNull(registered.getValue("compose-m3").knownDifferences())
      }

      test("a catalog publishing no parity feed serves without one") {
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertNull(registered.getValue("compose-m3").parityActivity())
      }

      /** A malformed feed must not reach the staging tree, let alone the page. */
      test("a parity feed that fails validation is not staged") {
        val root = tempRoot()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
                // Right filename, wrong schema token — the reader would discard it anyway; this
                // asserts it never lands.
                url.endsWith("/parity/activity.json") ->
                  """{"schema":"something-else/v9","gaps":[]}""".encodeToByteArray()
                url.endsWith("/images/button.png") -> png()
                else -> null
              }
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertNull(registered.getValue("compose-m3").parityActivity())
      }

      test("valid inline reference survives an invalid manifest duplicate") {
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}],
           "references":[{
             "id":"button-design","previewId":"button","label":"Inline fallback",
             "raster":{"path":"references/inline.png","width":2,"height":2},
             "source":{"provider":"inline"}
           }]}
          """
            .trimIndent()
        val manifest =
          """
          {"schema":"compose-preview-references/v1","references":[{
            "id":"button-design","previewId":"button","label":"Broken manifest entry",
            "raster":{"path":"references/manifest.png","width":2,"height":2,
              "sha256":"0000000000000000000000000000000000000000000000000000000000000000"},
            "source":{"provider":"manifest"}
          }]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
            url.endsWith("/references/index.json") -> manifest.encodeToByteArray()
            url.endsWith("/images/button.png") || url.endsWith("/references/manifest.png") -> png()
            url.endsWith("/references/inline.png") -> png()
            else -> null
          }
        }

        assertTrue(
          store(TrustStore.EMPTY, fetch = fetch).load("compose-m3") is ServeCatalogStore.Result.Ok,
        )

        val reference = registered.getValue("compose-m3").designReferencesFor("button").single()
        assertEquals("button-design", reference.id)
        assertEquals("Inline fallback", reference.label)
        assertEquals("inline", reference.source.provider)
      }

      test("a failed re-load leaves the previously-served catalog intact") {
        // The ServeCatalogRefresher re-runs load() on a live server; a transient total image outage
        // must NOT delete the currently-served catalog (which would 404 it until the next success).
        val root = tempRoot()
        var imagesAvailable = true
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalogJson.toByteArray()
            url.endsWith(".png") -> if (imagesAvailable) png() else null
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = fetch,
            registerWasm = { s, d ->
              if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok, "first load succeeds")
        val png =
          File(store.liveDir("compose-m3")!!, "previews/button-filled__ideal__default__dark.png")
        assertTrue(png.isFile, "the first load writes the preview PNG on disk")

        // Re-load with every image (transiently) unavailable — parseable catalog.json, zero images.
        imagesAvailable = false
        assertTrue(
          store.load("compose-m3") is ServeCatalogStore.Result.Failed,
          "a catalog with no usable images fails the re-load",
        )
        assertTrue(png.isFile, "the previously-served catalog is left intact on a failed re-load")
        assertFalse(
          File(root, "compose-m3/${ServeCatalogStore.STAGING_DIR}").exists(),
          "the staging dir is cleaned up",
        )
      }

      test("a catalog's baked figma svgs are fetched and served self-contained") {
        val flatSvg = "<svg><text>legacy light fallback</text></svg>"
        val variantSvg = "<svg><image href=\"ideal__default__dark.figma-raster/n0.png\"/></svg>"
        val crop = byteArrayOf(7, 7, 7)
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalogJson.toByteArray()
            url.endsWith("figma/button-filled.svg") -> flatSvg.toByteArray()
            url.endsWith("figma/button-filled/ideal__default__dark.svg") -> variantSvg.toByteArray()
            url.endsWith("figma/button-filled/ideal__default__dark.figma-raster/n0.png") -> crop
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        store(TrustStore.EMPTY, fetch = fetch).load("compose-m3")

        val host = registered.getValue("compose-m3")
        val ok =
          host.renderSvg("button-filled__ideal__default__dark", PreviewOverrides()) as SvgOutcome.Ok
        val out = ok.svg.decodeToString()
        val expected = java.util.Base64.getEncoder().encodeToString(crop)
        assertTrue(
          out.contains("data:image/png;base64,$expected"),
          "the exact dark-variant SVG is served and its sibling crop is inlined: $out",
        )
        assertFalse(
          out.contains("legacy light fallback"),
          "the flat light SVG does not replace dark",
        )
      }

      test("a catalog's published design tokens re-theme its web pages") {
        val tokens =
          """{"color":{"primary":{"${'$'}type":"color","${'$'}value":"#bf0031ff"},
         "surface":{"${'$'}type":"color","${'$'}value":"#fffbffff"},
         "onSurface":{"${'$'}type":"color","${'$'}value":"#201a1aff"}}}"""
        fun load(tokensFile: String): ServeBundleHost {
          registered.clear()
          val withTokens = catalogJson.dropLast(1) + ""","tokensFile":"$tokensFile"}"""
          store(TrustStore.EMPTY) { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> withTokens.toByteArray()
                url.endsWith("/tokens.dtcg.json") -> tokens.toByteArray()
                url.endsWith(".png") -> png()
                else -> null
              }
            }
            .load("compose-m3")
          return registered.getValue("compose-m3")
        }

        // The declared token file is fetched from the branch and projected onto the chrome's custom
        // properties.
        val themed = load("tokens.dtcg.json").webThemeCss
        assertTrue(
          // Light half of the pair: the projection emits one `light-dark(<light>, <dark>)`
          // declaration
          // per property (see ServeThemeCssTest), and this catalog is light-first.
          themed != null && themed.contains("--cp-accent: light-dark(#bf0031, "),
          "the catalog's own primary reaches the page palette: $themed",
        )
        // A `tokensFile` that tries to leave the catalog is not fetched at all — the branch is
        // trusted,
        // but a garbled/hostile value must not aim the fetch elsewhere. The pages then serve
        // unthemed.
        for (escape in
          listOf("../../secrets.json", "/etc/passwd", "https://elsewhere/tokens.json")) {
          assertNull(load(escape).webThemeCss, "tokensFile '$escape' must not be fetched")
        }
      }

      test("a catalog with no design tokens serves the built-in chrome") {
        store(TrustStore.EMPTY).load("compose-m3")
        assertNull(registered.getValue("compose-m3").webThemeCss)
      }

      test("preview ids are flattened to a single route-safe segment") {
        assertEquals(
          "button-filled__ideal__default__dark",
          ServeCatalogStore.previewIdFor("images/button-filled/ideal__default__dark.png"),
        )
      }

      /**
       * A catalog image whose only metadata is `previewParams` still gets a manifest entry, so its
       * ground, device frame and capture player reach [ServeBundleHost] (and
       * [ServeHost.bakedRcPlayer]).
       */
      test("an image whose only metadata is previewParams still reaches the manifest") {
        val flat =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"images":[
              {"path":"images/card/plain.png","previewParams":{"capturePlayer":"cmp-android"}}]}]}
          """
            .trimIndent()
        val root = tempRoot()
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> flat.toByteArray()
                url.endsWith(".png") -> png()
                else -> null
              }
            },
            registerWasm = { s, d ->
              if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val text =
          File(store.liveDir("compose-m3")!!, "previews/${ServeCatalogStore.VARIANTS_FILE}")
            .readText()
        assertTrue(
          text.contains("\"capturePlayer\":\"cmp-android\""),
          "the record survives with nothing else to carry it: $text",
        )
      }

      test(
        "a state-bearing catalog writes a variants manifest that round-trips onto host previews",
      ) {
        // A checkbox with a default + a non-default (unchecked) state, each in light and dark.
        val stateful =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Checkbox","images":[
              {"path":"images/checkbox/ideal__default__light.png","state":"default","theme":"light"},
              {"path":"images/checkbox/ideal__default__dark.png","state":"default","theme":"dark"},
              {"path":"images/checkbox/ideal__unchecked__light.png","state":"unchecked","theme":"light"},
              {"path":"images/checkbox/ideal__unchecked__dark.png","state":"unchecked","theme":"dark"}]}]}
          """
            .trimIndent()
        val root = tempRoot()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> stateful.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = fetch,
            registerWasm = { s, d ->
              if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        // The manifest is written into the served previews dir, with null keys omitted (all present
        // here).
        val manifest =
          File(store.liveDir("compose-m3")!!, "previews/${ServeCatalogStore.VARIANTS_FILE}")
        assertTrue(manifest.isFile, "variants.json is written")
        val text = manifest.readText()
        assertTrue(
          text.contains(
            "\"checkbox__ideal__unchecked__light\":{" +
              "\"state\":\"unchecked\",\"theme\":\"light\",\"componentId\":\"Checkbox\"}",
          ),
          "manifest carries the unchecked/light entry: $text",
        )

        // …and round-trips onto the registered host's previews.
        val host = registered.getValue("compose-m3")
        val byId = host.previews.associateBy { it.id }
        assertEquals(
          "unchecked" to "dark",
          byId.getValue("checkbox__ideal__unchecked__dark").let { it.state to it.theme },
        )
        assertEquals(
          "default" to "light",
          byId.getValue("checkbox__ideal__default__light").let { it.state to it.theme },
        )
      }

      test("repository-wide catalog retains each preview source module") {
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"all-modules",
           "source":{"repo":"yschimke/compose-ai-tools","ref":"main","module":""},
           "components":[{"componentId":"TV","sourceFile":"src/main/kotlin/Main.kt",
             "sourceModule":":tv","images":[{"path":"images/tv.png"}]}]}
          """
            .trimIndent()
        val cleared = mutableListOf<String>()
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
                url.endsWith(".png") -> png()
                else -> null
              }
            },
            clearTrustedBundles = { cleared += it },
          )

        assertTrue(store.load("all-modules") is ServeCatalogStore.Result.Ok)
        val preview = registered.getValue("all-modules").previews.single()
        assertEquals("src/main/kotlin/Main.kt", preview.sourceFile)
        assertEquals(":tv", preview.sourceModule)
        assertEquals(listOf("all-modules"), cleared)
      }

      test("catalog image declarations reach the baked browse surface") {
        // A supplement-only preview's daemon is opened lazily, so these catalog fields are the only
        // declaration source available when /api/previews and the initial viewer are built.
        val declared =
          """
          {"schema":"design-parity-catalog/v1","system":"meshcore","components":[
            {"componentId":"Device","images":[{
              "path":"images/device/ideal__default__dark.png",
              "previewId":"Device_Dark",
              "overrides":[{"key":"count","type":"int","label":"Count",
                "default":{"kind":"int","value":2}}],
              "remoteComposeKnobs":[{"name":"label",
                "default":{"kind":"string","value":"Hello"}}],
              "supportsFocus":true,
              "supportsGestures":true
            }]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> declared.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }

        assertTrue(
          store(TrustStore.EMPTY, fetch = fetch).load("meshcore") is ServeCatalogStore.Result.Ok,
        )

        val preview = registered.getValue("meshcore").previews.single()
        assertEquals(listOf("count"), preview.overrides.map { it.key })
        assertEquals(listOf("label"), preview.remoteComposeKnobs.map { it.name })
        assertTrue(preview.supportsFocus)
        assertTrue(preview.supportsGestures)
      }

      test("a fixedTheme image reaches the browse surface with nothing else declared") {
        // A theme specimen declares no knobs or features, so `fixedTheme` must carry its own
        // variants-manifest entry, or the landing would re-render it under a themeProvider
        // override.
        val declared =
          """
          {"schema":"design-parity-catalog/v1","system":"meshcore","components":[
            {"componentId":"Theme","images":[{
              "path":"images/theme/meshcore-light.png",
              "previewId":"themecatalog__MeshCore_Light",
              "fixedTheme":true
            }]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> declared.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }

        assertTrue(
          store(TrustStore.EMPTY, fetch = fetch).load("meshcore") is ServeCatalogStore.Result.Ok,
        )

        assertTrue(registered.getValue("meshcore").previews.single().fixedTheme)
      }

      test("a second-tier image reaches the browse surface as one") {
        // Likewise this flag rides its own entry; otherwise every exhaustive matrix cell would be
        // listed in the component's tree.
        val declared =
          """
          {"schema":"design-parity-catalog/v1","system":"meshcore","components":[
            {"componentId":"Progress","images":[{
              "path":"images/progress/ideal__segments-13.png",
              "previewId":"progress__ideal__segments-13",
              "state":"segments-13",
              "secondary":true
            }]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> declared.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }

        assertTrue(
          store(TrustStore.EMPTY, fetch = fetch).load("meshcore") is ServeCatalogStore.Result.Ok,
        )

        val preview = registered.getValue("meshcore").previews.single()
        assertTrue(preview.secondary)
        // The cell keeps everything else a cell has — it is listed differently, not served
        // differently.
        assertEquals("segments-13", preview.state)
      }

      test("catalog props preserve arbitrary JSON values through the variants manifest") {
        val flexibleProps =
          """
          {"schema":"design-parity-catalog/v1","system":"reply","components":[
            {"componentId":"Adaptive/Phone","images":[
              {"path":"images/adaptive-phone/ideal__default.png","props":{
                "enabled":true,
                "count":3,
                "nullable":null,
                "nested":{"mode":"compact"},
                "items":[1,"two"]
              }}]}]}
          """
            .trimIndent()
        val root = tempRoot()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> flexibleProps.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = fetch,
          )

        assertTrue(store.load("reply") is ServeCatalogStore.Result.Ok)
        val expected =
          Json.parseToJsonElement(
              """{"enabled":true,"count":3,"nullable":null,"nested":{"mode":"compact"},"items":[1,"two"]}""",
            )
            .jsonObject
        val preview = registered.getValue("reply").previews.single()
        assertEquals(expected, preview.props)

        val manifest =
          File(store.liveDir("reply")!!, "previews/${ServeCatalogStore.VARIANTS_FILE}").readText()
        assertEquals(
          expected,
          Json.parseToJsonElement(manifest)
            .jsonObject
            .values
            .single()
            .jsonObject
            .getValue("props")
            .jsonObject,
        )
      }

      test("a malformed catalog reports the deserialization error") {
        val malformed = """{"components":"not-an-array"}"""
        val result =
          store(
              TrustStore.EMPTY,
              fetch = { url ->
                if (url.endsWith("/${ServeCatalogStore.CATALOG_FILE}")) malformed.toByteArray()
                else null
              },
            )
            .load("broken")

        assertTrue(result is ServeCatalogStore.Result.Failed)
        assertTrue(result.reason.startsWith("could not parse catalog.json: "), result.reason)
        assertTrue(result.reason.length > "could not parse catalog.json: ".length, result.reason)
      }

      test("a sectioned catalog carries section, group and order onto host previews") {
        // Two components tagged with a section (the tab) + group (the sub-heading) — the
        // tabbed-catalog
        // structure. Order follows the authored component list, not the id-sorted host order.
        val sectioned =
          """
          {"schema":"design-parity-catalog/v1","system":"meshcore-mobile","components":[
            {"componentId":"Theme/Light","section":"Themes","group":"Foundation","images":[
              {"path":"images/theme-light/ideal__default__compact.png"}]},
            {"componentId":"ContactRow","section":"Components","group":"Contacts","images":[
              {"path":"images/contactrow/ideal__default__compact.png"}]}]}
          """
            .trimIndent()
        val root = tempRoot()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> sectioned.toByteArray()
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = fetch,
            registerWasm = { s, d ->
              if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
            },
          )
        assertTrue(store.load("meshcore-mobile") is ServeCatalogStore.Result.Ok)

        // variants.json carries the section/group/order the tabbed landing keys off (state/theme
        // absent).
        val manifest =
          File(store.liveDir("meshcore-mobile")!!, "previews/${ServeCatalogStore.VARIANTS_FILE}")
        val text = manifest.readText()
        assertTrue(
          text.contains("\"section\":\"Themes\"") && text.contains("\"group\":\"Foundation\""),
          "manifest carries section + group: $text",
        )
        assertTrue(text.contains("\"order\":"), "manifest carries the authored order: $text")

        // …and round-trips onto the host previews, in authored order (Themes component first).
        val host = registered.getValue("meshcore-mobile")
        val byId = host.previews.associateBy { it.id }
        val theme = byId.getValue("theme-light__ideal__default__compact")
        assertEquals("Themes", theme.section)
        assertEquals("Foundation", theme.group)
        assertEquals(0, theme.catalogOrder)
        val row = byId.getValue("contactrow__ideal__default__compact")
        assertEquals("Components", row.section)
        assertEquals("Contacts", row.group)
        assertEquals(1, row.catalogOrder)
      }

      test("a trusted liveBundle catalog hands the builder the catalog-id to daemon-id alias") {
        // A catalog with a liveBundle and per-image previewId: the store fetches the bundle and
        // invokes
        // the live builder with the catalog-id → daemon-id alias (see ServeCatalogLiveHost). Only
        // images declaring a previewId are aliased.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"},
             {"path":"images/button-filled/ideal__keyboard-focus__dark.png","theme":"dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> byteArrayOf(1, 2, 3)
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var captured: Map<String, String>? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, alias, _, _, _ ->
              captured = alias
              true // pretend the live host took over, so no static host is registered
            },
          )
        val result = store.load("compose-m3")

        assertTrue(result is ServeCatalogStore.Result.Ok)
        // Only the previewId-bearing image is aliased; the keyboard-focus (Android-only) image is
        // not.
        assertEquals(mapOf("button-filled__ideal__default__dark" to "FilledButton_Dark"), captured)
        // The live builder claimed the session, so nothing was registered as a plain static host.
        assertTrue(registered["compose-m3"] == null)
      }

      test("a producer trusted only in the render guest never builds or compiles on this host") {
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "source":{"repo":"yschimke/compose-ai-tools","ref":"main","module":":samples:m3"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> byteArrayOf(1, 2, 3)
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        fun load(runner: String?, liveLaneStarts: Boolean = false): List<Boolean?> {
          var guest: Boolean? = null
          var cleared = false
          var recorded = false
          var sourceBuilt = false
          val store =
            ServeCatalogStore(
              root = tempRoot(),
              register = { n, h -> registered[n] = h },
              trust = {
                TrustStore(
                  branches =
                    listOf(
                      TrustedBranch(
                        "yschimke/compose-ai-tools",
                        "design-artifacts/*",
                        runner = runner,
                      ),
                    ),
                )
              },
              fetch = fetch,
              // The guest lane is not running: the store must still not fall back to a host build.
              buildTrustedBundle = { _, _, _, _, _, _, g ->
                guest = g
                liveLaneStarts
              },
              recordTrustedBundles = { _, _ -> recorded = true },
              clearTrustedBundles = { cleared = true },
              buildTrustedSource = { _, _, _, _ ->
                sourceBuilt = true
                false
              },
            )
          assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
          return listOf(guest, recorded, sourceBuilt, cleared)
        }

        assertEquals(listOf(true, false, false, true), load(TrustedBranch.RUNNER_GUEST))
        // A guest lane that starts still drops what an earlier unrestricted load recorded.
        assertEquals(listOf(true, false, false, true), load(TrustedBranch.RUNNER_GUEST, true))
        // The same producer without the restriction keeps every host lane.
        assertEquals(listOf(false, true, true, false), load(null))
      }

      test("liveBundles partition aliases and per-preview paths by module") {
        val prefix = "module_3a7476__"
        val json =
          """
      {"schema":"design-parity-catalog/v1","system":"all-modules",
       "liveBundle":{"path":"bundle/","file":"0000.png"},
       "liveBundles":[
         {"module":":mobile","path":"bundle/","file":"0000.png","previewIdPrefix":""},
         {"module":":tv","path":"bundle/modules/module_3a7476/","file":"module_3a7476.png","previewIdPrefix":"$prefix"}],
       "components":[
         {"componentId":"Mobile","images":[{"path":"images/mobile.png","previewId":"activity__MainActivity"}]},
         {"componentId":"TV","images":[{"path":"images/tv.png","previewId":"${prefix}activity__MainActivity"}]}]}
      """
            .trimIndent()
        // Both spellings exist: an exact manifest match must win over prefix removal.
        val bundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["activity__MainActivity","${prefix}activity__MainActivity"],"coverPreviewId":"activity__MainActivity","classpath":[{"kind":"module","path":"classes/app.jar"}],"modulePath":":app","producedBy":"test"}""",
          )
        val requested = java.util.concurrent.CopyOnWriteArrayList<String>()
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/0000.png") ||
              url.endsWith("bundle/modules/module_3a7476/module_3a7476.png") -> bundle
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var captured: List<ServeCatalogStore.TrustedModuleBundle>? = null
        var recorded: List<ServeCatalogStore.VerifiedModuleBundle>? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundles = { _, bundles, _, _ ->
              captured = bundles
              true
            },
            recordTrustedBundles = { _, bundles -> recorded = bundles },
          )

        assertTrue(store.load("all-modules") is ServeCatalogStore.Result.Ok)
        val modules = assertNotNull(captured)
        assertEquals(listOf(":mobile", ":tv"), modules.map { it.module })
        assertEquals(listOf(":mobile", ":tv"), assertNotNull(recorded).map { it.module })
        assertEquals(mapOf("mobile" to "activity__MainActivity"), modules[0].alias)
        assertEquals(mapOf("tv" to "${prefix}activity__MainActivity"), modules[1].alias)
        assertEquals(
          mapOf("${prefix}activity__MainActivity" to "${prefix}activity__MainActivity"),
          modules[1].localPreviewIds,
        )
        modules[1].perPreviewBundle.fetch("${prefix}activity__MainActivity")
        assertTrue(
          requested.any {
            it.endsWith("bundle/modules/module_3a7476/previews/${prefix}activity__MainActivity.png")
          },
        )
        assertTrue(registered["all-modules"] == null)
      }

      test(
        "liveBundles translate catalog namespaces to manifest ids without changing module ownership",
      ) {
        val prefix = "module_3a7476__"
        val json =
          """
      {"schema":"design-parity-catalog/v1","system":"all-modules",
       "liveBundle":{"path":"bundle/","file":"0000.png"},
       "liveBundles":[
         {"module":":mobile","path":"bundle/","file":"0000.png","previewIdPrefix":""},
         {"module":":tv","path":"bundle/modules/module_3a7476/","file":"module_3a7476.png","previewIdPrefix":"$prefix"}],
       "components":[
         {"componentId":"Mobile","images":[{"path":"images/mobile.png","previewId":"activity__MainActivity"}]},
         {"componentId":"TV","images":[{"path":"images/tv.png","previewId":"${prefix}activity__MainActivity"}]}]}
      """
            .trimIndent()
        val mobileBundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["activity__MainActivity"],"coverPreviewId":"activity__MainActivity","classpath":[{"kind":"module","path":"classes/app.jar"}],"modulePath":":app","producedBy":"test","externalResources":[]}""",
          )
        val tvBundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["activity__MainActivity"],"coverPreviewId":"activity__MainActivity","classpath":[{"kind":"module","path":"classes/app.jar"}],"modulePath":":app","producedBy":"test","externalResources":[]}""",
          )
        val requested = java.util.concurrent.CopyOnWriteArrayList<String>()
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/0000.png") -> mobileBundle
            url.endsWith("bundle/modules/module_3a7476/module_3a7476.png") -> tvBundle
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var captured: List<ServeCatalogStore.TrustedModuleBundle>? = null
        var recorded: List<ServeCatalogStore.VerifiedModuleBundle>? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundles = { _, bundles, _, _ ->
              captured = bundles
              true
            },
            recordTrustedBundles = { _, bundles -> recorded = bundles },
          )

        assertTrue(store.load("all-modules") is ServeCatalogStore.Result.Ok)
        val modules = assertNotNull(captured)
        assertEquals(listOf(":mobile", ":tv"), modules.map { it.module })
        assertEquals(listOf(":mobile", ":tv"), assertNotNull(recorded).map { it.module })
        assertEquals(mapOf("mobile" to "activity__MainActivity"), modules[0].alias)
        assertEquals(mapOf("tv" to "${prefix}activity__MainActivity"), modules[1].alias)
        assertEquals(
          mapOf("activity__MainActivity" to "activity__MainActivity"),
          modules[0].localPreviewIds,
        )
        assertEquals(
          mapOf("${prefix}activity__MainActivity" to "activity__MainActivity"),
          modules[1].localPreviewIds,
        )
        modules[1].perPreviewBundle.fetch("${prefix}activity__MainActivity")
        assertTrue(
          requested.any {
            it.endsWith("bundle/modules/module_3a7476/previews/activity__MainActivity.png")
          },
        )
        assertTrue(registered["all-modules"] == null)
      }

      test("the empty-prefix liveBundle is the primary even when declared after a prefixed one") {
        val prefix = "module_3a7476__"
        // The prefixed module comes first: the primary must be the bundle whose local ids are the
        // catalog's ids.
        val json =
          """
      {"schema":"design-parity-catalog/v1","system":"all-modules",
       "liveBundles":[
         {"module":":tv","path":"bundle/modules/module_3a7476/","file":"module_3a7476.png","previewIdPrefix":"$prefix"},
         {"module":":mobile","path":"bundle/","file":"0000.png","previewIdPrefix":""}],
       "components":[
         {"componentId":"Mobile","images":[{"path":"images/mobile.png","previewId":"activity__MainActivity"}]},
         {"componentId":"TV","images":[{"path":"images/tv.png","previewId":"${prefix}activity__MainActivity"}]}]}
      """
            .trimIndent()
        val bundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["activity__MainActivity"],"coverPreviewId":"activity__MainActivity","classpath":[{"kind":"module","path":"classes/app.jar"}],"modulePath":":app","producedBy":"test","externalResources":[]}""",
          )
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/0000.png") ||
              url.endsWith("bundle/modules/module_3a7476/module_3a7476.png") -> bundle
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var captured: List<ServeCatalogStore.TrustedModuleBundle>? = null
        var recorded: List<ServeCatalogStore.VerifiedModuleBundle>? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundles = { _, bundles, _, _ ->
              captured = bundles
              true
            },
            recordTrustedBundles = { _, bundles -> recorded = bundles },
          )

        assertTrue(store.load("all-modules") is ServeCatalogStore.Result.Ok)
        val modules = assertNotNull(captured)
        assertEquals(listOf(":mobile", ":tv"), modules.map { it.module })
        assertEquals(listOf(":mobile", ":tv"), assertNotNull(recorded).map { it.module })
        assertEquals(
          mapOf("activity__MainActivity" to "activity__MainActivity"),
          modules[0].localPreviewIds,
        )
        assertEquals(
          mapOf("${prefix}activity__MainActivity" to "activity__MainActivity"),
          modules[1].localPreviewIds,
        )
      }

      test("a mixed liveBundle routes class-backed and IR previews to the daemon") {
        val remoteId = "com.example.CatalogKt.RemotePreview"
        val widgetId = "com.example.WidgetKt.WidgetPreview"
        val rcBytes = byteArrayOf(0x52, 0x43, 0x01)
        val bundle =
          polyglotBundle(
            manifest =
              """
          {"schemaVersion":8,"backend":"android",
           "previewIds":["$remoteId","$widgetId"],"coverPreviewId":"$remoteId",
           "classpath":[{"kind":"module","path":"classes/app.jar"}],
           "modulePath":":samples:remote","producedBy":"test",
           "intermediateRepresentations":[
             {"previewId":"$remoteId","format":"remotecompose","path":"ir/$remoteId.rc"}
           ],"externalResources":[]}
          """
                .trimIndent(),
            extra = mapOf("ir/$remoteId.rc" to rcBytes),
          )
        val catalog =
          """
      {"schema":"design-parity-catalog/v1","system":"remote-m3",
       "liveBundle":{"path":"bundle/","file":"bundle.png"},
       "components":[
         {"componentId":"Remote","images":[
           {"path":"images/remote/ideal__default.png","previewId":"$remoteId"}]},
         {"componentId":"Widget","images":[
           {"path":"images/widget/ideal__default.png","previewId":"$widgetId"}]}
       ]}
      """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
            url.endsWith("bundle/bundle.png") -> bundle
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val root = tempRoot()
        var captured: Map<String, String>? = null
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = {
              TrustStore(
                branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
              )
            },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, alias, _, _, _ ->
              captured = alias
              true
            },
          )

        assertTrue(store.load("remote-m3") is ServeCatalogStore.Result.Ok)
        assertEquals(
          mapOf("remote__ideal__default" to remoteId, "widget__ideal__default" to widgetId),
          captured,
          "the daemon replays IR previews from the carried document instead of reflecting a class",
        )
        assertContentEquals(
          rcBytes,
          File(store.liveDir("remote-m3")!!, "ir/remote__ideal__default.rc").readBytes(),
          "the IR-backed preview remains available for browser-side replay",
        )
      }

      test("live bundles use the larger dedicated download envelope") {
        // jetchat (36.5 MB) and jetsnack (51.2 MB) exceed the 25 MB asset cap; the executable
        // bundle
        // takes the dedicated 100 MB path, while images stay tight.
        assertTrue(
          ServeCatalogStore.MAX_LIVE_BUNDLE_FETCH_BYTES >= 51_218_125L,
          "the live-bundle cap must accommodate the published jetsnack bundle",
        )
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"jetsnack",
           "liveBundle":{"path":"bundle/","file":"bundle.png"},
           "components":[{"componentId":"Button","images":[
             {"path":"images/button/ideal__default.png","previewId":"ButtonPreview"}]}]}
          """
            .trimIndent()
        // Written concurrently from the `serve-catalog-fetch` pool, so the recorder is concurrent
        // and
        // assertions read a snapshot by key.
        val requestedLimits = ConcurrentHashMap<String, Long>()
        // Outcome-shaped like the seam it stands in for: one transport, so no lane can reach the
        // network around an injected one.
        val networkFetch: (String, Long) -> BranchFetch = { url, maxBytes ->
          requestedLimits[url] = maxBytes
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
              BranchFetch.Ok(catalog.toByteArray())
            url.endsWith("bundle/bundle.png") -> BranchFetch.Ok(byteArrayOf(1, 2, 3))
            url.endsWith(".png") -> BranchFetch.Ok(png())
            else -> BranchFetch.NotFound
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var builderCalled = false
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            networkFetch = networkFetch,
            buildTrustedBundle = { _, _, _, _, _, _, _ ->
              builderCalled = true
              true
            },
          )

        assertTrue(store.load("jetsnack") is ServeCatalogStore.Result.Ok)
        val limits = requestedLimits.toMap()
        assertEquals(
          25L * 1024 * 1024,
          limits.entries.single { it.key.endsWith("/catalog.json") }.value,
        )
        assertEquals(
          ServeCatalogStore.MAX_LIVE_BUNDLE_FETCH_BYTES,
          limits.entries.single { it.key.endsWith("bundle/bundle.png") }.value,
        )
        assertTrue(builderCalled)
      }

      test("a trusted liveBundle catalog materialises ir rc docs re-keyed to the catalog id") {
        // The live bundle's `ir/<daemon-id>.rc` is re-keyed to the catalog id (via the alias) and
        // served at `/render/<catalog-id>.rc`. A preview whose daemon twin has no `.rc` stays
        // docless.
        val root = tempRoot()
        val rcBytes = byteArrayOf(0x52, 0x43, 0x07, 0x08)
        val bundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a",""" +
                """"externalResources":[]}""",
            extra = mapOf("ir/FilledButton_Dark.rc" to rcBytes),
          )
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"},
             {"path":"images/button-filled/ideal__keyboard-focus__dark.png","theme":"dark","previewId":"FilledButton_Focus"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> bundle
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            // Return false so the live builder yields and the baked static host is registered —
            // that's
            // the host whose `remoteComposeDoc` serves the materialised `.rc`.
            buildTrustedBundle = { _, _, _, _, _, _, _ -> false },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        // On disk: the daemon-keyed entry landed re-keyed to the catalog id, beside `previews/`.
        assertTrue(
          File(store.liveDir("compose-m3")!!, "ir/button-filled__ideal__default__dark.rc").isFile,
          "ir/<catalog-id>.rc materialised",
        )
        val host = registered.getValue("compose-m3")
        assertTrue(
          rcBytes.contentEquals(host.remoteComposeDoc("button-filled__ideal__default__dark")),
          "the baked host serves the re-keyed document bytes",
        )
        assertTrue(host.hasRemoteComposeDoc("button-filled__ideal__default__dark"))
        // The focus variant's daemon twin (FilledButton_Focus) has no `.rc` entry → docless.
        assertEquals(null, host.remoteComposeDoc("button-filled__ideal__keyboard-focus__dark"))
      }

      test("the per-preview fetcher fetches a daemon-id's own split bundle beside the liveBundle") {
        // The builder gets a per-preview fetcher: a daemon-preview id fetches that preview's own
        // split
        // bundle from <liveBundle.path>/previews/<daemon-id>.png; a miss returns null (fall back to
        // the
        // monolithic daemon).
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val perPreviewBytes =
          polyglotBundle(
            """{"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a","classpath":[{"kind":"module","path":"classes/app.jar"}],"modulePath":":app","producedBy":"test"}""",
          )
        // Thread-safe: background fetch lanes write this recorder while assertions read it.
        val requested = java.util.concurrent.CopyOnWriteArrayList<String>()
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> byteArrayOf(1, 2, 3)
            url.endsWith("bundle/previews/FilledButton_Dark.png") -> perPreviewBytes
            // Any OTHER per-preview bundle 404s (the branch ships none for it).
            url.contains("bundle/previews/") -> null
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var perPreviewAccess: PerPreviewBundleAccess? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            networkProbe = { url ->
              requested += "HEAD $url"
              // Outcome-shaped like the real seam, so "absent" and "refused" are distinguishable.
              if (url.endsWith("bundle/previews/FilledButton_Dark.png"))
                BranchFetch.Ok(ByteArray(0))
              else BranchFetch.NotFound
            },
            buildTrustedBundle = { _, _, _, _, _, access, _ ->
              perPreviewAccess = access
              true
            },
          )
        store.load("compose-m3")

        val access = assertNotNull(perPreviewAccess)
        val previewUrl = "bundle/previews/FilledButton_Dark.png"
        val getsBeforeProbe = requested.count { it.endsWith(previewUrl) && !it.startsWith("HEAD ") }
        assertTrue(access.available("FilledButton_Dark"))
        assertEquals(
          getsBeforeProbe,
          requested.count { it.endsWith(previewUrl) && !it.startsWith("HEAD ") },
          "availability probes must not download or hydrate the bundle",
        )
        val fetcher = access.fetch
        // A mapped daemon id resolves its own split bundle from previews/<daemon-id>.png…
        val hit = fetcher("FilledButton_Dark")
        assertTrue(hit != null && hit.isFile)
        assertContentEquals(perPreviewBytes, hit.readBytes())
        assertTrue(requested.any { it.endsWith("bundle/previews/FilledButton_Dark.png") })
        // …a second request for the same id re-uses the cached file rather than re-downloading…
        val fetchCountBefore = requested.count {
          it.endsWith("bundle/previews/FilledButton_Dark.png")
        }
        fetcher("FilledButton_Dark")
        assertEquals(
          fetchCountBefore,
          requested.count { it.endsWith("bundle/previews/FilledButton_Dark.png") },
          "the cached per-preview bundle is re-used",
        )
        // …and an id the branch ships no per-preview bundle for yields null (falls back to
        // monolith).
        assertNull(fetcher("MissingButton_Light"))
      }

      test("the per-preview fetcher re-embeds the live bundle's external resources") {
        val font = "FONT-BYTES".encodeToByteArray()
        val sha = shaHex(font)
        val manifest =
          """{"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a","classpath":[{"kind":"module","path":"classes/app.jar"}],"modulePath":":app","producedBy":"test","externalResources":[{"path":"fonts/Test.ttf","sha256":"$sha","size":${font.size}}]}"""
        val bundleBytes = polyglotBundle(manifest)
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> bundleBytes
            url.endsWith("bundle/previews/FilledButton_Dark.png") -> bundleBytes
            url.endsWith("bundle/res/$sha") -> font
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        var fetchPerPreview: ((String) -> File?)? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = {
              TrustStore(
                branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
              )
            },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, _, _, access, _ ->
              fetchPerPreview = access.fetch
              true
            },
          )
        store.load("compose-m3")

        val hydrated = assertNotNull(fetchPerPreview?.invoke("FilledButton_Dark"))
        val outer = zipEntries(BundleReader.extractZipBytes(hydrated))
        val hydratedManifest =
          Json.parseToJsonElement(outer.getValue("bundle.json").decodeToString()).jsonObject
        assertFalse("externalResources" in hydratedManifest)
        val appJar = zipEntries(outer.getValue("classes/app.jar"))
        assertContentEquals(font, appJar.getValue("fonts/Test.ttf"))
      }

      test("daemon ids that sanitize to the same stem skip the per-preview lane") {
        // `bundle split` disambiguates colliding sanitised ids with suffixes the server can't
        // reconstruct, so two ids sanitising to one stem must both resolve null (falling back to
        // the
        // monolithic daemon).
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Foo","images":[
             {"path":"images/foo/a.png","theme":"dark","previewId":"Foo Bar"},
             {"path":"images/foo/b.png","theme":"dark","previewId":"Foo_Bar"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> byteArrayOf(1, 2, 3)
            url.contains("bundle/previews/") ->
              byteArrayOf(4, 5, 6) // present, but must NOT be used
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var fetchPerPreview: ((String) -> File?)? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, _, _, access, _ ->
              fetchPerPreview = access.fetch
              true
            },
          )
        store.load("compose-m3")

        val fetcher = fetchPerPreview!!
        // Both colliding ids skip the per-preview lane (null) despite the branch serving a
        // Foo_Bar.png.
        assertNull(fetcher("Foo Bar"))
        assertNull(fetcher("Foo_Bar"))
      }

      test("a trusted liveBundle's externalized fonts are fetched into a cache and materialized") {
        // The bundle declares an externalized font; the store must fetch it from bundle/res/<sha>,
        // verify the hash, cache it under <root>/.res-cache/, and place it at its recorded path in
        // a
        // materialized classpath dir so `getResourceAsStream("/fonts/…")` resolves.
        val font = ByteArray(2048) { (it % 131).toByte() }
        val sha =
          java.security.MessageDigest.getInstance("SHA-256").digest(font).joinToString("") {
            "%02x".format(it)
          }
        val bundleBytes =
          polyglotBundle(
            manifest =
              """
          {"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a",
           "classpath":[{"kind":"module","path":"classes/app.jar"}],
           "modulePath":":samples:design-catalog-m3","producedBy":"test",
           "externalResources":[{"path":"fonts/Roboto-Regular.ttf","sha256":"$sha","size":2048}]}
          """
                .trimIndent(),
          )
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> bundleBytes
            url.endsWith("bundle/res/$sha") -> font
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val root = tempRoot()
        var capturedDir: File? = null
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundle = { _, _, externalResourcesDir, _, _, _, _ ->
              capturedDir = externalResourcesDir
              true
            },
          )
        val result = store.load("compose-m3")

        assertTrue(result is ServeCatalogStore.Result.Ok)
        // The builder got a materialized dir with the font at its recorded classpath path.
        val dir = capturedDir
        assertTrue(dir != null && dir.isDirectory, "expected a materialized external-resources dir")
        val materializedFont = File(dir, "fonts/Roboto-Regular.ttf")
        assertTrue(materializedFont.isFile, "font materialized at its classpath path")
        assertEquals(font.toList(), materializedFont.readBytes().toList())
        // It was cached content-addressed in the shared blob pool.
        assertTrue(blobFile(root, sha).isFile)
      }

      test("a liveBundle whose externalized font fails to fetch skips the live bundle") {
        // Fail-closed: a declared external resource that can't be fetched must NOT stand up a live
        // daemon (it would render with the font missing) — the store falls through to the static
        // host.
        val sha = "a".repeat(64)
        val bundleBytes =
          polyglotBundle(
            manifest =
              """
          {"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a",
           "classpath":[{"kind":"module","path":"classes/app.jar"}],
           "modulePath":":m","producedBy":"test",
           "externalResources":[{"path":"fonts/x.ttf","sha256":"$sha","size":10}]}
          """
                .trimIndent(),
          )
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> bundleBytes
            // bundle/res/<sha> intentionally 404s
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        var builderCalled = false
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, _, _, _, _ ->
              builderCalled = true
              true
            },
          )
        val result = store.load("compose-m3")

        assertTrue(result is ServeCatalogStore.Result.Ok)
        // The builder was never reached (fail-closed), and the static baked host serves instead.
        assertFalse(
          builderCalled,
          "live builder must not run when a declared font can't be fetched",
        )
        assertTrue(registered["compose-m3"] != null, "static host registered as the fallback")
        // The baked host explains that a declared live bundle was the intent but couldn't be
        // brought up
        // — a distinct reason from "no live bundle published", so the banner/API don't mislead.
        assertEquals(
          listOf(ServeDegradation.LIVEBUNDLE_UNAVAILABLE),
          registered.getValue("compose-m3").degradations.map { it.code },
        )
      }

      test(
        "a liveBundle builder failure reports daemon startup failure when re-render is enabled",
      ) {
        val bundleBytes =
          polyglotBundle(
            manifest =
              """
              {"schemaVersion":8,"backend":"desktop","previewIds":["FilledButton_Dark"],
               "coverPreviewId":"FilledButton_Dark",
               "classpath":[{"kind":"module","path":"classes/app.jar"}],
               "modulePath":":m","producedBy":"test"}
              """
                .trimIndent(),
          )
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            serverSideRenderEnabled = true,
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
                url.endsWith("bundle/compose-m3-bundle.png") -> bundleBytes
                url.endsWith(".png") -> png()
                else -> null
              }
            },
            buildTrustedBundle = { _, _, _, _, _, _, _ -> false },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val detail = registered.getValue("compose-m3").degradations.single().detail
        assertTrue(detail.contains("live bundle daemon could not be started"), detail)
        assertTrue(!detail.contains("re-render is not enabled"), detail)
      }

      test("a recorded launch reason is carried into the daemon-startup degradation") {
        // A failed live lane carries the launch's own explanation into the degradation (and
        // /status.json) rather than one generic sentence.
        val bundleBytes =
          polyglotBundle(
            manifest =
              """
              {"schemaVersion":8,"backend":"desktop","previewIds":["FilledButton_Dark"],
               "coverPreviewId":"FilledButton_Dark",
               "classpath":[{"kind":"module","path":"classes/app.jar"}],
               "modulePath":":m","producedBy":"test"}
              """
                .trimIndent(),
          )
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            serverSideRenderEnabled = true,
            liveLaneFailure = { system ->
              if (system == "compose-m3") "catalog compose-m3: no daemon jars found (looked in X)"
              else null
            },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
                url.endsWith("bundle/compose-m3-bundle.png") -> bundleBytes
                url.endsWith(".png") -> png()
                else -> null
              }
            },
            buildTrustedBundle = { _, _, _, _, _, _, _ -> false },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val detail = registered.getValue("compose-m3").degradations.single().detail
        // The generic half stays FIRST and unchanged — existing consumers match on it.
        assertTrue(detail.contains("live bundle daemon could not be started"), detail)
        assertTrue(detail.contains("no daemon jars found"), detail)
      }

      test("a same-size but corrupt cache entry is re-fetched, not trusted") {
        // The cache key is a sha256, so a pre-existing cache file with the right size but wrong
        // bytes
        // (a partial write / disk fault) must be re-fetched and repaired — not silently
        // materialized.
        val font = ByteArray(2048) { (it % 131).toByte() }
        val sha = shaHex(font)
        val bundleBytes =
          polyglotBundle(
            manifest =
              """
          {"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a",
           "classpath":[{"kind":"module","path":"classes/app.jar"}],
           "modulePath":":m","producedBy":"test",
           "externalResources":[{"path":"fonts/Roboto-Regular.ttf","sha256":"$sha","size":2048}]}
          """
                .trimIndent(),
          )
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        var resFetches = 0
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> bundleBytes
            url.endsWith("bundle/res/$sha") -> {
              resFetches++
              font
            }
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val root = tempRoot()
        // Pre-seed the shared blob pool with a same-size but WRONG-content entry.
        val cacheFile =
          blobFile(root, sha).apply {
            parentFile.mkdirs()
            writeBytes(ByteArray(2048) { 0 })
          }
        var capturedDir: File? = null
        val store =
          ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundle = { _, _, externalResourcesDir, _, _, _, _ ->
              capturedDir = externalResourcesDir
              true
            },
          )
        store.load("compose-m3")

        // The corrupt entry was refetched (not trusted by size alone) and the cache repaired.
        assertEquals(1, resFetches)
        assertEquals(font.toList(), cacheFile.readBytes().toList())
        // The materialized font on the classpath is the correct bytes.
        val materializedFont = File(capturedDir!!, "fonts/Roboto-Regular.ttf")
        assertEquals(font.toList(), materializedFont.readBytes().toList())
      }

      /** Build a minimal desktop-bundle polyglot (PNG cover + zip) with the given bundle.json. */
      // The blob pool: what a reload and a restart no longer re-download.
      /** A one-entry commit feed, so a load resolves a delivery commit and pins its reads to it. */
      // The asset cache: small commit-pinned reads answered from the pool.
      test("a pinned load reads its manifests from the pool on the next load") {
        // Every asset is read through the resolved delivery commit, so its bytes are immutable and
        // a
        // second load of the same revision needn't refetch. A moved branch names a new commit, so
        // its
        // URLs miss.
        val reads = java.util.concurrent.atomic.AtomicLong()
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Button/Filled","images":[
              {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url ==
              ServeCatalogRevision.commitsFeedUrl(
                "yschimke/compose-ai-tools",
                "design-artifacts/compose-m3",
              ) -> feed(COMMIT).encodeToByteArray()
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> {
              reads.incrementAndGet()
              json.toByteArray()
            }
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranch },
            fetch = fetch,
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertEquals(1, reads.get())
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(1, reads.get(), "the same revision's manifest must not be re-fetched")
        // Not an exact count (a load also samples a baked image, also cached); the point is the
        // pool
        // answered.
        assertTrue(assertNotNull(store.branchFetchStats.snapshot()).cached > 0)
      }

      test("a pinned miss is not asked again on the next load, an un-pinned one is") {
        // A catalog declares far more than it publishes, so negative answers are cached too;
        // otherwise
        // every reload re-asks thousands of "no" questions. `history.json` stands in for those.
        fun run(serveFeed: Boolean): Long {
          val misses = java.util.concurrent.atomic.AtomicLong()
          val json =
            """
            {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
              {"componentId":"Button/Filled","images":[
                {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}]}
            """
              .trimIndent()
          val pool = CatalogBlobPool(tempRoot())
          val fetch: (String) -> ByteArray? = { url ->
            when {
              serveFeed &&
                url ==
                  ServeCatalogRevision.commitsFeedUrl(
                    "yschimke/compose-ai-tools",
                    "design-artifacts/compose-m3",
                  ) -> feed(COMMIT).encodeToByteArray()
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
              url.endsWith(".png") -> png()
              url.endsWith("/${PreviewHistoryManifest.FILE_NAME}") -> {
                misses.incrementAndGet()
                null
              }
              else -> null
            }
          }
          // Two stores over one pool: the second is a restarted process on the same volume.
          repeat(2) {
            val store =
              ServeCatalogStore(
                root = tempRoot(),
                register = { n, h -> registered[n] = h },
                trust = { trustedBranch },
                fetch = fetch,
                blobs = pool,
              )
            assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
          }
          return misses.get()
        }

        assertEquals(1, run(serveFeed = true), "a pinned miss must be remembered across a restart")
        // Un-pinned addresses a moving branch ref: a file missing there now may be published next.
        assertEquals(2, run(serveFeed = false), "an un-pinned miss must be asked every time")
      }

      test("an un-pinned load reads its manifests from the branch every time") {
        // No feed ⇒ no delivery commit ⇒ the base is the branch ref, which is a moving target.
        // Caching
        // under it would answer a regenerated branch with last week's bytes.
        val reads = java.util.concurrent.atomic.AtomicLong()
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Button/Filled","images":[
              {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> {
              reads.incrementAndGet()
              json.toByteArray()
            }
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranch },
            fetch = fetch,
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(2, reads.get())
        assertNull(store.branchFetchStats.snapshot()?.cached?.takeIf { it > 0 })
      }

      test("a missing asset is not remembered as missing") {
        // Only Ok is stored: a NotFound is per-revision (callers cache it), and a throttle is about
        // now.
        val pool = CatalogBlobPool(tempRoot())
        val url = "https://raw.githubusercontent.com/o/r/$COMMIT/images/late.png"
        assertFalse(pool.holds(url))
        // Nothing was written for a failed read, so the next attempt is free to succeed.
        pool.write(url, "arrived later".toByteArray())
        assertContentEquals("arrived later".toByteArray(), assertNotNull(pool.read(url)))
      }

      test("a pinned load caches the liveBundle so a reload does not download it again") {
        // `load` deletes the per-system directory before swapping, so without the pool every
        // regeneration re-pulled the ~100 MB bundle; a commit-pinned URL is immutable, so the
        // second
        // load reads the pooled copy.
        val reads = java.util.concurrent.atomic.AtomicLong()
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranch },
            fetch = liveBundleBranch(COMMIT, reads),
            buildTrustedBundle = { _, _, _, _, _, _, _ -> true },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertEquals(1, reads.get())
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(1, reads.get(), "a reload must read the pooled bundle, not the branch")
      }

      test("a pool shared with a fresh store carries the liveBundle across a restart") {
        // The restart half: a rolled container is a new process over the same volume. Two stores
        // with
        // separate roots and one durable pool is exactly that arrangement.
        val pool = CatalogBlobPool(tempRoot())
        val reads = java.util.concurrent.atomic.AtomicLong()
        fun store() =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranch },
            fetch = liveBundleBranch(COMMIT, reads),
            buildTrustedBundle = { _, _, _, _, _, _, _ -> true },
            blobs = pool,
          )

        assertTrue(store().load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertEquals(1, reads.get())
        assertTrue(store().load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(1, reads.get(), "a restarted server must read the pooled bundle")
        assertTrue(pool.snapshot().hits >= 1)
      }

      test("an un-pinned load caches nothing") {
        // Without a resolved commit the base is the moving branch ref, so nothing is cached under
        // it.
        val pool = CatalogBlobPool(tempRoot())
        val reads = java.util.concurrent.atomic.AtomicLong()
        fun store() =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranch },
            fetch = liveBundleBranch(COMMIT, reads, serveFeed = false),
            buildTrustedBundle = { _, _, _, _, _, _, _ -> true },
            blobs = pool,
          )

        assertTrue(store().load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(store().load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(2, reads.get(), "each un-pinned load must re-read the branch")
        assertEquals(0, pool.snapshot().blobs, "nothing addressed by a branch ref may be pooled")
      }

      /**
       * A record beside `catalog.json` is invisible to the UI builder unless staged; staging it
       * lets a served catalog become a component pack.
       */
      test("catalog stages the declared component record") {
        val requested = CopyOnWriteArrayList<String>()
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","componentsFile":"components.json",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          requested += url
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
            url.endsWith("/components.json") -> componentRecord.encodeToByteArray()
            url.endsWith("/images/button.png") -> png()
            else -> null
          }
        }
        val store = store(TrustStore.EMPTY, fetch = fetch)

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertTrue(requested.any { it.endsWith("/components.json") }, "the record is fetched")
        val staged =
          assertNotNull(store.componentRecord("compose-m3"), "the record reached the generation")
        assertEquals(componentRecord, staged.readText())
        assertEquals(File(store.liveDir("compose-m3")!!, "components.json"), staged)
      }

      test("catalog stages and activates its verified renderer runtime") {
        val runtimeId = "compose-m3-p2-revision"
        val renderer = "export const generation = 'current'".encodeToByteArray()
        val runtime = runtimeArchive(runtimeId, renderer)
        val catalog = runtimeCatalog(runtimeId, runtimeIntegrity(renderer))
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder/runtime.zip") -> runtime
              url.endsWith("/images/button.png") -> png()
              else -> null
            }
          }

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val asset = assertNotNull(store.uiBuilderRuntimeAsset(runtimeId, listOf("renderer.mjs")))
        assertContentEquals(renderer, asset.bytes)
        assertTrue(
          File(
              store.liveDir("compose-m3"),
              "${ServeCatalogStore.UI_BUILDER_RUNTIME_DIR}/$runtimeId/renderer.mjs",
            )
            .isFile,
        )
      }

      test("invalid catalog runtime leaves the previous generation active") {
        val runtimeId = "compose-m3-p2-revision"
        val renderer = "export const generation = 'retained'".encodeToByteArray()
        val runtime = runtimeArchive(runtimeId, renderer)
        var catalog = runtimeCatalog(runtimeId, runtimeIntegrity(renderer))
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder/runtime.zip") -> runtime
              url.endsWith("/images/button.png") -> png()
              else -> null
            }
          }
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val liveBefore = store.liveDir("compose-m3")

        catalog = runtimeCatalog(runtimeId, "b".repeat(64))
        val failed = store.load("compose-m3")

        assertTrue(failed is ServeCatalogStore.Result.Failed)
        assertEquals(liveBefore, store.liveDir("compose-m3"))
        assertContentEquals(
          renderer,
          assertNotNull(store.uiBuilderRuntimeAsset(runtimeId, listOf("renderer.mjs"))).bytes,
        )
      }

      test("outgoing runtime remains readable for the generation grace period") {
        var runtimeId = "compose-m3-p2-first"
        var renderer = "export const generation = 'first'".encodeToByteArray()
        var runtime = runtimeArchive(runtimeId, renderer)
        var catalog = runtimeCatalog(runtimeId, runtimeIntegrity(renderer))
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder/runtime.zip") -> runtime
              url.endsWith("/images/button.png") -> png()
              else -> null
            }
          }
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        val outgoingId = runtimeId
        val outgoingRenderer = renderer

        runtimeId = "compose-m3-p2-second"
        renderer = "export const generation = 'second'".encodeToByteArray()
        runtime = runtimeArchive(runtimeId, renderer)
        catalog = runtimeCatalog(runtimeId, runtimeIntegrity(renderer))
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertContentEquals(
          outgoingRenderer,
          assertNotNull(store.uiBuilderRuntimeAsset(outgoingId, listOf("renderer.mjs"))).bytes,
        )
        assertContentEquals(
          renderer,
          assertNotNull(store.uiBuilderRuntimeAsset(runtimeId, listOf("renderer.mjs"))).bytes,
        )
      }

      test("historical runtime resolves from its persisted immutable descriptor after restart") {
        val root = tempRoot()
        val commit = "1".repeat(40)
        val runtimeId = "compose-m3-p2-historical"
        val renderer = "export const generation = 'historical'".encodeToByteArray()
        val runtime = runtimeArchive(runtimeId, renderer)
        val catalog = runtimeCatalog(runtimeId, runtimeIntegrity(renderer))
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url ==
              ServeCatalogRevision.commitsFeedUrl(
                "yschimke/compose-ai-tools",
                "design-artifacts/compose-m3",
              ) -> feed(commit).encodeToByteArray()
            url.endsWith("/$commit/${ServeCatalogStore.CATALOG_FILE}") ->
              catalog.encodeToByteArray()
            url.endsWith("/$commit/ui-builder/runtime.zip") -> runtime
            url.endsWith("/$commit/images/button.png") -> png()
            else -> null
          }
        }
        val publishingStore = store(TrustStore.EMPTY, root = root, fetch = fetch)
        assertTrue(publishingStore.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(File(root, ServeCatalogStore.UI_BUILDER_RUNTIME_DESCRIPTOR_DIR).isDirectory)

        // A new store has no generation roots at all. Its only route back to these bytes is the
        // persisted descriptor and the immutable commit URL it names.
        val restartedStore = store(TrustStore.EMPTY, root = root, fetch = fetch)
        assertContentEquals(
          renderer,
          assertNotNull(restartedStore.uiBuilderRuntimeAsset(runtimeId, listOf("renderer.mjs")))
            .bytes,
        )
      }

      test(
        "historical runtime descriptor is recovered from delivery history after stateless restart",
      ) {
        val currentCommit = "2".repeat(40)
        val historicalCommit = "1".repeat(40)
        val currentId = "compose-m3-p2-current"
        val historicalId = "compose-m3-p2-historical"
        val currentRenderer = "export const generation = 'current'".encodeToByteArray()
        val historicalRenderer = "export const generation = 'historical'".encodeToByteArray()
        val currentRuntime = runtimeArchive(currentId, currentRenderer)
        val historicalRuntime = runtimeArchive(historicalId, historicalRenderer)
        val revisions =
          """
      <feed>
        <entry><id>tag:github.com,2008:Grit::Commit/$currentCommit</id><updated>2026-09-21T09:00:00Z</updated></entry>
        <entry><id>tag:github.com,2008:Grit::Commit/$historicalCommit</id><updated>2026-09-20T09:00:00Z</updated></entry>
      </feed>
      """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url ==
              ServeCatalogRevision.commitsFeedUrl(
                "yschimke/compose-ai-tools",
                "design-artifacts/compose-m3",
              ) -> revisions.encodeToByteArray()
            url.endsWith("/$currentCommit/${ServeCatalogStore.CATALOG_FILE}") ->
              runtimeCatalog(currentId, runtimeIntegrity(currentRenderer)).encodeToByteArray()
            url.endsWith("/$historicalCommit/${ServeCatalogStore.CATALOG_FILE}") ->
              runtimeCatalog(historicalId, runtimeIntegrity(historicalRenderer)).encodeToByteArray()
            url.endsWith("/$currentCommit/ui-builder/runtime.zip") -> currentRuntime
            url.endsWith("/$historicalCommit/ui-builder/runtime.zip") -> historicalRuntime
            url.endsWith("/images/button.png") -> png()
            else -> null
          }
        }
        val restartedStore = store(TrustStore.EMPTY, root = tempRoot(), fetch = fetch)
        assertTrue(restartedStore.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertContentEquals(
          historicalRenderer,
          assertNotNull(restartedStore.uiBuilderRuntimeAsset(historicalId, listOf("renderer.mjs")))
            .bytes,
        )
      }

      test("historical runtime extraction leases stay bounded") {
        val root = tempRoot()
        val ids = (1..4).map { "compose-m3-p2-history-$it" }
        val commits = ids.indices.associateWith { index -> (index + 1).toString().repeat(40) }
        val renderers = ids.associateWith { id -> "export const id = '$id'".encodeToByteArray() }
        val archives = ids.associateWith { id -> runtimeArchive(id, renderers.getValue(id)) }
        var current = 0
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url ==
              ServeCatalogRevision.commitsFeedUrl(
                "yschimke/compose-ai-tools",
                "design-artifacts/compose-m3",
              ) -> feed(commits.getValue(current)).encodeToByteArray()
            url.endsWith("/${commits.getValue(current)}/${ServeCatalogStore.CATALOG_FILE}") -> {
              val id = ids[current]
              runtimeCatalog(id, runtimeIntegrity(renderers.getValue(id))).encodeToByteArray()
            }
            ids.indices.any { index ->
              url.endsWith("/${commits.getValue(index)}/ui-builder/runtime.zip")
            } -> {
              val index =
                ids.indices.single { candidate ->
                  url.endsWith("/${commits.getValue(candidate)}/ui-builder/runtime.zip")
                }
              archives.getValue(ids[index])
            }
            url.endsWith("/images/button.png") -> png()
            else -> null
          }
        }
        val publishingStore = store(TrustStore.EMPTY, root = root, fetch = fetch)
        ids.indices.forEach { index ->
          current = index
          assertTrue(publishingStore.load("compose-m3") is ServeCatalogStore.Result.Ok)
        }

        val restartedStore = store(TrustStore.EMPTY, root = root, fetch = fetch)
        ids.forEach { id ->
          assertContentEquals(
            renderers.getValue(id),
            assertNotNull(restartedStore.uiBuilderRuntimeAsset(id, listOf("renderer.mjs"))).bytes,
          )
        }
        val leaseDirectories =
          File(root, ServeCatalogStore.UI_BUILDER_RUNTIME_LEASE_DIR)
            .listFiles()
            .orEmpty()
            .filter(File::isDirectory)
        assertEquals(3, leaseDirectories.size)
      }

      test("a runtime id collision across live catalogs serves neither implementation") {
        val runtimeId = "shared-p2-revision"
        val firstRenderer = "export const owner = 'first'".encodeToByteArray()
        val secondRenderer = "export const owner = 'second'".encodeToByteArray()
        val firstArchive = runtimeArchive(runtimeId, firstRenderer)
        val secondArchive = runtimeArchive(runtimeId, secondRenderer)
        val store =
          store(TrustStore.EMPTY) { url ->
            val second = "/design-artifacts/second/" in url
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") ->
                runtimeCatalog(
                    runtimeId,
                    runtimeIntegrity(if (second) secondRenderer else firstRenderer),
                  )
                  .encodeToByteArray()
              url.endsWith("/ui-builder/runtime.zip") -> if (second) secondArchive else firstArchive
              url.endsWith("/images/button.png") -> png()
              else -> null
            }
          }

        assertTrue(store.load("first") is ServeCatalogStore.Result.Ok)
        assertTrue(store.load("second") is ServeCatalogStore.Result.Ok)

        assertNull(store.uiBuilderRuntimeAsset(runtimeId, listOf("renderer.mjs")))
      }

      test(
        "a declared component record that is not one is left out, and the catalog still serves",
      ) {
        val catalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","componentsFile":"components.json",
           "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
          """
            .trimIndent()
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/components.json") -> "<html>not found</html>".encodeToByteArray()
              url.endsWith(".png") -> png()
              else -> null
            }
          }

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertNull(store.componentRecord("compose-m3"))
      }

      /**
       * The Gradle plugin packs the record into every bundle, so a live-bundle catalog carries it
       * even without the published file.
       */
      test("a trusted live bundle supplies the component record where the branch declares none") {
        val bundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a",""" +
                """"externalResources":[]}""",
            extra = mapOf("components.json" to componentRecord.encodeToByteArray()),
          )
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
          """
            .trimIndent()
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> bundle
            url.endsWith(".png") -> png()
            else -> null
          }
        }
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/compose-ai-tools", "design-artifacts/*")),
          )
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, _, _, _, _ -> false },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val lifted = assertNotNull(store.componentRecord("compose-m3"), "lifted out of the bundle")
        assertEquals(componentRecord, lifted.readText())
      }

      /**
       * The UI builder derives a pack at startup, before any load, so it fetches the record by the
       * load's route into a file the next sweep leaves alone.
       */
      test("a component record can be fetched ahead of any load, from the branch or the bundle") {
        val declared =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","componentsFile":"components.json",
           "components":[]}
          """
            .trimIndent()
        val fromBranch =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> declared.encodeToByteArray()
              url.endsWith("/components.json") -> componentRecord.encodeToByteArray()
              else -> null
            }
          }
        val fetched = assertNotNull(fromBranch.fetchComponentRecord("compose-m3"))
        assertEquals(componentRecord, fetched.readText())
        assertNull(fromBranch.liveDir("compose-m3"), "nothing was loaded")
        assertTrue(
          fetched.path.contains(ServeCatalogStore.COMPONENT_RECORD_CACHE_DIR),
          "kept outside the generation directories: ${fetched.path}",
        )

        val bundled =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"bundle.png"},"components":[]}
          """
            .trimIndent()
        val bundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a","externalResources":[]}""",
            extra = mapOf("components.json" to componentRecord.encodeToByteArray()),
          )
        val fromBundle =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> bundled.encodeToByteArray()
              url.endsWith("bundle/bundle.png") -> bundle
              else -> null
            }
          }
        assertEquals(
          componentRecord,
          assertNotNull(fromBundle.fetchComponentRecord("compose-m3")).readText(),
        )

        // A bundle packed before records existed, and a catalog with no bundle at all: null, not a
        // failure — the pack is simply not offered until the catalog republishes.
        val oldBundle =
          polyglotBundle(
            manifest =
              """{"schemaVersion":8,"backend":"desktop","previewIds":["a"],"coverPreviewId":"a","externalResources":[]}""",
          )
        val fromOldBundle =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> bundled.encodeToByteArray()
              url.endsWith("bundle/bundle.png") -> oldBundle
              else -> null
            }
          }
        assertNull(fromOldBundle.fetchComponentRecord("compose-m3"))
        val bare = """{"schema":"design-parity-catalog/v1","system":"compose-m3","components":[]}"""
        val fromNothing =
          store(TrustStore.EMPTY) { url ->
            if (url.endsWith("/${ServeCatalogStore.CATALOG_FILE}")) bare.encodeToByteArray()
            else null
          }
        assertNull(fromNothing.fetchComponentRecord("compose-m3"))
      }

      test("a published builder catalog carries its declared runtime pin") {
        val runtimeId = "compose-m3-p2-published"
        val catalog =
          """
      {"schema":"design-parity-catalog/v1","system":"compose-m3","uiBuilderFile":"ui-builder.json",
       "uiBuilderRuntime":{"path":"ui-builder/runtime.zip","runtimeId":"$runtimeId","protocolVersion":2,"integritySha256":"${"a".repeat(64)}"},"components":[]}
      """
            .trimIndent()
        val builder = """{"schema":"compose-ui-builder-catalog/v1","statusSemantics":{}}"""
        val store =
          store(TrustStore.EMPTY) { url ->
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder.json") -> builder.encodeToByteArray()
              else -> null
            }
          }

        val published = assertNotNull(store.fetchUiBuilderCatalog("compose-m3"))

        assertEquals(runtimeId, published.runtimeId)
        assertEquals(builder, published.file.readText())
      }

      test("a published builder catalog's templates are fetched only when asked for") {
        val catalog =
          """{"schema":"design-parity-catalog/v1","system":"wear-m3","uiBuilderFile":"ui-builder.json","components":[]}"""
        val builder =
          """
          {"schema":"compose-ui-builder-catalog/v1","statusSemantics":{"templates":[
            "ui-builder/designs/wear-screen.json","ui-builder/designs/gone.json","../escape.json"]}}
          """
            .trimIndent()
        val fetched = mutableListOf<String>()
        val store =
          store(TrustStore.EMPTY) { url ->
            fetched += url
            when {
              url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.encodeToByteArray()
              url.endsWith("/ui-builder.json") -> builder.encodeToByteArray()
              url.endsWith("/ui-builder/designs/wear-screen.json") ->
                "{\"seed\":1}".encodeToByteArray()
              else -> null
            }
          }

        // Not owned: nothing beyond the policy is read, so a host that has not flipped the
        // catalog-owned flag makes exactly the requests it always did.
        assertEquals(emptyMap(), assertNotNull(store.fetchUiBuilderCatalog("wear-m3")).templates)
        assertTrue(fetched.none { "/designs/" in it }, fetched.toString())

        // Owned: every declared path, in order, with null for one that will not fetch or leaves the
        // branch, so the reader can refuse the set by name.
        val owned = assertNotNull(store.fetchUiBuilderCatalog("wear-m3", templates = true))
        assertEquals(
          listOf(
            "ui-builder/designs/wear-screen.json",
            "ui-builder/designs/gone.json",
            "../escape.json",
          ),
          owned.templates.keys.toList(),
        )
        assertEquals("{\"seed\":1}", owned.templates["ui-builder/designs/wear-screen.json"])
        assertNull(owned.templates["ui-builder/designs/gone.json"])
        assertNull(owned.templates["../escape.json"])
        assertTrue(fetched.none { "escape" in it }, fetched.toString())
      }

      test("an untrusted branch still serves the catalog but unverified") {
        val result = store(TrustStore.EMPTY).load("compose-m3")
        assertEquals(ServeCatalogStore.Result.Ok("compose-m3", 2, "unverified"), result)
        assertTrue(registered.getValue("compose-m3").trust is BundleVerifier.Verdict.Unverified)
      }

      test("a per-system sourceRepo override fetches from that repo and attributes to it") {
        // Vectors keep fetching in the background after load() publishes; assert on a locked
        // snapshot.
        val urls = CopyOnWriteArrayList<String>()
        val trust =
          TrustStore(
            branches = listOf(TrustedBranch("yschimke/meshcore-mobile", "design-artifacts/*")),
          )
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trust },
            fetch = { url ->
              urls += url
              fetcher()(url)
            },
          )
        val result = store.load("meshcore-mobile", sourceRepo = "yschimke/meshcore-mobile")
        val fetchedUrls = synchronized(urls) { urls.toList() }

        // Every fetch went to the override repo's branch: assets from the raw host, history from
        // the
        // commit feed.
        assertTrue(
          fetchedUrls.all {
            it.startsWith(
              "https://raw.githubusercontent.com/yschimke/meshcore-mobile/design-artifacts/meshcore-mobile/",
            ) ||
              it ==
                ServeCatalogRevision.commitsFeedUrl(
                  "yschimke/meshcore-mobile",
                  "design-artifacts/meshcore-mobile",
                )
          },
          "fetched from the override repo: $fetchedUrls",
        )
        assertTrue(
          result is ServeCatalogStore.Result.Ok &&
            result.trust == "branch:yschimke/meshcore-mobile@design-artifacts/meshcore-mobile",
          "attributed to the override repo's branch: $result",
        )
      }

      test("a missing catalog reports a failure") {
        val result = store(TrustStore.EMPTY, fetch = { null }).load("compose-m3")
        assertTrue(result is ServeCatalogStore.Result.Failed)
        assertTrue(registered.isEmpty())
      }

      test("a complete catalog webRender fetches the wasm app and registers its dir") {
        val catalog = wasmCatalog("\"index.html\",\"composeApp.wasm\",\"skiko.wasm\"")
        store(TrustStore.EMPTY, fetch = wasmFetcher(catalog)).load("compose-m3")

        val wasmDir = registeredWasm.getValue("compose-m3")
        assertTrue(File(wasmDir, "index.html").isFile, "index.html landed")
        assertTrue(File(wasmDir, "composeApp.wasm").isFile && File(wasmDir, "skiko.wasm").isFile)
        // The in-browser Wasm tier is a live lane, so this session isn't baked-only.
        assertTrue(
          registered.getValue("compose-m3").degradations.isEmpty(),
          "a Wasm-backed session must not be flagged snapshot-only",
        )
      }

      test("a refresh that drops the wasm app withdraws its registration") {
        // Generation directories outlive their host by one refresh, so the Wasm registration must
        // move
        // with the generation, or the toggle serves the old code and later 404s.
        val withWasm = wasmCatalog("\"index.html\",\"composeApp.wasm\",\"skiko.wasm\"")
        val withoutWasm =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Button/Filled","images":[
              {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}]}
          """
            .trimIndent()
        var catalog = withWasm
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = { url ->
              when {
                url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
                url.endsWith(".png") -> png()
                url.contains("/web/wasm/") -> "x".toByteArray()
                else -> null
              }
            },
            registerWasm = { s, d ->
              if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
            },
          )

        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(registeredWasm.containsKey("compose-m3"), "the first generation carries an app")

        catalog = withoutWasm
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertTrue(
          registeredWasm.isEmpty(),
          "a generation with no app must not leave the previous one's registered",
        )
        assertEquals(
          listOf(ServeDegradation.CATALOG_BAKED_ONLY),
          registered.getValue("compose-m3").degradations.map { it.code },
        )
      }

      test("a webRender with a failed required-file fetch registers nothing (fail closed)") {
        val catalog = wasmCatalog("\"index.html\",\"composeApp.wasm\",\"skiko.wasm\"")
        // composeApp.wasm 404s → the app is incomplete → don't advertise a tier whose iframe would
        // 404.
        store(TrustStore.EMPTY, fetch = wasmFetcher(catalog, missing = setOf("composeApp.wasm")))
          .load("compose-m3")
        assertTrue(registeredWasm.isEmpty(), "incomplete app must not register")
        // With no live lane registered, the session is baked-only; the flag tracks registration,
        // not
        // the `webRender` declaration.
        assertEquals(
          listOf(ServeDegradation.CATALOG_BAKED_ONLY),
          registered.getValue("compose-m3").degradations.map { it.code },
        )
      }

      test("a webRender with a traversal entry fails closed and writes nothing outside the dir") {
        val catalog = wasmCatalog("\"index.html\",\"composeApp.wasm\",\"../../escape.html\"")
        val root = tempRoot()
        ServeCatalogStore(
            root = root,
            register = { n, h -> registered[n] = h },
            trust = { TrustStore.EMPTY },
            fetch = wasmFetcher(catalog),
            registerWasm = { s, d ->
              if (d == null) registeredWasm.remove(s) else registeredWasm[s] = d
            },
          )
          .load("compose-m3")
        assertTrue(registeredWasm.isEmpty(), "malformed manifest must not register")
        assertTrue(
          root.walkTopDown().none { it.name == "escape.html" },
          "traversal write rejected anywhere under the catalog root",
        )
      }

      test("no webRender means no wasm dir is registered") {
        store(TrustStore.EMPTY).load("compose-m3")
        assertTrue(registeredWasm.isEmpty())
      }

      test("a trusted catalog with a source builds a live session and skips the static host") {
        val result =
          storeWithBuilder(trustBranches, catalogWithSource, builderResult = true)
            .load("compose-m3")
        assertEquals(1, buildCalls.size, "builder invoked for a trusted catalog with a source")
        assertEquals(":samples:design-catalog-m3", buildCalls.single().second.module)
        assertEquals("main", buildCalls.single().second.ref)
        assertTrue(registered.isEmpty(), "static host skipped once the live session takes over")
        assertTrue(
          result is ServeCatalogStore.Result.Ok && result.trust.endsWith("(live)"),
          "result marked live",
        )
      }

      test("an untrusted catalog with a source never reaches the builder (no RCE on spoof)") {
        storeWithBuilder(TrustStore.EMPTY, catalogWithSource, builderResult = true)
          .load("compose-m3")
        assertTrue(buildCalls.isEmpty(), "an unverified catalog must never trigger a build")
        assertTrue(registered.getValue("compose-m3").trust is BundleVerifier.Verdict.Unverified)
      }

      test("a trusted catalog with no source serves the static host") {
        storeWithBuilder(trustBranches, catalogJson, builderResult = true).load("compose-m3")
        assertTrue(buildCalls.isEmpty(), "no source means no build")
        assertTrue(registered.containsKey("compose-m3"))
      }

      test("when the builder declines (ref not allowed) the catalog falls back to baked PNGs") {
        storeWithBuilder(trustBranches, catalogWithSource, builderResult = false).load("compose-m3")
        assertEquals(1, buildCalls.size, "builder consulted")
        assertTrue(
          registered.containsKey("compose-m3"),
          "fall back to the static host when the build is refused",
        )
      }

      test(
        "a deferred record is aliased and registered as a live-only preview under the live lane",
      ) {
        // A deferred entry ships no PNG, so the live builder's baked host lists it, aliases it to
        // its
        // daemon twin and marks it live-only.
        var alias: Map<String, String> = emptyMap()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(),
            buildTrustedBundle = { _, _, _, a, bakedFallback, _, _ ->
              alias = a
              fronted = bakedFallback()
              true
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val deferredId = "button-filled__ideal__default__light"
        // The route id is derived from the path the sticker WOULD have had, so it is exactly the id
        // a
        // baked light variant would have been published under — deferring an entry never moves its
        // URL.
        assertEquals(
          mapOf(
            "button-filled__ideal__default__dark" to "FilledButton_Dark",
            deferredId to "FilledButton_Light",
          ),
          alias,
        )
        val host = fronted as ServeBundleHost
        assertEquals(setOf(deferredId), host.liveOnlyPreviewIds)
        assertEquals(
          setOf("button-filled__ideal__default__dark", deferredId),
          host.previews.map { it.id }.toSet(),
        )
        // It carries the same variant metadata a baked preview would, so it lands in the right tab
        // and
        // group and folds onto the component's card instead of floating loose.
        val preview = host.previews.single { it.id == deferredId }
        assertEquals("light", preview.theme)
        assertEquals("default", preview.state)
        assertEquals("Components" to "Buttons", preview.section to preview.group)
        // …and no baked PNG was invented for it.
        assertEquals(RenderOutcome.NotFound, host.render(deferredId, PreviewOverrides()))
      }

      test("a deferred record's second-tier flag reaches the browse surface") {
        // A live-only second-tier cell has only its deferred record, so the flag must be read from
        // there or it stays in the variant tree.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Progress/Segmented","section":"Components","group":"Progress",
             "images":[
               {"path":"images/progress-segmented/ideal__default.png","state":"default","previewId":"Segmented"}]}],
           "deferred":[
             {"componentId":"Progress/Segmented","section":"Components","group":"Progress","reason":"variant",
              "path":"images/progress-segmented/ideal__segments-13.png","state":"segments-13",
              "preview":"SegmentedProgress","previewId":"Segmented_VARIANT_segments-13",
              "secondary":true},
             {"componentId":"Progress/Segmented","section":"Components","group":"Progress","reason":"variant",
              "path":"images/progress-segmented/ideal__disabled.png","state":"disabled",
              "preview":"SegmentedProgress","previewId":"Segmented_VARIANT_disabled"}]}
          """
            .trimIndent()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, _, bakedFallback, _, _ ->
              fronted = bakedFallback()
              true
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val host = fronted as ServeBundleHost
        val tiered = host.previews.single { it.state == "segments-13" }
        assertTrue(
          tiered.secondary,
          "the deferred record's tier survives into the variant metadata",
        )
        // It is listed differently, not served differently: everything else a deferred cell carries
        // is
        // untouched, and an ordinary deferred cell beside it is not silently promoted.
        assertEquals("Components" to "Progress", tiered.section to tiered.group)
        assertFalse(host.previews.single { it.state == "disabled" }.secondary)
      }

      test("a wholly deferred component's pairing reaches the server's parallel lookup") {
        // A wholly deferred component's `parallel` lives only on its deferred record, so it must be
        // read from there.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "compareWith":{"system":"wear-m3-catalog"},
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","section":"Components","group":"Buttons",
             "parallel":"Button/Filled",
             "images":[
               {"path":"images/button-filled/ideal__default__dark.png","state":"default","theme":"dark","previewId":"FilledButton_Dark"}]}],
           "deferred":[
             {"componentId":"Button/Filled","section":"Components","group":"Buttons","reason":"mode",
              "path":"images/button-filled/ideal__default__light.png","state":"default","theme":"light",
              "preview":"FilledButton","previewId":"FilledButton_Light",
              "previewIds":["FilledButton_Light","FilledButton_Dark"]},
             {"componentId":"Progress/Circular","section":"Components","group":"Progress",
              "reason":"entry","parallel":"Progress/Circular",
              "path":"images/progress-circular/ideal__default__light.png","state":"default","theme":"light",
              "preview":"CircularProgress","previewId":"CircularProgress_Light",
              "previewIds":["CircularProgress_Light"]}]}
          """
            .trimIndent()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, _, bakedFallback, _, _ ->
              fronted = bakedFallback()
              true
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val host = fronted as ServeBundleHost
        assertEquals("wear-m3-catalog", host.compareWithSystem)
        assertEquals(
          mapOf("Button/Filled" to "Button/Filled", "Progress/Circular" to "Progress/Circular"),
          host.parallelByComponentId,
          "the wholly deferred component's pairing is read off its deferred record",
        )
      }

      test("related links are read off both the component and the deferred record") {
        // `related` is a list (any number of catalogs about this one), unlike the single
        // `parallel`,
        // and read from the same two lists for the same reason.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"wear-m3-catalog",
           "compareWith":{"system":"remote-m3"},
           "liveBundle":{"path":"bundle/","file":"wear-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","section":"Components","group":"Buttons",
             "related":[{"system":"wear-m3-samples","componentId":"Button/ButtonSample","label":"Sample"},
                        {"system":"wear-m3-samples","componentId":"Button/ButtonSample"},
                        {"system":"wear-m3-catalog"},
                        {"system":"   "}],
             "images":[
               {"path":"images/button-filled/ideal__default__dark.png","state":"default","theme":"dark","previewId":"FilledButton_Dark"}]}],
           "deferred":[
             {"componentId":"Progress/Circular","section":"Components","group":"Progress","reason":"entry",
              "related":[{"system":"wear-m3-samples"}],
              "path":"images/progress-circular/ideal__default__light.png","state":"default","theme":"light",
              "preview":"CircularProgress","previewId":"CircularProgress_Light",
              "previewIds":["CircularProgress_Light"]}]}
          """
            .trimIndent()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, _, bakedFallback, _, _ ->
              fronted = bakedFallback()
              true
            },
          )
        assertTrue(store.load("wear-m3-catalog") is ServeCatalogStore.Result.Ok)

        val host = fronted as ServeBundleHost
        // `compareWith` is untouched by any of this — the two lanes coexist, which is the whole
        // point.
        assertEquals("remote-m3", host.compareWithSystem)

        assertEquals(
          listOf(ServeRelatedCatalogs.Declared("wear-m3-samples", "Button/ButtonSample", "Sample")),
          host.relatedByComponentId["Button/Filled"],
          "the duplicate, the self-link and the blank system are all dropped at load",
        )
        assertEquals(
          listOf(ServeRelatedCatalogs.Declared("wear-m3-samples")),
          host.relatedByComponentId["Progress/Circular"],
          "a wholly deferred component's links are read off its deferred record",
        )
      }

      test("a component's own pairing outranks one inherited by its deferred variant record") {
        // A component in `components[]` states its own pairing; a deferred variant record sharing
        // its
        // id only inherits. Components win.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "compareWith":{"system":"wear-m3-catalog"},
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","section":"Components","group":"Buttons",
             "parallel":"Button/Authored",
             "images":[
               {"path":"images/button-filled/ideal__default__dark.png","state":"default","theme":"dark","previewId":"FilledButton_Dark"}]}],
           "deferred":[
             {"componentId":"Button/Filled","section":"Components","group":"Buttons","reason":"mode",
              "parallel":"Button/Inherited",
              "path":"images/button-filled/ideal__default__light.png","state":"default","theme":"light",
              "preview":"FilledButton","previewId":"FilledButton_Light",
              "previewIds":["FilledButton_Light","FilledButton_Dark"]}]}
          """
            .trimIndent()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, _, bakedFallback, _, _ ->
              fronted = bakedFallback()
              true
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(
          mapOf("Button/Filled" to "Button/Authored"),
          (fronted as ServeBundleHost).parallelByComponentId,
        )
      }

      test("a baked-only session hides the deferred previews and records why") {
        // With no live lane, deferred previews are omitted (they'd 404), and the session says why.
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(),
            // The builder declines (e.g. --allow-render-trusted off), so the baked host is
            // terminal.
            buildTrustedBundle = { _, _, _, _, _, _, _ -> false },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        val host = registered.getValue("compose-m3")
        assertEquals(listOf("button-filled__ideal__default__dark"), host.previews.map { it.id })
        assertTrue(host.liveOnlyPreviewIds.isEmpty())
        assertTrue(
          ServeDegradation.DEFERRED_NOT_SERVED in host.degradations.map { it.code },
          "the hidden live-only previews are explained: ${host.degradations}",
        )
      }

      test("deferred records with no route or no daemon twin are skipped") {
        // Three unusable records (no `path`, a traversing path, no daemon preview); none reaches
        // the
        // alias or host.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}],
           "deferred":[
             {"componentId":"A","preview":"A","previewId":"A_Light"},
             {"componentId":"B","preview":"B","path":"images/../../etc/passwd.png","previewId":"B_Light"},
             {"componentId":"C","preview":"C","path":"images/c/ideal__default__light.png",
              "previewIds":["C_Light","C_Dark"]}]}
          """
            .trimIndent()
        var alias: Map<String, String> = emptyMap()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, a, bakedFallback, _, _ ->
              alias = a
              fronted = bakedFallback()
              true
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)

        assertEquals(mapOf("button-filled__ideal__default__dark" to "FilledButton_Dark"), alias)
        assertTrue((fronted as ServeBundleHost).liveOnlyPreviewIds.isEmpty())
      }

      test("an ambiguity-free single previewId is enough for an older catalog's deferred record") {
        // Older exports recorded only the function's id list: one id is unambiguous and serves;
        // more is
        // skipped.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[{"componentId":"Button/Filled","images":[
             {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}],
           "deferred":[
             {"componentId":"Chip","preview":"Chip","path":"images/chip/ideal__default.png",
              "previewIds":["Chip_Only"]}]}
          """
            .trimIndent()
        var alias: Map<String, String> = emptyMap()
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, a, _, _, _ ->
              alias = a
              true
            },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Ok)
        assertEquals("Chip_Only", alias["chip__ideal__default"])
      }

      test("a wholly-deferred catalog loads through its live lane") {
        // An all-deferred catalog has no baked images; the empty-images guard (meant for image
        // outages)
        // must not reject it.
        val json =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3",
           "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
           "components":[],
           "deferred":[
             {"componentId":"Button/Filled","reason":"entry","theme":"light",
              "path":"images/button-filled/ideal__default__light.png",
              "preview":"FilledButton","previewId":"FilledButton_Light"}]}
          """
            .trimIndent()
        var fronted: ServeHost? = null
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = deferredFetcher(json),
            buildTrustedBundle = { _, _, _, _, bakedFallback, _, _ ->
              fronted = bakedFallback()
              true
            },
          )
        val result = store.load("compose-m3")

        assertEquals(
          ServeCatalogStore.Result.Ok(
            "compose-m3",
            1,
            "branch:yschimke/compose-ai-tools@design-artifacts/compose-m3 (live bundle)",
          ),
          result,
        )
        val host = fronted as ServeBundleHost
        assertEquals(listOf("button-filled__ideal__default__light"), host.previews.map { it.id })
        assertEquals(host.previews.map { it.id }.toSet(), host.liveOnlyPreviewIds)
        // The variant metadata still round-trips even though no PNG was written (the staged
        // previews
        // dir has to be created for the manifest alone).
        assertEquals("light", host.previews.single().theme)
      }

      test("an image outage is still a failure even when the catalog defers coverage") {
        // The mirror: this catalog declares a baked image, so zero fetched is an outage and must
        // not
        // replace the healthy catalog.
        val fetch: (String) -> ByteArray? = { url ->
          when {
            url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> deferredJson.toByteArray()
            url.endsWith("bundle/compose-m3-bundle.png") -> byteArrayOf(1, 2, 3)
            else -> null // every image 404s
          }
        }
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { n, h -> registered[n] = h },
            trust = { trustedBranches },
            fetch = fetch,
            buildTrustedBundle = { _, _, _, _, _, _, _ -> true },
          )
        assertTrue(store.load("compose-m3") is ServeCatalogStore.Result.Failed)
      }
    }
}

private fun tempRoot(): File =
  Files.createTempDirectory("catalog").toFile().also { it.deleteOnExit() }

/**
 * Where a store rooted at [root] holds the blob with sha256 [sha] (the default [CatalogBlobPool]
 * location).
 */
private fun blobFile(root: File, sha: String): File =
  File(File(root, ServeCatalogStore.BLOB_CACHE_DIR), "${CatalogBlobPool.CONTENT_DIR}/$sha")

/** A plausible delivery-branch head, so a stubbed feed pins a load to one immutable tree. */
private val COMMIT = "0123456789abcdef0123456789abcdef01234567"

private fun png(): ByteArray =
  ByteArrayOutputStream()
    .also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it) }
    .toByteArray()

private fun runtimeIntegrity(renderer: ByteArray): String =
  ServeUiBuilderRuntimeAssets.treeIntegrity(
    mapOf(
      "index.html" to "<script src=renderer.mjs></script>".encodeToByteArray(),
      "renderer.mjs" to renderer,
    ),
  )

private fun runtimeArchive(runtimeId: String, renderer: ByteArray): ByteArray {
  val assets =
    linkedMapOf(
      "index.html" to "<script src=renderer.mjs></script>".encodeToByteArray(),
      "renderer.mjs" to renderer,
    )
  val manifest =
    """{"schema":"compose-ui-builder-runtime/v1","runtimeId":"$runtimeId","protocolVersion":2,"entrypoint":"index.html","integritySha256":"${ServeUiBuilderRuntimeAssets.treeIntegrity(assets)}"}"""
      .encodeToByteArray()
  return ByteArrayOutputStream().use { output ->
    ZipOutputStream(output).use { zip ->
      (assets + (ServeUiBuilderRuntimeAssets.RUNTIME_MANIFEST_NAME to manifest)).forEach {
        (path, bytes) ->
        zip.putNextEntry(ZipEntry(path))
        zip.write(bytes)
        zip.closeEntry()
      }
    }
    output.toByteArray()
  }
}

private fun runtimeCatalog(runtimeId: String, integrity: String): String =
  """
    {"schema":"design-parity-catalog/v1","system":"compose-m3",
     "uiBuilderRuntime":{"path":"ui-builder/runtime.zip","runtimeId":"$runtimeId","protocolVersion":2,"integritySha256":"$integrity"},
     "components":[{"componentId":"Button/Filled","images":[{"path":"images/button.png"}]}]}
    """
    .trimIndent()

private val catalogJson =
  """
  {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
    {"componentId":"Button/Filled","images":[
      {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"},
      {"path":"images/button-filled/ideal__default__light.png","theme":"light"}]},
    {"componentId":"Evil","images":[{"path":"../../etc/passwd.png"}]}]}
  """
    .trimIndent()

private fun glimmerCatalog(hero: String): String =
  """
    {"schema":"design-parity-catalog/v1","system":"glimmer-catalog","display":{"hero":"$hero"},
     "components":[
      {"componentId":"Button","images":[
        {"path":"images/button/ideal__default.png","previewId":"ee.g.ButtonsKt.ButtonSticker"},
        {"path":"images/button/ideal__pressed.png","state":"pressed",
         "previewId":"ee.g.ButtonsKt.ButtonSticker_VARIANT_pressed"}]},
      {"componentId":"Card","images":[
        {"path":"images/card/ideal__default.png","previewId":"ee.g.CardsKt.CardSticker"},
        {"path":"images/card/ideal__default__content-action.png","props":{"content":"action"},
         "previewId":"ee.g.CardsKt.CardActionSticker"}]}]}
    """
    .trimIndent()

/** Serves catalog.json + a PNG for any image URL; nothing else. */
private fun fetcher(): (String) -> ByteArray? = { url ->
  when {
    url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalogJson.toByteArray()
    url.endsWith(".png") -> png()
    else -> null
  }
}

/** Eight baked images, comfortably more than the handful sampled before publishing. */
private val eightImageCatalogJson =
  """
    {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
      {"componentId":"Button/Filled","images":[
        ${(1..8).joinToString(",") { """{"path":"images/button-filled/v$it.png"}""" }}]}]}
    """
    .trimIndent()

/**
 * A catalog whose component publishes a still, a capture, and a second capture whose path tries to
 * escape the motion directory.
 */
private val motionCatalogJson =
  """
  {
    "meta": {"system": "compose-m3"},
    "components": [
      {
        "componentId": "Switch/On",
        "images": [
          {"path": "images/switch-on/ideal__default__dark.png", "theme": "dark",
           "previewId": "SwitchOn_Dark"}
        ],
        "motion": [
          {"path": "motion/switch-on/ideal__default__dark.apng", "kind": "interaction",
           "caption": "Toggle off and back on.", "theme": "dark"},
          {"path": "motion/../../etc/passwd.apng", "kind": "interaction", "theme": "dark"}
        ]
      }
    ]
  }
  """
    .trimIndent()

/** Three baked images across one component, so a cap of two leaves something behind it. */
private val threeImageCatalogJson =
  """
  {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
    {"componentId":"Button/Filled","images":[
      {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"},
      {"path":"images/button-filled/ideal__default__light.png","theme":"light"},
      {"path":"images/button-filled/ideal__hover__light.png","theme":"light"}]}]}
  """
    .trimIndent()

/** A summary row scored by the Camaelon JS and vendored AndroidX Embedded harness lanes. */
private fun harnessSummary(id: String) =
  """{"rows":[{"id":"$id","width":2,"height":2,"rendered":true,"mismatchPct":1.5,
      "embeddedRendered":true,"embeddedMismatchPct":40.0,"embeddedNote":"cropped"}]}"""

private val PRESSURE_GAUGE = "advanced-samples__pressure-gauge"

/**
 * A document the derivation refuses whole (an unknown document-level member): if its artifacts
 * arrive, only the index can have named them.
 */
private val DERIVATION_REJECTS =
  """
  {"schema":"compose-preview-known-differences/v1","note":"unknown member","acceptances":[
    {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
     "mask":"mask.png","acceptedCandidate":"accepted-candidate.png"}]}
  """
    .trimIndent()

/** The same records in a document the derivation accepts, for the mirror assertion. */
private val DERIVATION_ACCEPTS =
  """
  {"schema":"compose-preview-known-differences/v1","acceptances":[
    {"id":"glyph","issue":"https://github.com/yschimke/m3-catalog/issues/40",
     "mask":"mask.png","acceptedCandidate":"accepted-candidate.png"}]}
  """
    .trimIndent()

private fun shaHex(bytes: ByteArray) =
  java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
    "%02x".format(it)
  }

private fun feed(commit: String): String =
  """
    <feed><entry>
      <id>tag:github.com,2008:Grit::Commit/$commit</id>
      <updated>2026-08-19T09:42:57Z</updated>
    </entry></feed>
    """
    .trimIndent()

private val liveBundleCatalogJson =
  """
  {"schema":"design-parity-catalog/v1","system":"compose-m3",
   "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
   "components":[{"componentId":"Button/Filled","images":[
     {"path":"images/button-filled/ideal__default__dark.png","theme":"dark","previewId":"FilledButton_Dark"}]}]}
  """
    .trimIndent()

/** A minimal record: what `composePreviewDiscover` writes, shrunk to the fields a reader checks. */
private val componentRecord =
  """{"schemaVersion":2,"module":"catalog","variant":"main","components":[
      {"canonicalId":"catalog/dev.example.CardKt.SessionCard","componentIds":[],
       "symbol":{"jvmOwner":"dev.example.CardKt","callable":"dev.example.SessionCard",
                 "name":"SessionCard","origin":"PROJECT"},
       "code":{"call":"SessionCard()","imports":["dev.example.SessionCard"]},
       "signatureKnown":true}]}"""

private fun polyglotBundle(
  manifest: String,
  extra: Map<String, ByteArray> = emptyMap(),
): ByteArray {
  val cover = png()
  val appJar =
    ByteArrayOutputStream()
      .also { baos ->
        java.util.zip.ZipOutputStream(baos).use { z ->
          z.putNextEntry(java.util.zip.ZipEntry("com/example/CatalogKt.class"))
          z.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0, 0))
          z.closeEntry()
        }
      }
      .toByteArray()
  val zip =
    ByteArrayOutputStream()
      .also { baos ->
        java.util.zip.ZipOutputStream(baos).use { z ->
          for ((name, bytes) in
            linkedMapOf(
              "bundle.json" to manifest.toByteArray(),
              "previews.json" to """{"previews":[{"id":"a","functionName":"A"}]}""".toByteArray(),
              "classes/app.jar" to appJar,
              *extra.entries.map { it.key to it.value }.toTypedArray(),
            )) {
            z.putNextEntry(java.util.zip.ZipEntry(name))
            z.write(bytes)
            z.closeEntry()
          }
        }
      }
      .toByteArray()
  return cover + zip
}

private fun zipEntries(bytes: ByteArray): Map<String, ByteArray> = buildMap {
  ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
    while (true) {
      val entry = zip.nextEntry ?: break
      if (!entry.isDirectory) put(entry.name, zip.readBytes())
      zip.closeEntry()
    }
  }
}

private fun wasmCatalog(files: String): String =
  """
    {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
      {"componentId":"Button/Filled","images":[
        {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}],
     "webRender":{"kind":"compose-wasm","path":"web/wasm/","files":[$files]}}
    """
    .trimIndent()

private fun wasmFetcher(
  catalog: String,
  missing: Set<String> = emptySet(),
): (String) -> ByteArray? = { url ->
  when {
    url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> catalog.toByteArray()
    url.endsWith(".png") -> png()
    url.contains("/web/wasm/") -> if (missing.any { url.endsWith(it) }) null else "x".toByteArray()
    else -> null
  }
}

private val catalogWithSource =
  """
  {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
    {"componentId":"Button/Filled","images":[
      {"path":"images/button-filled/ideal__default__dark.png","theme":"dark"}]}],
   "source":{"repo":"yschimke/compose-ai-tools","ref":"main",
             "module":":samples:design-catalog-m3"}}
  """
    .trimIndent()

// Deferred (live-only) coverage.
/**
 * A catalog that bakes the dark sticker and defers the light one, declaring a liveBundle so a
 * trusted server can render the deferred entry.
 */
private val deferredJson =
  """
  {"schema":"design-parity-catalog/v1","system":"compose-m3",
   "liveBundle":{"path":"bundle/","file":"compose-m3-bundle.png"},
   "components":[{"componentId":"Button/Filled","section":"Components","group":"Buttons",
     "images":[
       {"path":"images/button-filled/ideal__default__dark.png","state":"default","theme":"dark","previewId":"FilledButton_Dark"}]}],
   "deferred":[
     {"componentId":"Button/Filled","section":"Components","group":"Buttons","reason":"mode",
      "path":"images/button-filled/ideal__default__light.png","state":"default","theme":"light",
      "preview":"FilledButton","previewId":"FilledButton_Light",
      "previewIds":["FilledButton_Light","FilledButton_Dark"]}]}
  """
    .trimIndent()

private fun deferredFetcher(json: String = deferredJson): (String) -> ByteArray? = { url ->
  when {
    url.endsWith("/${ServeCatalogStore.CATALOG_FILE}") -> json.toByteArray()
    url.endsWith("bundle/compose-m3-bundle.png") -> byteArrayOf(1, 2, 3)
    url.contains("bundle/previews/") -> null
    url.endsWith(".png") -> png()
    else -> null
  }
}
