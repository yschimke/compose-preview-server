package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * #1162: an agent called the hosted `catalog_list_previews` with `{}` and waited out its client's
 * three minute timeout, because the call resumed and serialised every catalog in turn.
 *
 * Every catalog here is registered suspended, and resuming one takes longer than the whole bound
 * these tests allow, so any call that still wakes a catalog fails on time rather than passing
 * slowly.
 */
val ServeCatalogMcpListingBoundsTest by testSuite {
  testFixture {
    object {
      val opened = AtomicInteger()

      val registry =
        ServeSessionRegistry(
          open = {
            opened.incrementAndGet()
            Thread.sleep(RESUME_MILLIS)
            null
          },
        )

      val mcp =
        ServeCatalogMcp(registry, Semaphore(1)).also {
          CATALOGS.forEach { id -> registry.register(id, stateFor(id)) }
        }

      fun request(method: String, params: String): JsonObject {
        val started = System.nanoTime()
        val reply = runBlocking {
          mcp.handle(
            Json.parseToJsonElement(
                """{"jsonrpc":"2.0","id":1,"method":"$method","params":$params}""",
              )
              .jsonObject,
          ) {
            ServeMachineAuthorization.Decision.Authorized("agent:test")
          }
        }
        val elapsedMillis = (System.nanoTime() - started) / 1_000_000
        assertTrue(elapsedMillis < BOUND_MILLIS, "$method $params took ${elapsedMillis}ms")
        assertEquals(0, opened.get(), "$method $params resumed a catalog")
        return requireNotNull(reply.body)
      }

      fun tool(name: String, arguments: String = "{}"): JsonObject =
        request("tools/call", """{"name":"$name","arguments":$arguments}""")["result"]!!.jsonObject
    }
  }
    .asContextForEach {
      test(
        "catalog_list_previews without a catalog refuses at once, naming the catalogs and the local server",
      ) {
        val result = tool("catalog_list_previews")

        assertTrue(result.isError(), result.toString())
        val text = result.text()
        assertTrue("'catalog'" in text, text)
        CATALOGS.forEach { assertTrue(it in text, "missing $it: $text") }
        assertTrue("catalog_list_projects" in text, text)
        assertTrue("compose-preview-mcp" in text, text)
      }

      test("catalog_list_previews with an unknown catalog refuses at once") {
        val result = tool("catalog_list_previews", """{"catalog":"nope"}""")

        assertTrue(result.isError(), result.toString())
        assertTrue("no such catalog 'nope'" in result.text(), result.text())
      }

      test("catalog_list_data_products without a catalog refuses at once") {
        val result = tool("catalog_list_data_products")

        assertTrue(result.isError(), result.toString())
        assertTrue("compose-preview-mcp" in result.text(), result.text())
      }

      test("catalog_list_projects reports every catalog without resuming any") {
        val result = tool("catalog_list_projects")

        assertFalse(result.isError(), result.toString())
        val projects = Json.parseToJsonElement(result.text()).jsonObject["projects"]!!.jsonArray
        assertEquals(CATALOGS, projects.map { it.jsonObject["catalog"]!!.jsonPrimitive.content })
        projects.forEach {
          assertEquals(2, it.jsonObject["previewCount"]!!.jsonPrimitive.int)
          assertTrue(it.jsonObject["label"]!!.jsonPrimitive.content.endsWith(" label"))
        }
      }

      test("status reports every catalog without resuming any") {
        val result = tool("status")

        assertFalse(result.isError(), result.toString())
        val projects = Json.parseToJsonElement(result.text()).jsonObject["projects"]!!.jsonArray
        assertEquals(CATALOGS.size, projects.size)
      }

      test("list-all-documentation lists every catalog's stories without resuming any") {
        val result = tool("list-all-documentation")

        assertFalse(result.isError(), result.toString())
        assertEquals(
          CATALOGS.size * 2,
          Json.parseToJsonElement(result.text()).jsonObject["count"]!!.jsonPrimitive.int,
        )
      }

      for (id in CATALOGS) {
        test("resources list names every preview without resuming any: $id") {
          val resources =
            request("resources/list", "{}")["result"]!!.jsonObject["resources"]!!.jsonArray

          val uris = resources.map { it.jsonObject["uri"]!!.jsonPrimitive.content }
          assertTrue(uris.any { "/$id/" in it }, "missing $id: $uris")
        }
      }
    }
}

private val CATALOGS = listOf("compose-m3", "m3-catalog", "wear-m3")

private const val RESUME_MILLIS = 3_000L

private const val BOUND_MILLIS = 2_000L

private fun stateFor(id: String): ServeSessionState =
  ServeSessionState(
    descriptor = File("daemon-launch.json"),
    workspaceRoot =
      Files.createTempDirectory("catalog-mcp-bounds").toFile().also { it.deleteOnExit() },
    workspaceName = id,
    previews = listOf(ServePreview("$id-a", "A"), ServePreview("$id-b", "B")),
    label = "$id label",
  )

private fun JsonObject.isError() = this["isError"]?.jsonPrimitive?.content == "true"

private fun JsonObject.text() =
  this["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
