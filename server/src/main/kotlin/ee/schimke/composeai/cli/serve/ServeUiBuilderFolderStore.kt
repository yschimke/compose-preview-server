package ee.schimke.composeai.cli.serve

import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Shared folders for the designs on this host.
 *
 * A folder is file-manager state, not design content: moving a design must not advance its
 * revision. The record is stored beside the design state and is shared by every collaborator who
 * can open that design; changing it therefore requires the design's WRITE action.
 */
class ServeUiBuilderFolderStore(private val root: Path) {
  init {
    ServeOwnerOnlyFiles.createDirectories(root)
    require(Files.isDirectory(root)) { "UI-builder folders root is not a directory: $root" }
  }

  internal fun readAll(): Map<String, String> {
    val files =
      try {
        Files.list(root).use { entries ->
          entries.filter { it.toString().endsWith(".json") }.toList()
        }
      } catch (_: IOException) {
        return emptyMap()
      }
    return files.mapNotNull(::readRecord).associate { it.designId to it.folder }
  }

  internal fun validateFolderName(folder: String?): String? {
    val normalized = folder?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (normalized.toByteArray(StandardCharsets.UTF_8).size > MAX_FOLDER_BYTES) {
      "folder names must be at most $MAX_FOLDER_BYTES bytes"
    } else {
      null
    }
  }

  internal fun move(designId: String, folder: String?): FolderWriteResult {
    val normalized = folder?.trim()?.takeIf { it.isNotEmpty() }
    val error = validateFolderName(normalized)
    if (error != null) return FolderWriteResult.Refused(error)
    if (normalized == null) {
      return try {
        Files.deleteIfExists(fileFor(designId))
        FolderWriteResult.Stored
      } catch (_: IOException) {
        FolderWriteResult.Failed("the folder record could not be cleared from disk")
      }
    }
    return write(FolderRecord(designId = designId, folder = normalized))
  }

  internal fun readPermissions(ownerActorId: String): Map<String, FolderPermissionsRecord> {
    if (!Files.isDirectory(permissionsRoot)) return emptyMap()
    val files =
      try {
        Files.list(permissionsRoot).use { entries ->
          entries.filter { it.toString().endsWith(".json") }.toList()
        }
      } catch (_: IOException) {
        return emptyMap()
      }
    return files
      .mapNotNull(::readPermissionsRecord)
      .filter { it.ownerActorId == ownerActorId }
      .associateBy { it.folder }
  }

  internal fun readFolderPermissions(
    ownerActorId: String,
    folder: String,
  ): FolderPermissionsRecord? {
    val normalized = folder.trim().takeIf { it.isNotEmpty() } ?: return null
    val record = readPermissionsRecord(permissionsFileFor(ownerActorId, normalized)) ?: return null
    return record.takeIf { it.ownerActorId == ownerActorId && it.folder == normalized }
  }

  internal fun grantFolderAccess(
    ownerActorId: String,
    folder: String,
    actorId: String,
    role: String,
  ): FolderWriteResult {
    val normalized =
      folder.trim().takeIf { it.isNotEmpty() }
        ?: return FolderWriteResult.Refused("a folder name is required")
    val error = validateFolderName(normalized)
    if (error != null) return FolderWriteResult.Refused(error)
    val trimmedActor = actorId.trim()
    if (trimmedActor.isEmpty()) return FolderWriteResult.Refused("an actor id is required")
    if (role != "viewer" && role != "editor") {
      return FolderWriteResult.Refused("role must be viewer or editor")
    }
    val existing = readFolderPermissions(ownerActorId, normalized)
    val updatedGrants =
      existing?.grants.orEmpty().filterNot { it.actorId == trimmedActor } +
        FolderGrantRecord(actorId = trimmedActor, role = role)
    return writePermissions(
      FolderPermissionsRecord(
        ownerActorId = ownerActorId,
        folder = normalized,
        publicRead = existing?.publicRead,
        grants = updatedGrants,
      ),
    )
  }

