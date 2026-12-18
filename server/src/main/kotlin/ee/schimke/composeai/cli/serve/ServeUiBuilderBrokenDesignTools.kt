package ee.schimke.composeai.cli.serve

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The operator's recovery of designs this host cannot serve ([ServeUiBuilderAdmin]), handed to an
 * agent: so that some tool can always repair a broken design, or at the least delete it, without a
 * shell on the host.
 *
 * The owner's own tools cover most damage: [ServeUiBuilderMcp.REPAIR_DESIGN] for a design whose
 * stored files would not read, and catalog recovery, document replacement and delete for one that
 * reads but will not open. Two cases are left to the operator: a damaged design whose stored header
 * is gone, so the host cannot say who owns it, and a broken design the operator owns. These tools
 * reach both, and any other broken design.
 *
 * Two locks, both checked at every call:
 * - the caller is a configured UI-builder administrator ([isAdministrator]) acting as themselves,
 *   or an agent grant such an administrator approved with `ui-builder-admin-repair`
 *   ([UiBuilderAuthorizationDecision.Authorized.brokenDesignAdministrator]);
 * - the design is one the host cannot serve ([ServeUiBuilderAdmin.unusable]). A design that opens
 *   is answered exactly as one that does not exist, so these tools neither read, change nor delete
 *   working designs, and cannot be used to learn which ids exist.
 */
