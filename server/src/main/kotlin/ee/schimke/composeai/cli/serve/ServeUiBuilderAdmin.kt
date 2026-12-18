package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.uibuilder.protocol.RevokeActorAccessMutationV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminDesignSummary
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminPort
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminRepair
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminRestore
import ee.schimke.composeai.uibuilder.service.UiBuilderDesignBackup
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderStoredDesignFiles
import ee.schimke.composeai.uibuilder.service.UiBuilderTrashedDesign

/**
 * Runtime UI-builder administration: what designs this host holds, repairing one the host cannot
 * serve (its document, or its stored files), and removing one.
 *
 * The operator's tool, not a collaborator's: it lists every design regardless of ownership and
 * deletes without an ACL, which is why it is reachable only through the UI-builder admin gate:
 * `--admin-token`, or a configured `--ui-builder-admin-actors` identity acting as itself (a grant
 * that identity approved does not reach it). Deleting a design also drops its sidecars — the
 * reference overlay ([ServeUiBuilderReferenceStore]), comment board ([ServeUiBuilderCommentStore])
 * and links record ([ServeUiBuilderLinksStore]) — so nothing is left on disk that names a design no
 * longer there. Leaving one behind is not merely untidy: a design id recreated or re-imported later
 * would inherit the previous design's issue, pull request and thread. The sidecar removals are
 * best-effort: the design state is the record, and a stray overlay file is an orphan, not a
 * resurrected design.
 */
