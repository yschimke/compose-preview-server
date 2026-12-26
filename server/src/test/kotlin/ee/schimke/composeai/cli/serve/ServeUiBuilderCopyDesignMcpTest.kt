package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.AcceptedOutcomeV1
import ee.schimke.composeai.uibuilder.protocol.AnimationStateV1
import ee.schimke.composeai.uibuilder.protocol.AssetBindingV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignEnvironmentV1
import ee.schimke.composeai.uibuilder.protocol.DesignNodeV1
import ee.schimke.composeai.uibuilder.protocol.EmbeddedAssetSourceV1
import ee.schimke.composeai.uibuilder.protocol.LayoutDirectionV1
import ee.schimke.composeai.uibuilder.protocol.McpResponseEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.OperationOutcomeResponseV1
import ee.schimke.composeai.uibuilder.protocol.RejectedOutcomeV1
import ee.schimke.composeai.uibuilder.protocol.SnapshotResponseV1
import ee.schimke.composeai.uibuilder.protocol.StatePersistenceV1
import ee.schimke.composeai.uibuilder.protocol.StateValueTypeV1
import ee.schimke.composeai.uibuilder.protocol.StateVariableTypeV1
import ee.schimke.composeai.uibuilder.protocol.StateVariableV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.WindowPostureV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.FileUiBuilderStateStorage
import ee.schimke.composeai.uibuilder.service.PersistentUiBuilderService
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * `ui_builder_copy_design_into`: one design's content saved into another, which keeps its own
 * identity, driven through [ServeUiBuilderMcp] as the MCP surface drives it.
 */
