package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Symlinks inside `/wasm/` and `/rc-player-wasm/` directories must not serve files outside their
 * root directory.
 */
val ServeWasmSymlinkContainmentTest by testSuite {
  testFixture {
    object {
      val client = OkHttpClient()

      var server: ServeHttpServer? = null

      var registry: ServeSessionRegistry? = null

      fun tearDown() {
        runCatching { server?.stop() }
        runCatching { registry?.close() }
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("wasm and rc-player-wasm routes refuse symlinks escaping their root directory") {
        val root =
          Files.createTempDirectory("wasm-symlink-test-").toFile().also { it.deleteOnExit() }
        val secret = File(root, "secret.txt").apply { writeText("top-secret") }

        val rcPlayerDir = File(root, "rc-player-wasm").apply { mkdirs() }
        File(rcPlayerDir, "index.html").writeText("<html>rc-player</html>")
        Files.createSymbolicLink(File(rcPlayerDir, "escape.txt").toPath(), secret.toPath())

        val wasmUiDir = File(root, "wasm-ui").apply { mkdirs() }
        File(wasmUiDir, "index.html").writeText("<html>wasm-ui</html>")
        Files.createSymbolicLink(File(wasmUiDir, "escape.txt").toPath(), secret.toPath())

        val bundleDir = File(root, "bundle").apply { mkdirs() }
        File(bundleDir, "index.html").writeText("<html></html>")
        val sessions = ServeSessionRegistry(open = { null }).also { registry = it }
        sessions.register("demo", host = ServeBundleHost(bundleDir, label = "demo"), pinned = true)

        val http =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "",
              sessions = sessions,
              defaultSessionId = "demo",
              isPublic = true,
              wasmUiDir = wasmUiDir,
              rcPlayerWasmDir = rcPlayerDir,
            )
            .also {
              it.start()
              server = it
            }

        fun get(path: String): Pair<Int, String> =
          client
            .newCall(Request.Builder().url("http://127.0.0.1:${http.port}$path").build())
            .execute()
            .use { it.code to it.body.string() }

        assertEquals(200 to "<html>rc-player</html>", get("/rc-player-wasm/index.html"))
        assertEquals(404, get("/rc-player-wasm/escape.txt").first)

        assertEquals(200 to "<html>wasm-ui</html>", get("/wasm/demo/index.html"))
        assertEquals(404, get("/wasm/demo/escape.txt").first)
      }
    }
}
