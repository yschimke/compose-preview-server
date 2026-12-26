package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * End-to-end check for `GET /report-bug`: what it shows, what it refuses to echo, the
 * `/status`-style token gate, and resolving the browser-supplied `from` into a session and preview.
 * Body shape is [ServeBugReportTest]'s.
 */
val ServeBugReportRouteTest by testSuite {
  testFixture {
    object {
      val registry = ServeSessionRegistry(open = { null })

      fun newServer(public: Boolean, token: String): ServeHttpServer {
        registry.register(
          "default-mod",
          host = bundle("default-mod", listOf("Red")),
          pinned = true,
        )
        registry.register(
          "compose-m3",
          host = bundle("compose-m3", listOf("button-filled")),
          pinned = true,
        )
        registry.register(
          "compose-m3@abcdef1",
          host = bundle("compose-m3@abcdef1", listOf("button-filled")),
          pinned = true,
        )
        return ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = token,
            sessions = registry,
            defaultSessionId = "default-mod",
            isPublic = public,
            catalogSessions = listOf("compose-m3"),
          )
          .also { it.start() }
      }

      var server: ServeHttpServer? = null

      val client = OkHttpClient()

      fun get(path: String, token: String? = null): Pair<Int, String> {
        val url = "http://127.0.0.1:${server!!.port}$path"
        val req = Request.Builder().url(url)
        if (token != null) req.header(ServeHttpServer.TOKEN_HEADER, token)
        client.newCall(req.build()).execute().use { r ->
          return r.code to r.body.string()
        }
      }

      fun tearDown() {
        server?.stop()
        registry.close()
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("the page files against the repo that ships the server, not against a catalog") {
        server = newServer(public = true, token = "unused")
        val (code, body) = get("/report-bug")
        assertEquals(200, code)
        assertTrue(
          body.contains("action=\"https://github.com/yschimke/compose-preview-server/issues/new\""),
          body,
        )
        assertTrue(body.contains("Report a bug in the preview server"), body)
        assertTrue(
          body.contains("type=\"text\" name=\"title\" required") &&
            body.contains("placeholder=\"Briefly describe the problem\""),
          body,
        )
        assertTrue(body.contains("name=\"labels\" value=\"ui-report,bug,daemon\""), body)
        assertFalse(body.contains("type=\"hidden\" name=\"title\""), body)
      }

      test("server diagnostics are shown on the page before anything is filed") {
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug")
        assertTrue(body.contains("What gets sent"), body)
        assertTrue(body.contains("compose-preview"), body)
        assertTrue(body.contains("public (open)"), body)
        // The JVM and OS the renders actually happen on.
        assertTrue(body.contains(System.getProperty("java.version")), body)
        assertTrue(body.contains(System.getProperty("os.arch")), body)
      }

      test(
        "a viewer path resolves to its catalog and preview, and offers that render as evidence",
      ) {
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled")
        assertTrue(body.contains("compose-m3"), body)
        assertTrue(body.contains("button-filled"), body)
        assertTrue(body.contains("design-artifacts/compose-m3"), body)
        assertTrue(body.contains("compose-ai-tools 0.16.54"), body)
        assertTrue(body.contains("/compose-m3/render/button-filled.png"), body)
      }

      test("an encoded path session resolves before registry lookup") {
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2540abcdef1%2Fp%2Fbutton-filled")
        assertTrue(body.contains("compose-m3@abcdef1"), body)
        assertTrue(body.contains("/compose-m3%40abcdef1/render/button-filled.png"), body)
      }

      test("a root-form viewer resolves through the default session, not just a system prefix") {
        // `/p/Red` names no system — the common shape on a plain `compose-preview serve`.
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fp%2FRed")
        assertTrue(body.contains("<th scope=\"row\">Preview</th>"), body)
        assertTrue(body.contains("Red"), body)
        assertTrue(body.contains("/render/Red.png"), body)
      }

      test("the reported render carries the overrides the visitor had on screen") {
        // Without this the report embeds the DEFAULT render rather than the one that prompted it.
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled%3FuiMode%3Ddark")
        assertTrue(body.contains("/compose-m3/render/button-filled.png?uiMode=dark"), body)
      }

      test("routing-only params never leak into the render URL") {
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fp%2FRed%3Fsession%3Ddefault-mod")
        assertTrue(body.contains("/render/Red.png"), body)
        assertFalse(body.contains("render/Red.png?session"), body)
      }

      test("historical revision pin remains on render evidence") {
        server = newServer(public = true, token = "unused")
        val (_, body) =
          get(
            "/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled%3Fat%3DABCDEF123456%26session%3Dcompose-m3",
          )
        assertTrue(body.contains("render/button-filled.png?at=abcdef123456"), body)
        assertFalse(body.contains("render/button-filled.png?session"), body)
      }

      test("the server's own pages are never attributed to the default catalog") {
        // `/`, `/status`, `/docs/…` and 404s belong to the box, so no session's provenance is
        // attached.
        server = newServer(public = true, token = "unused")
        for (path in listOf("%2F", "%2Fstatus", "%2Fdocs%2Fsomething")) {
          val (_, body) = get("/report-bug?from=$path")
          assertFalse(body.contains("<th scope=\"row\">Design system</th>"), "$path: $body")
          assertFalse(body.contains("<th scope=\"row\">Catalog</th>"), "$path: $body")
        }
      }

      test("a path naming an unknown system is not re-attributed to the default one") {
        // `ref.system` is set but unknown. Falling through to the default session would let a
        // same-named preview there be matched and rendered as if it were the reported one.
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fnot-a-system%2Fp%2FRed")
        assertFalse(body.contains("<th scope=\"row\">Design system</th>"), body)
        assertFalse(body.contains("<th scope=\"row\">Preview</th>"), body)
        assertFalse(body.contains("render/Red.png"), body)
        // The path itself is still reported — that IS where the visitor was.
        assertTrue(body.contains("/not-a-system/p/Red"), body)
      }

      test("an explicit session is honoured on query-mode catalog routes with no preview") {
        // `/?session=…`, `/pages/foo?session=…`, `/parity?session=…` carry the footer and have no
        // system in their path at all — the visitor's own page named the catalog, so it is used.
        server = newServer(public = true, token = "unused")
        for (path in listOf("%2F", "%2Fpages%2Fshape", "%2Fparity")) {
          val (_, body) = get("/report-bug?from=$path%3Fsession%3Dcompose-m3")
          assertTrue(body.contains("design-artifacts/compose-m3"), "$path: $body")
          assertTrue(body.contains("<th scope=\"row\">Design system</th>"), "$path: $body")
        }
      }

      test("a percent-escaped session is decoded before it is looked up") {
        // `ServeWeb.queryString` percent-encodes the session key (`a%2Fb`); lookup must decode it.
        registry.register("rev/one", host = bundle("rev/one", listOf("Blue")), pinned = true)
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fp%2FBlue%3Fsession%3Drev%252Fone")
        assertTrue(body.contains("<th scope=\"row\">Preview</th>"), body)
        assertTrue(body.contains("Blue"), body)
      }

      test("an off-origin from is refused rather than echoed into the page or the report") {
        server = newServer(public = true, token = "unused")
        val (code, body) = get("/report-bug?from=https%3A%2F%2Fevil.example%2Fphish")
        assertEquals(200, code)
        assertFalse(body.contains("evil.example"), body)
      }

      test("a from naming a preview this server does not have contributes no preview row") {
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fnot-a-preview")
        // The path itself is a legitimate fact — that IS where the visitor was — so it is reported.
        // What must not appear is a Preview row or a render link claiming the id resolved.
        assertFalse(body.contains("<th scope=\"row\">Preview</th>"), body)
        assertFalse(body.contains("render/not-a-preview.png"), body)
        // The system is real, so it survives.
        assertTrue(body.contains("<th scope=\"row\">Design system</th>"), body)
      }

      test("the route is gated like status on a private server") {
        server = newServer(public = false, token = "s3cret")
        assertEquals(404, get("/report-bug").first)
        assertEquals(200, get("/report-bug", token = "s3cret").first)
      }

      test("a gated report keeps the token out of the issue body but not out of the thumbnail") {
        server = newServer(public = false, token = "s3cret")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled", token = "s3cret")
        // The hidden `body` input is what gets posted publicly; the token must not be in it.
        val issueBody = body.substringAfter("id=\"cp-bug-body\"").substringBefore(">")
        assertFalse(issueBody.contains("s3cret"), issueBody)
        // The thumbnail is fetched by the visitor's own browser against this gated server, so it
        // does
        // carry the token — otherwise the page proving "this is what I saw" shows a broken image.
        assertTrue(body.contains("/compose-m3/render/button-filled.png?token=s3cret"), body)
      }

      test("every page offers the affordance, and the report page itself does not") {
        server = newServer(public = true, token = "unused")
        assertTrue(get("/").second.contains("class=\"cp-report-bug\""), "front door")
        assertTrue(get("/status").second.contains("class=\"cp-report-bug\""), "status")
        assertTrue(
          get("/compose-m3/").second.contains("class=\"cp-report-bug\""),
          "catalog landing",
        )
        assertFalse(
          get("/report-bug").second.contains("class=\"cp-report-bug\""),
          "the report page is where the footer entry leads",
        )
      }

      test(
        "the floating launcher rides every page, names both trackers, and is absent where it leads",
      ) {
        server = newServer(public = true, token = "unused")
        for (path in listOf("/", "/status", "/compose-m3/", "/compose-m3/p/button-filled")) {
          val body = get(path).second
          assertTrue(body.contains("class=\"cp-fab\""), "$path: no launcher")
          // The whole point of the panel: the two destinations, told apart before the choice.
          assertTrue(body.contains("cp-fab-catalog"), "$path: no catalog half")
          assertTrue(body.contains("preview server</strong>"), "$path: no server half")
          assertTrue(
            body.contains("<code>yschimke/compose-preview-server</code>"),
            "$path: unnamed repo",
          )
          // The capture controls ship hidden; `report-capture.js` unhides them only where the
          // browser
          // can actually grab a frame.
          assertTrue(body.contains("<div class=\"cp-shot\" hidden>"), "$path: capture not hidden")
          assertTrue(body.contains("data-cp-capture=\"element\""), "$path: no element mode")
        }
        assertFalse(
          get("/report-bug").second.contains("class=\"cp-fab\""),
          "the launcher is a button back to the page you are already on",
        )
      }

      test("the report page carries the mount its captures arrive in") {
        // They travel in `sessionStorage` from the page being reported; the page renders whatever
        // came.
        server = newServer(public = true, token = "unused")
        val body = get("/report-bug").second
        assertTrue(body.contains("class=\"cp-shots\""), body)
        assertTrue(body.contains("report-capture.js"), body)
      }

      test("a host that cannot host a capture says the picture has to be pasted") {
        // On an open host the image lane admits nobody, so the page must not promise automatic
        // embedding and must say to paste before submit (see #556).
        server = newServer(public = true, token = "unused")
        val body = get("/report-bug").second
        assertFalse(body.contains("embedded in the report automatically"), body)
        assertTrue(body.contains("does not host captures"), body)
        assertTrue(body.contains("puts your newest capture on the clipboard"), body)
        // The mount is still there, and so is Mark up: what changed is what the page claims will
        // happen to the picture, not whether one can be taken.
        assertTrue(body.contains("class=\"cp-shots\""), body)
        assertTrue(body.contains("<strong>Mark up</strong>"), body)
      }

      test("a host that does admit the reporter still promises the embed") {
        // The other half of the pair above: where the lane answers, hosting is what happens and the
        // clipboard is the fallback, so the page must not talk the reporter into a manual paste.
        val page =
          ServeWeb.bugReportPage(
            report =
              ServeWeb.BugReport(
                action = ServeBugReport.action(),
                body = "### Screenshot\n\n",
                bodyTemplate = "### Screenshot\n\n",
                repo = ServeBugReport.REPO,
              ),
            sections = emptyList(),
            canUploadCaptures = true,
          )
        assertTrue(page.contains("uploaded to this preview server"), page)
        assertFalse(page.contains("does not host captures"), page)
      }

      test("a signed-in-only reported page asks before uploading captures") {
        // Captures are anonymously readable and linked publicly, so a page needing sign-in requires
        // an
        // explicit opt-in.
        val page =
          ServeWeb.bugReportPage(
            report =
              ServeWeb.BugReport(
                action = ServeBugReport.action(),
                body = "### Screenshot\n\n",
                bodyTemplate = "### Screenshot\n\n",
                repo = ServeBugReport.REPO,
              ),
            sections = emptyList(),
            canUploadCaptures = true,
            privateCaptures = true,
          )
        assertTrue(page.contains("data-cp-capture-scope=\"private\""), page)
        assertTrue(page.contains("are <strong>not</strong> uploaded unless you tick"), page)
        assertFalse(page.contains("uploaded to this preview server"), page)
      }

      test("only a public host's catalog pages keep the automatic capture upload") {
        server = newServer(public = true, token = "unused")
        val (_, catalog) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled")
        assertFalse(catalog.contains("data-cp-capture-scope"), catalog)
        val (_, builder) = get("/report-bug?from=%2Fui-builder%2Fdesigns")
        assertTrue(builder.contains("data-cp-capture-scope=\"private\""), builder)
        val (_, admin) = get("/report-bug?from=%2Fadmin%2Fui-builder")
        assertTrue(admin.contains("data-cp-capture-scope=\"private\""), admin)
        server?.stop()
        server = newServer(public = false, token = "secret")
        val (_, gated) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled", token = "secret")
        assertTrue(gated.contains("data-cp-capture-scope=\"private\""), gated)
      }

      test(
        "a report from a browser-composed view says which view, and labels the render as the base one",
      ) {
        // The motion lane composes its own view with no second image, so the render is labelled as
        // the
        // base one.
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled%3Fmode%3Dmotion")
        assertTrue(body.contains("<th scope=\"row\">View</th>"), body)
        assertTrue(body.contains("motion playback"), body)
        assertTrue(body.contains("The base render of that preview"), body)
        assertFalse(body.contains("/compose-m3/reference/"), body)
      }

      test("a report from the focused comparison carries the pair that page draws") {
        // The path names the page and the query the reference, so the report shows both panels.
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fcompare%2Fbutton-filled")
        // The page previews both panels…
        assertTrue(body.contains("The pair you were comparing"), body)
        assertTrue(body.contains("/compose-m3/render/button-filled.png"), body)
        assertTrue(body.contains("/compose-m3/reference/button-figma.png"), body)
        // …and so does the markdown it will file. A loopback host is not reachable by GitHub's camo
        // proxy, so both arrive as links rather than images — the pair, either way.
        assertTrue(body.contains("[PNG at these settings]"), body)
        assertTrue(body.contains("[Design reference PNG]"), body)
      }

      test("the spec lane's pair is offered too, since that lane puts the reference on the stage") {
        server = newServer(public = true, token = "unused")
        val (_, body) =
          get(
            "/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled%3Fmode%3Dspec%26specView%3Dtriptych",
          )
        assertTrue(body.contains("design spec (triptych)"), body)
        assertTrue(body.contains("The pair you were comparing"), body)
        assertTrue(body.contains("/compose-m3/reference/button-figma.png"), body)
      }

      test("a reference the comparison never drew is not invented for the report") {
        // An unknown `?reference=` is the comparison's own 404, so it must not fall back to the
        // first.
        server = newServer(public = true, token = "unused")
        val (_, body) =
          get("/report-bug?from=%2Fcompose-m3%2Fcompare%2Fbutton-filled%3Freference%3Dno-such-ref")
        assertTrue(body.contains("The base render of that preview"), body)
        assertFalse(body.contains("/compose-m3/reference/"), body)
      }

      test("a plain viewer keeps the single render even where the catalog has a reference") {
        server = newServer(public = true, token = "unused")
        val (_, body) = get("/report-bug?from=%2Fcompose-m3%2Fp%2Fbutton-filled")
        assertTrue(body.contains("The base render of that preview"), body)
        assertFalse(body.contains("/compose-m3/reference/"), body)
      }
    }
}

private fun png(): ByteArray =
  ByteArrayOutputStream()
    .also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it) }
    .toByteArray()