class ServeUiBuilderAdmin(
  private val service: UiBuilderAdminPort,
  private val references: ServeUiBuilderReferenceStore? = null,
  private val comments: ServeUiBuilderCommentStore? = null,
  private val links: ServeUiBuilderLinksStore? = null,
  /** Review verdicts and the implementing pull request, forgotten with the design. */
  private val reviews: ServeUiBuilderReviewStore? = null,
  /** The design list's card pictures, forgotten with the design they were drawn from. */
  private val thumbnails: ServeUiBuilderThumbnails? = null,
  /**
   * The same design service as an actor port, for [eraseActor]: a grant is revoked the way its
   * owner would revoke it, through the service's own access update, so the change is revisioned and
   * audited like every other. Null leaves grants alone and only [comments] are rewritten.
   */
  private val designs: UiBuilderServicePort? = null,
  private val onLog: (String) -> Unit = { System.err.println(it) },
  /** The design's latest guidelines result, forgotten with the design. */
  private val guidelineRecords: ServeUiBuilderGuidelineStore? = null,
  /**
   * Retire the design's watch publication with it ([WatchFacePushStore.retire]); a function so this
   * public class does not name the internal store.
   */
  private val retireWatchPublication: (designId: String) -> Unit = {},
) {
  private val sidecars =
    ServeUiBuilderSidecars(
      references = references,
      comments = comments,
      links = links,
      reviews = reviews,
      thumbnails = thumbnails,
      guidelineRecords = guidelineRecords,
      retireWatchPublication = retireWatchPublication,
      onLog = onLog,
    )

  sealed interface Result {
    /** The design is gone, durably. */
    data class Deleted(val designId: String) : Result

    /** The design is servable again, at this revision. */
    data class Repaired(val designId: String, val revision: Long) : Result

    /**
     * The design's stored files were put back and it is served again, at this revision.
     * [droppedJournalBytes] is how much of a damaged journal a salvage cut off; [unusableReason] is
     * set when the files now read but this build still cannot serve the design (its catalog, say).
     */
    data class Restored(
      val designId: String,
      val revision: Long,
      val droppedJournalBytes: Long,
      val unusableReason: String?,
    ) : Result

    /** Nothing to delete: no design with this id exists here. */
    data class NotFound(val designId: String) : Result

    /** The request itself is malformed (a blank id). */
    data class Invalid(val reason: String) : Result
  }

  /** Every design on the host, oldest first. */
  fun list(): List<UiBuilderAdminDesignSummary> = service.adminListDesigns()

  /** Designs this build cannot serve, by id, each with the reason. */
  fun unusable(): Map<String, String> = service.adminUnusableDesigns()

  /** Designs that remain usable but carry catalog-undeclared properties. */
  fun degraded(): Map<String, String> = service.adminDegradedDesigns()

  /**
   * Of those, the ones whose document cannot be produced at all.
   *
   * The two kinds of quarantine look alike in [unusable] and are not: a design the catalog outgrew
   * still has a document to download and repair, and a design whose stored files would not read
   * does not. Offering those two actions on a row where they cannot work is worse than not offering
   * them, because retiring it is then the operator's only move and they have no way to know that.
   */
  fun unreadable(): Set<String> = service.adminUnreadableDesigns()

  /**
   * The stored document for one design as JSON, or null when there is no such design.
   *
   * Deliberately reachable for a design the host cannot serve: it is the only way to get a
   * quarantined design's content off the host, and the alternative an operator is otherwise left
   * with is [delete].
   */
  fun document(rawDesignId: String): String? =
    rawDesignId.trim().takeIf { it.isNotEmpty() }?.let { service.adminDesignDocument(it) }

  /**
   * Put a repaired document back in place of a quarantined one.
   *
   * Logged like [delete] because it is the same kind of act: an operator changing a design nobody
   * granted them access to. What it repaired is worth the line — a host that quarantined a design
   * on Tuesday and served it again on Wednesday should say so somewhere an operator can read.
   */
  fun repair(rawDesignId: String, documentJson: String): Result {
    val designId = rawDesignId.trim()
    if (designId.isEmpty()) return Result.Invalid("design id is required")
    if (documentJson.isBlank()) return Result.Invalid("a repaired design document is required")
    // A repaired document is a new picture, whatever revision it lands at.
    thumbnails?.evict(designId)
    return when (val outcome = service.adminRepairDesign(designId, documentJson)) {
      is UiBuilderAdminRepair.Repaired -> {
        onLog(
          "serve: admin repaired UI-builder design $designId at revision ${outcome.revision} " +
            "(was unusable: ${outcome.previousReason})",
        )
        Result.Repaired(designId, outcome.revision)
      }
      is UiBuilderAdminRepair.NotFound -> Result.NotFound(designId)
      is UiBuilderAdminRepair.Rejected -> Result.Invalid(outcome.reason)
    }
  }

  /**
   * Every file of one design's stored directory, by relative path, or null when the host stores no
   * such design.
   *
   * The lowest-level copy there is, and the one that works when [document] cannot: a design whose
   * stored files would not read ([unreadable]) has no document to produce, but its files are still
   * on disk, and with them whatever the damage left intact.
   */
  fun files(rawDesignId: String): UiBuilderStoredDesignFiles? =
    rawDesignId.trim().takeIf { it.isNotEmpty() }?.let { service.adminStoredDesignFiles(it) }

  /**
   * Put a design's stored files back: [files] as given (a copy from [files], edited or not), or,
   * when null, the files already on disk. With [salvageJournal], a journal cut short or overwritten
   * is first cut back to its last whole record — the edits after it are lost, the design is not.
   *
   * The runtime stages the result and reads it back before it replaces anything, so a restore that
   * would still not read changes nothing. It never replaces a design the host serves.
   */
  fun restore(
    rawDesignId: String,
    files: Map<String, ByteArray>?,
    salvageJournal: Boolean,
  ): Result {
    val designId = rawDesignId.trim()
    if (designId.isEmpty()) return Result.Invalid("design id is required")
    if (files != null && files.isEmpty()) return Result.Invalid("no files to restore")
    return when (val outcome = service.adminRestoreStoredDesign(designId, files, salvageJournal)) {
      is UiBuilderAdminRestore.Restored -> {
        thumbnails?.evict(designId)
        onLog(
          "serve: admin restored UI-builder design $designId at revision ${outcome.revision} " +
            "from ${if (files == null) "its stored files" else "${files.size} uploaded file(s)"}" +
            (if (outcome.droppedJournalBytes > 0) {
              ", dropping ${outcome.droppedJournalBytes} journal byte(s)"
            } else "") +
            " (was unreadable: ${outcome.previousReason})" +
            (outcome.unusableReason?.let { "; still unusable: $it" } ?: ""),
        )
        Result.Restored(
          designId,
          outcome.revision,
          outcome.droppedJournalBytes,
          outcome.unusableReason,
        )
      }
      is UiBuilderAdminRestore.NotFound -> Result.NotFound(designId)
      is UiBuilderAdminRestore.Rejected -> Result.Invalid(outcome.reason)
    }
  }

  /**
   * The daily backups the host keeps of one design, newest first: one per day it was edited, each
   * the last state it had that day, read back when it was taken.
   */
  fun backups(rawDesignId: String): List<UiBuilderDesignBackup> =
    rawDesignId.trim().takeIf { it.isNotEmpty() }?.let { service.adminDesignBackups(it) }
      ?: emptyList()

  /**
   * Put a design this host cannot read back as its backup from [day] holds it: what is left when
   * [restore]'s salvage cannot bring it back. Everything after that backup is lost. Never replaces
   * a design the host serves, and changes nothing unless the backup reads.
   */
  fun restoreBackup(rawDesignId: String, day: String): Result {
    val designId = rawDesignId.trim()
    if (designId.isEmpty()) return Result.Invalid("design id is required")
    return when (val outcome = service.adminRestoreDesignBackup(designId, day.trim())) {
      is UiBuilderAdminRestore.Restored -> {
        thumbnails?.evict(designId)
        onLog(
          "serve: admin restored UI-builder design $designId at revision ${outcome.revision} " +
            "from its backup of $day (was unreadable: ${outcome.previousReason})" +
            (outcome.unusableReason?.let { "; still unusable: $it" } ?: ""),
        )
        Result.Restored(designId, outcome.revision, 0, outcome.unusableReason)
      }
      is UiBuilderAdminRestore.NotFound -> Result.NotFound(designId)
      is UiBuilderAdminRestore.Rejected -> Result.Invalid(outcome.reason)
    }
  }

  /**
   * What [eraseActor] did.
   *
   * [ownedDesigns] are designs the actor owns. Those are not changed: a design cannot be left
   * without an owner, so the operator decides — delete it here, or have its owner transfer it.
   */
  data class ActorErasure(
    val actorId: String,
    val revokedFrom: List<String>,
    val ownedDesigns: List<String>,
    val commentBoards: Int,
  )

  /**
   * Remove one person from this host's UI-builder records, for an operator asked to.
   *
   * Their grant is revoked on every design that names them, and on every comment board their id is
   * replaced by [ERASED_ACTOR_ID] — as author, resolver, reader and reactor
   * ([ServeUiBuilderCommentStore.eraseActor]).
   *
   * Revision history is not rewritten. The runtime's operation log and commit audit are append-only
   * and hash-bound to the documents they produced, so each revision this actor committed still
   * names them until it ages out of retention or the design is deleted. That is stated here, and in
   * the log line, rather than discovered later.
   */
  suspend fun eraseActor(rawActorId: String): ActorErasure? {
    val actorId = rawActorId.trim()
    if (actorId.isEmpty() || actorId.equals(ERASED_ACTOR_ID, ignoreCase = true)) return null
    val revoked = mutableListOf<String>()
    val owned = mutableListOf<String>()
    val port = designs
    for (design in service.adminListDesigns()) {
      if (design.ownerActorId.equals(actorId, ignoreCase = true)) {
        owned += design.designId
        continue
      }
      if (port == null) continue
      if (revokeGrant(port, design, actorId)) revoked += design.designId
    }
    val boards =
      comments?.let { store ->
        runCatching { store.eraseActor(actorId, ERASED_ACTOR_ID) }.getOrDefault(0)
      } ?: 0
    onLog(
      "serve: admin removed UI-builder actor $actorId: grants revoked on ${revoked.size} " +
        "design(s), ${boards} comment board(s) rewritten, ${owned.size} owned design(s) left " +
        "for the operator; revision history keeps the id",
    )
    return ActorErasure(actorId, revoked, owned, boards)
  }

  /** Revoke [actorId]'s grant on [design] as its owner; true when there was one to revoke. */
  private suspend fun revokeGrant(
    port: UiBuilderServicePort,
    design: UiBuilderAdminDesignSummary,
    actorId: String,
  ): Boolean {
    if (design.collaborators == 0) return false
    val owner =
      runCatching { AuthenticatedUiBuilderActor(design.ownerActorId) }.getOrNull() ?: return false
    // Twice at most: an owner changing the access list between the read and the revoke moves its
    // revision on, and one retry against the new revision is enough for an operator's action.
    repeat(2) {
      val access =
        (port.execute(
            UiBuilderServiceCall(owner, UiBuilderServiceRequest.GetDesignAccess(design.designId)),
          ) as? UiBuilderServiceResponse.DesignAccess)
          ?.access ?: return false
      val grants = access.actorGrants.filter { it.actorId.equals(actorId, ignoreCase = true) }
      if (grants.isEmpty()) return false
      val updated =
        port.execute(
          UiBuilderServiceCall(
            owner,
            UiBuilderServiceRequest.UpdateDesignAccess(
              design.designId,
              access.accessRevision,
              grants.map { RevokeActorAccessMutationV1(it.actorId) },
            ),
          ),
        )
      if (updated is UiBuilderServiceResponse.DesignAccess) return true
    }
    onLog("serve: grant for $actorId on UI-builder design ${design.designId} not revoked")
    return false
  }

  fun delete(rawDesignId: String): Result {
    val designId = rawDesignId.trim()
    if (designId.isEmpty()) return Result.Invalid("design id is required")
    // Permanent, past the trash: the operator's delete is the one that does not wait a day, and it
    // also empties a design already in the trash.
    if (!service.adminDeleteDesign(designId)) return Result.NotFound(designId)
    onLog("serve: admin deleted UI-builder design $designId")
    sidecars.sweep(designId)
    return Result.Deleted(designId)
  }

  /** Every design in the trash, whoever deleted it, most recently deleted first. */
  fun trash(): List<UiBuilderTrashedDesign> = service.adminListTrash()
}

/**
 * What an erased actor's id is replaced with in the records that keep what they said.
 *
 * One value for everybody rather than one per person: a per-person placeholder would still tie
 * every comment one person wrote together, which is most of what the id was.
 */
const val ERASED_ACTOR_ID: String = "removed-user"
