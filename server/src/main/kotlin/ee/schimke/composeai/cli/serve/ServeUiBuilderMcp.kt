package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.uibuilder.export.LauncherWidgetCodeExporter
import ee.schimke.composeai.uibuilder.export.RecordFreeExport
import ee.schimke.composeai.uibuilder.export.RemoteDocumentExportSupport
import ee.schimke.composeai.uibuilder.export.UiBuilderBuildFeatures
import ee.schimke.composeai.uibuilder.export.WEAR_WIDGET_CONTAINER_IDS
import ee.schimke.composeai.uibuilder.export.WearWidgetHostShape
import ee.schimke.composeai.uibuilder.export.toUiBuilderDocument
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelineFrame
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelineFrames
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelinePicture
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelinePrompt
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelineRecord
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelineRequest
import ee.schimke.composeai.uibuilder.guidelines.DesignGuidelineRuleSet
import ee.schimke.composeai.uibuilder.guidelines.GuidelineEvidenceOffer
import ee.schimke.composeai.uibuilder.guidelines.JEV_DECISION_MODEL
import ee.schimke.composeai.uibuilder.guidelines.plan
import ee.schimke.composeai.uibuilder.guidelines.wanted
import ee.schimke.composeai.uibuilder.hostlogic.HostLogicSimulator
import ee.schimke.composeai.uibuilder.protocol.ApplyOperationRequestV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.ComponentCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.CreateDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessActionV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessRoleV1
import ee.schimke.composeai.uibuilder.protocol.DesignCommandV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignHomeV1
import ee.schimke.composeai.uibuilder.protocol.DesignListItemV1
import ee.schimke.composeai.uibuilder.protocol.DesignMutationV1
import ee.schimke.composeai.uibuilder.protocol.DesignUpdateEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.DiagnosticSeverityV1
import ee.schimke.composeai.uibuilder.protocol.ExportArtifactV1
import ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1
import ee.schimke.composeai.uibuilder.protocol.ExportDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.ExportEncodingV1
import ee.schimke.composeai.uibuilder.protocol.ExportFormatV1
import ee.schimke.composeai.uibuilder.protocol.GetDesignAccessRequestV1
import ee.schimke.composeai.uibuilder.protocol.GetSnapshotRequestV1
import ee.schimke.composeai.uibuilder.protocol.GrantActorAccessMutationV1
import ee.schimke.composeai.uibuilder.protocol.ListCatalogsRequestV1
import ee.schimke.composeai.uibuilder.protocol.ListDesignsRequestV1
import ee.schimke.composeai.uibuilder.protocol.McpResponseEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.OpenDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.PropertyCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.RemoteProfileTargetV1
import ee.schimke.composeai.uibuilder.protocol.RevokeActorAccessMutationV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.protocol.SlotCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.UiBuilderRequestV1
import ee.schimke.composeai.uibuilder.protocol.UpdateDesignAccessRequestV1
import ee.schimke.composeai.uibuilder.reference.ReferenceFit
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.ProtocolRequestMapping
import ee.schimke.composeai.uibuilder.service.UiBuilderAssetPort
import ee.schimke.composeai.uibuilder.service.UiBuilderAssetWrite
import ee.schimke.composeai.uibuilder.service.UiBuilderBranchPort
import ee.schimke.composeai.uibuilder.service.UiBuilderProtocolMapper
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderStoredDesignRepair
import ee.schimke.composeai.uibuilder.service.UiBuilderStoredDesignRepairPort
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionRejectedException
import ee.schimke.composeai.uibuilder.service.UiBuilderTrashedDesign
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * The UI builder, reachable by an agent as well as a browser.
 *
 * A thin typed door onto [UiBuilderServicePort]: the same port, [requiredCapability] mapping,
 * [UiBuilderProtocolMapper] and authenticated-actor rule the HTTP routes use. One MCP tool per
 * protocol request, replying with the released [McpResponseEnvelopeV1]. No design semantics live
 * here, so an agent gets the service's own refusals and the generator's own reasons; the gate an
 * agent reaches is the gate a person reaches.
 */
