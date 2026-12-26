package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import io.ktor.http.ContentType
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * [ServePagePolicy.install] on a running server: an SVG opened as a document must not run script
 * with this origin, whoever wrote it.
 */
val ServePagePolicySvgTest by testSuite {
  testFixture {
    object {
      val client = OkHttpClient()

      var stop: (() -> Unit)? = null

      fun tearDown() {
        stop?.invoke()
      }

      fun serve(): Int {
        val engine =
          embeddedServer(CIO, host = "127.0.0.1", port = 0) {
              ServePagePolicy.install(this) { emptyList() }
              routing {
                get("/render/x.svg") {
                  call.respondText(
                    "<svg xmlns=\"http://www.w3.org/2000/svg\"/>",
                    ContentType.Image.SVG,
                  )
                }
                get("/own.svg") {
                  call.response.header(ServePagePolicy.HEADER, "default-src 'none'")
                  call.respondText(
                    "<svg xmlns=\"http://www.w3.org/2000/svg\"/>",
                    ContentType.Image.SVG,
                  )
                }
                get("/page") {
                  call.respondText("<!doctype html><p>hi</p>", ContentType.Text.Html)
                }
                get("/data.json") { call.respondText("{}", ContentType.Application.Json) }
              }
            }
            .also { it.start(wait = false) }
        stop = { engine.stop(0, 0) }
        return runBlocking { engine.engine.resolvedConnectors().first().port }
      }

      fun header(port: Int, path: String): String? =
        client.newCall(Request.Builder().url("http://127.0.0.1:$port$path").build()).execute().use {
          assertEquals(200, it.code, path)
          it.header(ServePagePolicy.HEADER)
        }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("every SVG response is sandboxed and keeps only what a render draws with") {
        val port = serve()
        val policy = header(port, "/render/x.svg")
        assertEquals(ServePagePolicy.SVG_POLICY, policy)
        val directives = policy!!.split(';').map { it.trim() }
        assertTrue("sandbox" in directives, policy)
        assertTrue(directives.none { it.startsWith("script-src") }, policy)
        assertTrue("default-src 'none'" in directives, policy)
      }

      test("a route that sets its own policy keeps it") {
        val port = serve()
        assertEquals("default-src 'none'", header(port, "/own.svg"))
      }

      test("HTML keeps its page policy and other types get none") {
        val port = serve()
        val html = header(port, "/page")
        assertTrue(html != null && html.contains("frame-ancestors"), html.toString())
        assertTrue(html != ServePagePolicy.SVG_POLICY, html)
        assertNull(header(port, "/data.json"))
      }
    }
}
