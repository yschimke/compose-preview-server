package ee.schimke.composeai.cli.serve

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ServeUiBuilderFolderStoreTest {
  private val root = Files.createTempDirectory("folder-store")
  private val store = ServeUiBuilderFolderStore(root)

  @AfterTest
  fun cleanUp() {
    root.toFile().deleteRecursively()
  }

  @Test
  fun `a move is shared state that survives reopening the store`() {
    assertEquals(
      FolderWriteResult.Stored,
      store.move("golden-widget-alarm-large", "golden-widgets"),
    )

    val reopened = ServeUiBuilderFolderStore(root)
    assertEquals(
      mapOf("golden-widget-alarm-large" to "golden-widgets"),
      reopened.readAll(),
    )
  }

  @Test
  fun `moving to no folder removes the persistent record`() {
    store.move("google-gmail-tablet", "google-1p-samples")
    assertTrue(store.readAll().isNotEmpty())

    assertEquals(FolderWriteResult.Stored, store.move("google-gmail-tablet", null))
    assertEquals(emptyMap(), store.readAll())
  }

  @Test
  fun `folder names are trimmed and bounded`() {
    store.move("google-keep-tablet", "  google-1p-samples  ")
    assertEquals("google-1p-samples", store.readAll()["google-keep-tablet"])

    assertIs<FolderWriteResult.Refused>(store.move("google-keep-tablet", "x".repeat(161)))
    assertEquals("google-1p-samples", store.readAll()["google-keep-tablet"])
  }

  @Test
  fun `design ids are digested rather than used as paths`() {
    store.move("../../escape", "folder")

    val files = Files.list(root).use { it.toList() }
    assertEquals(1, files.size)
    assertEquals(root, files.single().parent)
    assertEquals("folder", store.readAll()["../../escape"])
  }

  @Test
  fun `a corrupt sidecar cannot take the design index down`() {
    store.move("one", "folder")
    Files.list(root).use { entries -> entries.forEach { Files.writeString(it, "{ not json") } }

    assertEquals(emptyMap(), store.readAll())
  }

  @Test
  fun `folder permissions persist per owner and survive reopening the store`() {
    assertEquals(
      FolderWriteResult.Stored,
      store.grantFolderAccess("github:owner", "wear", "github:alice", "viewer"),
    )
    assertEquals(
      FolderWriteResult.Stored,
      store.grantFolderAccess("github:owner", "wear", "github:alice", "editor"),
    )
    assertEquals(
      FolderWriteResult.Stored,
      store.setFolderVisibility("github:owner", "wear", publicRead = true),
    )
    assertEquals(
      FolderWriteResult.Stored,
      store.grantFolderAccess("github:other", "wear", "github:bob", "viewer"),
    )

    val reopened = ServeUiBuilderFolderStore(root)
    val ownerPerms = reopened.readFolderPermissions("github:owner", "wear")
    assertEquals(true, ownerPerms?.publicRead)
    assertEquals(listOf(FolderGrantRecord("github:alice", "editor")), ownerPerms?.grants)

    val otherPerms = reopened.readFolderPermissions("github:other", "wear")
    assertEquals(null, otherPerms?.publicRead)
    assertEquals(listOf(FolderGrantRecord("github:bob", "viewer")), otherPerms?.grants)

    assertEquals(
      FolderWriteResult.Stored,
      reopened.revokeFolderAccess("github:owner", "wear", "github:alice"),
    )
    val afterRevoke = reopened.readFolderPermissions("github:owner", "wear")
    assertEquals(true, afterRevoke?.publicRead)
    assertEquals(emptyList(), afterRevoke?.grants)
  }

  @Test
  fun `folder permissions refuse invalid folder names and roles`() {
    assertIs<FolderWriteResult.Refused>(
      store.grantFolderAccess("github:owner", "", "github:alice", "viewer"),
    )
    assertIs<FolderWriteResult.Refused>(
      store.grantFolderAccess("github:owner", "wear", "", "viewer"),
    )
    assertIs<FolderWriteResult.Refused>(
      store.grantFolderAccess("github:owner", "wear", "github:alice", "owner"),
    )
    assertIs<FolderWriteResult.Refused>(
      store.setFolderVisibility("github:owner", "x".repeat(161), true),
    )
  }

  @Test
  fun `renaming and deleting folder permissions carries over or clears saved grants`() {
    store.grantFolderAccess("github:owner", "wear", "github:alice", "editor")
    store.setFolderVisibility("github:owner", "wear", publicRead = true)

    assertEquals(
      FolderWriteResult.Stored,
      store.renameFolderPermissions("github:owner", "wear", "watch"),
    )
    assertEquals(null, store.readFolderPermissions("github:owner", "wear"))
    val renamed = store.readFolderPermissions("github:owner", "watch")
    assertEquals(true, renamed?.publicRead)
    assertEquals(listOf(FolderGrantRecord("github:alice", "editor")), renamed?.grants)

    assertEquals(
      FolderWriteResult.Stored,
      store.deleteFolderPermissions("github:owner", "watch"),
    )
    assertEquals(null, store.readFolderPermissions("github:owner", "watch"))
  }
}