val ServeUiBuilderCopyDesignMcpTest by testSuite {
  testFixture {
    object {
      val stateDirectory: Path = createTempDirectory()

      val owner = AuthenticatedUiBuilderActor("github:owner")

      val viewer = AuthenticatedUiBuilderActor("github:viewer")

      val stranger = AuthenticatedUiBuilderActor("github:stranger")

      // ---- helpers
      // ---------------------------------------------------------------------------------
      fun mcp(): ServeUiBuilderMcp =
        ServeUiBuilderMcp(
          PersistentUiBuilderService(
            storage = FileUiBuilderStateStorage(stateDirectory.resolve("state")),
            catalogs = benchmarkCatalogExecutor(catalogSystemIds = setOf(CATALOG)),
            exporter = { error("this test never exports") },
          ),
          serverOrigin = { "https://preview.example" },
        )

      suspend fun copy(
        mcp: ServeUiBuilderMcp,
        baseRevision: Long,
        extra: String = "",
        actor: AuthenticatedUiBuilderActor = owner,
        targetId: String = TARGET,
      ): String =
        mcp.call(
          ServeUiBuilderMcp.COPY_DESIGN_INTO,
          Json.parseToJsonElement(
              """{"sourceDesignId":"$SOURCE","targetDesignId":"$targetId",""" +
                """"baseRevision":$baseRevision,"operationId":"copy-1"$extra}""",
            )
            .jsonObject,
          actor,
          callId = "copy",
        )

      suspend fun create(
        mcp: ServeUiBuilderMcp,
        document: DesignDocumentV1,
        actor: AuthenticatedUiBuilderActor = owner,
      ) {
        val encoded = json.encodeToString(DesignDocumentV1.serializer(), document)
        val text =
          mcp.call(
            ServeUiBuilderMcp.CREATE_DESIGN,
            Json.parseToJsonElement(
                """{"designId":"${document.id}","includeCatalog":true,"document":$encoded}""",
              )
              .jsonObject,
            actor,
            callId = "create",
          )
        assertIs<SnapshotResponseV1>(envelope(text).response, text)
      }

      suspend fun snapshot(mcp: ServeUiBuilderMcp, designId: String): DesignDocumentV1 {
        val text =
          mcp.call(
            ServeUiBuilderMcp.GET_DESIGN,
            Json.parseToJsonElement("""{"designId":"$designId","includeCatalog":true}""")
              .jsonObject,
            owner,
            callId = "get",
          )
        return assertIs<SnapshotResponseV1>(envelope(text).response, text).snapshot.state.document
      }

      suspend fun share(
        mcp: ServeUiBuilderMcp,
        designId: String,
        actorId: String,
        role: String,
      ) {
        mcp.call(
          ServeUiBuilderMcp.SHARE_DESIGN,
          Json.parseToJsonElement(
              """{"designId":"$designId","actorId":"$actorId","role":"$role"}""",
            )
            .jsonObject,
          owner,
          callId = "share",
        )
      }
    }
  }
    .closeWith { stateDirectory.toFile().deleteRecursively() }
    .asContextForEach {
      test("the target takes the source's content and keeps its own identity") {
        runBlocking<Unit> {
          val mcp = mcp()
          create(mcp, source())
          create(mcp, target())
          val before = snapshot(mcp, TARGET)

          val text = copy(mcp, baseRevision = before.revision)

          val outcome = assertIs<OperationOutcomeResponseV1>(envelope(text).response, text)
          assertIs<AcceptedOutcomeV1>(outcome.outcome, text)
          val copiedFrom =
            Json.parseToJsonElement(text).jsonObject.getValue("copiedFrom").jsonObject
          assertEquals(SOURCE, copiedFrom.getValue("designId").jsonPrimitive.content)
          assertEquals("0", copiedFrom.getValue("revision").jsonPrimitive.content)

          val after = snapshot(mcp, TARGET)
          // Content from the source.
          assertEquals(listOf("card"), after.roots)
          assertEquals(setOf("card", "title"), after.nodes.keys)
          assertEquals(
            StringValueV1("Garage"),
            after.nodes.getValue("title").properties.getValue("text"),
          )
          assertEquals(setOf("door"), after.assets.keys)
          assertEquals(EmbeddedAssetSourceV1(PNG_BASE64), after.assets.getValue("door").source)
          assertEquals(200, after.environment.widthDp)
          assertEquals(120, after.environment.heightDp)
          // Identity from the target.
          assertEquals(TARGET, after.id)
          assertEquals("Kept title", after.title)
          assertEquals(before.catalogPin, after.catalogPin)
          assertEquals(before.home, after.home)
          assertEquals(before.createdAtEpochMillis, after.createdAtEpochMillis)
          assertEquals(ThemeV1.DARK, after.environment.theme)
          assertEquals(before.revision + 1, after.revision)
          // State: the source's variable is added; the shared one keeps the target's seed.
          assertEquals(setOf("open", "label", "mine"), after.stateVariables.keys)
          assertEquals(JsonPrimitive(true), after.stateVariables.getValue("open").initialValue)
          assertEquals(JsonPrimitive("Target"), after.stateVariables.getValue("label").initialValue)
        }
      }

      test("without keepTargetStateVariables the source's declaration wins") {
        runBlocking<Unit> {
          val mcp = mcp()
          create(mcp, source())
          create(mcp, target())

          copy(mcp, baseRevision = 0, extra = ""","keepTargetStateVariables":false""")

          val after = snapshot(mcp, TARGET)
          assertEquals(JsonPrimitive("Source"), after.stateVariables.getValue("label").initialValue)
          assertEquals(setOf("open", "label", "mine"), after.stateVariables.keys)
        }
      }

      test("a dry run writes nothing and returns the diff") {
        runBlocking<Unit> {
          val mcp = mcp()
          create(mcp, source())
          create(mcp, target())

          val reply =
            Json.parseToJsonElement(copy(mcp, baseRevision = 0, extra = ""","dryRun":true"""))
              .jsonObject

          assertEquals("false", reply.getValue("written").jsonPrimitive.content)
          assertEquals("false", reply.getValue("stale").jsonPrimitive.content)
          val diff = reply.getValue("diff").jsonObject
          assertEquals("false", diff.getValue("identical").jsonPrimitive.content)
          assertTrue(reply.getValue("summary").jsonPrimitive.content.startsWith("Dry run"))
          assertEquals(0L, snapshot(mcp, TARGET).revision)
          assertEquals(setOf("list"), snapshot(mcp, TARGET).nodes.keys)
        }
      }

      test("a stale base revision is the replace's own refusal") {
        runBlocking<Unit> {
          val mcp = mcp()
          create(mcp, source())
          create(mcp, target())

          val text = copy(mcp, baseRevision = 7)

          val outcome = assertIs<OperationOutcomeResponseV1>(envelope(text).response, text)
          assertIs<RejectedOutcomeV1>(outcome.outcome, text)
          assertEquals(0L, snapshot(mcp, TARGET).revision)
        }
      }

      test("it needs write on the target and read on the source") {
        runBlocking<Unit> {
          val mcp = mcp()
          create(mcp, source())
          create(mcp, target())
          share(mcp, TARGET, viewer.actorId, "viewer")
          share(mcp, SOURCE, viewer.actorId, "viewer")

          val readOnly = assertFailsWith<McpRequestException> { copy(mcp, 0, actor = viewer) }
          assertEquals(
            "design `$TARGET` does not grant this actor write access. Nothing was copied.",
            readOnly.message,
          )
          // A stranger's own target, and a source they cannot open: never its contents.
          create(mcp, target().copy(id = "strangers"), stranger)
          val unreadable =
            assertFailsWith<McpRequestException> {
              copy(mcp, 0, actor = stranger, targetId = "strangers")
            }
          assertEquals(
            "no source design `$SOURCE` this actor can read. Nothing was copied.",
            unreadable.message,
          )
          assertEquals(0L, snapshot(mcp, TARGET).revision)
        }
      }

      test("the tool is listed, gated as a write and carries notices for the target") {
        assertTrue(ServeUiBuilderMcp.COPY_DESIGN_INTO in ServeUiBuilderMcp.TOOL_NAMES)
        assertEquals(
          UiBuilderRouteCapability.WRITE,
          mcp().capabilityFor(ServeUiBuilderMcp.COPY_DESIGN_INTO),
        )
        assertTrue(ServeUiBuilderMcp.COPY_DESIGN_INTO in ServeUiBuilderMcp.COMMENT_NOTICE_TOOLS)
      }

      test("the copied document is built from both sides") {
        val copied = copiedDesignDocument(source(), target(), keepTargetStateVariables = true)
        assertEquals(TARGET, copied.id)
        assertEquals(source().nodes, copied.nodes)
        assertEquals(target().environment.locale, copied.environment.locale)
        assertEquals(source().environment.widthDp, copied.environment.widthDp)
        assertNotNull(copied.stateVariables["mine"])
      }
    }
}