  internal fun revokeFolderAccess(
    ownerActorId: String,
    folder: String,
    actorId: String,
  ): FolderWriteResult {
    val normalized =
      folder.trim().takeIf { it.isNotEmpty() }
        ?: return FolderWriteResult.Refused("a folder name is required")
    val error = validateFolderName(normalized)
    if (error != null) return FolderWriteResult.Refused(error)
    val trimmedActor = actorId.trim()
    val existing =
      readFolderPermissions(ownerActorId, normalized) ?: return FolderWriteResult.Stored
    val remaining = existing.grants.filterNot { it.actorId == trimmedActor }
    if (existing.publicRead == null && remaining.isEmpty()) {
      return try {
        Files.deleteIfExists(permissionsFileFor(ownerActorId, normalized))
        FolderWriteResult.Stored
      } catch (_: IOException) {
        FolderWriteResult.Failed("the folder permissions could not be cleared from disk")
      }
    }
    return writePermissions(existing.copy(grants = remaining))
  }

  internal fun setFolderVisibility(
    ownerActorId: String,
    folder: String,
    publicRead: Boolean,
  ): FolderWriteResult {
    val normalized =
      folder.trim().takeIf { it.isNotEmpty() }
        ?: return FolderWriteResult.Refused("a folder name is required")
    val error = validateFolderName(normalized)
    if (error != null) return FolderWriteResult.Refused(error)
    val existing = readFolderPermissions(ownerActorId, normalized)
    return writePermissions(
      FolderPermissionsRecord(
        ownerActorId = ownerActorId,
        folder = normalized,
        publicRead = publicRead,
        grants = existing?.grants.orEmpty(),
      ),
    )
  }

  internal fun renameFolderPermissions(
    ownerActorId: String,
    oldFolder: String,
    newFolder: String,
  ): FolderWriteResult {
    val oldNormalized =
      oldFolder.trim().takeIf { it.isNotEmpty() }
        ?: return FolderWriteResult.Refused("a folder name is required")
    val newNormalized =
      newFolder.trim().takeIf { it.isNotEmpty() }
        ?: return FolderWriteResult.Refused("a new folder name is required")
    val error = validateFolderName(newNormalized)
    if (error != null) return FolderWriteResult.Refused(error)
    if (oldNormalized == newNormalized) return FolderWriteResult.Stored
    val oldPerms =
      readFolderPermissions(ownerActorId, oldNormalized) ?: return FolderWriteResult.Stored
    val targetPerms = readFolderPermissions(ownerActorId, newNormalized)
    val mergedGrants =
      if (targetPerms == null) oldPerms.grants
      else {
        val targetActors = targetPerms.grants.mapTo(mutableSetOf()) { it.actorId }
        targetPerms.grants + oldPerms.grants.filterNot { it.actorId in targetActors }
      }
    val merged =
      FolderPermissionsRecord(
        ownerActorId = ownerActorId,
        folder = newNormalized,
        publicRead = targetPerms?.publicRead ?: oldPerms.publicRead,
        grants = mergedGrants,
      )
    val written = writePermissions(merged)
    if (written != FolderWriteResult.Stored) return written
    return deleteFolderPermissions(ownerActorId, oldNormalized)
  }

  internal fun deleteFolderPermissions(ownerActorId: String, folder: String): FolderWriteResult {
    val normalized = folder.trim().takeIf { it.isNotEmpty() } ?: return FolderWriteResult.Stored
    return try {
      Files.deleteIfExists(permissionsFileFor(ownerActorId, normalized))
      FolderWriteResult.Stored
    } catch (_: IOException) {
      FolderWriteResult.Failed("the folder permissions could not be cleared from disk")
    }
  }

