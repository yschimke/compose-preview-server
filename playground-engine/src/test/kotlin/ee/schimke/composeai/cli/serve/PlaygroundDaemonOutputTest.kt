package ee.schimke.composeai.cli.serve

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlaygroundDaemonOutputTest {
  private val workspace: File = Files.createTempDirectory("playground-output").toFile()
  private val outside: File = Files.createTempDirectory("playground-outside").toFile()

  @AfterTest
  fun tearDown() {
    workspace.deleteRecursively()
    outside.deleteRecursively()
  }

  private fun confine(path: String?, maxBytes: Long = PlaygroundDaemonOutput.MAX_BYTES) =
    PlaygroundDaemonOutput.confine(path, workspace.absolutePath, maxBytes)

  @Test
  fun `the session's own output is read`() {
    val png = File(workspace, "renders/frame.png")
    png.parentFile.mkdirs()
    png.writeText("png")
    assertEquals("png", confine(png.absolutePath)?.readText())
  }

  @Test
  fun `a path the snippet names outside its workspace is refused`() {
    val secret = File(outside, "secret").apply { writeText("token") }
    assertNull(confine(secret.absolutePath))
    assertNull(confine("/proc/self/environ"))
    File(workspace, "renders").mkdirs()
    assertNull(confine("${workspace.absolutePath}/renders/../../${outside.name}/secret"))
  }

  @Test
  fun `a symlink out of the workspace is refused`() {
    val secret = File(outside, "secret").apply { writeText("token") }
    val link = File(workspace, "frame.png").toPath()
    Files.createSymbolicLink(link, secret.toPath())
    assertNull(confine(link.toString()))
  }

  @Test
  fun `directories, oversized files and missing paths are refused`() {
    assertNull(confine(workspace.absolutePath))
    assertNull(confine(File(workspace, "renders").apply { mkdirs() }.absolutePath))
    val big = File(workspace, "big.png").apply { writeBytes(ByteArray(10)) }
    assertNull(confine(big.absolutePath, maxBytes = 9))
    assertNull(confine(File(workspace, "missing.png").absolutePath))
    assertNull(confine(null))
    assertNull(confine(""))
  }
}
