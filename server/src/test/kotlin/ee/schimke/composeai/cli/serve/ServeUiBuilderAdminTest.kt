package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminDesignSummary
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminPort
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminRestore
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

val ServeUiBuilderAdminTest by testSuite {
  testFixture {
    object {
      val root = Files.createTempDirectory("ui-builder-admin")

      val references = ServeUiBuilderReferenceStore(root.resolve("references"))

      val comments = ServeUiBuilderCommentStore(root.resolve("comments"))

      val links = ServeUiBuilderLinksStore(root.resolve("links"))

      val designs =
        linkedMapOf("design-1" to summary("design-1"), "design-2" to summary("design-2"))

      val service =
        object : UiBuilderAdminPort {
          override fun adminListDesigns() = designs.values.toList()

          override fun adminDeleteDesign(designId: String) = designs.remove(designId) != null

          override fun adminRestoreStoredDesign(
            designId: String,
            files: Map<String, ByteArray>?,
            salvageJournal: Boolean,
          ): UiBuilderAdminRestore =
            if (designId == "design-3" && salvageJournal) {
              UiBuilderAdminRestore.Restored(
                designId,
                revision = 12,
                droppedJournalBytes = 4100,
                previousReason = "journal-4.jsonl is 9 bytes; the header commits to 4109",
                unusableReason = null,
              )
            } else {
              UiBuilderAdminRestore.Rejected("journal-4.jsonl is 9 bytes")
            }
        }

      val logs = mutableListOf<String>()

      val admin = ServeUiBuilderAdmin(service, references, comments, links, onLog = logs::add)

      fun cleanUp() {
        root.toFile().deleteRecursively()
      }
    }
  }
    .closeWith { cleanUp() }
    .asContextForEach {
      test("lists what the service holds") {
        assertEquals(listOf("design-1", "design-2"), admin.list().map { it.designId })
      }

      test("a delete removes the design and its sidecars") {
        comments.post("design-1", "designer", CommentPostRequest(null, null, "Why a card?"))
        assertNotNull(comments.read("design-1"))
        links.replace("design-1", StoredLinks(issue = "https://example.com/issues/1"))
        assertNotNull(links.read("design-1"))

        assertEquals(ServeUiBuilderAdmin.Result.Deleted("design-1"), admin.delete(" design-1 "))

        assertEquals(listOf("design-2"), admin.list().map { it.designId })
        assertNull(comments.read("design-1"), "the discussion does not outlive the design")
        assertNull(references.read("design-1"))
        assertNull(
          links.read("design-1"),
          "a links record left behind is inherited by whatever takes the id next",
        )
        assertEquals(listOf("serve: admin deleted UI-builder design design-1"), logs)
      }

      test("a restore keeps the design's sidecars and says what it cost") {
        // A restored design is the same design: its discussion is not swept like a deleted one's.
        comments.post("design-3", "designer", CommentPostRequest(null, null, "Still here?"))

        assertEquals(
          ServeUiBuilderAdmin.Result.Restored("design-3", 12, 4100, null),
          admin.restore(" design-3 ", files = null, salvageJournal = true),
        )

        assertNotNull(comments.read("design-3"))
        assertEquals(
          listOf(
            "serve: admin restored UI-builder design design-3 at revision 12 from its stored " +
              "files, dropping 4100 journal byte(s) (was unreadable: journal-4.jsonl is 9 bytes; " +
              "the header commits to 4109)",
          ),
          logs,
        )
        assertEquals(
          ServeUiBuilderAdmin.Result.Invalid("journal-4.jsonl is 9 bytes"),
          admin.restore("design-3", files = null, salvageJournal = false),
        )
        assertIs<ServeUiBuilderAdmin.Result.Invalid>(admin.restore("design-3", emptyMap(), true))
        assertIs<ServeUiBuilderAdmin.Result.Invalid>(admin.restore(" ", null, true))
        assertEquals(1, logs.size)
      }

      test("a missing design and a blank id are refused by kind") {
        assertEquals(ServeUiBuilderAdmin.Result.NotFound("nope"), admin.delete("nope"))
        assertIs<ServeUiBuilderAdmin.Result.Invalid>(admin.delete("   "))
        assertEquals(2, admin.list().size)
      }
    }
}

private fun summary(id: String) =
  UiBuilderAdminDesignSummary(
    designId = id,
    title = "Design $id",
    revision = 3,
    catalogPin = CatalogReferenceV1("m3-catalog", "rev", "rev", "runtime"),
    ownerActorId = "github:someone",
    collaborators = 1,
    createdAtEpochMillis = 1_000,
    updatedAtEpochMillis = 2_000,
    activeSubscribers = 0,
  )
