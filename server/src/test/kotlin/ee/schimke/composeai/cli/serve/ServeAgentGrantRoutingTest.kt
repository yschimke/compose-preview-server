package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantScope
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The grant flow over real HTTP on a token-gated server: an agent asks with no credential, the
 * operator approves in the browser, and the agent's bearer then opens the gate that was 404ing.
 * Token-gated because the approver is the `--token` holder, which a test can present, making the
 * escalation case (an agent approving with its own grant) reachable end to end.
 */
val ServeAgentGrantRoutingTest by testSuite {
  testFixture {
    object {
      val registry = ServeSessionRegistry(open = { null })

      val grants =
        ServeAgentGrantStore(maxScope = AgentGrantScope.PLAYGROUND, maxGrantTtlSeconds = 3600)

      val server: ServeHttpServer by lazy {
        val dir = Files.createTempDirectory("grants").toFile().also { it.deleteOnExit() }
        File(dir, "index.html").writeText("<html></html>")
        File(dir, "previews").mkdirs()
        val pixel =
          Base64.getDecoder()
            .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUB" +
                "AScY42YAAAAASUVORK5CYII=",
            )
        File(dir, "previews/example.png").writeBytes(pixel)
        // A staged cmp-jvm raster for `example`, so a bare `?rcPlayer=cmp-jvm` can be answered
        // without
        // a renderer (testing the "may replay" half of the gate). The slot must be numeric
        // (`ServeRcCompare.isStagedImageName`), or nothing would stage.
        File(dir, "rc-compare/cmp-jvm").mkdirs()
        File(dir, "rc-compare/cmp-jvm/0.png").writeBytes(pixel)
        File(dir, "rc-compare/index.json")
          .writeText(
            """
            {
              "schema": "compose-preview-rc-compare/v1",
              "lanes": [{"id": "cmp-jvm", "label": "CMP JVM", "short": "JVM"}],
              "rows": [
                {
                  "previewId": "example",
                  "lanes": {"cmp-jvm": {"rendered": true, "render": "cmp-jvm/0.png"}}
                }
              ]
            }
            """
              .trimIndent(),
          )
        registry.register("demo", host = ServeBundleHost(dir, label = "demo"), pinned = true)
        val other = Files.createTempDirectory("grants-other").toFile().also { it.deleteOnExit() }
        File(other, "index.html").writeText("<html></html>")
        File(other, "previews").mkdirs()
        File(other, "previews/example.png").writeBytes(pixel)
        registry.register("other", host = ServeBundleHost(other, label = "other"), pinned = true)
        val machineAuthorization =
          ServeMachineAuthorization(operatorToken, githubAuth = null, agentGrants = grants)
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = operatorToken,
            sessions = registry,
            defaultSessionId = "demo",
            isPublic = false,
            agentGrants = grants,
            catalogMcpEnabled = true,
            machineAuthorization = machineAuthorization,
          )
          .also { it.start() }
      }

      val client = OkHttpClient.Builder().followRedirects(false).build()

      fun url(path: String) = "http://127.0.0.1:${server.port}$path"

      fun post(
        path: String,
        body: String,
        contentType: String = "application/json",
        token: String? = null,
        tokenHeader: String = ServeHttpServer.TOKEN_HEADER,
      ): Pair<Int, String> {
        val request =
          Request.Builder()
            .url(url(path))
            .post(body.toRequestBody(contentType.toMediaType()))
            .apply { token?.let { header(tokenHeader, it) } }
            .build()
        client.newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }

      fun get(path: String, token: String? = null): Pair<Int, String> {
        val request =
          Request.Builder()
            .url(url(path))
            .apply { token?.let { header(ServeHttpServer.TOKEN_HEADER, it) } }
            .build()
        client.newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }

      /** Ask, approve as the operator with the page's own seal, and return the minted bearer. */
      fun grantedToken(scope: String = "live"): String {
        val (_, opened) = post("/agent-access/request", """{"scope":"$scope","label":"fix #1"}""")
        val requestId = str(opened, "requestId")
        val secret = str(opened, "deviceSecret")
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        val approve =
          post(
            "/agent-access/$requestId?token=$operatorToken",
            "action=approve&csrf=${field(page, "csrf")}&scope=$scope&ttl=1800",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(303, approve.first)
        val (_, polled) =
          post("/agent-access/poll", """{"requestId":"$requestId","deviceSecret":"$secret"}""")
        assertEquals("approved", str(polled, "status"))
        return str(polled, "token")
      }

      fun tearDown() {
        server.stop()
        registry.close()
      }

      /**
       * The same call with no credential at all — what a client that has never been granted sends.
       */
      fun mcpAnonymous(body: String, cookie: String? = null): Pair<Int, String> {
        val request =
          Request.Builder()
            .url(url("/mcp"))
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .apply { cookie?.let { header("Cookie", it) } }
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }

      fun mcp(
        token: String,
        body: String,
        origin: String? = null,
        protocolVersion: String = ServeCatalogMcp.MCP_PROTOCOL_VERSION,
      ): Pair<Int, String> {
        val request =
          Request.Builder()
            .url(url("/mcp"))
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", protocolVersion)
            .apply { origin?.let { header("Origin", it) } }
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }

      /**
       * Open the viewer socket with [token] and return the reason it was closed with (or "open").
       */
      fun socketCloseReason(token: String): String {
        val latch = java.util.concurrent.CountDownLatch(1)
        val closeReason = java.util.concurrent.atomic.AtomicReference("open")
        val request =
          Request.Builder()
            .url("ws://127.0.0.1:${server.port}/ws/AnyPreview?session=demo")
            .header(ServeHttpServer.TOKEN_HEADER, token)
            .build()
        val socket =
          client.newWebSocket(
            request,
            object : okhttp3.WebSocketListener() {
              override fun onClosed(webSocket: okhttp3.WebSocket, code: Int, reason: String) {
                closeReason.set(reason)
                latch.countDown()
              }

              override fun onClosing(webSocket: okhttp3.WebSocket, code: Int, reason: String) {
                closeReason.set(reason)
                latch.countDown()
              }

              override fun onFailure(
                webSocket: okhttp3.WebSocket,
                t: Throwable,
                response: okhttp3.Response?,
              ) {
                closeReason.set("failure: ${t.message}")
                latch.countDown()
              }
            },
          )
        latch.await(15, java.util.concurrent.TimeUnit.SECONDS)
        socket.cancel()
        return closeReason.get()
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("a capability this server does not know is reported back, not silently dropped") {
        val (code, opened) =
          post(
            "/agent-access/request",
            """{"scope":"preview","capabilities":["ui-builder-read","ui-builder-teleport",""" +
              """" telepathy ","ui-builder-teleport"]}""",
          )
        assertEquals(200, code, opened)
        val body = json(opened)
        assertEquals(
          listOf("ui-builder-teleport", "telepathy"),
          body["unsupportedCapabilities"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertContains(str(opened, "message"), "ui-builder-teleport")
        // The rest of the request goes ahead.
        assertEquals(
          listOf("ui-builder-read"),
          body["requestedCapabilities"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        // A request with nothing unknown says nothing about it.
        val (_, plain) = post("/agent-access/request", """{"capabilities":["ui-builder-read"]}""")
        // Absent or null: this server's JSON writes explicit nulls.
        for (key in listOf("unsupportedCapabilities", "message")) {
          val value = json(plain)[key]
          assertTrue(value == null || value is kotlinx.serialization.json.JsonNull, "$key: $value")
        }
      }

      test("approving redirects to the approval link, which then shows what was granted") {
        val (_, opened) = post("/agent-access/request", """{"scope":"live","label":"fix #1"}""")
        val requestId = str(opened, "requestId")
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        val request =
          Request.Builder()
            .url(url("/agent-access/$requestId?token=$operatorToken"))
            .post(
              "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800"
                .toRequestBody("application/x-www-form-urlencoded".toMediaType()),
            )
            .build()
        val location =
          client.newCall(request).execute().use {
            assertEquals(303, it.code)
            it.header("Location")
          }
        assertEquals("/agent-access/$requestId?token=$operatorToken", location)
        // A refresh of the landing page is a GET: it reports the grant again and mints nothing new.
        repeat(2) {
          val (code, body) = get(location!!)
          assertEquals(200, code)
          assertTrue(body.contains("Access granted"), body)
        }
        assertEquals(1, grants.activeGrants().size)
      }

      test("an agent with no credential can open a request") {
        val (code, body) = post("/agent-access/request", """{"scope":"live","label":"fix #1"}""")
        assertEquals(200, code)
        val payload = json(body)
        assertTrue(payload["requestId"]!!.jsonPrimitive.content.isNotEmpty())
        assertTrue(payload["deviceSecret"]!!.jsonPrimitive.content.isNotEmpty())
        assertTrue(payload["approveUrl"]!!.jsonPrimitive.content.contains("/agent-access/"))
        assertEquals("live", payload["requestedScope"]!!.jsonPrimitive.content)
        // The approve link is a handle, never the credential.
        assertFalse(
          payload["approveUrl"]!!
            .jsonPrimitive
            .content
            .contains(payload["deviceSecret"]!!.jsonPrimitive.content),
        )
      }

      test("catalog MCP is streamable HTTP and advertises the grant flow") {
        // Reading a catalog is what needs the grant, and the refusal still says where to get one.
        val unauthenticated = post("/mcp", """{"jsonrpc":"2.0","id":1,"method":"resources/list"}""")
        assertEquals(401, unauthenticated.first)
        assertEquals("authorization_required", str(unauthenticated.second, "error"))
        assertTrue(
          str(unauthenticated.second, "agentAccessRequestUrl").endsWith("/agent-access/request"),
        )

        val request = Request.Builder().url(url("/mcp")).get().build()
        client.newCall(request).execute().use { response ->
          assertEquals(405, response.code)
          assertEquals("POST", response.header("Allow"))
        }
      }

      // An <img> sends no credential, so the route is not behind the grant; the signature is the
      // authorization, and a missing or forged one is a 404, not a 401 that names the flow.
      for (path in
        listOf(
          ServeCatalogMcp.IMAGE_URL_PATH,
          "${ServeCatalogMcp.IMAGE_URL_PATH}?uri=compose-preview://catalog/m3/card&exp=9999999999&sig=x",
        )) {
        test(
          "the signed render png route is public but answers only a valid signature: ${path.substringAfter('?', "unsigned").take(8)}",
        ) {
          client.newCall(Request.Builder().url(url(path)).get().build()).execute().use { response ->
            assertEquals(404, response.code, path)
          }
        }
      }

      test("a private host permits only the static viewer resource before a grant") {
        val viewer =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"resources/read","params":{"uri":"${ServeCatalogMcp.MCP_APP_VIEWER_URI}"}}""",
          )
        assertEquals(200, viewer.first, viewer.second)
        assertTrue(viewer.second.contains("Compose Preview"), viewer.second)

        val catalogResource =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"resources/read","params":{"uri":"compose-preview://catalog/demo/previews/example"}}""",
          )
        assertEquals(401, catalogResource.first, catalogResource.second)
      }

      /**
       * Discovery is open: a client that can't finish `initialize` can't reach the tool that asks a
       * human for a credential.
       */
      test("an agent with no credential can initialize and list tools") {
        val initializeCall =
          Request.Builder()
            .url(url("/mcp"))
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .post(initializeRequest(1).toRequestBody("application/json".toMediaType()))
            .build()
        val initialized = client.newCall(initializeCall).execute()
        val initializedBody = initialized.use {
          assertEquals(200, it.code)
          assertNull(it.header("MCP-Session-Id"))
          assertTrue(it.header("Content-Type")!!.startsWith("application/json"))
          it.body.string()
        }
        val result = json(initializedBody)["result"]!!.jsonObject
        assertEquals(
          ServeCatalogMcp.MCP_PROTOCOL_VERSION,
          result["protocolVersion"]!!.jsonPrimitive.content,
        )
        // The instructions have to say how to get in, or an open handshake just moves the dead end.
        assertTrue(result["instructions"]!!.jsonPrimitive.content.contains("request_access"))
        assertFalse(
          result["instructions"]!!.jsonPrimitive.content.contains("`home` is canonical"),
          "a catalog-only host must not advertise UI-builder rules",
        )
        assertFalse(
          result["instructions"]!!.jsonPrimitive.content.contains("ui-builder-read"),
          "a catalog-only host must not ask for UI-builder capabilities",
        )

        val listed = mcpAnonymous("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""")
        assertEquals(200, listed.first)
        val names =
          json(listed.second)["result"]!!.jsonObject["tools"]!!.jsonArray.map {
            it.jsonObject["name"]!!.jsonPrimitive.content
          }
        assertTrue(names.containsAll(listOf("request_access", "poll_access")), names.toString())
        // …and the catalog tools are still advertised, so the model knows what the grant is FOR.
        assertTrue(names.contains("catalog_render_preview"))

        assertEquals(200, mcpAnonymous("""{"jsonrpc":"2.0","id":3,"method":"ping"}""").first)
        assertEquals(
          200,
          mcpAnonymous("""{"jsonrpc":"2.0","id":4,"method":"prompts/list","params":{}}""").first,
        )
      }

      test("elicitation capability negotiates a bounded request scoped stream") {
        val initialize =
          """{"jsonrpc":"2.0","id":20,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{"elicitation":{}},"clientInfo":{"name":"test","version":"1"}}}"""
        val initializeCall =
          Request.Builder()
            .url(url("/mcp"))
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .post(initialize.toRequestBody("application/json".toMediaType()))
            .build()
        val sessionId =
          client.newCall(initializeCall).execute().use {
            assertEquals(200, it.code)
            assertTrue(it.header("Content-Type")!!.startsWith("application/json"))
            assertNotNull(it.header("MCP-Session-Id"))
          }

        val pingCall =
          Request.Builder()
            .url(url("/mcp"))
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .header("MCP-Session-Id", sessionId)
            .post(
              """{"jsonrpc":"2.0","id":21,"method":"ping"}"""
                .toRequestBody("application/json".toMediaType()),
            )
            .build()
        // A call that does not elicit answers with plain JSON even on a negotiated session.
        fun assertPlainJsonPing(call: Request) =
          client.newCall(call).execute().use {
            assertEquals(200, it.code)
            assertTrue(it.header("Content-Type")!!.startsWith("application/json"))
            assertEquals(21, json(it.body.string())["id"]!!.jsonPrimitive.content.toInt())
          }
        assertPlainJsonPing(pingCall)

        val unknownResponse =
          Request.Builder()
            .url(url("/mcp"))
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .header("MCP-Session-Id", sessionId)
            .post(
              """{"jsonrpc":"2.0","id":"not-pending","result":{"action":"cancel"}}"""
                .toRequestBody("application/json".toMediaType()),
            )
            .build()
        client.newCall(unknownResponse).execute().use { assertEquals(400, it.code) }

        // A version mismatch or an unknown session falls back to the stateless path, never an
        // error.
        val wrongVersion =
          pingCall.newBuilder().header("MCP-Protocol-Version", "2025-03-26").build()
        assertPlainJsonPing(wrongVersion)
        assertPlainJsonPing(pingCall.newBuilder().header("MCP-Session-Id", "never-issued").build())

        val deleteCall =
          Request.Builder()
            .url(url("/mcp"))
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .header("MCP-Session-Id", sessionId)
            .delete()
            .build()
        client.newCall(deleteCall).execute().use { assertEquals(204, it.code) }
        client.newCall(deleteCall).execute().use { assertEquals(404, it.code) }
        assertPlainJsonPing(pingCall)
      }

      test("a URL-only elicitation client gets no request scope") {
        val initialize =
          """{"jsonrpc":"2.0","id":23,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{"elicitation":{"url":{}}},"clientInfo":{"name":"url-only","version":"1"}}}"""
        val call =
          Request.Builder()
            .url(url("/mcp"))
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", ServeCatalogMcp.MCP_PROTOCOL_VERSION)
            .post(initialize.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(call).execute().use {
          assertEquals(200, it.code)
          assertNull(it.header("MCP-Session-Id"))
        }
      }

      test("the older protocol remains stateless when it advertises an unknown capability") {
        val initialize =
          """{"jsonrpc":"2.0","id":22,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{"elicitation":{}},"clientInfo":{"name":"old-test","version":"1"}}}"""
        val call =
          Request.Builder()
            .url(url("/mcp"))
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", "2025-03-26")
            .post(initialize.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(call).execute().use {
          assertEquals(200, it.code)
          assertNull(it.header("MCP-Session-Id"))
          assertTrue(it.header("Content-Type")!!.startsWith("application/json"))
        }
      }

      /** Opening the handshake must not open anything that reads a catalog. */
      test("discovery being open does not open the catalog") {
        for (body in
          listOf(
            """{"jsonrpc":"2.0","id":1,"method":"resources/list"}""",
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"catalog_list_projects","arguments":{}}}""",
            """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"status","arguments":{}}}""",
            // An unrecognised tool is gated too: unknown names are not a category to open by
            // default.
            """{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"whatever","arguments":{}}}""",
          )) {
          assertEquals(401, mcpAnonymous(body).first, body)
        }
      }

      /**
       * An agent holding nothing bootstraps itself within the protocol: request_access → human
       * approval → poll_access → the token opens the gate that answered 401.
       */
      test("an agent bootstraps a grant through MCP alone") {
        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{"scope":"live","label":"from mcp"}}}""",
          )
        assertEquals(200, opened.first)
        val payload = json(toolText(opened.second))
        val requestId = payload["requestId"]!!.jsonPrimitive.content
        val secret = payload["deviceSecret"]!!.jsonPrimitive.content
        assertTrue(payload["approveUrl"]!!.jsonPrimitive.content.contains("/agent-access/"))
        assertTrue(payload["userCode"]!!.jsonPrimitive.content.isNotEmpty())
        // Same shape the HTTP route answers with — the two surfaces describe one flow.
        assertEquals("live", payload["requestedScope"]!!.jsonPrimitive.content)

        // waitSeconds:0 — this assertion is about the answer, not about the waiting, and the tool
        // otherwise holds the call open for its default while nobody is there to approve.
        val pending =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$secret","waitSeconds":0}}}""",
          )
        assertEquals("pending", json(toolText(pending.second))["status"]!!.jsonPrimitive.content)

        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        post(
          "/agent-access/$requestId?token=$operatorToken",
          "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800",
          contentType = "application/x-www-form-urlencoded",
        )

        val approved =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$secret"}}}""",
          )
        val outcome = json(toolText(approved.second))
        assertEquals("approved", outcome["status"]!!.jsonPrimitive.content)
        val token = outcome["token"]!!.jsonPrimitive.content
        assertEquals(ServeHttpServer.TOKEN_HEADER, outcome["tokenHeader"]!!.jsonPrimitive.content)

        // The credential it just obtained opens the door that refused it.
        val listed =
          mcp(token, """{"jsonrpc":"2.0","id":4,"method":"resources/list","params":{}}""")
        assertEquals(200, listed.first)
        assertTrue(json(listed.second)["result"]!!.jsonObject["resources"]!!.jsonArray.isNotEmpty())
      }

      test("URL elicitation opens the existing grant request and the retry collects its token") {
        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{"scope":"live","label":"url mode"}}}""",
          )
        val payload = json(toolText(opened.second))
        val requestId = payload["requestId"]!!.jsonPrimitive.content
        val secret = payload["deviceSecret"]!!.jsonPrimitive.content
        val approveUrl = payload["approveUrl"]!!.jsonPrimitive.content

        val required =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$secret","urlMode":true}}}""",
          )
        assertEquals(200, required.first)
        val error = json(required.second)["error"]!!.jsonObject
        assertEquals(-32042, error["code"]!!.jsonPrimitive.content.toInt())
        val elicitation = error["data"]!!.jsonObject["elicitations"]!!.jsonArray.single().jsonObject
        assertEquals("url", elicitation["mode"]!!.jsonPrimitive.content)
        assertEquals(requestId, elicitation["elicitationId"]!!.jsonPrimitive.content)
        assertEquals(approveUrl, elicitation["url"]!!.jsonPrimitive.content)
        assertFalse(
          required.second.contains(secret),
          "the URL error must not echo the device secret",
        )
        assertFalse(
          required.second.contains("token"),
          "pending, declined or cancelled mints no token",
        )
        assertTrue(grants.activeGrants().isEmpty())

        // A client with no URL-elicitation support omits urlMode and retains the complete text
        // result.
        val fallback =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$secret","waitSeconds":0}}}""",
          )
        assertEquals("pending", json(toolText(fallback.second))["status"]!!.jsonPrimitive.content)

        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        post(
          "/agent-access/$requestId?token=$operatorToken",
          "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800",
          contentType = "application/x-www-form-urlencoded",
        )

        // URL clients retry the same poll after accepting the browser interaction. It now returns
        // the
        // ordinary approved result instead of demanding the same URL again.
        val approved =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$secret","urlMode":true}}}""",
          )
        val outcome = json(toolText(approved.second))
        assertEquals("approved", outcome["status"]!!.jsonPrimitive.content)
        assertTrue(outcome["token"]!!.jsonPrimitive.content.startsWith("cpat_"))
      }

      test("the handshake tells each client which access flow its declared elicitation supports") {
        fun instructions(
          capabilities: String,
          version: String = "2025-06-18",
        ): Pair<String, String> {
          val result =
            json(
                mcpAnonymous(
                    """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"$version","capabilities":$capabilities,"clientInfo":{"name":"test","version":"1"}}}""",
                  )
                  .second,
              )["result"]!!
              .jsonObject
          return result["protocolVersion"]!!.jsonPrimitive.content to
            result["instructions"]!!.jsonPrimitive.content
        }
        val (urlVersion, url) =
          instructions("""{"elicitation":{"form":{},"url":{}}}""", "2025-11-25")
        assertEquals("2025-11-25", urlVersion)
        assertTrue(
          url.contains("declared URL elicitation: call poll_access with urlMode=true"),
          url,
        )
        for (capabilities in
          listOf("{}", """{"elicitation":{}}""", """{"elicitation":{"form":{}}}""")) {
          val (version, text) = instructions(capabilities)
          assertEquals("2025-06-18", version)
          assertTrue(text.contains("did not declare URL elicitation: omit urlMode"), text)
        }
      }

      test("a per-request capability declaration decides poll_access URL mode") {
        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{}}}""",
          )
        val payload = json(toolText(opened.second))
        val requestId = payload["requestId"]!!.jsonPrimitive.content
        val secret = payload["deviceSecret"]!!.jsonPrimitive.content
        fun poll(meta: String, urlMode: Boolean?) =
          mcpAnonymous(
              """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","_meta":{"${ServeCatalogMcp.CLIENT_CAPABILITIES_META}":$meta},"arguments":{"requestId":"$requestId","deviceSecret":"$secret","waitSeconds":0${urlMode?.let { ",\"urlMode\":$it" }.orEmpty()}}}}""",
            )
            .second

        // Declared URL support: URL mode without the agent having to ask for it.
        val declared = json(poll("""{"elicitation":{"url":{}}}""", urlMode = null))
        assertEquals(-32042, declared["error"]!!.jsonObject["code"]!!.jsonPrimitive.content.toInt())

        // Declared capabilities without URL mode: the text result, even if urlMode was passed.
        val formOnly = poll("""{"elicitation":{"form":{}}}""", urlMode = true)
        assertEquals("pending", json(toolText(formOnly))["status"]!!.jsonPrimitive.content)
        val none = poll("{}", urlMode = true)
        assertEquals("pending", json(toolText(none))["status"]!!.jsonPrimitive.content)
      }

      test("a denied URL-mode access request returns text and never a token") {
        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{}}}""",
          )
        val payload = json(toolText(opened.second))
        val requestId = payload["requestId"]!!.jsonPrimitive.content
        val secret = payload["deviceSecret"]!!.jsonPrimitive.content
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        post(
          "/agent-access/$requestId?token=$operatorToken",
          "action=deny&denyCsrf=${field(page, "denyCsrf")}",
          contentType = "application/x-www-form-urlencoded",
        )

        val denied =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$secret","urlMode":true}}}""",
          )
        val outcome = json(toolText(denied.second))
        assertEquals("denied", outcome["status"]!!.jsonPrimitive.content)
        assertEquals(null, outcome["token"]?.jsonPrimitive?.contentOrNull)
        assertTrue(grants.activeGrants().isEmpty())
      }

      /**
       * An agent that can't set a header (MCP clients fix headers at connect) passes the granted
       * token back as an argument, and the same call that answered 401 now succeeds.
       */
      test("a token obtained in this session is usable in it without a header") {
        val listProjects = { arguments: String ->
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"catalog_list_projects","arguments":$arguments}}""",
          )
        }
        assertEquals(401, listProjects("{}").first)

        val token = grantedToken(scope = "live")

        val presented = listProjects("""{"token":"$token"}""")
        assertEquals(200, presented.first, presented.second)
        assertEquals(null, json(presented.second)["result"]!!.jsonObject["isError"])

        // Live scope too: the tool behind the door is authorized against the same token, or
        // escalation
        // stops only at the door.
        val rendered =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"catalog":"none","previewId":"none","token":"$token"}}}""",
          )
        assertEquals(200, rendered.first, rendered.second)
        // The catalog does not exist here; what matters is that the refusal is about the catalog
        // rather
        // than about `live grant scope is required`.
        assertFalse(toolText(rendered.second).contains("live grant scope"), rendered.second)
      }

      test("an in-band token authorizes the resource linked by its render") {
        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{"scope":"live"}}}""",
          )
        val request = json(toolText(opened.second))
        val requestId = request["requestId"]!!.jsonPrimitive.content
        val deviceSecret = request["deviceSecret"]!!.jsonPrimitive.content
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        post(
          "/agent-access/$requestId?token=$operatorToken",
          "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800",
          contentType = "application/x-www-form-urlencoded",
        )
        val polled =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"$deviceSecret"}}}""",
          )
        val token = json(toolText(polled.second))["token"]!!.jsonPrimitive.content

        val rendered =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"catalog":"demo","previewId":"example","observe":"png","overrides":{"uiMode":"dark"},"token":"$token"}}}""",
          )
        assertEquals(200, rendered.first, rendered.second)
        val resourceUri =
          json(rendered.second)["result"]!!
            .jsonObject["content"]!!
            .jsonArray
            .single { it.jsonObject["type"]!!.jsonPrimitive.content == "resource_link" }
            .jsonObject["uri"]!!
            .jsonPrimitive
            .content
        assertFalse(
          resourceUri.contains(token),
          "the replayable URI must not carry the grant secret",
        )
        assertFalse(
          rendered.second.contains(token),
          "the tool result must not echo the grant secret",
        )

        val read =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"$resourceUri","_meta":{"compose-preview/token":"$token"}}}""",
          )
        assertEquals(200, read.first, read.second)
        val contents = json(read.second)["result"]!!.jsonObject["contents"]!!.jsonArray
        assertTrue(contents.single().jsonObject["blob"]!!.jsonPrimitive.content.isNotBlank())

        // A host that reads the link itself cannot attach the in-band token. The link is signed for
        // exactly this render, so that read succeeds with no credential at all...
        assertTrue(resourceUri.contains("&exp=") && resourceUri.contains("&sig="), resourceUri)
        val hostRead =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":5,"method":"resources/read","params":{"uri":"$resourceUri"}}""",
          )
        assertEquals(200, hostRead.first, hostRead.second)
        assertTrue(
          json(hostRead.second)["result"]!!
            .jsonObject["contents"]!!
            .jsonArray
            .single()
            .jsonObject["blob"]!!
            .jsonPrimitive
            .content
            .isNotBlank(),
          hostRead.second,
        )

        // ...but a tampered signature, or a different override state, still needs live scope.
        val tampered =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":6,"method":"resources/read","params":{"uri":"${resourceUri.substringBeforeLast("&sig=")}&sig=AAAA"}}""",
          )
        assertTrue(tampered.second.contains("live grant scope is required"), tampered.second)
        val otherState =
          resourceUri.replace(
            Regex("overrides=[^&]+"),
            "overrides=" +
              java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("""{"uiMode":"light"}""".encodeToByteArray()),
          )
        val swapped =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":7,"method":"resources/read","params":{"uri":"$otherState"}}""",
          )
        assertTrue(swapped.second.contains("live grant scope is required"), swapped.second)
        // An unsigned default-state read is still gated at the door.
        val unsigned =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":8,"method":"resources/read","params":{"uri":"${resourceUri.substringBefore('?')}"}}""",
          )
        assertEquals(401, unsigned.first, unsigned.second)

        // Replaying the link through catalog_render_preview renders the state it names, not the
        // default.
        val replayed =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"uri":"$resourceUri","observe":"png","token":"$token"}}}""",
          )
        val replayedUri =
          json(replayed.second)["result"]!!
            .jsonObject["content"]!!
            .jsonArray
            .single { it.jsonObject["type"]!!.jsonPrimitive.content == "resource_link" }
            .jsonObject["uri"]!!
            .jsonPrimitive
            .content
        assertEquals(
          Regex("overrides=[^&]+").find(resourceUri)!!.value,
          Regex("overrides=[^&]+").find(replayedUri)!!.value,
        )
        val conflicting =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":10,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"uri":"$resourceUri","overrides":{"uiMode":"light"},"token":"$token"}}}""",
          )
        assertTrue(
          conflicting.second.contains("differ from the 'overrides' argument"),
          conflicting.second,
        )
        val unsupported =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":11,"method":"tools/call","params":{"name":"catalog_history_list","arguments":{"uri":"$resourceUri","token":"$token"}}}""",
          )
        assertTrue(unsupported.second.contains("does not apply"), unsupported.second)
      }

      /** A bad token in the argument is no token, not a way past the gate. */
      test("an unknown token argument is refused like none at all") {
        val (code, body) =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"catalog_list_projects","arguments":{"token":"cpat_not-a-real-grant"}}}""",
          )
        assertEquals(401, code, body)
      }

      /** A wrong device secret is not a way to collect somebody else's token. */
      test("poll_access refuses a request it cannot prove it opened") {
        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{}}}""",
          )
        val requestId = json(toolText(opened.second))["requestId"]!!.jsonPrimitive.content
        val stolen =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"$requestId","deviceSecret":"not-the-secret"}}}""",
          )
        // The same answer an unknown id gets, deliberately: one must not distinguish the other.
        assertEquals("unknown", json(toolText(stolen.second))["status"]!!.jsonPrimitive.content)
      }

      /**
       * A held poll returns as soon as a human decides; over MCP each poll is a model-driven tool
       * call.
       */
      test("a poll can wait for the decision instead of being asked again") {
        val (_, opened) = post("/agent-access/request", """{"scope":"live"}""")
        val requestId = str(opened, "requestId")
        val secret = str(opened, "deviceSecret")

        // Approve from another thread, once the poll below is already waiting.
        val approver = Thread {
          Thread.sleep(400)
          val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
          post(
            "/agent-access/$requestId?token=$operatorToken",
            "action=approve&csrf=${field(page, "csrf")}&scope=live&ttl=1800",
            contentType = "application/x-www-form-urlencoded",
          )
        }
        val started = System.currentTimeMillis()
        approver.start()
        val (code, polled) =
          post(
            "/agent-access/poll",
            """{"requestId":"$requestId","deviceSecret":"$secret","waitSeconds":10}""",
          )
        val elapsed = System.currentTimeMillis() - started
        approver.join()

        assertEquals(200, code)
        assertEquals("approved", str(polled, "status"))
        assertTrue(str(polled, "token").isNotEmpty())
        // It waited for the decision (rather than answering `pending` at once) …
        assertTrue(elapsed >= 400, "returned in ${elapsed}ms, before the approval happened")
        // … and returned on it, rather than sitting out the full wait.
        assertTrue(elapsed < 9_000, "held the poll open for ${elapsed}ms after the decision")
      }

      /** A wait that reaches its deadline says exactly what an immediate poll would have. */
      test("a wait that times out is an ordinary pending answer") {
        val (_, opened) = post("/agent-access/request", """{"scope":"live"}""")
        val started = System.currentTimeMillis()
        val (code, polled) =
          post(
            "/agent-access/poll",
            """{"requestId":"${str(opened, "requestId")}","deviceSecret":"${str(opened, "deviceSecret")}","waitSeconds":1}""",
          )
        val elapsed = System.currentTimeMillis() - started
        assertEquals(200, code)
        assertEquals("pending", str(polled, "status"))
        assertEquals(
          null,
          json(polled)["token"]?.jsonPrimitive?.contentOrNull,
          "a timed-out request must not mint a token",
        )
        assertTrue(grants.activeGrants().isEmpty())
        assertTrue(elapsed >= 900, "did not actually wait: ${elapsed}ms")
      }

      /**
       * Only `pending` is held. `unknown` (a wrong device secret) answers at once, so guessing
       * can't occupy connections.
       */
      test("a wrong device secret is refused immediately, however long a wait it asks for") {
        val (_, opened) = post("/agent-access/request", """{"scope":"live"}""")
        val started = System.currentTimeMillis()
        val (_, polled) =
          post(
            "/agent-access/poll",
            """{"requestId":"${str(opened, "requestId")}","deviceSecret":"wrong","waitSeconds":30}""",
          )
        val elapsed = System.currentTimeMillis() - started
        assertEquals("unknown", str(polled, "status"))
        assertTrue(elapsed < 2_000, "held a bad secret open for ${elapsed}ms")
      }

      /**
       * An absent `waitSeconds` keeps the original shape: answer now, come back in a few seconds.
       */
      test("a poll with no wait still answers immediately") {
        val (_, opened) = post("/agent-access/request", """{"scope":"live"}""")
        val started = System.currentTimeMillis()
        val (_, polled) =
          post(
            "/agent-access/poll",
            """{"requestId":"${str(opened, "requestId")}","deviceSecret":"${str(opened, "deviceSecret")}"}""",
          )
        assertEquals("pending", str(polled, "status"))
        assertTrue(System.currentTimeMillis() - started < 2_000)
      }

      /**
       * The MCP tool waits by default, briefly: the default must fit within common client read
       * timeouts (OkHttp's 10s, used here).
       */
      test("poll_access waits by default, and the default fits a conservative client") {
        assertTrue(
          ServeAgentGrants.DEFAULT_POLL_WAIT_SECONDS in 1 until 10,
          "the default wait must sit inside a 10s client read timeout",
        )
        assertTrue(
          ServeAgentGrants.DEFAULT_POLL_WAIT_SECONDS < ServeAgentGrants.MAX_POLL_WAIT_SECONDS,
        )

        val opened =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"request_access","arguments":{}}}""",
          )
        val payload = json(toolText(opened.second))
        val started = System.currentTimeMillis()
        // No waitSeconds: the tool should wait its default rather than answering at once, because a
        // client that says nothing is one that would otherwise call again in three seconds.
        val polled =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"poll_access","arguments":{"requestId":"${payload["requestId"]!!.jsonPrimitive.content}","deviceSecret":"${payload["deviceSecret"]!!.jsonPrimitive.content}"}}}""",
          )
        val elapsed = System.currentTimeMillis() - started
        assertEquals("pending", json(toolText(polled.second))["status"]!!.jsonPrimitive.content)
        assertTrue(elapsed >= 1_000, "answered in ${elapsed}ms; it did not wait at all")
      }

      test("preview grant initializes and reads a catalog resource") {
        val token = grantedToken(scope = "preview")
        val initialized = mcp(token, initializeRequest(1))
        assertEquals(200, initialized.first)
        val result = json(initialized.second)["result"]!!.jsonObject
        assertEquals(
          ServeCatalogMcp.MCP_PROTOCOL_VERSION,
          result["protocolVersion"]!!.jsonPrimitive.content,
        )

        val listed =
          mcp(
            token,
            """{"jsonrpc":"2.0","id":2,"method":"resources/list","params":{}}""",
          )
        val resources = json(listed.second)["result"]!!.jsonObject["resources"]!!.jsonArray
        // The viewer, the library app and the two catalogs' previews.
        assertEquals(4, resources.size)
        val uri =
          resources
            .single { it.jsonObject["uri"]!!.jsonPrimitive.content.contains("/demo/") }
            .jsonObject["uri"]!!
            .jsonPrimitive
            .content

        val projects =
          mcp(
            token,
            """{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"catalog_list_projects","arguments":{}}}""",
          )
        val projectText =
          json(projects.second)["result"]!!
            .jsonObject["content"]!!
            .jsonArray
            .single()
            .jsonObject["text"]!!
            .jsonPrimitive
            .content
        assertTrue(projectText.contains("\"workspaceId\":\"demo\""))
        assertTrue(projectText.contains("\"workspaceId\":\"other\""))

        val read =
          mcp(
            token,
            """{"jsonrpc":"2.0","id":3,"method":"resources/read","params":{"uri":"$uri"}}""",
          )
        val contents = json(read.second)["result"]!!.jsonObject["contents"]!!.jsonArray
        assertTrue(contents.single().jsonObject["blob"]!!.jsonPrimitive.content.isNotBlank())

        val storyDoc =
          mcp(
            token,
            """{"jsonrpc":"2.0","id":8,"method":"tools/call","params":{"name":"get-documentation-for-story","arguments":{"storyId":"demo::example"}}}""",
          )
        assertTrue(storyDoc.second.contains("compose-preview-mcp-storybook/v1"))
        assertTrue(storyDoc.second.contains("demo::example"))
      }

      test("catalog MCP accepts notifications and rejects hostile browser origins") {
        val token = grantedToken(scope = "preview")
        val notification = mcp(token, """{"jsonrpc":"2.0","method":"notifications/initialized"}""")
        assertEquals(202, notification.first)

        val hostileOrigin = mcp(token, initializeRequest(6), origin = "https://attacker.example")
        assertEquals(403, hostileOrigin.first)
        assertEquals("untrusted Origin", hostileOrigin.second)

        val unsupportedProtocol = mcp(token, initializeRequest(7), protocolVersion = "2099-01-01")
        assertEquals(400, unsupportedProtocol.first)
        assertTrue(unsupportedProtocol.second.contains("unsupported MCP protocol version"))
      }

      test("catalog MCP does not accept an ambient browser grant cookie") {
        val token = grantedToken(scope = "preview")
        val grant = assertNotNull(grants.grantForToken(token))
        val credential = assertNotNull(grants.browserCredentialFor(grant))
        val response =
          mcpAnonymous(
            """{"jsonrpc":"2.0","id":8,"method":"resources/list","params":{}}""",
            cookie = "${ServeAgentGrantCookie.NAME}=${credential.value}",
          )
        assertEquals(401, response.first)
        assertTrue(response.second.contains("short-lived preview grant"), response.second)
      }

      test("made to order MCP render requires live scope") {
        val previewToken = grantedToken(scope = "preview")
        val refused =
          mcp(
            previewToken,
            """{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"catalog":"demo","previewId":"example"}}}""",
          )
        assertTrue(refused.second.contains("'live' was not approved"))

        val liveToken = grantedToken(scope = "live")
        val rendered =
          mcp(
            liveToken,
            """{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"catalog":"demo","previewId":"example","observe":"png"}}}""",
          )
        val content = json(rendered.second)["result"]!!.jsonObject["content"]!!.jsonArray
        assertEquals(
          "image",
          content
            .single { it.jsonObject["type"]!!.jsonPrimitive.content == "image" }
            .jsonObject["type"]!!
            .jsonPrimitive
            .content,
        )

        val observed =
          mcp(
            liveToken,
            """{"jsonrpc":"2.0","id":6,"method":"tools/call","params":{"name":"catalog_render_preview","arguments":{"catalog":"demo","previewId":"example"}}}""",
          )
        val observation =
          json(observed.second)["result"]!!
            .jsonObject["content"]!!
            .jsonArray
            .single { it.jsonObject["type"]!!.jsonPrimitive.content == "text" }
            .jsonObject
        assertEquals("text", observation["type"]!!.jsonPrimitive.content)
        assertTrue(observation["text"]!!.jsonPrimitive.content.contains("\"sha256\""))
      }

      test("an empty body means the defaults, not a bad request") {
        val (code, body) = post("/agent-access/request", "")
        assertEquals(200, code)
        assertEquals("preview", str(body, "requestedScope"))
      }

      test("the approval page is refused without an operator identity") {
        val (_, opened) = post("/agent-access/request", "{}")
        val (code, body) = get("/agent-access/${str(opened, "requestId")}")
        assertEquals(401, code)
        // …and it must not leak the operator token while explaining how to present one.
        assertFalse(body.contains(operatorToken))
      }

      test("the approval page shows the code the agent printed") {
        val (_, opened) =
          post("/agent-access/request", """{"scope":"live","label":"fix &lt;#1&gt;"}""")
        val (code, page) = get("/agent-access/${str(opened, "requestId")}?token=$operatorToken")
        assertEquals(200, code)
        assertTrue(page.contains(str(opened, "userCode")))
        assertTrue(page.contains("Verification code"))
        // The device secret is never rendered — the page is a thing a human is invited to
        // screenshot.
        assertFalse(page.contains(str(opened, "deviceSecret")))
      }

      test("poll says pending until a human acts") {
        val (_, opened) = post("/agent-access/request", "{}")
        val (code, body) =
          post(
            "/agent-access/poll",
            """{"requestId":"${str(opened, "requestId")}","deviceSecret":"${str(opened, "deviceSecret")}"}""",
          )
        assertEquals(200, code)
        assertEquals("pending", str(body, "status"))
        assertFalse(body.contains("cpat_"))
      }

      test("a granted token opens a gate that was closed") {
        // Before: the gate is shut for an anonymous caller.
        assertEquals(404, get("/status.json").first)

        val token = grantedToken()
        val (code, body) = get("/status.json", token = token)
        assertEquals(200, code)
        assertTrue(body.contains("\"version\""))
      }

      test("a granted token also works as a bearer and as a query parameter") {
        val token = grantedToken()
        val bearer =
          Request.Builder()
            .url(url("/status.json"))
            .header("Authorization", "Bearer $token")
            .build()
        client.newCall(bearer).execute().use { assertEquals(200, it.code) }
        assertEquals(200, get("/status.json?token=$token").first)
      }

      test("whoami describes the grant without echoing it") {
        val token = grantedToken()
        val (code, body) = get("/agent-access/whoami", token = token)
        assertEquals(200, code)
        assertEquals(true, json(body)["active"]!!.jsonPrimitive.content.toBoolean())
        assertTrue(body.contains("\"live\""))
        assertFalse(body.contains(token))
        assertTrue(str(body, "fingerprint").length == 12)
      }

      test("whoami answers false rather than erroring for a caller with no grant") {
        val (code, body) = get("/agent-access/whoami", token = "cpat_notarealtokenatall00")
        assertEquals(200, code)
        assertEquals("false", json(body)["active"]!!.jsonPrimitive.content)
      }

      test("an agent can hand its own access back") {
        val token = grantedToken()
        assertEquals(200, get("/status.json", token = token).first)
        val (code, body) = post("/agent-access/revoke", "{}", token = token)
        assertEquals(200, code)
        assertEquals("true", json(body)["revoked"]!!.jsonPrimitive.content)
        assertEquals(404, get("/status.json", token = token).first)
      }

      test("a stale or forged csrf seal is refused") {
        val (_, opened) = post("/agent-access/request", "{}")
        val requestId = str(opened, "requestId")
        val (code, _) =
          post(
            "/agent-access/$requestId?token=$operatorToken",
            "action=approve&csrf=forged&scope=live&ttl=1800",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(403, code)
        // Nothing was minted.
        val (_, polled) =
          post(
            "/agent-access/poll",
            """{"requestId":"$requestId","deviceSecret":"${str(opened, "deviceSecret")}"}""",
          )
        assertEquals("pending", str(polled, "status"))
      }

      test("a grant cannot approve another grant") {
        val token = grantedToken()
        val (_, opened) = post("/agent-access/request", """{"scope":"playground"}""")
        val requestId = str(opened, "requestId")
        // The page itself is refused, so the agent never sees a seal to replay…
        assertEquals(401, get("/agent-access/$requestId", token = token).first)
        // …and posting a decision with the bearer is refused too.
        val (code, _) =
          post(
            "/agent-access/$requestId",
            "action=approve&csrf=anything&scope=playground&ttl=1800",
            contentType = "application/x-www-form-urlencoded",
            token = token,
          )
        assertEquals(401, code)
      }

      test("denying grants nothing and tells the agent so") {
        val (_, opened) = post("/agent-access/request", "{}")
        val requestId = str(opened, "requestId")
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        val (code, _) =
          post(
            "/agent-access/$requestId?token=$operatorToken",
            "action=deny&denyCsrf=${field(page, "denyCsrf")}",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(303, code)
        // The redirect lands on the approval link, which now reports the outcome — so a refresh
        // re-reads the decision rather than re-posting it.
        val (outcomeCode, outcome) = get("/agent-access/$requestId?token=$operatorToken")
        assertEquals(200, outcomeCode)
        assertTrue(outcome.contains("Access declined"))
        val (_, polled) =
          post(
            "/agent-access/poll",
            """{"requestId":"$requestId","deviceSecret":"${str(opened, "deviceSecret")}"}""",
          )
        assertEquals("denied", str(polled, "status"))
      }

      test("a poll with the wrong secret never collects the token") {
        val (_, opened) = post("/agent-access/request", "{}")
        val requestId = str(opened, "requestId")
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        post(
          "/agent-access/$requestId?token=$operatorToken",
          "action=approve&csrf=${field(page, "csrf")}&scope=preview&ttl=600",
          contentType = "application/x-www-form-urlencoded",
        )
        val (code, body) =
          post("/agent-access/poll", """{"requestId":"$requestId","deviceSecret":"wrong"}""")
        assertEquals(200, code)
        assertEquals("unknown", str(body, "status"))
        assertFalse(body.contains("cpat_"))
      }

      test("the operator sees pending requests and live grants on status") {
        val token = grantedToken()
        post("/agent-access/request", """{"label":"another ask"}""")
        val (code, page) = get("/status?token=$operatorToken")
        assertEquals(200, code)
        assertTrue(page.contains("Agent access"))
        assertTrue(page.contains("another ask"))
        assertTrue(page.contains("Revoke"))
        // The page lists grants by fingerprint; no token ever reaches the markup.
        assertFalse(page.contains(token))
        assertNotNull(grants.activeGrants().firstOrNull())
        assertTrue(page.contains(grants.activeGrants().first().fingerprint))
      }

      test("a grant holder reading status gets no revoke buttons") {
        val token = grantedToken()
        val (code, page) = get("/status", token = token)
        assertEquals(200, code)
        assertTrue(page.contains("Agent access"))
        assertFalse(page.contains("Revoke"))
      }

      test("a page served to a grant holder never carries the operator token") {
        val token = grantedToken()
        // Every generated link on a token-gated server carries `?token=`, so pages reachable with a
        // grant must use the grant's own token, never the operator credential.
        for (path in listOf("/", "/status", "/no-such-page")) {
          val (_, body) = get(path, token = token)
          assertFalse(
            body.contains(operatorToken),
            "$path leaked the operator token to a grant holder",
          )
        }
        // …and the substitution has to be a working credential, not a blank: the links it wired
        // must
        // still resolve for the reader they were wired for.
        val (code, page) = get("/status", token = token)
        assertEquals(200, code)
        assertTrue(page.contains("token=$token"), "the page's links carry the reader's own grant")
        assertEquals(200, get("/status.json?token=$token").first)
      }

      test("the operator still sees their own token in their own pages") {
        val (code, page) = get("/status?token=$operatorToken")
        assertEquals(200, code)
        assertTrue(page.contains("token=$operatorToken"), "an operator's own page is unchanged")
      }

      test("a preview grant cannot open the ingest lanes it was never shown") {
        // A `preview` grant must not satisfy the ingest-lane gate an operator opted into; the
        // consent
        // page says "browse".
        val token = grantedToken(scope = "preview")
        assertEquals(200, get("/status.json", token = token).first)
        assertEquals(404, post("/docs", "{}", token = token).first)
        assertEquals(404, post("/bundles/anything", "{}", token = token).first)
      }

      test("a preview grant is refused the live socket even with no github auth configured") {
        // The live gate used to check `githubAuth` before the grant, so without OAuth every grant
        // passed it. Checked on the socket, the live lane.
        val refusal = socketCloseReason(grantedToken(scope = "preview"))
        assertTrue(
          refusal.contains("live not approved"),
          "a preview grant should be refused the live lane, got: $refusal",
        )
        // A `live` grant gets past the scope check; whatever happens next is not about the scope.
        val allowed = socketCloseReason(grantedToken(scope = "live"))
        assertFalse(allowed.contains("live not approved"), "a live grant was refused: $allowed")
      }

      test("a preview grant may replay a render but not commission one") {
        val preview = grantedToken(scope = "preview")
        // A bare replay is what `preview` means, and stays available.
        assertTrue(get("/render/Anything.png", token = preview).first != 403)
        // An override turns the same route into a live render — that is `live`, and was not
        // approved.
        assertEquals(403, get("/render/Anything.png?uiMode=dark", token = preview).first)
        // …as does asking for a product only a daemon can produce.
        assertEquals(403, get("/render/Anything.svg", token = preview).first)
        // The whole-catalog zip renders every preview, so it wants `live` too.
        assertEquals(403, get("/bundle.zip", token = preview).first)
      }

      test("a preview grant replays a staged player capture but never commissions one") {
        val preview = grantedToken(scope = "preview")
        // A bare player selection naming a staged lane is a replay of published bytes, so it's
        // answered
        // for a `preview` grant.
        val staged = get("/render/example.png?rcPlayer=cmp-jvm", token = preview)
        assertEquals(200, staged.first)

        // The admission is the lane's, not the parameter's: a preview with no staged row reaches
        // the
        // subprocess instead, and is refused there.
        assertEquals(403, get("/render/Anything.png?rcPlayer=cmp-jvm", token = preview).first)

        // A client-side backend is a bad parameter (`ServeOverrides.parse`, 400), not a scope
        // refusal.
        assertEquals(400, get("/render/example.png?rcPlayer=cmp-wasm", token = preview).first)

        // Still only *bare*. Anything alongside the player selection is a real override again, and
        // `scroll` is a full-page capture made to order however published the player's lane is.
        assertEquals(
          403,
          get("/render/example.png?rcPlayer=cmp-jvm&uiMode=dark", token = preview).first,
        )
        assertEquals(
          403,
          get("/render/example.png?rcPlayer=cmp-jvm&scroll=1", token = preview).first,
        )

        // A `live` grant reaches all of them, so the refusals above are the scope talking and not a
        // route that is broken for everyone.
        val live = grantedToken(scope = "live")
        assertTrue(get("/render/example.png?rcPlayer=cmp-jvm", token = live).first != 403)
        assertTrue(
          get("/render/example.png?rcPlayer=cmp-jvm&uiMode=dark", token = live).first != 403,
        )
      }

      test("an override-free browse is never refused for having no bytes in hand yet") {
        // `bakedRender` is local-only, so a cold catalog's not-yet-fetched image answers null from
        // the
        // `cached` chain and `render` fetches it. That null must not be read as "commissioning a
        // render": ordinary browsing is never a 403.
        val preview = grantedToken(scope = "preview")

        assertTrue(get("/render/example.png", token = preview).first != 403)
        assertTrue(get("/render/Anything.png", token = preview).first != 403)
      }

      test("a preview grant is refused every route that puts the daemon to work") {
        val preview = grantedToken(scope = "preview")
        // Presence pings keep a daemon warm; the storybook frame has no baked lane at all; the
        // theme
        // lease is permission to run a burst of live renders.
        assertEquals(403, post("/api/presence", "{}", token = preview).first)
        assertEquals(403, get("/iframe.html?id=Anything", token = preview).first)
        assertEquals(403, post("/api/theme-render-lease", "{}", token = preview).first)
      }

      for (path in listOf("/", "/api/previews", "/status", "/p/Anything", "/index.json")) {
        test("a preview grant keeps every route that only replays what exists: $path") {
          val preview = grantedToken(scope = "preview")

          assertTrue(
            get(path, token = preview).first != 403,
            "$path should be readable with a preview grant",
          )
        }
      }

      test("a grant in the query is not shadowed by an unrelated bearer") {
        // `share-preview --mechanism serve` sends the host credential in `?token=` and a GitHub
        // token
        // as a bearer; reading by precedence let the GitHub token hide the grant.
        val token = grantedToken()
        val request =
          Request.Builder()
            .url(url("/status.json?token=$token"))
            .header("Authorization", "Bearer gho_an_unrelated_github_token")
            .build()
        client.newCall(request).execute().use { assertEquals(200, it.code) }
      }

      test("denying a request someone else already approved says so") {
        val (_, opened) = post("/agent-access/request", "{}")
        val requestId = str(opened, "requestId")
        val (_, page) = get("/agent-access/$requestId?token=$operatorToken")
        // A second operator holds the same page; the first approves.
        post(
          "/agent-access/$requestId?token=$operatorToken",
          "action=approve&csrf=${field(page, "csrf")}&scope=preview&ttl=600",
          contentType = "application/x-www-form-urlencoded",
        )
        // The second clicks Deny. Telling them "nothing was granted" would be a false assurance.
        val (code, body) =
          post(
            "/agent-access/$requestId?token=$operatorToken",
            "action=deny&denyCsrf=${field(page, "denyCsrf")}",
            contentType = "application/x-www-form-urlencoded",
          )
        assertEquals(409, code)
        assertTrue(body.contains("Already decided"))
        assertFalse(body.contains("Nothing was granted"))
      }

      test("a live grant may commission a render") {
        val live = grantedToken(scope = "live")
        assertTrue(get("/render/Anything.png?uiMode=dark", token = live).first != 403)
        assertTrue(get("/bundle.zip", token = live).first != 403)
      }

      test("an approver on a private server must hold the browse token, not merely a session") {
        // No GitHub auth here, so the operator branch is what runs — and it compares against
        // `--token`
        // specifically. A caller with a grant, or with nothing, is not an approver.
        val (_, opened) = post("/agent-access/request", "{}")
        val requestId = str(opened, "requestId")
        assertEquals(401, get("/agent-access/$requestId").first)
        assertEquals(401, get("/agent-access/$requestId?token=wrong-token").first)
        assertEquals(200, get("/agent-access/$requestId?token=$operatorToken").first)
      }

      test("status json reports the lane by fingerprint") {
        val token = grantedToken()
        val (code, body) = get("/status.json?token=$operatorToken")
        assertEquals(200, code)
        val access = json(body)["agentAccess"]!!.jsonObject
        assertEquals("1", access["activeGrants"]!!.jsonPrimitive.content)
        assertEquals("playground", access["maxScope"]!!.jsonPrimitive.content)
        assertFalse(body.contains(token))
      }
    }
}

private val operatorToken = "operator-secret-token"

private fun field(html: String, name: String): String =
  Regex("name=\"$name\" value=\"([^\"]*)\"").find(html)?.groupValues?.get(1)
    ?: error("no $name field in the page")

private fun json(text: String) = Json.parseToJsonElement(text).jsonObject

private fun str(text: String, key: String) = json(text)[key]!!.jsonPrimitive.content

/** The text content of a tool result. */
private fun toolText(body: String): String =
  json(body)["result"]!!
    .jsonObject["content"]!!
    .jsonArray[0]
    .jsonObject["text"]!!
    .jsonPrimitive
    .content

private fun initializeRequest(id: Int): String =
  """{"jsonrpc":"2.0","id":$id,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}}"""
