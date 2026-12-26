package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okio.Path.Companion.toOkioPath

/**
 * The editor as a per-instance pin (#1035): fetched by version, checked against its digest and its
 * server-API contract, cached, and written to `catalogs.json` only once all of that has held.
 */
val ServeUiBuilderEditorTest by testSuite {
  testFixture {
    object {
      val tmp: File = createTempDirectory().toFile()

      val published = mutableMapOf<String, ByteArray>()

      val fetched = mutableListOf<String>()

      fun fetch(url: String) =
        (published[url] ?: throw IOException("GET $url answered HTTP 404"))
          .also { fetched += url }
          .inputStream()

      fun store() = ServeUiBuilderEditorStore(File(tmp, "editors"), ::fetch, onLog = {})

      /** Publish an editor archive at its GitHub release URL and return a pin that matches it. */
      fun release(
        version: String,
        entries: Map<String, String> =
          mapOf(
            "index.html" to "<html>$version</html>",
            "ui-builder-web.json" to manifest(version),
          ),
      ): ServeCatalogsConfig.EditorPin {
        val bytes = zip(entries)
        published[ServeUiBuilderEditor.releaseUrl(version)] = bytes
        return ServeCatalogsConfig.EditorPin(version = version, sha256 = sha(bytes))
      }

      // ── Admin
      // ──────────────────────────────────────────────────────────────────────────────────
      val configFile by lazy {
        ServeCatalogsConfigFile(File(tmp, "catalogs.json").toOkioPath()).also {
          it.save(
            ServeCatalogsConfig(
              catalogs = listOf(ServeCatalogsConfig.Entry("m3-catalog", "a/b")),
            ),
          )
        }
      }

      fun admin(servingPin: ServeCatalogsConfig.EditorPin? = null) =
        ServeUiBuilderEditorAdmin(
          store = store(),
          configFile = configFile,
          servingState = { ServeUiBuilderEditorState("3.47.0", servingPin, servingPin?.version) },
          onLog = {},
        )
    }
  }
    .closeWith { tmp.deleteRecursively() }
    .asContextForEach {
      test("bundled and custom directories require a readable supported manifest and shell") {
        val dir = File(tmp, "custom").apply { mkdirs() }
        assertEquals("has no index.html", ServeUiBuilderEditor.directoryProblem(dir))
        File(dir, "index.html").writeText("<html/>")
        val file = File(dir, ServeUiBuilderEditor.MANIFEST_FILE)
        for (invalid in listOf(null, "not json")) {
          if (invalid != null) file.writeText(invalid)
          assertEquals(
            "has no readable ui-builder-web.json",
            ServeUiBuilderEditor.directoryProblem(dir),
          )
        }
        for (api in listOf(1, 99)) {
          file.writeText(manifest("3.48.1", api))
          assertTrue(
            "speaks server API $api" in ServeUiBuilderEditor.directoryProblem(dir).orEmpty(),
          )
        }
        file.writeText(
          manifest("3.122.0").replace(ServeUiBuilderEditor.MANIFEST_SCHEMA, "unsupported"),
        )
        assertTrue("schema" in ServeUiBuilderEditor.directoryProblem(dir).orEmpty())
        file.writeText(manifest("3.122.0"))
        assertNull(ServeUiBuilderEditor.directoryProblem(dir))
      }

      test("the server refuses the retired editor API without published template caching") {
        val pin =
          release(
            "3.48.1",
            mapOf("index.html" to "<html/>", "ui-builder-web.json" to manifest("3.48.1", 1)),
          )
        val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
        assertTrue("speaks server API 1" in failed.reason, failed.reason)
      }

      test("a pinned editor is fetched once, unpacked and served from the cache") {
        val pin = release("3.48.0")
        val first = assertIs<ServeUiBuilderEditorStore.Result.Ready>(store().resolve(pin))
        assertEquals("<html>3.48.0</html>", File(first.dir, "index.html").readText())
        assertEquals("3.48.0", first.manifest.version)

        // A restart: a new store over the same cache. No second download.
        val second = assertIs<ServeUiBuilderEditorStore.Result.Ready>(store().resolve(pin))
        assertEquals(first.dir, second.dir)
        assertEquals(listOf(ServeUiBuilderEditor.releaseUrl("3.48.0")), fetched)
      }

      test("a digest that does not match is refused and nothing is cached") {
        val pin = release("3.48.0").copy(sha256 = "0".repeat(64))
        val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
        assertTrue("digest mismatch" in failed.reason, failed.reason)
        assertFalse(store().dirFor(pin).exists())
      }

      test("an editor speaking an unsupported server API is refused") {
        val pin =
          release(
            "4.0.0",
            mapOf(
              "index.html" to "<html/>",
              "ui-builder-web.json" to manifest("4.0.0", serverApi = 99),
            ),
          )
        val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
        assertTrue("server API 99" in failed.reason, failed.reason)
      }

      test("an archive naming a different version than the pin is refused") {
        val pin =
          release(
            "3.48.0",
            mapOf("index.html" to "<html/>", "ui-builder-web.json" to manifest("3.47.0")),
          )
        val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
        assertTrue("not the pinned 3.48.0" in failed.reason, failed.reason)
      }

      for (entries in
        listOf(
          mapOf("index.html" to "<html/>"),
          mapOf("index.html" to "<html/>", "ui-builder-web.json" to "invalid"),
        )) {
        test("an editor without a readable manifest is refused: ${entries.keys.joinToString()}") {
          val pin = release("3.47.0", entries)
          val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
          assertTrue("no readable ui-builder-web.json" in failed.reason, failed.reason)
          assertFalse(store().dirFor(pin).exists())
        }
      }

      test("an archive with an escaping path is refused") {
        val pin = release("3.48.0", mapOf("index.html" to "<html/>", "../evil" to "x"))
        val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
        assertTrue("unsafe path" in failed.reason, failed.reason)
        assertFalse(File(tmp, "evil").exists())
      }

      test("an unreachable release is a failure, not an exception") {
        val pin = ServeCatalogsConfig.EditorPin(version = "9.9.9", sha256 = "a".repeat(64))
        val failed = assertIs<ServeUiBuilderEditorStore.Result.Failed>(store().resolve(pin))
        assertTrue("404" in failed.reason, failed.reason)
      }

      test("a url override is fetched instead of the release") {
        val bytes =
          zip(mapOf("index.html" to "<html/>", "ui-builder-web.json" to manifest("3.48.1")))
        published["https://mirror.example/editor.zip"] = bytes
        val pin =
          ServeCatalogsConfig.EditorPin(
            "3.48.1",
            sha(bytes),
            url = "https://mirror.example/editor.zip",
          )
        assertIs<ServeUiBuilderEditorStore.Result.Ready>(store().resolve(pin))
        assertEquals(listOf("https://mirror.example/editor.zip"), fetched)
      }

      test("prune keeps the serving editor and the most recent others") {
        val s = store()
        val dirs =
          listOf("3.48.0", "3.48.1", "3.48.2", "3.48.3").map { v ->
            assertIs<ServeUiBuilderEditorStore.Result.Ready>(s.resolve(release(v))).dir.also {
              File(it, ServeUiBuilderEditorStore.COMPLETE_MARKER)
                .setLastModified(1_000_000L * (v.last() - '0' + 1))
            }
          }
        s.prune(keep = dirs[0], retain = 2)
        assertEquals(listOf(true, false, true, true), dirs.map { it.exists() })
      }

      // ── Config ─────────────────────────────────────────────────────────────────────────────────
      test("catalogs json round-trips an editor pin and validates it") {
        val config =
          ServeCatalogsConfig.parse(
            """{ "editor": { "version": "3.48.0", "sha256": "${"a".repeat(64)}" }, "catalogs": [] }""",
          )
        assertEquals(ServeCatalogsConfig.EditorPin("3.48.0", "a".repeat(64)), config.editor)
        assertEquals(config, ServeCatalogsConfig.parse(ServeCatalogsConfig.encode(config)))
        assertEquals(emptyList(), config.problems())

        assertNull(ServeCatalogsConfig.parse("""{ "catalogs": [] }""").editor)
        assertTrue(
          ServeCatalogsConfig(editor = ServeCatalogsConfig.EditorPin("../x", "a".repeat(64)))
            .problems()
            .single()
            .startsWith("invalid editor version"),
        )
        assertNotNull(
          ServeCatalogsConfig.validateEditor(ServeCatalogsConfig.EditorPin("3.48.0", "abc")),
        )
        assertNotNull(
          ServeCatalogsConfig.validateEditor(
            ServeCatalogsConfig.EditorPin("3.48.0", "a".repeat(64), url = "http://insecure/x.zip"),
          ),
        )
      }

      test("pinning verifies first, then writes the pin and owes a restart") {
        val pin = release("3.48.0")
        val result = assertIs<ServeUiBuilderEditorAdmin.Result.Ok>(admin().set(pin))
        assertTrue(result.restartRequired)
        assertEquals(pin, configFile.load().editor)
        // The rest of the file is untouched, and the archive is already cached for the restart.
        assertEquals(listOf("m3-catalog"), configFile.load().catalogs.map { it.system })
        assertTrue(File(store().dirFor(pin), "index.html").isFile)
        // Re-posting the same pin is the reconcile's "already present".
        assertIs<ServeUiBuilderEditorAdmin.Result.Conflict>(admin().set(pin))
      }

      test("a pin that fails verification is never written") {
        val bad = release("3.48.0").copy(sha256 = "b".repeat(64))
        assertIs<ServeUiBuilderEditorAdmin.Result.Invalid>(admin().set(bad))
        assertNull(configFile.load().editor)
      }

      test("clearing the pin rolls back to the bundled editor") {
        val pin = release("3.48.0")
        admin().set(pin)
        val result = assertIs<ServeUiBuilderEditorAdmin.Result.Ok>(admin(servingPin = pin).clear())
        assertTrue(result.restartRequired)
        assertNull(configFile.load().editor)
        assertIs<ServeUiBuilderEditorAdmin.Result.Conflict>(admin().clear())
      }

      test("pinning without a config file is refused") {
        val admin =
          ServeUiBuilderEditorAdmin(
            store(),
            configFile = null,
            servingState = { ServeUiBuilderEditorState(null, null, null) },
            onLog = {},
          )
        assertIs<ServeUiBuilderEditorAdmin.Result.Unavailable>(admin.set(release("3.48.0")))
      }
    }
}

private fun zip(entries: Map<String, String>): ByteArray {
  val bytes = ByteArrayOutputStream()
  ZipOutputStream(bytes).use { out ->
    for ((name, text) in entries) {
      out.putNextEntry(ZipEntry(name))
      out.write(text.toByteArray())
      out.closeEntry()
    }
  }
  return bytes.toByteArray()
}

private fun sha(bytes: ByteArray) =
  MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

private fun manifest(version: String, serverApi: Int = 2) =
  """{"schema":"compose-ui-builder-web/v1","version":"$version","serverApi":$serverApi}"""
