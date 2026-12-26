package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.bundle.TrustStore
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Historical permalinks end to end: a catalog loaded from a delivery branch, served at its tip and
 * pinned (`?at=<sha>`) to an older publish. The branch is stubbed at the store's fetch seam,
 * exercising the commit feed, branch-path bookkeeping and HTTP lanes without a network.
 */
val ServePinnedRevisionTest by testSuite {
  testFixture {
    object {
      val currentRender = png(1)

      val historicalRender = png(2)

      val currentReference = png(3)

      val historicalReference = png(4)

      /**
       * The stubbed branch. `<newCommit>` (the feed's head) serves current bytes and is read by
       * sha, which makes a load atomic (the branch-name base is only a fallback). `<oldCommit>`
       * serves older bytes; any other commit serves nothing.
       */
      val fetch: (String) -> ByteArray? = { url ->
        val tip = "https://raw.githubusercontent.com/$repo/$newCommit/"
        val byBranch = "https://raw.githubusercontent.com/$repo/$branch/"
        val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
        when (url) {
          ServeCatalogRevision.commitsFeedUrl(repo, branch) -> feed.encodeToByteArray()
          "${tip}catalog.json",
          "${byBranch}catalog.json" -> catalogJson.encodeToByteArray()
          "${tip}preview-index.json",
          "${byBranch}preview-index.json" -> previewIndexJson.encodeToByteArray()
          "${tip}references/index.json",
          "${byBranch}references/index.json" -> referencesJson.encodeToByteArray()
          "${tip}references/button.png",
          "${byBranch}references/button.png" -> currentReference
          "${tip}images/button-filled/ideal__default__dark.png",
          "${byBranch}images/button-filled/ideal__default__dark.png" -> currentRender
          "${old}references/button.png" -> historicalReference
          "${old}images/button-filled/ideal__default__dark.png" -> historicalRender
          else -> null
        }
      }

      val registry = ServeSessionRegistry(open = { null })

      val client = OkHttpClient()

      var server: ServeHttpServer? = null

      fun tearDown() {
        server?.stop()
      }

      fun start(): ServeHttpServer = startServer(fetch)

      /** A server over a branch stub that overlays [branch] on the default one. */
      fun startWith(branch: (String) -> ByteArray?): Int = startServer(branch).port

      fun startServer(branchFetch: (String) -> ByteArray?): ServeHttpServer {
        val store =
          ServeCatalogStore(
            root = tempRoot(),
            register = { name, host -> registry.register(name, host = host, pinned = true) },
            trust = { TrustStore.EMPTY },
            fetch = branchFetch,
          )
        assertTrue(store.load(system) is ServeCatalogStore.Result.Ok)
        return ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = "unused-in-public",
            sessions = registry,
            defaultSessionId = system,
            isPublic = true,
            catalogSessions = listOf(system),
          )
          .also {
            it.start()
            server = it
          }
      }

      /** The path-scoped feed URL for this preview's render — what the runs lane reads. */
      val renderFeedUrl =
        ServeCatalogRevision.pathCommitsFeedUrl(
          repo,
          branch,
          "images/button-filled/ideal__default__dark.png",
        )

      /**
       * That feed overlaid on the default stub, naming [commits] as the publishes that touched the
       * render.
       */
      fun withRenderChanges(vararg commits: String): (String) -> ByteArray? = { url ->
        if (url == renderFeedUrl) {
          commits
            .joinToString("\n") { "<entry><id>tag:github.com,2008:Grit::Commit/$it</id></entry>" }
            .let { "<feed>$it</feed>".encodeToByteArray() }
        } else fetch(url)
      }

      fun get(url: String): Pair<Int, ByteArray> =
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
          response.code to response.body.bytes()
        }

      fun bytes(url: String): ByteArray {
        val (code, body) = get(url)
        assertEquals(200, code, url)
        return body
      }

      fun text(url: String): String {
        val (code, body) = get(url)
        assertEquals(200, code, url)
        return body.decodeToString()
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("a pinned render serves the bytes that publish had, and the tip still serves today's") {
        val port = start().port

        assertContentEquals(
          currentRender,
          bytes("http://127.0.0.1:$port/$system/render/$previewId.png"),
        )
        assertContentEquals(
          historicalRender,
          bytes("http://127.0.0.1:$port/$system/render/$previewId.png?at=$oldCommit"),
        )
        // Both panels of a comparison pin, or the page would score one moment against another.
        assertContentEquals(
          currentReference,
          bytes("http://127.0.0.1:$port/$system/reference/$referenceId.png"),
        )
        assertContentEquals(
          historicalReference,
          bytes("http://127.0.0.1:$port/$system/reference/$referenceId.png?at=$oldCommit"),
        )
      }

      test("a pin the branch cannot answer 404s rather than falling back to the current bytes") {
        val port = start().port
        val absent = "3333333333333333333333333333333333333333"

        val response = get("http://127.0.0.1:$port/$system/render/$previewId.png?at=$absent")

        assertEquals(404, response.first)
        // The failure that matters is the silent one: answering a permalink with today's render
        // would
        // look like success to whoever followed the link.
        assertFalse(response.second.contentEquals(currentRender))
      }

      test("a ref-shaped pin is refused instead of quietly resolving to the tip") {
        val port = start().port

        for (path in
          listOf(
            "/$system/render/$previewId.png?at=$branch",
            "/$system/reference/$referenceId.png?at=main",
            "/$system/p/$previewId?at=main",
            "/$system/compare/$previewId?at=main",
          )) {
          assertEquals(400, get("http://127.0.0.1:$port$path").first, path)
        }
      }

      test("a pinned page pins every asset it links and offers its way back") {
        val port = start().port

        val page = text("http://127.0.0.1:$port/$system/compare/$previewId?at=$oldCommit")

        assertTrue(page.contains("render/$previewId.png?at=$oldCommit"), page)
        assertTrue(page.contains("reference/$referenceId.png?at=$oldCommit"), page)
        assertTrue(page.contains("Pinned to catalog revision"), page)
        // The way back to the live catalog is part of the banner: a pinned page a visitor cannot
        // leave
        // is a dead end rather than a permalink.
        assertTrue(page.contains("view current"), page)
      }

      /**
       * A deep link's knob values seed the controls, except where the image isn't the overridden
       * render: a pinned page (overrides stripped) or a static catalog with `?fallback=baked`.
       * Seeding would tick a box the pixels never saw, possibly on a disabled control.
       */
      test("a page whose image ignores the override does not seed its controls") {
        val port = start().port
        val base = "http://127.0.0.1:$port/$system/p/$previewId"

        // The declaration is `true` and each link asks for `false`, so an unseeded control stays
        // ticked. Pinned: the picture is the older publish regardless.
        assertTrue(
          knobRow(text("$base?at=$oldCommit&knob.enabled=false"), "enabled").contains(" checked"),
          "a pinned page seeded its controls from the request",
        )

        // Baked fallback on a catalog with no lane that could apply an override.
        assertTrue(
          knobRow(text("$base?knob.enabled=false&fallback=baked"), "enabled").contains(" checked"),
          "an accepted baked fallback seeded its controls from the request",
        )
      }

      test("an unpinned page offers the branch's publishes as destinations") {
        val port = start().port

        val page = text("http://127.0.0.1:$port/$system/p/$previewId")

        assertTrue(page.contains("cp-revisions"), page)
        assertTrue(page.contains("at=$oldCommit"), page)
        // The tip is where the page already is, so its row links to the clean URL rather than
        // pinning
        // the same bytes under a sha.
        assertFalse(page.contains("at=$newCommit"), page)
        assertTrue(page.contains("b34eff53"), page)
      }

      test("a generated preview index removes revisions that did not publish this preview") {
        val tip = "https://raw.githubusercontent.com/$repo/$newCommit/"
        val withoutPreview =
          """
      {"schema":"compose-preview-revision-index/v1","current":["$previewId"],"revisions":[
        {"commit":"$oldCommit","previews":["some-other-preview"]}]}
      """
            .trimIndent()
            .encodeToByteArray()
        val port = startWith { url ->
          if (url == "${tip}preview-index.json") withoutPreview else fetch(url)
        }

        val page = text("http://127.0.0.1:$port/$system/p/$previewId")

        assertTrue(page.contains("cp-revisions"), page)
        assertFalse(page.contains("at=$oldCommit"), page)
      }

      test("a revision link on a token-free page starts its query, and resolves") {
        val port = start().port

        val page = text("http://127.0.0.1:$port/$system/p/$previewId")

        // A public server's links carry no query, so the pin must open one (`&at=` would end up in
        // the
        // path).
        assertTrue(page.contains("/p/$previewId?at=$oldCommit"), page)
        assertFalse(page.contains("/p/$previewId&at="), page)
        assertEquals(200, get("http://127.0.0.1:$port/$system/p/$previewId?at=$oldCommit").first)
      }

      for (suffix in listOf(".svg", ".slots", ".a11y", ".annotations", ".rc")) {
        test(
          "a daemon-produced lane is refused under a pin rather than answered from today: $suffix",
        ) {
          val port = start().port

          // The branch publishes only the baked PNG per revision; other products are made from
          // current
          // code, so a pin has nothing historical to serve.

          val (code, _) =
            get("http://127.0.0.1:$port/$system/render/$previewId$suffix?at=$oldCommit")
          assertEquals(404, code, suffix)
        }
      }

      test("a pinned viewer offers no lane whose output the daemon would make now") {
        val port = start().port

        val page = text("http://127.0.0.1:$port/$system/p/$previewId?at=$oldCommit")

        assertTrue(page.contains("data-pinned-at=\"$oldCommit\""), page)
        assertTrue(page.contains("data-can-render-overrides=\"false\""), page)
        // Generated outputs remain visible when the current component offers them, but are
        // disabled;
        // their routes and direct links still go away because they have no historical bytes.
        assertFalse(page.contains("$previewId.svg"), page)
        // The spec lane is the opposite case and stays — a design reference is a published file, so
        // it
        // has a real answer at that commit — but it must be *asked* for at that commit.
        if (page.contains("/reference/$referenceId.png")) {
          assertTrue(page.contains("/reference/$referenceId.png?at=$oldCommit"), page)
        }
      }

      test("revision links retain a selected theme while the pinned page reports the baked theme") {
        // Deliberately contradict the path suffix: the catalog field is authoritative historical
        // metadata, while inferring from the id would report Night for pixels published as Day.
        val historicalCatalog = catalogJson.replace("\"theme\":\"dark\"", "\"theme\":\"light\"")
        val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
        val port = startWith { url ->
          if (url == "${old}catalog.json") historicalCatalog.encodeToByteArray() else fetch(url)
        }
        val provider = "ee.schimke.m3catalog.LightMediumContrastTheme"

        val current = text("http://127.0.0.1:$port/$system/p/$previewId?themeProvider=$provider")
        assertTrue(current.contains("themeProvider=$provider&amp;at=$oldCommit"), current)

        val pinned =
          text("http://127.0.0.1:$port/$system/p/$previewId?at=$oldCommit&themeProvider=$provider")
        assertTrue(pinned.contains("Pinned revision — theme overrides are not applied"), pinned)
        assertTrue(pinned.contains("id=\"cp-theme-toggle-value\">Light</span>"), pinned)
        val ogImage =
          Regex("<meta property=\"og:image\" content=\"([^\"]+)\"")
            .find(pinned)
            ?.groupValues
            ?.get(1)
        assertTrue(ogImage?.contains("at=$oldCommit") == true, pinned)
        assertFalse(ogImage.contains("themeProvider"), pinned)
        assertFalse(pinned.contains("data-usage-src="), pinned)
        assertFalse(pinned.contains("try in playground"), pinned)
        // An id that still exists uses the same canonical name on Current and pinned pages.
        assertTrue(current.contains("Button Filled"), current)
        assertTrue(pinned.contains("Button Filled"), pinned)
      }

      test("a preview the catalog has since dropped still resolves at the revision that had it") {
        // An id present at the older commit but gone from the tip: exactly what a permalink exists
        // for,
        // and not resolvable through today's map.
        val retiredPath = "images/button-filled-legacy/ideal__default__dark.png"
        val retiredId = "button-filled-legacy__ideal__default__dark"
        val retiredCatalog =
          """
      {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
        {"componentId":"Button/Filled","images":[{"path":"$retiredPath","theme":"dark"}]}]}
      """
            .trimIndent()
        val retired = png(9)
        val port = startWith { url ->
          val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
          when (url) {
            "${old}catalog.json" -> retiredCatalog.encodeToByteArray()
            "$old$retiredPath" -> retired
            else -> fetch(url)
          }
        }

        assertContentEquals(
          retired,
          bytes("http://127.0.0.1:$port/$system/render/$retiredId.png?at=$oldCommit"),
        )
        // …and the id is genuinely absent from the live catalog, so this is not the tip's map
        // quietly
        // answering: without the pinned manifest the request above has nowhere to resolve.
        assertEquals(404, get("http://127.0.0.1:$port/$system/render/$retiredId.png").first)

        // The page must resolve too; the preview list is built from the tip, so the viewer used to
        // 404.
        val page = text("http://127.0.0.1:$port/$system/p/$retiredId?at=$oldCommit")
        assertTrue(page.contains("data-preview-id=\"$retiredId\""), page)
        assertTrue(page.contains("Pinned to catalog revision"), page)
        // Named by the component that revision declared it under, rather than by the bare id.
        assertTrue(page.contains("Button Filled"), page)
        // Unpinned, the id is simply gone — a retired preview is not resurrected onto the live
        // catalog.
        assertEquals(404, get("http://127.0.0.1:$port/$system/p/$retiredId").first)
      }

      test("a reference raster that moved between publishes resolves at its own revision") {
        // A design reference carries its id and its raster path independently, so unlike a render
        // the
        // id can survive a path change. The tip's map then points at a path that commit never had.
        val movedPath = "references/legacy/button.png"
        val movedManifest =
          """
      {"schema":"compose-preview-references/v1","references":[{
         "id":"$referenceId","previewId":"$previewId","label":"Figma button",
         "raster":{"path":"$movedPath","width":2,"height":2},
         "source":{"provider":"figma"}}]}
      """
            .trimIndent()
        val moved = png(8)
        val port = startWith { url ->
          val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
          when (url) {
            "${old}references/index.json" -> movedManifest.encodeToByteArray()
            "$old$movedPath" -> moved
            // The path the TIP knows this reference by does not exist at that commit.
            "${old}references/button.png" -> null
            else -> fetch(url)
          }
        }

        assertContentEquals(
          moved,
          bytes("http://127.0.0.1:$port/$system/reference/$referenceId.png?at=$oldCommit"),
        )
      }

      test("a render asked for to order is refused under a pin, not answered with the baked one") {
        val port = start().port

        // These select a different product by query (full-page capture, another player, an
        // override);
        // answering with the plain baked PNG would silently ignore part of the URL.
        for (query in
          listOf(
            "scroll=long",
            "rcPlayer=cmp-jvm",
            "fontScale=1.5",
            "device=pixel_8",
            "knob.size=xl",
          )) {
          val url = "http://127.0.0.1:$port/$system/render/$previewId.png?at=$oldCommit&$query"
          assertEquals(400, get(url).first, query)
        }
        // The bare pinned render is unaffected — refusing the combination is not refusing the pin.
        assertContentEquals(
          historicalRender,
          bytes("http://127.0.0.1:$port/$system/render/$previewId.png?at=$oldCommit"),
        )
      }

      test("an id the pinned catalog does not list is not answered from the tip's paths") {
        // A readable manifest is authoritative for its revision: if it doesn't list the id, the
        // answer
        // is nothing, even if today's path happens to exist at that commit.
        val oldCatalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Legacy","images":[{"path":"images/legacy/ideal.png"}]}]}
          """
            .trimIndent()
        val port = startWith { url ->
          val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
          when (url) {
            "${old}catalog.json" -> oldCatalog.encodeToByteArray()
            else -> fetch(url)
          }
        }

        // …even though the tip's path for it does resolve at that commit (the default stub serves
        // it).
        assertEquals(
          404,
          get("http://127.0.0.1:$port/$system/render/$previewId.png?at=$oldCommit").first,
        )
      }

      test("a pinned comparison draws no annotation layer from the current catalog") {
        val port = start().port

        val pinned = text("http://127.0.0.1:$port/$system/compare/$previewId?at=$oldCommit")

        // Annotations describe the current catalog's layout, so over historical pixels they would
        // label today's bounds as that revision's spec. The controls go with the payload.
        assertFalse(pinned.contains("cp-annotations"), pinned)
        assertFalse(pinned.contains("cp-annotation-toggle"), pinned)
        assertFalse(pinned.contains("data-cp-annotation-kind"), pinned)
      }

      test("a load reads only immutable commits rather than a moving branch") {
        // CopyOnWriteArrayList: background fetches keep appending after load returns, and a
        // synchronized list needs its monitor held to iterate (otherwise a CI-flaky
        // ConcurrentModificationException).
        val asked = java.util.concurrent.CopyOnWriteArrayList<String>()
        startWith { url ->
          asked += url
          fetch(url)
        }

        // The feed is read first; everything after is addressed by an immutable sha it returned,
        // never
        // the moving branch.
        val reads = asked.toList()
        assertEquals(ServeCatalogRevision.commitsFeedUrl(repo, branch), reads.first())
        assertTrue(
          reads.drop(1).all {
            it.startsWith("https://raw.githubusercontent.com/$repo/$newCommit/") ||
              it.startsWith("https://raw.githubusercontent.com/$repo/$oldCommit/")
          },
          "read by branch name rather than by sha: $reads",
        )
      }

      test("a branch with no readable history still loads, by name") {
        // CopyOnWriteArrayList, for the same reason as above.
        val asked = java.util.concurrent.CopyOnWriteArrayList<String>()
        val port = startWith { url ->
          asked += url
          if (url == ServeCatalogRevision.commitsFeedUrl(repo, branch)) null else fetch(url)
        }

        // No feed ⇒ no revision to pin the load to, so it reads the branch exactly as it did before
        // permalinks existed. Serving the catalog matters more than serving it atomically.
        assertTrue(
          asked.any { it == "https://raw.githubusercontent.com/$repo/$branch/catalog.json" },
          "did not fall back to the branch: ${asked.toList()}",
        )
        assertEquals(200, get("http://127.0.0.1:$port/$system/render/$previewId.png").first)
      }

      test("a pinned url the branch refuses is not asked about twice") {
        val fetches = java.util.concurrent.atomic.AtomicInteger()
        val absent = "3333333333333333333333333333333333333333"
        val port = startWith { url ->
          if (url.startsWith("https://raw.githubusercontent.com/$repo/$absent/"))
            fetches.incrementAndGet()
          fetch(url)
        }

        repeat(4) {
          assertEquals(
            404,
            get("http://127.0.0.1:$port/$system/render/$previewId.png?at=$absent").first,
          )
        }

        // Two manifest reads (memoised by ServePinnedManifest) and one empty asset read (remembered
        // as
        // a miss); without the negative cache each request pays again.
        assertEquals(3, fetches.get())
      }

      test("a pinned render answers a HEAD probe, so a shared link still unfurls") {
        val port = start().port
        val url = "http://127.0.0.1:$port/$system/render/$previewId.png?at=$oldCommit"

        val head =
          client.newCall(Request.Builder().url(url).head().build()).execute().use { it.code }

        // Unfurlers probe og:image with HEAD; the lane is admission-bounded, so the probe costs at
        // most
        // one read and the GET is cached.
        assertEquals(200, head)
      }

      test("a preview the pinned revision never had has no page either") {
        // An id added since that revision: its render 404s, so the page must not claim pixels from
        // today's metadata.
        val olderCatalog =
          """
          {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
            {"componentId":"Legacy","images":[{"path":"images/legacy/ideal.png"}]}]}
          """
            .trimIndent()
        val port = startWith { url ->
          val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
          if (url == "${old}catalog.json") olderCatalog.encodeToByteArray() else fetch(url)
        }

        val unavailable = get("http://127.0.0.1:$port/$system/p/$previewId?at=$oldCommit")
        assertEquals(404, unavailable.first)
        val unavailablePage = unavailable.second.decodeToString()
        // A publish predating a preview is an honest 404, but the revision control stays available,
        // and
        // "current" is a clean URL.
        assertTrue(unavailablePage.contains("Preview unavailable"), unavailablePage)
        assertTrue(
          unavailablePage.contains("was not published in catalog revision"),
          unavailablePage,
        )
        assertTrue(unavailablePage.contains("class=\"cp-revisions\""), unavailablePage)
        assertTrue(unavailablePage.contains("/p/$previewId"), unavailablePage)
        assertTrue(unavailablePage.contains("at=$oldCommit"), unavailablePage)
        assertEquals(
          404,
          get("http://127.0.0.1:$port/$system/render/$previewId.png?at=$oldCommit").first,
        )
        // Unpinned it is an ordinary preview of the live catalog, untouched by any of this.
        assertEquals(200, get("http://127.0.0.1:$port/$system/p/$previewId").first)
      }

      test("a revision whose catalog cannot be read leaves the page to the live catalog") {
        // "I could not ask that revision" is not "that revision says no". The page falls back to
        // the
        // session's own preview rather than 404ing a link that may well be good.
        val port = startWith { url ->
          val old = "https://raw.githubusercontent.com/$repo/$oldCommit/"
          if (url == "${old}catalog.json") null else fetch(url)
        }

        assertEquals(200, get("http://127.0.0.1:$port/$system/p/$previewId?at=$oldCommit").first)
      }

      test("the runs lane groups publishes that share their pixels") {
        // Both publishes touched the render, so each is its own run.
        val port = startServer(withRenderChanges(newCommit, oldCommit)).port

        val body = text("http://127.0.0.1:$port/$system/api/render-runs/$previewId")

        assertTrue(body.contains("\"revisions\":2"), body)
        assertTrue(body.contains("\"head\":\"$newCommit\""), body)
        assertTrue(body.contains("\"head\":\"$oldCommit\""), body)
      }

      test("a publish that moved no pixel joins the run above it") {
        // Only the older publish changed the render, so the newer one republished identical bytes:
        // one
        // run headed by the newest.
        val port = startServer(withRenderChanges(oldCommit)).port

        val body = text("http://127.0.0.1:$port/$system/api/render-runs/$previewId")

        assertTrue(body.contains("\"head\":\"$newCommit\""), body)
        assertTrue(body.contains("\"commits\":2"), body)
        assertFalse(body.contains("\"head\":\"$oldCommit\""), body)
        // Closed by a real change rather than by the end of the window, so the count is exact.
        assertFalse(body.contains("\"open\":true"), body)
      }

      test("metadata-only branch commits are not image revisions") {
        val metadataCommit = "3333333333333333333333333333333333333333"
        val oldEntry = "<entry>\n        <id>tag:github.com,2008:Grit::Commit/$oldCommit"
        val metadataEntry =
          """
      <entry>
        <id>tag:github.com,2008:Grit::Commit/$metadataCommit</id>
        <updated>2026-08-07T10:00:00Z</updated>
        <content type="html">refresh parity issue index</content>
      </entry>
      """
            .trimIndent()
        val feedWithMetadata = feed.replace(oldEntry, "$metadataEntry\n      $oldEntry")
        val port = startServer { url ->
          when (url) {
            ServeCatalogRevision.commitsFeedUrl(repo, branch) ->
              feedWithMetadata.encodeToByteArray()
            renderFeedUrl ->
              "<feed><entry><id>tag:github.com,2008:Grit::Commit/$oldCommit</id></entry></feed>"
                .encodeToByteArray()
            else -> fetch(url)
          }
        }
          .port

        val page = text("http://127.0.0.1:$port/$system/p/$previewId")
        val runs = text("http://127.0.0.1:$port/$system/api/render-runs/$previewId")

        assertFalse(page.contains(metadataCommit), page)
        assertTrue(runs.contains("\"revisions\":2"), runs)
      }

      test("indexed image history survives a branch feed crowded by metadata commits") {
        // GitHub's branch Atom feed is a small fixed window; fill it with commits that didn't
        // regenerate the catalog, as repeated issue-index refreshes did.
        val metadataCommits = (3..21).map { value -> value.toString(16).padStart(40, '3') }
        val crowdedFeed =
          (listOf(newCommit) + metadataCommits)
            .mapIndexed { index, commit ->
              """
          <entry>
            <id>tag:github.com,2008:Grit::Commit/$commit</id>
            <updated>2026-08-31T${(23 - index).toString().padStart(2, '0')}:00:00Z</updated>
            <content type="html">refresh parity issue index</content>
          </entry>
          """
                .trimIndent()
            }
            .joinToString("\n", "<feed>\n", "\n</feed>")
        val history =
          """
      {
        "formatVersion":"${PreviewHistoryManifest.FORMAT_VERSION}",
        "generatedFrom":"$oldCommit",
        "previews":{"$previewId":{
          "path":"images/button-filled/ideal__default__dark.png",
          "versions":[
            {"blob":"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb","commit":"$oldCommit",
             "date":"2026-08-01T10:00:00Z","sourceSha":"b34eff53","commits":1},
            {"blob":"cccccccccccccccccccccccccccccccccccccccc","commit":"$ancientCommit",
             "date":"2026-07-20T10:00:00Z","sourceSha":"c45f0064","commits":1}
          ],
          "observations":2,"unstable":false,"flapCount":0
        }}
      }
      """
            .trimIndent()
        val tip = "https://raw.githubusercontent.com/$repo/$newCommit/"
        val port = startServer { url ->
          when (url) {
            ServeCatalogRevision.commitsFeedUrl(repo, branch) -> crowdedFeed.encodeToByteArray()
            "${tip}${PreviewHistoryManifest.FILE_NAME}" -> history.encodeToByteArray()
            else -> fetch(url)
          }
        }
          .port

        val page = text("http://127.0.0.1:$port/$system/p/$previewId")
        val runs = text("http://127.0.0.1:$port/$system/api/render-runs/$previewId")

        // Current plus the two indexed image versions survive; unrelated feed rows do not leak into
        // the preview's revision menu.
        assertTrue(page.contains("data-revision=\"$newCommit\""), page)
        assertTrue(page.contains("data-revision=\"$oldCommit\""), page)
        assertTrue(page.contains("data-revision=\"$ancientCommit\""), page)
        assertFalse(page.contains(metadataCommits.first()), page)
        // The indexed `sinceCommit` fallbacks are enough to recover both distinct visual runs even
        // though this stub exposes no path-scoped Atom feed at all.
        assertTrue(runs.contains("\"revisions\":3"), runs)
        assertTrue(runs.contains("\"head\":\"$newCommit\""), runs)
        assertTrue(runs.contains("\"head\":\"$ancientCommit\""), runs)
      }

      test("a run the window cuts off says so instead of claiming a count") {
        // The only publish that touched this render predates both rows in the window, so the run's
        // length is a floor. Reporting it as an exact two would be a claim the branch never
        // supported.
        val ancient = "4444444444444444444444444444444444444444"
        val port = startServer(withRenderChanges(ancient)).port

        val body = text("http://127.0.0.1:$port/$system/api/render-runs/$previewId")

        assertTrue(body.contains("\"commits\":2"), body)
        assertTrue(body.contains("\"open\":true"), body)
      }

      // An HTML error page, redirect or reshaped feed parses to zero entries; a published render
      // has
      // at least one commit, so zero means "unknown", not "unchanged".
      for (body in listOf("<feed></feed>", "<html>404</html>", "")) {
        test(
          "a feed that parses to nothing is a failure, not proof the render never changed: '$body'",
        ) {
          val port = startServer { url ->
            if (url == renderFeedUrl) body.encodeToByteArray() else fetch(url)
          }
            .port

          assertEquals(
            404,
            get("http://127.0.0.1:$port/$system/api/render-runs/$previewId").first,
            body,
          )
          server?.stop()
        }
      }

      test("a branch that cannot be asked 404s rather than claiming nothing changed") {
        // No path-scoped feed: "no runs" and "the branch didn't answer" are opposite claims.
        val port = start().port

        assertEquals(
          404,
          get("http://127.0.0.1:$port/$system/api/render-runs/$previewId").first,
        )
        // An id this catalog never baked has no render path to ask about either.
        assertEquals(404, get("http://127.0.0.1:$port/$system/api/render-runs/nope").first)
      }

      test("a window we cannot bound draws no runs at all") {
        // Without `preview-index.json` the revision window can reach past the preview's creation,
        // so
        // run markers would be wrong; with no inventory to bound it, say nothing.
        val port = startServer { url ->
          if (url.endsWith("/preview-index.json")) null
          else withRenderChanges(newCommit, oldCommit)(url)
        }
          .port

        assertEquals(
          404,
          get("http://127.0.0.1:$port/$system/api/render-runs/$previewId").first,
        )
      }

      test("the revision menu stamps every row with the sha the runs lane names") {
        val port = start().port

        val page = text("http://127.0.0.1:$port/$system/p/$previewId")

        // The stamp joins the halves: the current row carries no `?at=`, so the client can't parse
        // it
        // from the href.
        assertTrue(page.contains("data-revision=\"$newCommit\""), page)
        assertTrue(page.contains("data-revision=\"$oldCommit\""), page)
        assertTrue(page.contains("<cp-revision-runs "), page)
        assertTrue(page.contains("/api/render-runs/$previewId"), page)
      }
    }
}

private val system = "compose-m3"

private val branch = "design-artifacts/compose-m3"

private val repo = "yschimke/compose-ai-tools"

private val previewId = "button-filled__ideal__default__dark"

private val referenceId = "button-figma"

private val oldCommit = "1111111111111111111111111111111111111111"

private val newCommit = "2222222222222222222222222222222222222222"

private val ancientCommit = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"

private val catalogJson =
  """
  {"schema":"design-parity-catalog/v1","system":"compose-m3","components":[
    {"componentId":"Button/Filled","images":[
      {"path":"images/button-filled/ideal__default__dark.png","theme":"dark",
       "overrides":[{"key":"enabled","type":"bool","label":"enabled",
         "default":{"kind":"bool","value":true},
         "current":{"kind":"bool","value":true}}]}]}]}
  """
    .trimIndent()

private val referencesJson =
  """
    {"schema":"compose-preview-references/v1","references":[{
       "id":"button-figma","previewId":"$previewId","label":"Figma button",
       "raster":{"path":"references/button.png","width":2,"height":2},
       "source":{"provider":"figma"}}]}
    """
    .trimIndent()

private val previewIndexJson =
  """
    {"schema":"compose-preview-revision-index/v1","current":["$previewId"],"revisions":[
      {"commit":"$oldCommit","previews":["$previewId"]}]}
    """
    .trimIndent()

private val feed =
  """
    <feed>
      <entry>
        <id>tag:github.com,2008:Grit::Commit/$newCommit</id>
        <updated>2026-08-13T09:42:57Z</updated>
        <content type="html">regenerate compose-m3 catalog (2026-08-13, 0b0c2063)</content>
      </entry>
      <entry>
        <id>tag:github.com,2008:Grit::Commit/$oldCommit</id>
        <updated>2026-08-01T10:00:00Z</updated>
        <content type="html">regenerate compose-m3 catalog (2026-08-01, b34eff53)</content>
      </entry>
    </feed>
    """
    .trimIndent()

/** The knob row for [key], so an assertion reads one control rather than a whole page. */
private fun knobRow(page: String, key: String): String =
  page.lineSequence().first { it.contains("""data-knob-key="$key"""") }

private fun tempRoot(): File =
  Files.createTempDirectory("serve-pinned").toFile().also { it.deleteOnExit() }

/** A distinguishable 2×2 PNG per [seed], so "which version came back" is decidable. */
private fun png(seed: Int): ByteArray =
  ByteArrayOutputStream()
    .also { out ->
      val image = BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)
      image.setRGB(0, 0, seed * 0x3F3F3F)
      ImageIO.write(image, "png", out)
    }
    .toByteArray()