private const val CATALOG = "m3-catalog"

private const val SOURCE = "scratch-card"

private const val TARGET = "kept-card"

private const val PNG_BASE64 = "iVBORw0KGgoAAAANSUhEUg"

private val json = Json {
  encodeDefaults = true
  explicitNulls = false
  ignoreUnknownKeys = true
}

private fun envelope(text: String): McpResponseEnvelopeV1 =
  json.decodeFromString(McpResponseEnvelopeV1.serializer(), text)

private fun state(value: JsonPrimitive, type: StateValueTypeV1) =
  StateVariableV1(
    StateVariableTypeV1.VALUE,
    type,
    initialValue = value,
    persistence = StatePersistenceV1.PREVIEW,
  )

private fun text(id: String, value: String) =
  DesignNodeV1(
    id = id,
    componentId = "m3/text",
    properties = mapOf("text" to StringValueV1(value)),
  )

private fun environment(width: Int, height: Int, theme: ThemeV1) =
  DesignEnvironmentV1(
    widthDp = width,
    heightDp = height,
    density = 1.0,
    theme = theme,
    locale = "en-US",
    fontScale = 1.0,
    layoutDirection = LayoutDirectionV1.LTR,
    windowPosture = WindowPostureV1.FLAT,
    animations = AnimationStateV1.SETTLED,
    networkAccess = false,
  )

/** The scratch design: a card with a picture registry and its own state. */
private fun source(): DesignDocumentV1 =
  DesignDocumentV1(
    schema = "compose-ui-builder-document/v1-candidate",
    id = SOURCE,
    title = "Scratch",
    revision = 0,
    catalogPin = CatalogReferenceV1(CATALOG, "candidate", "candidate", "candidate"),
    environment = environment(200, 120, ThemeV1.LIGHT),
    stateVariables =
      mapOf(
        "open" to state(JsonPrimitive(true), StateValueTypeV1.BOOLEAN),
        "label" to state(JsonPrimitive("Source"), StateValueTypeV1.STRING),
      ),
    roots = listOf("card"),
    nodes =
      mapOf(
        "card" to
          DesignNodeV1(
            id = "card",
            componentId = "layout/column",
            slots = mapOf("children" to listOf("title")),
          ),
        "title" to text("title", "Garage"),
      ),
    assets =
      mapOf(
        "door" to
          AssetBindingV1(
            mediaType = "image/png",
            contentDigest = "sha256:unused",
            source = EmbeddedAssetSourceV1(PNG_BASE64),
          ),
      ),
  )

/** The design a person keeps: its own title, theme and state. */
private fun target(): DesignDocumentV1 =
  source()
    .copy(
      id = TARGET,
      title = "Kept title",
      environment = environment(400, 800, ThemeV1.DARK),
      stateVariables =
        mapOf(
          "label" to state(JsonPrimitive("Target"), StateValueTypeV1.STRING),
          "mine" to state(JsonPrimitive(3), StateValueTypeV1.INTEGER),
        ),
      roots = listOf("list"),
      nodes = mapOf("list" to DesignNodeV1(id = "list", componentId = "layout/column")),
      assets = emptyMap(),
    )
