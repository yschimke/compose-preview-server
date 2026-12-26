package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantScope
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Whether presenting nothing is enough, over real HTTP, on a public box and on a token-gated one.
 *
 * The bug this pins down was not a refused tool call — it was a refused *handshake*. A client
 * issues `resources/list` before it calls anything, so a `401` there made a fresh client report the
 * whole server as needing authorization and stop, including the two tools whose only purpose is to
 * obtain a grant. On a `--public` box that refusal also protected nothing: `GET /api/previews`
 * already answers an anonymous caller with the very same listing.
 *
 * So the rung moved, not the method — only the bottom one, and only where the box already
 * publishes. The token-gated case here is the half that matters most: it must still say no.
 */
val ServeMcpAnonymousPreviewTest by testSuite {
  testFixture {
    object {
      val servers = mutableListOf<ServeHttpServer>()

      val registries = mutableListOf<ServeSessionRegistry>()

      lateinit var lastGrants: ServeAgentGrantStore

      fun start(isPublic: Boolean): ServeHttpServer {
        val registry = ServeSessionRegistry(open = { null }).also { registries += it }
        val dir = Files.createTempDirectory("anon").toFile().also { it.deleteOnExit() }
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
        val grants =
          ServeAgentGrantStore(maxScope = AgentGrantScope.PLAYGROUND).also { lastGrants = it }
        return ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = operatorToken,
            sessions = registry,
            defaultSessionId = "demo",
            isPublic = isPublic,
            agentGrants = grants,
            catalogMcpEnabled = true,
            machineAuthorization =
              ServeMachineAuthorization(operatorToken, null, grants, isPublic = isPublic),
          )
          .also {
            it.start()
            servers += it
          }
      }

      val client = OkHttpClient.Builder().followRedirects(false).build()

      fun mcp(server: ServeHttpServer, body: String): Pair<Int, String> {
        val request =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/mcp")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }

      fun mcpWithChallenge(
        server: ServeHttpServer,
        body: String,
      ): Triple<Int, String, String?> {
        val request =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/mcp")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use {
          return Triple(it.code, it.body.string(), it.header("WWW-Authenticate"))
        }
      }

      fun tearDown() {
        servers.forEach { it.stop() }
        registries.forEach { it.close() }
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("a public box completes the handshake with no credential at all") {
        val (code, body) = mcp(start(isPublic = true), resourcesList)
        assertEquals(200, code, body)
        // …and it is the real listing, not an empty stub standing in for one.
        assertTrue(body.contains("\"resources\""), body)
      }

      test("a token-gated box still refuses the same handshake") {
        // The half that must not regress: a private box's catalogs are not published, so this
        // listing
        // is content, and no handshake convenience buys it.
        val (code, body) = mcp(start(isPublic = false), resourcesList)
        assertEquals(401, code, body)
      }

      test("a public box still refuses what costs it something") {
        // Reading what is already published is one thing; spending the machine is another. A live
        // render is above the rung anonymity satisfies, so it is refused even here.
        //
        // With no credential at all the refusal is a transport 401 carrying a WWW-Authenticate
        // challenge, because that, and not a 200 tool error, is what makes an OAuth-capable MCP
        // client
        // (Claude's "sign in when needed") run its authorization flow and retry this call. The body
        // still says what was missing and how to look without it, for a client that cannot.
        val (code, body, challenge) = mcpWithChallenge(start(isPublic = true), liveCall)
        assertEquals(401, code, body)
        assertTrue(challenge.orEmpty().startsWith("Bearer "), challenge)
        assertTrue(
          challenge.orEmpty().contains("resource_metadata=\"") &&
            challenge.orEmpty().contains(ServeMcpOAuth.PROTECTED_RESOURCE_METADATA_MCP_PATH),
          challenge,
        )
        assertTrue(body.contains("\"requiredScope\":\"live\""), body)
        assertTrue(body.contains("live grant scope is required"), body)
        // …and says how to look without one: the published render needs only preview scope.
        assertTrue(body.contains("resources/read"), body)
      }

      test("a revoked token is challenged like no token at all") {
        // An OAuth client whose token lapsed must be told to sign in again; a 200 would strand it.
        val server = start(isPublic = true)
        val request =
          requireNotNull(
            lastGrants.openRequest(
              label = "lapsed",
              client = "test",
              requestedScope = AgentGrantScope.LIVE,
              requestedTtlSeconds = 600,
            ),
          )
        val grant =
          requireNotNull(
            lastGrants.approve(
              request.id,
              approvedBy = "operator",
              scope = AgentGrantScope.LIVE,
              ttlSeconds = 600,
            ),
          )
        assertTrue(lastGrants.revoke(grant.id, "test"))
        val call = liveCall.replace(""""overrides":""", """"token":"${grant.token}","overrides":""")
        val (code, body, challenge) = mcpWithChallenge(server, call)
        assertEquals(401, code, body)
        assertTrue(challenge.orEmpty().startsWith("Bearer "), challenge)
      }

      test("a presented token without live scope is declined as a tool error, not challenged") {
        // A credential that was presented and found wanting would be declined again after a
        // sign-in,
        // so it stays a 200 tool error rather than restarting the client's authorization.
        val server = start(isPublic = true)
        val request =
          requireNotNull(
            lastGrants.openRequest(
              label = "preview only",
              client = "test",
              requestedScope = AgentGrantScope.PREVIEW,
              requestedTtlSeconds = 600,
            ),
          )
        val token =
          requireNotNull(
              lastGrants.approve(
                request.id,
                approvedBy = "operator",
                scope = AgentGrantScope.PREVIEW,
                ttlSeconds = 600,
              ),
            )
            .token
        val call = liveCall.replace(""""overrides":""", """"token":"$token","overrides":""")
        val (code, body) = mcp(server, call)
        assertEquals(200, code, body)
        assertTrue(body.contains("\"isError\":true"), body)
      }

      test("an override-free render without a live grant returns the published snapshot") {
        // Agents call catalog_render_preview to look at a library component before they think of
        // resources/read; every eval run on yschimke/compose-ag-plugin#64 spent three calls on the
        // refusal and then read these same bytes.
        val (code, body) = mcp(start(isPublic = true), publishedCall)
        assertEquals(200, code, body)
        assertTrue(!body.contains("\"isError\":true"), body)
        assertTrue(body.contains("\"type\":\"image\""), body)
        assertTrue(body.contains("\\\"published\\\":true"), body)
      }

      for (tool in
        listOf(
          "catalog_render_preview",
          "catalog_render_matrix",
          "catalog_get_preview_data",
          "catalog_diff_semantics",
        )) {
        test("a call missing its arguments is told what is missing before any grant: $tool") {
          val server = start(isPublic = true)

          val (code, body) =
            mcp(server, argumentlessLiveCall.replace("catalog_render_preview", tool))
          assertEquals(200, code, "$tool: $body")
          assertTrue(body.contains("\"isError\":true"), "$tool: $body")
          assertTrue(body.contains("missing: catalog, previewId"), "$tool: $body")
          assertFalse(body.contains("live grant"), "$tool: $body")
        }
      }
    }
}

private val operatorToken = "operator-secret-token"

private val resourcesList = """{"jsonrpc":"2.0","id":1,"method":"resources/list","params":{}}"""

private val liveCall =
  """{"jsonrpc":"2.0","id":1,"method":"tools/call",""" +
    """"params":{"name":"catalog_render_preview",""" +
    """"arguments":{"catalog":"demo","previewId":"example","overrides":{"uiMode":"dark"}}}}"""

private val publishedCall =
  """{"jsonrpc":"2.0","id":1,"method":"tools/call",""" +
    """"params":{"name":"catalog_render_preview",""" +
    """"arguments":{"catalog":"demo","previewId":"example","observe":"png"}}}"""

private val argumentlessLiveCall =
  """{"jsonrpc":"2.0","id":1,"method":"tools/call",""" +
    """"params":{"name":"catalog_render_preview","arguments":{}}}"""
