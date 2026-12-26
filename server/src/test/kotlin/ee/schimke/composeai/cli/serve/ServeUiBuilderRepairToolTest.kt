package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.agentgrants.AgentGrantScope
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceError
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderStoredDesignRepair
import ee.schimke.composeai.uibuilder.service.UiBuilderStoredDesignRepairPort
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import java.io.Closeable
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * `ui_builder_repair_design`: an agent puts back its approver's unreadable design without the
 * operator, but only with a grant carrying `ui-builder-repair`, and only on designs the grant
 * reaches. Whose design it is is the runtime's question (`UiBuilderStoredDesignRepairPort`).
 */
val ServeUiBuilderRepairToolTest by testSuite {
  testFixture {
    object {
      /** Opens nothing, as the service answers for a design it could not read. */
      val unusedService =
        object : UiBuilderServicePort {
          override suspend fun execute(call: UiBuilderServiceCall): UiBuilderServiceResponse =
            UiBuilderServiceResponse.Error(
              UiBuilderServiceError(ServiceErrorCodeV1.NOT_FOUND, "stored design cannot be read"),
            )

          override fun subscribe(
            call: UiBuilderSubscriptionCall,
            listener: (UiBuilderServiceUpdate) -> Unit,
          ): Closeable = error("unused")
        }
    }
  }
    .asContextForEach {
      test("the tool exists only where the runtime repairs, and is gated as a write") {
        val repair = FakeRepair()
        assertEquals(
          UiBuilderRouteCapability.WRITE,
          ServeUiBuilderMcp(unusedService, repair = repair)
            .capabilityFor(ServeUiBuilderMcp.REPAIR_DESIGN),
        )
        assertNull(ServeUiBuilderMcp(unusedService).capabilityFor(ServeUiBuilderMcp.REPAIR_DESIGN))
        val names = { repairing: Boolean ->
          ServeUiBuilderMcp.declarations(
              { name, _, _ ->
                kotlinx.serialization.json.buildJsonObject {
                  put("name", kotlinx.serialization.json.JsonPrimitive(name))
                }
              },
              repair = repairing,
            )
            .map { it["name"].toString().trim('"') }
        }
        assertTrue(ServeUiBuilderMcp.REPAIR_DESIGN in names(true))
        assertFalse(ServeUiBuilderMcp.REPAIR_DESIGN in names(false))
      }

      test("an agent repairs its approver's design only with ui-builder-repair") {
        val repair = FakeRepair()
        val mcp = ServeUiBuilderMcp(unusedService, repair = repair)
        val agent = AuthenticatedUiBuilderActor("agent:fingerprint", OWNER)

        val writeOnly = call(mcp, agent, """{"designId":"damaged"}""", mayRepair = false)
        assertContains(writeOnly.exceptionOrNull()?.message.orEmpty(), "REPAIR_GRANT_REQUIRED")
        assertContains(writeOnly.exceptionOrNull()?.message.orEmpty(), "ui-builder-repair")
        assertEquals(emptyList(), repair.asked, "refused before the runtime was asked")

        val reply = call(mcp, agent, """{"designId":"damaged"}""", mayRepair = true).getOrThrow()
        val json = Json.parseToJsonElement(reply).jsonObject
        assertEquals("7", json["revision"].toString())
        assertEquals("412", json["droppedJournalBytes"].toString())
        assertContains(json["previousReason"].toString(), "header commits to")
        assertEquals(listOf(agent to true), repair.asked, "salvage is the default")

        val notSalvaged =
          call(mcp, agent, """{"designId":"damaged","salvageJournal":false}""", mayRepair = true)
        assertContains(notSalvaged.exceptionOrNull()?.message.orEmpty(), "REPAIR_REJECTED")

        val notTheirs = call(mcp, agent, """{"designId":"someone-elses"}""", mayRepair = true)
        assertContains(notTheirs.exceptionOrNull()?.message.orEmpty(), "NOT_FOUND")
      }

      test("a grant that names designs repairs only those for its approver") {
        val repair = FakeRepair()
        val agent = AuthenticatedUiBuilderActor("agent:fingerprint", OWNER)
        val limited =
          ServeUiBuilderGrantScope.limit(
            repair,
            ServeUiBuilderGrantScope.Lookup { _, _ -> setOf("damaged") },
          )
        assertTrue(
          limited.repairStoredDesign(agent, "damaged", true)
            is UiBuilderStoredDesignRepair.Repaired,
        )
        limited.repairStoredDesign(agent, "other", true)
        assertEquals(
          AuthenticatedUiBuilderActor("agent:fingerprint"),
          repair.asked.last().first,
          "a design the grant does not name is asked as the holder alone",
        )
      }

      test("ui-builder-repair reaches the tool from a grant, and write alone never implies it") {
        val grants =
          ServeAgentGrantStore(
            maxCapabilities =
              setOf(
                AgentGrantCapability.UI_BUILDER_READ,
                AgentGrantCapability.UI_BUILDER_WRITE,
                AgentGrantCapability.UI_BUILDER_DESTRUCTIVE,
                AgentGrantCapability.UI_BUILDER_REPAIR,
              ),
          )
        fun decision(
          capabilities: Set<AgentGrantCapability>,
        ): UiBuilderAuthorizationDecision.Authorized {
          val request =
            checkNotNull(
              grants.openRequest(
                label = "repair",
                client = "agent",
                requestedScope = AgentGrantScope.PREVIEW,
                requestedTtlSeconds = 3600,
                requestedCapabilities = capabilities,
              ),
            )
          val grant =
            checkNotNull(
              grants.approve(
                request.id,
                approvedBy = "@owner",
                scope = AgentGrantScope.PREVIEW,
                ttlSeconds = 3600,
                capabilities = capabilities,
                approvedByActorId = OWNER,
              ),
            )
          val authorized = with(ServeMachineAuthorization) { grant.authorized() }
          return UiBuilderAuthorizationDecision.Authorized(
            authorized.actorId,
            authorized.onBehalfOfActorId,
            authorized.mayDeleteForPrincipal,
            authorized.mayPublishForPrincipal,
            authorized.mayRepairForPrincipal,
          )
        }
        val write =
          setOf(AgentGrantCapability.UI_BUILDER_READ, AgentGrantCapability.UI_BUILDER_WRITE)
        assertTrue(
          decision(write + AgentGrantCapability.UI_BUILDER_REPAIR).mayRepairStoredDesigns(),
        )
        assertFalse(decision(write).mayRepairStoredDesigns())
        assertFalse(
          decision(write + AgentGrantCapability.UI_BUILDER_DESTRUCTIVE).mayRepairStoredDesigns(),
        )
        // A person in their own session repairs their own designs without a grant.
        assertTrue(UiBuilderAuthorizationDecision.Authorized(OWNER).mayRepairStoredDesigns())
        assertFalse(UiBuilderAuthorizationDecision.Authorized("agent:abc").mayRepairStoredDesigns())
        // The flag means nothing without an approver to repair for.
        assertFalse(
          UiBuilderAuthorizationDecision.Authorized("agent:abc", mayRepairForPrincipal = true)
            .mayRepairStoredDesigns(),
        )
      }
    }
}

