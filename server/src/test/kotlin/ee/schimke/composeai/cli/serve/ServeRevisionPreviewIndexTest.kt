package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertEquals
import kotlin.test.assertNull

val ServeRevisionPreviewIndexTest by testSuite {
  test("valid index maps historic commits to preview sets") {
    val index =
      ServeRevisionPreviewIndex.parse(
        """
        {"schema":"compose-preview-revision-index/v1","current":["today"],"revisions":[
          {"commit":"1111111","previews":["old","shared"]},
          {"commit":"not-a-sha","previews":["ignored"]}]}
        """
          .trimIndent()
          .encodeToByteArray(),
      )

    assertEquals(
      mapOf("2222222" to setOf("today"), "1111111" to setOf("old", "shared")),
      index?.previewsByCommit("2222222"),
    )
  }

  test("missing malformed and unknown indexes fail open") {
    assertNull(ServeRevisionPreviewIndex.parse(null))
    assertNull(ServeRevisionPreviewIndex.parse("nope".encodeToByteArray()))
    assertNull(
      ServeRevisionPreviewIndex.parse("""{"schema":"future","revisions":[]}""".encodeToByteArray())
        ?.previewsByCommit("2222222"),
    )
  }

  test("invalid current commit fails open instead of dropping every revision") {
    val index =
      ServeRevisionPreviewIndex.parse(
        """{"schema":"compose-preview-revision-index/v1","current":["today"]}"""
          .encodeToByteArray(),
      )

    assertNull(index?.previewsByCommit("not-a-sha"))
  }
}
