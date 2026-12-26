package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantScope
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * The browse token as a cookie ([ServeBrowseCookie]): a browser page load carrying `?token=` is
 * traded for the cookie and redirected without it, the cookie alone then passes the token gate and
 * yields token-free links, and a machine client presenting the token in a header or query is
 * answered exactly as before.
 */
val ServeBrowseCookieTest by testSuite {
  testFixture {
    object {
        lateinit var registry: ServeSessionRegistry

        lateinit var server: ServeHttpServer

        val grants = ServeAgentGrantStore(maxScope = AgentGrantScope.PREVIEW)

        val client = OkHttpClient.Builder().followRedirects(false).build()

        fun setUp() {
          val appDir =
            Files.createTempDirectory("serve-browse-cookie").toFile().also { it.deleteOnExit() }
          File(appDir, "index.html").writeText("<!doctype html><script src=app.js></script>")
          File(appDir, "app.js").writeText("window.started = true")
          registry = ServeSessionRegistry(open = { null })
          server =
            ServeHttpServer(
                host = "127.0.0.1",
                requestedPort = 0,
                token = TOKEN,
                sessions = registry,
                defaultSessionId = "local",
                wasmCatalogs = mapOf("local" to appDir),
                privateWasmCatalogs = setOf("local"),
                agentGrants = grants,
              )
              .also { it.start() }
        }

        fun tearDown() {
          server.stop()
          registry.close()
        }

        fun <T> get(
          path: String,
          vararg headers: Pair<String, String>,
          read: (Response) -> T,
        ): T {
          val builder = Request.Builder().url("http://127.0.0.1:${server.port}$path")
          headers.forEach { (name, value) -> builder.header(name, value) }
          return client.newCall(builder.build()).execute().use(read)
        }

        val browserPage = arrayOf("Accept" to "text/html,application/xhtml+xml")
      }
      .apply { setUp() }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("a browser page load trades the query token for a cookie and a clean URL") {
        get("/status?a=1&token=$TOKEN&b=2", *browserPage) { response ->
          assertEquals(302, response.code)
          assertEquals("/status?a=1&b=2", response.header("Location"))
          val setCookie = response.headers("Set-Cookie").single { it.startsWith("cp_browse=") }
          assertFalse(setCookie.contains(TOKEN), "the cookie holds a derived value: $setCookie")
          assertTrue(setCookie.contains("HttpOnly"), setCookie)
          assertTrue(setCookie.contains("SameSite=Lax"), setCookie)
          assertTrue(setCookie.contains("Path=/"), setCookie)
        }
        // Fetch metadata says the same thing a modern browser means by it.
        get(
          "/status?token=$TOKEN",
          "Sec-Fetch-Mode" to "navigate",
          "Sec-Fetch-Dest" to "document",
        ) { response ->
          assertEquals(302, response.code)
          assertEquals("/status", response.header("Location"))
        }
      }

      /**
       * Behind a TLS-terminating proxy (Caddy, `X-Forwarded-Proto: https`), the cookies are
       * `Secure` and named `__Host-`, and only that name is read: a sibling host under the same
       * parent domain (sim.coo.ee beside preview.coo.ee) can set `cp_browse` or `cp_agent_grant`
       * with `Domain=coo.ee`, but never a `__Host-` cookie.
       */
      test("over HTTPS the browse and grant cookies are __Host- cookies, and only those are read") {
        val appDir =
          Files.createTempDirectory("serve-browse-https").toFile().also { it.deleteOnExit() }
        File(appDir, "index.html").writeText("<!doctype html>")
        val behindTls =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = TOKEN,
              sessions = registry,
              defaultSessionId = "local",
              wasmCatalogs = mapOf("local" to appDir),
              privateWasmCatalogs = setOf("local"),
              agentGrants = grants,
              trustForwardedFor = true,
            )
            .also { it.start() }
        try {
          fun call(path: String, vararg headers: Pair<String, String>): Response {
            val builder =
              Request.Builder()
                .url("http://127.0.0.1:${behindTls.port}$path")
                .header("X-Forwarded-Proto", "https")
            headers.forEach { (name, value) -> builder.header(name, value) }
            return client.newCall(builder.build()).execute()
          }
          call("/status?token=$TOKEN", *browserPage).use { response ->
            assertEquals(302, response.code)
            val set = response.headers("Set-Cookie")
            val hostCookie = set.single { it.startsWith("${ServeBrowseCookie.HOST_NAME}=") }
            assertTrue(hostCookie.contains("Secure"), hostCookie)
            assertTrue(hostCookie.contains("Path=/"), hostCookie)
            assertFalse(hostCookie.contains("Domain", ignoreCase = true), hostCookie)
            // The plain name from before is expired, not left beside it.
            assertTrue(set.any { it.startsWith("cp_browse=;") && it.contains("Max-Age=0") }, "$set")
          }
          val value = ServeBrowseCookie.value(TOKEN)
          call("/status", *browserPage, "Cookie" to "${ServeBrowseCookie.HOST_NAME}=$value").use {
            assertEquals(200, it.code)
          }
          // The same value under the plain name, as a sibling host could plant it: not read.
          call("/status", *browserPage, "Cookie" to "${ServeBrowseCookie.NAME}=$value").use {
            assertEquals(404, it.code)
          }
          // A grant link is traded for a __Host- grant cookie too.
          val request =
            requireNotNull(
              grants.openRequest(
                label = "https grant",
                client = "test",
                requestedScope = AgentGrantScope.PREVIEW,
                requestedTtlSeconds = 600,
              ),
            )
          val grant =
            requireNotNull(
              grants.approve(
                request.id,
                approvedBy = "operator",
                scope = AgentGrantScope.PREVIEW,
                ttlSeconds = 600,
              ),
            )
          call("/status?token=${grant.token}", *browserPage).use { response ->
            assertEquals(302, response.code)
            val set = response.headers("Set-Cookie")
            val grantCookie = set.single { it.startsWith("${ServeAgentGrantCookie.HOST_NAME}=") }
            assertTrue(grantCookie.contains("Secure"), grantCookie)
            assertFalse(grantCookie.contains("Domain", ignoreCase = true), grantCookie)
            assertTrue(
              set.none { it.startsWith("${ServeAgentGrantCookie.NAME}=") && "Max-Age=0" !in it },
            )
          }
        } finally {
          behindTls.stop()
        }
      }

      test("cookie exchange redirects stay on this origin") {
        get("//attacker.example/?token=$TOKEN", *browserPage) { response ->
          assertEquals(302, response.code)
          assertEquals("/attacker.example/", response.header("Location"))
        }
        assertEquals(
          "/attacker.example",
          ServeBrowseCookie.localRedirectPath("/\\/attacker.example"),
        )
      }

      test("the cookie alone passes the gate and the page links carry no token") {
        val (code, body) = get("/status", *browserPage, cookie) { it.code to it.body.string() }
        assertEquals(200, code)
        assertFalse(body.contains("token="), "a cookie-authenticated page links without the token")
        assertEquals(404, get("/status", "Cookie" to "cp_browse=forged") { it.code })
        assertEquals(404, get("/status", "Cookie" to "cp_browse=$TOKEN") { it.code })
        assertEquals(404, get("/status") { it.code })
      }

      test("machine clients keep the header and query token unchanged") {
        get("/status", ServeHttpServer.TOKEN_HEADER to TOKEN) { response ->
          assertEquals(200, response.code)
          assertTrue(response.headers("Set-Cookie").none { it.startsWith("cp_browse=") })
        }
        // A query token on a request that is not a browser page load is answered in place, and the
        // page it gets still threads that token through its links.
        get("/status?token=$TOKEN") { response ->
          assertEquals(200, response.code)
          assertTrue(response.body.string().contains("token=$TOKEN"))
        }
        get("/status.json?token=$TOKEN", "Accept" to "application/json") {
          assertEquals(200, it.code)
        }
        // An embedded frame is not the top-level load the exchange is for.
        get(
          "/status?token=$TOKEN",
          "Sec-Fetch-Mode" to "navigate",
          "Sec-Fetch-Dest" to "iframe",
        ) {
          assertEquals(200, it.code)
        }
      }

      test("a wrong token is never exchanged") {
        get("/status?token=wrong", *browserPage) { response ->
          assertEquals(404, response.code)
          assertTrue(response.headers("Set-Cookie").none { it.startsWith("cp_browse=") })
        }
      }

      test("the private wasm route accepts the derived access segment and old token URLs") {
        val access = ServeBrowseCookie.wasmAccess(TOKEN)
        assertNotEquals(TOKEN, access)
        get("/wasm-private/$access/local/") {
          assertEquals(200, it.code)
          assertEquals("private, no-cache", it.header("Cache-Control"))
        }
        assertEquals(
          "window.started = true",
          get("/wasm-private/$access/local/app.js") { it.body.string() },
        )
        assertEquals(200, get("/wasm-private/$TOKEN/local/") { it.code })
        assertEquals(404, get("/wasm-private/${ServeBrowseCookie.value(TOKEN)}/local/") { it.code })
      }

      test("opaque iframe subresources use a grant-specific revocable path credential") {
        val request =
          requireNotNull(
            grants.openRequest(
              label = "browser wasm",
              client = "test",
              requestedScope = AgentGrantScope.PREVIEW,
              requestedTtlSeconds = 600,
            ),
          )
        val grant =
          requireNotNull(
            grants.approve(
              request.id,
              approvedBy = "operator",
              scope = AgentGrantScope.PREVIEW,
              ttlSeconds = 600,
            ),
          )
        val access = requireNotNull(grants.wasmCredentialFor(grant))
        assertNotEquals(grant.token, access)

        get("/wasm-private/$access/local/app.js") {
          assertEquals(200, it.code)
          assertEquals("window.started = true", it.body.string())
          assertEquals("private, no-cache", it.header("Cache-Control"))
        }
        assertTrue(grants.revoke(grant.id, "test"))
        assertEquals(404, get("/wasm-private/$access/local/app.js") { it.code })
      }

      test("only the token parameter is dropped from the redirect") {
        assertEquals("", ServeBrowseCookie.queryWithoutToken("token=x"))
        assertEquals("?a=1&b=%20", ServeBrowseCookie.queryWithoutToken("token=x&a=1&b=%20"))
        assertEquals("?tokens=1", ServeBrowseCookie.queryWithoutToken("tokens=1&t%6Fken=x"))
      }
    }
}

private const val TOKEN = "browse-cookie-secret"

private val cookie = "Cookie" to "${ServeBrowseCookie.NAME}=${ServeBrowseCookie.value(TOKEN)}"