/** Repairs `damaged` for its owner or the owner's agent; records who asked. */
private class FakeRepair : UiBuilderStoredDesignRepairPort {
  val asked = mutableListOf<Pair<AuthenticatedUiBuilderActor, Boolean>>()

  override fun repairStoredDesign(
    actor: AuthenticatedUiBuilderActor,
    designId: String,
    salvageJournal: Boolean,
  ): UiBuilderStoredDesignRepair {
    asked += actor to salvageJournal
    if (designId != "damaged" || OWNER !in actor.accessIdentities) {
      return UiBuilderStoredDesignRepair.NotFound(designId)
    }
    if (!salvageJournal) {
      return UiBuilderStoredDesignRepair.Rejected(designId, "journal-2.jsonl is 9 bytes")
    }
    return UiBuilderStoredDesignRepair.Repaired(
      designId = designId,
      revision = 7,
      droppedJournalBytes = 412,
      previousReason = "journal-2.jsonl is 9 bytes; the header commits to 421",
      unusableReason = null,
    )
  }
}

private const val OWNER = "github:owner"

private fun call(
  mcp: ServeUiBuilderMcp,
  actor: AuthenticatedUiBuilderActor,
  args: String,
  mayRepair: Boolean,
): Result<String> = runBlocking {
  runCatching {
    mcp.call(
      ServeUiBuilderMcp.REPAIR_DESIGN,
      Json.parseToJsonElement(args).jsonObject,
      actor,
      callId = "t",
      mayRepair = { mayRepair },
    )
  }
}