  private fun readRecord(file: Path): FolderRecord? {
    if (!Files.exists(file)) return null
    return try {
      if (Files.size(file) > MAX_FILE_BYTES) null
      else
        FOLDER_JSON.decodeFromString(
          FolderRecord.serializer(),
          Files.readString(file, StandardCharsets.UTF_8),
        )
    } catch (_: IOException) {
      null
    } catch (_: SerializationException) {
      null
    }
  }

  private fun readPermissionsRecord(file: Path): FolderPermissionsRecord? {
    if (!Files.exists(file)) return null
    return try {
      if (Files.size(file) > MAX_FILE_BYTES) null
      else
        FOLDER_JSON.decodeFromString(
          FolderPermissionsRecord.serializer(),
          Files.readString(file, StandardCharsets.UTF_8),
        )
    } catch (_: IOException) {
      null
    } catch (_: SerializationException) {
      null
    }
  }

  private fun write(record: FolderRecord): FolderWriteResult {
    val file = fileFor(record.designId)
    val encoded = FOLDER_JSON.encodeToString(FolderRecord.serializer(), record)
    if (encoded.toByteArray(StandardCharsets.UTF_8).size > MAX_FILE_BYTES) {
      return FolderWriteResult.Refused("the folder record is too large")
    }
    return try {
      val temporary = Files.createTempFile(root, "folders", ".tmp")
      try {
        Files.writeString(temporary, encoded, StandardCharsets.UTF_8)
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
      } catch (failure: IOException) {
        Files.deleteIfExists(temporary)
        throw failure
      }
      FolderWriteResult.Stored
    } catch (_: IOException) {
      FolderWriteResult.Failed("the folder record could not be written to disk")
    }
  }

  private fun writePermissions(record: FolderPermissionsRecord): FolderWriteResult {
    val encoded = FOLDER_JSON.encodeToString(FolderPermissionsRecord.serializer(), record)
    if (encoded.toByteArray(StandardCharsets.UTF_8).size > MAX_FILE_BYTES) {
      return FolderWriteResult.Refused("the folder permissions record is too large")
    }
    return try {
      ServeOwnerOnlyFiles.createDirectories(permissionsRoot)
      val file = permissionsFileFor(record.ownerActorId, record.folder)
      val temporary = Files.createTempFile(permissionsRoot, "folder-perms", ".tmp")
      try {
        Files.writeString(temporary, encoded, StandardCharsets.UTF_8)
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
      } catch (failure: IOException) {
        Files.deleteIfExists(temporary)
        throw failure
      }
      FolderWriteResult.Stored
    } catch (_: IOException) {
      FolderWriteResult.Failed("the folder permissions could not be written to disk")
    }
  }

  private val permissionsRoot: Path
    get() = root.resolve("permissions")

  private fun fileFor(designId: String): Path =
    root.resolve(sha256Hex(designId.toByteArray(StandardCharsets.UTF_8)) + ".json")

  private fun permissionsFileFor(ownerActorId: String, folder: String): Path =
    permissionsRoot.resolve(
      sha256Hex("$ownerActorId\u0000$folder".toByteArray(StandardCharsets.UTF_8)) + ".json",
    )

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  private companion object {
    const val MAX_FOLDER_BYTES = 160
    const val MAX_FILE_BYTES = 256 * 1024L
    val FOLDER_JSON = Json { ignoreUnknownKeys = true }
  }
}

@Serializable
internal data class FolderRecord(
  val schema: String = "compose-preview/ui-builder-folders/v1",
  val designId: String,
  val folder: String,
)

@Serializable
internal data class FolderGrantRecord(
  val actorId: String,
  val role: String,
)

@Serializable
internal data class FolderPermissionsRecord(
  val schema: String = "compose-preview/ui-builder-folder-permissions/v1",
  val ownerActorId: String,
  val folder: String,
  val publicRead: Boolean? = null,
  val grants: List<FolderGrantRecord> = emptyList(),
)

internal sealed interface FolderWriteResult {
  data object Stored : FolderWriteResult

  data class Refused(val reason: String) : FolderWriteResult

  data class Failed(val reason: String) : FolderWriteResult
}