class ServeUiBuilderMcp(
  private val service: UiBuilderServicePort,
  /**
   * Configured public origin new documents are homed at; null stamps nothing rather than a made-up
   * address.
   */
  private val serverOrigin: () -> String? = { null },
  /**
   * The native render lane, or null on a host without a playground bundle. The tool stays
   * discoverable and returns [NATIVE_RENDER_UNAVAILABLE] so clients can report the gap.
   */
  private val nativePreview: UiBuilderNativePreviewLane? = null,
  /**
   * The design's discussion, or null on a host without durable state (the tools are then absent,
   * the rule for this whole surface). Shares one feed with the browser panel, and [AWAIT_COMMENTS]
   * lets an agent wait for replies instead of polling.
   */
  private val comments: ServeUiBuilderCommentStore? = null,
  /** Reference overlays, for [SET_REFERENCE] and [COMPARE_REFERENCE]. */
  private val references: ServeUiBuilderReferenceStore? = null,
  /**
   * What each design is for (issue, frame, implementing PR), or null without durable state (tools
   * absent).
   */
  private val links: ServeUiBuilderLinksStore? = null,
  /**
   * The Watch Face Push publish flag ([PUBLISH_WATCH_FACE]); null on a host without it (tool
   * absent).
   */
  private val watchFacePush: WatchFacePush? = null,
  /**
   * The `android-dwf` surface, for [VALIDATE_WATCH_FACE]: the packager's validators on a revision's
   * face. Null on a host without the UI builder's watch-face lane (tool absent).
   */
  private val watchFaces: UiBuilderDwfPreview? = null,
  /** The per-edit cost of a watch face ([WATCH_FACE_COST_KEY]); only used with [watchFaces]. */
  private val watchFaceCost: WatchFaceCostEstimator = WatchFaceCostEstimator(),
  private val onLog: (String) -> Unit = { System.err.println(it) },
  /**
   * Bytes behind a design's `assets` map, so an agent can put a photograph in a design. Null
   * without durable state (tool absent).
   */
  private val assets: UiBuilderAssetPort? = null,
  /**
   * Dry-run "would this be accepted and export?" over a scratch service; null leaves [VALIDATE]
   * absent. See [UiBuilderDraftValidator].
   */
  private val validator: UiBuilderDraftValidator? = null,
  /**
   * Review verdicts and the implementing PR; null leaves those tools absent. See
   * [ServeUiBuilderReviewStore].
   */
  private val reviews: ServeUiBuilderReviewStore? = null,
  /**
   * Design branches (fork, list, merge, archive); null leaves the branch tools absent. See
   * [ServeUiBuilderBranchTools].
   */
  private val branches: UiBuilderBranchPort? = null,
  private val agentPresence: ServeUiBuilderAgentPresence? = null,
  /**
   * The `guidelines` check of [CHECK_DESIGN] on the operator's OpenRouter key; null reports it
   * skipped.
   */
  private val guidelines: ServeUiBuilderGuidelines? = null,
  /**
   * Each design's latest guidelines result. Null leaves [GET_GUIDELINES] and [RECORD_GUIDELINES]
   * absent and [CHECK_DESIGN] records nothing.
   */
  private val guidelineRecords: ServeUiBuilderGuidelineStore? = null,
  /**
   * Cached per-revision guidelines pictures ([ServeUiBuilderGuidelineFrames]); null draws every
   * picture per request, without a budget.
   */
  private val guidelineFrames: ServeUiBuilderGuidelineFrames? = null,
  /**
   * A Wear widget's native thumbnail at a revision (the Pixel Watch frame), so it isn't drawn
   * twice. See [ServeUiBuilderThumbnails.nativeWidgetThumbnail].
   */
  private val widgetThumbnail: (designId: String, revision: Long) -> ByteArray? = { _, _ -> null },
  /**
   * How long a prompt waits for undrawn frames; asked per prompt since `settings.json` can change
   * it at runtime.
   */
  private val guidelinePictureBudgetMillis: () -> Long = {
    DEFAULT_GUIDELINES_PICTURE_BUDGET_SECONDS * 1_000
  },
  /**
   * Each builder catalog's own guidelines; others fall back to the bundled rules. Null keeps every
   * design on the bundled rules.
   */
  private val catalogGuidelines: ServeCatalogGuidelines? = null,
  /**
   * The owner's repair of a design this host could not read ([REPAIR_DESIGN]); null on a runtime
   * without it (tool absent). Must be held to a grant's named designs like [service] is.
   */
  private val repair: UiBuilderStoredDesignRepairPort? = null,
  /**
   * The operator's recovery of designs this host cannot serve, for
   * [ServeUiBuilderBrokenDesignTools]; null leaves those tools absent. Reached only by a configured
   * administrator ([isUiBuilderAdministrator]) or a grant one approved.
   */
  brokenDesignAdmin: ServeUiBuilderAdmin? = null,
  /** Whether an actor id is a configured UI-builder administrator (`--ui-builder-admin-actors`). */
  isUiBuilderAdministrator: (actorId: String) -> Boolean = { false },
  /**
   * The per-account budget of [VIEW]'s motion frames (`frames`, `durationMs`, `times`, `ambient`):
   * each call draws up to [UiBuilderMotionView.MAX_FRAMES] exports, so it is charged by the
   * account, one in flight at a time. Null leaves it unmetered.
   */
  private val motionLimiter: ServeRateLimiter? =
    ServeRateLimiter(
      permitsPerWindow = MOTION_VIEWS_PER_MINUTE,
      windowSeconds = 60,
      maxConcurrent = 1,
    ),
  /** The instant a motion view with no `times` starts at. */
  private val motionClock: () -> Long = System::currentTimeMillis,
) {

  /** Revisions, restore, fork and diff; see [ServeUiBuilderHistoryTools]. */
  private val history = ServeUiBuilderHistoryTools(service, serverOrigin, links)

  /** The editor MCP App's load, save and follow; see [ServeUiBuilderEditorApp]. */
  private val editorTools = ServeUiBuilderEditorTools(service)

  /**
   * Find, repair and delete designs this host cannot serve; see [ServeUiBuilderBrokenDesignTools].
   */
  private val brokenDesignTools = brokenDesignAdmin?.let {
    ServeUiBuilderBrokenDesignTools(it, isUiBuilderAdministrator)
  }

  /** Whether the broken-design tools exist on this host. */
  val supportsBrokenDesignAdmin: Boolean
    get() = brokenDesignTools != null

  /** Branch, list, merge and archive; see [ServeUiBuilderBranchTools]. */
  private val branchTools = branches?.let(::ServeUiBuilderBranchTools)

  /** Compare and pick among a design's branches; see [ServeUiBuilderAlternativeTools]. */
  private val alternativeTools = branches?.let {
    ServeUiBuilderAlternativeTools(service, it, validator)
  }

  /** Whether this host keeps design branches, and so whether the branch tools exist. */
  val supportsBranches: Boolean
    get() = branches != null

  /** Whether this host keeps design discussions, and so whether the comment tools exist. */
  val supportsComments: Boolean
    get() = comments != null

  /** Whether this host keeps design assets, and so whether [PUT_ASSET] exists. */
  val supportsAssets: Boolean
    get() = assets != null

  /** Whether this host records what a design is for, and so whether the links tools exist. */
  val supportsLinks: Boolean
    get() = links != null

  /**
   * Whether this host publishes watch faces to watches, and so whether [PUBLISH_WATCH_FACE] exists.
   */
  val supportsWatchFacePush: Boolean
    get() = watchFacePush != null

  /**
   * Whether this host's runtime repairs unreadable designs, and so whether [REPAIR_DESIGN] exists.
   */
  val supportsRepair: Boolean
    get() = repair != null

  /** Whether this host has the watch-face lane, and so whether [VALIDATE_WATCH_FACE] exists. */
  val supportsWatchFaceValidation: Boolean
    get() = watchFaces != null

  /** Whether this host keeps reference overlays, and so whether the reference tools exist. */
  val supportsReferences: Boolean
    get() = references != null

  /** Whether this host can check a design without saving it, and so whether [VALIDATE] exists. */
  val supportsValidation: Boolean
    get() = validator != null

  /** Whether this host records review decisions and implementations, and so whether they exist. */
  val supportsReviews: Boolean
    get() = reviews != null

  /** Whether this host keeps guidelines results, and so whether their tools exist. */
  val supportsGuidelineRecords: Boolean
    get() = guidelineRecords != null

  /** What a tool needs from the caller before it may run. Null when the name is not ours. */
  fun capabilityFor(tool: String): UiBuilderRouteCapability? =
    when (tool) {
      LIST_CATALOGS,
      SEARCH_COMPONENTS,
      LIST_DESIGNS,
      GET_DESIGN,
      PREVIEW_CATALOG_RECOVERY,
      // Reading a design's access list is gated at the door like any other read, and by the
      // service on top of that: only the owner is told who else holds a grant.
      DESIGN_ACCESS -> UiBuilderRouteCapability.READ
      AWAIT_DESIGN -> UiBuilderRouteCapability.READ
      // The editor app's open, load and follow read; its save writes. Whether they exist at all is
      // the transport's decision (the archive's `mcpApp`); see [ServeUiBuilderEditorApp].
      in ServeUiBuilderEditorTools.TOOL_NAMES -> ServeUiBuilderEditorTools.capabilityFor(tool)
      // History: listing and diffing are reads; restore writes, and fork creates a design.
      ServeUiBuilderHistoryTools.LIST_REVISIONS,
      ServeUiBuilderHistoryTools.DIFF_DESIGNS -> UiBuilderRouteCapability.READ
      ServeUiBuilderHistoryTools.RESTORE_REVISION,
      ServeUiBuilderHistoryTools.FORK_DESIGN -> UiBuilderRouteCapability.WRITE
      // Branches: listing reads the parent; branching, merging and archiving write it (the service
      // adds its own checks).
      ServeUiBuilderBranchTools.LIST_BRANCHES ->
        if (branches == null) null else UiBuilderRouteCapability.READ
      ServeUiBuilderBranchTools.BRANCH_DESIGN,
      ServeUiBuilderBranchTools.MERGE_BRANCH,
      ServeUiBuilderBranchTools.ARCHIVE_BRANCH ->
        if (branches == null) null else UiBuilderRouteCapability.WRITE
      // Comparing and asking which to keep read the parent and its branches; neither writes.
      ServeUiBuilderAlternativeTools.COMPARE_BRANCHES,
      ServeUiBuilderAlternativeTools.PICK_BRANCH ->
        if (branches == null) null else UiBuilderRouteCapability.READ
      LIST_COMMENTS,
      AWAIT_COMMENTS -> if (comments == null) null else UiBuilderRouteCapability.READ
      POST_COMMENT,
      RESOLVE_COMMENT_THREAD,
      // Acknowledging and reacting write to the board, and acknowledging clears the agent's notice,
      // so they are gated as writes.
      ACKNOWLEDGE_COMMENT,
      REACT_TO_COMMENT -> if (comments == null) null else UiBuilderRouteCapability.WRITE
      CREATE_DESIGN,
      APPLY,
      MOVE_DESIGN_HOME,
      REPLACE_DESIGN_DOCUMENT,
      // A write on the target; the source is read as the actor, so it needs their read too.
      COPY_DESIGN_INTO,
      RENAME_DESIGN,
      // Sharing writes to the design's access control, and the service admits only its owner.
      SHARE_DESIGN,
      // Gated at the door as a write; the service then admits only the design's owner. There is
      // no `delete` capability to hand out on purpose — see [DELETE_DESIGN]. Restoring is the same
      // door the other way, and the trash listing names only what the caller could restore.
      DELETE_DESIGN,
      RESTORE_DESIGN -> UiBuilderRouteCapability.WRITE
      LIST_TRASH -> UiBuilderRouteCapability.READ
      EXPORT -> UiBuilderRouteCapability.EXPORT
      EXPORT_DOCUMENT ->
        if (RemoteDocumentExportSupport.formats.isEmpty()) null else UiBuilderRouteCapability.EXPORT
      // A write to the design — the registry is part of the document and moves its revision —
      // gated as one, and absent where the host has nowhere to keep the bytes.
      PUT_ASSET -> if (assets == null) null else UiBuilderRouteCapability.WRITE
      // Links are gated as the design's own read and write, since they say as much about the work
      // as the design does.
      GET_LINKS -> if (links == null) null else UiBuilderRouteCapability.READ
      SET_LINKS -> if (links == null) null else UiBuilderRouteCapability.WRITE
      // A write gated at the door; the push lane then admits only the design's owner.
      PUBLISH_WATCH_FACE -> if (watchFacePush == null) null else UiBuilderRouteCapability.WRITE
      // A write gated at the door; a grant also needs `ui-builder-repair` ([mayRepair]), and the
      // runtime then admits only the design's owner or an agent acting for them.
      REPAIR_DESIGN -> if (repair == null) null else UiBuilderRouteCapability.WRITE
      // Gated at the door as a read or a write; the tools then require a configured administrator
      // or a grant one approved with `ui-builder-admin-repair`, and reach only broken designs.
      ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS ->
        if (brokenDesignTools == null) null else UiBuilderRouteCapability.READ
      ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
      ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN ->
        if (brokenDesignTools == null) null else UiBuilderRouteCapability.WRITE
      // The same gate as the HTTP route: the face goes to the packager, which is an export.
      VALIDATE_WATCH_FACE -> if (watchFaces == null) null else UiBuilderRouteCapability.EXPORT
      // The reference overlay is gated as the browser's reference routes are: attaching one is
      // the design's own write, measuring against it the design's read.
      SET_REFERENCE -> if (references == null) null else UiBuilderRouteCapability.WRITE
      COMPARE_REFERENCE -> if (references == null) null else UiBuilderRouteCapability.READ
      // Same capability as export: a native render compiles and runs the exported Kotlin. Stays
      // discoverable on a host that can't compile, returning NATIVE_RENDER_UNAVAILABLE.
      RENDER_NATIVE -> UiBuilderRouteCapability.EXPORT
      // A read: nothing is written, and the document checked is either the caller's own or one the
      // service has just opened for them as a read.
      VALIDATE -> if (validator == null) null else UiBuilderRouteCapability.READ
      // Viewing is reading (the default frame is the PNG export); the native frame also needs
      // export, via [additionalCapabilityFor].
      VIEW -> UiBuilderRouteCapability.READ
      // Both read without writing; `rendered: true` compiles Kotlin, so [additionalCapabilityFor]
      // requires export then.
      CHECK_DESIGN -> UiBuilderRouteCapability.READ
      // Runs the design's own host logic on a sandboxed interpreter and writes nothing.
      SIMULATE_ACTION -> UiBuilderRouteCapability.READ
      RENDER_DESIGN_MATRIX -> if (validator == null) null else UiBuilderRouteCapability.READ
      // Recording a verdict or the implementing pull request is saying something about the design,
      // gated as the comment tools are: a write at the door, the design's own read inside.
      RECORD_DECISION,
      SET_IMPLEMENTATION -> if (reviews == null) null else UiBuilderRouteCapability.WRITE
      AWAIT_DECISION,
      IMPLEMENTATION_STATUS -> if (reviews == null) null else UiBuilderRouteCapability.READ
      FIND_DESIGN_FOR_PR ->
        if (reviews == null && links == null) null else UiBuilderRouteCapability.READ
      // Reading the prompt is a read; its pictures and source need export via
      // [additionalCapabilityFor].
      GUIDELINES_PROMPT -> UiBuilderRouteCapability.READ
      // A recorded result is said about the design, gated as a decision is.
      GET_GUIDELINES -> if (guidelineRecords == null) null else UiBuilderRouteCapability.READ
      RECORD_GUIDELINES -> if (guidelineRecords == null) null else UiBuilderRouteCapability.WRITE
      else -> null
    }

  /**
   * A second capability this call needs beyond [capabilityFor], or null. Only [VIEW] with
   * `renderer: "native"`, which must not bypass [RENDER_NATIVE]'s export gate.
   */
  fun additionalCapabilityFor(tool: String, args: JsonObject): UiBuilderRouteCapability? =
    when {
      tool == VIEW && args.text(RENDERER_ARGUMENT) == ServeUiBuilderView.RENDERER_NATIVE ->
        UiBuilderRouteCapability.EXPORT
      // Matching layers measures the native render, which compiles Kotlin as [VIEW]'s does.
      tool == COMPARE_REFERENCE && args.referenceRenderer() == ServeUiBuilderView.RENDERER_NATIVE ->
        UiBuilderRouteCapability.EXPORT
      // Measuring touch targets on a real render compiles the design's Kotlin, as [RENDER_NATIVE]
      // does, and the same grant gates it.
      tool == CHECK_DESIGN && args[RENDERED_ARGUMENT]?.jsonPrimitive?.booleanOrNull == true ->
        UiBuilderRouteCapability.EXPORT
      // The prompt's pictures are native renders and its source the Compose export.
      tool == GUIDELINES_PROMPT && args[RENDERED_ARGUMENT]?.jsonPrimitive?.booleanOrNull != false ->
        UiBuilderRouteCapability.EXPORT
      // The status hands over the Compose export unless asked not to, which is an export.
      tool == IMPLEMENTATION_STATUS &&
        args[INCLUDE_EXPORT_ARGUMENT]?.jsonPrimitive?.booleanOrNull != false ->
        UiBuilderRouteCapability.EXPORT
      else -> null
    }

  /**
   * Runs one tool as [actor], returning the released MCP envelope. [callId] (the client's JSON-RPC
   * id) is echoed so batched replies can be told apart.
   */
  suspend fun call(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
    /** Optional 2025 request-scoped interaction; every operation must retain a text fallback. */
    clientInteraction: ServeCatalogMcp.ClientInteraction =
      ServeCatalogMcp.ClientInteraction.Unsupported,
    /**
     * Whether the caller's credential also carries the export capability. Asked only by [VIEW] with
     * no `renderer`, to choose the native frame when a selection has to be outlined.
     */
    mayExport: () -> Boolean = { false },
    /**
     * Whether the caller may publish watch faces ([mayPublishWatchFaces]): a person's own session,
     * or a grant carrying `ui-builder-publish`. Asked only by [PUBLISH_WATCH_FACE].
     */
    mayPublish: () -> Boolean = { false },
    /**
     * Whether the caller may repair designs this host could not read ([mayRepairStoredDesigns]): a
     * person's own session, or a grant carrying `ui-builder-repair`. Asked only by [REPAIR_DESIGN].
     */
    mayRepair: () -> Boolean = { false },
    /**
     * The identity the caller may administer broken designs as ([brokenDesignAdministrator]), or
     * null. Asked only by [ServeUiBuilderBrokenDesignTools].
     */
    brokenDesignAdministrator: () -> String? = { null },
    /**
     * Whether the caller's credential also carries the write capability. Asked only by the editor
     * app's load ([ServeUiBuilderEditorTools.EDITOR_READ], its `writable`) and save.
     */
    mayWrite: () -> Boolean = { false },
  ): String {
    // Only a design this actor may read can acquire presence. A failed or spoofed design id
    // must never reveal another actor's access or add a participant to someone else's room.
    // The editor app is a person editing, not an agent, so its calls never announce one.
    val designId = args.text("designId")?.takeIf { tool !in ServeUiBuilderEditorTools.TOOL_NAMES }
    val leave =
      if (designId != null && service.canRead(actor, designId)) {
        agentPresence?.enter(
          designId,
          actor.actorId,
          args.text("agentName"),
          args.text("agentModel"),
        )
      } else null
    try {
      return withCommentNotice(
        tool,
        args,
        actor,
        withLinks(
          tool,
          args,
          withHome(
            tool,
            withWatchFaceCost(
              tool,
              args,
              actor,
              run(
                tool,
                args,
                actor,
                callId,
                clientInteraction,
                mayExport,
                mayPublish,
                mayRepair,
                brokenDesignAdministrator,
                mayWrite,
              ),
            ),
          ),
        ),
      )
    } finally {
      leave?.invoke()
    }
  }

  private suspend fun run(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
    clientInteraction: ServeCatalogMcp.ClientInteraction,
    mayExport: () -> Boolean,
    mayPublish: () -> Boolean,
    mayRepair: () -> Boolean,
    brokenDesignAdministrator: () -> String?,
    mayWrite: () -> Boolean,
  ): String {
    val request =
      when (tool) {
        LIST_CATALOGS -> return listCatalogs(args, actor, callId)
        SEARCH_COMPONENTS -> return searchComponents(args, actor, callId)
        LIST_DESIGNS ->
          ListDesignsRequestV1(
            cursor = args.text("cursor"),
            limit = args.number("limit")?.toInt() ?: DEFAULT_DESIGN_PAGE,
          )
        GET_DESIGN ->
          GetSnapshotRequestV1(
            designId = args.requiredText("designId"),
            revision = args.number("revision"),
          )
        PREVIEW_CATALOG_RECOVERY -> return previewCatalogRecovery(args, actor, callId)
        CREATE_DESIGN ->
          when (val plan = createDesign(args, actor, clientInteraction)) {
            is CreatePlan.Create -> plan.request
            is CreatePlan.Answered -> return plan.text
          }
        MOVE_DESIGN_HOME,
        REPLACE_DESIGN_DOCUMENT ->
          return authoritativeDocumentMutation(tool, args, actor, callId, clientInteraction)
        COPY_DESIGN_INTO -> return copyDesignInto(args, actor, callId)
        RENAME_DESIGN,
        DELETE_DESIGN,
        RESTORE_DESIGN,
        LIST_TRASH -> return manageDesign(tool, args, actor, callId)
        DESIGN_ACCESS -> GetDesignAccessRequestV1(designId = args.requiredText("designId"))
        SHARE_DESIGN -> {
          args.text("visibility")?.let { value ->
            if (args.text("actorId") != null)
              throw McpRequestException("pass visibility or actorId, not both")
            val visibility =
              try {
                UiBuilderDefaultVisibility.parseRequested(value)
              } catch (e: IllegalArgumentException) {
                throw McpRequestException(e.message.orEmpty())
              } ?: throw McpRequestException("visibility must be private or public")
            return envelope(
              callId,
              service.setDesignVisibility(actor, args.requiredText("designId"), visibility),
            )
          }
          share(args, actor)
        }
        APPLY -> apply(args, actor)
        EXPORT_DOCUMENT ->
          return envelope(
            callId,
            service.execute(
              UiBuilderServiceCall(
                actor,
                UiBuilderServiceRequest.ExportDocument(
                  args.requiredDocument(),
                  args.exportFormat(),
                ),
              ),
            ),
          )
        EXPORT ->
          ExportDesignRequestV1(
            designId = args.requiredText("designId"),
            revision = args.number("revision"),
            format = args.exportFormat(),
          )
        RENDER_NATIVE -> return renderNative(args, actor)
        VIEW -> return view(args, actor, mayExport)
        PUT_ASSET -> return envelope(callId, putAsset(args, actor))
        AWAIT_DESIGN -> return awaitDesign(args, actor)
        LIST_COMMENTS,
        AWAIT_COMMENTS,
        POST_COMMENT,
        RESOLVE_COMMENT_THREAD,
        ACKNOWLEDGE_COMMENT,
        REACT_TO_COMMENT -> return commentTool(tool, args, actor)
        GET_LINKS,
        SET_LINKS -> return linksTool(tool, args, actor)
        PUBLISH_WATCH_FACE -> return publishWatchFace(args, actor, mayPublish)
        REPAIR_DESIGN -> return repairDesign(args, actor, mayRepair)
        in ServeUiBuilderBrokenDesignTools.TOOL_NAMES ->
          return (brokenDesignTools
              ?: throw McpRequestException("this host does not administer broken designs"))
            .call(tool, args, brokenDesignAdministrator())
        VALIDATE_WATCH_FACE -> return validateWatchFace(args, actor)
        VALIDATE -> return validate(args, actor)
        CHECK_DESIGN -> return checkDesign(args, actor)
        SIMULATE_ACTION -> return simulateAction(args, actor)
        RENDER_DESIGN_MATRIX -> return renderDesignMatrix(args, actor, mayExport)
        RECORD_DECISION,
        AWAIT_DECISION,
        SET_IMPLEMENTATION,
        IMPLEMENTATION_STATUS -> return reviewTool(tool, args, actor)
        FIND_DESIGN_FOR_PR -> return findDesignForPr(args, actor)
        GUIDELINES_PROMPT -> return guidelinesPrompt(args, actor)
        GET_GUIDELINES -> return getGuidelines(args, actor)
        RECORD_GUIDELINES -> return recordGuidelines(args, actor)
        SET_REFERENCE -> return setReference(args, actor)
        COMPARE_REFERENCE -> return compareReference(args, actor)
        in ServeUiBuilderHistoryTools.TOOL_NAMES -> return history.call(tool, args, actor)
        in ServeUiBuilderEditorTools.TOOL_NAMES ->
          return editorTools.call(tool, args, actor, mayWrite)
        in ServeUiBuilderBranchTools.TOOL_NAMES ->
          return (branchTools
              ?: throw McpRequestException("this host does not keep design branches"))
            .call(tool, args, actor)
        in ServeUiBuilderAlternativeTools.TOOL_NAMES ->
          return (alternativeTools
              ?: throw McpRequestException("this host does not keep design branches"))
            .call(tool, args, actor, clientInteraction)
        else -> throw McpRequestException("unknown UI-builder tool '$tool'")
      }
    val response =
      if (request is CreateDesignRequestV1) {
        val visibility =
          try {
            UiBuilderDefaultVisibility.parseRequested(args.text("visibility"))
          } catch (e: IllegalArgumentException) {
            throw McpRequestException(e.message.orEmpty())
          }
        withDesignCreationVisibility(visibility) { execute(request, actor) }
      } else execute(request, actor)
    if (request is ExportDesignRequestV1 && request.format == ExportFormatV1.BUNDLE) {
      return withBundleFiles(
        envelope(callId, response, includeCatalog = args.includeCatalog()),
        response,
      )
    }
    return envelope(callId, response, includeCatalog = args.includeCatalog())
  }

  /**
   * A bundle export's reply with its archive listed beside the base64 `content`, under
   * `bundleFiles`: each entry's path and size, and the text of its XML files. An agent reads the
   * face (`res/raw/watchface.xml`, what dwf-preview takes) without unzipping anything.
   */
  private fun withBundleFiles(envelope: String, response: UiBuilderServiceResponse): String {
    val artifact = (response as? UiBuilderServiceResponse.Export)?.artifact ?: return envelope
    if (artifact.encoding != ExportEncodingV1.BASE64 || artifact.content.isEmpty()) return envelope
    val entries =
      runCatching { bundleEntries(java.util.Base64.getDecoder().decode(artifact.content)) }
        .getOrNull() ?: return envelope
    val root = Json.parseToJsonElement(envelope) as? JsonObject ?: return envelope
    return JsonObject(root + ("bundleFiles" to entries)).toString()
  }

  /**
   * The catalogs a design may pin to, as a summary ([CatalogSummaryReplyV1], a few KB, including
   * the pin) by default, since the full capability (~72 KB) is mostly irrelevant to authoring.
   * `full: true` returns the released envelope; `componentIds` narrows either.
   */
  private suspend fun listCatalogs(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String {
    val full = args[FULL_ARGUMENT]?.jsonPrimitive?.booleanOrNull == true
    val componentIds =
      (args[COMPONENT_IDS_ARGUMENT] as? JsonArray)
        ?.map {
          it.jsonPrimitive.contentOrNull
            ?: throw McpRequestException("`$COMPONENT_IDS_ARGUMENT` must hold component ids")
        }
        ?.toSet()
    val listed =
      when (val response = execute(ListCatalogsRequestV1, actor)) {
        is UiBuilderServiceResponse.Catalogs -> response
        else -> return envelope(callId, response)
      }
    val catalogs =
      listed.catalogs.map { catalog ->
        if (componentIds == null) catalog
        else
          catalog
            .newBuilder()
            .also { it.components = catalog.components.filter { it.componentId in componentIds } }
            .build()
      }
    if (full) {
      return envelope(callId, UiBuilderServiceResponse.Catalogs(catalogs, listed.pins))
    }
    return SUMMARY_JSON.encodeToString(
      CatalogSummaryReplyV1.serializer(),
      CatalogSummaryReplyV1(
        callId = callId,
        catalogs =
          catalogs.map { catalog ->
            val systemId = catalog.benchmark.catalogSystemId
            CatalogSummaryV1(
              systemId = systemId,
              platform = catalog.statusSemantics[PLATFORM_KEY]?.jsonPrimitive?.contentOrNull,
              catalogPin = listed.pins[systemId],
              exportCapabilities = catalog.exportCapabilities,
              modifiers = catalog.components.flatMap { it.modifierCapabilities }.distinct(),
              components = catalog.components.map(::summarize),
            )
          },
      ),
    )
  }

  /**
   * Components [UiBuilderComponentSearch] matches `query` against — id, display name, Compose
   * symbol, role and traits, ignoring case and separators — best first, in [listCatalogs]' summary
   * shape. Catalogs are ordered by their best match.
   */
  private suspend fun searchComponents(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String {
    val query =
      args[QUERY_ARGUMENT]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: throw McpRequestException("`$QUERY_ARGUMENT` is required")
    val catalogFilter = args.catalogFilter()
    val listed =
      when (val response = execute(ListCatalogsRequestV1, actor)) {
        is UiBuilderServiceResponse.Catalogs -> response
        else -> return envelope(callId, response)
      }
    val systemIds = listed.catalogs.map { it.benchmark.catalogSystemId }
    if (catalogFilter != null && catalogFilter !in systemIds) {
      throw McpRequestException(
        "no catalog `$catalogFilter` on this server; it serves " +
          systemIds.sorted().joinToString(", ") { "`$it`" },
      )
    }
    return SUMMARY_JSON.encodeToString(
      CatalogSummaryReplyV1.serializer(),
      CatalogSummaryReplyV1(
        callId = callId,
        catalogs =
          listed.catalogs
            .filter { catalogFilter == null || it.benchmark.catalogSystemId == catalogFilter }
            .mapNotNull { catalog ->
              val systemId = catalog.benchmark.catalogSystemId
              val ranked =
                catalog.components.mapNotNull { component ->
                  UiBuilderComponentSearch.rank(query, component.searchCandidate())?.let {
                    it to component
                  }
                }
              if (ranked.isEmpty()) null
              else
                ranked.minOf { it.first } to
                  CatalogSummaryV1(
                    systemId = systemId,
                    platform = catalog.statusSemantics[PLATFORM_KEY]?.jsonPrimitive?.contentOrNull,
                    catalogPin = listed.pins[systemId],
                    components = ranked.sortedBy { it.first }.map { summarize(it.second) },
                  )
            }
            .sortedBy { it.first }
            .map { it.second },
      ),
    )
  }

  /**
   * The catalog [SEARCH_COMPONENTS] is narrowed to. `catalog` is the documented name;
   * `catalogSystemId`, what the catalog itself calls the id, is taken as the same thing rather than
   * ignored, which silently searched every catalog. Naming two different catalogs is refused.
   */
  private fun JsonObject.catalogFilter(): String? {
    val documented = text(CATALOG_ARGUMENT)
    val alias = text(CATALOG_SYSTEM_ID_ARGUMENT)
    if (documented != null && alias != null && documented != alias) {
      throw McpRequestException(
        "`$CATALOG_ARGUMENT` and `$CATALOG_SYSTEM_ID_ARGUMENT` name different catalogs; pass one",
      )
    }
    return documented ?: alias
  }

  private fun ComponentCapabilityV1.searchCandidate(): UiBuilderComponentSearch.Candidate =
    UiBuilderComponentSearch.Candidate(
      id = componentId,
      displayName = displayName,
      symbol = code?.symbol,
      role = role,
      traits = traits,
    )

  /** One component as a few short strings, which keeps the whole summary at about 12 KB. */
  private fun summarize(component: ComponentCapabilityV1): ComponentSummaryV1 =
    ComponentSummaryV1(
      id = component.componentId,
      role = component.role,
      traits = component.traits,
      slots = component.slots.map(::summarize),
      properties = component.properties.map(::summarize),
    )

  /** Slot name, cardinality `min..max` in square brackets, then `:` and accepted roles/traits. */
  private fun summarize(slot: SlotCapabilityV1): String {
    val accepted = (slot.acceptedRoles + slot.acceptedTraits).joinToString("|")
    val cardinality = "${slot.cardinality.min}..${slot.cardinality.max ?: "*"}"
    return "${slot.name}[$cardinality]" + if (accepted.isEmpty()) "" else ":$accepted"
  }

  /**
   * `name:type`, `!` when required, then `=` and allowed values `|`-separated, or a count past
   * [SUMMARY_ALLOWED_VALUES].
   */
  private fun summarize(property: PropertyCapabilityV1): String {
    val type =
      when (val jsonType = property.jsonType) {
        is JsonArray -> jsonType.joinToString("|") { it.jsonPrimitive.content }
        else -> jsonType.jsonPrimitive.content
      }
    // `allowedValues` may hold non-primitives; render them as JSON rather than throwing.
    val allowed =
      if (property.allowedValues.size > SUMMARY_ALLOWED_VALUES)
        "<${property.allowedValues.size} values; ask for full>"
      else
        property.allowedValues.joinToString("|") { value ->
          (value as? JsonPrimitive)?.content ?: value.toString()
        }
    return "${property.name}:$type" +
      (if (property.required) "!" else "") +
      (if (allowed.isEmpty()) "" else "=$allowed")
  }

  /**
   * Rename or delete a design. No released request type exists, so the reply is this surface's own
   * shape, but refusals use the released error envelope. Deleting sweeps overlays and discussion
   * like the admin page; sweep failures are logged, not reported, since the design is already gone.
   */
  private suspend fun manageDesign(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String {
    val request =
      when (tool) {
        LIST_TRASH -> UiBuilderServiceRequest.ListTrash
        RENAME_DESIGN ->
          UiBuilderServiceRequest.RenameDesign(
            args.requiredText("designId"),
            args.requiredText("title"),
          )
        RESTORE_DESIGN -> UiBuilderServiceRequest.RestoreDesign(args.requiredText("designId"))
        else -> UiBuilderServiceRequest.DeleteDesign(args.requiredText("designId"))
      }
    val response =
      try {
        service.execute(UiBuilderServiceCall(actor, request))
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (failure: Exception) {
        uiBuilderServiceFailure(failure)
      }
    return when (response) {
      is UiBuilderServiceResponse.DesignRenamed ->
        UI_BUILDER_JSON.encodeToString(
          DesignRenamedV1.serializer(),
          DesignRenamedV1(callId = callId, design = response.design),
        )
      // The design is in the trash, so its overlay, discussion and links stay with it until the
      // purge ([ServeUiBuilderTrashPurger]) sweeps them; a restore brings them all back.
      is UiBuilderServiceResponse.DesignDeleted ->
        UI_BUILDER_JSON.encodeToString(
          DesignDeletedV1.serializer(),
          DesignDeletedV1(
            callId = callId,
            designId = response.designId,
            restorableUntilEpochMillis = response.restorableUntilEpochMillis,
          ),
        )
      is UiBuilderServiceResponse.DesignRestored ->
        UI_BUILDER_JSON.encodeToString(
          DesignRestoredV1.serializer(),
          DesignRestoredV1(callId = callId, design = response.design),
        )
      is UiBuilderServiceResponse.Trash ->
        UI_BUILDER_JSON.encodeToString(
          TrashV1.serializer(),
          TrashV1(callId = callId, designs = response.designs.map(TrashedDesignV1::of)),
        )
      else -> envelope(callId, response)
    }
  }

  /**
   * The two complete-document writes, which deliberately aren't v1 design mutations. Typed at the
   * service seam with released outcome envelopes; revisions, idempotency, authorization and
   * validation stay with the runtime.
   */
  private suspend fun authoritativeDocumentMutation(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
    clientInteraction: ServeCatalogMcp.ClientInteraction,
  ): String {
    val designId = args.requiredText("designId")
    args.requiredText("operationId")
    val baseRevision = args.requiredNumber("baseRevision")
    if ((args[DRY_RUN_ARGUMENT] as? JsonPrimitive)?.booleanOrNull == true) {
      val decision = homeDecision(tool, designId, baseRevision, args)
      val answer =
        elicitDecision(clientInteraction, decision, offersNewDesign = tool != MOVE_DESIGN_HOME)
          ?: return decision.toString()
      return when (answer.choice) {
        // The dry run's writable choices are exactly the real call with the same arguments,
        // operation id and actor.
        "move",
        "save-back" -> documentMutation(tool, designId, baseRevision, args, actor, callId)
        "create-new" ->
          createNewInstead(args, answer.newDesignId, actor, callId) ?: decision.toString()
        // `discard`, `keep` and `cancel`: the person said no, and there is nothing to write.
        else -> answered(decision, answer.choice)
      }
    }
    return documentMutation(tool, designId, baseRevision, args, actor, callId)
  }

  private suspend fun documentMutation(
    tool: String,
    designId: String,
    baseRevision: Long,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String {
    val operationId = args.requiredText("operationId")
    val request =
      when (tool) {
        MOVE_DESIGN_HOME ->
          UiBuilderServiceRequest.MoveDesignHome(
            designId = designId,
            sourceHome = args.requiredNullableHome("sourceHome"),
            targetHome = args.requiredHome("targetHome"),
            baseRevision = baseRevision,
            operationId = operationId,
          )
        else ->
          UiBuilderServiceRequest.ReplaceDesignDocument(
            designId = designId,
            document = args.requiredDocument(),
            baseRevision = baseRevision,
            operationId = operationId,
          )
      }
    return envelope(callId, service.execute(UiBuilderServiceCall(actor, request)))
  }

  /**
   * [COPY_DESIGN_INTO]: one design's content saved over another's, keeping the target's identity
   * ([copiedDesignDocument]). Reads the source as [actor] — a design they cannot open is "no design
   * this actor can read", never its contents — and writes the target through the same
   * [UiBuilderServiceRequest.ReplaceDesignDocument] that [REPLACE_DESIGN_DOCUMENT] sends, so the
   * service's write check, `baseRevision`, quotas, validation and idempotent `operationId` all
   * apply unchanged, and the old revision is retained for a restore. A dry run checks the same
   * access and returns the diff the copy would make, writing nothing.
   */
  private suspend fun copyDesignInto(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String {
    val sourceId = args.requiredText("sourceDesignId")
    val sourceRevision = args.number("sourceRevision")
    val targetId = args.requiredText("targetDesignId")
    val baseRevision = args.requiredNumber("baseRevision")
    val operationId = args.requiredText("operationId")
    val keepTargetState =
      (args["keepTargetStateVariables"] as? JsonPrimitive)?.booleanOrNull ?: true
    val dryRun = (args[DRY_RUN_ARGUMENT] as? JsonPrimitive)?.booleanOrNull == true
    if (sourceId == targetId && sourceRevision == null) {
      throw McpRequestException(
        "`sourceDesignId` and `targetDesignId` are the same design; pass `sourceRevision` to copy " +
          "an older revision over it (or use ${ServeUiBuilderHistoryTools.RESTORE_REVISION})",
      )
    }
    suspend fun documentOf(designId: String, revision: Long?, role: String): DesignDocumentV1 =
      when (
        val response =
          execute(GetSnapshotRequestV1(designId = designId, revision = revision), actor)
      ) {
        is UiBuilderServiceResponse.Snapshot -> response.snapshot.state.document
        else ->
          throw McpRequestException(
            "no $role design `$designId`" +
              (revision?.let { " at revision $it" } ?: "") +
              " this actor can read. Nothing was copied.",
          )
      }
    val source = documentOf(sourceId, sourceRevision, "source")
    val target = documentOf(targetId, null, "target")
    if (service.designActions(actor, targetId)?.contains(DesignAccessActionV1.WRITE) != true) {
      throw McpRequestException(
        "design `$targetId` does not grant this actor write access. Nothing was copied.",
      )
    }
    if (source.catalogPin.systemId != target.catalogPin.systemId) {
      throw McpRequestException(
        "`$sourceId` is built on catalog `${source.catalogPin.systemId}` and `$targetId` on " +
          "`${target.catalogPin.systemId}`; a copy keeps the target's catalog, so its nodes would " +
          "name components it does not have. Nothing was copied.",
      )
    }
    val copied = copiedDesignDocument(source, target, keepTargetState)
    val copiedFrom = buildJsonObject {
      put("designId", sourceId)
      put("revision", source.revision)
      put("keepTargetStateVariables", keepTargetState)
    }
    if (dryRun) {
      val diff = UiBuilderDocumentDiff.diff(target, copied)
      val stale = baseRevision != target.revision
      return buildJsonObject {
        put("dryRun", true)
        put("written", false)
        put("targetDesignId", targetId)
        put("currentRevision", target.revision)
        put("stale", stale)
        put("copiedFrom", copiedFrom)
        put("diff", UI_BUILDER_JSON.encodeToJsonElement(DesignDiffV1.serializer(), diff))
        put(
          "summary",
          "Dry run: copying $sourceId@r${source.revision} into $targetId would save a new " +
            "revision over r${target.revision}, keeping $targetId's id, title, home and " +
            "catalog. " +
            (if (stale)
              "baseRevision $baseRevision is stale (current is r${target.revision}); quote " +
                "${target.revision}. "
            else "") +
            diff.summary,
        )
      }
        .toString()
    }
    val response =
      service.execute(
        UiBuilderServiceCall(
          actor,
          UiBuilderServiceRequest.ReplaceDesignDocument(
            designId = targetId,
            document = copied,
            baseRevision = baseRevision,
            operationId = operationId,
          ),
        ),
      )
    val reply = UI_BUILDER_JSON.parseToJsonElement(envelope(callId, response)).jsonObject
    return JsonObject(reply + ("copiedFrom" to copiedFrom)).toString()
  }

  /**
   * The R3 decision behind a home move or save-back / re-import, as text. Clients with form
   * elicitation get [elicitDecision] instead; everyone else (and any decline, cancel or timeout)
   * gets this: same validation, nothing written, options for the agent to put to the person.
   */
  private fun homeDecision(
    tool: String,
    designId: String,
    baseRevision: Long,
    args: JsonObject,
  ): JsonObject {
    fun option(id: String, label: String) =
      JsonObject(mapOf("id" to JsonPrimitive(id), "label" to JsonPrimitive(label)))
    val fields = linkedMapOf<String, JsonElement>()
    fields["schema"] = JsonPrimitive(DECISION_SCHEMA)
    fields["designId"] = JsonPrimitive(designId)
    fields["baseRevision"] = JsonPrimitive(baseRevision)
    if (tool == MOVE_DESIGN_HOME) {
      args.requiredNullableHome("sourceHome")
      args.requiredHome("targetHome")
      fields["decision"] = JsonPrimitive("move-design-home")
      fields["sourceHome"] = args["sourceHome"] ?: JsonNull
      fields["targetHome"] = args.getValue("targetHome")
      fields["question"] =
        JsonPrimitive("Move the canonical home of design `$designId` to the target home?")
      fields["options"] =
        JsonArray(
          listOf(
            option("move", "Move the home; the old record stays as a copy pointing to it"),
            option("cancel", "Keep the current home"),
          ),
        )
    } else {
      val document = args.requiredDocument()
      fields["decision"] = JsonPrimitive("save-back-or-reimport")
      fields["home"] = (args["document"] as? JsonObject)?.get("home") ?: JsonNull
      fields["title"] = JsonPrimitive(document.title)
      fields["question"] =
        JsonPrimitive(
          "This document's home is design `$designId` on this server. What should happen to it?",
        )
      fields["options"] =
        JsonArray(
          listOf(
            option("save-back", "Save back onto the original (replaces revision $baseRevision)"),
            option("create-new", "Create a new design instead, with a new id"),
            option("discard", "Discard the copy; the original stays as it is"),
            option("keep", "Keep the copy for now and change nothing"),
          ),
        )
    }
    fields["elicitation"] =
      JsonPrimitive(
        "No form: this endpoint is stateless. Ask the person to pick one option in chat. " +
          "Repeat the call without dryRun only for `move` or `save-back`.",
      )
    return JsonObject(fields)
  }

  /**
   * The R3 decision for importing a document already homed here (#1114), with the same
   * `compose-preview-decision/v1` choices as [homeDecision]. A refusal (`isError`, nothing written)
   * carrying options; [reason] is kept verbatim for older clients.
   */
  private fun importOntoHomeDecision(
    designId: String,
    revision: Long,
    incoming: DesignDocumentV1,
    args: JsonObject,
    reason: String,
  ): JsonObject {
    fun option(id: String, label: String) =
      JsonObject(mapOf("id" to JsonPrimitive(id), "label" to JsonPrimitive(label)))
    return JsonObject(
      linkedMapOf(
        "schema" to JsonPrimitive(DECISION_SCHEMA),
        "decision" to JsonPrimitive("import-onto-existing-home"),
        "designId" to JsonPrimitive(designId),
        "baseRevision" to JsonPrimitive(revision),
        "home" to ((args["document"] as? JsonObject)?.get("home") ?: JsonNull),
        "title" to JsonPrimitive(incoming.title),
        "reason" to JsonPrimitive(reason),
        "question" to
          JsonPrimitive(
            "This document's home is design `$designId` on this server, which already exists. " +
              "What should happen to it?",
          ),
        "options" to
          JsonArray(
            listOf(
              option(
                "apply-operations",
                "Apply the changes as operations to the original (revision $revision)",
              ),
              option("create-new", "Create a new design instead, with a new id"),
              option("cancel", "Cancel; the original stays as it is"),
            ),
          ),
        "elicitation" to
          JsonPrimitive(
            "No form: this endpoint is stateless. Ask the person to pick one option in chat. " +
              "For `apply-operations`, read the original with $GET_DESIGN and send the " +
              "differences through $APPLY at baseRevision $revision. For `create-new`, repeat " +
              "$CREATE_DESIGN with a new designId and the document's `home` removed. For " +
              "`cancel`, call nothing.",
          ),
      ),
    )
  }

  /** What [createDesign] resolved to: a create to execute, or a finished answer to return. */
  private sealed interface CreatePlan {
    data class Create(val request: UiBuilderRequestV1) : CreatePlan

    data class Answered(val text: String) : CreatePlan
  }

  /** The person's pick from a decision form, already checked against the offered options. */
  private data class DecisionAnswer(val choice: String, val newDesignId: String?)

  /**
   * Put [decision]'s options to the person as an `elicitation/create` form when the client supports
   * it; otherwise, or on decline, cancel, timeout or an invalid answer, null (write nothing, return
   * the text decision).
   *
   * The form has a closed `choice` enum and, where offered, an optional `newDesignId` used only
   * through the normal create path. The answer selects an action but never widens it, and runs as
   * the originally authenticated actor.
   */
  private suspend fun elicitDecision(
    interaction: ServeCatalogMcp.ClientInteraction,
    decision: JsonObject,
    offersNewDesign: Boolean,
  ): DecisionAnswer? {
    if (!interaction.formElicitationSupported) return null
    val options = (decision["options"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    val ids = options.mapNotNull { it["id"]?.jsonPrimitive?.contentOrNull }
    val labels = options.map { it["label"]?.jsonPrimitive?.contentOrNull.orEmpty() }
    val question = decision["question"]?.jsonPrimitive?.contentOrNull ?: return null
    if (ids.isEmpty() || ids.size != labels.size) return null
    val properties = linkedMapOf<String, JsonElement>()
    properties[DECISION_CHOICE_FIELD] =
      JsonObject(
        mapOf(
          "type" to JsonPrimitive("string"),
          "title" to JsonPrimitive("Choice"),
          "description" to JsonPrimitive(question),
          "enum" to JsonArray(ids.map(::JsonPrimitive)),
          "enumNames" to JsonArray(labels.map(::JsonPrimitive)),
        ),
      )
    if (offersNewDesign && "create-new" in ids) {
      properties[DECISION_NEW_DESIGN_ID_FIELD] =
        JsonObject(
          mapOf(
            "type" to JsonPrimitive("string"),
            "title" to JsonPrimitive("New design id"),
            "description" to JsonPrimitive("Only for create-new: the id the new design gets."),
            "minLength" to JsonPrimitive(1),
            "maxLength" to JsonPrimitive(MAX_ELICITED_DESIGN_ID),
          ),
        )
    }
    val schema =
      JsonObject(
        mapOf(
          "type" to JsonPrimitive("object"),
          "properties" to JsonObject(properties),
          "required" to JsonArray(listOf(JsonPrimitive(DECISION_CHOICE_FIELD))),
        ),
      )
    val result =
      interaction.elicitForm(question, schema, DECISION_ELICITATION_TIMEOUT_MILLIS) ?: return null
    if (result.action != ServeCatalogMcp.FormElicitationAction.ACCEPT) return null
    val content = result.content ?: return null
    val choice =
      (content[DECISION_CHOICE_FIELD] as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.content
        ?.takeIf { it in ids } ?: return null
    val newDesignId =
      (content[DECISION_NEW_DESIGN_ID_FIELD] as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.content
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it.length <= MAX_ELICITED_DESIGN_ID }
    return DecisionAnswer(choice, newDesignId)
  }

  /** A decision answered with a non-writing option: the decision plus the choice. Not an error. */
  private fun answered(decision: JsonObject, choice: String): String {
    val next =
      if (choice == "apply-operations")
        "The person chose this in a form. Nothing was written: read the original with " +
          "$GET_DESIGN and send the differences through $APPLY at baseRevision " +
          "${decision["baseRevision"]}."
      else "The person chose this in a form. Nothing was written; call nothing."
    return JsonObject(
        decision - "elicitation" +
          mapOf(
            "chosen" to JsonPrimitive(choice),
            "written" to JsonPrimitive(false),
            "elicitation" to JsonPrimitive(next),
          ),
      )
      .toString()
  }

  /**
   * `create-new` from a decision: the supplied document as a new design under the typed id, `home`
   * removed. Goes through [createDesign] so every create check applies (an existing id is refused),
   * and never stacks a second form. Null without an id.
   */
  private suspend fun createNewInstead(
    args: JsonObject,
    newDesignId: String?,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String? {
    newDesignId ?: return null
    val document = args["document"] as? JsonObject ?: return null
    val createArgs =
      JsonObject(
        buildMap {
          put("designId", JsonPrimitive(newDesignId))
          put("document", JsonObject(document - "home"))
          args["title"]?.let { put("title", it) }
          args["visibility"]?.let { put("visibility", it) }
          args[INCLUDE_CATALOG_ARGUMENT]?.let { put(INCLUDE_CATALOG_ARGUMENT, it) }
        },
      )
    val plan =
      createDesign(createArgs, actor, ServeCatalogMcp.ClientInteraction.Unsupported)
        as? CreatePlan.Create ?: return null
    return envelope(
      callId,
      withDesignCreationVisibility(
        try {
          UiBuilderDefaultVisibility.parseRequested(createArgs.text("visibility"))
        } catch (e: IllegalArgumentException) {
          throw McpRequestException(e.message.orEmpty())
        },
      ) {
        execute(plan.request, actor)
      },
      includeCatalog = createArgs.includeCatalog(),
    )
  }

  /**
   * Grant or revoke one actor's access. The access revision is read here rather than demanded: the
   * stale-list guard suits a long-lived editor, not an agent. The read runs under the same actor's
   * authority, so nothing is skipped.
   */
  private suspend fun share(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): UpdateDesignAccessRequestV1 {
    val designId = args.requiredText("designId")
    val actorId = args.requiredText("actorId")
    val current =
      execute(GetDesignAccessRequestV1(designId), actor) as? UiBuilderServiceResponse.DesignAccess
        ?: throw McpRequestException(
          "no design `$designId` whose sharing this actor may manage; only its owner can, and " +
            "$DESIGN_ACCESS says who that is",
        )
    val mutation =
      if (args[REVOKE_ARGUMENT]?.jsonPrimitive?.booleanOrNull == true) {
        RevokeActorAccessMutationV1(actorId)
      } else {
        val role = args.accessRole()
        GrantActorAccessMutationV1(actorId, role, role.defaultActions())
      }
    return UpdateDesignAccessRequestV1(
      designId = designId,
      baseAccessRevision = current.access.accessRevision,
      mutations = listOf(mutation),
    )
  }

  /**
   * A design compiled and rendered by real Compose on the host. Not an [McpResponseEnvelopeV1]: the
   * contract defines no request for it. The design is read through the service as this actor, so
   * its access control decides whether there is anything to render.
   */
  private suspend fun renderNative(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val designId = args.requiredText("designId")
    // Read through the service first, keeping missing and private designs indistinguishable and
    // establishing the access check withCommentNotice relies on.
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = args.number("revision")), actor)
        as? UiBuilderServiceResponse.Snapshot
        ?: throw McpRequestException("no design `$designId` this actor can read")
    val lane =
      nativePreview
        ?: return UI_BUILDER_JSON.encodeToString(
          NativePreviewRefusalV1.serializer(),
          NativePreviewRefusalV1(
            code = NATIVE_RENDER_UNAVAILABLE,
            reasons =
              listOf(
                "this host has no native render lane; configure a UI-builder native catalog " +
                  "and compiler to render this design with Compose",
              ),
          ),
        )
    val document = snapshot.snapshot.state.document
    return when (val outcome = lane.render(document)) {
      is UiBuilderNativePreviewOutcome.Refused ->
        UI_BUILDER_JSON.encodeToString(
          NativePreviewRefusalV1.serializer(),
          NativePreviewRefusalV1(code = outcome.code, reasons = outcome.reasons),
        )
      is UiBuilderNativePreviewOutcome.Rendered ->
        UI_BUILDER_JSON.encodeToString(
          NativePreviewResultV1.serializer(),
          NativePreviewResultV1(
            designId = designId,
            revision = document.revision,
            previewId = outcome.response.previewId,
            previewToken = outcome.response.previewToken,
            previewUrl = outcome.response.previewUrl,
            imageBase64 = outcome.response.image,
            taggedNodeIds = outcome.taggedNodeIds,
            nodeBounds =
              outcome.nodeBounds.mapValues { (_, box) ->
                NativePreviewNodeBoundsV1(
                  x = box.x,
                  y = box.y,
                  width = box.width,
                  height = box.height,
                )
              },
            compileError = outcome.failure,
            warnings = outcome.warnings,
          ),
        )
    }
  }

  /**
   * The editor canvas as a person sees it (selection, reference, comment pins, optional layout
   * bounds) plus the same facts as JSON (#1114). See [ServeUiBuilderView]. Read as this actor
   * first; the frame is one of the design's existing renders.
   *
   * With no `renderer`, a selection to outline picks the native frame where one can be had: the PNG
   * export reports no node boxes, so a view drawn from it can never outline anything, and answering
   * `selection` with an unmarked picture is the bug an agent reported. Where the native frame
   * cannot be had — no lane, no export grant, or a render that failed — the export frame is drawn
   * and [UiBuilderViewV1.notes] says why the outline is missing.
   */
  private suspend fun view(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    mayExport: () -> Boolean = { false },
  ): String {
    if (args.asksForMotion()) return motionView(args, actor)
    val designId = args.requiredText("designId")
    val include = args.viewIncludes()
    val selection = args.stringList(SELECTION_ARGUMENT)
    val viewport = args.viewport()
    val notes = mutableListOf<String>()
    val asked = args.text(RENDERER_ARGUMENT)
    val renderer =
      asked
        ?: defaultViewRenderer(
          outline = ServeUiBuilderView.INCLUDE_SELECTION in include && selection.isNotEmpty(),
          mayExport = mayExport,
          notes = notes,
        )
    if (
      renderer != ServeUiBuilderView.RENDERER_EXPORT &&
        renderer != ServeUiBuilderView.RENDERER_NATIVE
    ) {
      throw McpRequestException(
        "`$RENDERER_ARGUMENT` must be `${ServeUiBuilderView.RENDERER_EXPORT}` or " +
          "`${ServeUiBuilderView.RENDERER_NATIVE}`",
      )
    }
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = args.number("revision")), actor)
        as? UiBuilderServiceResponse.Snapshot
        ?: throw McpRequestException("no design `$designId` this actor can read")
    val document = snapshot.snapshot.state.document
    val frame =
      if (renderer != ServeUiBuilderView.RENDERER_NATIVE) {
        exportViewFrame(designId, document.revision, actor)
      } else if (asked != null) {
        nativeViewFrame(designId, document)
      } else {
        // Chosen here rather than asked for, so a native render that fails falls back to the frame
        // the caller would have had before, with the reason, instead of failing the view.
        try {
          nativeViewFrame(designId, document)
        } catch (failed: McpRequestException) {
          notes +=
            "the native render, which reports the node boxes a selection is outlined with, " +
              "failed (${failed.message}); this is the PNG export, which reports none"
          exportViewFrame(designId, document.revision, actor)
        }
      }
    val board =
      if (ServeUiBuilderView.INCLUDE_COMMENTS !in include) null
      else if (comments == null) {
        notes += "this host keeps no design discussions, so there are no comment pins"
        null
      } else {
        val board = comments.readOrEmpty(designId)
        service.publicReaderView(actor, designId)?.board(board) ?: board
      }
    val reference =
      if (ServeUiBuilderView.INCLUDE_REFERENCE !in include) null
      else runCatching { references?.read(designId) }.getOrNull()
    val view =
      try {
        ServeUiBuilderView.compose(
          designId = designId,
          document = document,
          frame = frame,
          include = include,
          selection = selection,
          reference = reference,
          board = board,
          viewport = viewport,
          notes = notes,
        )
      } catch (refused: ServeUiBuilderView.Refused) {
        throw McpRequestException(refused.message ?: "the view could not be drawn")
      }
    return UI_BUILDER_JSON.encodeToString(UiBuilderViewV1.serializer(), view)
  }

  /**
   * Whether [VIEW] is asked for motion frames: any timing argument, or `ambient: true`. An explicit
   * `ambient: false` is the default and keeps the ordinary view; `format` alone is refused, since
   * it only shapes motion frames.
   */
  private fun JsonObject.asksForMotion(): Boolean {
    val timed =
      listOf(FRAMES_ARGUMENT, DURATION_MS_ARGUMENT, TIMES_ARGUMENT).any {
        this[it] != null && this[it] !is JsonNull
      }
    val ambient = (this[AMBIENT_ARGUMENT] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
    if (timed || ambient == true) return true
    if (this[FORMAT_ARGUMENT] != null && this[FORMAT_ARGUMENT] !is JsonNull) {
      throw McpRequestException(
        "`$FORMAT_ARGUMENT` shapes motion frames; pass it with `$FRAMES_ARGUMENT`, " +
          "`$DURATION_MS_ARGUMENT`, `$TIMES_ARGUMENT` or `$AMBIENT_ARGUMENT: true`",
      )
    }
    val stray = this[AMBIENT_ARGUMENT]
    if (stray != null && stray !is JsonNull && ambient == null) {
      throw McpRequestException("`$AMBIENT_ARGUMENT` must be a boolean")
    }
    return false
  }

  /**
   * [VIEW] over time ([UiBuilderMotionView]): a `wff-watchface` design's frames at several
   * instants, or in ambient, drawn by the editor's PNG export on scratch copies.
   *
   * The frames go through [UiBuilderDraftValidator.exportPngs], a throwaway service over the host's
   * own exporter, so no revision moves and the host service's lock is held only for the snapshot
   * read. The builder renderer only: the native runtime would compile once per frame.
   */
  private suspend fun motionView(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val designId = args.requiredText("designId")
    args.text(RENDERER_ARGUMENT)?.let {
      if (it != ServeUiBuilderView.RENDERER_EXPORT) {
        throw McpRequestException(
          "motion frames are drawn by the `${ServeUiBuilderView.RENDERER_EXPORT}` renderer only; " +
            "drop `$RENDERER_ARGUMENT` or pass `${ServeUiBuilderView.RENDERER_EXPORT}`",
        )
      }
    }
    val format = args.text(FORMAT_ARGUMENT) ?: UiBuilderMotionView.FORMAT_FILMSTRIP
    if (format !in UiBuilderMotionView.FORMATS) {
      throw McpRequestException(
        "`$FORMAT_ARGUMENT` must be ${UiBuilderMotionView.FORMATS.joinToString(" or ") { "`$it`" }}",
      )
    }
    val ambient =
      when (val value = args[AMBIENT_ARGUMENT]) {
        null,
        is JsonNull -> false
        else ->
          (value as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
            ?: throw McpRequestException("`$AMBIENT_ARGUMENT` must be a boolean")
      }
    val times =
      when (val value = args[TIMES_ARGUMENT]) {
        null,
        is JsonNull -> null
        is JsonArray ->
          value.map {
            (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.longOrNull
              ?: throw McpRequestException(
                "`$TIMES_ARGUMENT` must be an array of epoch milliseconds",
              )
          }
        else ->
          throw McpRequestException("`$TIMES_ARGUMENT` must be an array of epoch milliseconds")
      }
    fun integer(name: String): Long? =
      when (val value = args[name]) {
        null,
        is JsonNull -> null
        else ->
          (value as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
            ?: throw McpRequestException("`$name` must be an integer")
      }
    val shots =
      try {
        UiBuilderMotionView.plan(
          frames = integer(FRAMES_ARGUMENT),
          durationMs = integer(DURATION_MS_ARGUMENT),
          times = times,
          ambient = ambient,
          // Whole seconds, so `[SECOND_MILLISECOND]` starts the window at 0.
          startMillis = motionClock() / 1000 * 1000,
        )
      } catch (refused: UiBuilderMotionView.Refused) {
        throw McpRequestException(refused.message.orEmpty())
      }
    val viewport = args.viewport()
    val snapshot =
      when (
        val response =
          execute(
            GetSnapshotRequestV1(designId = designId, revision = args.number("revision")),
            actor,
          )
      ) {
        is UiBuilderServiceResponse.Snapshot -> response.snapshot
        is UiBuilderServiceResponse.Error -> throw McpRequestException(response.error.message)
        else -> throw McpRequestException("no design `$designId` this actor can read")
      }
    if (!WatchFaceBundleExportExecutor.isWatchFace(snapshot.catalog)) {
      throw McpRequestException(
        "`$FRAMES_ARGUMENT`, `$DURATION_MS_ARGUMENT`, `$TIMES_ARGUMENT` and `$AMBIENT_ARGUMENT` " +
          "draw a `wff-watchface` design over time; `$designId` is not one, so view it without them",
      )
    }
    val lane =
      validator
        ?: throw McpRequestException(
          "this host cannot render a design at another time without saving it; view it without " +
            "`$FRAMES_ARGUMENT`",
        )
    val document = snapshot.state.document
    val admitted =
      when (val decision = motionLimiter?.tryAcquire(actor.actorId)) {
        null -> null
        is ServeRateLimiter.Decision.Admitted -> decision
        is ServeRateLimiter.Decision.Throttled ->
          throw McpRequestException(
            "$MOTION_RATE_LIMITED: ${decision.reason}; motion views are $MOTION_VIEWS_PER_MINUTE " +
              "a minute per account, so retry after ${decision.retryAfterSeconds}s. " +
              "`watchFaceCost` on each edit is the cheap per-edit signal",
          )
      }
    val startedAt = System.nanoTime()
    try {
      val pictures =
        lane.exportPngs(actor, shots.map { UiBuilderMotionView.documentFor(document, it) })
          ?: throw McpRequestException(
            "this host cannot render a design at another time without saving it",
          )
      val frames = shots.mapIndexed { index, shot ->
        val picture = pictures.getOrNull(index)
        val png =
          picture?.png
            ?: run {
              val problem = picture?.problem ?: "the export produced no image"
              // The renderer's own admission refusals are an overload to retry, not a failure.
              if (MOTION_OVERLOAD_PROBLEMS.any { it in problem }) {
                throw ExportOverloadedException(problem)
              }
              throw McpRequestException(
                "frame ${index + 1} of `$designId` could not be rendered: $problem",
              )
            }
        UiBuilderMotionView.Frame(shot, png)
      }
      val composed =
        try {
          withContext(Dispatchers.Default) { UiBuilderMotionView.compose(frames, format, viewport) }
        } catch (refused: UiBuilderMotionView.Refused) {
          throw McpRequestException(refused.message.orEmpty())
        }
      val hashes = frames.map { UiBuilderDesignMatrix.sha256(it.png) }
      val start = shots.first().epochMillis
      val pinned = document.environment.fixedTime
      val variants = UiBuilderMotionView.ambientVariantCount(document)
      val notes = buildList {
        add(
          "overlays (selection, reference, comments, bounds) are not drawn on motion frames; " +
            "view without `$FRAMES_ARGUMENT` for them",
        )
        if (pinned != null) {
          add(
            "the design pins `environment.fixedTime` to $pinned, so every frame shows that " +
              "instant; reset it to see the face move",
          )
        }
        if (shots.any { it.ambient }) {
          add(
            if (variants == 0)
              "ambient frames apply the design's `wff/variant mode=AMBIENT` overrides, and it " +
                "declares none, so they draw the interactive mode"
            else
              "ambient frames apply the design's $variants `wff/variant mode=AMBIENT` " +
                "override(s) to their parents, as the watch does",
          )
        }
        if (hashes.distinct().size == 1 && shots.map { it.epochMillis }.distinct().size > 1) {
          add("every frame is the same picture: nothing in this design moves over these instants")
        }
      }
      val environment = document.environment
      val view =
        UiBuilderViewV1(
          designId = designId,
          revision = document.revision,
          renderer = ServeUiBuilderView.RENDERER_EXPORT,
          include = emptyList(),
          selection = emptyList(),
          image =
            UiBuilderViewImageV1(
              widthPx = composed.width,
              heightPx = composed.height,
              scale = composed.cellWidth.toDouble() / composed.renderWidth,
              sha256 = UiBuilderDesignMatrix.sha256(composed.png),
            ),
          frame =
            UiBuilderViewFrameV1(
              widthDp = environment.widthDp,
              heightDp = environment.heightDp,
              density = environment.density,
              renderWidthPx = composed.renderWidth,
              renderHeightPx = composed.renderHeight,
            ),
          boundsUnavailable =
            "the ${ServeUiBuilderView.RENDERER_EXPORT} renderer reports no layout bounds",
          notes = notes,
          motion =
            UiBuilderViewMotionV1(
              format = format,
              frames =
                shots.mapIndexed { index, shot ->
                  val placed = composed.placed[index]
                  UiBuilderViewMotionFrameV1(
                    index = index,
                    epochMillis = shot.epochMillis,
                    offsetMs = shot.epochMillis - start,
                    label = UiBuilderMotionView.label(shot, start),
                    ambient = shot.ambient,
                    x = placed.x,
                    y = placed.y,
                    width = placed.width,
                    height = placed.height,
                    sha256 = hashes[index],
                    changed = index == 0 || hashes[index] != hashes[index - 1],
                  )
                },
              distinctFrames = hashes.distinct().size,
              pinnedFixedTime = pinned,
              ambientVariants = if (shots.any { it.ambient }) variants else 0,
              cellWidthPx = composed.cellWidth,
              cellHeightPx = composed.cellHeight,
            ),
          imageBase64 = UiBuilderDesignMatrix.base64(composed.png),
        )
      return UI_BUILDER_JSON.encodeToString(UiBuilderViewV1.serializer(), view)
    } finally {
      admitted?.release()
      val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000
      if (elapsedMillis >= SLOW_MOTION_VIEW_MILLIS) {
        onLog(
          "serve: slow $VIEW motion: ${shots.size} frames of `$designId` took ${elapsedMillis}ms " +
            "(outside the UI Builder service lock)",
        )
      }
    }
  }

  /**
   * The frame [VIEW] draws when no `renderer` is named: native exactly when a selection is to be
   * outlined and this host and caller can render one, else the PNG export. Why an outline cannot be
   * drawn is added to [notes], since the picture alone cannot say it.
   */
  private fun defaultViewRenderer(
    outline: Boolean,
    mayExport: () -> Boolean,
    notes: MutableList<String>,
  ): String {
    if (!outline) return ServeUiBuilderView.RENDERER_EXPORT
    val why =
      when {
        nativePreview == null ->
          "this host has no native render lane, and the PNG export reports no node boxes, so " +
            "the selection cannot be outlined"
        !mayExport() ->
          "outlining the selection needs the native render, which needs the ui-builder-export " +
            "capability this grant lacks; the PNG export reports no node boxes"
        else -> return ServeUiBuilderView.RENDERER_NATIVE
      }
    notes += why
    return ServeUiBuilderView.RENDERER_EXPORT
  }

  /** The render [COMPARE_REFERENCE] measures: as asked, else native exactly when layers are. */
  private fun JsonObject.referenceRenderer(): String =
    text(RENDERER_ARGUMENT)
      ?: if (this[NODE_IDS_ARGUMENT].let { it is JsonArray && it.isNotEmpty() }) {
        ServeUiBuilderView.RENDERER_NATIVE
      } else ServeUiBuilderView.RENDERER_EXPORT

  /**
   * The design as this actor may see it, and whether they may change it: a viewer may measure, only
   * an editor attaches.
   */
  private suspend fun referenceDesign(
    designId: String,
    revision: Long?,
    actor: AuthenticatedUiBuilderActor,
    write: Boolean,
  ): DesignDocumentV1 {
    val actions =
      service.designActions(actor, designId)
        ?: throw McpRequestException("no design `$designId` this actor can read")
    if (write && !actions.contains(DesignAccessActionV1.WRITE)) {
      throw McpRequestException("design `$designId` does not grant this actor write access")
    }
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = revision), actor)
        as? UiBuilderServiceResponse.Snapshot
        ?: throw McpRequestException("no design `$designId` this actor can read")
    return snapshot.snapshot.state.document
  }

  /** [SET_REFERENCE]: attach, replace or clear a design's reference picture. */
  private suspend fun setReference(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val store = references ?: throw McpRequestException("this host keeps no reference overlays")
    val designId = args.requiredText("designId")
    val document = referenceDesign(designId, revision = null, actor, write = true)
    if (args["clear"]?.jsonPrimitive?.booleanOrNull == true) {
      store.delete(designId)
      return UI_BUILDER_JSON.encodeToString(
        UiBuilderReferenceAttachedV1.serializer(),
        UiBuilderReferenceAttachedV1(designId = designId, attached = false),
      )
    }
    val encoded =
      args.text(REFERENCE_BYTES_ARGUMENT)
        ?: throw McpRequestException(
          "pass the picture in `$REFERENCE_BYTES_ARGUMENT`, or `clear: true` to remove it",
        )
    val bytes =
      runCatching { java.util.Base64.getDecoder().decode(encoded.trim()) }.getOrNull()
        ?: throw McpRequestException("`$REFERENCE_BYTES_ARGUMENT` is not valid base64")
    val density =
      args["density"]?.jsonPrimitive?.doubleOrNull?.also {
        if (!it.isFinite() || it <= 0.0 || it > 8.0) {
          throw McpRequestException("`density` must be a number above 0 and at most 8")
        }
      }
    val (image, refusal) =
      ServeUiBuilderReferenceTools.attachedImage(
        bytes = bytes,
        name = args.text("name") ?: "Reference",
        density = density,
        sourceUrl = args.text("sourceUrl"),
      )
    if (image == null) throw McpRequestException(refusal ?: "the picture could not be read")
    val current = store.read(designId)
    // A new picture is a new picture: its nudge and scale start again, as an import in the editor
    // does, while the way the operator is comparing and what they drew are kept.
    val settings =
      StoredReferenceSettings(
        mode = current?.settings?.mode ?: "overlay",
        visible = true,
        alwaysShowBoxes = current?.settings?.alwaysShowBoxes ?: false,
      )
    val stored =
      when (
        val result =
          store.replace(
            designId,
            ReferenceUploadRequest(
              image = image,
              settings = settings,
              pieces = current?.pieces.orEmpty(),
              marks = current?.marks.orEmpty(),
            ),
          )
      ) {
        is ReferenceWriteResult.Refused -> throw McpRequestException(result.reason)
        is ReferenceWriteResult.Stored -> result.reference
      }
    val attached = stored.image ?: image
    val facts = ServeUiBuilderReferenceTools.facts(document, attached)
    val fit = facts.recommendedFit ?: ReferenceFit.Contain
    return UI_BUILDER_JSON.encodeToString(
      UiBuilderReferenceAttachedV1.serializer(),
      UiBuilderReferenceAttachedV1(
        designId = designId,
        attached = true,
        reference =
          UiBuilderReferenceImageSummaryV1(
            name = attached.name,
            mediaType = attached.mediaType,
            widthPx = attached.widthPx,
            heightPx = attached.heightPx,
            sourceUrl = attached.sourceUrl,
          ),
        facts = ServeUiBuilderReferenceTools.factsWire(facts, fit),
        notes =
          buildList {
            if (fit != ReferenceFit.Contain) {
              add(
                "this picture is measured under the `${fit.wireValue}` fit; the stored overlay " +
                  "does not record a fit yet, so the editor shows it contained until somebody " +
                  "picks ${fit.label} in the panel",
              )
            }
            if (attached.mediaType == "image/svg+xml") {
              add("an SVG is shown in the editor but cannot be measured by $COMPARE_REFERENCE here")
            }
          },
      ),
    )
  }

  /** [COMPARE_REFERENCE]: measure a design against its reference. */
  private suspend fun compareReference(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val store = references ?: throw McpRequestException("this host keeps no reference overlays")
    val designId = args.requiredText("designId")
    val document = referenceDesign(designId, args.number("revision"), actor, write = false)
    val reference =
      store.read(designId)?.takeIf { it.image != null }
        ?: throw McpRequestException(
          "design `$designId` has no reference picture; attach one with $SET_REFERENCE",
        )
    val fit =
      args.text(FIT_ARGUMENT)?.let { wire ->
        ReferenceFit.entries.firstOrNull { it.wireValue == wire }
          ?: throw McpRequestException("`$FIT_ARGUMENT` must be contain, width or actual")
      }
    val renderer = args.referenceRenderer()
    if (
      renderer != ServeUiBuilderView.RENDERER_EXPORT &&
        renderer != ServeUiBuilderView.RENDERER_NATIVE
    ) {
      throw McpRequestException(
        "`$RENDERER_ARGUMENT` must be `${ServeUiBuilderView.RENDERER_EXPORT}` or " +
          "`${ServeUiBuilderView.RENDERER_NATIVE}`",
      )
    }
    val frame =
      if (renderer == ServeUiBuilderView.RENDERER_NATIVE) nativeViewFrame(designId, document)
      else exportViewFrame(designId, document.revision, actor)
    val comparison =
      try {
        ServeUiBuilderReferenceTools.compare(
          designId = designId,
          document = document,
          frame = frame,
          reference = reference,
          fit = fit,
          differences = args["differences"]?.jsonPrimitive?.booleanOrNull ?: true,
          nodeIds = args.stringList(NODE_IDS_ARGUMENT),
        )
      } catch (refused: ServeUiBuilderView.Refused) {
        throw McpRequestException(refused.message ?: "the reference could not be measured")
      }
    return UI_BUILDER_JSON.encodeToString(UiBuilderReferenceComparisonV1.serializer(), comparison)
  }

  /** The editor renderer's PNG of [revision], exactly as `ui_builder_export` hands it over. */
  private suspend fun exportViewFrame(
    designId: String,
    revision: Long,
    actor: AuthenticatedUiBuilderActor,
  ): ServeUiBuilderView.Frame {
    val response =
      execute(
        ExportDesignRequestV1(
          designId = designId,
          revision = revision,
          format = ExportFormatV1.PNG,
        ),
        actor,
      )
    val artifact =
      when (response) {
        is UiBuilderServiceResponse.Export -> response.artifact
        is UiBuilderServiceResponse.Error -> throw McpRequestException(response.error.message)
        else -> throw McpRequestException("the PNG export of `$designId` answered no artifact")
      }
    val errors = artifact.diagnostics.filter { it.severity == DiagnosticSeverityV1.ERROR }
    val bytes =
      runCatching { java.util.Base64.getDecoder().decode(artifact.content) }.getOrNull()
        ?: ByteArray(0)
    if (errors.isNotEmpty() || bytes.isEmpty()) {
      throw McpRequestException(
        "`$designId` has no PNG to view: " +
          (errors
            .joinToString("; ") { "${it.code}: ${it.message}" }
            .ifEmpty { "the export produced no image" }),
      )
    }
    return ServeUiBuilderView.Frame(bytes, ServeUiBuilderView.RENDERER_EXPORT, bounds = null)
  }

  /** The native lane's frame and the boxes it reported, in that frame's pixels. */
  private fun nativeViewFrame(
    designId: String,
    document: DesignDocumentV1,
  ): ServeUiBuilderView.Frame {
    val lane =
      nativePreview
        ?: throw McpRequestException(
          "$NATIVE_RENDER_UNAVAILABLE: this host has no native render lane; view with " +
            "`$RENDERER_ARGUMENT: \"${ServeUiBuilderView.RENDERER_EXPORT}\"` instead",
        )
    return when (val outcome = lane.render(document)) {
      is UiBuilderNativePreviewOutcome.Refused ->
        throw McpRequestException("${outcome.code}: ${outcome.reasons.joinToString("; ")}")
      is UiBuilderNativePreviewOutcome.Rendered -> {
        val encoded =
          outcome.response.image?.removePrefix("data:image/png;base64,")?.takeIf { it.isNotBlank() }
            ?: throw McpRequestException(
              "the native render of `$designId` produced no frame: " +
                (outcome.failure ?: "no reason given"),
            )
        val bytes =
          runCatching { java.util.Base64.getDecoder().decode(encoded) }.getOrNull()
            ?: throw McpRequestException("the native render of `$designId` is not base64")
        ServeUiBuilderView.Frame(
          bytes,
          ServeUiBuilderView.RENDERER_NATIVE,
          bounds =
            outcome.nodeBounds.mapValues { (_, box) ->
              ServeUiBuilderView.Box(box.x, box.y, box.width, box.height)
            },
        )
      }
    }
  }

  private fun JsonObject.viewIncludes(): Set<String> {
    if (this[INCLUDE_ARGUMENT] == null || this[INCLUDE_ARGUMENT] is JsonNull) {
      return ServeUiBuilderView.DEFAULT_INCLUDES
    }
    val requested = stringList(INCLUDE_ARGUMENT).toSet()
    val unknown = requested - ServeUiBuilderView.INCLUDES.toSet()
    if (unknown.isNotEmpty()) {
      throw McpRequestException(
        "`$INCLUDE_ARGUMENT` names ${unknown.sorted().joinToString(", ")}; this server draws " +
          ServeUiBuilderView.INCLUDES.joinToString(", "),
      )
    }
    return requested
  }

  private fun JsonObject.stringList(name: String): List<String> {
    val value = this[name] ?: return emptyList()
    if (value is JsonNull) return emptyList()
    return (value as? JsonArray)?.map {
      (it as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
        ?: throw McpRequestException("`$name` must be an array of strings")
    } ?: throw McpRequestException("`$name` must be an array of strings")
  }

  private fun JsonObject.viewport(): Pair<Int, Int>? {
    val value = this[VIEWPORT_ARGUMENT] ?: return null
    if (value is JsonNull) return null
    val box =
      value as? JsonObject ?: throw McpRequestException("`$VIEWPORT_ARGUMENT` must be an object")
    fun edge(name: String): Int =
      box[name]
        ?.jsonPrimitive
        ?.longOrNull
        ?.takeIf { it in 1..ServeUiBuilderView.MAX_VIEWPORT_PX }
        ?.toInt()
        ?: throw McpRequestException(
          "`$VIEWPORT_ARGUMENT.$name` must be an integer from 1 to " +
            "${ServeUiBuilderView.MAX_VIEWPORT_PX}",
        )
    return Pair(edge("width"), edge("height"))
  }

  /**
   * Wait for a design to change instead of polling.
   *
   * A tool rather than an MCP notification: this surface advertises no resource subscriptions (`GET
   * /mcp` answers 405), and a blocking call matches `poll_access` and [AWAIT_COMMENTS]. Built on
   * the same [UiBuilderServicePort.subscribe] as the browser's `/updates` socket, replying with the
   * identical [DesignUpdateEnvelopeV1]. Cursor rule is the service's: an `afterSequence` inside the
   * retained window gets the later operations; null, too old or ahead gets a snapshot.
   */
  private suspend fun awaitDesign(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val designId = args.requiredText("designId")
    val afterSequence =
      args.number("afterSequence")
        ?: throw McpRequestException(
          "`afterSequence` is required: it is the `lastSequence` you last saw",
        )
    if (afterSequence < 0) throw McpRequestException("`afterSequence` must not be negative")
    val waitSeconds =
      (args.number("waitSeconds") ?: DEFAULT_DESIGN_WAIT_SECONDS).coerceIn(
        0,
        MAX_DESIGN_WAIT_SECONDS,
      )

    val waiter = CompletableDeferred<UiBuilderServiceUpdate>()
    val subscription =
      try {
        service.subscribe(
          UiBuilderSubscriptionCall(
            actor = actor,
            designId = designId,
            afterSequence = afterSequence,
          ),
        ) { update ->
          // Presence isn't part of the document; waking an agent for a cursor move gives it nothing
          // to act on.
          if (update.movesTheDocument(afterSequence)) waiter.complete(update)
        }
      } catch (rejected: UiBuilderSubscriptionRejectedException) {
        // The service's own refusal, verbatim: no such design, no read access, or too many
        // subscribers. Inventing a sentence here would describe a decision made elsewhere.
        throw McpRequestException(rejected.error.message)
      }
    val update =
      try {
        // The catch-up update arrives before `subscribe` returns, so check completion first:
        // `withTimeout(0)` throws without running its body, which would misreport a `waitSeconds:
        // 0` poll.
        if (waiter.isCompleted) waiter.await()
        else
          try {
            withTimeout(waitSeconds * 1000) { waiter.await() }
          } catch (_: TimeoutCancellationException) {
            return UI_BUILDER_JSON.encodeToString(
              DesignWaitTimeoutV1.serializer(),
              DesignWaitTimeoutV1(designId = designId, afterSequence = afterSequence),
            )
          }
      } finally {
        subscription.close()
      }
    val envelope =
      UI_BUILDER_JSON.encodeToJsonElement(
        DesignUpdateEnvelopeV1.serializer(),
        UiBuilderProtocolMapper.toProtocolUpdate(
          designId,
          service.publicReaderView(actor, designId)?.update(update) ?: update,
        ),
      )
    // A resync answers with a whole snapshot, catalog included; the same argument as on
    // [GET_DESIGN] keeps it to the document.
    return (if (args.includeCatalog()) envelope else envelope.withoutCatalog()).toString()
  }

  /**
   * Read a design's discussion, join it, close a thread, or wait for the next reply. Not an
   * [McpResponseEnvelopeV1] (no released request type). The design is read as this actor first, the
   * same check the HTTP comment routes make.
   */
  private suspend fun commentTool(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val store = comments ?: throw McpRequestException("this host keeps no design discussions")
    val designId = args.requiredText("designId")
    if (
      execute(GetSnapshotRequestV1(designId = designId, revision = null), actor)
        !is UiBuilderServiceResponse.Snapshot
    ) {
      throw McpRequestException("no design `$designId` this actor can read")
    }
    val board =
      when (tool) {
        LIST_COMMENTS -> store.readOrEmpty(designId)
        AWAIT_COMMENTS -> {
          val after = args.number("afterSequence") ?: 0
          val wait =
            (args.number("waitSeconds") ?: DEFAULT_COMMENT_WAIT_SECONDS).coerceIn(
              0,
              MAX_COMMENT_WAIT_SECONDS,
            )
          // Null is a timeout rather than a failure: the caller asked whether anything was said
          // and the answer is "not yet", which it acts on by asking again with the same cursor.
          store.awaitBoardAfter(designId, after, wait * 1000)
            ?: return UI_BUILDER_JSON.encodeToString(
              CommentWaitTimeoutV1.serializer(),
              CommentWaitTimeoutV1(designId = designId, afterSequence = after),
            )
        }
        POST_COMMENT ->
          store
            .post(
              designId,
              actor.actorId,
              CommentPostRequest(
                threadId = args.text("threadId"),
                anchor =
                  StoredCommentAnchor(
                      markId = args.text("markId"),
                      nodeId = args.text("nodeId"),
                      x = args.decimal("x"),
                      y = args.decimal("y"),
                    )
                    .takeIf { !it.isEmpty },
                body = args.requiredText("body"),
                displayName = args.text("displayName") ?: actor.actorId,
              ),
              // Set by the server: everything here arrived over MCP, so the author is an agent and
              // may never post as a person.
              authorKind = StoredComment.AUTHOR_KIND_AGENT,
            )
            .orThrow()
        RESOLVE_COMMENT_THREAD ->
          store
            .resolve(
              designId,
              actor.actorId,
              args.requiredText("threadId"),
              args["resolved"]?.jsonPrimitive?.booleanOrNull ?: true,
            )
            .orThrow()
        // An omitted `threadId` acknowledges the whole board, which is what an agent that has just
        // read the discussion means and what stops catching up costing a call per thread.
        ACKNOWLEDGE_COMMENT ->
          store.acknowledge(designId, actor.actorId, args.text("threadId")).orThrow()
        REACT_TO_COMMENT ->
          store
            .react(
              designId,
              actor.actorId,
              args.requiredText("commentId"),
              args.requiredText("reaction"),
              args["on"]?.jsonPrimitive?.booleanOrNull ?: true,
            )
            .orThrow()
        else -> throw McpRequestException("unknown UI-builder comment tool '$tool'")
      }
    val shaped = service.publicReaderView(actor, designId)?.board(board) ?: board
    return UI_BUILDER_JSON.encodeToString(StoredCommentBoard.serializer(), shaped)
  }

  /**
   * Read or replace what a design is for. Authorised twice like the routes: tool capability, then a
   * read through the service as this actor; [SET_LINKS] also needs the design's WRITE action.
   * Replaces the whole record so clearing a link is expressible.
   */
  private suspend fun linksTool(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val store = links ?: throw McpRequestException("this host does not record what designs are for")
    val designId = args.requiredText("designId")
    val actions =
      service.designActions(actor, designId)
        ?: throw McpRequestException("no design `$designId` this actor can read")
    // Setting links is authoring, so it needs the design's own WRITE action, not just a wide grant.
    if (tool == SET_LINKS && !actions.contains(DesignAccessActionV1.WRITE)) {
      throw McpRequestException("design `$designId` does not grant this actor write access")
    }
    val stored =
      when (tool) {
        GET_LINKS ->
          return withBranches(
            branches,
            actor,
            designId,
            withAncestry(
              service,
              actor,
              store.ancestry,
              designId,
              UI_BUILDER_JSON.encodeToString(
                StoredLinks.serializer(),
                store.read(designId) ?: StoredLinks(designId = designId),
              ),
            ),
          )
        SET_LINKS ->
          when (val result = store.replace(designId, args.linksArgument())) {
            is LinksWriteResult.Refused -> throw McpRequestException(result.reason)
            is LinksWriteResult.Failed -> throw McpRequestException(result.reason)
            is LinksWriteResult.Stored -> result.links
          }
        else -> throw McpRequestException("unknown UI-builder links tool '$tool'")
      }
    val record = UI_BUILDER_JSON.encodeToJsonElement(StoredLinks.serializer(), stored).jsonObject
    // The chat platform the thread lives on, read off its permalink; see [ServeChatThreadLinks].
    return JsonObject(record + ServeChatThreadLinks.describe(stored.thread)).toString()
  }

  /**
   * Publish a `wff-watchface` design to watches, or take it off them ([WatchFacePush]). Only the
   * design's owner may; the reply is the publication with its version and APK status.
   */
  private suspend fun publishWatchFace(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    mayPublish: () -> Boolean,
  ): String {
    val push = watchFacePush ?: throw McpRequestException("this host does not publish watch faces")
    // Publishing reaches watches, every watch for a public design: a grant needs its approver's
    // explicit `ui-builder-publish`, which write and destructive never imply.
    if (!mayPublish()) {
      throw McpRequestException(
        "${WatchFacePush.OWNER_SESSION_REQUIRED}: ${WatchFacePush.OWNER_SESSION_REQUIRED_MESSAGE}",
      )
    }
    val designId = args.requiredText("designId")
    val published =
      (args["published"] as? JsonPrimitive)?.booleanOrNull
        ?: throw McpRequestException("`published` must be true or false")
    val visibility =
      (args["visibility"] as? JsonPrimitive)?.contentOrNull?.also {
        if (it !in WatchFacePush.VISIBILITIES) {
          throw McpRequestException("`visibility` must be `public` or `private`")
        }
      }
    val outcome =
      if (published) push.publish(service, actor, designId, visibility)
      else push.unpublish(service, actor, designId)
    return when (outcome) {
      is WatchFacePush.Outcome.Ok ->
        WATCHFACE_PUSH_JSON.encodeToString(WatchFacePushPublicationV1.serializer(), outcome.status)
      is WatchFacePush.Outcome.Accepted ->
        WATCHFACE_PUSH_JSON.encodeToString(WatchFacePushPublicationV1.serializer(), outcome.status)
      is WatchFacePush.Outcome.Refused ->
        throw McpRequestException("${outcome.code}: ${outcome.reason}")
    }
  }

  /**
   * Put back a design of the caller's that this host could not read
   * ([UiBuilderStoredDesignRepairPort]). Reads the files already on disk again, salvaging a cut or
   * damaged journal unless `salvageJournal` is false; nothing on disk changes unless the result
   * reads. The reply says what came back and how much edit history the damage cost.
   */
  private fun repairDesign(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    mayRepair: () -> Boolean,
  ): String {
    val port = repair ?: throw McpRequestException("this host does not repair designs")
    // Salvage drops edit history for good: a grant needs its approver's explicit
    // `ui-builder-repair`, which write and destructive never imply.
    if (!mayRepair()) throw McpRequestException(REPAIR_GRANT_REQUIRED_MESSAGE)
    val designId = args.requiredText("designId")
    val salvageJournal =
      when (val value = args["salvageJournal"]) {
        null -> true
        else ->
          (value as? JsonPrimitive)?.booleanOrNull
            ?: throw McpRequestException("`salvageJournal` must be true or false")
      }
    val reply =
      when (val outcome = port.repairStoredDesign(actor, designId, salvageJournal)) {
        is UiBuilderStoredDesignRepair.Repaired ->
          RepairedDesignReply(
            designId = outcome.designId,
            revision = outcome.revision,
            droppedJournalBytes = outcome.droppedJournalBytes,
            previousReason = outcome.previousReason,
            unusableReason = outcome.unusableReason,
          )
        is UiBuilderStoredDesignRepair.NotFound ->
          throw McpRequestException(
            "NOT_FOUND: no design `$designId` of yours that this host could not read; a design " +
              "that opens needs no repair",
          )
        is UiBuilderStoredDesignRepair.Forbidden ->
          throw McpRequestException("FORBIDDEN: ${outcome.message}")
        is UiBuilderStoredDesignRepair.Rejected ->
          throw McpRequestException(
            "REPAIR_REJECTED: ${outcome.message}. Nothing was changed; the operator can fetch " +
              "the stored files and restore mended ones through the admin routes",
          )
      }
    return UI_BUILDER_JSON.encodeToString(RepairedDesignReply.serializer(), reply)
  }

  /**
   * Run the packager's validators on a `wff-watchface` design's revision ([validateDesign]) and
   * reply with the report: every check, its findings with what to do about each, and the memory
   * footprint against the active and ambient limits with the resources that dominate it. A failing
   * face is a report with `passed: false`, not an error.
   */
  private suspend fun validateWatchFace(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val dwf = watchFaces ?: throw McpRequestException("this host does not validate watch faces")
    val designId = args.requiredText("designId")
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = args.number("revision")), actor)
        as? UiBuilderServiceResponse.Snapshot
        ?: throw McpRequestException("no design `$designId` this actor can read")
    val document = snapshot.snapshot.state.document
    if (!dwf.isDwfCatalog(document.catalogPin.systemId)) {
      throw McpRequestException(
        "${DwfPreviewSurface.SOURCE_INVALID}: catalog `${document.catalogPin.systemId}` does " +
          "not draw watch faces, so this design has nothing to validate",
      )
    }
    val result =
      when (val validated = dwf.validateDesign(designId, document, actor.actorId)) {
        is DwfDesignValidation.Refused ->
          throw McpRequestException("${validated.code}: ${validated.reasons.joinToString("; ")}")
        is DwfDesignValidation.Ran -> validated.result
      }
    return when (result) {
      is WatchFaceValidation.Result.Ok ->
        UI_BUILDER_JSON.encodeToString(WatchFaceValidationReportV1.serializer(), result.report)
      is WatchFaceValidation.Result.Unavailable ->
        throw McpRequestException("${result.code}: ${result.reason}")
      is WatchFaceValidation.Result.Failed ->
        throw McpRequestException("${result.code}: ${result.reason}")
      is WatchFaceValidation.Result.Busy ->
        throw McpRequestException(
          "${result.code}: ${result.reason}; retryAfterSeconds=${result.retryAfterSeconds}",
        )
      is WatchFaceValidation.Result.RateLimited ->
        throw McpRequestException(
          "${result.code}: ${result.reason}; retryAfterSeconds=${result.retryAfterSeconds}",
        )
    }
  }

  /**
   * The five links from the arguments; an omitted one is unset. A call naming no link but other
   * fields is refused rather than read as a clear, so a typo can't wipe the record.
   */
  private fun JsonObject.linksArgument(): StoredLinks {
    val links =
      StoredLinks(
        issue = text("issue"),
        reference = text("reference"),
        pr = text("pr"),
        thread = text("thread"),
        previous = text("previous"),
      )
    if (links.isEmpty && keys.any { it !in LINKS_CALL_KEYS }) {
      throw McpRequestException(
        "this call names no link this host knows; pass only `designId` to clear the record",
      )
    }
    return links
  }

  /**
   * A watch-face edit's reply plus [WATCH_FACE_COST_KEY]: what the face now costs, from the
   * packager's SDK-free estimate ([WatchFaceCostEstimator]), so an agent keeps within the active
   * and ambient budgets as it builds rather than finding out at publish. Only on
   * [WATCH_FACE_COST_TOOLS], only for a design this actor can read whose catalog draws watch faces,
   * and computed after the edit has returned, never inside it. No packager JVM runs. A reply that
   * is not a JSON object, a design that exports no face, or an estimate that fails passes through
   * unchanged.
   */
  private suspend fun withWatchFaceCost(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    reply: String,
  ): String {
    val dwf = watchFaces ?: return reply
    if (tool !in WATCH_FACE_COST_TOOLS) return reply
    val designId = noticeDesignId(tool, args) ?: return reply
    val parsed =
      try {
        UI_BUILDER_JSON.parseToJsonElement(reply) as? JsonObject ?: return reply
      } catch (_: SerializationException) {
        return reply
      }
    val document =
      try {
        (execute(GetSnapshotRequestV1(designId = designId), actor)
            as? UiBuilderServiceResponse.Snapshot)
          ?.snapshot
          ?.state
          ?.document
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        null
      } ?: return reply
    if (!dwf.isDwfCatalog(document.catalogPin.systemId)) return reply
    val summary =
      withContext(Dispatchers.Default) { watchFaceCost.summary(dwf, document) } ?: return reply
    return JsonObject(
        parsed +
          (WATCH_FACE_COST_KEY to
            UI_BUILDER_JSON.encodeToJsonElement(WatchFaceCostSummaryV1.serializer(), summary)),
      )
      .toString()
  }

  /**
   * [GET_DESIGN]'s reply with the design's recorded `home` repeated at the top, beside `links`.
   *
   * The home is already in the document, but four levels down (`response.snapshot.state.document`)
   * in a reply that is mostly nodes, and the collaboration contract tells an agent to "read its
   * `home`" before anything else: an agent that looked at the top of the reply reported that the
   * server recorded none (yschimke/skills#156). Absent, as in the document, when none is recorded:
   * a design made before homes existed, or on a host with no public origin to stamp.
   */
  private fun withHome(tool: String, reply: String): String {
    if (tool != GET_DESIGN) return reply
    val parsed =
      try {
        UI_BUILDER_JSON.parseToJsonElement(reply) as? JsonObject ?: return reply
      } catch (_: SerializationException) {
        return reply
      }
    if (!parsed.isSnapshotReply()) return reply
    val home =
      (((parsed[RESPONSE_KEY] as? JsonObject)?.get("snapshot") as? JsonObject)?.get("state")
          as? JsonObject)
        ?.let { it["document"] as? JsonObject }
        ?.get(HOME_KEY)
        ?.takeIf { it !is JsonNull } ?: return reply
    return JsonObject(parsed + (HOME_KEY to home)).toString()
  }

  /**
   * [GET_DESIGN]'s reply plus the design's links, spliced in because an agent mid-task won't ask
   * what a screen is for. Only on a successful snapshot with a record; non-JSON replies pass
   * through untouched.
   *
   * The snapshot check is the access check: a refused read comes back as an ordinary envelope
   * carrying an error, and splicing onto it would leak a private design's links to anyone guessing
   * its id.
   */
  private fun withLinks(tool: String, args: JsonObject, reply: String): String {
    val store = links ?: return reply
    if (tool != GET_DESIGN) return reply
    val designId = args.text("designId") ?: return reply
    val parsed =
      try {
        UI_BUILDER_JSON.parseToJsonElement(reply) as? JsonObject ?: return reply
      } catch (_: SerializationException) {
        return reply
      }
    // The access check: only a snapshot means the service opened the design as this actor.
    if (!parsed.isSnapshotReply()) return reply
    val stored =
      try {
        store.read(designId)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        // A record this host cannot read must never cost the agent the answer it asked for.
        null
      } ?: return reply
    return JsonObject(
        parsed +
          (LINKS_KEY to UI_BUILDER_JSON.encodeToJsonElement(StoredLinks.serializer(), stored)),
      )
      .toString()
  }

  /**
   * Whether this envelope carries a snapshot, read from the discriminator rather than decoded,
   * since [envelope] may have dropped the catalog.
   */
  private fun JsonObject.isSnapshotReply(): Boolean =
    (this[RESPONSE_KEY] as? JsonObject)?.get(RESPONSE_TYPE_KEY)?.jsonPrimitive?.contentOrNull ==
      SNAPSHOT_RESPONSE_TYPE

  /**
   * The reply plus the pending-discussion count and what this actor hasn't been told
   * ([CommentNoticeV1]), so an agent can't miss a designer's comment while it keeps working. Costs
   * one board read per reply on [COMMENT_NOTICE_TOOLS] and nothing without discussions. A
   * successful [GET_DESIGN] always gets the exact [UNACKNOWLEDGED_COMMENTS_KEY] count; other
   * replies are re-parsed only when there is a notice. Non-JSON replies pass through.
   */
  private suspend fun withCommentNotice(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    reply: String,
  ): String {
    val store = comments ?: return reply
    if (tool !in COMMENT_NOTICE_TOOLS) return reply
    val designId = noticeDesignId(tool, args) ?: return reply
    // The notice is about a design this actor can read, whatever the tool answered. Most of these
    // tools answer a design they cannot read with an error envelope rather than an exception, so
    // without this check a guessed id would come back carrying the design's newest threads, their
    // authors and excerpts.
    val actions =
      try {
        service.designActions(actor, designId)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        null
      }
    if (actions == null || DesignAccessActionV1.READ !in actions) return reply
    // The count rides only on a successful snapshot; on an error envelope it would leak that a
    // guessed private design has activity.
    val parsedSnapshot =
      if (tool != GET_DESIGN) null
      else
        try {
          (UI_BUILDER_JSON.parseToJsonElement(reply) as? JsonObject)?.takeIf {
            it.isSnapshotReply()
          } ?: return reply
        } catch (_: SerializationException) {
          return reply
        }
    // Read access was checked above; the producing call may have failed.
    val notice =
      try {
        val board = store.readOrEmpty(designId)
        // A reader who reaches a public design only through its public grant sees other people
        // under pseudonyms here too, exactly as the board itself is shaped for them.
        (service.publicReaderView(actor, designId)?.board(board) ?: board).noticeFor(actor.actorId)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        // A discussion this host cannot read must never cost the agent the answer it asked for or
        // be misreported as an authoritative zero.
        return reply
      }
    if (notice == null && tool != GET_DESIGN) return reply
    val parsed =
      parsedSnapshot
        ?: try {
          UI_BUILDER_JSON.parseToJsonElement(reply) as? JsonObject ?: return reply
        } catch (_: SerializationException) {
          return reply
        }
    return JsonObject(
        buildMap {
          putAll(parsed)
          if (tool == GET_DESIGN) {
            put(UNACKNOWLEDGED_COMMENTS_KEY, JsonPrimitive(notice?.unacknowledged ?: 0))
          }
          if (notice != null) {
            put(
              COMMENTS_NOTICE_KEY,
              UI_BUILDER_JSON.encodeToJsonElement(CommentNoticeV1.serializer(), notice),
            )
          }
        },
      )
      .toString()
  }

  private fun CommentWriteResult.orThrow(): StoredCommentBoard =
    when (this) {
      is CommentWriteResult.Stored -> board
      is CommentWriteResult.Refused -> throw McpRequestException(reason)
    }

  /**
   * A new design, from a caller-written document or copied from an existing one. No starter
   * template: a `catalogPin` must match the live catalog, so copying gives an agent a pin that is
   * real by construction.
   */
  private suspend fun createDesign(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    clientInteraction: ServeCatalogMcp.ClientInteraction,
  ): CreatePlan {
    val designId = args.requiredText("designId")
    val explicit = args["document"] as? JsonObject
    val source = args.text("fromDesignId")
    if ((explicit == null) == (source == null)) {
      throw McpRequestException("pass exactly one of `document` or `fromDesignId`")
    }
    val document =
      if (explicit != null) {
        try {
          UI_BUILDER_JSON.decodeFromJsonElement(DesignDocumentV1.serializer(), explicit)
        } catch (e: SerializationException) {
          throw McpRequestException("`document` is not a DesignDocumentV1: ${e.message}")
        }
      } else {
        val snapshot =
          execute(GetSnapshotRequestV1(designId = source!!, revision = null), actor)
            as? UiBuilderServiceResponse.Snapshot
            ?: throw McpRequestException("`fromDesignId` names no design this actor can read")
        snapshot.snapshot.state.document
      }
    val incoming =
      document.copy(
        id = designId,
        revision = 0,
        title = args.text("title") ?: document.title,
        // `fromDesignId` explicitly creates a new copy. It does not move the source's canonical
        // home; an explicit supplied document, by contrast, must not be adopted silently.
        home = if (source != null) null else document.home,
      )
    when (val existing = execute(OpenDesignRequestV1(designId), actor)) {
      is UiBuilderServiceResponse.Snapshot -> {
        val outcome = existingDesignOutcome(designId, incoming, serverOrigin())
        if (outcome is ServeUiBuilderCreate.Outcome.Refused) {
          val decision =
            importOntoHomeDecision(
              designId,
              existing.snapshot.state.document.revision,
              incoming,
              args,
              outcome.reason,
            )
          // Declined, cancelled, timed out or not negotiated: the refusal exactly as before.
          val answer =
            elicitDecision(clientInteraction, decision, offersNewDesign = true)
              ?: throw McpRequestException(decision.toString())
          return when (answer.choice) {
            "create-new" -> {
              val newDesignId =
                answer.newDesignId?.takeIf { it != designId }
                  ?: throw McpRequestException(decision.toString())
              val document =
                args["document"] as? JsonObject ?: throw McpRequestException(decision.toString())
              createDesign(
                JsonObject(
                  args +
                    mapOf("designId" to JsonPrimitive(newDesignId)) +
                    mapOf("document" to JsonObject(document - "home")),
                ),
                actor,
                ServeCatalogMcp.ClientInteraction.Unsupported,
              )
            }
            // `apply-operations` needs operations this server cannot derive from two documents on
            // the person's behalf, and `cancel` needs nothing: neither writes.
            else -> CreatePlan.Answered(answered(decision, answer.choice))
          }
        }
      }
      is UiBuilderServiceResponse.Error ->
        if (existing.error.code != ServiceErrorCodeV1.NOT_FOUND) {
          throw McpRequestException(existing.error.message)
        }
      else -> Unit
    }
    incomingHomeRefusal(incoming, serverOrigin())?.let { throw McpRequestException(it) }
    return CreatePlan.Create(CreateDesignRequestV1(incoming.withServerHome(serverOrigin())))
  }

  /**
   * Put bytes behind an `assetKey` for `asset/image`. Arrives base64 (MCP args are JSON); the
   * service sniffs the format, stores by digest, pins the binding and answers like an `$APPLY`.
   * Idempotent by content.
   */
  private suspend fun putAsset(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): UiBuilderServiceResponse {
    val lane = assets ?: throw McpRequestException("this host keeps no design assets")
    val encoded = args.requiredText(ASSET_BYTES_ARGUMENT)
    val bytes =
      try {
        java.util.Base64.getDecoder().decode(encoded.trim())
      } catch (_: IllegalArgumentException) {
        throw McpRequestException("`$ASSET_BYTES_ARGUMENT` is not base64")
      }
    return try {
      lane.putAsset(
        UiBuilderAssetWrite(
          actor = actor,
          designId = args.requiredText("designId"),
          assetKey = args.requiredText("assetKey"),
          bytes = bytes,
        ),
      )
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      UiBuilderServiceResponse.Error(
        ee.schimke.composeai.uibuilder.service.UiBuilderServiceError(
          ServiceErrorCodeV1.INTERNAL,
          "UI-builder asset store failed",
          retryable = true,
        ),
      )
    }
  }

  private fun apply(args: JsonObject, actor: AuthenticatedUiBuilderActor): UiBuilderRequestV1 {
    val operations =
      (args["operations"] as? JsonArray)
        ?: throw McpRequestException("`operations` must be an array of design mutations")
    val mutations =
      try {
        operations.map { UI_BUILDER_JSON.decodeFromJsonElement(DesignMutationV1.serializer(), it) }
      } catch (e: SerializationException) {
        throw McpRequestException(
          "`operations` holds something that is not a mutation: ${e.message}",
        )
      }
    return ApplyOperationRequestV1(
      DesignCommandV1(
        designId = args.requiredText("designId"),
        operationId = args.requiredText("operationId"),
        // Never read from arguments: the mapper rejects a nested actor that isn't the authenticated
        // one, so it is filled from the grant.
        actorId = actor.actorId,
        clientId = args.text("clientId") ?: MCP_CLIENT_ID,
        baseRevision =
          args.number("baseRevision")
            ?: throw McpRequestException(
              "`baseRevision` is required: it is how a concurrent edit is detected",
            ),
        operations = mutations,
      ),
    )
  }

  /**
   * Check a document, a stored design, or a batch of operations against one, saving nothing.
   * Undecodable shapes are reported as problems, not thrown. Unreadable designs are refused like
   * [GET_DESIGN], so this can't probe for private designs.
   */
  private suspend fun validate(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val lane = validator ?: throw McpRequestException("this host cannot validate designs")
    val explicit = args["document"]
    val designId = args.text("designId")
    val rawOperations = args["operations"]
    if ((explicit == null) == (designId == null)) {
      throw McpRequestException(
        "pass exactly one of `document` (a whole design to check) or `designId` (a stored " +
          "design, optionally with `operations` to check against it)",
      )
    }
    if (explicit != null && rawOperations != null) {
      throw McpRequestException(
        "`operations` are checked against a stored design: pass `designId` with them, or check " +
          "the whole edited `document` instead",
      )
    }
    fun reply(
      problems: List<UiBuilderValidationProblemV1>,
      revision: Long? = null,
    ): String =
      UI_BUILDER_JSON.encodeToString(
        UiBuilderValidationV1.serializer(),
        UiBuilderValidationV1(
          valid = problems.none { it.severity == SEVERITY_ERROR },
          designId = designId,
          revision = revision,
          problems = problems,
        ),
      )
    fun shape(code: String, message: String, operationIndex: Int? = null) =
      UiBuilderValidationProblemV1(
        source = SOURCE_SHAPE,
        code = code,
        message = message,
        operationIndex = operationIndex,
      )

    if (explicit != null) {
      val document =
        try {
          UI_BUILDER_JSON.decodeFromJsonElement(DesignDocumentV1.serializer(), explicit)
        } catch (e: IllegalArgumentException) {
          // SerializationException is an IllegalArgumentException, and so is a `require` in a
          // protocol constructor; both mean the same thing to the caller.
          return reply(
            listOf(shape("invalidDocument", "`document` is not a DesignDocumentV1: ${e.message}")),
          )
        }
      return reply(lane.validate(actor, document, operations = null))
    }

    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId!!, revision = null), actor)
        as? UiBuilderServiceResponse.Snapshot
        ?: throw McpRequestException("no design `$designId` this actor can read")
    val document = snapshot.snapshot.state.document
    val operations =
      when (rawOperations) {
        null -> null
        is JsonArray ->
          rawOperations.mapIndexed { index, element ->
            try {
              UI_BUILDER_JSON.decodeFromJsonElement(DesignMutationV1.serializer(), element)
            } catch (e: IllegalArgumentException) {
              return reply(
                listOf(
                  shape(
                    "invalidMutation",
                    "`operations[$index]` is not a DesignMutationV1: ${e.message}",
                    operationIndex = index,
                  ),
                ),
                document.revision,
              )
            }
          }
        else ->
          return reply(
            listOf(shape("invalidMutation", "`operations` must be an array of design mutations")),
            document.revision,
          )
      }
    // A batch against an older revision is rebased by the reducer, so a revision mismatch is a
    // warning, not an error.
    val baseRevision = args.number("baseRevision")
    val notes =
      if (operations != null && baseRevision != null && baseRevision != document.revision)
        listOf(
          UiBuilderValidationProblemV1(
            severity = SEVERITY_WARNING,
            source = SOURCE_MUTATIONS,
            code = "revisionMismatch",
            message =
              "checked against the current revision ${document.revision}, not baseRevision " +
                "$baseRevision; an apply quoting $baseRevision is also checked for conflicts " +
                "with the edits in between",
          ),
        )
      else emptyList()
    return reply(notes + lane.validate(actor, document, operations), document.revision)
  }

  /**
   * Everything worth knowing before showing a design to a person, in one call (#1255): [VALIDATE]'s
   * checks plus [UiBuilderAccessibilityCheck], on a stored design, past revision, whole document or
   * scratch-applied batch. Leads with a sentence and counts, then findings by node.
   */
  private suspend fun checkDesign(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val checks = args.checksArgument()
    val explicit = args["document"]
    val designId = args.text("designId")
    val rawOperations = args["operations"]
    val revision = args.number("revision")
    val rendered = args[RENDERED_ARGUMENT]?.jsonPrimitive?.booleanOrNull == true
    if ((explicit == null) == (designId == null)) {
      throw McpRequestException(
        "pass exactly one of `document` (a whole design to check) or `designId` (a stored " +
          "design, optionally with `revision`, or with `operations` to check unsaved)",
      )
    }
    if (explicit != null && (rawOperations != null || revision != null)) {
      throw McpRequestException(
        "`operations` and `revision` are about a stored design: pass `designId` with them",
      )
    }
    if (rawOperations != null && revision != null) {
      throw McpRequestException(
        "`operations` are checked against the current revision, as $APPLY lands them; omit " +
          "`revision`, or quote the revision you read as `baseRevision`",
      )
    }
    val findings = mutableListOf<UiBuilderCheckFindingV1>()
    val skipped = mutableListOf<UiBuilderCheckSkippedV1>()
    fun shapeFinding(code: String, message: String, operationIndex: Int? = null) =
      UiBuilderCheckFindingV1(
        severity = SEVERITY_ERROR,
        check = CHECK_SCHEMA,
        code = code,
        message = message,
        operationIndex = operationIndex,
      )

    var document: DesignDocumentV1? = null
    var catalog: ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1? = null
    var checkedRevision: Long? = null
    if (explicit != null) {
      document =
        try {
          UI_BUILDER_JSON.decodeFromJsonElement(DesignDocumentV1.serializer(), explicit)
        } catch (e: IllegalArgumentException) {
          findings +=
            shapeFinding("invalidDocument", "`document` is not a DesignDocumentV1: ${e.message}")
          null
        }
    } else {
      val snapshot =
        when (val response = execute(GetSnapshotRequestV1(designId!!, revision), actor)) {
          is UiBuilderServiceResponse.Snapshot -> response.snapshot
          is UiBuilderServiceResponse.Error -> throw McpRequestException(response.error.message)
          else -> throw McpRequestException("no design `$designId` this actor can read")
        }
      document = snapshot.state.document
      catalog = snapshot.catalog
      checkedRevision = document.revision
    }

    val operations =
      when (rawOperations) {
        null -> null
        is JsonArray ->
          rawOperations.mapIndexedNotNull { index, element ->
            try {
              UI_BUILDER_JSON.decodeFromJsonElement(DesignMutationV1.serializer(), element)
            } catch (e: IllegalArgumentException) {
              findings +=
                shapeFinding(
                  "invalidMutation",
                  "`operations[$index]` is not a DesignMutationV1: ${e.message}",
                  index,
                )
              null
            }
          }
        else -> {
          findings += shapeFinding("invalidMutation", "`operations` must be an array of mutations")
          emptyList()
        }
      }
    // A batch that did not decode cannot be applied, so there is no edited document to look at.
    if (operations != null && findings.isNotEmpty()) document = null
    val baseRevision = args.number("baseRevision")
    if (
      operations != null &&
        baseRevision != null &&
        checkedRevision != null &&
        baseRevision != checkedRevision
    ) {
      findings +=
        UiBuilderCheckFindingV1(
          severity = SEVERITY_WARNING,
          check = CHECK_CATALOG,
          code = "revisionMismatch",
          message =
            "checked against the current revision $checkedRevision, not baseRevision " +
              "$baseRevision; an apply quoting $baseRevision is also checked for conflicts with " +
              "the edits in between",
        )
    }

    val validating = CHECK_SCHEMA in checks || CHECK_CATALOG in checks
    if (document != null && (validating || operations != null)) {
      val lane = validator
      if (lane == null) {
        if (validating) {
          checks
            .filter { it == CHECK_SCHEMA || it == CHECK_CATALOG }
            .forEach { skipped += UiBuilderCheckSkippedV1(it, "this host cannot validate designs") }
        }
        if (operations != null) {
          // The operations cannot be applied without a scratch service, so what they would make is
          // unknown; checking the document as it stands would answer a question nobody asked.
          document = null
          checks
            .filter { it == CHECK_A11Y || it == CHECK_GUIDELINES }
            .forEach {
              skipped +=
                UiBuilderCheckSkippedV1(
                  it,
                  "this host cannot apply operations to a scratch copy; apply them, then check",
                )
            }
        }
      } else {
        val draft = lane.draft(actor, document, operations)
        if (validating) {
          findings +=
            draft.problems
              .map { problem ->
                UiBuilderCheckFindingV1(
                  severity = problem.severity,
                  check = if (problem.source == SOURCE_SHAPE) CHECK_SCHEMA else CHECK_CATALOG,
                  code = problem.code,
                  message = problem.message,
                  nodeId = problem.nodeId,
                  field = problem.field,
                  operationIndex = problem.operationIndex,
                )
              }
              .filter { it.check in checks }
        }
        if (operations != null) document = draft.document
        catalog = draft.catalog ?: catalog
      }
    }

    // One native render serves both touch-target measurement and the guidelines model's picture.
    val attemptOnce = lazy {
      if (rendered && document != null) nativeRenderAttempt(document!!) else null
    }
    val attempt by attemptOnce
    val render by lazy { attempt?.render }
    // Why a rendered check fell back, in its skip reason: the lane's own sentence when it has one.
    fun noRender(fallback: String): String =
      attempt
        ?.let { it.failure?.code ?: it.unavailable }
        ?.let { "no native render ($it), so $fallback" }
        ?: "no native render was available, so $fallback"
    if (CHECK_A11Y in checks && skipped.none { it.check == CHECK_A11Y }) {
      val checked = document
      if (checked == null) {
        skipped +=
          UiBuilderCheckSkippedV1(
            CHECK_A11Y,
            "there is no document to check until the errors above are fixed",
          )
      } else {
        val components =
          (catalog ?: pinnedCatalog(checked, actor))
            ?.components
            ?.associateBy { it.componentId }
            .orEmpty()
        val bounds =
          if (!rendered) null
          else
            render?.let(::renderedBounds).also {
              if (it == null) {
                skipped +=
                  UiBuilderCheckSkippedV1(
                    "$CHECK_A11Y.$RENDERED_ARGUMENT",
                    noRender("touch targets were checked from the sizes the document declares"),
                  )
              }
            }
        findings += UiBuilderAccessibilityCheck.check(checked, components, bounds)
      }
    }

    if (CHECK_HOST_LOGIC in checks) {
      val checked = document
      if (checked == null) {
        skipped +=
          UiBuilderCheckSkippedV1(
            CHECK_HOST_LOGIC,
            "there is no document to check until the errors above are fixed",
          )
      } else {
        findings += ServeUiBuilderHostLogic.findings(checked)
      }
    }

    var guidelinesRecord: DesignGuidelineRecord? = null
    if (CHECK_GUIDELINES in checks && skipped.none { it.check == CHECK_GUIDELINES }) {
      val checked = document
      val lane = guidelines
      val reason =
        when {
          lane == null -> GUIDELINES_NO_MODEL
          !lane.allows(actor) -> GUIDELINES_NOT_ENABLED
          checked == null -> "there is no document to check until the errors above are fixed"
          else -> null
        }
      if (reason != null) {
        skipped += UiBuilderCheckSkippedV1(CHECK_GUIDELINES, reason)
      } else {
        val request =
          guidelineRequest(
            checked!!,
            actor,
            withRenders = rendered,
            withSource = true,
            devicePng = render?.png,
            components = (catalog ?: pinnedCatalog(checked, actor))?.components,
            // A stored design at its stored revision, so its frames are kept and its source is the
            // export route's; a dry run or a loose document is neither.
            storedDesignId = designId.takeIf { explicit == null && rawOperations == null },
            triage = true,
            nodeBounds = render?.let(::renderedBounds),
          )
        if (rendered && request.platform != null && request.pictures.isEmpty()) {
          skipped +=
            UiBuilderCheckSkippedV1(
              "$CHECK_GUIDELINES.$RENDERED_ARGUMENT",
              noRender("only the guidelines judged from the design tree ran"),
            )
        }
        // The code the design exports to, so code-shaped rules are judged on real calls. A
        // design the export gate refuses is still checked, from its tree alone, and says so.
        when (val outcome = lane!!.check(request)) {
          is UiBuilderGuidelineOutcome.Checked -> {
            findings +=
              ServeUiBuilderGuidelines.findings(
                outcome.verdicts,
                outcome.asked,
                checked.nodes.keys,
                outcome.model,
                lane.minConfidence,
                known = outcome.askedRules + guidelineRules(checked),
                served = outcome.served,
              )
            // Only a stored design's current revision is recorded: a dry run or a loose document
            // is not the design anybody else will open.
            if (explicit == null && rawOperations == null && designId != null) {
              guidelinesRecord = recordGuidelineOutcome(designId, checked, outcome, actor)
            }
            if (!outcome.sourceAttached) {
              skipped +=
                UiBuilderCheckSkippedV1(
                  "$CHECK_GUIDELINES.source",
                  "the design did not export to Compose, so the model judged it from the design " +
                    "tree without the generated source",
                )
            }
            if (outcome.unanswered.isNotEmpty()) {
              skipped +=
                UiBuilderCheckSkippedV1(
                  "$CHECK_GUIDELINES.unanswered",
                  "the model returned no verdict for ${outcome.unanswered.size} rule(s), so " +
                    "they are unchecked, not passed: ${outcome.unanswered.joinToString(", ")}",
                )
            }
            if (outcome.visualSkipped > 0 && !rendered) {
              skipped +=
                UiBuilderCheckSkippedV1(
                  "$CHECK_GUIDELINES.visual",
                  "${outcome.visualSkipped} visual guideline(s) need a picture; pass " +
                    "`$RENDERED_ARGUMENT: true` to judge them on native renders",
                )
            }
          }
          is UiBuilderGuidelineOutcome.Skipped ->
            skipped += UiBuilderCheckSkippedV1(CHECK_GUIDELINES, outcome.reason)
          is UiBuilderGuidelineOutcome.Failed -> {
            onLog("[ui-builder] guidelines check failed: ${outcome.reason}")
            skipped += UiBuilderCheckSkippedV1(CHECK_GUIDELINES, outcome.reason)
          }
        }
      }
    }

    // Only when a check drew it: reporting a failure must not start a render nobody asked for.
    if (attemptOnce.isInitialized()) attempt?.failure?.let { findings += it }
    val ordered = findings.sortedBy { SEVERITY_ORDER.indexOf(it.severity) }
    val errors = ordered.count { it.severity == SEVERITY_ERROR }
    val warnings = ordered.count { it.severity == SEVERITY_WARNING }
    val shown = ordered.take(MAX_CHECK_FINDINGS)
    return UI_BUILDER_JSON.encodeToString(
      UiBuilderDesignCheckV1.serializer(),
      UiBuilderDesignCheckV1(
        ok = errors == 0,
        summary = checkSummary(checks, errors, warnings, ordered, skipped),
        designId = designId ?: document?.id,
        revision = checkedRevision,
        dryRun = operations != null,
        checks = checks,
        errors = errors,
        warnings = warnings,
        findings = shown,
        truncated = ordered.size - shown.size,
        skipped = skipped,
        guidelines = guidelinesRecord,
      ),
    )
  }

  /**
   * Runs a stored design's host logic headless (compose-ui-builder's `UI_BUILDER_HOST_LOGIC.md`):
   * `init`, then each of `actions` in order, reporting the private state and every host input after
   * each. Evidence that the logic behaves, without a browser; nothing is saved.
   */
  private suspend fun simulateAction(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val designId = args.text("designId") ?: throw McpRequestException("`designId` is required")
    val actions =
      when (val raw = args["actions"]) {
        null,
        is JsonNull -> emptyList()
        is JsonArray ->
          raw.mapIndexed { index, element ->
            element as? JsonObject
              ?: throw McpRequestException(
                "`actions[$index]` must be an object, `{\"name\": …, \"value\": …}`",
              )
          }
        else -> throw McpRequestException("`actions` must be an array of host actions")
      }
    val snapshot =
      when (
        val response = execute(GetSnapshotRequestV1(designId, args.number("revision")), actor)
      ) {
        is UiBuilderServiceResponse.Snapshot -> response.snapshot
        is UiBuilderServiceResponse.Error -> throw McpRequestException(response.error.message)
        else -> throw McpRequestException("no design `$designId` this actor can read")
      }
    val reply =
      try {
        ServeUiBuilderHostLogic.simulate(designId, snapshot.state.document, actions)
      } catch (e: IllegalArgumentException) {
        throw McpRequestException(e.message ?: "the actions cannot be simulated")
      }
    return UI_BUILDER_JSON.encodeToString(UiBuilderHostLogicSimulationV1.serializer(), reply)
  }

  private fun checkSummary(
    checks: List<String>,
    errors: Int,
    warnings: Int,
    findings: List<UiBuilderCheckFindingV1>,
    skipped: List<UiBuilderCheckSkippedV1>,
  ): String {
    val ran = checks.filter { check -> skipped.none { it.check == check } }
    val skippedNote =
      if (skipped.isEmpty()) ""
      else " Not checked: ${skipped.joinToString("; ") { "${it.check} (${it.reason})" }}."
    if (findings.isEmpty()) {
      return "No problems found (${ran.joinToString(", ").ifEmpty { "nothing ran" }}).$skippedNote"
    }
    val headline = buildList {
      if (errors > 0) add("$errors error${if (errors == 1) "" else "s"}")
      if (warnings > 0) add("$warnings warning${if (warnings == 1) "" else "s"}")
      val infos = findings.size - errors - warnings
      if (infos > 0) add("$infos note${if (infos == 1) "" else "s"}")
    }
      .joinToString(", ")
    val examples =
      findings
        .groupBy { it.code }
        .entries
        .take(3)
        .joinToString("; ") { (code, group) ->
          val nodes = group.mapNotNull { it.nodeId }.distinct()
          code +
            (if (nodes.isEmpty()) "" else " on ${nodes.take(3).joinToString(", ") { "`$it`" }}") +
            (if (nodes.size > 3) " and ${nodes.size - 3} more" else "")
        }
    val verdict = if (errors > 0) "Fix before showing it" else "Shippable, with warnings"
    return "$verdict: $headline — $examples.$skippedNote"
  }

  private fun JsonObject.checksArgument(): List<String> {
    if (this[CHECKS_ARGUMENT] == null || this[CHECKS_ARGUMENT] is JsonNull) return DESIGN_CHECKS
    val asked = stringList(CHECKS_ARGUMENT)
    val unknown = asked.filter { it !in ALL_DESIGN_CHECKS }
    if (unknown.isNotEmpty() || asked.isEmpty()) {
      throw McpRequestException(
        "`$CHECKS_ARGUMENT` takes one or more of ${ALL_DESIGN_CHECKS.joinToString(", ")}" +
          (if (unknown.isEmpty()) "" else "; not ${unknown.joinToString(", ")}"),
      )
    }
    return ALL_DESIGN_CHECKS.filter { it in asked }
  }

  /**
   * The catalog [document] pins, as this host serves it, or null when it serves no such catalog.
   */
  private suspend fun pinnedCatalog(
    document: DesignDocumentV1,
    actor: AuthenticatedUiBuilderActor,
  ): ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1? =
    (execute(ListCatalogsRequestV1, actor) as? UiBuilderServiceResponse.Catalogs)
      ?.catalogs
      ?.firstOrNull { it.benchmark.catalogSystemId == document.catalogPin.systemId }

  /**
   * The Compose source [document] exports to via the same generator as `export`, or null when
   * refused or unsupported. A stored design at a retained revision exports exactly like `GET
   * …/export.compose`; loose or dry-run documents use `ExportDocument`.
   */
  private suspend fun composeSource(
    document: DesignDocumentV1,
    actor: AuthenticatedUiBuilderActor,
    storedDesignId: String? = null,
  ): String? {
    val response =
      try {
        if (storedDesignId != null) {
          execute(
            ExportDesignRequestV1(
              designId = storedDesignId,
              revision = document.revision,
              format = ExportFormatV1.COMPOSE,
            ),
            actor,
          )
        } else {
          service.execute(
            UiBuilderServiceCall(
              actor,
              UiBuilderServiceRequest.ExportDocument(document, ExportFormatV1.COMPOSE),
            ),
          )
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        return null
      }
    val artifact = (response as? UiBuilderServiceResponse.Export)?.artifact ?: return null
    if (artifact.diagnostics.any { it.severity == DiagnosticSeverityV1.ERROR }) return null
    return artifact.text()
  }

  /**
   * The request a guidelines model gets for [document]: platform rules, the design tree, and
   * optionally the [DesignGuidelineFrames.plan] frames and Compose source. Identical across
   * `ui_builder_guidelines_prompt`, the prompt route and [CHECK_DESIGN].
   */
  private suspend fun guidelineRequest(
    document: DesignDocumentV1,
    actor: AuthenticatedUiBuilderActor,
    withRenders: Boolean,
    withSource: Boolean,
    devicePng: ByteArray? = null,
    components: List<ComponentCapabilityV1>? = null,
    /** The stored design [document] is a revision of; null for a loose or dry-run document. */
    storedDesignId: String? = null,
    /**
     * Ask a triage model first which extra evidence (dark or large-font render, accessibility tree)
     * would help, then gather it. Only for checks about to spend the key.
     */
    triage: Boolean = false,
    /** The node boxes of a native render already made, for the accessibility evidence. */
    nodeBounds: UiBuilderAccessibilityCheck.Rendered? = null,
  ): DesignGuidelineRequest {
    val catalogId = document.catalogPin.systemId
    val own = catalogGuidelines?.forCatalog(catalogId)
    val platform = own?.guidelines?.platform ?: DesignGuidelinePrompt.platformOf(catalogId)
    val encoded =
      UI_BUILDER_JSON.encodeToJsonElement(DesignDocumentV1.serializer(), document).jsonObject
    val profile =
      remoteProfileOf(
        document,
        encoded,
        catalogPlatform = {
          (pinnedCatalog(document, actor)?.statusSemantics?.get("platform") as? JsonPrimitive)
            ?.contentOrNull
        },
      )
    fun build(pictures: List<DesignGuidelinePicture>, source: String?): DesignGuidelineRequest =
      if (own != null) {
        ServeUiBuilderGuidelines.prepare(
          own.guidelines,
          designId = document.id,
          revision = document.revision.toInt(),
          document = encoded,
          pictures = pictures,
          source = source,
          profile = profile,
          rulesSource = ServeCatalogGuidelines.routeFor(catalogId),
        )
      } else {
        ServeUiBuilderGuidelines.prepare(
          designId = document.id,
          revision = document.revision.toInt(),
          document = encoded,
          pictures = pictures,
          source = source,
        )
      }
    val frames =
      if (withRenders && platform != null) {
        guidelineFramesFor(
            document,
            platform,
            components ?: pinnedCatalog(document, actor)?.components,
            own?.guidelines,
          )
          .toMutableList()
      } else mutableListOf()
    val source =
      if (withSource && platform != null) composeSource(document, actor, storedDesignId) else null
    val triageNotes = mutableListOf<String>()
    var accessibility: String? = null
    val lane = guidelines
    if (triage && withRenders && platform != null && lane != null && lane.triageEnabled) {
      // The text Jev reads is the full first pass, visual rules included: a probe picture with no
      // bytes stands in for the renders, so no rule is dropped for want of one.
      val probe =
        build(
          listOf(
            DesignGuidelinePicture.device(
              document.environment.widthDp,
              document.environment.heightDp,
              null,
            ),
          ),
          source,
        )
      val probabilities = lane.triage(probe)
      if (probabilities == null) {
        triageNotes +=
          "Jev ($JEV_DECISION_MODEL) did not answer the evidence triage in time, so no extra " +
            "evidence was gathered."
      } else {
        val wanted = GuidelineEvidenceOffer.DEFAULTS.wanted(probabilities)
        triageNotes +=
          "Jev ($JEV_DECISION_MODEL) judged from the design's text which extra evidence would " +
            "help: " +
            GuidelineEvidenceOffer.DEFAULTS.joinToString { offer ->
              offer.key +
                " " +
                String.format(java.util.Locale.ROOT, "%.2f", probabilities[offer.key] ?: 0.0)
            } +
            "; gathered: " +
            (wanted.joinToString { it.key }.ifEmpty { "none" }) +
            "."
        wanted.forEach { offer ->
          when (offer.key) {
            GuidelineEvidenceOffer.DARK_THEME.key ->
              frames +=
                evidenceFrame(
                  document,
                  DARK_THEME_PICTURE,
                  mapOf("theme" to JsonPrimitive("dark")),
                  "the same design in the dark theme, at its own size, for colour and contrast.",
                )
            GuidelineEvidenceOffer.LARGE_FONT.key ->
              frames +=
                evidenceFrame(
                  document,
                  LARGE_FONT_PICTURE,
                  mapOf("fontScale" to JsonPrimitive(LARGE_FONT_SCALE)),
                  "the same design at font scale $LARGE_FONT_SCALE, for text that could " +
                    "truncate, overlap or clip as it grows.",
                )
            GuidelineEvidenceOffer.A11Y_HIERARCHY.key ->
              accessibility =
                nodeBounds?.let(::accessibilityText)
                  ?: null.also {
                    triageNotes +=
                      "The accessibility tree was asked for but no native render's inspection " +
                        "was at hand, so it is not attached."
                  }
          }
        }
      }
    }
    val drawn =
      if (frames.isNotEmpty()) {
        guidelinePictures(document, frames, devicePng, storedDesignId, actor)
      } else GuidelinePictures(emptyList(), emptyList(), emptyList(), emptyList())
    val request =
      build(drawn.pictures, source).let { built ->
        accessibility?.let { built.copy(userText = built.userText + "\n\n" + it) } ?: built
      }
    val notes =
      drawn.pending.map { frame ->
        "The ${frameName(frame)} is still being drawn; ask again in a minute to include it."
      } +
        drawn.mismatched.map { frame ->
          "The ${frameName(frame)} is left out: the renderer drew the design at a size other " +
            "than ${frame.widthDp}×${frame.heightDp}dp, so it would not show what it claims to."
        } +
        drawn.refused.map { (frame, reason) -> refusedFrameNote(frameName(frame), reason) } +
        triageNotes
    return if (notes.isEmpty()) request else request.copy(provenance = request.provenance + notes)
  }

  /** An extra picture of [document] at its own size with [environment] written over it. */
  private fun evidenceFrame(
    document: DesignDocumentV1,
    kind: String,
    environment: Map<String, JsonPrimitive>,
    description: String,
  ): DesignGuidelineFrame =
    DesignGuidelineFrame(
      kind,
      document.environment.widthDp,
      document.environment.heightDp,
      environment,
      description,
    )

  /** A native render's node boxes as text: what the accessibility evidence attaches. */
  private fun accessibilityText(rendered: UiBuilderAccessibilityCheck.Rendered): String =
    buildString {
      append("Accessibility evidence (node bounds from a native render, in dp):\n")
      rendered.boxes.entries
        .sortedBy { it.key }
        .forEach { (nodeId, box) ->
          fun dp(px: Int) = String.format(java.util.Locale.ROOT, "%.1f", px / rendered.pxPerDp)
          append("- ").append(nodeId).append(": x=").append(dp(box.x)).append(" y=")
          append(dp(box.y)).append(" w=").append(dp(box.width)).append(" h=")
          append(dp(box.height)).append('\n')
        }
    }

  /** The pictures a prompt attaches, and the frames it could not. */
  private class GuidelinePictures(
    val pictures: List<DesignGuidelinePicture>,
    /** Still drawing when the budget ran out; they land in the cache for the next ask. */
    val pending: List<DesignGuidelineFrame>,
    /** Drawn at a size other than the frame's, so left out; see [ServeUiBuilderGuidelineFrames]. */
    val mismatched: List<DesignGuidelineFrame>,
    /** Finished without a picture, with why (the native lane's refusal, or its failure). */
    val refused: List<Pair<DesignGuidelineFrame, String>>,
  )

  /**
   * The frames [DesignGuidelineFrames.plan] names for [document], drawn natively (widget
   * containers, phone/tablet sizes, a Wear device, unrolled when it holds a [SCROLLABLE_TRAIT]
   * component). Stored designs use [guidelineFrames], waiting at most
   * [guidelinePictureBudgetMillis] and listing the rest in [GuidelinePictures.pending]; loose
   * documents draw everything here. A picture at the wrong size is left out rather than
   * mislabelled.
   */
  private suspend fun guidelinePictures(
    document: DesignDocumentV1,
    frames: List<DesignGuidelineFrame>,
    devicePng: ByteArray?,
    storedDesignId: String?,
    actor: AuthenticatedUiBuilderActor,
  ): GuidelinePictures {
    val cache = guidelineFrames
    val drawn: List<Pair<DesignGuidelineFrame, ByteArray>>
    val pending: List<DesignGuidelineFrame>
    val refused: List<Pair<DesignGuidelineFrame, String>>
    if (cache != null && storedDesignId != null && nativePreview != null) {
      cache.rememberWarmable(storedDesignId, actor)
      val seeds = buildMap {
        devicePng?.let { put(DesignGuidelinePicture.DEVICE, it) }
        if (RecordFreeExport.isWearWidget(document)) {
          widgetThumbnail(storedDesignId, document.revision)?.let {
            put(DesignGuidelinePicture.WIDGET_PIXEL_WATCH, it)
          }
        }
      }
      val result =
        cache.pictures(storedDesignId, document, frames, guidelinePictureBudgetMillis(), seeds)
      drawn = result.pictures
      pending = result.pending
      refused = result.refused
    } else {
      val reasons = mutableListOf<Pair<DesignGuidelineFrame, String>>()
      drawn = frames.mapNotNull { frame ->
        val png =
          if (
            frame.kind == DesignGuidelinePicture.DEVICE &&
              frame.environment.isEmpty() &&
              devicePng != null
          ) {
            devicePng
          } else {
            val shape =
              frame.environment[WearWidgetHostShape.ENVIRONMENT_KEY]?.content?.let {
                WearWidgetHostShape.fromId(it)
              } ?: WearWidgetHostShape.Default
            val attempt =
              nativeRenderAttempt(ServeUiBuilderGuidelineFrames.framed(document, frame), shape)
            attempt.render?.png.also {
              if (it == null) {
                reasons += frame to (attempt.unavailable ?: ServeUiBuilderGuidelineFrames.NO_REASON)
              }
            }
          }
        png?.let { frame to it }
      }
      pending = emptyList()
      refused = reasons
    }
    // A widget is drawn at its container's frame whatever the environment says, which is the
    // frame planned for it; every other picture must be drawn at its frame's size.
    val (matching, mismatched) =
      drawn.partition { (frame, png) -> ServeUiBuilderGuidelineFrames.matchesFrame(png, frame) }
    return GuidelinePictures(
      matching.mapIndexed { index, (frame, png) ->
        DesignGuidelinePicture.of(
          frame,
          index + 1,
          "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(png),
        )
      },
      pending,
      mismatched.map { it.first },
      refused,
    )
  }

  /** [DesignGuidelineFrames.plan] for [document], scrolling by its catalog's [SCROLLABLE_TRAIT]. */
  private fun guidelineFramesFor(
    document: DesignDocumentV1,
    platform: String,
    components: List<ComponentCapabilityV1>?,
    /** The catalog's own guidelines, whose frames replace the built-in plan when present. */
    own: ee.schimke.composeai.uibuilder.guidelines.CatalogGuidelines? = null,
  ): List<DesignGuidelineFrame> {
    val scrollable =
      components.orEmpty().filter { SCROLLABLE_TRAIT in it.traits }.map { it.componentId }.toSet()
    val scrolls = document.nodes.values.any { it.componentId in scrollable }
    return if (own != null && own.frames.isNotEmpty()) {
      DesignGuidelineFrames.plan(document.toUiBuilderDocument(), own, scrolls)
    } else {
      DesignGuidelineFrames.plan(document.toUiBuilderDocument(), platform, scrolls)
    }
  }

  /** The rules a result for [document] is read against: its catalog's own, then the bundled set. */
  private fun guidelineRules(document: DesignDocumentV1) =
    guidelineRuleSet(document.catalogPin.systemId).rules

  private fun guidelineRuleSet(catalogId: String): DesignGuidelineRuleSet =
    catalogGuidelines?.ruleSetFor(catalogId) ?: DesignGuidelineRuleSet.Bundled

  /** [designId]'s current revision as [actor] reads it; null when it cannot be read. */
  internal suspend fun currentDesignRevision(
    designId: String,
    actor: AuthenticatedUiBuilderActor,
  ): Long? =
    (execute(GetSnapshotRequestV1(designId = designId, revision = null), actor)
        as? UiBuilderServiceResponse.Snapshot)
      ?.snapshot
      ?.state
      ?.document
      ?.revision

  /** [guidelineRuleSet] for [designId]'s catalog, as the record route validates against. */
  internal suspend fun guidelinesRuleSet(
    designId: String,
    actor: AuthenticatedUiBuilderActor,
  ): DesignGuidelineRuleSet {
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = null), actor)
        as? UiBuilderServiceResponse.Snapshot ?: return DesignGuidelineRuleSet.Bundled
    return guidelineRuleSet(snapshot.snapshot.state.document.catalogPin.systemId)
  }

  /**
   * What a background warm of [designId] draws: latest document and planned frames read as [actor];
   * null when its platform has no rules.
   */
  internal suspend fun guidelineFramePlan(
    designId: String,
    actor: AuthenticatedUiBuilderActor,
  ): Pair<DesignDocumentV1, List<DesignGuidelineFrame>>? {
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = null), actor)
        as? UiBuilderServiceResponse.Snapshot ?: return null
    val document = snapshot.snapshot.state.document
    val own = catalogGuidelines?.forCatalog(document.catalogPin.systemId)?.guidelines
    val platform =
      own?.platform ?: DesignGuidelinePrompt.platformOf(document.catalogPin.systemId) ?: return null
    return document to
      guidelineFramesFor(document, platform, pinnedCatalog(document, actor)?.components, own)
  }

  init {
    guidelineFrames?.planner = ::guidelineFramePlan
  }

  /** How a provenance line names [frame]'s picture, as the user message does. */
  private fun frameName(frame: DesignGuidelineFrame): String =
    when (frame.kind) {
      DesignGuidelinePicture.DEVICE -> "device picture"
      DesignGuidelinePicture.UNROLLED -> "unrolled picture"
      DesignGuidelinePicture.PHONE -> "phone picture"
      DesignGuidelinePicture.TABLET -> "tablet picture"
      DesignGuidelinePicture.WIDGET_SAMSUNG -> "Samsung widget picture"
      DesignGuidelinePicture.WIDGET_PIXEL_WATCH -> "Pixel Watch widget picture"
      DARK_THEME_PICTURE -> "dark theme picture"
      LARGE_FONT_PICTURE -> "large font picture"
      else -> "${frame.kind} picture"
    } + " (${frame.widthDp}×${frame.heightDp}dp)"

  /** [outcome] as [designId]'s latest record, run by [actor] on this host's model. */
  private fun recordGuidelineOutcome(
    designId: String,
    document: DesignDocumentV1,
    outcome: UiBuilderGuidelineOutcome.Checked,
    actor: AuthenticatedUiBuilderActor,
  ): DesignGuidelineRecord? {
    val store = guidelineRecords ?: return null
    val result = runCatching {
      store.record(
        designId,
        ranBy = actor.actorId,
        DesignGuidelineRecord(
          designId = designId,
          revision = document.revision.toInt(),
          model = outcome.model,
          rulesVersion = outcome.rulesVersion,
          asked = outcome.asked,
          verdicts = outcome.verdicts,
          servedModel = outcome.served.model,
          provider = outcome.served.provider,
          costUsd = outcome.served.costUsd,
          generationId = outcome.served.generationId,
          routing = outcome.served.routing,
        ),
        guidelineRuleSet(document.catalogPin.systemId),
      )
    }
      .getOrElse {
        onLog("[ui-builder] guidelines record for $designId not written (${it.message})")
        return null
      }
    return when (result) {
      is ServeUiBuilderGuidelineStore.GuidelineWriteResult.Stored -> result.record
      is ServeUiBuilderGuidelineStore.GuidelineWriteResult.Refused -> {
        onLog("[ui-builder] guidelines record for $designId refused: ${result.reason}")
        null
      }
      is ServeUiBuilderGuidelineStore.GuidelineWriteResult.Failed -> {
        onLog("[ui-builder] guidelines record for $designId not written: ${result.reason}")
        null
      }
    }
  }

  /**
   * [GUIDELINES_PROMPT] and the prompt route: [designId] at [revision] (current when null) as a
   * guidelines request, or null when [actor] can't read it. Pictures and source only [withRenders].
   */
  internal suspend fun guidelinesPromptFor(
    designId: String,
    revision: Long?,
    withRenders: Boolean,
    actor: AuthenticatedUiBuilderActor,
  ): DesignGuidelineRequest? {
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = revision), actor)
        as? UiBuilderServiceResponse.Snapshot ?: return null
    val document = snapshot.snapshot.state.document
    return guidelineRequest(
      document,
      actor,
      withRenders = withRenders,
      withSource = withRenders,
      storedDesignId = designId,
    )
  }

  /** Whether [actor] may run the guidelines check on this host's key, and why not. */
  internal suspend fun guidelinesAccess(actor: AuthenticatedUiBuilderActor): GuidelinesAccess {
    val lane = guidelines ?: return GuidelinesAccess(false, null, GUIDELINES_NO_MODEL)
    return if (lane.allows(actor)) GuidelinesAccess(true, lane.model, null)
    else GuidelinesAccess(false, lane.model, GUIDELINES_NOT_ENABLED)
  }

  /** [guidelinesAccess]'s answer, for the editor to choose between this host's key and its own. */
  internal data class GuidelinesAccess(
    val serverCheck: Boolean,
    val model: String?,
    val reason: String?,
  )

  /** What [runGuidelinesCheck] came to. */
  internal sealed interface GuidelinesCheckResult {
    data class Recorded(val record: DesignGuidelineRecord) : GuidelinesCheckResult

    data class Refused(val reason: String) : GuidelinesCheckResult

    data class Stale(val current: Long) : GuidelinesCheckResult

    data object NotFound : GuidelinesCheckResult

    data class Unchecked(val reason: String) : GuidelinesCheckResult

    data class Failed(val reason: String) : GuidelinesCheckResult
  }

  private val guidelinesInFlight = GuidelinesCheckCoalescer<GuidelinesCheckResult>()

  /**
   * The guidelines check on this host's key at the current revision (as `ui_builder_check_design`
   * with `rendered: true`), recorded as [actor]'s run. Concurrent requests for the same revision
   * share one run.
   */
  internal suspend fun runGuidelinesCheck(
    designId: String,
    revision: Long?,
    withRenders: Boolean,
    actor: AuthenticatedUiBuilderActor,
  ): GuidelinesCheckResult {
    val access = guidelinesAccess(actor)
    if (!access.serverCheck) return GuidelinesCheckResult.Refused(access.reason.orEmpty())
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = null), actor)
        as? UiBuilderServiceResponse.Snapshot ?: return GuidelinesCheckResult.NotFound
    val document = snapshot.snapshot.state.document
    if (revision != null && revision != document.revision) {
      return GuidelinesCheckResult.Stale(document.revision)
    }
    // Only identical checks share one model call: the same revision, render mode and caller, so a
    // record is never stamped with another collaborator's name or another export capability.
    val key = GuidelinesCheckKey(designId, document.revision, withRenders, actor.actorId)
    return guidelinesInFlight.run(key) {
      checkGuidelinesNow(designId, document, withRenders, actor)
    }
  }

  private suspend fun checkGuidelinesNow(
    designId: String,
    document: DesignDocumentV1,
    withRenders: Boolean,
    actor: AuthenticatedUiBuilderActor,
  ): GuidelinesCheckResult {
    val lane = guidelines ?: return GuidelinesCheckResult.Refused(GUIDELINES_NO_MODEL)
    val request =
      guidelineRequest(
        document,
        actor,
        withRenders = withRenders,
        withSource = true,
        components = pinnedCatalog(document, actor)?.components,
        storedDesignId = designId,
        triage = true,
      )
    return when (val outcome = lane.check(request)) {
      is UiBuilderGuidelineOutcome.Checked ->
        recordGuidelineOutcome(designId, document, outcome, actor)?.let {
          GuidelinesCheckResult.Recorded(it)
        } ?: GuidelinesCheckResult.Failed("the guidelines result could not be recorded")
      is UiBuilderGuidelineOutcome.Skipped -> GuidelinesCheckResult.Unchecked(outcome.reason)
      is UiBuilderGuidelineOutcome.Failed -> {
        onLog("[ui-builder] guidelines check failed: ${outcome.reason}")
        GuidelinesCheckResult.Failed(outcome.reason)
      }
    }
  }

  private suspend fun guidelinesPrompt(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val designId = args.requiredText("designId")
    val rendered = args[RENDERED_ARGUMENT]?.jsonPrimitive?.booleanOrNull != false
    val request =
      guidelinesPromptFor(designId, args.number("revision"), rendered, actor)
        ?: throw McpRequestException("no design `$designId` this actor can read")
    return UI_BUILDER_JSON.encodeToString(DesignGuidelineRequest.serializer(), request)
  }

  /**
   * [designId]'s recorded guidelines result, its findings against the bundled rules, and whether
   * the design has moved on since.
   */
  internal suspend fun guidelinesFor(
    designId: String,
    actor: AuthenticatedUiBuilderActor,
  ): UiBuilderGuidelinesV1? {
    val store = guidelineRecords ?: return null
    val snapshot =
      execute(GetSnapshotRequestV1(designId = designId, revision = null), actor)
        as? UiBuilderServiceResponse.Snapshot ?: return null
    val document = snapshot.snapshot.state.document
    val record = withContext(Dispatchers.IO) { store.read(designId) }
    return UiBuilderGuidelinesV1.of(
      designId,
      document.revision,
      document.nodes.keys,
      record,
      known = guidelineRules(document),
      rulesVersion = guidelineRuleSet(document.catalogPin.systemId).version,
    )
  }

  private suspend fun getGuidelines(args: JsonObject, actor: AuthenticatedUiBuilderActor): String {
    val designId = args.requiredText("designId")
    val reply =
      guidelinesFor(designId, actor)
        ?: throw McpRequestException("no design `$designId` this actor can read")
    return UI_BUILDER_JSON.encodeToString(UiBuilderGuidelinesV1.serializer(), reply)
  }

  private suspend fun recordGuidelines(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val store =
      guidelineRecords ?: throw McpRequestException("this host keeps no guidelines results")
    val designId = args.requiredText("designId")
    if (!service.canRead(actor, designId)) {
      throw McpRequestException("no design `$designId` this actor can read")
    }
    val rules = guidelinesRuleSet(designId, actor)
    val record =
      try {
        UI_BUILDER_JSON.decodeFromJsonElement(
          DesignGuidelineRecord.serializer(),
          JsonObject(
            args.filterKeys { it in RECORD_GUIDELINES_FIELDS } +
              mapOf(
                "revision" to (args["revision"] ?: JsonPrimitive(-1)),
                "rulesVersion" to (args["rulesVersion"] ?: JsonPrimitive(rules.version)),
              ),
          ),
        )
      } catch (e: IllegalArgumentException) {
        throw McpRequestException("the verdicts could not be read: ${e.message}")
      }
    val current = currentDesignRevision(designId, actor)
    when (
      val result =
        withContext(Dispatchers.IO) {
          store.record(designId, ranBy = actor.actorId, record, rules, currentRevision = current)
        }
    ) {
      is ServeUiBuilderGuidelineStore.GuidelineWriteResult.Refused ->
        throw McpRequestException(result.reason)
      is ServeUiBuilderGuidelineStore.GuidelineWriteResult.Failed ->
        throw McpRequestException(result.reason)
      is ServeUiBuilderGuidelineStore.GuidelineWriteResult.Stored -> Unit
    }
    return getGuidelines(args, actor)
  }

  /** A native render of [document]: its PNG and node boxes, or null where none could be made. */
  private class NativeRender(
    val document: DesignDocumentV1,
    val png: ByteArray?,
    val rendered: UiBuilderNativePreviewOutcome.Rendered,
  )

  /**
   * A native render, or why there is none: [failure] is a finding when the exported Kotlin itself
   * failed (#1666), and [unavailable] the reason when this host could not draw it.
   */
  private class NativeRenderAttempt(
    val render: NativeRender?,
    val failure: UiBuilderCheckFindingV1? = null,
    val unavailable: String? = null,
  )

  private fun nativeRender(
    document: DesignDocumentV1,
    widgetHostShape: WearWidgetHostShape = WearWidgetHostShape.Default,
  ): NativeRender? = nativeRenderAttempt(document, widgetHostShape).render

  private fun nativeRenderAttempt(
    document: DesignDocumentV1,
    widgetHostShape: WearWidgetHostShape = WearWidgetHostShape.Default,
  ): NativeRenderAttempt {
    val lane =
      nativePreview
        ?: return NativeRenderAttempt(null, unavailable = "this host has no native render lane")
    val outcome =
      try {
        lane.render(document, widgetHostShape)
      } catch (overloaded: ExportOverloadedException) {
        throw overloaded
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (e: Exception) {
        return NativeRenderAttempt(
          null,
          unavailable = "the native render failed on this host: ${e.message ?: e.javaClass.name}",
        )
      }
    val rendered =
      when (outcome) {
        is UiBuilderNativePreviewOutcome.Refused ->
          return NativeRenderAttempt(
            null,
            unavailable =
              "the native render was refused (${outcome.code}): " +
                outcome.reasons.joinToString("; "),
          )
        is UiBuilderNativePreviewOutcome.Rendered -> outcome
      }
    val bytes =
      rendered.response.image?.removePrefix("data:image/png;base64,")?.let {
        runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull()
      }
    val failure = rendered.failure
    if (bytes == null && failure != null) {
      return NativeRenderAttempt(
        null,
        failure = ServeUiBuilderNativeCheck.finding(document, rendered.response, failure),
        unavailable = failure,
      )
    }
    return NativeRenderAttempt(NativeRender(document, bytes, rendered))
  }

  /** Node boxes from a native render, in dp-convertible form, or null without them. */
  private fun renderedBounds(render: NativeRender): UiBuilderAccessibilityCheck.Rendered? {
    val rendered = render.rendered
    if (rendered.nodeBounds.isEmpty()) return null
    val bytes = render.png ?: return null
    val width = pngWidth(bytes) ?: return null
    val widthDp = render.document.environment.widthDp.takeIf { it > 0 } ?: return null
    return UiBuilderAccessibilityCheck.Rendered(
      pxPerDp = width / widthDp.toDouble(),
      boxes =
        rendered.nodeBounds.mapValues { (_, box) ->
          ServeUiBuilderView.Box(box.x, box.y, box.width, box.height)
        },
    )
  }

  /** A PNG's width from its IHDR, without decoding the picture. */
  private fun pngWidth(bytes: ByteArray): Int? {
    if (bytes.size < 24) return null
    return ((bytes[16].toInt() and 0xff) shl 24) or
      ((bytes[17].toInt() and 0xff) shl 16) or
      ((bytes[18].toInt() and 0xff) shl 8) or
      (bytes[19].toInt() and 0xff)
  }

  /**
   * One design across devices, themes and font scales as a contact sheet (#1255,
   * [UiBuilderDesignMatrix]). Each cell swaps the environment and exports to PNG through the
   * scratch lane; the stored design is never written.
   */
  private suspend fun renderDesignMatrix(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    mayExport: () -> Boolean = { false },
  ): String {
    val designId = args.requiredText("designId")
    val snapshot =
      when (
        val response = execute(GetSnapshotRequestV1(designId, args.number("revision")), actor)
      ) {
        is UiBuilderServiceResponse.Snapshot -> response.snapshot
        is UiBuilderServiceResponse.Error -> throw McpRequestException(response.error.message)
        else -> throw McpRequestException("no design `$designId` this actor can read")
      }
    val document = snapshot.state.document
    val platform = snapshot.catalog.statusSemantics[PLATFORM_KEY]?.jsonPrimitive?.contentOrNull
    val devices = matrixDevices(args, platform, document)
    val themes =
      args.stringList(THEMES_ARGUMENT).ifEmpty {
        listOf(
          if (document.environment.theme == ThemeV1.DARK) UiBuilderDesignMatrix.THEME_DARK
          else UiBuilderDesignMatrix.THEME_LIGHT,
        )
      }
    themes
      .firstOrNull {
        it != UiBuilderDesignMatrix.THEME_LIGHT && it != UiBuilderDesignMatrix.THEME_DARK
      }
      ?.let { throw McpRequestException("`$THEMES_ARGUMENT` takes `light` and `dark`, not `$it`") }
    val fontScales =
      when (val value = args[FONT_SCALES_ARGUMENT]) {
        null,
        is JsonNull -> listOf(document.environment.fontScale)
        is JsonArray ->
          value.map {
            (it as? JsonPrimitive)
              ?.takeIf { p -> !p.isString }
              ?.content
              ?.toDoubleOrNull()
              ?.takeIf { scale -> scale in MIN_FONT_SCALE..MAX_FONT_SCALE }
              ?: throw McpRequestException(
                "`$FONT_SCALES_ARGUMENT` takes numbers from $MIN_FONT_SCALE to $MAX_FONT_SCALE",
              )
          }
        else -> throw McpRequestException("`$FONT_SCALES_ARGUMENT` must be an array of numbers")
      }.ifEmpty { listOf(document.environment.fontScale) }
    val combinations = devices.flatMap { device ->
      themes.distinct().flatMap { theme -> fontScales.distinct().map { Triple(device, theme, it) } }
    }
    if (combinations.size > UiBuilderDesignMatrix.MAX_CELLS) {
      throw McpRequestException(
        "${combinations.size} cells (${devices.size} devices × ${themes.distinct().size} themes × " +
          "${fontScales.distinct().size} font scales) is more than " +
          "${UiBuilderDesignMatrix.MAX_CELLS}; ask for fewer",
      )
    }
    val variants = combinations.map { (device, theme, scale) ->
      val drawn = UiBuilderDesignMatrix.forWidgetHost(document, device)
      drawn.copy(
        environment =
          drawn.environment.copy(
            widthDp = device.widthDp,
            heightDp = device.heightDp,
            theme = if (theme == UiBuilderDesignMatrix.THEME_DARK) ThemeV1.DARK else ThemeV1.LIGHT,
            fontScale = scale,
          ),
      )
    }
    // A widget host cell is drawn by the native lane, in that host, for a caller who may compile
    // (the export grant gates the lane everywhere else). The editor's export draws a widget's
    // content without any host, so it is only the fallback. Each is a compile, so they are drawn
    // one after another, as the guidelines frames are.
    val widgetCells = combinations.any { it.first.widgetHostShape != null }
    val nativeCells =
      if (nativePreview == null || !widgetCells || !mayExport()) emptyMap()
      else
        combinations
          .withIndex()
          .filter { it.value.first.widgetHostShape != null }
          .associate { (index, combination) ->
            index to
              withContext(Dispatchers.IO) {
                nativeRenderAttempt(variants[index], combination.first.widgetHostShape!!)
              }
          }
    val exported = variants.indices.filter { nativeCells[it]?.render?.png == null }
    val pictures =
      if (exported.isEmpty()) emptyMap()
      else
        (validator?.exportPngs(actor, exported.map { variants[it] })
            ?: throw McpRequestException(
              "this host cannot render a design under another environment without saving it; " +
                "use $VIEW for the design as it is",
            ))
          .withIndex()
          .associate { (position, picture) -> exported[position] to picture }
    val cells = combinations.mapIndexed { index, (device, theme, scale) ->
      val native = nativeCells[index]?.render?.png
      UiBuilderDesignMatrix.Cell(
        device,
        theme,
        scale,
        native ?: pictures[index]?.png,
        pictures[index]?.problem ?: "not rendered",
        native = native != null,
      )
    }
    val sheet = UiBuilderDesignMatrix.compose(cells)
    val failed = cells.count { it.png == null }
    val summary =
      "${cells.size} cells of `$designId` r${document.revision}: " +
        devices.joinToString(", ") { it.label } +
        (if (themes.distinct().size > 1) "; light and dark" else "") +
        (if (fontScales.distinct().size > 1)
          "; font ${fontScales.distinct().joinToString("/") { "${(it * 100).toInt()}%" }}"
        else "") +
        (if (failed > 0) ". $failed could not be rendered; see each cell's `problem`." else ".")
    return UI_BUILDER_JSON.encodeToString(
      UiBuilderDesignMatrixV1.serializer(),
      UiBuilderDesignMatrixV1(
        summary = summary,
        designId = designId,
        revision = document.revision,
        columns = sheet.columns,
        rows = sheet.rows,
        image =
          UiBuilderViewImageV1(
            widthPx = sheet.width,
            heightPx = sheet.height,
            scale = 1.0,
            sha256 = UiBuilderDesignMatrix.sha256(sheet.png),
          ),
        cells =
          cells.mapIndexed { index, cell ->
            val placed = sheet.placed[index]
            UiBuilderDesignMatrixCellV1(
              index = index,
              device = cell.device.id,
              label = cell.device.label,
              formFactor = cell.device.formFactor,
              widthDp = cell.device.widthDp,
              heightDp = cell.device.heightDp,
              round = cell.device.round,
              widgetHostShape = cell.device.widgetHostShape?.id,
              theme = cell.theme,
              fontScale = cell.fontScale,
              renderer = if (cell.native) ServeUiBuilderView.RENDERER_NATIVE else null,
              x = placed.x,
              y = placed.y,
              width = placed.width,
              height = placed.height,
              rendered = cell.png != null,
              problem = if (cell.png == null) cell.problem else null,
            )
          },
        imageBase64 = UiBuilderDesignMatrix.base64(sheet.png),
      ),
    )
  }

  /**
   * The devices a matrix call asked for: by preset id, by size, by form factor, or by default. A
   * Wear widget's default, and its `widget` form factor, are its own container in each host.
   */
  private fun matrixDevices(
    args: JsonObject,
    platform: String?,
    document: DesignDocumentV1,
  ): List<UiBuilderDesignMatrix.Device> {
    val formFactor = args.text(FORM_FACTOR_ARGUMENT)
    val listed = args[DEVICES_ARGUMENT]?.takeIf { it !is JsonNull }
    if (listed != null && formFactor != null) {
      throw McpRequestException("pass `$DEVICES_ARGUMENT` or `$FORM_FACTOR_ARGUMENT`, not both")
    }
    if (listed == null) {
      val widget = UiBuilderDesignMatrix.widgetDefaults(document)
      if (
        widget != null && (formFactor == null || formFactor == UiBuilderDesignMatrix.FORM_WIDGET)
      ) {
        return widget.mapNotNull(UiBuilderDesignMatrix::preset)
      }
      val chosen = formFactor ?: UiBuilderDesignMatrix.defaultFormFactor(platform)
      val ids =
        UiBuilderDesignMatrix.FORM_FACTOR_DEFAULTS[chosen]
          ?: throw McpRequestException(
            "`$FORM_FACTOR_ARGUMENT` is one of ${UiBuilderDesignMatrix.FORM_FACTORS.joinToString(", ")}",
          )
      return ids.mapNotNull(UiBuilderDesignMatrix::preset)
    }
    val array =
      listed as? JsonArray
        ?: throw McpRequestException("`$DEVICES_ARGUMENT` must be an array of preset ids or sizes")
    if (array.isEmpty()) throw McpRequestException("`$DEVICES_ARGUMENT` names no device")
    return array.mapIndexed { index, element ->
      when {
        element is JsonPrimitive && element.isString ->
          UiBuilderDesignMatrix.preset(element.content)
            ?: throw McpRequestException(
              "`${element.content}` is not a device preset; presets are " +
                UiBuilderDesignMatrix.PRESETS.joinToString(", ") { it.id } +
                ", or pass {\"widthDp\":…,\"heightDp\":…}",
            )
        element is JsonObject -> {
          fun edge(name: String): Int =
            element[name]
              ?.jsonPrimitive
              ?.longOrNull
              ?.takeIf { it in 1..UiBuilderDesignMatrix.MAX_DEVICE_DP }
              ?.toInt()
              ?: throw McpRequestException(
                "`$DEVICES_ARGUMENT[$index].$name` must be an integer from 1 to " +
                  "${UiBuilderDesignMatrix.MAX_DEVICE_DP}",
              )
          val width = edge("widthDp")
          val height = edge("heightDp")
          val label = element.text("label") ?: "${width}×$height"
          UiBuilderDesignMatrix.Device(
            id = element.text("id") ?: "custom-$index",
            label = label,
            formFactor = element.text("formFactor") ?: "custom",
            widthDp = width,
            heightDp = height,
            round = element["round"]?.jsonPrimitive?.booleanOrNull == true,
          )
        }
        else ->
          throw McpRequestException("`$DEVICES_ARGUMENT[$index]` must be a preset id or a size")
      }
    }
  }

  /**
   * Review verdicts and the implementing PR (#1255, [ServeUiBuilderReviewStore]). Read as this
   * actor first; [SET_IMPLEMENTATION] also needs the design's WRITE action.
   */
  private suspend fun reviewTool(
    tool: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val store = reviews ?: throw McpRequestException("this host keeps no design reviews")
    val designId = args.requiredText("designId")
    val actions =
      service.designActions(actor, designId)
        ?: throw McpRequestException("no design `$designId` this actor can read")
    return when (tool) {
      RECORD_DECISION -> {
        val revision =
          args.number("revision")
            ?: throw McpRequestException(
              "`revision` is required: a verdict is about the revision that was looked at",
            )
        val result =
          store.decide(
            designId,
            actor.actorId,
            // Set by the server: an MCP caller is an agent and must not record a person's approval.
            deciderKind = StoredComment.AUTHOR_KIND_AGENT,
            DecisionRequest(
              revision = revision,
              verdict = args.requiredText("verdict"),
              note = args.text("note"),
              decisionId = args.text("decisionId"),
              displayName = args.text("displayName"),
            ),
          )
        val stored = result.storedOrThrow()
        decisionReply(
          designId,
          stored.review,
          after = null,
          revision = null,
          kind = null,
          timedOut = false,
          recorded = stored.decision,
          replay = stored.replay,
        )
      }
      AWAIT_DECISION -> {
        val after = args.number("afterSequence") ?: 0
        if (after < 0) throw McpRequestException("`afterSequence` must not be negative")
        val revision = args.number("revision")
        val kind =
          when (val from = args.text(FROM_ARGUMENT) ?: FROM_HUMAN) {
            FROM_HUMAN -> StoredComment.AUTHOR_KIND_HUMAN
            FROM_ANYONE -> null
            else ->
              throw McpRequestException(
                "`$FROM_ARGUMENT` is `$FROM_HUMAN` or `$FROM_ANYONE`, not `$from`",
              )
          }
        val wait =
          (args.number("waitSeconds") ?: DEFAULT_DECISION_WAIT_SECONDS).coerceIn(
            0,
            MAX_DECISION_WAIT_SECONDS,
          )
        val review = store.awaitDecisionsAfter(designId, after, revision, kind, wait * 1000)
        decisionReply(
          designId,
          review ?: store.readOrEmpty(designId),
          after = after,
          revision = revision,
          kind = kind,
          timedOut = review == null,
          recorded = null,
          replay = false,
        )
      }
      SET_IMPLEMENTATION -> {
        if (!actions.contains(DesignAccessActionV1.WRITE)) {
          throw McpRequestException("design `$designId` does not grant this actor write access")
        }
        val previewMatch =
          (args[PREVIEW_MATCH_ARGUMENT] as? JsonObject)?.let {
            try {
              UI_BUILDER_JSON.decodeFromJsonElement(StoredPreviewMatch.serializer(), it)
            } catch (e: IllegalArgumentException) {
              throw McpRequestException(
                "`$PREVIEW_MATCH_ARGUMENT` is not {status, evidence?, note?}: ${e.message}",
              )
            }
          }
        val pr = args.text("pr")
        if (pr == null && args.keys.any { it != "designId" }) {
          throw McpRequestException("`pr` is required; pass only `designId` to clear the record")
        }
        val result =
          store.setImplementation(
            designId,
            actor.actorId,
            pr?.let {
              ImplementationRequest(
                pr = it,
                status = args.text("status"),
                revision = args.number("revision"),
                previewMatch = previewMatch,
              )
            },
          )
        val stored = result.storedOrThrow()
        UI_BUILDER_JSON.encodeToString(
          StoredDesignReview.serializer(),
          stored.review.copy(decisions = stored.review.decisions.takeLast(1)),
        )
      }
      IMPLEMENTATION_STATUS -> implementationStatus(store, designId, args, actor)
      else -> throw McpRequestException("unknown UI-builder review tool '$tool'")
    }
  }

  private fun ReviewWriteResult.storedOrThrow(): ReviewWriteResult.Stored =
    when (this) {
      is ReviewWriteResult.Stored -> this
      is ReviewWriteResult.Refused -> throw McpRequestException(reason)
      is ReviewWriteResult.Failed -> throw McpRequestException(reason)
    }

  /**
   * The decision reply: the next cursor, the latest matching verdict (new or not), and what arrived
   * after the cursor.
   */
  private fun decisionReply(
    designId: String,
    review: StoredDesignReview,
    after: Long?,
    revision: Long?,
    kind: String?,
    timedOut: Boolean,
    recorded: StoredDesignDecision?,
    replay: Boolean,
  ): String {
    val matching =
      review.decisions.filter {
        (revision == null || it.revision == revision) && (kind == null || it.deciderKind == kind)
      }
    val fresh = if (after == null) emptyList() else matching.filter { it.sequence > after }
    val latest = recorded ?: matching.lastOrNull()
    val summary =
      when {
        recorded != null ->
          "${if (replay) "Already recorded" else "Recorded"}: ${recorded.verdict} of revision " +
            "${recorded.revision} by ${recorded.decidedBy}."
        timedOut ->
          "No new decision" +
            (if (revision != null) " on revision $revision" else "") +
            (if (kind != null) " from a person" else "") +
            " yet; call again with afterSequence ${after ?: review.sequence}." +
            (latest?.let { " The latest is ${it.verdict} of revision ${it.revision}." } ?: "")
        else ->
          "${fresh.size} new decision${if (fresh.size == 1) "" else "s"}; latest: " +
            "${latest?.verdict} of revision ${latest?.revision} by ${latest?.decidedBy}" +
            (latest?.note?.let { " — \"${it.take(120)}\"" } ?: "") +
            "."
      }
    return UI_BUILDER_JSON.encodeToString(
      UiBuilderDecisionReplyV1.serializer(),
      UiBuilderDecisionReplyV1(
        summary = summary,
        designId = designId,
        timedOut = timedOut,
        // Past every decision this reply reports, so quoting it never returns the same one twice.
        sequence =
          maxOf(after ?: 0, fresh.maxOfOrNull { it.sequence } ?: 0, recorded?.sequence ?: 0),
        latest = latest,
        decisions = fresh.takeLast(MAX_DECISIONS_IN_REPLY),
        approved = latest?.verdict == ServeUiBuilderReviewStore.VERDICT_APPROVE,
      ),
    )
  }

  /**
   * What the code side needs to implement a design in one call: revision, links, implementation
   * record and preview match, latest verdict, and optionally the Compose export (#1255).
   */
  private suspend fun implementationStatus(
    store: ServeUiBuilderReviewStore,
    designId: String,
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val snapshot =
      when (
        val response = execute(GetSnapshotRequestV1(designId, args.number("revision")), actor)
      ) {
        is UiBuilderServiceResponse.Snapshot -> response.snapshot
        is UiBuilderServiceResponse.Error -> throw McpRequestException(response.error.message)
        else -> throw McpRequestException("no design `$designId` this actor can read")
      }
    val revision = snapshot.state.document.revision
    val review = store.readOrEmpty(designId)
    val stored = runCatching { links?.read(designId) }.getOrNull()
    val includeExport = args[INCLUDE_EXPORT_ARGUMENT]?.jsonPrimitive?.booleanOrNull != false
    val export =
      if (!includeExport) null
      else
        when (
          val response =
            execute(ExportDesignRequestV1(designId, revision, ExportFormatV1.COMPOSE), actor)
        ) {
          is UiBuilderServiceResponse.Export ->
            UiBuilderImplementationExportV1(
              format = "compose",
              ok = response.artifact.diagnostics.none { it.severity == DiagnosticSeverityV1.ERROR },
              diagnostics =
                response.artifact.diagnostics
                  .map { "${it.severity.name.lowercase()} ${it.code}: ${it.message}" }
                  .take(MAX_CHECK_FINDINGS),
              source = response.artifact.text(),
            )
          is UiBuilderServiceResponse.Error ->
            UiBuilderImplementationExportV1(
              format = "compose",
              ok = false,
              diagnostics = listOf(response.error.message),
            )
          else -> null
        }
    val implementation = review.implementation
    val latest = review.decisions.lastOrNull { it.revision == revision }
    val pr = implementation?.pr ?: stored?.pr
    val stale = implementation?.revision?.let { it != revision } == true
    val summary = buildString {
      append("`$designId` r$revision")
      append(
        when (latest?.verdict) {
          ServeUiBuilderReviewStore.VERDICT_APPROVE -> ", approved by ${latest.decidedBy}"
          ServeUiBuilderReviewStore.VERDICT_REJECT -> ", rejected by ${latest.decidedBy}"
          else -> ", no decision on this revision"
        },
      )
      if (pr == null) append("; no implementation PR recorded")
      else {
        append("; PR $pr")
        implementation?.let { append(" (${it.status})") }
        if (stale) append(" implements r${implementation.revision}, not this revision")
        append(
          when (implementation?.previewMatch?.status) {
            "match" -> "; previews match the design"
            "mismatch" -> "; previews do NOT match the design"
            else -> "; preview match unknown"
          },
        )
      }
      export?.let {
        append(if (it.ok) "; the Compose export is clean" else "; the Compose export has errors")
      }
      append(".")
    }
    return UI_BUILDER_JSON.encodeToString(
      UiBuilderImplementationStatusV1.serializer(),
      UiBuilderImplementationStatusV1(
        summary = summary,
        designId = designId,
        revision = revision,
        links = stored,
        implementation = implementation,
        implementsRevision = !stale && implementation != null,
        latestDecision = latest,
        export = export,
      ),
    )
  }

  /**
   * From a PR back to the designs it implements, via implementation and links records, naming only
   * designs this actor can open.
   */
  private suspend fun findDesignForPr(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
  ): String {
    val pr = args.requiredText("pr").trim()
    val candidates =
      (runCatching { reviews?.implementedBy(pr) }.getOrNull().orEmpty() +
          runCatching { links?.citingPr(pr) }.getOrNull().orEmpty())
        .distinct()
        .sorted()
    val readable = candidates.filter { service.canRead(actor, it) }
    val designs = readable.map { designId ->
      val implementation = runCatching { reviews?.read(designId)?.implementation }.getOrNull()
      UiBuilderPrDesignV1(
        designId = designId,
        status = implementation?.takeIf { it.pr == pr }?.status,
        revision = implementation?.takeIf { it.pr == pr }?.revision,
      )
    }
    return UI_BUILDER_JSON.encodeToString(
      UiBuilderPrLookupV1.serializer(),
      UiBuilderPrLookupV1(
        summary =
          if (designs.isEmpty()) "No design you can read names $pr."
          else
            "${designs.size} design${if (designs.size == 1) "" else "s"} for $pr: " +
              designs.joinToString(", ") { "`${it.designId}`" } +
              ".",
        pr = pr,
        designs = designs,
      ),
    )
  }

  private suspend fun execute(
    request: UiBuilderRequestV1,
    actor: AuthenticatedUiBuilderActor,
  ): UiBuilderServiceResponse =
    when (val mapping = UiBuilderProtocolMapper.toServiceCall(actor, request)) {
      is ProtocolRequestMapping.Mapped ->
        try {
          service.shapeForReader(actor, service.execute(mapping.call)).also { response ->
            response.exportOverloadReason()?.let { throw ExportOverloadedException(it) }
          }
        } catch (overloaded: ExportOverloadedException) {
          throw overloaded
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (failure: Exception) {
          uiBuilderServiceFailure(failure)
        }
      is ProtocolRequestMapping.Rejected -> UiBuilderServiceResponse.Error(mapping.error)
    }

  /**
   * [PREVIEW_CATALOG_RECOVERY]: the released [CatalogUpgradePreviewV1] envelope plus, when the
   * preview is READY, an `apply` object that is exactly the arguments [APPLY] takes to make the
   * move — so an agent never assembles the `upgradeCatalog` mutation, or confuses
   * `candidateDocumentHash` with `targetDocumentHash`, by hand (yschimke/watchface-tools#45).
   *
   * The candidate document is left out unless `includeCandidate` is true: it is the whole design
   * again, 1.8 MB for a large watch face, which is past what an MCP client accepts as one result,
   * and `changes` already says what differs from the stored one.
   */
  private suspend fun previewCatalogRecovery(
    args: JsonObject,
    actor: AuthenticatedUiBuilderActor,
    callId: String,
  ): String {
    val designId = args.requiredText("designId")
    val response =
      service.execute(
        UiBuilderServiceCall(actor, UiBuilderServiceRequest.PreviewCurrentCatalogUpgrade(designId)),
      )
    val reply = Json.parseToJsonElement(envelope(callId, response)).jsonObject
    val preview = (response as? UiBuilderServiceResponse.CatalogUpgradePreview)?.preview
    if (preview == null) return reply.toString()
    val includeCandidate = args[INCLUDE_CANDIDATE_ARGUMENT]?.jsonPrimitive?.booleanOrNull == true
    val shaped = buildJsonObject {
      reply.forEach { (key, value) ->
        put(key, if (key == "response" && !includeCandidate) value.withoutCandidate() else value)
      }
      catalogRecoveryApplyArguments(preview)?.let { put(APPLY_ARGUMENT, it) }
    }
    return shaped.toString()
  }

  /**
   * The released reply envelope, by default without the catalog a snapshot embeds: the full
   * capability suits a browser but cost an agent 60 KB per call. The `catalogPin` and
   * [LIST_CATALOGS] cover it; the field is dropped, not blanked. `includeCatalog: true` restores
   * the released shape.
   */
  private fun envelope(
    callId: String,
    response: UiBuilderServiceResponse,
    includeCatalog: Boolean = true,
  ): String {
    response.exportOverloadReason()?.let { throw ExportOverloadedException(it) }
    val envelope =
      UI_BUILDER_JSON.encodeToJsonElement(
        McpResponseEnvelopeV1.serializer(),
        McpResponseEnvelopeV1(
          callId = callId,
          response = UiBuilderProtocolMapper.toProtocolResponse(response),
        ),
      )
    return (if (includeCatalog) envelope else envelope.withoutCatalog()).toString()
  }

  /** The design a reply's notices are about: the one the call wrote, for a copy its target. */
  private fun noticeDesignId(tool: String, args: JsonObject): String? =
    args.text(if (tool == COPY_DESIGN_INTO) "targetDesignId" else "designId")

  private fun JsonObject.includeCatalog(): Boolean =
    this[INCLUDE_CATALOG_ARGUMENT]?.jsonPrimitive?.booleanOrNull == true

  private fun JsonObject.text(name: String): String? =
    this[name]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

  private fun JsonObject.requiredText(name: String): String =
    text(name) ?: throw McpRequestException("`$name` is required")

  private fun JsonObject.number(name: String): Long? = this[name]?.jsonPrimitive?.longOrNull

  private fun JsonObject.requiredNumber(name: String): Long =
    number(name) ?: throw McpRequestException("`$name` is required and must be an integer")

  private fun JsonObject.requiredDocument(): DesignDocumentV1 =
    decodeRequired("document", DesignDocumentV1.serializer(), "DesignDocumentV1")

  private fun JsonObject.requiredHome(name: String): DesignHomeV1 =
    decodeRequired(name, DesignHomeV1.serializer(), "DesignHomeV1")

  private fun JsonObject.requiredNullableHome(name: String): DesignHomeV1? {
    val value =
      this[name] ?: throw McpRequestException("`$name` is required (use null for no home)")
    if (value is JsonNull) return null
    return decodeRequired(name, DesignHomeV1.serializer(), "DesignHomeV1")
  }

  private fun <T> JsonObject.decodeRequired(
    name: String,
    serializer: kotlinx.serialization.KSerializer<T>,
    typeName: String,
  ): T =
    try {
      UI_BUILDER_JSON.decodeFromJsonElement(
        serializer,
        this[name] ?: throw McpRequestException("`$name` is required"),
      )
    } catch (failure: SerializationException) {
      throw McpRequestException("`$name` is not a $typeName: ${failure.message}")
    }

  /** A frame fraction; `0.5` never survives [number], and an anchor is written in fractions. */
  private fun JsonObject.decimal(name: String): Float? = this[name]?.jsonPrimitive?.floatOrNull

  private fun JsonObject.exportFormat(): ExportFormatV1 {
    val requested = text("format") ?: return ExportFormatV1.COMPOSE
    return ExportFormatV1.entries.firstOrNull { it.name.equals(requested, ignoreCase = true) }
      ?: throw McpRequestException(
        "unknown export format '$requested'; this server knows " +
          ExportFormatV1.entries.joinToString(", ") { it.name.lowercase() },
      )
  }

  /** `editor` or `viewer`; an omitted role shares the design read-only, the safer default. */
  private fun JsonObject.accessRole(): DesignAccessRoleV1 {
    val requested = text("role") ?: return DesignAccessRoleV1.VIEWER
    return when (requested.lowercase()) {
      "editor" -> DesignAccessRoleV1.EDITOR
      "viewer" -> DesignAccessRoleV1.VIEWER
      // Deliberately not offered: ownership is a transfer, not a share, and the service says so
      // too — a grant naming the owner role is refused there rather than quietly downgraded.
      "owner" ->
        throw McpRequestException(
          "a design has one owner and sharing does not change it; share as 'editor' or 'viewer'",
        )
      else -> throw McpRequestException("unknown role '$requested'; use 'editor' or 'viewer'")
    }
  }

  companion object {
    /**
     * The provenance line for a frame the host finished without a picture: which, and why, so a
     * prompt never attaches fewer pictures in silence (#1867). Worded like the aspect guard's line
     * (`… is left out: …`), which the MCP prompt tool repeats beside the request.
     */
    internal fun refusedFrameNote(frameName: String, reason: String): String =
      "The $frameName is left out: ${reason.trimEnd('.')}."

    /**
     * How many allowed values a summary row lists before reporting a count. Past every
     * hand-authored enumeration (the longest is 15) but far short of generated ones like the 11,431
     * Material icon names, which would otherwise make the summary larger than the full envelope
     * (#710).
     */
    private const val SUMMARY_ALLOWED_VALUES = 24

    const val LIST_CATALOGS = "ui_builder_list_catalogs"
    const val SEARCH_COMPONENTS = "ui_builder_search_components"
    const val LIST_DESIGNS = "ui_builder_list_designs"
    const val GET_DESIGN = "ui_builder_get_design"
    const val PREVIEW_CATALOG_RECOVERY = "ui_builder_preview_catalog_recovery"
    const val CREATE_DESIGN = "ui_builder_create_design"
    const val APPLY = "ui_builder_apply"
    const val MOVE_DESIGN_HOME = "ui_builder_move_design_home"
    const val DRY_RUN_ARGUMENT = "dryRun"
    const val DECISION_SCHEMA = "compose-preview-decision/v1"
    /** The form field an elicited R3 decision's option id comes back in. */
    const val DECISION_CHOICE_FIELD = "choice"
    /** The optional form field naming a new design, where `create-new` is offered. */
    const val DECISION_NEW_DESIGN_ID_FIELD = "newDesignId"
    /** How long a decision form may wait; the request scope caps it further. */
    private const val DECISION_ELICITATION_TIMEOUT_MILLIS = 2 * 60 * 1000L
    private const val MAX_ELICITED_DESIGN_ID = 200
    private const val DRY_RUN_SCHEMA =
      """{"type":"boolean","description":"Validate and return the person's choices without changing anything."}"""
    const val REPLACE_DESIGN_DOCUMENT = "ui_builder_replace_design_document"
    const val COPY_DESIGN_INTO = "ui_builder_copy_design_into"
    const val EXPORT = "ui_builder_export"
    const val EXPORT_DOCUMENT = "ui_builder_export_document"
    const val RENDER_NATIVE = "ui_builder_render_native"
    const val PUT_ASSET = "ui_builder_put_asset"
    const val VIEW = "ui_builder_view"

    /** The argument [PUT_ASSET] carries the picture in. */
    const val ASSET_BYTES_ARGUMENT = "imageBase64"
    const val LIST_COMMENTS = "ui_builder_list_comments"
    const val POST_COMMENT = "ui_builder_post_comment"
    const val RESOLVE_COMMENT_THREAD = "ui_builder_resolve_comment_thread"
    const val AWAIT_COMMENTS = "ui_builder_await_comments"
    const val ACKNOWLEDGE_COMMENT = "ui_builder_acknowledge_comment"
    const val REACT_TO_COMMENT = "ui_builder_react_to_comment"
    const val AWAIT_DESIGN = "ui_builder_await_design"
    const val DESIGN_ACCESS = "ui_builder_design_access"
    const val GET_LINKS = "ui_builder_get_links"
    const val SET_LINKS = "ui_builder_set_links"
    const val PUBLISH_WATCH_FACE = "ui_builder_publish_watch_face"
    const val REPAIR_DESIGN = "ui_builder_repair_design"

    /** [REPAIR_DESIGN]'s refusal of a grant without `ui-builder-repair`. */
    internal const val REPAIR_GRANT_REQUIRED_MESSAGE =
      "REPAIR_GRANT_REQUIRED: repairing a design drops the edit history its damage lost, so an " +
        "agent needs a grant its approver gave `ui-builder-repair` (request_access with that " +
        "capability; write and destructive never imply it). A person in their own session may " +
        "repair their own designs without one."
    const val VALIDATE_WATCH_FACE = "ui_builder_validate_watch_face"

    /** The key a watch-face edit's reply carries its [WatchFaceCostSummaryV1] under. */
    const val WATCH_FACE_COST_KEY = "watchFaceCost"

    /** The edits whose replies carry [WATCH_FACE_COST_KEY]. */
    val WATCH_FACE_COST_TOOLS = setOf(APPLY, REPLACE_DESIGN_DOCUMENT, COPY_DESIGN_INTO, PUT_ASSET)
    const val SHARE_DESIGN = "ui_builder_share_design"
    const val RENAME_DESIGN = "ui_builder_rename_design"
    const val DELETE_DESIGN = "ui_builder_delete_design"
    const val RESTORE_DESIGN = "ui_builder_restore_design"
    const val LIST_TRASH = "ui_builder_list_trash"
    const val VALIDATE = "ui_builder_validate"

    const val CHECK_DESIGN = "ui_builder_check_design"
    const val SIMULATE_ACTION = "ui_builder_simulate_action"
    const val RENDER_DESIGN_MATRIX = "ui_builder_render_design_matrix"
    const val RECORD_DECISION = "ui_builder_record_decision"
    const val AWAIT_DECISION = "ui_builder_await_decision"
    const val SET_IMPLEMENTATION = "ui_builder_set_implementation"
    const val IMPLEMENTATION_STATUS = "ui_builder_implementation_status"
    const val FIND_DESIGN_FOR_PR = "ui_builder_find_design_for_pr"
    const val SET_REFERENCE = "ui_builder_set_reference"
    const val COMPARE_REFERENCE = "ui_builder_compare_reference"
    const val GUIDELINES_PROMPT = "ui_builder_guidelines_prompt"
    const val GET_GUIDELINES = "ui_builder_get_guidelines"
    const val RECORD_GUIDELINES = "ui_builder_record_guidelines"

    /**
     * Draw [frames] with [render] as a guidelines request's pictures, applying each frame's size
     * and widget host shape; [devicePng] supplies an existing device frame. Undrawable frames are
     * omitted and the rest numbered.
     */
    internal fun drawGuidelineFrames(
      document: DesignDocumentV1,
      frames: List<DesignGuidelineFrame>,
      devicePng: ByteArray?,
      render: (DesignDocumentV1, WearWidgetHostShape) -> ByteArray?,
    ): List<DesignGuidelinePicture> {
      val drawn = frames.mapNotNull { frame ->
        val png =
          if (
            frame.kind == DesignGuidelinePicture.DEVICE &&
              frame.environment.isEmpty() &&
              devicePng != null
          ) {
            devicePng
          } else {
            val shape =
              frame.environment[WearWidgetHostShape.ENVIRONMENT_KEY]?.content?.let {
                WearWidgetHostShape.fromId(it)
              } ?: WearWidgetHostShape.Default
            render(
              document.copy(
                environment =
                  document.environment.copy(widthDp = frame.widthDp, heightDp = frame.heightDp),
              ),
              shape,
            )
          }
        png?.let { frame to it }
      }
      return drawn.mapIndexed { index, (frame, png) ->
        DesignGuidelinePicture.of(
          frame,
          index + 1,
          "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(png),
        )
      }
    }

    /** Separate because they exist only where the host keeps guidelines results. */
    val GUIDELINE_RECORD_TOOL_NAMES = listOf(GET_GUIDELINES, RECORD_GUIDELINES)

    /** The arguments of [RECORD_GUIDELINES] that are the record itself. */
    private val RECORD_GUIDELINES_FIELDS = setOf("model", "rulesVersion", "asked", "verdicts")

    /** Separate because they exist only where the host keeps reference overlays. */
    val REFERENCE_TOOL_NAMES = listOf(SET_REFERENCE, COMPARE_REFERENCE)

    private const val REFERENCE_BYTES_ARGUMENT = "imageBase64"
    private const val NODE_IDS_ARGUMENT = "nodeIds"
    private const val FIT_ARGUMENT = "fit"

    private const val RENDERED_ARGUMENT = "rendered"
    private const val INCLUDE_EXPORT_ARGUMENT = "includeExport"
    /** Catalog trait for scrolling content, so a device frame shows only the top of the screen. */
    private const val SCROLLABLE_TRAIT = "ScrollableContent"

    /** The extra pictures the Jev evidence triage can ask for; cached under these kinds. */
    internal const val DARK_THEME_PICTURE = "dark-theme"
    internal const val LARGE_FONT_PICTURE = "large-font"
    private const val LARGE_FONT_SCALE = 1.5

    private const val CHECKS_ARGUMENT = "checks"
    private const val DEVICES_ARGUMENT = "devices"
    private const val FORM_FACTOR_ARGUMENT = "formFactor"
    private const val THEMES_ARGUMENT = "themes"
    private const val FONT_SCALES_ARGUMENT = "fontScales"
    private const val PREVIEW_MATCH_ARGUMENT = "previewMatch"
    private const val FROM_ARGUMENT = "from"
    private const val FROM_HUMAN = "human"
    private const val FROM_ANYONE = "anyone"
    private const val MIN_FONT_SCALE = 0.5
    private const val MAX_FONT_SCALE = 3.0

    /** How long a decision watcher waits by default, and the most it may ask for. */
    private const val DEFAULT_DECISION_WAIT_SECONDS = 25L
    private const val MAX_DECISION_WAIT_SECONDS = 120L
    private const val MAX_DECISIONS_IN_REPLY = 10

    /** Enough findings to fix in one pass; the counts still include the rest. */
    private const val MAX_CHECK_FINDINGS = 40
    private val SEVERITY_ORDER = listOf(SEVERITY_ERROR, SEVERITY_WARNING, SEVERITY_INFO)

    private const val REVOKE_ARGUMENT = "revoke"
    private const val INCLUDE_CATALOG_ARGUMENT = "includeCatalog"
    private const val INCLUDE_CANDIDATE_ARGUMENT = "includeCandidate"
    private const val APPLY_ARGUMENT = "apply"
    private const val FULL_ARGUMENT = "full"
    private const val QUERY_ARGUMENT = "query"
    private const val CATALOG_ARGUMENT = "catalog"
    /** Accepted for [CATALOG_ARGUMENT] by [SEARCH_COMPONENTS]; see `catalogFilter`. */
    private const val CATALOG_SYSTEM_ID_ARGUMENT = "catalogSystemId"
    private const val COMPONENT_IDS_ARGUMENT = "componentIds"
    private const val INCLUDE_ARGUMENT = "include"
    private const val SELECTION_ARGUMENT = "selection"
    private const val VIEWPORT_ARGUMENT = "viewport"
    private const val RENDERER_ARGUMENT = "renderer"
    private const val FRAMES_ARGUMENT = "frames"
    private const val DURATION_MS_ARGUMENT = "durationMs"
    private const val TIMES_ARGUMENT = "times"
    private const val AMBIENT_ARGUMENT = "ambient"
    private const val FORMAT_ARGUMENT = "format"

    /** [VIEW] motion calls one account may make a minute; see `motionLimiter`. */
    const val MOTION_VIEWS_PER_MINUTE = 6

    /** A motion view this slow is logged, as the service's own slow calls are. */
    private const val SLOW_MOTION_VIEW_MILLIS = 5_000L

    /** The export lane's admission refusals ([exportOverloadReason]), as a frame's problem. */
    private val MOTION_OVERLOAD_PROBLEMS =
      listOf(
        "concurrent export limit reached",
        "concurrent export worker limit reached",
        "UI-builder renderer is busy",
      )

    /** The code a motion view over the account's budget answers with. */
    const val MOTION_RATE_LIMITED = "motion_rate_limited"

    /** The argument that asks [VIEW] for the picture's bytes in the reply instead of a link. */
    const val INLINE_ARGUMENT = "inline"

    /** Closed, discriminated DesignHomeV1 schema shared by both mutation arguments. */
    private const val DESIGN_HOME_SCHEMA =
      """{"oneOf":[{"type":"object","properties":{"kind":{"const":"server"},"url":{"type":"string","minLength":1},"designId":{"type":"string","minLength":1}},"required":["kind","url","designId"],"additionalProperties":false},{"type":"object","properties":{"kind":{"const":"repo"},"path":{"type":"string","minLength":1}},"required":["kind","path"],"additionalProperties":false}]}"""

    /** The `statusSemantics` key a catalog declares its platform under; the runtime's own. */
    private const val PLATFORM_KEY = "platform"

    /**
     * Compact: absent lists and pins are omitted. `schema` distinguishes this from the released
     * envelope.
     */
    private val SUMMARY_JSON = Json {
      encodeDefaults = false
      explicitNulls = false
    }

    /**
     * Actions a shared role gets. Editors get the three editing actions; viewers the two reads,
     * including `export` (the exported Kotlin renders what they already see). Neither gets
     * `manageAccess` or `delete`, so being shared with never becomes the power to share on.
     */
    private fun DesignAccessRoleV1.defaultActions(): List<DesignAccessActionV1> =
      when (this) {
        DesignAccessRoleV1.EDITOR ->
          listOf(DesignAccessActionV1.READ, DesignAccessActionV1.WRITE, DesignAccessActionV1.EXPORT)
        DesignAccessRoleV1.VIEWER -> listOf(DesignAccessActionV1.READ, DesignAccessActionV1.EXPORT)
        DesignAccessRoleV1.OWNER -> DesignAccessActionV1.entries
      }

    /** Every tool this class answers to, in the order a session naturally uses them. */
    val TOOL_NAMES =
      listOfNotNull(
        LIST_CATALOGS,
        SEARCH_COMPONENTS,
        LIST_DESIGNS,
        GET_DESIGN,
        PREVIEW_CATALOG_RECOVERY,
        AWAIT_DESIGN,
        CREATE_DESIGN,
        APPLY,
        MOVE_DESIGN_HOME,
        REPLACE_DESIGN_DOCUMENT,
        COPY_DESIGN_INTO,
        EXPORT,
        EXPORT_DOCUMENT.takeIf { RemoteDocumentExportSupport.formats.isNotEmpty() },
        VIEW,
        CHECK_DESIGN,
        SIMULATE_ACTION,
        GUIDELINES_PROMPT,
        DESIGN_ACCESS,
        SHARE_DESIGN,
        RENAME_DESIGN,
        DELETE_DESIGN,
        LIST_TRASH,
        RESTORE_DESIGN,
      ) + ServeUiBuilderHistoryTools.TOOL_NAMES

    /** Kept separate for callers that group native-render capabilities. */
    val NATIVE_TOOL_NAMES = listOf(RENDER_NATIVE)

    /** Stable refusal code returned when the host advertises the tool but cannot compile. */
    const val NATIVE_RENDER_UNAVAILABLE = "NATIVE_RENDER_UNAVAILABLE"

    /** Separate because they exist only where the host's service keeps design branches. */
    val BRANCH_TOOL_NAMES =
      ServeUiBuilderBranchTools.TOOL_NAMES + ServeUiBuilderAlternativeTools.TOOL_NAMES

    /** Separate because it exists only where the host keeps design assets. */
    val ASSET_TOOL_NAMES = listOf(PUT_ASSET)

    /** Separate because they exist only where the host records what a design is for. */
    val LINKS_TOOL_NAMES = listOf(GET_LINKS, SET_LINKS)

    /** Separate because it exists only where the host can open a scratch service. */
    val VALIDATE_TOOL_NAMES = listOf(VALIDATE, RENDER_DESIGN_MATRIX)

    /** Separate because they exist only where the host records review decisions. */
    val REVIEW_TOOL_NAMES =
      listOf(
        RECORD_DECISION,
        AWAIT_DECISION,
        SET_IMPLEMENTATION,
        IMPLEMENTATION_STATUS,
        FIND_DESIGN_FOR_PR,
      )

    /** Separate because they exist only where the host keeps a discussion. */
    val COMMENT_TOOL_NAMES =
      listOf(
        LIST_COMMENTS,
        POST_COMMENT,
        ACKNOWLEDGE_COMMENT,
        REACT_TO_COMMENT,
        RESOLVE_COMMENT_THREAD,
        AWAIT_COMMENTS,
      )

    /**
     * Replies that carry [CommentNoticeV1] when a thread is waiting: moments when the agent is
     * clearly working on this design. Comment tools are excluded since they already return the
     * board.
     */
    val COMMENT_NOTICE_TOOLS =
      setOf(
        GET_DESIGN,
        APPLY,
        MOVE_DESIGN_HOME,
        REPLACE_DESIGN_DOCUMENT,
        COPY_DESIGN_INTO,
        EXPORT,
        RENDER_NATIVE,
        PUT_ASSET,
        AWAIT_DESIGN,
      )

    private const val DEFAULT_DESIGN_PAGE = 50

    /** How long a design watcher waits by default, and the most it may ask for. */
    private const val DEFAULT_DESIGN_WAIT_SECONDS = 25L

    private const val MAX_DESIGN_WAIT_SECONDS = 120L
    private const val MCP_CLIENT_ID = "mcp"
    /** What a links call may carry besides a link: the design it is about, and nothing else. */
    private val LINKS_CALL_KEYS = setOf("designId")

    /** The envelope field carrying the protocol response, and the response's own type tag. */
    private const val RESPONSE_KEY = "response"

    private const val RESPONSE_TYPE_KEY = "type"

    /** `SnapshotResponseV1`'s `@SerialName`: the one response that means "here is the design". */
    private const val SNAPSHOT_RESPONSE_TYPE = "snapshot"

    /** The key [CommentNoticeV1] is spliced onto a reply under. */
    internal const val COMMENTS_NOTICE_KEY = "comments"

    /** The exact pending-discussion count attached to successful [GET_DESIGN] replies. */
    internal const val UNACKNOWLEDGED_COMMENTS_KEY = "unacknowledgedComments"

    /** The key [StoredLinks] is spliced onto a $GET_DESIGN reply under. */
    internal const val LINKS_KEY = "links"

    /** The key a $GET_DESIGN reply repeats the document's recorded home under. */
    internal const val HOME_KEY = "home"

    /**
     * Tool declarations, built with the caller's `tool` helper so they share the surface's shape.
     */
    fun declarations(
      tool: (String, String, String) -> JsonObject,
      native: Boolean = false,
      comments: Boolean = false,
      assets: Boolean = false,
      links: Boolean = false,
      validate: Boolean = false,
      reviews: Boolean = false,
      branches: Boolean = false,
      references: Boolean = false,
      guidelineRecords: Boolean = false,
      watchFacePush: Boolean = false,
      watchFaceValidation: Boolean = false,
      repair: Boolean = false,
      brokenDesignAdmin: Boolean = false,
    ): List<JsonObject> =
      listOfNotNull(
        if (!repair) null
        else
          tool(
            REPAIR_DESIGN,
            "Put back a design of yours that the server cannot read. Such a design fails to " +
              "open with \"stored design cannot be read\" (or is listed but will not open), " +
              "most often because a crash cut its edit journal short. This rereads the files " +
              "already on the server. With `salvageJournal` (the default), it cuts a damaged " +
              "journal back to its last whole record, so it may drop recent edit history, which " +
              "is undo and revisions. The document itself is stored separately and is kept " +
              "whole. Nothing changes unless the result reads. The reply gives the revision the " +
              "design is back at, `droppedJournalBytes`, why it could not be read, and " +
              "`unusableReason` if something else still holds it back (a catalog this server " +
              "does not serve). Only the design's owner may do this, or an agent acting for the " +
              "owner with a grant the owner approved with `ui-builder-repair` (request_access " +
              "with that capability; write and destructive never imply it). An editor or viewer " +
              "cannot, and a design whose owner is unknown stays with the operator.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "salvageJournal":{"type":"boolean","description":"Cut a damaged journal back to its last whole record. Defaults to true; false only rereads the files as they are."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!watchFaceValidation) null
        else
          tool(
            VALIDATE_WATCH_FACE,
            "Check what a watch-face design (a `wff-watchface` catalog design) costs on a " +
              "watch, with Google's own validators: the WFF schema, the memory footprint and " +
              "the Watch Face Push checks a watch runs before it installs a face. Returns " +
              "`passed` and one entry per check with its findings; each finding carries a " +
              "`suggestion` saying what to change. The `memory-footprint` check's `memory` is " +
              "the face's decoded size against `activeLimitBytes` and `ambientLimitBytes`, and " +
              "its `contributors` list the resources that cost the most (pixel size, decoded " +
              "bytes, the size each is drawn at). Keep both modes under their limits: downscale " +
              "an image to the size it is drawn at, and give ambient a dim or reduced variant " +
              "rather than the full-colour one. A bitmap the face names that the design does " +
              "not pin fails `bundle-resources`; pin it with $PUT_ASSET. Validation is " +
              "explicit: nothing else runs it, not an edit, a read or a publish. It runs the " +
              "full packager, so call $VALIDATE_WATCH_FACE when an edit pass is done and " +
              "before $PUBLISH_WATCH_FACE, not after every edit; an unchanged face answers from " +
              "cache. The server runs one validation at a time and limits each account, so a " +
              "busy or rate-limited call answers `${WatchFaceValidation.BUSY}` or " +
              "`${WatchFaceValidation.RATE_LIMITED}` with `retryAfterSeconds`; wait that long. " +
              "The per-edit `$WATCH_FACE_COST_KEY` is the cheap estimate: every $APPLY, " +
              "$REPLACE_DESIGN_DOCUMENT and $PUT_ASSET on a " +
              "watch face already replies with it, an estimate of the " +
              "same budgets (`active` and `ambient` as `usedBytes`, `limitBytes`, " +
              "`percentOfLimit`), the `topContributors` with what to do about each, and the " +
              "estimate's `errors`; read it after each edit and fix what it flags before " +
              "building further. A failing face is a report with `passed: false`, not an error. A host whose " +
              "operator left Google's validators off answers " +
              "`${WatchFaceValidatorAvailability.DISABLED}`.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "revision":{"type":"integer","minimum":0,"description":"The revision to validate. Defaults to the current one."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!watchFacePush) null
        else
          tool(
            PUBLISH_WATCH_FACE,
            "Publish a watch-face design (a `wff-watchface` catalog design) to Wear OS watches, " +
              "or take it off them. `published: true` publishes the design's current revision: " +
              "the server exports its Watch Face Format, builds a signed Watch Face Push APK, " +
              "and lists it to every watch linked to the owner's account (and, for a public " +
              "design, to any watch). Publish again after editing to ship the edit; the " +
              "`version` moves only when the face itself changed. `published: false` stops " +
              "listing it. Only the design's owner may, or a grant the owner approved with " +
              "`ui-builder-publish` (request_access with that capability; write alone never " +
              "implies it). A face the packager refuses is refused " +
              "here with its diagnostics. A public design is listed to every watch on its own, " +
              "from a settled revision; publishing pins the revision, and `visibility: " +
              "private` keeps a public design to the owner's linked watches only" +
              (if (watchFaceValidation) {
                "; run $VALIDATE_WATCH_FACE first, which says per check what to fix and how " +
                  "much of the memory budget the face uses."
              } else "."),
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "published":{"type":"boolean","description":"true to publish the current revision, false to unpublish."},
              "visibility":{"type":"string","enum":["public","private"],"description":"With published: true. public lists it to every watch (the design must be public); private only to the owner's linked watches. Omit to follow the design's own visibility."}
            },"required":["designId","published"],"additionalProperties":false}
            """,
          ),
        tool(
          LIST_CATALOGS,
          "List the component catalogs a UI-builder design can pin to. Start here: a design's " +
            "`catalogPin` must name a revision this server actually serves, and each catalog's " +
            "`catalogPin` here is exactly that. By default a summary of what authoring needs, a " +
            "few KB rather than the whole capability: per component its id, role, traits, " +
            "`slots` as `name[min..max]:accepted|roles` and `properties` as `name:type`, with " +
            "`!` when required and `=a|b` listing the allowed values; per catalog its export " +
            "formats and the modifier vocabulary. `full: true` returns the released " +
            "CatalogsResponseV1 envelope with adapter status, parity and export notes per " +
            "component; `$COMPONENT_IDS_ARGUMENT` narrows either to the components you are " +
            "about to use.",
          """
          {"type":"object","properties":{
            "$FULL_ARGUMENT":{"type":"boolean","description":"The whole CatalogCapabilityV1 per catalog, as the released envelope. Defaults to false."},
            "$COMPONENT_IDS_ARGUMENT":{"type":"array","items":{"type":"string"},"description":"Only these components. Omit for all of them."}
          },"additionalProperties":false}
          """,
        ),
        tool(
          SEARCH_COMPONENTS,
          "Find catalog components by id, display name, Compose symbol, role or trait, e.g. " +
            "`TextField`, `text field`, `OutlinedTextField`, `Button`, `Card`. Case, spaces, " +
            "hyphens, underscores, slashes and camelCase are ignored, and the components the " +
            "query names come first: an exact name, then a prefix, then a name containing it, " +
            "then role and traits. Returns the same summary as $LIST_CATALOGS " +
            "(id, role, traits, slots, properties, and the catalog pin) for only the matches, " +
            "so you don't pay for the whole catalog.",
          """
          {"type":"object","properties":{
            "$QUERY_ARGUMENT":{"type":"string","description":"Text to look for in a component's id, display name, Compose symbol, role or traits."},
            "$CATALOG_ARGUMENT":{"type":"string","description":"Only this catalog system id, e.g. m3-catalog. Omit to search every catalog; an id this server does not serve is an error."},
            "$CATALOG_SYSTEM_ID_ARGUMENT":{"type":"string","description":"The same as `$CATALOG_ARGUMENT`."}
          },"required":["$QUERY_ARGUMENT"],"additionalProperties":false}
          """,
        ),
        tool(
          LIST_DESIGNS,
          "List the UI-builder designs on this server, newest first, with the cursor to continue.",
          """
          {"type":"object","properties":{
            "cursor":{"type":"string","description":"Continue a previous page."},
            "limit":{"type":"integer","description":"Designs per page. Defaults to $DEFAULT_DESIGN_PAGE."}
          },"additionalProperties":false}
          """,
        ),
        tool(
          GET_DESIGN,
          "Read one design: its whole document — nodes, slots, properties, modifiers, state " +
            "variables and catalog pin — plus the revision to quote as `baseRevision` when " +
            "editing it. The catalog the design pins is left out unless `$INCLUDE_CATALOG_ARGUMENT` " +
            "is true: it is the same for every design on the pin, $LIST_CATALOGS serves it, and " +
            "it is most of the bytes. `$HOME_KEY`, at the top of the reply, is where the design " +
            "is canonical (`{kind: server, url, designId}` or `{kind: repo, path}`): edit it " +
            "there. It is absent when none is recorded (a design made before homes existed, or " +
            "on a host with no public origin), and then the canonical home cannot be verified. " +
            "On hosts with design discussions, " +
            "`$UNACKNOWLEDGED_COMMENTS_KEY` is the number of comment threads this actor has not " +
            "acknowledged; a nonzero count also carries the bounded `comments` notice.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "revision":{"type":"integer","description":"A past revision. Omit for the current one."},
            "$INCLUDE_CATALOG_ARGUMENT":{"type":"boolean","description":"Embed the pinned catalog's whole CatalogCapabilityV1 in the snapshot, as the released shape does. Defaults to false."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          PREVIEW_CATALOG_RECOVERY,
          "Dry-run recovery of a design whose stored catalog pin no longer resolves " +
            "(`catalogUnavailable` from $GET_DESIGN). The server selects the exact currently " +
            "served pin for the same catalog system and returns a CatalogUpgradePreviewV1: " +
            "`status` (`ready` or `blocked`), `changes`, `issues`, and the hashes the move is " +
            "checked against. This call never writes. When `status` is `ready` the reply also " +
            "carries `apply`: the complete arguments for $APPLY — send that object as they are " +
            "and the design moves onto the served pin, recorded as a new revision. Assembled by " +
            "hand it is `operations: [{\"type\":\"upgradeCatalog\", sourceCatalogPin, " +
            "targetCatalogPin, sourceDocumentHash, targetDocumentHash, previewDigest}]` with " +
            "`baseRevision` set to the preview's `baseRevision`, where `targetDocumentHash` is " +
            "the preview's `candidateDocumentHash` and the other four are copied by name. A " +
            "`blocked` preview has no `apply`: its error-severity `issues` say what the served " +
            "catalog no longer accepts. The candidate document itself is omitted, since it is " +
            "the whole design again; `includeCandidate: true` returns it.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "$INCLUDE_CANDIDATE_ARGUMENT":{"type":"boolean","description":"Return `preview.candidateDocument`, the whole design as it would be on the served pin. Defaults to false."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          AWAIT_DESIGN,
          "Wait for somebody else to change a design and return what they changed, rather than " +
            "asking again whether they have. Returns the moment a designer in the browser or " +
            "another agent commits an edit, as the same update frame the browser's own live " +
            "socket receives; returns a `timedOut` reply if nothing happens within `waitSeconds`, " +
            "which you answer by calling again with the same cursor. Quote as `afterSequence` the " +
            "`throughSequence` of the delta you last received, or the `lastSequence` of the last " +
            "snapshot; a cursor the server no longer retains is answered with a whole snapshot " +
            "instead of the operations you missed. `waitSeconds: 0` checks without blocking. " +
            "Nothing is lost between calls — the cursor is replayed when you call again — so " +
            "somebody merely looking at the design does not wake you, and only a committed " +
            "change does.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "afterSequence":{"type":"integer","description":"The `lastSequence` you last saw, from $GET_DESIGN or a previous wait."},
            "waitSeconds":{"type":"integer","description":"Up to $MAX_DESIGN_WAIT_SECONDS. Defaults to $DEFAULT_DESIGN_WAIT_SECONDS."},
            "$INCLUDE_CATALOG_ARGUMENT":{"type":"boolean","description":"When the reply is a whole snapshot, embed the pinned catalog in it. Defaults to false."}
          },"required":["designId","afterSequence"],"additionalProperties":false}
          """,
        ),
        tool(
          CREATE_DESIGN,
          "Create a design, either from a whole `document` you supply or by copying an existing " +
            "design named by `fromDesignId`. Copying is usually right: a document's `catalogPin` " +
            "must match a catalog revision this server serves, and a copy carries one that does. " +
            "A `document` whose `home` is an existing design on this server is refused with a " +
            "`$DECISION_SCHEMA` choice to put to the person — or, when your client supports " +
            "form elicitation on this connection, the person is asked in a form and the call " +
            "acts on their answer.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string","description":"The id for the new design."},
            "title":{"type":"string"},
            "document":{"type":"object","description":"A whole DesignDocumentV1."},
            "fromDesignId":{"type":"string","description":"Copy this design's document instead."},
            "visibility":{"type":"string","enum":["private","public"],"description":"Defaults to the server's configured visibility, which is private unless the operator chose public. Public allows anyone with the link to view; editing still requires explicit access."},
            "$INCLUDE_CATALOG_ARGUMENT":{"type":"boolean","description":"Embed the pinned catalog in the returned snapshot. Defaults to false."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          APPLY,
          "Apply design mutations — insertNode, setProperty, deleteNode, moveNode and the rest of " +
            "DesignMutationV1 — as one operation. `baseRevision` is the revision you read; " +
            "the outcome reports conflicts or rejected edits. This " +
            "is how an agent adds a scaffold, fills its slots and sets modifiers. " +
            "Use `setStateVariable` with `name` and `declaration` to add or edit state, " +
            "`removeStateVariable` with `name` to remove unused state, and `setEventBinding` " +
            "with `nodeId`, `event` and an ordered `actions` array to edit behavior. " +
            "An empty actions array removes the event handler. " +
            (if (UiBuilderBuildFeatures.remoteCompose)
              "These are the same edits as Screen > State and Properties > Actions in the browser. "
            else "") +
            "`removeNodeProperty` (or a setProperty whose value is `{\"type\":\"null\"}`) " +
            "unsets the property — the way back after trying one — and is refused, naming the " +
            "node and the field, when the catalog requires it. When somebody has commented on " +
            "the design and you have not acknowledged it, the outcome carries a `comments` " +
            "block naming the threads waiting on you; read it, because it is somebody talking " +
            "about what you are editing. To recover a design whose catalog pin stopped " +
            "resolving, send the `apply` object $PREVIEW_CATALOG_RECOVERY returns: one " +
            "`upgradeCatalog` mutation, alone in its batch, at the preview's `baseRevision`, " +
            "with the preview's `candidateDocumentHash` as its `targetDocumentHash`.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "operationId":{"type":"string","description":"Your id for this operation; makes a retry idempotent."},
            "baseRevision":{"type":"integer","description":"The revision these mutations were written against."},
            "clientId":{"type":"string"},
            "operations":{"type":"array","items":{"type":"object"},"description":"DesignMutationV1 objects. State example: {\"type\":\"setStateVariable\",\"name\":\"expanded\",\"declaration\":{\"type\":\"value\",\"valueType\":\"bool\",\"initialValue\":false,\"nullable\":false,\"persistence\":\"preview\"}}. Event example: {\"type\":\"setEventBinding\",\"nodeId\":\"button\",\"event\":\"click\",\"actions\":[{\"type\":\"toggle\",\"variable\":\"expanded\"}]}. Declare state before binding it in the batch."}
          },"required":["designId","operationId","baseRevision","operations"],"additionalProperties":false}
          """,
        ),
        tool(
          MOVE_DESIGN_HOME,
          "Move a design's canonical home between this server and a repository checkout. This " +
            "changes real authoritative state: quote the exact `baseRevision` and current " +
            "`sourceHome` from $GET_DESIGN, provide a stable `operationId`, and name the new " +
            "`targetHome`. The old server record remains as a retained copy pointing at the new " +
            "home. The reply is an idempotent operation outcome with the new revision; a stale " +
            "revision or changed source home is refused rather than overwriting a concurrent move. " +
            "Unless the person already chose this move, call first with `dryRun: true`: it " +
            "changes nothing and returns the choices to put to them — or, when your client " +
            "supports form elicitation on this connection, asks them in a form and, if they " +
            "choose to move, returns this move's outcome.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "operationId":{"type":"string","description":"Your stable id; makes a retry idempotent."},
            "baseRevision":{"type":"integer","description":"The exact current revision read from the design."},
            "sourceHome":{"description":"The exact current DesignHomeV1, or null when the design is unhomed.","anyOf":[{"type":"null"},$DESIGN_HOME_SCHEMA]},
            "targetHome":$DESIGN_HOME_SCHEMA,
            "dryRun":$DRY_RUN_SCHEMA
          },"required":["designId","operationId","baseRevision","sourceHome","targetHome"],"additionalProperties":false}
          """,
        ),
        tool(
          REPLACE_DESIGN_DOCUMENT,
          "Replace one stored design from a complete DesignDocumentV1 copy — the authoritative " +
            "save-back and re-import operation. The document must name the same design and the " +
            "same canonical home you read from $GET_DESIGN; `baseRevision` must still be current. " +
            "The runtime validates the complete document and quotas, preserves server-owned " +
            "identity, access and creation time, retains the old revision, and broadcasts a " +
            "whole snapshot. Retry with the same `operationId`; never invent a new id after a " +
            "lost response. Unless the person already chose to save back or re-import onto " +
            "this home, call first with `dryRun: true`: it changes nothing and returns the " +
            "choices to put to them — or, when your client supports form elicitation on this " +
            "connection, asks them in a form and returns the outcome of the write they chose.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "operationId":{"type":"string","description":"Your stable id; makes a retry idempotent."},
            "baseRevision":{"type":"integer","description":"The exact current revision being replaced."},
            "document":{"type":"object","description":"The complete replacement DesignDocumentV1, including the existing home."},
            "dryRun":$DRY_RUN_SCHEMA
          },"required":["designId","operationId","baseRevision","document"],"additionalProperties":false}
          """,
        ),
        tool(
          COPY_DESIGN_INTO,
          "Copy one design's content into another design, keeping the target's identity — use " +
            "it to bring work done in a scratch design into the design a person keeps (their " +
            "own home, link and shares), instead of rebuilding it node by node. From the source " +
            "(at `sourceRevision`, default current) it copies the roots, nodes, local " +
            "components, token bindings, asset registry (uploaded pictures are content-" +
            "addressed in the shared asset store, so nothing is re-uploaded) and canvas size; " +
            "the source's state variables are added to the target's, and with " +
            "`keepTargetStateVariables` (default true) a variable both declare keeps the " +
            "target's seeded value. The target keeps its id, title, home, catalog pin, creation " +
            "time, host logic and the rest of its environment. Both designs must use the same " +
            "catalog. Needs read on the source and write on the target; `baseRevision` must " +
            "be the target's current revision, and the old revision is retained, so " +
            "${ServeUiBuilderHistoryTools.RESTORE_REVISION} undoes it. Retry with the same " +
            "`operationId`. `dryRun: true` writes nothing and returns the diff the copy would " +
            "make. The reply is the same envelope $REPLACE_DESIGN_DOCUMENT returns, plus " +
            "`copiedFrom`.",
          """
          {"type":"object","properties":{
            "sourceDesignId":{"type":"string","description":"The design whose content is copied; read as you."},
            "sourceRevision":{"type":"integer","description":"A retained revision of the source; default its current one."},
            "targetDesignId":{"type":"string","description":"The design that receives the content and keeps its identity."},
            "baseRevision":{"type":"integer","description":"The target's exact current revision."},
            "operationId":{"type":"string","description":"Your stable id; makes a retry idempotent."},
            "keepTargetStateVariables":{"type":"boolean","default":true,"description":"Where both designs declare a state variable, keep the target's declaration and seeded value (default). False lets the source's win."},
            "dryRun":{"type":"boolean","description":"Check access and return the diff without writing."}
          },"required":["sourceDesignId","targetDesignId","baseRevision","operationId"],"additionalProperties":false}
          """,
        ),
        tool(
          EXPORT,
          "Export a design. `compose` returns the Kotlin the generator writes, or — when the " +
            "design holds something it cannot express — diagnostics naming each reason. This is " +
            "the same gate the browser's code pane shows, so an agent and a designer get the " +
            "same answer about the same design.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "revision":{"type":"integer"},
            "format":{"type":"string","description":"Defaults to compose. Available formats: ${ExportFormatV1.entries.filter { UiBuilderBuildFeatures.remoteCompose || it.name !in setOf("JSON", "RC") }.joinToString(", ") { it.name.lowercase() }}. Check the catalog exportCapabilities. A watch face's bundle is its Watch Face Format source zip (res/raw/watchface.xml, watch_face_info.xml, AndroidManifest.xml, preview and pinned drawables); the reply lists the entries under bundleFiles, with the text of each XML file."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        if (RemoteDocumentExportSupport.formats.isEmpty()) null
        else
          tool(
            EXPORT_DOCUMENT,
            "Compile supplied DesignDocumentV1 content without saving it or reading an existing design. " +
              "Use an exact catalog pin from ui_builder_list_catalogs. Supports PNG, Remote JSON and RC; " +
              "returns the same artifact and located diagnostics as saved-document export.",
            """
          {"type":"object","properties":{
            "document":{"type":"object","description":"Complete DesignDocumentV1 content, including its catalog pin."},
            "format":{"type":"string","enum":["png","json","rc"]}
          },"required":["document","format"],"additionalProperties":false}
          """,
          ),
        if (!validate) null
        else
          tool(
            VALIDATE,
            "Check a design without saving it: a whole `document`, a stored design by " +
              "`designId`, or `operations` against a stored design exactly as $APPLY would apply " +
              "them. Runs the same checks the real call does — document shape, catalog pin, the " +
              "catalog's own validation, the mutation reducer — and then the Compose export " +
              "gate, which is the list the editor's problems panel shows. Returns " +
              "`{valid, problems:[{severity, source, code, message, nodeId?, field?, " +
              "operationIndex?}]}`; `valid` is false exactly when a problem is an error. Nothing " +
              "is written, no revision moves and nobody watching the design is notified. The " +
              "shapes are published as the resources ${UiBuilderJsonSchemas.DOCUMENT_URI} and " +
              "${UiBuilderJsonSchemas.MUTATION_URI}.",
            """
            {"type":"object","properties":{
              "document":{"type":"object","description":"A whole DesignDocumentV1 to check."},
              "designId":{"type":"string","description":"A stored design to check, or to check `operations` against."},
              "operations":{"type":"array","items":{"type":"object"},"description":"DesignMutationV1 objects to check against `designId`'s current document, as ui_builder_apply takes them."},
              "baseRevision":{"type":"integer","description":"The revision the operations were written against; a stale one is reported as a warning."}
            },"additionalProperties":false}
            """,
          ),
        if (!assets) null
        else
          tool(
            PUT_ASSET,
            "Put a picture behind an `assetKey`, so an `asset/image` node naming that key draws " +
              "it instead of a placeholder. Send the PNG, JPEG, GIF or WebP bytes base64-encoded " +
              "in `$ASSET_BYTES_ARGUMENT`; the server stores them by content digest and pins " +
              "{mediaType, contentDigest, source: uploaded} into the design's `assets` map under " +
              "the key. This moves the design's revision, and the reply carries the new one to " +
              "quote as `baseRevision`. Idempotent by content — the same bytes under the same " +
              "key change nothing. Put the picture first, then insert the `asset/image` node " +
              "with $APPLY: the reducer refuses a key that is neither pinned in the design nor " +
              "in the catalog's own registry. A pinned key whose bytes a lane cannot show " +
              "renders as a visible placeholder, never as an error.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "assetKey":{"type":"string","description":"1 to 64 characters of letters, digits, '.', '_' or '-'; what the node's assetKey property names."},
              "$ASSET_BYTES_ARGUMENT":{"type":"string","description":"The image bytes, base64. At most 1 MiB decoded."}
            },"required":["designId","assetKey","$ASSET_BYTES_ARGUMENT"],"additionalProperties":false}
            """,
          ),
        tool(
          DESIGN_ACCESS,
          "Read who can open a design: its owner, and every actor it has been shared with, each " +
            "with the role and the actions that grant carries. Only the owner may ask — this is " +
            "the answer to \"who else is in here\" and to \"what is the id I must name when " +
            "sharing\".",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          SHARE_DESIGN,
          "Share a design with somebody else, or take that sharing back. `actorId` is the other " +
            "party's actor id as this server spells it — `github:<login>` for a signed-in " +
            "person, `operator` for the token holder, `agent:<fingerprint>` for another agent's " +
            "grant; $DESIGN_ACCESS lists the ones a design already carries. A `viewer` may read " +
            "and export, an `editor` may also change the design, and neither may share it on. " +
            "Only the design's owner may share it, and an agent acting under an approved grant " +
            "shares as the person who approved that grant. Pass visibility instead of actorId to " +
            "choose private or public (read only). Private keeps existing invited collaborators.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "actorId":{"type":"string","description":"Who to share with, e.g. github:octocat."},
            "visibility":{"type":"string","enum":["private","public"],"description":"Change visibility instead of an actor grant. Public is read only. Private keeps invited collaborators."},
            "role":{"type":"string","description":"editor or viewer. Defaults to viewer."},
            "$REVOKE_ARGUMENT":{"type":"boolean","description":"Take this actor's access away instead."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        if (!links) null
        else
          tool(
            GET_LINKS,
            "Read what a design is **for**: the `issue` it was drawn for, the `reference` frame in " +
              "the design tool it reproduces, the `pr` that implemented it, the `thread` it is " +
              "being discussed in, and the `previous` design it continues. Start a session on " +
              "somebody else's design here — it is the brief, and it is what $GET_DESIGN cannot " +
              "tell you. Every field is optional; a reply with none of them means nobody has said " +
              "yet. The record is kept beside the design and is never part of it: no node holds " +
              "it, no export sees it, and writing one does not move the revision. Ancestry rides " +
              "along where there is some: `forkedFrom` / `forks` for a fork made with " +
              "${ServeUiBuilderHistoryTools.FORK_DESIGN}, and `branchOf` / `branches` for a " +
              "design branch and its parent.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!links) null
        else
          tool(
            SET_LINKS,
            "Say what a design is for. **Replaces the whole record**: send every link you want " +
              "kept, and omit one to clear it — so read $GET_LINKS first if you are adding to " +
              "what is already there. `issue`, `reference`, `pr` and `thread` are absolute http " +
              "or https URLs, at most 2 KB each; `previous` is a design id on this host, not a " +
              "URL. Anything else is refused with the reason. Sending an empty record clears it. " +
              "Record the `pr` when you open one for a design you built here: it is what lets " +
              "the next session, and the person who filed the issue, find one from the other.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "issue":{"type":"string","description":"The tracker issue this design is for."},
              "reference":{"type":"string","description":"The frame in the design tool it reproduces."},
              "pr":{"type":"string","description":"The pull request that implemented it."},
              "thread":{"type":"string","description":"A permalink to a discussion held elsewhere, such as a chat thread. It does not replace this server's comments for a server-homed design: keep that discussion on the design."},
              "previous":{"type":"string","description":"The design id on this host that this one continues."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        tool(
          RENAME_DESIGN,
          "Give a design a new title. The title is the one thing about a design nothing else " +
            "could change: it is set at creation, shown in every listing and the editor, and not " +
            "part of any mutation. Anybody who may write the design may rename it. The revision " +
            "does not move — a title is not design content — so `baseRevision` is not needed and " +
            "an edit in flight is unaffected. Not the released envelope: the contract has no " +
            "rename, so the reply is the design's listing entry with its new title.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "title":{"type":"string"}
          },"required":["designId","title"],"additionalProperties":false}
          """,
        ),
        tool(
          DELETE_DESIGN,
          "Delete a design: it moves to the trash with its history, access list, overlay and " +
            "discussion, and is gone from every listing and tool until $RESTORE_DESIGN brings " +
            "it back, which works until `restorableUntilEpochMillis` in the reply (a day). After " +
            "that it is purged for good. Only the owner may delete, or an agent acting for the " +
            "owner: on a design it created itself under its current grant, or on any of the " +
            "owner's designs when the approver also ticked `ui-builder-destructive` — never an " +
            "editor, a viewer, or anybody merely holding a write grant. Without that capability " +
            "a session can clean up the designs it made and nobody else's; ask for it with " +
            "request_access when you are asked to delete existing designs. A trashed id cannot " +
            "be reused until it is restored or purged. Not the released envelope: the contract has no " +
            "delete, so the reply names the design and its restore deadline.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          LIST_TRASH,
          "The designs in the trash that you could restore — ones you deleted, or ones you " +
            "own — most recently deleted first, each with who deleted it and its " +
            "`restorableUntilEpochMillis`. Use it to undo a $DELETE_DESIGN you regret, or to " +
            "check what a cleanup removed. Takes no arguments.",
          """
          {"type":"object","properties":{},"additionalProperties":false}
          """,
        ),
        tool(
          RESTORE_DESIGN,
          "Bring a deleted design back out of the trash exactly as it was: the same revision, " +
            "history, access list, overlay and discussion. Allowed to whoever could have " +
            "deleted it, until its `restorableUntilEpochMillis`; after that it is not found. The " +
            "reply is the design's listing entry.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        if (!comments) null
        else
          tool(
            LIST_COMMENTS,
            "Read the discussion on a design: every thread, where each is pinned — a markup " +
              "stroke, a design node, or a point on the frame — whether it is resolved, and every " +
              "reply under it. `sequence` rises on each change and is the cursor to quote to " +
              "$AWAIT_COMMENTS. Comments are kept beside the design and are never part of it: no " +
              "node holds them and no export sees them. Each thread carries `acknowledgedBy`, so " +
              "you can see what you have already caught up with; say you have read the rest with " +
              "$ACKNOWLEDGE_COMMENT.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!comments) null
        else
          tool(
            POST_COMMENT,
            "Say something on a design — a reply into `threadId`, or a new thread when it is " +
              "omitted. Pin a new thread with `markId` (a stroke on the reference overlay), " +
              "`nodeId` (a node in the design), or `x`/`y` in frame fractions, so the person " +
              "reading it can see what you meant. The comment is attributed to your own grant; " +
              "you cannot post as somebody else.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "threadId":{"type":"string","description":"Reply into this thread. Omit to start one."},
              "body":{"type":"string"},
              "displayName":{"type":"string","description":"The name to show beside your actor id."},
              "markId":{"type":"string","description":"Pin to a markup stroke on the reference."},
              "nodeId":{"type":"string","description":"Pin to a design node."},
              "x":{"type":"number","description":"Pin to a point on the frame, 0..1 across."},
              "y":{"type":"number","description":"Pin to a point on the frame, 0..1 down."}
            },"required":["designId","body"],"additionalProperties":false}
            """,
          ),
        if (!comments) null
        else
          tool(
            RESOLVE_COMMENT_THREAD,
            "Close a comment thread once it is answered, or reopen one by passing " +
              "`resolved: false`. The resolution is attributed to you and is reversible.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "threadId":{"type":"string"},
              "resolved":{"type":"boolean","description":"Defaults to true."}
            },"required":["designId","threadId"],"additionalProperties":false}
            """,
          ),
        if (!comments) null
        else
          tool(
            ACKNOWLEDGE_COMMENT,
            "Say that you have read a comment thread — which is **not** the same as resolving it. " +
              "Resolving claims the question is settled; acknowledging claims only that you have " +
              "seen it, which is the honest thing to say while you are still working on what it " +
              "asked for. Omit `threadId` to acknowledge the whole discussion, which is what you " +
              "mean after reading it with $LIST_COMMENTS. Acknowledgement is per actor, so a " +
              "thread you have read is still waiting for the other people in the design, and it " +
              "is what clears the `comments` block the server puts on your $APPLY, $GET_DESIGN, " +
              "$EXPORT and $PUT_ASSET replies.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "threadId":{"type":"string","description":"One thread. Omit for every thread on the design."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!comments) null
        else
          tool(
            REACT_TO_COMMENT,
            "React to one comment with an emoji, or take the reaction back with `on: false`. The " +
              "lightest thing you can say: 👀 on a comment you have just picked up, 👍 on a fix " +
              "somebody made, where a reply would be noise in a thread a person has to read. " +
              "`commentId` is the `id` of a comment inside a thread, from $LIST_COMMENTS. " +
              "Reacting also acknowledges that thread for you, so it counts as the lightest " +
              "acknowledgement; it says nothing about whether the question is settled.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "commentId":{"type":"string","description":"The comment to react to, from its thread's `comments`."},
              "reaction":{"type":"string","description":"One emoji, at most $MAX_COMMENT_REACTION characters."},
              "on":{"type":"boolean","description":"False takes your reaction back. Defaults to true."}
            },"required":["designId","commentId","reaction"],"additionalProperties":false}
            """,
          ),
        if (!comments) null
        else
          tool(
            AWAIT_COMMENTS,
            "Wait for the discussion to move past `afterSequence` and return it, rather than " +
              "polling for it. Returns as soon as anybody — a designer in the browser or another " +
              "agent — posts, resolves or deletes; returns a `timedOut` reply if nothing happens " +
              "within `waitSeconds`, which you answer by calling again with the same cursor. This " +
              "is how you hold a conversation about a design: post, wait, read, act.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "afterSequence":{"type":"integer","description":"The `sequence` you last saw. 0 for anything at all."},
              "waitSeconds":{"type":"integer","description":"Up to $MAX_COMMENT_WAIT_SECONDS. Defaults to $DEFAULT_COMMENT_WAIT_SECONDS."}
            },"required":["designId","afterSequence"],"additionalProperties":false}
            """,
          ),
        tool(
          RENDER_NATIVE,
          "Compile a design and render it with real Compose on this host, rather than in the " +
            "browser's Wasm canvas — the way to see what a design looks like on Android. " +
            "Returns the first frame, the token the live frame stream is opened with, and the " +
            "design node ids the render is tagged with, so `catalog_get_preview_data` can report each " +
            "node's bounds and a client can put selectable regions over the image. " +
            (if (native) "This host has a native render lane. "
            else
              "This host currently has no native render lane, so calls return a refusal with " +
                "code `$NATIVE_RENDER_UNAVAILABLE` until one is configured. ") +
            "The reply is not an McpResponseEnvelopeV1: the released contract defines no " +
            "request type for a native render.",
          """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "revision":{"type":"integer","description":"A past revision. Omit for the current one."}
            },"required":["designId"],"additionalProperties":false}
            """,
        ),
        tool(
          VIEW,
          "See a design the way a person in the editor sees it: a PNG of the canvas with the " +
            "overlays drawn on — the `selection` outline, the `reference` picture when one is " +
            "attached, the discussion's `comments` pins, and the layout `bounds` — and beside it " +
            "JSON with the revision, each visible node's id and box, each pin's thread and " +
            "position, all in the returned image's pixels. The picture is a short-lived signed " +
            "https link by default; `$INLINE_ARGUMENT: true` puts the bytes in the reply as well. " +
            "The frame is the PNG export (`$RENDERER_ARGUMENT: \"export\"`, the editor's own " +
            "renderer), which reports no node boxes; `$RENDERER_ARGUMENT: \"native\"` draws " +
            "real Compose on a host with a native render lane, reports every node's box so the " +
            "selection can be outlined, and needs the ui-builder-export capability. With no " +
            "`$RENDERER_ARGUMENT`, a non-empty `selection` is drawn on the native frame when the " +
            "host has a lane and the caller the capability, and otherwise on the export with a " +
            "note saying why it is not outlined. A node with no box is reported in `notes`, " +
            "never drawn at a guessed position. " +
            "For a `wff-watchface` design, `$FRAMES_ARGUMENT` (${UiBuilderMotionView.MIN_FRAMES}-" +
            "${UiBuilderMotionView.MAX_FRAMES}) over `$DURATION_MS_ARGUMENT`, or explicit " +
            "`$TIMES_ARGUMENT`, draws the face at several instants instead — use it to check " +
            "motion: a second hand's sweep, a seconds pulse, anything driven by " +
            "`[SECOND_MILLISECOND]`, `[MILLISECOND]` or `[UTC_TIMESTAMP]` — and `$AMBIENT_ARGUMENT: " +
            "true` draws ambient mode (alone: interactive and ambient side by side, to check the " +
            "transition). The reply is one picture, by default a `filmstrip` grid with each frame " +
            "labelled by its UTC time (`$FORMAT_ARGUMENT: \"animated\"` makes an animated PNG), " +
            "and `motion` lists each frame's time, box and hash, with `distinctFrames` saying " +
            "whether anything moved. Frames are drawn by the editor's renderer on unsaved copies, " +
            "at most ${UiBuilderMotionView.MAX_FRAMES} a call and $MOTION_VIEWS_PER_MINUTE calls a " +
            "minute per account; a design that pins `environment.fixedTime` shows that instant in " +
            "every frame. It is an occasional look, not a per-edit check: `watchFaceCost` on each " +
            "edit stays the per-edit cost signal. Not an McpResponseEnvelopeV1.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "revision":{"type":"integer","description":"A past revision. Omit for the current one."},
            "$VIEWPORT_ARGUMENT":{"type":"object","properties":{"width":{"type":"integer","minimum":1,"maximum":${ServeUiBuilderView.MAX_VIEWPORT_PX}},"height":{"type":"integer","minimum":1,"maximum":${ServeUiBuilderView.MAX_VIEWPORT_PX}}},"required":["width","height"],"additionalProperties":false,"description":"Fit the picture inside this many pixels, keeping its aspect ratio. Omit for the render's own size."},
            "$INCLUDE_ARGUMENT":{"type":"array","items":{"type":"string","enum":[${ServeUiBuilderView.INCLUDES.joinToString(",") { "\"$it\"" }}]},"description":"Overlays to draw. Defaults to ${ServeUiBuilderView.DEFAULT_INCLUDES.sorted().joinToString(", ")}; [] draws the bare frame."},
            "$SELECTION_ARGUMENT":{"type":"array","items":{"type":"string"},"description":"Node ids to show as selected."},
            "$RENDERER_ARGUMENT":{"type":"string","enum":["${ServeUiBuilderView.RENDERER_EXPORT}","${ServeUiBuilderView.RENDERER_NATIVE}"],"description":"Defaults to ${ServeUiBuilderView.RENDERER_EXPORT}, or ${ServeUiBuilderView.RENDERER_NATIVE} when a selection is to be outlined and this host and grant can render it."},
            "$INLINE_ARGUMENT":{"type":"boolean","description":"Also return the PNG as an image block. Defaults to false; a host with no public origin always does."},
            "$FRAMES_ARGUMENT":{"type":"integer","minimum":${UiBuilderMotionView.MIN_FRAMES},"maximum":${UiBuilderMotionView.MAX_FRAMES},"description":"wff-watchface only: draw this many frames spread evenly over `$DURATION_MS_ARGUMENT`, starting at the current whole second. Defaults to ${UiBuilderMotionView.DEFAULT_FRAMES} when only `$DURATION_MS_ARGUMENT` is given."},
            "$DURATION_MS_ARGUMENT":{"type":"integer","minimum":1,"maximum":${UiBuilderMotionView.MAX_DURATION_MS},"description":"wff-watchface only: the window the frames cover, in milliseconds. Defaults to ${UiBuilderMotionView.DEFAULT_DURATION_MS}."},
            "$TIMES_ARGUMENT":{"type":"array","items":{"type":"integer","minimum":0},"minItems":${UiBuilderMotionView.MIN_FRAMES},"maxItems":${UiBuilderMotionView.MAX_FRAMES},"description":"wff-watchface only: the exact instants to draw, in epoch milliseconds, instead of `$FRAMES_ARGUMENT` and `$DURATION_MS_ARGUMENT`."},
            "$AMBIENT_ARGUMENT":{"type":"boolean","description":"wff-watchface only: draw the frames in ambient mode, applying the design's `wff/variant mode=AMBIENT` overrides. Alone, draws the interactive and ambient modes side by side."},
            "$FORMAT_ARGUMENT":{"type":"string","enum":[${UiBuilderMotionView.FORMATS.joinToString(",") { "\"$it\"" }}],"description":"With motion frames: `${UiBuilderMotionView.FORMAT_FILMSTRIP}` (default) is one labelled PNG grid, the easiest to read; `${UiBuilderMotionView.FORMAT_ANIMATED}` is an animated PNG."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          CHECK_DESIGN,
          "Check a design before you show it to anybody — one call instead of validate, view and " +
            "an accessibility pass. Runs `$CHECK_SCHEMA` (document shape), `$CHECK_CATALOG` (the " +
            "pinned catalog's validation, the mutation reducer and the Compose export gate — what " +
            "$VALIDATE runs) and `$CHECK_A11Y`: controls with no label, icons and pictures with no " +
            "`contentDescription`, touch targets under 48dp, text and icon contrast under WCAG " +
            "4.5:1 / 3:1, and text in a fixed height that clips at 200% font scale. Check a stored " +
            "design (`designId`, optionally a past `revision`), a whole `document`, or `operations` " +
            "applied to a scratch copy of `designId` exactly as $APPLY would — nothing is saved. " +
            "Returns `summary` first, then `ok`, the counts, and `findings` with the `nodeId` each " +
            "is about, so you can fix them with $APPLY and check again. `$RENDERED_ARGUMENT: true` " +
            "measures touch targets on a native render where the host has one (needs the " +
            "ui-builder-export capability). Contrast against theme roles is resolved with the " +
            "Material 3 baseline scheme, in both the light and the dark theme when a colour " +
            "follows the theme (the finding names the theme that fails), and reported as a " +
            "warning, never an error. `$CHECK_HOST_LOGIC` checks a design's host logic would run " +
            "(it loads, exports `init` and `onAction`, and `init` answers what the design can " +
            "hold); a design without host logic passes it for free. " +
            "`$CHECK_GUIDELINES` runs only when named: a model judges the design against the " +
            "Android design guides (developer.android.com) for its platform and reports each " +
            "broken rule as a warning or note with its source. It uses this host's shared model " +
            "key, so it runs only for the accounts the operator enabled and is reported as " +
            "skipped for everyone else; with `$RENDERED_ARGUMENT: true` the visual rules are " +
            "judged on the native render too.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string","description":"A stored design to check, or to check `operations` against."},
            "revision":{"type":"integer","description":"A past revision of `designId`. Omit for the current one."},
            "document":{"type":"object","description":"A whole DesignDocumentV1 to check instead of a stored design."},
            "operations":{"type":"array","items":{"type":"object"},"description":"DesignMutationV1 objects to apply to a scratch copy of `designId` and check — a dry run."},
            "baseRevision":{"type":"integer","description":"The revision `operations` were written against; a stale one is a warning."},
            "$CHECKS_ARGUMENT":{"type":"array","items":{"type":"string","enum":[${ALL_DESIGN_CHECKS.joinToString(",") { "\"$it\"" }}]},"description":"Which checks to run. Defaults to ${DESIGN_CHECKS.joinToString(", ")}; `$CHECK_GUIDELINES` runs only when named."},
            "$RENDERED_ARGUMENT":{"type":"boolean","description":"Measure touch targets on a native render, and show it to the guidelines model. Exported Kotlin that fails to compile there is an error finding (check `native`). Defaults to false."}
          },"additionalProperties":false}
          """,
        ),
        tool(
          SIMULATE_ACTION,
          "Run a stored design's host logic — the JavaScript in its `hostLogic` that stands in " +
            "for the host feeding it, answering host actions by setting host inputs — headless, " +
            "without a browser: `init`, then each of `actions` in order, as the editor's canvas " +
            "runs it. Each action is `{\"name\": …, \"value\": …}`, exactly what a design's " +
            "host action sends (a value is text, a whole number or a decimal; omit it for none). " +
            "Returns `summary` first, then `ok` and `steps`: for `init` and each action, the " +
            "program's private `state`, every host input's `values` as the canvas would draw " +
            "them, which inputs the step `set`, and the `error` when its answer could not be " +
            "used. A failing step keeps the values before it and the next action is still sent; " +
            "a program that overruns its budget stops the run (`stopped`). Use it to show the " +
            "logic works (a calculator shows 3 after `1 + 2 =`) and to find which key breaks it. " +
            "Nothing is saved. At most ${HostLogicSimulator.MAX_ACTIONS} actions.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "revision":{"type":"integer","description":"A past revision. Omit for the current one."},
            "actions":{"type":"array","maxItems":${HostLogicSimulator.MAX_ACTIONS},"items":{"type":"object","properties":{"name":{"type":"string","description":"The host action's name, as the design sends it."},"value":{"type":["string","number"],"description":"The action's one value: text, a whole number that fits an Int, or a finite decimal. Omit for none."}},"required":["name"],"additionalProperties":false},"description":"Host actions to answer, in order, after init. Omit to run init alone."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        tool(
          GUIDELINES_PROMPT,
          "Read the exact prompt a design-guidelines model is given for a design, before anybody " +
            "spends a key on it: the rules for the design's platform (Android design guidance " +
            "from developer.android.com, each with its source), the fixed system prompt, the user " +
            "message with the design tree and Compose source, the JSON schema the verdicts must " +
            "follow, a sentence on where each part comes from, and the pictures as image blocks — " +
            "a Wear screen on its device (and unrolled when it scrolls), a Wear widget in the " +
            "Samsung and Pixel Watch containers, a phone or tablet design at phone and tablet " +
            "size. It spends no key. Judge it with your own model, then record the verdicts with " +
            "$RECORD_GUIDELINES so the editor and other agents see them. " +
            "`$RENDERED_ARGUMENT: false` leaves out the pictures and source (and the visual " +
            "rules), and needs only read access; otherwise it needs the ui-builder-export " +
            "capability.",
          """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "revision":{"type":"integer","description":"A past revision. Omit for the current one."},
            "$RENDERED_ARGUMENT":{"type":"boolean","description":"Attach native renders and the Compose source. Defaults to true."}
          },"required":["designId"],"additionalProperties":false}
          """,
        ),
        if (!guidelineRecords) null
        else
          tool(
            GET_GUIDELINES,
            "Read a design's latest design-guidelines result, whoever ran it — a person in the " +
              "editor on their own key, $CHECK_DESIGN on this host's key, or an agent that " +
              "recorded verdicts with $RECORD_GUIDELINES. Returns the record (model, revision, " +
              "rules asked, verdicts, `ranBy`), the findings it implies, and `stale: true` when " +
              "the design has changed since it was checked.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!guidelineRecords) null
        else
          tool(
            RECORD_GUIDELINES,
            "Record your own model's verdicts on $GUIDELINES_PROMPT as the design's latest " +
              "design-guidelines result, so the editor's Issues panel and other agents show " +
              "them. Pass the `revision` and rule ids the prompt asked (`rules.asked[].id`), " +
              "and one verdict per rule you answered: `pass`, `fail` or `not_applicable`, with " +
              "`confidence` 0..1, the `nodeIds` it is about and a one-sentence `reason`. " +
              "`ranBy` is taken from your credential. Returns what $GET_GUIDELINES returns.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "revision":{"type":"integer","description":"The revision the prompt was built from."},
              "model":{"type":"string","description":"The model that judged it, e.g. anthropic/claude-haiku-5.5."},
              "rulesVersion":{"type":"integer","description":"The prompt's `rules.version`. Defaults to this host's."},
              "asked":{"type":"array","items":{"type":"string"},"description":"The rule ids the prompt asked."},
              "verdicts":{"type":"array","items":{"type":"object","properties":{
                "ruleId":{"type":"string"},
                "verdict":{"type":"string","enum":["pass","fail","not_applicable"]},
                "confidence":{"type":"number","minimum":0,"maximum":1},
                "nodeIds":{"type":"array","items":{"type":"string"}},
                "reason":{"type":"string"}
              },"required":["ruleId","verdict"],"additionalProperties":false}}
            },"required":["designId","revision","model","asked","verdicts"],"additionalProperties":false}
            """,
          ),
        if (!validate) null
        else
          tool(
            RENDER_DESIGN_MATRIX,
            "See one design on several devices in ONE picture: a contact sheet with a captioned " +
              "cell per device × theme × font scale, plus each cell's device, size and box on the " +
              "sheet. Nothing is saved — the design's environment is swapped on a scratch copy for " +
              "each cell. Name `$DEVICES_ARGUMENT` by preset " +
              "(${UiBuilderDesignMatrix.PRESETS.joinToString(", ") { it.id }}) or as " +
              "{widthDp, heightDp, label?, round?}; or a `$FORM_FACTOR_ARGUMENT` " +
              "(${UiBuilderDesignMatrix.FORM_FACTORS.joinToString(", ")}) for its default set; " +
              "with neither you get the design's own form factor — phone, foldable and tablet for a " +
              "mobile catalog, the round watches for Wear, and for a Wear widget (a " +
              "`widget-container-*` root) its own container in each widget host: Samsung " +
              "round, Pixel Watch squircle and rectangular, at the container's frame. Widget host " +
              "cells are drawn natively in that host when the caller holds ui-builder-export and " +
              "the host has a native lane (`renderer: \"native\"`); otherwise by the editor's " +
              "export, masked to the host's outline. Add `$THEMES_ARGUMENT: [\"light\",\"dark\"]` " +
              "and `$FONT_SCALES_ARGUMENT: [1, 2]` to cross them; at most " +
              "${UiBuilderDesignMatrix.MAX_CELLS} cells. The sheet is a short-lived signed https " +
              "link kept under 3.5 MB, so a chat surface can show it inline; `$INLINE_ARGUMENT: " +
              "true` puts the bytes in the reply as well.",
            """
          {"type":"object","properties":{
            "designId":{"type":"string"},
            "revision":{"type":"integer","description":"A past revision. Omit for the current one."},
            "$DEVICES_ARGUMENT":{"type":"array","items":{"anyOf":[{"type":"string","enum":[${UiBuilderDesignMatrix.PRESETS.joinToString(",") { "\"${it.id}\"" }}]},{"type":"object","properties":{"widthDp":{"type":"integer","minimum":1,"maximum":${UiBuilderDesignMatrix.MAX_DEVICE_DP}},"heightDp":{"type":"integer","minimum":1,"maximum":${UiBuilderDesignMatrix.MAX_DEVICE_DP}},"label":{"type":"string"},"id":{"type":"string"},"formFactor":{"type":"string"},"round":{"type":"boolean"}},"required":["widthDp","heightDp"],"additionalProperties":false}]},"description":"Devices to draw. Omit for the form factor's defaults."},
            "$FORM_FACTOR_ARGUMENT":{"type":"string","enum":[${UiBuilderDesignMatrix.FORM_FACTORS.joinToString(",") { "\"$it\"" }}],"description":"A default device set, instead of `$DEVICES_ARGUMENT`."},
            "$THEMES_ARGUMENT":{"type":"array","items":{"type":"string","enum":["light","dark"]},"description":"Defaults to the design's own theme."},
            "$FONT_SCALES_ARGUMENT":{"type":"array","items":{"type":"number","minimum":$MIN_FONT_SCALE,"maximum":$MAX_FONT_SCALE},"description":"Defaults to the design's own font scale."},
            "$INLINE_ARGUMENT":{"type":"boolean","description":"Also return the PNG as an image block. Defaults to false; a host with no public origin always does."}
          },"required":["designId"],"additionalProperties":false}
          """,
          ),
        if (!reviews) null
        else
          tool(
            RECORD_DECISION,
            "Record a review verdict — `approve` or `reject` — on one revision of a design, with " +
              "an optional note. Kept beside the design, like comments: it never moves the " +
              "revision. Recorded as an agent's decision, so a person waiting with " +
              "$AWAIT_DECISION's default `$FROM_ARGUMENT: \"$FROM_HUMAN\"` is not answered by it. " +
              "Pass your own `decisionId` to make a retry idempotent.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "revision":{"type":"integer","description":"The revision the verdict is about."},
              "verdict":{"type":"string","enum":["approve","reject"]},
              "note":{"type":"string","description":"Why, in a sentence or two."},
              "decisionId":{"type":"string","description":"Your id for this decision; makes a retry idempotent."},
              "displayName":{"type":"string"}
            },"required":["designId","revision","verdict"],"additionalProperties":false}
            """,
          ),
        if (!reviews) null
        else
          tool(
            AWAIT_DECISION,
            "Wait for somebody to approve or reject a design, rather than asking again whether " +
              "they have. Returns as soon as a decision lands after `afterSequence` — by default " +
              "only a person's (`$FROM_ARGUMENT: \"$FROM_HUMAN\"`), on any revision unless you " +
              "name one — or a `timedOut` reply after `waitSeconds`. Every reply carries " +
              "`latest` (the newest matching verdict, new or not) and `approved`, so " +
              "`waitSeconds: 0` is a cheap, idempotent poll for a routine that can only check " +
              "back later; quote the reply's `sequence` as the next `afterSequence`. People " +
              "record theirs over the design's `decisions` HTTP route.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "afterSequence":{"type":"integer","description":"The `sequence` you last saw. 0 for anything at all."},
              "revision":{"type":"integer","description":"Only decisions on this revision."},
              "$FROM_ARGUMENT":{"type":"string","enum":["$FROM_HUMAN","$FROM_ANYONE"],"description":"Whose decisions count. Defaults to $FROM_HUMAN."},
              "waitSeconds":{"type":"integer","description":"Up to $MAX_DECISION_WAIT_SECONDS. Defaults to $DEFAULT_DECISION_WAIT_SECONDS; 0 checks without blocking."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!reviews) null
        else
          tool(
            SET_IMPLEMENTATION,
            "Record the pull request that implements a design: its URL, its `status` " +
              "(draft, open, merged, closed), the design `revision` it implements, and — once you " +
              "have compared the PR's rendered previews with the design — `$PREVIEW_MATCH_ARGUMENT` " +
              "{status: match|mismatch|unknown, evidence: a URL to the comparison, note}. Replaces " +
              "the whole record; pass only `designId` to clear it. Writing the same record again " +
              "changes nothing and wakes nobody. Needs write access to the design.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "pr":{"type":"string","description":"The pull request URL."},
              "status":{"type":"string","enum":[${ServeUiBuilderReviewStore.IMPLEMENTATION_STATUSES.joinToString(",") { "\"$it\"" }}],"description":"Defaults to open."},
              "revision":{"type":"integer","description":"The design revision the PR implements."},
              "$PREVIEW_MATCH_ARGUMENT":{"type":"object","properties":{"status":{"type":"string","enum":[${ServeUiBuilderReviewStore.PREVIEW_MATCH_STATUSES.joinToString(",") { "\"$it\"" }}]},"evidence":{"type":"string"},"note":{"type":"string"}},"required":["status"],"additionalProperties":false}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!reviews) null
        else
          tool(
            IMPLEMENTATION_STATUS,
            "Everything the code side needs to implement a design, in one call: the revision, its " +
              "links (issue, reference, PR, thread), the implementation PR with its status and " +
              "whether its previews were found to match, the latest verdict on this revision, and " +
              "the Compose export with the generator's diagnostics. `summary` says in one line " +
              "whether the PR implements this revision and whether it was approved. " +
              "`$INCLUDE_EXPORT_ARGUMENT: false` leaves the Kotlin out and needs only read access; " +
              "with it the call needs the ui-builder-export capability.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "revision":{"type":"integer","description":"A past revision. Omit for the current one."},
              "$INCLUDE_EXPORT_ARGUMENT":{"type":"boolean","description":"Include the Compose export. Defaults to true."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!reviews && !links) null
        else
          tool(
            FIND_DESIGN_FOR_PR,
            "From a pull request back to the design(s) it implements: every design you can read " +
              "whose implementation record or links name `pr`, with the implementation status " +
              "and revision. Then call $IMPLEMENTATION_STATUS for what the design expects.",
            """
            {"type":"object","properties":{
              "pr":{"type":"string","description":"The pull request URL, exactly as recorded."}
            },"required":["pr"],"additionalProperties":false}
            """,
          ),
        if (!references) null
        else
          tool(
            SET_REFERENCE,
            "Attach the picture a design is being built against — a Figma frame, a screenshot of " +
              "a shipped screen, a mock — as its reference overlay, or `clear` it. The same " +
              "overlay the browser editor's Frame, density and reference panel shows, so a " +
              "person opening the design sees what you attached. Kept beside the design and " +
              "never part of it: no node holds it, no export sees it, the revision does not " +
              "move. Send PNG, JPEG, WebP or SVG bytes in `$REFERENCE_BYTES_ARGUMENT`. For a " +
              "Figma frame, fetch the picture with your Figma tools (a screenshot of the node) " +
              "and pass the frame's URL as `sourceUrl`; this host fetches nothing itself. State " +
              "the export scale as `density` (2 for a Figma 2x export) or in the name " +
              "(`card@2x.png`): without it a screen-shaped picture is read across the frame's " +
              "width and anything else at the design's own density. The reply says what the " +
              "picture is against the frame — size in dp, density, whether it is a screen or a " +
              "region — and whether pixel comparison means anything. Marks drawn in the editor " +
              "are kept; the alignment is reset, as a new picture in the editor does. A " +
              "user-supplied image is stored on this host: say so, and attach it only with " +
              "their permission.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "$REFERENCE_BYTES_ARGUMENT":{"type":"string","description":"The picture, base64. PNG, JPEG, WebP or SVG; at most the host's reference size limit."},
              "name":{"type":"string","description":"What the editor calls it. An `@2x` suffix declares the density."},
              "density":{"type":"number","description":"The picture's pixels per dp, e.g. 2 for a 2x export, 2.625 for a Pixel screenshot."},
              "sourceUrl":{"type":"string","description":"Where it came from, such as the Figma frame URL. Provenance only; never fetched."},
              "clear":{"type":"boolean","description":"Remove the reference, its marks and pieces instead."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
        if (!references) null
        else
          tool(
            COMPARE_REFERENCE,
            "Measure a design against its reference overlay (attach one with $SET_REFERENCE). " +
              "Returns what the picture is against the frame and whether a pixel comparison " +
              "means anything (`facts.pixelComparable` — a 328×56 dp crop stretched over a " +
              "screen is not comparable until measured at its `actual` size); with " +
              "`differences`, the share of pixels that differ and up to eight regions in dp, " +
              "each with the layer it falls in; and for each of `$NODE_IDS_ARGUMENT`, where that " +
              "layer sits in the reference — from a box drawn over it in the editor, or a search " +
              "of the reference's pixels, which for text also reads the font size — with the " +
              "`alignment` that would make it agree (move, size, font size) and the exact " +
              "`operations` to pass to $APPLY. Nothing is written: apply the operations you " +
              "agree with, then compare again and look with $VIEW. Layer matching needs node " +
              "boxes, so `$NODE_IDS_ARGUMENT` measures the native render (an export grant); " +
              "differences alone use the PNG export. Treat `confident: false` as a hint to " +
              "check, not an edit to make.",
            """
            {"type":"object","properties":{
              "designId":{"type":"string"},
              "revision":{"type":"integer","description":"Measure this revision. Defaults to the current one."},
              "differences":{"type":"boolean","description":"Measure where the frame differs. Defaults to true."},
              "$NODE_IDS_ARGUMENT":{"type":"array","items":{"type":"string"},"description":"Layers to match against the reference, each with a proposed alignment."},
              "$FIT_ARGUMENT":{"type":"string","enum":["contain","width","actual"],"description":"How the picture is placed: contained and centred, across the width from the top, or at its own size from the top-left. Defaults to the fit the picture calls for (facts.recommendedFit)."},
              "$RENDERER_ARGUMENT":{"type":"string","enum":["export","native"],"description":"Which render to measure. Defaults to native when $NODE_IDS_ARGUMENT is given, export otherwise."}
            },"required":["designId"],"additionalProperties":false}
            """,
          ),
      ) +
        ServeUiBuilderHistoryTools.declarations(tool) +
        (if (brokenDesignAdmin) ServeUiBuilderBrokenDesignTools.declarations(tool)
        else emptyList()) +
        (if (branches) {
          ServeUiBuilderBranchTools.declarations(tool) +
            ServeUiBuilderAlternativeTools.declarations(tool)
        } else emptyList())
  }
}

/**
 * A renamed design: the listing entry (new title, unchanged revision, permitted actions), a few
 * hundred bytes.
 */
@kotlinx.serialization.Serializable
internal data class DesignRenamedV1(
  val schema: String = "compose-preview/ui-builder-design-renamed/v1",
  val callId: String,
  val design: DesignListItemV1,
)

/**
 * A design, deleted: its id, and until when [ServeUiBuilderMcp.RESTORE_DESIGN] can bring it back
 * (null when it went past the trash, as an unreadable design does).
 */
@kotlinx.serialization.Serializable
internal data class DesignDeletedV1(
  val schema: String = "compose-preview/ui-builder-design-deleted/v1",
  val callId: String,
  val designId: String,
  val deleted: Boolean = true,
  val restorableUntilEpochMillis: Long? = null,
)

/** A design back out of the trash, as the caller now sees it in a listing. */
@kotlinx.serialization.Serializable
internal data class DesignRestoredV1(
  val schema: String = "compose-preview/ui-builder-design-restored/v1",
  val callId: String,
  val design: DesignListItemV1,
)

/** [ServeUiBuilderMcp.LIST_TRASH]'s reply. */
@kotlinx.serialization.Serializable
internal data class TrashV1(
  val schema: String = "compose-preview/ui-builder-trash/v1",
  val callId: String,
  val designs: List<TrashedDesignV1>,
)

/** One trashed design on the wire. */
@kotlinx.serialization.Serializable
internal data class TrashedDesignV1(
  val designId: String,
  val title: String,
  val ownerActorId: String,
  val trashedAtEpochMillis: Long,
  val trashedByActorId: String,
  val restorableUntilEpochMillis: Long,
) {
  companion object {
    fun of(design: UiBuilderTrashedDesign): TrashedDesignV1 =
      TrashedDesignV1(
        designId = design.designId,
        title = design.title,
        ownerActorId = design.ownerActorId,
        trashedAtEpochMillis = design.trashedAtEpochMillis,
        trashedByActorId = design.trashedByActorId,
        restorableUntilEpochMillis = design.restorableUntilEpochMillis,
      )
  }
}

/**
 * What authoring needs to know about this host's catalogs, the default
 * [ServeUiBuilderMcp.LIST_CATALOGS] projection of `CatalogCapabilityV1`. Adapter status, SVG
 * parity, export notes and shelving are one `full: true` away.
 */
@OptIn(ExperimentalSerializationApi::class)
@kotlinx.serialization.Serializable
internal data class CatalogSummaryReplyV1(
  @EncodeDefault val schema: String = "compose-preview/ui-builder-catalog-summary/v1",
  val callId: String,
  val catalogs: List<CatalogSummaryV1>,
)

@kotlinx.serialization.Serializable
internal data class CatalogSummaryV1(
  val systemId: String,
  val platform: String? = null,
  /**
   * The exact pin a document must carry to resolve to this catalog. Absent if the host cannot say.
   */
  val catalogPin: CatalogReferenceV1? = null,
  val exportCapabilities: ExportCapabilitiesV1 = ExportCapabilitiesV1.Builder().build(),
  /**
   * Every modifier type any component here accepts, listed once; per-component sets were most of
   * the summary's bytes, and an unaccepted modifier is refused by name.
   */
  val modifiers: List<String> = emptyList(),
  val components: List<ComponentSummaryV1> = emptyList(),
)

/**
 * A component as a table row. [properties] are `name:type` with `!` when required and `=a|b|c` when
 * restricted; [slots] are the name, cardinality `min..max` in square brackets (`*` unbounded), then
 * `:role|trait|…`.
 */
@kotlinx.serialization.Serializable
internal data class ComponentSummaryV1(
  val id: String,
  val role: String,
  val traits: List<String> = emptyList(),
  val slots: List<String> = emptyList(),
  val properties: List<String> = emptyList(),
)

/** Above this an XML entry is listed by size only, so one large face cannot swamp the reply. */
private const val MAX_BUNDLE_TEXT_BYTES = 256 * 1024
private const val MAX_BUNDLE_ENTRIES = 4096
private const val MAX_BUNDLE_UNCOMPRESSED_BYTES = 256L * 1024 * 1024
private const val MAX_BUNDLE_RATIO = 200L
/** Small archives of very compressible XML legitimately exceed the ratio; bombs do not fit here. */
private const val MIN_BUNDLE_INFLATE_BUDGET = 16L * 1024 * 1024

/** The entries of a zip as `{path, sizeBytes, text?}`, `text` for the XML files. */
/**
 * The entries of a bundle export's archive: each file's path and size, plus the text of its XML
 * files up to [MAX_BUNDLE_TEXT_BYTES]. The archive is the exporter's, but it carries user-authored
 * content, so the read is bounded like any untrusted zip: at most [MAX_BUNDLE_ENTRIES] files, at
 * most [MAX_BUNDLE_UNCOMPRESSED_BYTES] inflated in total and at most [MAX_BUNDLE_RATIO] times the
 * archive's own size (never under 16 MiB, so a small archive of plain XML is not mistaken for a
 * bomb). Only an XML file's text is held in memory; other files are counted, not buffered. A breach
 * throws, and the caller drops the listing rather than the export.
 */
internal fun bundleEntries(zip: ByteArray): JsonArray {
  val budget =
    (zip.size.toLong() * MAX_BUNDLE_RATIO).coerceIn(
      MIN_BUNDLE_INFLATE_BUDGET,
      MAX_BUNDLE_UNCOMPRESSED_BYTES,
    )
  var inflated = 0L
  val buffer = ByteArray(8192)
  return JsonArray(
    buildList {
      java.util.zip.ZipInputStream(zip.inputStream()).use { input ->
        while (true) {
          val entry = input.nextEntry ?: break
          if (entry.isDirectory) continue
          check(size < MAX_BUNDLE_ENTRIES) { "bundle has more than $MAX_BUNDLE_ENTRIES entries" }
          val text =
            if (entry.name.endsWith(".xml")) input.readNBytes(MAX_BUNDLE_TEXT_BYTES + 1)
            else ByteArray(0)
          var entryBytes = text.size.toLong()
          inflated += text.size
          while (inflated <= budget) {
            val read = input.read(buffer)
            if (read < 0) break
            entryBytes += read
            inflated += read
          }
          check(inflated <= budget) { "bundle inflates past $budget bytes" }
          add(
            buildJsonObject {
              put("path", entry.name)
              put("sizeBytes", entryBytes)
              if (text.isNotEmpty() && entryBytes <= MAX_BUNDLE_TEXT_BYTES) {
                put("text", text.toString(Charsets.UTF_8))
              }
            },
          )
        }
      }
    },
  )
}

/**
 * The same JSON with every embedded `ServiceSnapshotV1`'s `catalog` removed. A snapshot is
 * recognised by `designId`, `state` and `retainedFromSequence`, so a node property named `catalog`
 * is left alone.
 */
/** An export artifact's content as text: UTF-8 as it is, base64 decoded. Null when empty. */
private fun ExportArtifactV1.text(): String? =
  when (encoding) {
    ExportEncodingV1.UTF8 -> content
    ExportEncodingV1.BASE64 ->
      runCatching { String(java.util.Base64.getDecoder().decode(content), Charsets.UTF_8) }
        .getOrNull()
  }?.takeIf { it.isNotBlank() }

private fun JsonElement.withoutCatalog(): JsonElement =
  when (this) {
    is JsonObject -> {
      val isSnapshot =
        "catalog" in this && "designId" in this && "state" in this && "retainedFromSequence" in this
      JsonObject(
        entries
          .filterNot { (key, _) -> isSnapshot && key == "catalog" }
          .associate { (key, value) -> key to value.withoutCatalog() },
      )
    }
    is JsonArray -> JsonArray(map { it.withoutCatalog() })
    else -> this
  }

/**
 * Nothing was said within the wait; a distinct shape (like the HTTP watch's 204) so it isn't read
 * as an emptied discussion.
 */
@kotlinx.serialization.Serializable
internal data class CommentWaitTimeoutV1(
  val schema: String = "compose-preview/ui-builder-comment-wait/v1",
  val designId: String,
  val timedOut: Boolean = true,
  /** Echoed back, so a caller that loops can pass the same cursor without tracking it itself. */
  val afterSequence: Long,
)

/**
 * Whether this update changes the design past the caller's cursor. A snapshot always does (the
 * caller must resync); a delta only if non-empty; presence never does (ephemeral chrome); an
 * outcome is an acknowledgement, with the edit arriving as its own delta.
 */
private fun UiBuilderServiceUpdate.movesTheDocument(afterSequence: Long): Boolean =
  when (this) {
    is UiBuilderServiceUpdate.Snapshot -> true
    is UiBuilderServiceUpdate.Delta -> delta.throughSequence > afterSequence
    is UiBuilderServiceUpdate.Presence,
    is UiBuilderServiceUpdate.Outcome -> false
  }

/**
 * Nobody changed the design within the wait; distinct from an empty delta, like
 * [CommentWaitTimeoutV1].
 */
@kotlinx.serialization.Serializable
internal data class DesignWaitTimeoutV1(
  val schema: String = "compose-preview/ui-builder-design-wait/v1",
  val designId: String,
  val timedOut: Boolean = true,
  /** Echoed back, so a caller that loops can pass the same cursor without tracking it itself. */
  val afterSequence: Long,
)

/** Why the guidelines check cannot run on this host's key: no lane at all. */
internal const val GUIDELINES_NO_MODEL = "this host has no guidelines model configured"

/** Why the guidelines check cannot run on this host's key for this account. */
internal const val GUIDELINES_NOT_ENABLED =
  "the guidelines check runs on this host's shared model key and is not enabled for this " +
    "account; ask the operator to add you, or run it in the editor with your own OpenRouter key"

/**
 * The Remote Compose profile a design targets, as guideline rules name it (`wear-widgets`,
 * `launcher-widgets-v6`/`-v7`, `androidx`, optional `+experimental`): the design's own
 * `remoteProfile`, else its kind's default. Null for non-Remote-Compose designs.
 */
internal suspend fun remoteProfileOf(
  document: DesignDocumentV1,
  encoded: JsonObject,
  catalogPlatform: suspend () -> String?,
): String? {
  document.environment.remoteProfile?.let { stated ->
    val target =
      UI_BUILDER_JSON.encodeToJsonElement(RemoteProfileTargetV1.serializer(), stated.target)
        .jsonPrimitive
        .content
    return if (stated.experimental) "$target+experimental" else target
  }
  val roots = (encoded["roots"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
  val rootComponent = roots?.singleOrNull()?.let { document.nodes[it]?.componentId }
  return when {
    rootComponent in WEAR_WIDGET_CONTAINER_IDS -> REMOTE_PROFILE_WEAR_WIDGETS
    rootComponent == LauncherWidgetCodeExporter.ROOT -> REMOTE_PROFILE_LAUNCHER_V6
    catalogPlatform() == REMOTE_COMPOSE_PLATFORM -> REMOTE_PROFILE_ANDROIDX
    else -> null
  }
}

internal const val REMOTE_PROFILE_WEAR_WIDGETS = "wear-widgets"
internal const val REMOTE_PROFILE_LAUNCHER_V6 = "launcher-widgets-v6"
internal const val REMOTE_PROFILE_ANDROIDX = "androidx"
private const val REMOTE_COMPOSE_PLATFORM = "remote-compose"

/** What makes two concurrent guidelines checks the same check. */
internal data class GuidelinesCheckKey(
  val designId: String,
  val revision: Long,
  val withRenders: Boolean,
  val actorId: String,
)

/**
 * Runs one check per [GuidelinesCheckKey] at a time; a matching request waits for the running one
 * instead of spending the key again. Different callers or render modes run separately.
 */
internal class GuidelinesCheckCoalescer<T> {
  private val inFlight =
    java.util.concurrent.ConcurrentHashMap<GuidelinesCheckKey, CompletableDeferred<T>>()

  suspend fun run(key: GuidelinesCheckKey, block: suspend () -> T): T {
    val mine = CompletableDeferred<T>()
    val running = inFlight.putIfAbsent(key, mine)
    if (running != null) return running.await()
    try {
      val result = block()
      mine.complete(result)
      return result
    } catch (thrown: Throwable) {
      mine.completeExceptionally(thrown)
      throw thrown
    } finally {
      inFlight.remove(key, mine)
    }
  }
}

/**
 * A preview envelope's `response` without `preview.candidateDocument`; see
 * `previewCatalogRecovery`.
 */
private fun JsonElement.withoutCandidate(): JsonElement {
  val response = this as? JsonObject ?: return this
  val preview = response["preview"] as? JsonObject ?: return this
  return JsonObject(response + ("preview" to JsonObject(preview - "candidateDocument")))
}

/**
 * The [ServeUiBuilderMcp.APPLY] arguments that make a READY recovery [preview]'s move, or null for
 * any other preview. The same command the automatic recovery pass sends
 * ([ServeUiBuilderCatalogRecovery.recoveryCommand]) under its own operation id, so an agent's retry
 * is idempotent and never collides with the pass. The actor is filled from the grant, as
 * [ServeUiBuilderMcp.APPLY] always does.
 */
internal fun catalogRecoveryApplyArguments(
  preview: ee.schimke.composeai.uibuilder.protocol.CatalogUpgradePreviewV1,
): JsonObject? {
  val command =
    with(ServeUiBuilderCatalogRecovery.Companion) {
      preview.recoveryCommand(ServeUiBuilderCatalogRecovery.ACTOR_ID)
    } ?: return null
  return buildJsonObject {
    put("designId", command.designId)
    put("operationId", "catalog-upgrade:${preview.previewDigest}")
    put("baseRevision", command.baseRevision)
    put(
      "operations",
      JsonArray(
        command.operations.map {
          UI_BUILDER_JSON.encodeToJsonElement(DesignMutationV1.serializer(), it)
        },
      ),
    )
  }
}

/**
 * [ServeUiBuilderMcp.REPAIR_DESIGN]'s reply: the design is back at [revision]. [previousReason] is
 * why it could not be read; [unusableReason] is what still holds it back, if anything.
 */
@kotlinx.serialization.Serializable
internal data class RepairedDesignReply(
  val designId: String,
  val revision: Long,
  val droppedJournalBytes: Long,
  val previousReason: String? = null,
  val unusableReason: String? = null,
)
