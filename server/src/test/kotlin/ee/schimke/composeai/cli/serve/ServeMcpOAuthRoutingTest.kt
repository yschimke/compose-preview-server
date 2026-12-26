package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantScope
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The whole OAuth exchange over real HTTP, walked exactly the way an MCP client walks it.
 *
 * This is the test that would have caught the original bug, and it is worth being explicit about
 * what that bug was: every piece of the agent-grant flow worked, and a client still could not
 * authenticate, because nothing in the protocol told it where to start. So the first assertion here
 * is not about tokens at all — it is that a `401` from `/mcp` names its resource metadata.
 */
val ServeMcpOAuthRoutingTest by testSuite {
  testFixture {
    object {
      val registry = ServeSessionRegistry(open = { null })

      val grants =
        ServeAgentGrantStore(maxScope = AgentGrantScope.PLAYGROUND, maxGrantTtlSeconds = 3600)

      val server: ServeHttpServer by lazy {
        val dir = Files.createTempDirectory("oauth").toFile().also { it.deleteOnExit() }
        File(dir, "index.html").writeText("<html></html>")
        File(dir, "previews").mkdirs()
        File(dir, "previews/example.png")
          .writeBytes(
            Base64.getDecoder()
              .decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUB" +
                  "AScY42YAAAAASUVORK5CYII=",
              ),
          )
        registry.register("demo", host = ServeBundleHost(dir, label = "demo"), pinned = true)
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = operatorToken,
            sessions = registry,
            defaultSessionId = "demo",
            isPublic = false,
            agentGrants = grants,
            catalogMcpEnabled = true,
            machineAuthorization =
              ServeMachineAuthorization(operatorToken, githubAuth = null, agentGrants = grants),
          )
          .also { it.start() }
      }

      val client = OkHttpClient.Builder().followRedirects(false).build()

      fun url(path: String) = "http://127.0.0.1:${server.port}$path"

      fun get(path: String, token: String? = null): Triple<Int, String, String?> {
        val request =
          Request.Builder()
            .url(url(path))
            .apply { token?.let { header(ServeHttpServer.TOKEN_HEADER, it) } }
            .build()
        client.newCall(request).execute().use {
          return Triple(it.code, it.body.string(), it.header("Location"))
        }
      }

      fun post(
        path: String,
        body: String,
        contentType: String = "application/json",
        token: String? = null,
        bearer: String? = null,
      ): Triple<Int, String, String?> {
        val request =
          Request.Builder()
            .url(url(path))
            .post(body.toRequestBody(contentType.toMediaType()))
            .apply {
              token?.let { header(ServeHttpServer.TOKEN_HEADER, it) }
              bearer?.let { header("Authorization", "Bearer $it") }
              header("Accept", "application/json")
            }
            .build()
        client.newCall(request).execute().use {
          return Triple(it.code, it.body.string(), it.header("WWW-Authenticate"))
        }
      }

      val challenge =
        Base64.getUrlEncoder()
          .withoutPadding()
          .encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
          )

      fun registerClient(): String {
        val (code, body, _) =
          post(
            ServeMcpOAuth.REGISTER_PATH,
            """{"client_name":"Test MCP client","redirect_uris":["$redirectUri"]}""",
          )
        assertEquals(201, code)
        return str(body, "client_id")
      }

      fun tearDown() {
        server.stop()
        registry.close()
      }

      fun postForm(path: String, body: String): Triple<Int, String, String?> {
        val request =
          Request.Builder()
            .url(
              url(
                if (path.contains('?')) "$path&token=$operatorToken"
                else "$path?token=$operatorToken",
              ),
            )
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .header(ServeHttpServer.TOKEN_HEADER, operatorToken)
            .build()
        client.newCall(request).execute().use {
          return Triple(it.code, it.body.string(), it.header("Location"))
        }
      }

      /** Open an authorization for [clientId] and return the approval page it leads to. */
      fun approvalPage(clientId: String, redirect: String = redirectUri): String {
        val (_, _, approvalLocation) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=code&client_id=$clientId" +
              "&redirect_uri=$redirect&code_challenge=$challenge&code_challenge_method=S256" +
              "&scope=live",
            token = operatorToken,
          )
        return get(assertNotNull(approvalLocation), operatorToken).second
      }

      /** Drive an authorization to approval and return the code the client would receive. */
      fun approvedCode(clientId: String): String {
        val (_, _, approvalLocation) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=code&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_challenge=$challenge&code_challenge_method=S256" +
              "&scope=live",
            token = operatorToken,
          )
        val approvalPath = assertNotNull(approvalLocation)
        val (_, page, _) = get(approvalPath, operatorToken)
        val (_, _, location) =
          postForm(approvalPath, "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800")
        return assertNotNull(query(assertNotNull(location), "code"))
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      for (badUri in
        listOf(
          "javascript:alert(1)",
          "JAVASCRIPT:alert(1)",
          "data:text/html,<script>alert(1)</script>",
          "blob:https://example.com/123",
          "vbscript:msgbox(1)",
          "file:///etc/passwd",
        )) {
        test("client registration rejects dangerous redirect_uri schemes: $badUri") {
          val (code, body, _) =
            post(
              ServeMcpOAuth.REGISTER_PATH,
              """{"client_name":"Bad client","redirect_uris":["$badUri"]}""",
            )
          assertEquals(400, code, "expected 400 for $badUri")
          assertEquals("invalid_redirect_uri", str(body, "error"), "for $badUri")
        }
      }

      test("cached client can authorize after HTTP server restart") {
        val directory = Files.createTempDirectory("oauth-http-restart-").toFile()
        val file = File(directory, "clients.json")
        fun start() =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = operatorToken,
              sessions = registry,
              defaultSessionId = "demo",
              agentGrants =
                ServeAgentGrantStore(
                  maxScope = AgentGrantScope.PLAYGROUND,
                  maxGrantTtlSeconds = 3600,
                ),
              mcpOAuthClientsFile = file,
            )
            .also { it.start() }
        try {
          val first = start()
          val id =
            try {
              val request =
                Request.Builder()
                  .url("http://127.0.0.1:${first.port}${ServeMcpOAuth.REGISTER_PATH}")
                  .post(
                    """{"client_name":"cached host","redirect_uris":["$redirectUri"]}"""
                      .toRequestBody("application/json".toMediaType()),
                  )
                  .build()
              client.newCall(request).execute().use { response ->
                assertEquals(201, response.code)
                str(response.body.string(), "client_id")
              }
            } finally {
              first.stop()
            }
          val second = start()
          try {
            val authorize =
              "http://127.0.0.1:${second.port}${ServeMcpOAuth.AUTHORIZE_PATH}" +
                "?response_type=code&client_id=$id&redirect_uri=$redirectUri" +
                "&code_challenge=$challenge&code_challenge_method=S256"
            client.newCall(Request.Builder().url(authorize).build()).execute().use { response ->
              assertEquals(302, response.code)
              assertTrue(assertNotNull(response.header("Location")).contains("/agent-access/"))
            }
            client
              .newCall(
                Request.Builder()
                  .url(authorize.replace(redirectUri, "https://evil.example/cb"))
                  .build(),
              )
              .execute()
              .use { response ->
                assertEquals(400, response.code)
                assertNull(response.header("Location"))
              }
          } finally {
            second.stop()
          }
        } finally {
          directory.deleteRecursively()
        }
      }

      test("an unauthenticated MCP call names the resource metadata discovery starts from") {
        val (code, _, challengeHeader) = post("/mcp", gatedCall)
        assertEquals(401, code)
        val header = assertNotNull(challengeHeader)
        assertTrue(header.startsWith("Bearer "), header)
        assertTrue(header.contains("resource_metadata="), header)
        assertTrue(header.contains(ServeMcpOAuth.PROTECTED_RESOURCE_METADATA_MCP_PATH), header)
      }

      for ((name, path) in
        mapOf(
          "protected resource metadata path" to ServeMcpOAuth.PROTECTED_RESOURCE_METADATA_PATH,
          "protected resource metadata mcp path" to
            ServeMcpOAuth.PROTECTED_RESOURCE_METADATA_MCP_PATH,
        )) {
        test(
          "protected resource metadata points at this server as its own authorization server: $name",
        ) {
          val (code, body, _) = get(path)
          assertEquals(200, code, path)
          assertTrue(str(body, "resource").endsWith("/mcp"), path)
          assertTrue(
            json(body)["authorization_servers"]!!.jsonArray.isNotEmpty(),
            path,
          )
        }
      }

      for ((name, path) in
        mapOf(
          "authorization server metadata path" to ServeMcpOAuth.AUTHORIZATION_SERVER_METADATA_PATH,
          "authorization server metadata mcp path" to
            ServeMcpOAuth.AUTHORIZATION_SERVER_METADATA_MCP_PATH,
          "openid configuration path" to ServeMcpOAuth.OPENID_CONFIGURATION_PATH,
        )) {
        test("authorization server metadata advertises registration and S256 only: $name") {
          val (code, body, _) = get(path)
          assertEquals(200, code, path)
          val payload = json(body)
          assertTrue(str(body, "registration_endpoint").endsWith(ServeMcpOAuth.REGISTER_PATH), path)
          assertTrue(
            str(body, "authorization_endpoint").endsWith(ServeMcpOAuth.AUTHORIZE_PATH),
            path,
          )
          assertTrue(str(body, "token_endpoint").endsWith(ServeMcpOAuth.TOKEN_PATH), path)
          assertEquals(
            listOf("S256"),
            payload["code_challenge_methods_supported"]!!.jsonArray.map {
              it.jsonPrimitive.content
            },
            path,
          )
        }
      }

      test("the metadata documents are readable without a credential on a token-gated box") {
        // They are what a caller reads BECAUSE it has no credential. Gating them would make the
        // whole
        // exchange unreachable in exactly the configuration it exists to serve.
        assertEquals(200, get(ServeMcpOAuth.PROTECTED_RESOURCE_METADATA_MCP_PATH).first)
        assertEquals(200, get(ServeMcpOAuth.AUTHORIZATION_SERVER_METADATA_PATH).first)
      }

      // ---------------------------------------------------------- registration
      test("a client can register itself and gets no secret") {
        val (code, body, _) =
          post(
            ServeMcpOAuth.REGISTER_PATH,
            """{"client_name":"Test MCP client","redirect_uris":["$redirectUri"]}""",
          )
        assertEquals(201, code)
        assertTrue(str(body, "client_id").isNotEmpty())
        assertEquals("none", str(body, "token_endpoint_auth_method"))
        assertNull(json(body)["client_secret"])
      }

      test("registration ignores metadata this server has no use for") {
        // The real regression. RFC 7591 §2 requires a server to ignore metadata it does not
        // understand, and the first client to reach this endpoint sent `application_type: "native"`
        // —
        // a field registered in RFC 7591 itself. Refusing it rejected a client for being more
        // spec-compliant than the server, at the one step that must work before anything else can.
        val body = buildString {
          append("{")
          append(""""client_name":"Test MCP client",""")
          append(""""redirect_uris":["$redirectUri"],""")
          append(""""token_endpoint_auth_method":"none",""")
          append(""""application_type":"native",""")
          append(""""not_a_real_field_at_all":{"nested":[1,2,3]}""")
          append("}")
        }
        val (code, response, _) = post(ServeMcpOAuth.REGISTER_PATH, body)
        assertEquals(201, code, response)
        assertTrue(str(response, "client_id").isNotEmpty())
      }

      test("registration without a redirect URI is refused") {
        val (code, body, _) = post(ServeMcpOAuth.REGISTER_PATH, """{"client_name":"no callback"}""")
        assertEquals(400, code)
        assertEquals("invalid_redirect_uri", str(body, "error"))
      }

      // ------------------------------------------------------------- the flow
      test("the whole exchange yields a bearer the MCP endpoint accepts") {
        val clientId = registerClient()

        // 1. The client sends the human to /oauth/authorize, which redirects to the approval page
        // that
        //    already existed — there is only ever one page where access is granted.
        val (authorizeCode, _, approvalLocation) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=code&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_challenge=$challenge&code_challenge_method=S256" +
              "&state=xyz&scope=live",
            token = operatorToken,
          )
        assertEquals(302, authorizeCode)
        val approvalPath = assertNotNull(approvalLocation)
        assertTrue(approvalPath.startsWith(ServeAgentGrants.BASE_PATH), approvalPath)

        // 2. The human approves on that page, with its own CSRF seal.
        val (_, page, _) = get(approvalPath, operatorToken)
        val (decisionCode, _, clientLocation) =
          postForm(
            approvalPath,
            "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800",
          )
        assertEquals(302, decisionCode)

        // 3. …and the browser comes back to the client with the code and its state, rather than
        //    stopping on a page a human would have to relay.
        val back = assertNotNull(clientLocation)
        assertTrue(back.startsWith(redirectUri), back)
        assertEquals("xyz", query(back, "state"))
        val authorizationCode = assertNotNull(query(back, "code"))

        // Reopening the approval link must resume an interrupted callback rather than strand the
        // browser on a device-flow notice. The same outstanding code and state must be returned.
        val (resumeCode, _, resumeLocation) = get(approvalPath, operatorToken)
        assertEquals(302, resumeCode)
        assertEquals(back, resumeLocation)

        val grantCount = grants.activeGrants().size
        val (retryCode, _, retryLocation) =
          postForm(approvalPath, "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800")
        assertEquals(302, retryCode)
        assertEquals(back, retryLocation)
        assertEquals(grantCount, grants.activeGrants().size)

        // 4. The client redeems it with the verifier.
        val (tokenCode, tokenBody, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=authorization_code&code=$authorizationCode&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_verifier=$verifier",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(200, tokenCode, tokenBody)
        val accessToken = str(tokenBody, "access_token")
        assertEquals("Bearer", str(tokenBody, "token_type"))
        assertTrue(str(tokenBody, "scope").contains("live"), tokenBody)

        // Once redeemed, reopening cannot send the browser back with a spent code.
        val (completedCode, completedPage, completedLocation) = get(approvalPath, operatorToken)
        assertEquals(200, completedCode)
        assertNull(completedLocation)
        assertTrue(completedPage.contains("Access granted"))

        // 5. And the token opens the door that answered 401 at the top of this test.
        val (mcpCode, _, _) = post("/mcp", gatedCall, bearer = accessToken)
        assertEquals(200, mcpCode)
      }

      // ------------------------------------------------------------- refusals
      test("an unregistered redirect URI is rendered, never redirected to") {
        val clientId = registerClient()
        val (code, body, location) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=code&client_id=$clientId" +
              "&redirect_uri=https://evil.example/steal&code_challenge=$challenge" +
              "&code_challenge_method=S256",
            token = operatorToken,
          )
        assertEquals(400, code)
        assertNull(location)
        assertFalse(body.contains("evil.example"))
      }

      for (target in listOf("https://evil.example/steal", "http://127.evil.example/steal")) {
        test("an error before consent is not bounced to a registered web redirect: $target") {
          val (_, registered, _) =
            post(
              ServeMcpOAuth.REGISTER_PATH,
              """{"client_name":"Anyone","redirect_uris":["$target"]}""",
            )
          val clientId = str(registered, "client_id")
          val (code, body, location) =
            get(
              "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=token&client_id=$clientId" +
                "&redirect_uri=$target&code_challenge=$challenge&code_challenge_method=S256",
              token = operatorToken,
            )
          assertEquals(400, code, target)
          assertNull(location, target)
          assertTrue(body.contains("cannot be completed"), body)
        }
      }

      test("an error before consent still reaches a loopback client") {
        // A native client listens on loopback for exactly this answer, and nothing else is
        // reachable.
        val clientId = registerClient()
        val (code, _, location) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=token&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_challenge=$challenge&code_challenge_method=S256" +
              "&state=s1",
            token = operatorToken,
          )
        assertEquals(302, code)
        val target = assertNotNull(location)
        assertTrue(target.startsWith(redirectUri), target)
        assertEquals("unsupported_response_type", query(target, "error"))
        assertEquals("s1", query(target, "state"))
      }

      test("a code is worthless without its verifier") {
        val clientId = registerClient()
        val authorizationCode = approvedCode(clientId)
        val (code, body, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=authorization_code&code=$authorizationCode&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_verifier=${"wrong-".padEnd(64, 'y')}",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(400, code)
        assertEquals("invalid_grant", str(body, "error"))
      }

      test("a code cannot be redeemed twice") {
        val clientId = registerClient()
        val authorizationCode = approvedCode(clientId)
        val body =
          "grant_type=authorization_code&code=$authorizationCode&client_id=$clientId" +
            "&redirect_uri=$redirectUri&code_verifier=$verifier"
        assertEquals(
          200,
          post(ServeMcpOAuth.TOKEN_PATH, body, "application/x-www-form-urlencoded").first,
        )
        val (second, secondBody, _) =
          post(ServeMcpOAuth.TOKEN_PATH, body, "application/x-www-form-urlencoded")
        assertEquals(400, second)
        assertEquals("invalid_grant", str(secondBody, "error"))
      }

      test("a declined authorization comes back as access_denied rather than timing out") {
        val clientId = registerClient()
        val (_, _, approvalLocation) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=code&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_challenge=$challenge&code_challenge_method=S256" +
              "&state=xyz",
            token = operatorToken,
          )
        val approvalPath = assertNotNull(approvalLocation)
        val (_, page, _) = get(approvalPath, operatorToken)
        val (code, _, location) =
          postForm(approvalPath, "action=deny&denyCsrf=${field(page, "denyCsrf")}")
        assertEquals(302, code)
        val back = assertNotNull(location)
        assertEquals("access_denied", query(back, "error"))
        assertEquals("xyz", query(back, "state"))
        val (resumeCode, _, resumeLocation) = get(approvalPath, operatorToken)
        assertEquals(302, resumeCode)
        assertEquals(back, resumeLocation)
      }

      test("a refresh token renews within the approved session") {
        val clientId = registerClient()
        val authorizationCode = approvedCode(clientId)
        val (code, body, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=authorization_code&code=$authorizationCode&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_verifier=$verifier",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(200, code, body)
        val refresh = str(body, "refresh_token")
        assertTrue(refresh.isNotEmpty())

        val (refreshed, refreshedBody, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=refresh_token&refresh_token=$refresh&client_id=$clientId",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(200, refreshed, refreshedBody)
        // The same session, not a new one: the bearer is the grant's, and the scope is unchanged.
        assertEquals(str(body, "access_token"), str(refreshedBody, "access_token"))
        assertEquals(str(body, "scope"), str(refreshedBody, "scope"))
        // Rotated (RFC 9700 4.14.2): the presented token is spent.
        assertTrue(str(refreshedBody, "refresh_token") != refresh)

        val (replayed, _, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=refresh_token&refresh_token=$refresh&client_id=$clientId",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(400, replayed)
      }

      test("a refresh token is refused once its grant is revoked") {
        // The bound that makes refresh safe to have at all: it renews within a decision, never past
        // it.
        val clientId = registerClient()
        val authorizationCode = approvedCode(clientId)
        val (_, body, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=authorization_code&code=$authorizationCode&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_verifier=$verifier",
            contentType = "application/x-www-form-urlencoded",
          )
        val refresh = str(body, "refresh_token")
        assertTrue(grants.revokeToken(str(body, "access_token"), by = "test"))

        val (code, refusal, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=refresh_token&refresh_token=$refresh&client_id=$clientId",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(400, code)
        assertEquals("invalid_grant", str(refusal, "error"))
      }

      test("a refresh token issued to one client is refused to another") {
        val clientId = registerClient()
        val other = registerClient()
        val authorizationCode = approvedCode(clientId)
        val (_, body, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=authorization_code&code=$authorizationCode&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_verifier=$verifier",
            contentType = "application/x-www-form-urlencoded",
          )
        val (code, _, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=refresh_token&refresh_token=${str(body, "refresh_token")}&client_id=$other",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(400, code)
      }

      test("an unknown grant type is still refused") {
        val (code, body, _) =
          post(
            ServeMcpOAuth.TOKEN_PATH,
            "grant_type=client_credentials&whatever=1",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(400, code)
        assertEquals("unsupported_grant_type", str(body, "error"))
      }

      /**
       * Approving answers with a redirect to the client, and browsers apply the page's
       * `form-action` to that redirect too, so the approval page admits exactly the client's origin
       * — and ordinary pages admit no client at all.
       */
      test("the approval page's form-action admits the client's redirect origin") {
        val clientId = registerClient()
        val (_, _, approvalLocation) =
          get(
            "${ServeMcpOAuth.AUTHORIZE_PATH}?response_type=code&client_id=$clientId" +
              "&redirect_uri=$redirectUri&code_challenge=$challenge&code_challenge_method=S256" +
              "&scope=live",
            token = operatorToken,
          )
        fun policyAt(path: String): String {
          val request =
            Request.Builder()
              .url(url(path))
              .header(ServeHttpServer.TOKEN_HEADER, operatorToken)
              .build()
          client.newCall(request).execute().use {
            assertEquals(200, it.code, path)
            return assertNotNull(it.header(ServePagePolicy.HEADER), path)
          }
        }
        val approval = policyAt(assertNotNull(approvalLocation))
        assertTrue(
          approval.contains("form-action 'self' https://github.com http://127.0.0.1:8976;"),
          approval,
        )
        assertFalse(approval.contains("unsafe-eval"), approval)
        assertFalse(policyAt("/").contains("127.0.0.1:8976"))
      }

      test("the approval page leads with where the access goes, not where the browser is") {
        val page = approvalPage(registerClient())
        assertTrue(page.contains("Access goes to"), page)
        assertTrue(page.contains("<code>127.0.0.1:8976</code>"), page)
        assertTrue(page.contains("This computer"), page)
        // The client's name is still shown, as the client's own choice.
        assertTrue(page.contains("Client calls itself"), page)
        assertTrue(page.contains("Test MCP client"), page)
        // The browser that followed the client's link here is the approver's own; naming its
        // address
        // as "Asked from" said nothing about the client.
        assertFalse(page.contains("Asked from"), page)
      }

      test("a redirect to another host is labelled an external site") {
        val external = "https://example.net/oauth/cb"
        val (code, body, _) =
          post(
            ServeMcpOAuth.REGISTER_PATH,
            """{"client_name":"Claude Desktop","redirect_uris":["$external"]}""",
          )
        assertEquals(201, code)
        val page = approvalPage(str(body, "client_id"), external)
        assertTrue(page.contains("<code>example.net</code>"), page)
        assertTrue(page.contains("External site"), page)
        assertFalse(page.contains("This computer"), page)
      }
    }
}

private val operatorToken = "operator-secret-token"

private fun json(text: String) = Json.parseToJsonElement(text).jsonObject

private fun str(text: String, key: String) = json(text)[key]!!.jsonPrimitive.content

private fun field(html: String, name: String): String =
  Regex("name=\"$name\" value=\"([^\"]*)\"").find(html)?.groupValues?.get(1)
    ?: error("no $name field in the page")

private fun query(location: String, key: String): String? =
  URI(location).query?.split('&')?.firstNotNullOfOrNull {
    val (k, v) = it.split('=', limit = 2).let { p -> p[0] to p.getOrElse(1) { "" } }
    if (k == key) java.net.URLDecoder.decode(v, "UTF-8") else null
  }

private val verifier = "verifier-".padEnd(64, 'x')

private val redirectUri = "http://127.0.0.1:8976/callback"

// ------------------------------------------------------------- discovery
/**
 * A message that actually needs a grant. `tools/list` is deliberately open — a client with no
 * credential has to be able to discover the tool that asks a human for one — so testing the
 * challenge against it would assert nothing.
 */
private val gatedCall =
  """{"jsonrpc":"2.0","id":1,"method":"tools/call",""" +
    """"params":{"name":"catalog_list_projects","arguments":{}}}"""