private fun bundle(label: String, previewIds: List<String>): ServeBundleHost {
  // A session id may legitimately contain `/` (an on-demand revision), which is not legal in a
  // temp-directory prefix — the id is the session key, not a filename.
  val dir =
    Files.createTempDirectory("bugreport-${label.replace('/', '-')}").toFile().also {
      it.deleteOnExit()
    }
  File(dir, "index.html").writeText("<html></html>")
  File(dir, "previews").apply { mkdirs() }
  previewIds.forEach { File(dir, "previews/$it.png").writeBytes(png()) }
  // A design reference for the first preview, giving this catalog a focused comparison and spec
  // lane.
  File(dir, "references").apply { mkdirs() }
  File(dir, "references/button.png").writeBytes(png())
  File(dir, "references/index.json")
    .writeText(
      """
        {"schema":"compose-preview-references/v1","references":[{
           "id":"button-figma","previewId":"${previewIds.first()}","label":"Figma button",
           "raster":{"path":"references/button.png","width":2,"height":2},
           "source":{"provider":"figma"}}]}
        """
        .trimIndent(),
    )
  return ServeBundleHost(
    dir,
    label = label,
    title = "Compose Material 3",
    provenance =
      ServeWeb.CatalogProvenance(
        repo = "yschimke/compose-ai-tools",
        branch = "design-artifacts/compose-m3",
        toolVersion = "0.16.54",
      ),
    declaredBaked = previewIds,
  )
}
