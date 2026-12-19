package ee.schimke.composeai.cli.serve

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * The UI builder's MCP tools, answered by the process that holds the design state.
 *
 * On a box that runs the builder in its own container (`SERVE_UI_BUILDER_EXTERNAL=1`), this process
 * holds no designs. It used to open a design store anyway: the `catalogs.json` editor pin gave it
 * an editor directory, and the store defaulted to `ui-builder-state` beside `--catalogs-file`,
 * which is the same directory the builder's container owns. Agents calling `ui_builder_*` tools on
 * this `/mcp` then edited a second in-memory copy that the editor never saw, and both processes
 * wrote one directory.
 *
 * With `--ui-builder-upstream`, no store is opened here. `tools/list` carries the upstream's
 * `ui_builder_*` declarations, and a `tools/call` of one of them, or a `resources/read` of a
 * builder resource, is sent there unchanged with the caller's credentials, and its answer returned
 * as it came. The upstream checks the grant itself.
 */
class ServeUiBuilderMcpUpstream(
  private val base: URI,
  /**
   * The host the upstream is reached at from outside (`--ui-builder-host`, ui.coo.ee), so the links
   * it writes into answers (render PNGs, editor URLs) lead back to it rather than to this process.
   */
  private val publicHost: String?,
  private val client: HttpClient =
    HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
  private val clock: () -> Long = System::currentTimeMillis,
) {
  private val endpoint: URI = base.resolve("/mcp")

  private class Cached(val tools: List<JsonObject>, val atMillis: Long)

  private val cached = AtomicReference<Cached?>(null)

  /** A forwarded answer: the upstream's status, type and body, and its auth challenge. */
  class Answer(
    val status: Int,
    val contentType: String?,
    val body: String,
    val wwwAuthenticate: String?,
  )

  /** Whether [request] is answered upstream. */
  fun forwards(request: JsonObject): Boolean {
    val params = request["params"] as? JsonObject ?: return false
    return when ((request["method"] as? JsonPrimitive)?.contentOrNull) {
      "tools/call" -> isBuilderTool((params["name"] as? JsonPrimitive)?.contentOrNull)
      "resources/read" ->
        (params["uri"] as? JsonPrimitive)?.contentOrNull?.let { uri ->
          uri.startsWith(BUILDER_RESOURCE_PREFIX) || uri == ServeUiBuilderEditorApp.RESOURCE_URI
        } == true
      else -> false
    }
  }

  /**
   * The upstream's builder tools, for this server's `tools/list`. Refetched at most every
   * [REFRESH_MILLIS]; an unreachable upstream keeps the last list, or lists none.
   */
  fun tools(): List<JsonObject> {
    val now = clock()
    cached
      .get()
      ?.takeIf { now - it.atMillis < REFRESH_MILLIS }
      ?.let {
        return it.tools
      }
    val fetched = runCatching {
      fetchTools()
    }
      .onFailure {
        System.err.println("serve: UI-builder upstream tools/list failed: ${it.message}")
      }
      .getOrNull()
    if (fetched != null) {
      cached.set(Cached(fetched, now))
      return fetched
    }
    // Retry soon rather than on the next full interval.
    val last = cached.get()?.tools.orEmpty()
    cached.set(Cached(last, now - REFRESH_MILLIS + RETRY_MILLIS))
    return last
  }

  /** Sends [body], a JSON-RPC message [forwards] accepted, with the caller's credentials. */
  suspend fun forward(
    body: String,
    header: (String) -> String?,
    forwardedProto: String?,
  ): Answer {
    val request =
      HttpRequest.newBuilder(endpoint)
        .timeout(CALL_TIMEOUT)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .apply {
          for (name in FORWARDED_HEADERS) header(name)?.let { header(name, it) }
          (publicHost ?: header("X-Forwarded-Host"))?.let { header("X-Forwarded-Host", it) }
          forwardedProto?.let { header("X-Forwarded-Proto", it) }
        }
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build()
    val response =
      withContext(Dispatchers.IO) {
        client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
      }
    return Answer(
      status = response.statusCode(),
      contentType = response.headers().firstValue("Content-Type").orElse(null),
      body = response.body(),
      wwwAuthenticate = response.headers().firstValue("WWW-Authenticate").orElse(null),
    )
  }

  /**
   * A signed builder image (`/mcp/render.png?uri=compose-preview://ui-builder…`), fetched from the
   * upstream by the same path and query; null when it does not have it.
   */
  suspend fun image(pathAndQuery: String): ByteArray? {
    require(pathAndQuery.startsWith("/")) { "a path, not a URL" }
    val request =
      HttpRequest.newBuilder(base.resolve(pathAndQuery)).timeout(LIST_TIMEOUT).GET().build()
    val response =
      withContext(Dispatchers.IO) {
        client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).await()
      }
    return response.body().takeIf { response.statusCode() == 200 }
  }

  private fun fetchTools(): List<JsonObject> {
    val body = buildJsonObject {
      put("jsonrpc", "2.0")
      put("id", 1)
      put("method", "tools/list")
    }
    val request =
      HttpRequest.newBuilder(endpoint)
        .timeout(LIST_TIMEOUT)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
        .build()
    val response = client.send(request, HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
    val tools =
      ((JSON.parseToJsonElement(response.body()).jsonObject["result"] as? JsonObject)?.get("tools")
          as? JsonArray)
        .orEmpty()
    return tools
      .mapNotNull { it as? JsonObject }
      .filter {
        isBuilderTool((it["name"] as? JsonPrimitive)?.contentOrNull)
      }
  }

  companion object {
    /** Every builder tool's wire name starts with this; no catalog tool's does. */
    const val TOOL_PREFIX = "ui_builder_"

    /** The builder's resources (`ui_builder_view` and the matrix render). */
    const val BUILDER_RESOURCE_PREFIX = "compose-preview://ui-builder"

    /** The credentials the upstream judges a call by, and the protocol version it answers in. */
    private val FORWARDED_HEADERS =
      listOf(ServeHttpServer.TOKEN_HEADER, "Authorization", "Cookie", "MCP-Protocol-Version")

    private const val REFRESH_MILLIS = 5 * 60_000L
    private const val RETRY_MILLIS = 15_000L
    private val LIST_TIMEOUT: Duration = Duration.ofSeconds(15)

    /** Long enough for the builder's waits (`ui_builder_await_*`) and a cold native render. */
    private val CALL_TIMEOUT: Duration = Duration.ofMinutes(16)

    private val JSON = Json { ignoreUnknownKeys = true }

    fun isBuilderTool(name: String?): Boolean = name?.startsWith(TOOL_PREFIX) == true
  }
}
