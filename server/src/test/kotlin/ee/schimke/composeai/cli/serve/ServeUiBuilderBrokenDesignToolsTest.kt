package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.agentgrants.AgentGrantScope
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminDesignSummary
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminPort
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminRepair
import ee.schimke.composeai.uibuilder.service.UiBuilderAdminRestore
import ee.schimke.composeai.uibuilder.service.UiBuilderDesignBackup
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceError
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import java.io.Closeable
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The broken-design tools: a configured UI-builder administrator, or an agent with a grant one
 * approved with `ui-builder-admin-repair`, repairs or deletes any design the host cannot serve —
 * and nothing else, so a working design is out of reach however the caller is authorized.
 */
val ServeUiBuilderBrokenDesignToolsTest by testSuite {
  testFixture {
    object {
      val unusedService =
        object : UiBuilderServicePort {
          override suspend fun execute(call: UiBuilderServiceCall): UiBuilderServiceResponse =
            UiBuilderServiceResponse.Error(
              UiBuilderServiceError(ServiceErrorCodeV1.NOT_FOUND, "not here"),
            )

          override fun subscribe(
            call: UiBuilderSubscriptionCall,
            listener: (UiBuilderServiceUpdate) -> Unit,
          ): Closeable = error("unused")
        }

      fun mcp(admin: FakeAdmin) =
        ServeUiBuilderMcp(
          unusedService,
          brokenDesignAdmin = ServeUiBuilderAdmin(admin, onLog = {}),
          isUiBuilderAdministrator = { it == ADMIN },
        )

      fun call(
        mcp: ServeUiBuilderMcp,
        tool: String,
        args: String,
        administrator: String?,
      ): Result<String> = runBlocking {
        runCatching {
          mcp.call(
            tool,
            Json.parseToJsonElement(args).jsonObject,
            AuthenticatedUiBuilderActor("agent:fingerprint", administrator),
            callId = "t",
            brokenDesignAdministrator = { administrator },
          )
        }
      }
    }
  }
    .asContextForEach {
      test("the tools exist only where an admin service is wired, gated as read and write") {
        val with = mcp(FakeAdmin())
        assertEquals(
          UiBuilderRouteCapability.READ,
          with.capabilityFor(ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS),
        )
        assertEquals(
          UiBuilderRouteCapability.WRITE,
          with.capabilityFor(ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN),
        )
        assertEquals(
          UiBuilderRouteCapability.WRITE,
          with.capabilityFor(ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN),
        )
        val without = ServeUiBuilderMcp(unusedService)
        ServeUiBuilderBrokenDesignTools.TOOL_NAMES.forEach { assertNull(without.capabilityFor(it)) }
        val names = { declared: Boolean ->
          ServeUiBuilderMcp.declarations(
              { name, _, _ -> buildJsonObject { put("name", JsonPrimitive(name)) } },
              brokenDesignAdmin = declared,
            )
            .map { it["name"]!!.jsonPrimitive.content }
        }
        assertTrue(names(true).containsAll(ServeUiBuilderBrokenDesignTools.TOOL_NAMES))
        assertTrue(names(false).none { it in ServeUiBuilderBrokenDesignTools.TOOL_NAMES })
      }

      test("only an administrator, or a grant one approved, reaches them") {
        val admin = FakeAdmin()
        val mcp = mcp(admin)
        // No admin-repair capability on the grant: the authorization yields no administrator.
        val noGrant =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN,
            """{"designId":"torn"}""",
            null,
          )
        assertContains(noGrant.refusal, "ADMIN_REPAIR_GRANT_REQUIRED")
        // The capability, approved by someone who is not an administrator.
        val notAdmin =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN,
            """{"designId":"torn"}""",
            "github:someone",
          )
        assertContains(notAdmin.refusal, "ADMIN_REPAIR_GRANT_REQUIRED")
        assertEquals(emptyList(), admin.deleted, "refused before anything was asked of the host")
      }

      test("a working design is answered as not found, never read, repaired or deleted") {
        val admin = FakeAdmin()
        val mcp = mcp(admin)
        listOf(
            ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS to
              """{"designId":"fine","includeDocument":true}""",
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN to
              """{"designId":"fine","document":{"id":"fine"}}""",
            ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN to """{"designId":"fine"}""",
            ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN to """{"designId":"missing"}""",
          )
          .forEach { (tool, args) ->
            assertContains(call(mcp, tool, args, ADMIN).refusal, "NOT_BROKEN")
          }
        assertEquals(emptyList(), admin.deleted)
        assertEquals(emptyList(), admin.repaired)
        assertEquals(emptyList(), admin.restored)
      }

      test("lists every broken design, with the document of one that reads") {
        val mcp = mcp(FakeAdmin())
        val all =
          Json.parseToJsonElement(
              call(mcp, ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS, "{}", ADMIN)
                .getOrThrow(),
            )
            .jsonObject
        val rows = all["designs"]!!.jsonArray.map { it.jsonObject }
        assertEquals(
          listOf("outgrown", "torn"),
          rows.map { it["designId"]!!.jsonPrimitive.content },
        )
        assertEquals("false", rows[0]["unreadable"].toString())
        assertEquals("true", rows[1]["unreadable"].toString())
        assertEquals("\"$OPERATOR\"", rows[0]["ownerActorId"].toString())
        assertNull(rows[1]["ownerActorId"], "an unreadable design has no owner to report")

        val one =
          Json.parseToJsonElement(
              call(
                  mcp,
                  ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS,
                  """{"designId":"outgrown","includeDocument":true}""",
                  ADMIN,
                )
                .getOrThrow(),
            )
            .jsonObject
        assertEquals(OUTGROWN_DOCUMENT, one["document"].toString())
      }

      test("repairs an unreadable design by salvage, and one that reads from a document") {
        val admin = FakeAdmin()
        val mcp = mcp(admin)
        val withDocument =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"torn","document":{"id":"torn"}}""",
            ADMIN,
          )
        assertContains(withDocument.refusal, "no document to replace")

        val torn =
          Json.parseToJsonElement(
              call(
                  mcp,
                  ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
                  """{"designId":"torn"}""",
                  ADMIN,
                )
                .getOrThrow(),
            )
            .jsonObject
        assertEquals("9", torn["revision"].toString())
        assertEquals("4137", torn["droppedJournalBytes"].toString())
        assertEquals(listOf("torn" to true), admin.restored, "salvage is the default")

        val noDocument =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"outgrown"}""",
            ADMIN,
          )
        assertContains(noDocument.refusal, "Pass `catalogPin`")
        call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"outgrown","document":{"id":"outgrown"}}""",
            ADMIN,
          )
          .getOrThrow()
        assertEquals(listOf("{\"id\":\"outgrown\"}"), admin.repaired)
      }

      test("lists a broken design's backups and restores one only over unreadable files") {
        val admin = FakeAdmin()
        val mcp = mcp(admin)
        val listed =
          Json.parseToJsonElement(
              call(mcp, ServeUiBuilderBrokenDesignTools.LIST_BROKEN_DESIGNS, "{}", ADMIN)
                .getOrThrow(),
            )
            .jsonObject
        val torn =
          listed["designs"]!!.jsonArray.single {
            it.jsonObject["designId"]!!.jsonPrimitive.content == "torn"
          }
        assertEquals(
          "2026-12-17",
          torn.jsonObject["backups"]!!.jsonArray.single().jsonObject["day"]!!.jsonPrimitive.content,
        )

        val outgrown =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"outgrown","backupDay":"2026-12-17"}""",
            ADMIN,
          )
        assertContains(outgrown.refusal, "a backup does not replace them")
        val both =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"torn","backupDay":"2026-12-17","document":{"id":"torn"}}""",
            ADMIN,
          )
        assertContains(both.refusal, "at most one of")

        val restored =
          Json.parseToJsonElement(
              call(
                  mcp,
                  ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
                  """{"designId":"torn","backupDay":"2026-12-17"}""",
                  ADMIN,
                )
                .getOrThrow(),
            )
            .jsonObject
        assertEquals("7", restored["revision"].toString())
        assertContains(restored["summary"]!!.jsonPrimitive.content, "from its backup of 2026-12-17")
        assertEquals(listOf("torn" to "2026-12-17"), admin.restoredBackups)
        assertEquals(emptyList(), admin.restored, "a backup restore is not a salvage")
      }

      test("repins the stored document on the server, changing nothing else") {
        val admin = FakeAdmin()
        val mcp = mcp(admin)
        val served = """{"systemId":"ha-cards","catalogRevision":"sha256:new"}"""
        val both =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"outgrown","document":{"id":"outgrown"},"catalogPin":$served}""",
            ADMIN,
          )
        assertContains(both.refusal, "at most one of")
        val otherCatalog =
          call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"outgrown","catalogPin":{"systemId":"m3-catalog","catalogRevision":"sha256:x"}}""",
            ADMIN,
          )
        assertContains(otherCatalog.refusal, "never to another catalog")
        assertEquals(emptyList(), admin.repaired)

        call(
            mcp,
            ServeUiBuilderBrokenDesignTools.ADMIN_REPAIR_DESIGN,
            """{"designId":"outgrown","catalogPin":$served}""",
            ADMIN,
          )
          .getOrThrow()
        val repaired = Json.parseToJsonElement(admin.repaired.single()).jsonObject
        assertEquals(Json.parseToJsonElement(served), repaired["catalogPin"])
        assertEquals(
          Json.parseToJsonElement(OUTGROWN_DOCUMENT).jsonObject - "catalogPin",
          repaired - "catalogPin",
          "only the pin changes",
        )
      }

      test("deletes a broken design for good, whoever owns it") {
        val admin = FakeAdmin()
        val reply =
          call(
              mcp(admin),
              ServeUiBuilderBrokenDesignTools.ADMIN_DELETE_DESIGN,
              """{"designId":"torn"}""",
              ADMIN,
            )
            .getOrThrow()
        assertContains(reply, "deleted for good")
        assertEquals(listOf("torn"), admin.deleted)
      }

      test("the grant names the approver only with ui-builder-admin-repair") {
        val with =
          UiBuilderAuthorizationDecision.Authorized(
            "agent:fingerprint",
            ADMIN,
            mayAdminRepairForPrincipal = true,
          )
        assertEquals(ADMIN, with.brokenDesignAdministrator())
        assertNull(with.copy(mayAdminRepairForPrincipal = false).brokenDesignAdministrator())
        // A person in their own session administers as themselves; an anonymous or agent one never.
        assertEquals(
          ADMIN,
          UiBuilderAuthorizationDecision.Authorized(ADMIN).brokenDesignAdministrator(),
        )
        assertNull(
          UiBuilderAuthorizationDecision.Authorized("agent:fingerprint")
            .brokenDesignAdministrator(),
        )
      }

      test("only a ui-builder administrator may approve ui-builder-admin-repair") {
        val offered =
          setOf(
            AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR,
            AgentGrantCapability.UI_BUILDER_REPAIR,
          )
        val collaborator =
          ServeAgentGrants.Approver.github(
            "someone",
            repositoryAccess = true,
            storeCeiling = AgentGrantScope.PREVIEW,
            storeCapabilities = offered,
          )
        assertFalse(AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR in collaborator.capabilityCeiling)
        assertTrue(AgentGrantCapability.UI_BUILDER_REPAIR in collaborator.capabilityCeiling)
        val administrator =
          ServeAgentGrants.Approver.github(
            "yschimke",
            repositoryAccess = true,
            storeCeiling = AgentGrantScope.PREVIEW,
            storeCapabilities = offered,
            administersUiBuilder = true,
          )
        assertTrue(AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR in administrator.capabilityCeiling)
        // Administering the builder does not depend on the sign-in repository.
        assertTrue(
          AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR in
            ServeAgentGrants.Approver.github(
                "yschimke",
                repositoryAccess = false,
                storeCeiling = AgentGrantScope.PREVIEW,
                storeCapabilities = offered,
                opensUiBuilder = true,
                administersUiBuilder = true,
              )
              .capabilityCeiling,
        )
        assertFalse(
          AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR in
            ServeAgentGrants.Approver.operator(AgentGrantScope.PREVIEW, offered).capabilityCeiling,
        )
        assertFalse(
          AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR in
            ServeAgentGrants.Approver.github(
                "visitor",
                repositoryAccess = false,
                storeCeiling = AgentGrantScope.PREVIEW,
                storeCapabilities = offered,
                opensUiBuilder = true,
              )
              .capabilityCeiling,
        )
      }
    }
}

/** `torn` is unreadable with no header, `outgrown` reads but its catalog is gone, `fine` opens. */
private class FakeAdmin : UiBuilderAdminPort {
  val unusable =
    mutableMapOf(
      "torn" to "journal-1.jsonl is 36344 bytes; the header commits to 40481",
      "outgrown" to "catalog unavailable for stored design outgrown",
    )
  val deleted = mutableListOf<String>()
  val restored = mutableListOf<Pair<String, Boolean>>()
  val repaired = mutableListOf<String>()

  override fun adminListDesigns(): List<UiBuilderAdminDesignSummary> =
    listOf("outgrown", "fine").map {
      UiBuilderAdminDesignSummary(
        designId = it,
        title = it.uppercase(),
        revision = 4,
        catalogPin = CatalogReferenceV1("ha-cards", "sha256:old", "candidate", "candidate"),
        ownerActorId = OPERATOR,
        collaborators = 0,
        createdAtEpochMillis = 0,
        updatedAtEpochMillis = 0,
        activeSubscribers = 0,
      )
    }

  override fun adminDeleteDesign(designId: String): Boolean {
    deleted += designId
    return unusable.remove(designId) != null || designId == "fine"
  }

  override fun adminUnusableDesigns(): Map<String, String> = unusable.toMap()

  override fun adminUnreadableDesigns(): Set<String> =
    setOf("torn").filter { it in unusable }.toSet()

  override fun adminDesignDocument(designId: String): String? =
    when (designId) {
      "outgrown" -> OUTGROWN_DOCUMENT
      "fine" -> """{"id":"fine"}"""
      else -> null
    }

  override fun adminRepairDesign(designId: String, documentJson: String): UiBuilderAdminRepair {
    repaired += documentJson
    unusable.remove(designId)
    return UiBuilderAdminRepair.Repaired(designId, 5, "catalog unavailable")
  }

  override fun adminRestoreStoredDesign(
    designId: String,
    files: Map<String, ByteArray>?,
    salvageJournal: Boolean,
  ): UiBuilderAdminRestore {
    restored += designId to salvageJournal
    unusable.remove(designId)
    return UiBuilderAdminRestore.Restored(designId, 9, 4137, "journal cut", null)
  }

  val restoredBackups = mutableListOf<Pair<String, String>>()

  override fun adminDesignBackups(designId: String): List<UiBuilderDesignBackup> =
    if (designId == "torn") listOf(UiBuilderDesignBackup("2026-12-17", 7, 0, 1_024))
    else emptyList()

  override fun adminRestoreDesignBackup(designId: String, day: String): UiBuilderAdminRestore {
    restoredBackups += designId to day
    unusable.remove(designId)
    return UiBuilderAdminRestore.Restored(designId, 7, 0, "journal cut", null)
  }
}

private const val ADMIN = "github:yschimke"

private const val OPERATOR = "operator"

private const val OUTGROWN_DOCUMENT =
  """{"id":"outgrown","catalogPin":{"systemId":"ha-cards","catalogRevision":"sha256:old"},""" +
    """"nodes":{"root":{"id":"root"}}}"""

private val Result<String>.refusal: String
  get() = exceptionOrNull()?.message.orEmpty()
