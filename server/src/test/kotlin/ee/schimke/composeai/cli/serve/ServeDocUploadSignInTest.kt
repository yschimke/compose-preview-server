package ee.schimke.composeai.cli.serve

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * A public host with GitHub sign-in refuses anonymous document uploads: a stored document is input
 * to the server-side RC players (`/d/<id>/render.png`), so only a signed-in member or the operator
 * may supply one. A public host without sign-in keeps the anonymous lane it opted into
 * ([ServeDocRoutingTest]).
 */
class ServeDocUploadSignInTest {

  private val server: ServeHttpServer by lazy {
    ServeHttpServer(
        host = "127.0.0.1",
        requestedPort = 0,
        token = OPERATOR_TOKEN,
        sessions = ServeSessionRegistry(open = { null }),
        defaultSessionId = "none",
        isPublic = true,
        docStore = ServeDocStore(ttlSeconds = 60, allowedHosts = emptyList()),
        githubAuth = githubAuth(),
      )
      .also { it.start() }
  }

  private val client = OkHttpClient()
  private val noRedirect = client.newBuilder().followRedirects(false).build()

  @AfterTest
  fun stop() {
    runCatching { server.stop() }
  }

  private fun url(path: String) = "http://127.0.0.1:${server.port}$path"

  private fun upload(configure: Request.Builder.() -> Unit = {}): Int =
    client
      .newCall(
        Request.Builder()
          .url(url("/docs?name=loading.json"))
          .post(ServeDocFixtures.lottieDoc().toRequestBody("application/json".toMediaType()))
          .apply(configure)
          .build(),
      )
      .execute()
      .use { it.code }

  @Test
  fun `an anonymous upload is refused`() {
    assertEquals(401, upload())
  }

  @Test
  fun `a signed-in member may upload`() {
    val cookie = githubSessionCookie()
    assertEquals(201, upload { header("Cookie", cookie) })
  }

  @Test
  fun `a cross-origin signed-in upload is refused`() {
    val cookie = githubSessionCookie()
    assertEquals(
      403,
      upload {
        header("Cookie", cookie)
        header("Origin", "https://attacker.example")
        header("Sec-Fetch-Site", "cross-site")
      },
    )
    assertEquals(
      201,
      upload {
        header("Cookie", cookie)
        header("Origin", "http://127.0.0.1:${server.port}")
        header("Sec-Fetch-Site", "same-origin")
      },
    )
  }

  @Test
  fun `the operator token may upload`() {
    assertEquals(201, upload { header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN) })
  }

  @Test
  fun `the upload page sends an anonymous visitor to sign in`() {
    noRedirect.newCall(Request.Builder().url(url("/docs")).build()).execute().use { response ->
      assertEquals(302, response.code)
      assertTrue(
        response.header("Location").orEmpty().contains("/auth/github"),
        "expected a sign-in redirect, got ${response.header("Location")}",
      )
    }
  }

  private fun githubAuth(): ServeGithubAuth {
    val fakeGitHub =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          val request = chain.request()
          val path = request.url.encodedPath
          val body =
            when {
              path == "/login/oauth/access_token" -> """{"access_token":"token"}"""
              path == "/user" -> """{"login":"octo"}"""
              path.endsWith("/permission") -> """{"permission":"none"}"""
              else -> "{}"
            }
          Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        }
        .build()
    return ServeGithubAuth(
      ServeGithubAuthConfig(
        clientId = "client",
        clientSecret = "secret",
        cookieSecret = "x".repeat(32),
        repository = "yschimke/compose-ai-tools",
      ),
      verifier = GitHubOAuthVerifier(fakeGitHub),
    )
  }

  private fun githubSessionCookie(): String {
    val (location, stateCookie) =
      noRedirect
        .newCall(Request.Builder().url(url("/auth/github/start?return=/docs")).build())
        .execute()
        .use { resp ->
          assertEquals(302, resp.code)
          resp.header("Location").orEmpty() to
            resp.header("Set-Cookie").orEmpty().substringBefore(";")
        }
    val state = location.substringAfter("state=").substringBefore("&")
    return noRedirect
      .newCall(
        Request.Builder()
          .url(url("/auth/github/callback?code=ok&state=$state"))
          .header("Cookie", stateCookie)
          .build(),
      )
      .execute()
      .use { resp ->
        assertEquals(302, resp.code)
        resp.headers("Set-Cookie").first { it.startsWith("cp_gh_auth=") }.substringBefore(";")
      }
  }

  private companion object {
    const val OPERATOR_TOKEN = "operator-token"
  }
}