internal class ServeUiBuilderBrokenDesignTools(
  private val admin: ServeUiBuilderAdmin,
  private val isAdministrator: (actorId: String) -> Boolean,
) {

  /**
   * [administrator] is the identity the caller may administer as, or null; see
   * [UiBuilderAuthorizationDecision.Authorized.brokenDesignAdministrator].
   */
  fun call(tool: String, args: JsonObject, administrator: String?): String {
    if (administrator == null || !isAdministrator(administrator)) {
      throw McpRequestException(GRANT_REQUIRED_MESSAGE)
    }
    return when (tool) {
      LIST_BROKEN_DESIGNS ->
        UI_BUILDER_JSON.encodeToString(BrokenDesignsReplyV1.serializer(), list(args))
      ADMIN_REPAIR_DESIGN ->
        UI_BUILDER_JSON.encodeToString(BrokenDesignRepairedV1.serializer(), repair(args))
      ADMIN_DELETE_DESIGN ->
        UI_BUILDER_JSON.encodeToString(BrokenDesignDeletedV1.serializer(), delete(args))
      else -> throw McpRequestException("unknown UI-builder broken-design tool '$tool'")
    }
  }

  private fun list(args: JsonObject): BrokenDesignsReplyV1 {
    val only = args.text("designId")
    val unusable = admin.unusable()
    val unreadable = admin.unreadable()
    val summaries by lazy { admin.list().associateBy { it.designId } }
    val rows =
      unusable.entries
        .filter { only == null || it.key == only }
        .sortedBy { it.key }
        .map { (designId, reason) ->
          val summary = summaries[designId]
          BrokenDesignV1(
            designId = designId,
            reason = reason,
            unreadable = designId in unreadable,
            title = summary?.title,
            ownerActorId = summary?.ownerActorId,
            revision = summary?.revision,
            backups = admin.backups(designId).map { BrokenDesignBackupV1(it.day, it.revision) },
          )
        }
    if (only != null && rows.isEmpty()) throw notBroken(only)
    val document =
      if (only != null && args.flag("includeDocument") == true && only !in unreadable) {
        admin.document(only)?.let { UI_BUILDER_JSON.parseToJsonElement(it) }
      } else null
    return BrokenDesignsReplyV1(
      summary =
        if (rows.isEmpty()) "No designs on this host are broken."
        else "${rows.size} design(s) this host cannot serve.",
      designs = rows,
      document = document,
    )
  }

  private fun repair(args: JsonObject): BrokenDesignRepairedV1 {
    val designId = args.requiredText("designId")
    val reason = brokenReason(designId)
    val document = args["document"]
    val catalogPin = args["catalogPin"]
    val backupDay = args.text("backupDay")
    if (listOfNotNull(document, catalogPin, backupDay).size > 1) {
      throw McpRequestException("pass at most one of `document`, `catalogPin` and `backupDay`")
    }
    val result =
      if (backupDay != null) {
        if (designId !in admin.unreadable()) {
          throw McpRequestException(
            "design $designId's stored files read ($reason), so a backup does not replace them; " +
              "pass `catalogPin` or `document` instead",
          )
        }
        admin.restoreBackup(designId, backupDay)
      } else if (designId in admin.unreadable()) {
        if (document != null || catalogPin != null) {
          throw McpRequestException(
            "design $designId's stored files do not read, so it has no document to replace; " +
              "call this again without `document` or `catalogPin` to reread and salvage its files",
          )
        }
        admin.restore(designId, files = null, salvageJournal = args.flag("salvageJournal") ?: true)
      } else if (catalogPin != null) {
        admin.repair(designId, repinned(designId, catalogPin))
      } else {
        val json =
          (document as? JsonObject)?.let {
            UI_BUILDER_JSON.encodeToString(JsonObject.serializer(), it)
          }
            ?: throw McpRequestException(
              "design $designId reads but does not open ($reason). Pass `catalogPin` to move " +
                "the stored document onto a served catalog pin unchanged, or `document`: the " +
                "whole repaired DesignDocumentV1. $LIST_BROKEN_DESIGNS with `includeDocument` " +
                "returns the stored one to start from. Or retire it with $ADMIN_DELETE_DESIGN.",
            )
        admin.repair(designId, json)
      }
    return when (result) {
      is ServeUiBuilderAdmin.Result.Restored ->
        BrokenDesignRepairedV1(
          summary =
            "Design $designId is back at revision ${result.revision}" +
              (backupDay?.let { " from its backup of $it" } ?: "") +
              (if (result.droppedJournalBytes > 0) {
                ", ${result.droppedJournalBytes} journal byte(s) of edit history dropped"
              } else "") +
              (result.unusableReason?.let { "; it still does not open: $it" } ?: "."),
          designId = designId,
          revision = result.revision,
          previousReason = reason,
          droppedJournalBytes = result.droppedJournalBytes,
          unusableReason = result.unusableReason,
        )
      is ServeUiBuilderAdmin.Result.Repaired ->
        BrokenDesignRepairedV1(
          summary = "Design $designId opens again at revision ${result.revision}.",
          designId = designId,
          revision = result.revision,
          previousReason = reason,
        )
      is ServeUiBuilderAdmin.Result.NotFound -> throw notBroken(designId)
      is ServeUiBuilderAdmin.Result.Invalid ->
        throw McpRequestException("REPAIR_REJECTED: ${result.reason}. Nothing was changed.")
      is ServeUiBuilderAdmin.Result.Deleted -> error("a repair never deletes")
    }
  }

  private fun delete(args: JsonObject): BrokenDesignDeletedV1 {
    val designId = args.requiredText("designId")
    val reason = brokenReason(designId)
    return when (val result = admin.delete(designId)) {
      is ServeUiBuilderAdmin.Result.Deleted ->
        BrokenDesignDeletedV1(
          summary = "Design $designId is deleted for good, with its comments, links and overlay.",
          designId = designId,
          previousReason = reason,
        )
      is ServeUiBuilderAdmin.Result.NotFound -> throw notBroken(designId)
      is ServeUiBuilderAdmin.Result.Invalid -> throw McpRequestException(result.reason)
      else -> error("a delete only deletes")
    }
  }

  /**
   * The stored document of [designId] with only its `catalogPin` replaced, as JSON: the repair of a
   * design whose pin no longer resolves, done here so the document never crosses the wire. A
   * document can be larger than a request may be, so sending it back whole is not always possible.
   * [admin]'s repair then checks the result exactly as it checks a submitted document.
   */
  private fun repinned(designId: String, catalogPin: JsonElement): String {
    val pin =
      catalogPin as? JsonObject
        ?: throw McpRequestException("`catalogPin` is a catalog pin object, as list_catalogs gives")
    val stored =
      admin.document(designId)?.let { UI_BUILDER_JSON.parseToJsonElement(it) as? JsonObject }
        ?: throw notBroken(designId)
    val storedSystem = (stored["catalogPin"] as? JsonObject)?.get("systemId")
    if (pin["systemId"] != storedSystem) {
      throw McpRequestException(
        "`catalogPin` names ${pin["systemId"]}, but design $designId is for $storedSystem: a " +
          "pin moves a design to another revision of its own catalog, never to another catalog",
      )
    }
    return UI_BUILDER_JSON.encodeToString(
      JsonObject.serializer(),
      JsonObject(stored + ("catalogPin" to pin)),
    )
  }

  /** Why [designId] cannot be served; refused, as not found, for a design that can. */
  private fun brokenReason(designId: String): String =
    admin.unusable()[designId] ?: throw notBroken(designId)

  private fun notBroken(designId: String) =
    McpRequestException(
      "NOT_BROKEN: no design `$designId` that this host cannot serve. These tools reach only " +
        "broken designs; a design that opens is edited, restored or deleted with the ordinary tools.",
    )

  private fun JsonObject.text(name: String): String? =
    this[name]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

  private fun JsonObject.requiredText(name: String): String =
    text(name) ?: throw McpRequestException("`$name` is required")

  private fun JsonObject.flag(name: String): Boolean? =
    (this[name] as? JsonPrimitive)?.booleanOrNull

  companion object {
    const val LIST_BROKEN_DESIGNS = "ui_builder_list_broken_designs"
    const val ADMIN_REPAIR_DESIGN = "ui_builder_admin_repair_design"
    const val ADMIN_DELETE_DESIGN = "ui_builder_admin_delete_design"

    /** In the order a session uses them: find, then repair or delete. */
    val TOOL_NAMES = listOf(LIST_BROKEN_DESIGNS, ADMIN_REPAIR_DESIGN, ADMIN_DELETE_DESIGN)

    internal const val GRANT_REQUIRED_MESSAGE =
      "ADMIN_REPAIR_GRANT_REQUIRED: these tools act on any broken design, whoever owns it, so " +
        "they need a configured UI-builder administrator: in their own session, or through an " +
        "agent grant that administrator approved with `ui-builder-admin-repair` " +
        "(request_access with that capability). Nobody else's approval of it counts."

    private const val WHO =
      " Only for a UI-builder administrator, or an agent with a grant an administrator approved " +
        "with `ui-builder-admin-repair` (request_access with that capability). It reaches only " +
        "designs this server cannot serve; one that opens is answered as not found."

    fun declarations(tool: (String, String, String) -> JsonObject): List<JsonObject> =
      listOf(
        tool(
          LIST_BROKEN_DESIGNS,
          "List the designs this server cannot serve, whoever owns them: each one's id, why it " +
            "does not open, whether its stored files are unreadable (`unreadable`: no document " +
            "left, only a salvage of its files can bring it back), its title, owner and " +
            "revision where the server can still tell, and its daily `backups` (day and " +
            "revision, newest first). With `designId` and `includeDocument`, " +
            "also the stored document of a design that reads but does not open, to repair with " +
            "$ADMIN_REPAIR_DESIGN." +
            WHO,
          """
          {"type":"object","properties":{
            "designId":{"type":"string","description":"Only this design."},
            "includeDocument":{"type":"boolean","description":"With designId: also return its stored document, when it has one. Defaults to false."}
          },"additionalProperties":false}
          """,
        ),
        tool(
          ADMIN_REPAIR_DESIGN,
          "Repair a design this server cannot serve. A design whose stored files do not read is " +
            "reread from the server's disk and, with `salvageJournal` (the default), its damaged " +
            "journal is cut back to its last whole record: recent edit history may be dropped, " +
            "the document is kept. A design that reads but does not open needs `document`, the " +
            "whole repaired DesignDocumentV1, checked against everything that held the original " +
            "back. A design that reads but only names a catalog revision this server no longer " +
            "serves needs just `catalogPin`: the served pin from ui_builder_list_catalogs, " +
            "swapped into the stored document on the server, so even a document too large to " +
            "send is repaired. When the salvage cannot bring an unreadable design back, " +
            "`backupDay` puts it back as one of its daily backups holds it (from " +
            "$LIST_BROKEN_DESIGNS); edits after that day are lost. Nothing changes unless the " +
            "result reads." +
            WHO,
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "salvageJournal":{"type":"boolean","description":"For unreadable files: cut a damaged journal back to its last whole record. Defaults to true."},
            "document":{"type":"object","description":"For a design that reads but does not open: the whole repaired document."},
            "catalogPin":{"type":"object","description":"Instead of document: the served pin of the design's own catalog (ui_builder_list_catalogs), put in place of the stored one."},
            "backupDay":{"type":"string","description":"For unreadable files the salvage cannot mend: the day (yyyy-MM-dd) of one of the design's backups, as ui_builder_list_broken_designs lists them, to restore it from."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          ADMIN_DELETE_DESIGN,
          "Delete a design this server cannot serve, permanently, with its history, comments, " +
            "links and reference overlay. There is no trash to restore it from: use it when " +
            "$ADMIN_REPAIR_DESIGN cannot bring the design back." +
            WHO,
          """
          {"type":"object","properties":{
            "designId":{"type":"string"}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
      )
  }
}

/** [ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS]'s reply. */
@Serializable
internal data class BrokenDesignsReplyV1(
  val summary: String,
  val designs: List<BrokenDesignV1>,
  /** The stored document, when asked for one design that has one. */
  val document: JsonElement? = null,
)

@Serializable
internal data class BrokenDesignV1(
  val designId: String,
  val reason: String,
  /** Its stored files do not read: no document, only a salvage of its files can help. */
  val unreadable: Boolean,
  val title: String? = null,
  val ownerActorId: String? = null,
  val revision: Long? = null,
  /** Its daily backups, newest first: what `backupDay` can restore it from. */
  val backups: List<BrokenDesignBackupV1> = emptyList(),
)

/** One daily backup of a broken design: the UTC day whose last state it holds, and its revision. */
@Serializable internal data class BrokenDesignBackupV1(val day: String, val revision: Long)

/** [ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN]'s reply. */
@Serializable
internal data class BrokenDesignRepairedV1(
  val summary: String,
  val designId: String,
  val revision: Long,
  val previousReason: String,
  val droppedJournalBytes: Long = 0,
  /** Set when the files read now but something else still keeps the design from opening. */
  val unusableReason: String? = null,
)

/** [ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN]'s reply. */
@Serializable
internal data class BrokenDesignDeletedV1(
  val summary: String,
  val designId: String,
  val previousReason: String,
)
