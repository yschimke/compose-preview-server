package ee.schimke.composeai.cli.serve

import com.sun.net.httpserver.HttpServer
import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantScope
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * preview.coo.ee's `/mcp` answered agents' `ui_builder_*` calls from a design store of its own,
 * opened over the builder container's directory, so their edits never reached the editor. With an
 * upstream, those calls go to the process that holds the designs, unchanged and with the caller's
 * credentials.
 */
val ServeUiBuilderMcpUpstreamTest by testSuite {
  testFixture {
    object {
      val seen = ConcurrentLinkedQueue<Seen>()

      val imageQueries = ConcurrentLinkedQueue<String>()

      val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
          createContext("/mcp/render.png") { exchange ->
            imageQueries += exchange.requestURI.rawQuery
            val bytes = PNG
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
          }
          createContext("/mcp") { exchange ->
            val body = exchange.requestBody.readBytes().decodeToString()
            seen +=
              Seen(
                body,
                listOf(
                    ServeHttpServer.TOKEN_HEADER,
                    "Authorization",
                    "Cookie",
                    "X-Forwarded-Host",
                    "X-Forwarded-Proto",
                  )
                  .associateWith { exchange.requestHeaders.getFirst(it) },
              )
            val method = Json.parseToJsonElement(body).jsonObject["method"]!!.jsonPrimitive.content
            val (status, reply) =
              when (method) {
                "tools/list" ->
                  200 to
                    """{"jsonrpc":"2.0","id":1,"result":{"tools":[
                  {"name":"ui_builder_get_design","inputSchema":{"type":"object"}},
                  {"name":"catalog_list_projects","inputSchema":{"type":"object"}}]}}"""
                else -> 401 to """{"jsonrpc":"2.0","id":7,"result":{"content":[]}}"""
              }
            exchange.responseHeaders.add("Content-Type", "application/json")
            if (status == 401) exchange.responseHeaders.add("WWW-Authenticate", "Bearer")
            val bytes = reply.encodeToByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
          }
          start()
        }

      val upstream =
        ServeUiBuilderMcpUpstream(URI("http://127.0.0.1:${server.address.port}"), "ui.coo.ee")

      val registry = ServeSessionRegistry(open = { null })

      val grants =
        ServeAgentGrantStore(maxScope = AgentGrantScope.PLAYGROUND, maxGrantTtlSeconds = 3600)

      /** This process: catalogs and `/mcp`, no design store, the builder upstream. */
      val preview: ServeHttpServer by lazy {
        val dir = Files.createTempDirectory("upstream").toFile().also { it.deleteOnExit() }
        File(dir, "index.html").writeText("<html></html>")
        registry.register("demo", host = ServeBundleHost(dir, label = "demo"), pinned = true)
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = OPERATOR_TOKEN,
            sessions = registry,
            defaultSessionId = "demo",
            isPublic = false,
            agentGrants = grants,
            catalogMcpEnabled = true,
            machineAuthorization =
              ServeMachineAuthorization(OPERATOR_TOKEN, githubAuth = null, agentGrants = grants),
            uiBuilderUpstream = upstream,
          )
          .also { it.start() }
      }

      val previewStarted = lazy { preview }

      fun stop() {
        server.stop(0)
        if (previewStarted.isInitialized()) preview.stop()
        registry.close()
      }

      fun postMcp(body: String, queryToken: Boolean = false): Pair<Int, String> {
        val request =
          Request.Builder()
            .url(
              "http://127.0.0.1:${previewStarted.value.port}/mcp" +
                if (queryToken) "?token=$OPERATOR_TOKEN" else "",
            )
            .post(body.toRequestBody("application/json".toMediaType()))
            .apply { if (!queryToken) header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN) }
            .header("Accept", "application/json")
            .build()
        OkHttpClient().newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }
    }
  }
    .closeWith { stop() }
    .asContextForEach {
      test("only the builder's tool calls and resources are forwarded") {
        assertTrue(
          upstream.forwards(
            message("""{"method":"tools/call","params":{"name":"ui_builder_apply"}}"""),
          ),
        )
        assertTrue(
          upstream.forwards(
            message(
              """{"method":"resources/read","params":{"uri":"compose-preview://ui-builder-view/x"}}""",
            ),
          ),
        )
        // The editor MCP App the upstream's tool declarations advertise.
        assertTrue(
          upstream.forwards(
            message(
              """{"method":"resources/read","params":{"uri":"${ServeUiBuilderEditorApp.RESOURCE_URI}"}}""",
            ),
          ),
        )
        assertFalse(
          upstream.forwards(
            message("""{"method":"tools/call","params":{"name":"catalog_render_preview"}}"""),
          ),
        )
        assertFalse(
          upstream.forwards(
            message("""{"method":"tools/call","params":{"name":"request_access"}}"""),
          ),
        )
        assertFalse(upstream.forwards(message("""{"method":"tools/list","params":{}}""")))
      }

      test("tools are the upstream's builder tools only") {
        val names = upstream.tools().map { it["name"]!!.jsonPrimitive.content }
        assertEquals(listOf("ui_builder_get_design"), names)
        // Cached: a second listing does not ask again.
        upstream.tools()
        assertEquals(1, seen.size)
      }

      test(
        "a call goes upstream unchanged with the caller's credentials and comes back as it was",
      ) {
        val body =
          """{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"ui_builder_get_design"}}"""
        val headers =
          mapOf(
            ServeHttpServer.TOKEN_HEADER to "grant-token",
            "Authorization" to "Bearer grant-token",
            "X-Forwarded-Host" to "preview.coo.ee",
          )
        val answer = runBlocking { upstream.forward(body, headers::get, "https") }
        assertEquals(401, answer.status)
        assertEquals("Bearer", answer.wwwAuthenticate)
        assertEquals("""{"jsonrpc":"2.0","id":7,"result":{"content":[]}}""", answer.body)
        val sent = seen.single()
        assertEquals(body, sent.body)
        assertEquals("grant-token", sent.headers[ServeHttpServer.TOKEN_HEADER])
        assertEquals("Bearer grant-token", sent.headers["Authorization"])
        // Links it writes lead back to the builder's own host, not to this process.
        assertEquals("ui.coo.ee", sent.headers["X-Forwarded-Host"])
        assertEquals("https", sent.headers["X-Forwarded-Proto"])
      }

      test(
        "this server's mcp lists the builder's tools and answers their calls from the upstream",
      ) {
        val (listed, list) = postMcp("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")
        assertEquals(200, listed)
        assertTrue("\"ui_builder_get_design\"" in list, list)

        val call =
          """{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"ui_builder_get_design","arguments":{"designId":"d"}}}"""
        val (status, body) = postMcp(call)
        // The upstream's own answer, status included: it judged the credential, not this process.
        assertEquals(401, status)
        assertEquals("""{"jsonrpc":"2.0","id":7,"result":{"content":[]}}""", body)
        val forwarded = seen.last()
        assertEquals(call, forwarded.body)
        assertEquals(OPERATOR_TOKEN, forwarded.headers[ServeHttpServer.TOKEN_HEADER])
      }

      test("a token the caller sent as a query parameter reaches the upstream") {
        val call =
          """{"jsonrpc":"2.0","id":8,"method":"tools/call","params":{"name":"ui_builder_get_design","arguments":{"designId":"d"}}}"""
        postMcp(call, queryToken = true)
        assertEquals(OPERATOR_TOKEN, seen.last().headers[ServeHttpServer.TOKEN_HEADER])
      }

      test(
        "a builder view's signed link, which carries this origin, is fetched from the upstream",
      ) {
        val query = "uri=compose-preview%3A%2F%2Fui-builder-view%2Fkey&exp=1&sig=signature"
        val request =
          Request.Builder()
            .url("http://127.0.0.1:${previewStarted.value.port}/mcp/render.png?$query")
            .build()
        OkHttpClient().newCall(request).execute().use {
          assertEquals(200, it.code)
          assertTrue(PNG.contentEquals(it.body.bytes()))
        }
        assertEquals(query, imageQueries.single())
      }

      test("the schemas the builder's tools name are listed and served here") {
        val (_, list) = postMcp("""{"jsonrpc":"2.0","id":3,"method":"resources/list"}""")
        assertTrue(UiBuilderJsonSchemas.DOCUMENT_URI in list, list)
        val (status, read) =
          postMcp(
            """{"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"${UiBuilderJsonSchemas.MUTATION_URI}"}}""",
          )
        assertEquals(200, status)
        assertTrue(UiBuilderJsonSchemas.MEDIA_TYPE in read, read)
      }

      test("catalog tools stay here") {
        val (status, _) =
          postMcp("""{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"status"}}""")
        assertEquals(200, status)
        assertTrue(seen.none { "tools/call" in it.body }, "a catalog call went to the builder")
      }

      test("an unreachable upstream lists no tools rather than failing") {
        server.stop(0)
        assertEquals(emptyList(), upstream.tools())
      }
    }
}

private const val OPERATOR_TOKEN = "operator-secret-token"

private val PNG =
  byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())

private class Seen(val body: String, val headers: Map<String, String?>)

private fun message(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject
