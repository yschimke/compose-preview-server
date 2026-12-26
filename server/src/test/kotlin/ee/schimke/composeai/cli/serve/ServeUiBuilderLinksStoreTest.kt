package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

val ServeUiBuilderLinksStoreTest by testSuite {
  testFixture {
    object {
      val root = Files.createTempDirectory("links-store")

      val store = ServeUiBuilderLinksStore(root)

      fun cleanUp() {
        root.toFile().deleteRecursively()
      }
    }
  }
    .closeWith { cleanUp() }
    .asContextForEach {
      test("a design nobody has linked reads as nothing") {
        assertNull(store.read("design-1"))
      }

      test("a stored record comes back on the next open") {
        val written =
          stored(
            store.replace(
              "design-1",
              StoredLinks(
                issue = "https://github.com/yschimke/compose-preview-server/issues/12",
                reference = "https://www.figma.com/design/abc/Checkout?node-id=1-2",
                pr = "https://github.com/yschimke/compose-preview-server/pull/34",
                thread = "https://example.slack.com/archives/C1/p1700000000",
                previous = "checkout-v1",
              ),
            ),
          )
        val reopened = requireNotNull(store.read("design-1"))
        assertEquals("design-1", reopened.designId, "the host names the design, not the caller")
        assertEquals(written.issue, reopened.issue)
        assertEquals(written.reference, reopened.reference)
        assertEquals(written.pr, reopened.pr)
        assertEquals(written.thread, reopened.thread)
        assertEquals("checkout-v1", reopened.previous)
      }

      test("a link that is not an http URL is refused with a reason") {
        assertEquals(
          "`issue` must be an absolute http or https URL",
          refusal(store.replace("design-1", StoredLinks(issue = "javascript:alert(1)"))),
        )
        assertEquals(
          "`reference` must be an absolute http or https URL",
          refusal(store.replace("design-1", StoredLinks(reference = "figma.com/design/abc"))),
        )
        // And nothing was written on the way to the refusal: a design whose links were refused has
        // the
        // links it had before, which here is none.
        assertNull(store.read("design-1"))
      }

      test("previous names a design on this host rather than a URL") {
        assertEquals(
          "`previous` must be a design id on this host, not a URL",
          refusal(
            store.replace(
              "design-1",
              StoredLinks(previous = "https://example.com/designs/checkout"),
            ),
          ),
        )
      }

      test("previous keeps an id exactly as it was given") {
        // The service creates a design under any non-blank id, whitespace included, so trimming
        // here
        // would quietly point the link at a different design than the one named.
        val spaced = " checkout v1 "
        assertIs<LinksWriteResult.Stored>(store.replace("design-1", StoredLinks(previous = spaced)))
        assertEquals(spaced, store.read("design-1")?.previous)
      }

      test("previous accepts any id the service would create a design under") {
        // The service creates a design under any non-blank id, so this field must not hold one to
        // the
        // stricter shape the project index requires: a design that opens and edits normally has to
        // be
        // nameable as a predecessor.
        val long = "checkout-" + "x".repeat(120)
        assertIs<LinksWriteResult.Stored>(store.replace("design-1", StoredLinks(previous = long)))
        assertEquals(long, store.read("design-1")?.previous)

        assertIs<LinksWriteResult.Stored>(
          store.replace("design-2", StoredLinks(previous = "Ünicode-café")),
        )
        assertEquals("Ünicode-café", store.read("design-2")?.previous)
      }

      test("a link too long to be a link is refused") {
        val enormous = "https://example.com/" + "x".repeat(ServeUiBuilderLinksStore.MAX_VALUE_BYTES)
        assertEquals(
          "`pr` must be under ${ServeUiBuilderLinksStore.MAX_VALUE_BYTES} bytes",
          refusal(store.replace("design-1", StoredLinks(pr = enormous))),
        )
      }

      test("a record with nothing in it is stored as no record at all") {
        store.replace("design-1", StoredLinks(issue = "https://example.com/issues/1"))
        assertTrue(store.read("design-1") != null)

        val cleared = stored(store.replace("design-1", StoredLinks()))
        assertTrue(cleared.isEmpty)
        assertNull(store.read("design-1"), "an all-empty record deletes the file")
        // Blank strings are how a form says "unset", and they clear the record the same way.
        store.replace("design-1", StoredLinks(issue = "https://example.com/issues/1"))
        store.replace("design-1", StoredLinks(issue = "   ", pr = ""))
        assertNull(store.read("design-1"))
      }

      test("deleting says whether there was anything to delete") {
        assertEquals(LinksDeleteResult.ABSENT, store.delete("design-1"))
        store.replace("design-1", StoredLinks(issue = "https://example.com/issues/1"))
        assertEquals(LinksDeleteResult.REMOVED, store.delete("design-1"))
        assertNull(store.read("design-1"))
      }

      test("a clear that could not happen is refused rather than reported as stored") {
        store.replace("design-1", StoredLinks(issue = "https://example.com/issues/1"))
        // A non-empty directory where the record file belongs is the portable form of "the delete
        // failed" — `deleteIfExists` throws on it for root as well, which a read-only parent does
        // not.
        val record = Files.list(root).use { it.toList() }.single()
        Files.delete(record)
        Files.createDirectory(record)
        Files.writeString(record.resolve("occupied"), "x")

        assertEquals(LinksDeleteResult.FAILED, store.delete("design-1"))
        // And the caller is told, rather than handed a 200 over a record that is still on disk.
        assertIs<LinksWriteResult.Failed>(store.replace("design-1", StoredLinks()))
      }

      test("a record written before the shapes moved to contracts still reads") {
        // The exact bytes a shipped host wrote into links/<digest>.json before StoredLinks became
        // an
        // alias for the published DesignLinksV1. The type's name changed and its JSON must not
        // have,
        // so this is the guard on that: a host upgrading reads what it wrote yesterday.
        store.replace("design-1", StoredLinks(issue = "https://example.com/placeholder"))
        val record = Files.list(root).use { it.toList() }.single()
        Files.writeString(
          record,
          """
          {
            "schemaVersion": 1,
            "designId": "design-1",
            "issue": "https://github.com/yschimke/compose-preview-server/issues/12",
            "reference": "https://www.figma.com/design/abc123/Checkout?node-id=41-207",
            "pr": "https://github.com/yschimke/compose-preview-server/pull/598",
            "thread": "https://example.slack.com/archives/C123/p1700000000",
            "previous": "checkout-v1",
            "updatedAtEpochMillis": 1788900000000
          }
          """
            .trimIndent(),
        )

        val read = assertNotNull(store.read("design-1"))
        assertEquals("https://github.com/yschimke/compose-preview-server/issues/12", read.issue)
        assertEquals("https://www.figma.com/design/abc123/Checkout?node-id=41-207", read.reference)
        assertEquals("https://github.com/yschimke/compose-preview-server/pull/598", read.pr)
        assertEquals("https://example.slack.com/archives/C123/p1700000000", read.thread)
        assertEquals("checkout-v1", read.previous)
        assertEquals(1788900000000L, read.updatedAtEpochMillis)
        assertEquals(1, read.schemaVersion)
      }

      test("a corrupt record reads as nothing rather than failing the design's open") {
        store.replace("design-1", StoredLinks(issue = "https://example.com/issues/1"))
        Files.list(root).use { entries -> entries.forEach { Files.writeString(it, "{ not json") } }
        assertNull(store.read("design-1"))
      }

      test("the reverse lookup finds every design citing one issue") {
        val issue = "https://github.com/yschimke/compose-preview-server/issues/12"
        store.replace("checkout", StoredLinks(issue = issue))
        store.replace("basket", StoredLinks(issue = issue))
        store.replace("unrelated", StoredLinks(issue = "https://example.com/issues/99"))

        assertEquals(listOf("basket", "checkout"), store.citing(issue))
        assertEquals(emptyList(), store.citing("https://example.com/issues/1"))
        assertEquals(emptyList(), store.citing("  "))
      }

      test("a design id never becomes a path segment") {
        store.replace("../../escape", StoredLinks(issue = "https://example.com/issues/1"))

        val files = Files.list(root).use { it.toList() }
        assertEquals(1, files.size, files.toString())
        assertTrue(files.single().parent == root, files.toString())
        assertEquals("https://example.com/issues/1", store.read("../../escape")?.issue)
      }
    }
}

private fun stored(result: LinksWriteResult): StoredLinks =
  assertIs<LinksWriteResult.Stored>(result).links

private fun refusal(result: LinksWriteResult): String =
  assertIs<LinksWriteResult.Refused>(result).reason
