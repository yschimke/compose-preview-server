package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.service.FileUiBuilderStateStorage
import ee.schimke.composeai.uibuilder.service.PersistentUiBuilderService
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * The UI builder at the ROOT of its own host (`--ui-builder-host-root`): `ui.coo.ee/` is the
 * editor's home and `ui.coo.ee/<design>` a design, while every server route keeps its meaning there
 * and every other host is untouched. See `ServeUiBuilderHostRoot.kt`.
 *
 * The host is chosen the way production chooses it — Caddy's `X-Forwarded-Host`, trusted — so one
 * server answers as the builder host and as `preview.coo.ee` in the same test.
 */
val ServeUiBuilderHostRootTest by testSuite {
  testFixture {
    object {
      val servers = mutableListOf<ServeHttpServer>()

      fun stop() {
        servers.forEach { runCatching { it.stop() } }
      }

      fun server(
        rooted: Boolean = true,
        bundle: File = bundle(),
        projects: Boolean = false,
      ): ServeHttpServer =
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = "unused-in-public",
            sessions = ServeSessionRegistry(open = { null }),
            defaultSessionId = "none",
            isPublic = true,
            trustForwardedFor = true,
            uiBuilderDir = bundle,
            uiBuilderHost = BUILDER,
            uiBuilderStartUrl = START,
            cliStartUrl = CLI_START,
            uiBuilderHostRoot = rooted,
            uiBuilderService =
              if (projects)
                PersistentUiBuilderService(
                  storage = FileUiBuilderStateStorage(bundle.toPath().resolve("state")),
                  catalogs = benchmarkCatalogExecutor(catalogSystemIds = setOf("m3-catalog")),
                  exporter = { error("this test never exports") },
                )
              else null,
            uiBuilderProjectStore =
              if (projects) ServeUiBuilderProjectStore(bundle.toPath().resolve("projects"))
              else null,
            uiBuilderAuthorization =
              if (projects)
                ServeUiBuilderAuthorization { _, _, _ -> UiBuilderAuthorizationDecision.Missing }
              else null,
          )
          .also {
            it.start()
            servers += it
          }

      val client = OkHttpClient.Builder().followRedirects(false).build()

      fun ServeHttpServer.call(
        path: String,
        host: String?,
        html: Boolean = true,
        method: String = "GET",
        etag: String? = null,
      ): Response {
        val builder = Request.Builder().url("http://127.0.0.1:$port$path")
        if (host != null) builder.header("X-Forwarded-Host", host)
        if (html) builder.header("Accept", "text/html,application/xhtml+xml")
        if (etag != null) builder.header("If-None-Match", etag)
        if (method == "POST")
          builder.post("".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
        return client.newCall(builder.build()).execute()
      }

      fun ServeHttpServer.shell(path: String, host: String?): String =
        call(path, host).use { response ->
          assertEquals(200, response.code, "$host$path")
          response.body.string().also {
            assertTrue("app.mjs" in it, "$host$path should be the shell: $it")
          }
        }
    }
  }
    .closeWith { stop() }
    .asContextForEach {
      test(
        "root offline shares the notification worker only with a capable editor on its own host",
      ) {
        val dir = bundle()
        File(dir, ServeUiBuilderEditor.MANIFEST_FILE)
          .writeText(
            """{"version":"$UI_BUILDER_BASE_PATH_MIN_EDITOR","serverApi":2,"rootOffline":1}""",
          )
        server(bundle = dir).call("/push-sw.js", BUILDER).use {
          assertFalse("importScripts" in it.body.string(), "the declared worker must exist")
        }
        File(dir, "ui-builder-sw.js").writeText("self.addEventListener('fetch', () => {})")
        val server = server(bundle = dir)
        server.call("/", BUILDER).use {
          assertTrue(
            "name=\"ui-builder-offline-worker\" content=\"/push-sw.js\"" in it.body.string(),
          )
        }
        val rootEtag =
          server.call("/push-sw.js", BUILDER).use {
            assertEquals(200, it.code)
            assertEquals("no-cache", it.header("Cache-Control"))
            assertEquals("/", it.header("Service-Worker-Allowed"))
            val body = it.body.string()
            assertTrue("notificationclick" in body)
            assertTrue("importScripts('/ui-builder/ui-builder-sw.js')" in body)
            val config =
              kotlinx.serialization.json.Json.parseToJsonElement(
                  body.substringAfter("self.composeUiBuilderOffline = ").substringBefore(";\n"),
                )
                .jsonObject
            assertEquals("/ui-builder/", config.getValue("assetBase").jsonPrimitive.content)
            assertEquals(
              ServeSites.RESERVED_SYSTEMS,
              config
                .getValue("reservedPaths")
                .jsonArray
                .map { value -> value.jsonPrimitive.content }
                .toSet(),
            )
            it.header("ETag")
          }
        server.call("/push-sw.js", BUILDER, etag = rootEtag).use { assertEquals(304, it.code) }
        File(dir, "app.mjs").appendText("; export const updated = true")
        server(bundle = dir).call("/push-sw.js", BUILDER, etag = rootEtag).use {
          assertEquals(200, it.code, "an editor-only update must invalidate the shared worker")
          assertFalse(rootEtag == it.header("ETag"))
          assertEquals(ServeHttpServer.contentEtag(it.body.bytes()), it.header("ETag"))
        }
        server.call("/push-sw.js", OTHER).use {
          val body = it.body.string()
          assertTrue("notificationclick" in body)
          assertFalse("importScripts" in body)
          assertFalse(rootEtag == it.header("ETag"))
        }
        server(bundle = bundle()).call("/", BUILDER).use {
          assertFalse("ui-builder-offline-worker" in it.body.string())
        }
        server(bundle = bundle()).call("/push-sw.js", BUILDER).use {
          assertFalse("importScripts" in it.body.string())
        }
      }

      test(
        "the project workspace follows the rooted host instead of opening a design called projects",
      ) {
        val server = server(projects = true)
        val query = "?project=app&design=login"
        server.call("/ui-builder/projects$query", BUILDER).use {
          assertEquals(302, it.code)
          assertEquals("/projects$query", it.header("Location"))
        }
        for ((path, host) in
          listOf("/projects$query" to BUILDER, "/ui-builder/projects$query" to OTHER)) {
          server.call(path, host).use {
            assertEquals(200, it.code)
            assertTrue("<title>UI Builder projects</title>" in it.body!!.string())
            assertEquals("no-store", it.header("Cache-Control"))
          }
        }
        assertFalse(
          server.call("/projects", OTHER).use {
            "<title>UI Builder projects</title>" in it.body!!.string()
          },
        )
        assertTrue(server(projects = false).call("/projects", BUILDER).isShell())
      }

      test("the builder host's root and a design path are the editor, telling it its base path") {
        val server = server()

        val home = server.shell("/", BUILDER)
        assertTrue(BASE_PATH_META in home, "the rooted shell names its base path: $home")
        val design = server.shell("/my-design", BUILDER)
        assertTrue(BASE_PATH_META in design, design)
        // The shell's assets stay on the immutable, prefixed bundle path — they load from any page
        // URL.
        assertTrue(Regex("""src="/ui-builder/v/[^/"]+/app\.mjs"""").containsMatchIn(design), design)
      }

      test("the builder host keeps every server route at its own path") {
        val server = server()

        // The same answer as on any other host, byte for byte where there is a body: a carved-out
        // route never reaches the rooted builder routes.
        for (path in listOf("/healthz", "/version", "/robots.txt", "/api/ui-builder/v1/catalogs")) {
          val elsewhere = server.call(path, OTHER, html = false).use { it.code to it.body.string() }
          val onBuilder =
            server.call(path, BUILDER, html = false).use { it.code to it.body.string() }
          assertEquals(elsewhere, onBuilder, "$path must not change meaning on the builder host")
          assertFalse("app.mjs" in onBuilder.second, "$path is not the editor shell")
        }
        // `/start` is the builder host's guide, as before; every other host's is the CLI's.
        server.call("/start", BUILDER).use { response ->
          assertEquals(302, response.code)
          assertEquals(START, response.header("Location"))
        }
        server.call("/start", OTHER).use { response ->
          assertEquals(302, response.code)
          assertEquals(CLI_START, response.header("Location"))
        }
      }

      test("a legacy ui-builder page is redirected to its rooted URL, on navigation only") {
        val server = server()

        server.call("/ui-builder/my-design?node=n1", BUILDER).use { response ->
          assertEquals(302, response.code)
          assertEquals("/my-design?node=n1", response.header("Location"))
        }
        server.call("/ui-builder/", BUILDER).use { response ->
          assertEquals(302, response.code)
          assertEquals("/", response.header("Location"))
        }
        // Not a navigation: a fetch, an older editor's asset load, a form POST — served where it
        // is.
        assertTrue(server.call("/ui-builder/my-design", BUILDER, html = false).isShell())
        server.call("/ui-builder/designs", BUILDER, method = "POST").use { response ->
          assertTrue(
            response.code != 302 || response.header("Location") != "/designs",
            "a POST is never moved",
          )
        }
        // The versioned bundle is an asset, whatever the Accept header says.
        val version =
          Regex("""/ui-builder/v/([^/"]+)/app\.mjs""")
            .find(server.shell("/", BUILDER))!!
            .groupValues[1]
        server.call("/ui-builder/v/$version/app.mjs", BUILDER).use { assertEquals(200, it.code) }
        // A design named after a server route has no rooted URL, so it is left alone.
        assertTrue(server.call("/ui-builder/api", BUILDER).isShell())
      }

      test("a rooted page carries exactly the headers of its ui-builder form") {
        val server = server()

        // ui.coo.ee shipped the rooted editor under a plain page's policy, `script-src 'self'
        // 'unsafe-inline'`, and the editor died compiling its Wasm. The rooted page is the same
        // page,
        // so its whole header set — the CSP above all — must be the prefixed form's.
        for ((rooted, prefixed) in
          listOf("/" to "/ui-builder/", "/my-design" to "/ui-builder/my-design")) {
          val onRoot = server.call(rooted, BUILDER).pageHeaders()
          val elsewhere = server.call(prefixed, OTHER).pageHeaders()
          val csp = onRoot[ServePagePolicy.HEADER] ?: error("$rooted has no CSP")
          assertTrue(
            "'wasm-unsafe-eval'" in csp,
            "$rooted must be able to compile the editor: $csp",
          )
          assertFalse(
            "openrouter" in csp,
            "$rooted should not admit OpenRouter in connect-src: $csp",
          )
          assertEquals(elsewhere, onRoot, "$rooted on the builder host vs $prefixed elsewhere")
        }
      }

      test("a carved-out route on the builder host keeps its own policy") {
        val server = server()

        // `/api/…` is the server's, not a builder page: whatever policy it has elsewhere, it has
        // here.
        val path = "/api/ui-builder/v1/catalogs"
        assertEquals(
          server.call(path, OTHER, html = false).pageHeaders()[ServePagePolicy.HEADER],
          server.call(path, BUILDER, html = false).pageHeaders()[ServePagePolicy.HEADER],
        )
      }

      // ui.coo.ee turned root mode on while serving editor 3.103.0, which hard-codes
      // `/ui-builder/`.
      for (editor in listOf("3.103.0", null)) {
        test("an editor that cannot read its base path keeps the host on ui-builder: $editor") {
          val server = server(bundle = bundle(editor))
          server.call("/", BUILDER).use { response ->
            assertEquals(302, response.code, "editor $editor")
            assertEquals("/ui-builder/", response.header("Location"))
          }
          assertFalse(server.call("/my-design", BUILDER).isShell(), "editor $editor")
          server.call("/ui-builder/my-design", BUILDER).use {
            assertEquals(200, it.code, "editor $editor: no redirect to a root it cannot serve")
          }
        }
      }

      test("editor versions are compared by their release line") {
        assertTrue(editorVersionAtLeast("3.104.0", "3.104.0"))
        assertTrue(editorVersionAtLeast("3.104.0-SNAPSHOT", "3.104.0"))
        assertTrue(editorVersionAtLeast("3.110.2", "3.104.0"))
        assertTrue(editorVersionAtLeast("4.0.0", "3.104.0"))
        assertFalse(editorVersionAtLeast("3.103.9", "3.104.0"))
        assertFalse(editorVersionAtLeast("3.99.0", "3.104.0"))
        assertFalse(editorVersionAtLeast("not-a-version", "3.104.0"))
        assertNull(uiBuilderRootEditorProblem(bundle("3.104.0")))
        assertTrue(uiBuilderRootEditorProblem(bundle("3.103.0"))!!.contains("3.103.0"))
      }

      test("every other host is unchanged") {
        val server = server()

        assertFalse(server.call("/", OTHER).isShell(), "preview.coo.ee's root is its landing page")
        assertFalse(server.call("/my-design", OTHER).isShell(), "a bare id is a catalog id there")
        val prefixed = server.shell("/ui-builder/my-design", OTHER)
        assertFalse(BASE_PATH_META in prefixed, "only the rooted host names a base path: $prefixed")
        server.call("/ui-builder/my-design", OTHER).use {
          assertEquals(200, it.code, "no redirect")
        }
      }

      test("without root mode the builder host keeps the ui-builder prefix") {
        val server = server(rooted = false)

        server.call("/", BUILDER).use { response ->
          assertEquals(302, response.code)
          assertEquals("/ui-builder/", response.header("Location"))
        }
        assertFalse(server.call("/my-design", BUILDER).isShell())
        val prefixed = server.shell("/ui-builder/my-design", BUILDER)
        assertFalse(BASE_PATH_META in prefixed, prefixed)
      }

      test("the legacy redirect target is same-origin and only for pages") {
        fun redirect(
          path: String,
          method: String = "GET",
          accept: String? = "text/html",
          query: String = "",
        ) = uiBuilderRootRedirect(method, path, query, accept)

        assertEquals("/d1", redirect("/ui-builder/d1"))
        assertEquals("/d1/history", redirect("/ui-builder/d1/history"))
        assertEquals("/designs?folder=x", redirect("/ui-builder/designs", query = "folder=x"))
        assertEquals("/", redirect("/ui-builder"))
        // Never a protocol-relative URL to another origin.
        assertEquals("/evil.example", redirect("/ui-builder//evil.example"))
        assertNull(redirect("/ui-builder/d1", method = "POST"))
        assertNull(redirect("/ui-builder/d1", accept = "application/json"))
        assertNull(redirect("/ui-builder/d1", accept = null))
        assertNull(redirect("/ui-builder/v/abc/app.mjs"))
        assertNull(redirect("/ui-builder/runtime/r1/index.js"))
        assertNull(redirect("/ui-builder/ui-builder-sw.js"))
        assertNull(redirect("/ui-builder/api"), "a reserved id has no rooted URL")
        assertNull(redirect("/ui-builderx/d1"))
        assertNull(redirect("/p/x"))
      }
    }
}

private const val BUILDER = "ui.coo.ee"

private const val OTHER = "preview.coo.ee"

private const val START = "https://yschimke.github.io/compose-ui-builder/"

private const val CLI_START = "https://yschimke.github.io/compose-ai-tools/"

private const val SHELL =
  """<html><head></head><body><script type="module" src="app.mjs"></script></body></html>"""

private const val BASE_PATH_META = """<meta name="ui-builder-base-path" content="/">"""

private fun bundle(editorVersion: String? = UI_BUILDER_BASE_PATH_MIN_EDITOR): File =
  Files.createTempDirectory("ui-builder-bundle").toFile().also { dir ->
    dir.deleteOnExit()
    File(dir, "index.html").writeText(SHELL)
    File(dir, "app.mjs").writeText("export const a = 1")
    if (editorVersion != null) {
      File(dir, ServeUiBuilderEditor.MANIFEST_FILE)
        .writeText(
          """{"schema":"${ServeUiBuilderEditor.MANIFEST_SCHEMA}","version":"$editorVersion",""" +
            """"serverApi":1}""",
        )
    }
  }

private fun Response.isShell(): Boolean = use { code == 200 && "app.mjs" in body.string() }

/**
 * Every response header but the ones that legitimately differ: the date, and the entity tag — the
 * rooted shell's body adds the base-path `<meta>`, so it is a different entity.
 */
private fun Response.pageHeaders(): Map<String, String> = use { response ->
  response.headers
    .names()
    .filterNot { it.equals("Date", true) || it.equals("ETag", true) }
    .associateWith { response.headers(it).joinToString(", ") }
    .toSortedMap(String.CASE_INSENSITIVE_ORDER)
}
