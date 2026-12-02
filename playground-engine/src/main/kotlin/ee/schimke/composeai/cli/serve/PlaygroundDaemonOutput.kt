package ee.schimke.composeai.cli.serve

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Paths

/**
 * The files a playground daemon names in its replies (`renderFinished.pngPath`, a data product's
 * `path`) are read only when they are that session's own outputs.
 *
 * The daemon runs a stranger's snippet, and that code can write any string onto the protocol
 * stream, so a reported path is not trusted. It is used only when it resolves, symlinks and `..`
 * included, to a regular file inside the session's workspace (the jail's one writable directory)
 * and is no larger than [MAX_BYTES]. Anything else reads as "the daemon produced nothing".
 */
internal object PlaygroundDaemonOutput {
  /** Far above a playground frame or semantics tree; small enough not to strain the heap. */
  const val MAX_BYTES: Long = 64L * 1024 * 1024

  /** [reported] as a readable output file of the session rooted at [workspaceRoot], or null. */
  fun confine(reported: String?, workspaceRoot: String, maxBytes: Long = MAX_BYTES): File? {
    if (reported.isNullOrBlank()) return null
    return try {
      val root = Paths.get(workspaceRoot).toRealPath()
      val file = Paths.get(reported).toRealPath()
      when {
        file == root || !file.startsWith(root) -> null
        !Files.isRegularFile(file) -> null
        Files.size(file) > maxBytes -> null
        else -> file.toFile()
      }
    } catch (_: IOException) {
      null
    } catch (_: InvalidPathException) {
      null
    }
  }
}
