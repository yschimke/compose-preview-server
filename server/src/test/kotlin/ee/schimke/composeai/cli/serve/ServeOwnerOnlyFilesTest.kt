package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import org.junit.jupiter.api.Assumptions.assumeTrue

val ServeOwnerOnlyFilesTest by testSuite {
  testFixture {
    object {
      val root: Path = createTempDirectory()

      fun assumePosix() =
        assumeTrue(Files.getFileAttributeView(root, PosixFileAttributeView::class.java) != null)
    }
  }
    .closeWith { root.toFile().deleteRecursively() }
    .asContextForEach {
      test("every UI-builder store root is owner-only, and so is what it writes") {
        assumePosix()
        val comments = ServeUiBuilderCommentStore(root.resolve("comments"))
        ServeUiBuilderLinksStore(root.resolve("links"))
        ServeUiBuilderReferenceStore(root.resolve("references"))
        ServeUiBuilderFolderStore(root.resolve("folders"))
        for (name in listOf("comments", "links", "references", "folders")) {
          assertEquals("rwx------", mode(root.resolve(name)), name)
        }
        comments.post("design", "github:someone", CommentPostRequest(body = "hello"))
        val written = Files.list(root.resolve("comments")).use { it.toList() }.single()
        assertEquals("rw-------", mode(written))
      }

      test("a directory an earlier release left open is tightened when it is opened again") {
        assumePosix()
        val existing = Files.createDirectories(root.resolve("comments"))
        Files.setPosixFilePermissions(existing, PosixFilePermissions.fromString("rwxr-xr-x"))

        ServeUiBuilderCommentStore(existing)

        assertEquals("rwx------", mode(existing))
      }
    }
}

private fun mode(path: Path): String =
  PosixFilePermissions.toString(Files.getPosixFilePermissions(path))
