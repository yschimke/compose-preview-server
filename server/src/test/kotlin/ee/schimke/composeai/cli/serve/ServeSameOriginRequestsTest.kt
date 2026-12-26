package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Which pages may change state with this host's session cookie: only pages on this host, never a
 * sibling host of the same site, even one this server also answers for.
 */
val ServeSameOriginRequestsTest by testSuite {
  testFixture {
    object {
      val client = OkHttpClient()

      var stop: (() -> Unit)? = null

      fun tearDown() {
        stop?.invoke()
      }

      fun serve(trustForwardedHeaders: Boolean = false): Int {
        val engine =
          embeddedServer(CIO, host = "127.0.0.1", port = 0) {
              routing {
                post("/write") {
                  val foreign =
                    ServeSameOriginRequests.isForeignSessionRequest(call, trustForwardedHeaders)
                  call.respondText(if (foreign) "foreign" else "same")
                }
              }
            }
            .also { it.start(wait = false) }
        stop = { engine.stop(0, 0) }
        return runBlocking { engine.engine.resolvedConnectors().first().port }
      }

      fun post(
        port: Int,
        origin: String? = null,
        fetchSite: String? = null,
        host: String = "preview.coo.ee",
        forwardedHost: String? = null,
        token: String? = null,
      ): String =
        client
          .newCall(
            Request.Builder()
              .url("http://127.0.0.1:$port/write")
              .header("Host", host)
              .header("Cookie", "${ServeSameOriginRequests.HOST_SESSION_COOKIE}=signed")
              .apply {
                origin?.let { header("Origin", it) }
                fetchSite?.let { header("Sec-Fetch-Site", it) }
                forwardedHost?.let { header("X-Forwarded-Host", it) }
                token?.let { header(ServeHttpServer.TOKEN_HEADER, it) }
              }
              .post("{}".toRequestBody())
              .build(),
          )
          .execute()
          .use { it.body.string() }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("a page on this host is same-origin") {
        val port = serve()
        assertEquals("same", post(port, origin = "https://preview.coo.ee"))
        assertEquals("same", post(port, fetchSite = "same-origin"))
      }

      test("a sibling host of the same site is not, even one this server serves") {
        val port = serve()
        // A page on ha.coo.ee (or ui.coo.ee, or a catalog site host) posting to preview.coo.ee: the
        // browser attaches preview.coo.ee's own cookie, since the hosts are one site.
        assertEquals("foreign", post(port, origin = "https://ha.coo.ee", fetchSite = "same-site"))
        assertEquals("foreign", post(port, origin = "https://m3.preview.coo.ee"))
        assertEquals(
          "foreign",
          post(port, origin = "https://attacker.example", fetchSite = "cross-site"),
        )
        assertEquals("foreign", post(port, origin = "null"))
      }

      test("the proxy's forwarded host counts as this host only when proxy headers are trusted") {
        val untrustedPort = serve(trustForwardedHeaders = false)
        assertEquals(
          "foreign",
          post(
            untrustedPort,
            origin = "https://ui.coo.ee",
            host = "ui-builder:8080",
            forwardedHost = "ui.coo.ee",
          ),
        )
        stop?.invoke()
        val trustedPort = serve(trustForwardedHeaders = true)
        assertEquals(
          "same",
          post(
            trustedPort,
            origin = "https://ui.coo.ee",
            host = "ui-builder:8080",
            forwardedHost = "ui.coo.ee",
          ),
        )
      }

      test("a request with no browser headers, or a header credential, is not judged") {
        val port = serve()
        assertEquals("same", post(port))
        assertEquals(
          "same",
          post(port, origin = "https://ha.coo.ee", token = "operator-token"),
          "a header credential is a machine client, not the ambient cookie",
        )
      }
    }
}
