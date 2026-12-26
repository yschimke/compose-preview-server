package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.export.RecordFreeExport
import ee.schimke.composeai.uibuilder.export.UiBuilderBuildFeatures
import ee.schimke.composeai.uibuilder.export.UiBuilderCatalogPlatform
import ee.schimke.composeai.uibuilder.export.toUiBuilderDocument
import ee.schimke.composeai.uibuilder.protocol.AcceptedOutcomeV1
import ee.schimke.composeai.uibuilder.protocol.AnimationStateV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.CatalogsResponseV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessActionV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessResponseV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessRoleV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignEnvironmentV1
import ee.schimke.composeai.uibuilder.protocol.DesignHomeV1
import ee.schimke.composeai.uibuilder.protocol.DesignMutationV1
import ee.schimke.composeai.uibuilder.protocol.DesignNodeV1
import ee.schimke.composeai.uibuilder.protocol.DesignsResponseV1
import ee.schimke.composeai.uibuilder.protocol.DiagnosticSeverityV1
import ee.schimke.composeai.uibuilder.protocol.ErrorResponseV1
import ee.schimke.composeai.uibuilder.protocol.ExportResponseV1
import ee.schimke.composeai.uibuilder.protocol.InsertNodeMutationV1
import ee.schimke.composeai.uibuilder.protocol.LayoutDirectionV1
import ee.schimke.composeai.uibuilder.protocol.McpResponseEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.NodeLocationV1
import ee.schimke.composeai.uibuilder.protocol.NullValueV1
import ee.schimke.composeai.uibuilder.protocol.OperationOutcomeResponseV1
import ee.schimke.composeai.uibuilder.protocol.ParentSlotV1
import ee.schimke.composeai.uibuilder.protocol.RejectedOutcomeV1
import ee.schimke.composeai.uibuilder.protocol.RejectionCodeV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.protocol.SetPropertyMutationV1
import ee.schimke.composeai.uibuilder.protocol.SnapshotResponseV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.WindowPostureV1
import ee.schimke.composeai.uibuilder.service.FileUiBuilderAssetStore
import ee.schimke.composeai.uibuilder.service.FileUiBuilderStateStorage
import ee.schimke.composeai.uibuilder.service.PersistentUiBuilderService
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * A design authored, edited and exported entirely over MCP. An integration test because every seam
 * here is wiring that a unit test can't see: the tools appear only with a configured service, names
 * route to the UI-builder door, the capability checked matches the HTTP routes, the actor is the
 * authenticated one (not a message field), and replies are the released [McpResponseEnvelopeV1]. So
 * it starts the real server wired like `ServeRunner` and acts as an agent: list, create, read,
 * mutate, export, ending on the exported Kotlin.
 */
val ServeUiBuilderMcpIntegrationTest by testSuite {
  testFixture {
    object {
      val stateDirectory: Path = createTempDirectory()

      val client = OkHttpClient()

      var running: ServeUiBuilderMcpIntegrationRunningServer? = null

      fun tearDown() {
        running?.close()
      }

      /**
       * The library's record-free Remote Compose source for the design's current stored revision.
       */
      fun libraryRemoteSource(
        server: ServeUiBuilderMcpIntegrationRunningServer,
        designId: String,
      ): String {
        val stored =
          assertIs<SnapshotResponseV1>(
              response(
                envelope(
                  server,
                  ServeUiBuilderMcp.GET_DESIGN,
                  """{"designId":"$designId","includeCatalog":true}""",
                ),
              ),
            )
            .snapshot
            .state
            .document
        return assertIs<RecordFreeExport.Generated.Emitted>(
            RecordFreeExport.generate(
              stored.toUiBuilderDocument(),
              UiBuilderCatalogPlatform.REMOTE_COMPOSE,
              "generated.uibuilder",
            ),
          )
          .source
      }

      fun start(
        withUiBuilder: Boolean = true,
        withAuthorization: Boolean = true,
        withAssets: Boolean = false,
        recordFile: File? = ScreenGeneratorScreenFixture.componentsFile(),
        catalogSystemId: String = CATALOG_SYSTEM_ID,
        withRemoteExports: Boolean = false,
        withComments: Boolean = false,
        /** Answers a PNG export with [VIEW_FRAME], standing in for the packaged renderer. */
        withPngExport: Boolean = false,
        nativePreview: UiBuilderNativePreviewLane? = null,
        withLinks: Boolean = false,
        /** Advertises `ui_builder_validate`, with a validator that finds nothing. */
        withValidator: Boolean = false,
        /** Keeps reference overlays, and so advertises the reference tools. */
        withReferences: Boolean = false,
      ): ServeUiBuilderMcpIntegrationRunningServer {
        val registry = ServeSessionRegistry(open = { null })
        val service =
          if (!withUiBuilder) null
          else
            PersistentUiBuilderService(
              storage = FileUiBuilderStateStorage(stateDirectory),
              catalogs =
                benchmarkCatalogExecutor(
                  catalogSystemIds = setOf(catalogSystemId),
                  exportCapabilities =
                    ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1.Builder()
                      .also {
                        it.composeCode = true
                        it.svg = false
                        it.png = withPngExport
                      }
                      .build()
                      .let {
                        ee.schimke.composeai.uibuilder.export.RemoteDocumentExportSupport
                          .capabilities(
                            it,
                            json = withRemoteExports,
                            document = withRemoteExports,
                          )
                      },
                  // Builder 3.115.0 serves `remote-m3` and `wear-m3` only from what they publish.
                  published =
                    PublishedCutoverCatalogs.remoteAndWear.filterKeys { it == catalogSystemId },
                ),
              exporter =
                ScreenGeneratorComposeExportExecutor(
                    ComponentRecordSource(
                      recordFile?.let { mapOf(catalogSystemId to it) }.orEmpty(),
                    )::record,
                  )
                  .let { if (withRemoteExports) RemoteDocumentExportExecutor(it) else it }
                  .let { delegate ->
                    if (!withPngExport) delegate
                    else
                      ee.schimke.composeai.uibuilder.service.UiBuilderExportExecutor { request ->
                        if (
                          request.format !=
                            ee.schimke.composeai.uibuilder.protocol.ExportFormatV1.PNG
                        )
                          delegate.export(request)
                        else
                          ee.schimke.composeai.uibuilder.protocol.ExportArtifactV1(
                            ee.schimke.composeai.uibuilder.protocol.ExportFormatV1.PNG,
                            "image/png",
                            ee.schimke.composeai.uibuilder.protocol.ExportEncodingV1.BASE64,
                            java.util.Base64.getEncoder().encodeToString(VIEW_FRAME),
                            java.security.MessageDigest.getInstance("SHA-256")
                              .digest(VIEW_FRAME)
                              .joinToString("") { "%02x".format(it) },
                            emptyList(),
                          )
                      }
                  },
              assets =
                if (withAssets) FileUiBuilderAssetStore(stateDirectory.resolve("assets")) else null,
            )
        val server =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              canonicalOrigin = PUBLIC_ORIGIN,
              token = OPERATOR_TOKEN,
              sessions = registry,
              defaultSessionId = "unused",
              catalogMcpEnabled = true,
              machineAuthorization = ServeMachineAuthorization(OPERATOR_TOKEN, null, null),
              uiBuilderService =
                service?.let {
                  ServeUiBuilderVisibility.withDefault(it, UiBuilderDefaultVisibility.PRIVATE)
                },
              uiBuilderAssets = if (withAssets) service else null,
              uiBuilderCommentStore =
                if (withComments) ServeUiBuilderCommentStore(stateDirectory.resolve("comments"))
                else null,
              uiBuilderAuthorization =
                if (withAuthorization)
                  ServeUiBuilderAuthorization.fromServeIdentity(OPERATOR_TOKEN, null, null)
                else null,
              uiBuilderNativePreview = nativePreview,
              uiBuilderLinksStore =
                if (withLinks) ServeUiBuilderLinksStore(stateDirectory.resolve("links")) else null,
              uiBuilderValidator =
                if (withValidator) UiBuilderDraftValidator { _, _, _ -> emptyList() } else null,
              uiBuilderReferenceStore =
                if (withReferences)
                  ServeUiBuilderReferenceStore(stateDirectory.resolve("references"))
                else null,
            )
            .also(ServeHttpServer::start)
        return ServeUiBuilderMcpIntegrationRunningServer(server, registry).also { running = it }
      }

      /** One `tools/call`, as its raw MCP result object. */
      fun call(
        server: ServeUiBuilderMcpIntegrationRunningServer,
        tool: String,
        arguments: String = "{}",
      ) =
        post(
            server,
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$tool","arguments":$arguments}}""",
          )["result"]!!
          .jsonObject

      /**
       * A view's `structuredContent` is the JSON its text carries (link included) and satisfies the
       * `outputSchema` `ui_builder_view` declares.
       */
      fun assertTypedView(
        server: ServeUiBuilderMcpIntegrationRunningServer,
        result: JsonObject,
        view: JsonObject,
      ) {
        assertEquals(view, result["structuredContent"], result.toString())
        val schema =
          toolDefinitions(server)
            .single { it["name"]!!.jsonPrimitive.content == ServeUiBuilderMcp.VIEW }[
              "outputSchema"]!!
            .jsonObject
        assertEquals(
          UI_BUILDER_VIEW_SCHEMA,
          schema["properties"]!!.jsonObject["schema"]!!.jsonObject["const"]!!.jsonPrimitive.content,
        )
        val errors = SchemaCheck(schema).errors(view)
        assertTrue(errors.isEmpty(), "$errors in $view")
        assertFalse(SchemaCheck(schema).errors(JsonObject(view - "frame")).isEmpty())
      }

      /** The UI-builder envelope a tool replied with, as text. */
      fun envelope(
        server: ServeUiBuilderMcpIntegrationRunningServer,
        tool: String,
        arguments: String = "{}",
      ): String {
        val result = call(server, tool, arguments)
        val text = result["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        assertEquals(null, result["isError"], text)
        assertEquals(Json.parseToJsonElement(text), result["structuredContent"], text)
        return text
      }

      /**
       * The released envelope, without the `home` a `ui_builder_get_design` reply repeats beside
       * it.
       */
      fun response(envelope: String) =
        json
          .decodeFromJsonElement(
            McpResponseEnvelopeV1.serializer(),
            JsonObject(json.parseToJsonElement(envelope).jsonObject - ServeUiBuilderMcp.HOME_KEY),
          )
          .response

      fun tools(server: ServeUiBuilderMcpIntegrationRunningServer): List<String> =
        toolDefinitions(server).map { it["name"]!!.jsonPrimitive.content }

      fun toolDefinitions(server: ServeUiBuilderMcpIntegrationRunningServer): List<JsonObject> =
        post(server, """{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")["result"]!!
          .jsonObject["tools"]!!
          .jsonArray
          .map { it.jsonObject }

      fun post(server: ServeUiBuilderMcpIntegrationRunningServer, body: String) =
        client
          .newCall(
            Request.Builder()
              .url("http://127.0.0.1:${server.server.port}/mcp")
              .header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN)
              .post(body.toRequestBody(JSON_MEDIA_TYPE))
              .build(),
          )
          .execute()
          .use {
            val text = it.body.string()
            assertEquals(200, it.code, text)
            Json.parseToJsonElement(text).jsonObject
          }
    }
  }
    .closeWith {
      tearDown()
      stateDirectory.toFile().deleteRecursively()
    }
    .asContextForEach {
      test("every catalog and UI builder tool declares an object output schema") {
        // Every optional lane on, so the list is the whole tool set rather than the default subset.
        val server =
          start(
            withAssets = true,
            withComments = true,
            withPngExport = true,
            withLinks = true,
            withValidator = true,
          )
        val declarations = toolDefinitions(server)
        val names = declarations.map { it["name"]!!.jsonPrimitive.content }
        val lanes =
          listOf(
            "catalog_render_preview",
            "catalog_library",
            ServeUiBuilderMcp.SEARCH_COMPONENTS,
            ServeUiBuilderMcp.VIEW,
            ServeUiBuilderMcp.VALIDATE,
            ServeUiBuilderMcp.PUT_ASSET,
            ServeUiBuilderMcp.LIST_COMMENTS,
            ServeUiBuilderMcp.GET_LINKS,
            ServeUiBuilderMcp.SET_LINKS,
          )
        assertTrue(names.containsAll(lanes), "missing ${lanes - names.toSet()} from $names")
        val invalid = declarations.filter {
          it["outputSchema"]?.jsonObject?.get("type")?.jsonPrimitive?.content != "object"
        }

        assertTrue(
          invalid.isEmpty(),
          "tools without object output schemas: ${invalid.map { it["name"] }}",
        )
      }

      test("initialize states the canonical home rules when the builder is present") {
        val server = start()

        val instructions =
          post(
              server,
              """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"${ServeCatalogMcp.MCP_PROTOCOL_VERSION}"}}""",
            )["result"]!!
            .jsonObject["instructions"]!!
            .jsonPrimitive
            .content

        assertTrue(instructions.contains("`home` is canonical"), instructions)
        assertTrue(instructions.contains("explicitly choosing"), instructions)
        assertFalse(instructions.contains("pending comments"), instructions)
        // Every client reads these at connect time, so they carry the access rule agents miss and
        // point at the full guidance.
        assertTrue(instructions.contains("capabilities, not scope"), instructions)
        for (wire in listOf("ui-builder-read", "ui-builder-write", "ui-builder-export")) {
          assertTrue(instructions.contains(wire), instructions)
        }
        assertTrue(instructions.contains("each on its own line"), instructions)
        assertTrue(instructions.contains(ServeCatalogMcp.AGENT_SKILLS_URL), instructions)
      }

      test("initialize states the discussion rules when comments are supported") {
        val server = start(withComments = true)

        val instructions =
          post(
              server,
              """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"${ServeCatalogMcp.MCP_PROTOCOL_VERSION}"}}""",
            )["result"]!!
            .jsonObject["instructions"]!!
            .jsonPrimitive
            .content

        assertTrue(instructions.contains("pending comments"), instructions)
        assertTrue(instructions.contains("never replaces that discussion"), instructions)
      }

      test("an agent creates, edits and exports a design without touching a browser") {
        val server = start()

        // 1. What can be pinned. An agent that skipped this would be guessing a catalog revision,
        // and
        // the service checks it.
        val catalogs = envelope(server, ServeUiBuilderMcp.LIST_CATALOGS)
        assertTrue(catalogs.contains(CATALOG_SYSTEM_ID), catalogs)

        // `includeCatalog` because this test decodes the released shape, whose snapshot carries the
        // catalog (the default omits it; see the test below).
        val created =
          envelope(
            server,
            ServeUiBuilderMcp.CREATE_DESIGN,
            """{"designId":"agent-screen","includeCatalog":true,"document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
          )
        assertIs<SnapshotResponseV1>(response(created))

        // 3. What revision to quote. Read back rather than assumed: `baseRevision` is how a
        // concurrent
        // edit is detected, and an agent that guessed it would be the concurrent edit.
        val snapshot =
          assertIs<SnapshotResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.GET_DESIGN,
                """{"designId":"agent-screen","includeCatalog":true}""",
              ),
            ),
          )
        assertEquals("agent-screen", snapshot.snapshot.designId)
        assertEquals(
          DesignHomeV1.Server(PUBLIC_ORIGIN, "agent-screen"),
          snapshot.snapshot.state.document.home,
        )
        val revision = snapshot.snapshot.state.document.revision

        // 4. The edit: a second text in the column, which is "add a component to a container" — the
        // thing the browser builder does by dragging.
        val operations =
          json.encodeToString(
            ListSerializer(DesignMutationV1.serializer()),
            listOf(
              InsertNodeMutationV1(
                node =
                  DesignNodeV1(
                    id = "subtitle",
                    componentId = "m3/text",
                    properties = mapOf("text" to StringValueV1("Two sessions today")),
                  ),
                location = NodeLocationV1(parent = ParentSlotV1("column", "children")),
              ),
            ),
          )
        val applied =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{"designId":"agent-screen","operationId":"agent-op-1","baseRevision":$revision,"operations":$operations}""",
          )
        val outcome = assertIs<OperationOutcomeResponseV1>(response(applied))
        // Accepted, not merely answered: a rejection also comes back as an outcome, so asserting
        // the
        // response type alone would pass on a refused edit.
        val accepted = assertIs<AcceptedOutcomeV1>(outcome.outcome)
        assertEquals(revision + 1, accepted.committedRevision, applied)

        // 5. The Kotlin. Both texts, from the real generator against the configured record — the
        // same
        // answer the browser's code pane shows for the same design.
        val exported =
          envelope(
            server,
            ServeUiBuilderMcp.EXPORT,
            """{"designId":"agent-screen","format":"compose"}""",
          )
        val artifact = assertIs<ExportResponseV1>(response(exported), exported).artifact
        assertEquals(emptyList(), artifact.diagnostics, artifact.content)
        assertTrue(artifact.content.contains("""Text(text = "Opening keynote""""), artifact.content)
        assertTrue(
          artifact.content.contains("""Text(text = "Two sessions today""""),
          artifact.content,
        )
        assertTrue(artifact.content.contains("Column {"), artifact.content)
        assertTrue(
          artifact.content.contains(
            "// Canonical home: server $PUBLIC_ORIGIN design agent-screen.",
          ),
          artifact.content,
        )
        // R3: the revision the export was cut from sits right beside the home, so an agent going
        // back
        // to edit the original knows what to quote as `baseRevision`.
        assertTrue(
          artifact.content.contains(
            "// Canonical home: server $PUBLIC_ORIGIN design agent-screen.\n" +
              "// Edit the original there at revision ${revision + 1} (quote it as baseRevision).",
          ),
          artifact.content,
        )
      }

      test("MCP refuses a create onto this server's canonical design with the R3 decision") {
        val server = start()
        val initial =
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}"""
        envelope(server, ServeUiBuilderMcp.CREATE_DESIGN, initial)

        val canonical =
          document()
            .copy(
              home =
                DesignHomeV1.Server(
                  // Equivalent to the configured origin once normalized.
                  "HTTPS://Designs.Example:443/",
                  "agent-screen",
                ),
            )
        val reimport =
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), canonical)}}"""

        val duplicate = call(server, ServeUiBuilderMcp.CREATE_DESIGN, reimport)
        assertEquals(true, duplicate["isError"]?.jsonPrimitive?.content?.toBoolean())
        val text =
          duplicate["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        // The same `compose-preview-decision/v1` choices the save-back and move-home dry runs
        // offer,
        // so the agent can put them to the person rather than guess which of the three was meant.
        val decision = Json.parseToJsonElement(text).jsonObject
        assertEquals(
          ServeUiBuilderMcp.DECISION_SCHEMA,
          decision["schema"]!!.jsonPrimitive.content,
          text,
        )
        assertEquals("import-onto-existing-home", decision["decision"]!!.jsonPrimitive.content)
        assertEquals("agent-screen", decision["designId"]!!.jsonPrimitive.content)
        assertEquals(0, decision["baseRevision"]!!.jsonPrimitive.content.toInt())
        assertEquals(
          "agent-screen already lives on this server; apply changes to the original instead with " +
            ServeUiBuilderMcp.APPLY,
          decision["reason"]!!.jsonPrimitive.content,
        )
        assertEquals(
          listOf("apply-operations", "create-new", "cancel"),
          decision["options"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content },
        )
        val guidance = decision["elicitation"]!!.jsonPrimitive.content
        assertTrue(guidance.contains(ServeUiBuilderMcp.APPLY), guidance)
        assertTrue(guidance.contains("`home` removed"), guidance)

        // Nothing was written: the original is still at revision 0.
        val snapshot =
          assertIs<SnapshotResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.GET_DESIGN,
                """{"designId":"agent-screen","includeCatalog":true}""",
              ),
            ),
          )
        assertEquals(0, snapshot.snapshot.state.document.revision)

        // `create-new` as the decision describes it: a new id, the home removed.
        val copy = document().copy(id = "agent-screen-2", home = null)
        assertIs<SnapshotResponseV1>(
          response(
            envelope(
              server,
              ServeUiBuilderMcp.CREATE_DESIGN,
              """{"designId":"agent-screen-2","includeCatalog":true,"document":${json.encodeToString(DesignDocumentV1.serializer(), copy)}}""",
            ),
          ),
        )
      }

      test("MCP refuses to adopt a repository or foreign server home implicitly") {
        val server = start()
        for ((designId, home) in
          listOf(
            "repo-owned" to DesignHomeV1.Repo("designs/repo-owned.uid"),
            "foreign-owned" to DesignHomeV1.Server("https://other.example", "foreign-owned"),
          )) {
          val supplied = document().copy(id = designId, home = home)
          val result =
            call(
              server,
              ServeUiBuilderMcp.CREATE_DESIGN,
              """{"designId":"$designId","document":${json.encodeToString(DesignDocumentV1.serializer(), supplied)}}""",
            )
          assertEquals(true, result["isError"]?.jsonPrimitive?.content?.toBoolean())
          assertTrue(
            result["content"]!!
              .jsonArray
              .first()
              .jsonObject["text"]!!
              .jsonPrimitive
              .content
              .contains("move it explicitly"),
          )
        }
      }

      test(
        "remote MCP publishes design review and status prompts with honest unavailable-feature fallbacks",
      ) {
        val server = start()
        val initialized =
          post(
              server,
              """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}}""",
            )["result"]!!
            .jsonObject
        assertTrue(initialized["capabilities"]!!.jsonObject.containsKey("prompts"))

        val listed =
          post(server, """{"jsonrpc":"2.0","id":2,"method":"prompts/list","params":{}}""")[
              "result"]!!
            .jsonObject["prompts"]!!
            .jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(listOf("review-design", "design-status"), listed)

        val review =
          post(
              server,
              """{"jsonrpc":"2.0","id":3,"method":"prompts/get","params":{"name":"review-design","arguments":{"designId":"login"}}}""",
            )["result"]!!
            .jsonObject
        val reviewText =
          review["messages"]!!
            .jsonArray
            .single()
            .jsonObject["content"]!!
            .jsonObject["text"]!!
            .jsonPrimitive
            .content
        assertTrue(reviewText.contains("ui_builder_list_comments"), reviewText)
        assertTrue(reviewText.contains("ui_builder_view"), reviewText)
        assertTrue(reviewText.contains("#1114"), reviewText)
        // The tool exists now, so the prompt must not send an agent around it any more.
        assertFalse(reviewText.contains("not available"), reviewText)

        // `designId` is still checked as an id: a URL there is not silently parsed.
        val invalid =
          post(
            server,
            """{"jsonrpc":"2.0","id":31,"method":"prompts/get","params":{"name":"review-design","arguments":{"designId":"https://foreign.test/ui-builder/login"}}}""",
          )
        assertEquals(-32602, invalid["error"]!!.jsonObject["code"]!!.jsonPrimitive.content.toInt())

        val reviewArguments =
          post(server, """{"jsonrpc":"2.0","id":32,"method":"prompts/list","params":{}}""")[
              "result"]!!
            .jsonObject["prompts"]!!
            .jsonArray
            .single { it.jsonObject["name"]!!.jsonPrimitive.content == "review-design" }
            .jsonObject["arguments"]!!
            .jsonArray
            .associate {
              it.jsonObject["name"]!!.jsonPrimitive.content to
                it.jsonObject["required"]!!.jsonPrimitive.content.toBoolean()
            }
        assertEquals(mapOf("designUrl" to true, "designId" to false), reviewArguments)

        fun reviewByUrl(designUrl: String): JsonObject =
          post(
            server,
            """{"jsonrpc":"2.0","id":33,"method":"prompts/get","params":{"name":"review-design","arguments":{"designUrl":"$designUrl"}}}""",
          )

        fun promptText(reply: JsonObject): String =
          reply["result"]!!
            .jsonObject["messages"]!!
            .jsonArray
            .single()
            .jsonObject["content"]!!
            .jsonObject["text"]!!
            .jsonPrimitive
            .content

        for (accepted in
          listOf(
            "$PUBLIC_ORIGIN/ui-builder/login",
            "HTTPS://Designs.Example:443/ui-builder/login/",
            "/ui-builder/login",
            "$PUBLIC_ORIGIN/ui-builder/m3-catalog/login",
            "login",
          )) {
          val text = promptText(reviewByUrl(accepted))
          assertTrue(text.contains("design `login`"), "$accepted -> $text")
          assertFalse(text.contains("pointed at node"), "$accepted -> $text")
        }
        val withNode =
          promptText(reviewByUrl("$PUBLIC_ORIGIN/ui-builder/login?node=title&token=pg_x"))
        assertTrue(withNode.contains("design `login`"), withNode)
        assertTrue(withNode.contains("node `title`"), withNode)
        // Only the id and the node reach the prompt; a credential pasted with the URL does not.
        assertFalse(withNode.contains("pg_x"), withNode)

        for (refused in
          listOf(
            "https://foreign.test/ui-builder/login",
            "$PUBLIC_ORIGIN/somewhere/login",
            "$PUBLIC_ORIGIN/ui-builder/",
            "$PUBLIC_ORIGIN/ui-builder/a/b/login",
            "ftp://designs.example/ui-builder/login",
            "$PUBLIC_ORIGIN/ui-builder/login?node=%3Cscript%3E",
          )) {
          val reply = reviewByUrl(refused)
          assertEquals(
            -32602,
            reply["error"]?.jsonObject?.get("code")?.jsonPrimitive?.content?.toInt(),
            "$refused -> $reply",
          )
        }

        val missing =
          post(
            server,
            """{"jsonrpc":"2.0","id":34,"method":"prompts/get","params":{"name":"review-design","arguments":{}}}""",
          )
        assertTrue(
          missing["error"]!!.jsonObject["message"]!!.jsonPrimitive.content.contains("designUrl"),
          missing.toString(),
        )

        val status =
          post(
              server,
              """{"jsonrpc":"2.0","id":4,"method":"prompts/get","params":{"name":"design-status","arguments":{"designId":"login"}}}""",
            )["result"]!!
            .jsonObject
        val statusText =
          status["messages"]!!
            .jsonArray
            .single()
            .jsonObject["content"]!!
            .jsonObject["text"]!!
            .jsonPrimitive
            .content
        assertTrue(statusText.contains("`home`"), statusText)
        assertTrue(statusText.contains("compose-preview design status"), statusText)
        assertTrue(statusText.contains("never claim there are no copies"), statusText)
      }

      test("MCP authors and reads the state and ordered actions edited by the browser") {
        val server = start()
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        val applied =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{
      "designId":"agent-screen","operationId":"wire-behavior","baseRevision":0,
      "operations":[
        {"type":"setStateVariable","name":"expanded","declaration":{"type":"value","valueType":"bool","initialValue":false,"nullable":false,"persistence":"preview"}},
        {"type":"setEventBinding","nodeId":"session","event":"click","actions":[{"type":"toggle","variable":"expanded"},{"type":"set","variable":"expanded","value":true}]}
      ]
    }""",
          )
        assertIs<AcceptedOutcomeV1>(assertIs<OperationOutcomeResponseV1>(response(applied)).outcome)
        val snapshot =
          assertIs<SnapshotResponseV1>(
              response(
                envelope(
                  server,
                  ServeUiBuilderMcp.GET_DESIGN,
                  """{"designId":"agent-screen","includeCatalog":true}""",
                ),
              ),
            )
            .snapshot
            .state
            .document
        assertEquals(
          false,
          snapshot.stateVariables
            .getValue("expanded")
            .initialValue
            .jsonPrimitive
            .content
            .toBooleanStrict(),
        )
        val actions = snapshot.nodes.getValue("session").eventBindings.getValue("click")
        assertEquals(2, actions.size)
        assertIs<ee.schimke.composeai.uibuilder.protocol.ToggleActionV1>(actions.first())
        assertIs<ee.schimke.composeai.uibuilder.protocol.SetValueActionV1>(actions.last())
        val refused =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{
      "designId":"agent-screen","operationId":"remove-used","baseRevision":1,
      "operations":[{"type":"removeStateVariable","name":"expanded"}]
    }""",
          )
        assertIs<RejectedOutcomeV1>(assertIs<OperationOutcomeResponseV1>(response(refused)).outcome)
        val removed =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{
      "designId":"agent-screen","operationId":"clear-behavior","baseRevision":1,
      "operations":[{"type":"setEventBinding","nodeId":"session","event":"click","actions":[]},{"type":"removeStateVariable","name":"expanded"}]
    }""",
          )
        assertIs<AcceptedOutcomeV1>(assertIs<OperationOutcomeResponseV1>(response(removed)).outcome)
      }

      test("an agent wires a button and exports its state and ordered handler over MCP") {
        org.junit.jupiter.api.Assumptions.assumeTrue(
          UiBuilderBuildFeatures.remoteCompose,
          "Enable with -PuiBuilderRemoteCompose=true",
        )
        val server = start(recordFile = ExportRecords.m3CatalogFile())
        val initial = document()
        val doc =
          initial.copy(
            nodes =
              initial.nodes +
                mapOf(
                  "column" to
                    initial.nodes
                      .getValue("column")
                      .copy(slots = mapOf("children" to listOf("button"))),
                  "button" to
                    DesignNodeV1(
                      "button",
                      "m3/button",
                      properties = mapOf("style" to StringValueV1("filled")),
                      slots = mapOf("content" to listOf("session")),
                    ),
                ),
          )
        val created =
          envelope(
            server,
            ServeUiBuilderMcp.CREATE_DESIGN,
            """{"designId":"agent-screen","includeCatalog":true,"document":${json.encodeToString(DesignDocumentV1.serializer(), doc)}}""",
          )
        assertIs<SnapshotResponseV1>(response(created), created)
        val applied =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{
      "designId":"agent-screen","operationId":"wire-exportable-behavior","baseRevision":0,
      "operations":[
        {"type":"setStateVariable","name":"label","declaration":{"type":"value","valueType":"string","initialValue":"Ready","nullable":false,"persistence":"preview"}},
        {"type":"setProperty","nodeId":"session","property":"text","value":{"type":"state","variable":"label"}},
        {"type":"setEventBinding","nodeId":"button","event":"click","actions":[{"type":"set","variable":"label","value":"First"},{"type":"set","variable":"label","value":"Done"}]}
      ]
    }""",
          )
        assertIs<AcceptedOutcomeV1>(
          assertIs<OperationOutcomeResponseV1>(response(applied), applied).outcome,
          applied,
        )
        val exported =
          envelope(
            server,
            ServeUiBuilderMcp.EXPORT,
            """{"designId":"agent-screen","format":"compose"}""",
          )
        val artifact = assertIs<ExportResponseV1>(response(exported)).artifact
        assertEquals(emptyList(), artifact.diagnostics, artifact.content)
        assertTrue("mutableStateOf<kotlin.String>(\"Ready\")" in artifact.content, artifact.content)
        assertTrue("Text(text = label.value)" in artifact.content, artifact.content)
        assertTrue(
          "onClick = { label.value = \"First\"; label.value = \"Done\" }" in artifact.content,
          artifact.content,
        )
      }

      test("MCP exports stateful layout clicks as ordinary Compose modifiers") {
        org.junit.jupiter.api.Assumptions.assumeTrue(
          UiBuilderBuildFeatures.remoteCompose,
          "Enable with -PuiBuilderRemoteCompose=true",
        )
        val server = start(recordFile = ExportRecords.m3CatalogFile())
        val doc =
          json
            .decodeFromString<DesignDocumentV1>(
              File("../docs/design/evidence/ui-builder-live-document-preview/sample.document.json")
                .readText(),
            )
            .copy(
              id = "agent-screen",
              title = "Clickable state layout",
              catalogPin = document().catalogPin,
            )
        val created =
          envelope(
            server,
            ServeUiBuilderMcp.CREATE_DESIGN,
            """{"designId":"agent-screen","includeCatalog":true,"document":${json.encodeToString(DesignDocumentV1.serializer(), doc)}}""",
          )
        assertIs<SnapshotResponseV1>(response(created), created)
        val exported =
          envelope(
            server,
            ServeUiBuilderMcp.EXPORT,
            """{"designId":"agent-screen","revision":0,"format":"compose"}""",
          )
        val artifact = assertIs<ExportResponseV1>(response(exported)).artifact
        // Emitting is released behaviour now that the shared generator supports action lambdas.
        assertEquals(emptyList(), artifact.diagnostics, artifact.content)
        assertTrue(
          artifact.content.endsWith(
            File("../docs/design/fixtures/ui-builder/clickable-state-layout.kt.txt").readText(),
          ),
          artifact.content,
        )
      }

      test("MCP compiles unsaved document content without creating a design") {
        org.junit.jupiter.api.Assumptions.assumeTrue(
          UiBuilderBuildFeatures.remoteCompose,
          "Enable with -PuiBuilderRemoteCompose=true",
        )
        val format =
          ee.schimke.composeai.uibuilder.export.RemoteDocumentExportSupport.documentFormat
        if (System.getenv("VERIFY_REMOTE_DOCUMENT_EXPORTS") == "true") assertNotNull(format)
        org.junit.jupiter.api.Assumptions.assumeTrue(format != null)
        val server =
          start(recordFile = null, catalogSystemId = "remote-m3", withRemoteExports = true)
        val doc =
          json
            .decodeFromString<DesignDocumentV1>(
              File("../docs/design/evidence/ui-builder-live-document-preview/sample.document.json")
                .readText(),
            )
            .copy(revision = 19)
        val result =
          response(
            envelope(
              server,
              ServeUiBuilderMcp.EXPORT_DOCUMENT,
              """{"document":${json.encodeToString(DesignDocumentV1.serializer(), doc)},"format":"rc"}""",
            ),
          )
        val artifact = assertIs<ExportResponseV1>(result).artifact
        assertTrue(
          artifact.diagnostics.none { it.severity == DiagnosticSeverityV1.ERROR },
          artifact.toString(),
        )
        assertEquals(format, artifact.format)
        assertTrue(artifact.content.isNotBlank())
        assertTrue(
          assertIs<DesignsResponseV1>(response(envelope(server, ServeUiBuilderMcp.LIST_DESIGNS)))
            .designs
            .isEmpty(),
        )
      }

      test("MCP exports ordinary Remote roots without a component record or widget wrapper") {
        org.junit.jupiter.api.Assumptions.assumeTrue(
          UiBuilderBuildFeatures.remoteCompose,
          "Enable with -PuiBuilderRemoteCompose=true",
        )
        val server = start(recordFile = null, catalogSystemId = "remote-m3")
        val doc =
          json.decodeFromString<DesignDocumentV1>(
            File("../docs/design/evidence/ui-builder-live-document-preview/sample.document.json")
              .readText(),
          )
        val created =
          envelope(
            server,
            ServeUiBuilderMcp.CREATE_DESIGN,
            """{"designId":"${doc.id}","includeCatalog":true,"document":${json.encodeToString(DesignDocumentV1.serializer(), doc)}}""",
          )
        assertIs<SnapshotResponseV1>(response(created), created)
        val exported =
          envelope(
            server,
            ServeUiBuilderMcp.EXPORT,
            """{"designId":"${doc.id}","revision":0,"format":"compose"}""",
          )
        val artifact = assertIs<ExportResponseV1>(response(exported)).artifact
        assertEquals(emptyList(), artifact.diagnostics, artifact.content)
        // What the export emits is compose-ui-builder's: the server must hand back the library's
        // own
        // record-free output for the stored revision, not a restated copy of today's spelling.
        assertTrue(artifact.content.endsWith(libraryRemoteSource(server, doc.id)), artifact.content)
        val changed =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{"designId":"${doc.id}","baseRevision":0,"operationId":"change-page","operations":[{"type":"setStateVariable","name":"page","declaration":{"type":"value","valueType":"int","initialValue":20,"persistence":"preview"}}]}""",
          )
        assertIs<AcceptedOutcomeV1>(assertIs<OperationOutcomeResponseV1>(response(changed)).outcome)
        val next =
          assertIs<ExportResponseV1>(
              response(
                envelope(
                  server,
                  ServeUiBuilderMcp.EXPORT,
                  """{"designId":"${doc.id}","revision":1,"format":"compose"}""",
                ),
              ),
            )
            .artifact
        assertEquals(emptyList(), next.diagnostics, next.content)
        // The server exports the revision it was asked for: revision 1 carries the applied change.
        assertTrue(next.content.endsWith(libraryRemoteSource(server, doc.id)), next.content)
        assertTrue(next.content != artifact.content, "revision 1 must export the changed state")
      }

      test("MCP discovers and authors the same state selection as the inspector") {
        org.junit.jupiter.api.Assumptions.assumeTrue(
          UiBuilderBuildFeatures.remoteCompose,
          "Enable with -PuiBuilderRemoteCompose=true",
        )
        val server = start()
        val original = document()
        val doc =
          original.copy(
            nodes =
              original.nodes +
                ("column" to original.nodes.getValue("column").copy(componentId = "layout/box")),
          )
        val created =
          envelope(
            server,
            ServeUiBuilderMcp.CREATE_DESIGN,
            """{"designId":"agent-screen","includeCatalog":true,"document":${json.encodeToString(DesignDocumentV1.serializer(), doc)}}""",
          )
        assertIs<SnapshotResponseV1>(response(created), created)
        assertTrue("showByState" in created, created)
        val applied =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{
      "designId":"agent-screen","operationId":"select-child","baseRevision":0,
      "operations":[
        {"type":"setStateVariable","name":"page","declaration":{"type":"value","valueType":"int","initialValue":10,"nullable":false,"persistence":"preview"}},
        {"type":"setProperty","nodeId":"column","property":"showByState","value":{"type":"object","fields":{
          "selector":{"type":"state","variable":"page"},
          "cases":{"type":"object","fields":{"session":{"type":"int","value":10}}}
        }}}
      ]
    }""",
          )
        assertIs<AcceptedOutcomeV1>(
          assertIs<OperationOutcomeResponseV1>(response(applied), applied).outcome,
          applied,
        )
        val snapshot =
          assertIs<SnapshotResponseV1>(
              response(
                envelope(
                  server,
                  ServeUiBuilderMcp.GET_DESIGN,
                  """{"designId":"agent-screen","includeCatalog":true}""",
                ),
              ),
            )
            .snapshot
            .state
            .document
        val selection =
          assertIs<ee.schimke.composeai.uibuilder.protocol.ObjectValueV1>(
            snapshot.nodes.getValue("column").properties.getValue("showByState"),
          )
        assertEquals(
          "page",
          assertIs<ee.schimke.composeai.uibuilder.protocol.StateValueV1>(
              selection.fields.getValue("selector"),
            )
            .variable,
        )
        val refused =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{
      "designId":"agent-screen","operationId":"remove-selector","baseRevision":1,
      "operations":[{"type":"removeStateVariable","name":"page"}]
    }""",
          )
        assertIs<RejectedOutcomeV1>(assertIs<OperationOutcomeResponseV1>(response(refused)).outcome)
        assertTrue("showByState" in refused, refused)
      }

      test("an agent shares a design with somebody else and takes it back") {
        val server = start()
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"shared-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document().copy(id = "shared-screen"))}}""",
        )

        // Nobody but the owner, to begin with. The owner here is `operator`, because that is the
        // identity the token this test presents resolves to.
        val before =
          assertIs<DesignAccessResponseV1>(
            response(
              envelope(server, ServeUiBuilderMcp.DESIGN_ACCESS, """{"designId":"shared-screen"}"""),
            ),
          )
        assertEquals("operator", before.access.ownerActorId)
        assertEquals(emptyList(), before.access.actorGrants)

        // The access revision is deliberately NOT an argument: the tool reads it, so an agent asked
        // to
        // "share this with @colleague" can do exactly that in one call.
        val shared =
          assertIs<DesignAccessResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.SHARE_DESIGN,
                """{"designId":"shared-screen","actorId":"github:colleague","role":"editor"}""",
              ),
            ),
          )
        val grant = shared.access.actorGrants.single()
        assertEquals("github:colleague", grant.actorId)
        assertEquals(DesignAccessRoleV1.EDITOR, grant.role)
        assertEquals(
          listOf(
            DesignAccessActionV1.READ,
            DesignAccessActionV1.WRITE,
            DesignAccessActionV1.EXPORT,
          ),
          grant.allowedActions,
          "an editor may not manage access: being shared with is not the power to share on",
        )

        val revoked =
          assertIs<DesignAccessResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.SHARE_DESIGN,
                """{"designId":"shared-screen","actorId":"github:colleague","revoke":true}""",
              ),
            ),
          )
        assertEquals(emptyList(), revoked.access.actorGrants)
      }

      test("a snapshot leaves the catalog out unless asked, and is small") {
        val server = start()
        val created =
          envelope(
            server,
            ServeUiBuilderMcp.CREATE_DESIGN,
            """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
          )
        val read = envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"agent-screen"}""")
        for (reply in listOf(created, read)) {
          val snapshot =
            Json.parseToJsonElement(reply)
              .jsonObject["response"]!!
              .jsonObject["snapshot"]!!
              .jsonObject
          // Dropped, not blanked: an agent reading the reply sees an absence, and the document's
          // own
          // `catalogPin` still names the catalog exactly.
          assertNull(snapshot["catalog"], reply)
          assertEquals(
            CATALOG_SYSTEM_ID,
            snapshot["state"]!!
              .jsonObject["document"]!!
              .jsonObject["catalogPin"]!!
              .jsonObject["systemId"]!!
              .jsonPrimitive
              .content,
          )
          // The whole point: a two-node design is a couple of KB, not sixty.
          assertTrue(reply.length < 4_000, "${reply.length} bytes: $reply")
        }

        // The released shape, byte for byte, when the caller wants it.
        val whole =
          envelope(
            server,
            ServeUiBuilderMcp.GET_DESIGN,
            """{"designId":"agent-screen","includeCatalog":true}""",
          )
        val snapshot = assertIs<SnapshotResponseV1>(response(whole)).snapshot
        assertEquals(CATALOG_SYSTEM_ID, snapshot.catalog.benchmark.catalogSystemId)
        assertTrue(whole.length > read.length * 5, "${whole.length} vs ${read.length}")
      }

      test("the catalog list is a summary carrying the pin, with the whole capability on request") {
        val server = start()
        val summary =
          Json.parseToJsonElement(envelope(server, ServeUiBuilderMcp.LIST_CATALOGS)).jsonObject
        assertEquals(
          "compose-preview/ui-builder-catalog-summary/v1",
          summary["schema"]!!.jsonPrimitive.content,
        )
        val catalog = summary["catalogs"]!!.jsonArray.single().jsonObject
        assertEquals(CATALOG_SYSTEM_ID, catalog["systemId"]!!.jsonPrimitive.content)
        // The catalog pin a document must carry, now spelled out so agents needn't guess the
        // digest.
        assertEquals(
          CatalogReferenceV1(CATALOG_SYSTEM_ID, "candidate", "candidate", "candidate"),
          json.decodeFromJsonElement(CatalogReferenceV1.serializer(), catalog["catalogPin"]!!),
        )
        val components = catalog["components"]!!.jsonArray.map { it.jsonObject }
        val text = components.single { it["id"]!!.jsonPrimitive.content == "m3/text" }
        val properties = text["properties"]!!.jsonArray.map { it.jsonPrimitive.content }
        // Required, and restricted, read off the row: what a mutation has to get right.
        assertTrue("text:string!" in properties, properties.toString())
        assertTrue(
          properties.any { it.startsWith("style:string=displayLarge|") },
          properties.toString(),
        )
        val column = components.single { it["id"]!!.jsonPrimitive.content == "layout/column" }
        val slots = column["slots"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue(slots.any { it.startsWith("children[0..*]") }, slots.toString())
        assertTrue("padding" in catalog["modifiers"]!!.jsonArray.map { it.jsonPrimitive.content })
        // What authoring does not need is not there.
        assertNull(text["wasm"])
        assertNull(text["svg"])
        assertNull(text["code"])
        // A generated inventory isn't inlined: `m3/icon`.`iconKey` is the whole Material icon set,
        // which would bloat the summary. It reports size and how to get the values (`full`).
        val icon = components.single { it["id"]!!.jsonPrimitive.content == "m3/icon" }
        val iconProperties = icon["properties"]!!.jsonArray.map { it.jsonPrimitive.content }
        val iconKey = iconProperties.single { it.startsWith("iconKey:") }
        assertTrue(
          Regex("""^iconKey:string!?=<\d{3,} values; ask for full>$""").matches(iconKey),
          iconKey,
        )
        // And a list a person authored is still spelled out — the cap is for inventories, not for
        // every enumeration. `m3/text`.`style` is fifteen typography roles and stays legible.
        assertTrue(
          properties.any {
            it.startsWith("style:string=displayLarge|") && it.endsWith("|labelSmall")
          },
          properties.toString(),
        )

        // The whole point: on this catalog the released envelope is about 58 KB and this about 12.
        val summaryBytes = summary.toString().length
        assertTrue(summaryBytes < 16_000, "$summaryBytes bytes: $summary")

        // `full` is the released envelope, with everything.
        val whole = envelope(server, ServeUiBuilderMcp.LIST_CATALOGS, """{"full":true}""")
        val listed = assertIs<CatalogsResponseV1>(response(whole))
        assertEquals(CATALOG_SYSTEM_ID, listed.catalogs.single().benchmark.catalogSystemId)
        assertTrue(whole.length > summaryBytes * 4, "${whole.length} vs $summaryBytes")

        // And either can be narrowed to the components a call is about.
        val narrowed =
          envelope(
            server,
            ServeUiBuilderMcp.LIST_CATALOGS,
            """{"full":true,"componentIds":["m3/text","layout/column"]}""",
          )
        assertEquals(
          listOf("layout/column", "m3/text"),
          assertIs<CatalogsResponseV1>(response(narrowed))
            .catalogs
            .single()
            .components
            .map { it.componentId }
            .sorted(),
        )
      }

      test("component search returns only the matching summaries") {
        val server = start()

        val hits =
          Json.parseToJsonElement(
              envelope(server, ServeUiBuilderMcp.SEARCH_COMPONENTS, """{"query":"TEXT"}"""),
            )
            .jsonObject
        val components =
          hits.getValue("catalogs").jsonArray.single().jsonObject.getValue("components")
        val ids = components.jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content }
        assertTrue("m3/text" in ids, ids.toString())
        assertTrue("layout/column" !in ids, ids.toString())

        val none =
          Json.parseToJsonElement(
              envelope(
                server,
                ServeUiBuilderMcp.SEARCH_COMPONENTS,
                """{"query":"no-such-thing"}""",
              ),
            )
            .jsonObject
        assertTrue(none.getValue("catalogs").jsonArray.isEmpty(), none.toString())
      }

      test("component search ignores case and separators and puts the named component first") {
        val server = start()

        fun search(arguments: String): List<String> =
          Json.parseToJsonElement(envelope(server, ServeUiBuilderMcp.SEARCH_COMPONENTS, arguments))
            .jsonObject
            .getValue("catalogs")
            .jsonArray
            .flatMap { catalog ->
              catalog.jsonObject.getValue("components").jsonArray.map {
                it.jsonObject.getValue("id").jsonPrimitive.content
              }
            }

        // How the eval asked for it; only `text-field` used to find anything.
        for (query in listOf("text field", "textfield", "TextField", "text_field", "Text-Field")) {
          val ids = search("""{"query":"$query"}""")
          assertEquals("m3/text-field", ids.firstOrNull(), "$query: $ids")
          assertTrue("layout/column" !in ids, "$query: $ids")
        }
      }

      test(
        "component search takes catalogSystemId for catalog and refuses a catalog it does not have",
      ) {
        val server = start()

        fun catalogs(arguments: String): List<String> =
          Json.parseToJsonElement(envelope(server, ServeUiBuilderMcp.SEARCH_COMPONENTS, arguments))
            .jsonObject
            .getValue("catalogs")
            .jsonArray
            .map { it.jsonObject.getValue("systemId").jsonPrimitive.content }

        assertEquals(
          listOf(CATALOG_SYSTEM_ID),
          catalogs("""{"query":"text","catalog":"$CATALOG_SYSTEM_ID"}"""),
        )
        assertEquals(
          listOf(CATALOG_SYSTEM_ID),
          catalogs("""{"query":"text","catalogSystemId":"$CATALOG_SYSTEM_ID"}"""),
        )
        // A misspelt or unknown catalog used to be ignored or to answer an empty list, which reads
        // as "no such component" rather than "no such catalog".
        val unknown =
          call(
            server,
            ServeUiBuilderMcp.SEARCH_COMPONENTS,
            """{"query":"text","catalog":"m4-catalog"}""",
          )
        assertEquals("true", unknown["isError"]?.jsonPrimitive?.content, unknown.toString())
        val text = unknown["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        assertTrue(text.contains(CATALOG_SYSTEM_ID), text)
        val conflicting =
          call(
            server,
            ServeUiBuilderMcp.SEARCH_COMPONENTS,
            """{"query":"text","catalog":"$CATALOG_SYSTEM_ID","catalogSystemId":"other"}""",
          )
        assertEquals("true", conflicting["isError"]?.jsonPrimitive?.content, conflicting.toString())
      }

      test("an optional property can be unset with null, and a required one cannot") {
        val server = start()
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        fun set(operationId: String, baseRevision: Long, mutation: DesignMutationV1) =
          response(
            envelope(
              server,
              ServeUiBuilderMcp.APPLY,
              """{"designId":"agent-screen","operationId":"$operationId","baseRevision":$baseRevision,"operations":${json.encodeToString(ListSerializer(DesignMutationV1.serializer()), listOf(mutation))}}""",
            ),
          )

        // Try a property, then take it back — the shape of an edit an export diagnostic prompts.
        assertIs<AcceptedOutcomeV1>(
          assertIs<OperationOutcomeResponseV1>(
              set(
                "try",
                0,
                SetPropertyMutationV1("column", "verticalArrangement", StringValueV1("center")),
              ),
            )
            .outcome,
        )
        assertIs<AcceptedOutcomeV1>(
          assertIs<OperationOutcomeResponseV1>(
              set("unset", 1, SetPropertyMutationV1("column", "verticalArrangement", NullValueV1)),
            )
            .outcome,
        )
        val column =
          Json.parseToJsonElement(
              envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"agent-screen"}"""),
            )
            .jsonObject["response"]!!
            .jsonObject["snapshot"]!!
            .jsonObject["state"]!!
            .jsonObject["document"]!!
            .jsonObject["nodes"]!!
            .jsonObject["column"]!!
            .jsonObject
        // Back as it was: the node is there, and the property is gone rather than null.
        assertFalse(
          "verticalArrangement" in (column["properties"]?.jsonObject ?: emptyMap()),
          column.toString(),
        )

        // A required property stays required, and the refusal names the node and the field.
        val refused =
          assertIs<RejectedOutcomeV1>(
            assertIs<OperationOutcomeResponseV1>(
                set("unset-text", 2, SetPropertyMutationV1("session", "text", NullValueV1)),
              )
              .outcome,
          )
        assertEquals(RejectionCodeV1.INVALID_DOCUMENT, refused.code)
        assertEquals("required property text is missing", refused.message)
        assertEquals("session", refused.nodeId)
        assertEquals("text", refused.field)
      }

      test("an agent replaces a document and moves its canonical home with idempotent retries") {
        val server = start()
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"authoritative","document":${json.encodeToString(DesignDocumentV1.serializer(), document().copy(id = "authoritative"))}}""",
        )
        fun snapshot() =
          assertIs<SnapshotResponseV1>(
              response(
                envelope(
                  server,
                  ServeUiBuilderMcp.GET_DESIGN,
                  """{"designId":"authoritative","includeCatalog":true}""",
                ),
              ),
            )
            .snapshot

        val initial = snapshot().state.document
        val replacement = initial.copy(title = "Saved from a temporary copy")
        val replaceArguments =
          """{"designId":"authoritative","operationId":"replace-1","baseRevision":0,"document":${json.encodeToString(DesignDocumentV1.serializer(), replacement)}}"""
        // The R3 text fallback: a dry run validates, writes nothing, and lists the person's
        // choices.
        fun decision(tool: String, arguments: String): JsonObject =
          json.parseToJsonElement(envelope(server, tool, arguments)).jsonObject
        val replaceDecision =
          decision(
            ServeUiBuilderMcp.REPLACE_DESIGN_DOCUMENT,
            replaceArguments.dropLast(1) + ""","dryRun":true}""",
          )
        assertEquals(
          ServeUiBuilderMcp.DECISION_SCHEMA,
          replaceDecision["schema"]!!.jsonPrimitive.content,
        )
        assertEquals(
          listOf("save-back", "create-new", "discard", "keep"),
          replaceDecision["options"]!!.jsonArray.map {
            it.jsonObject["id"]!!.jsonPrimitive.content
          },
        )
        assertEquals(0, snapshot().state.document.revision)
        val dryMoveHome = assertNotNull(initial.home)
        val moveDecision =
          decision(
            ServeUiBuilderMcp.MOVE_DESIGN_HOME,
            """{"designId":"authoritative","operationId":"dry-move","baseRevision":0,"sourceHome":${json.encodeToString(DesignHomeV1.serializer(), dryMoveHome)},"targetHome":${json.encodeToString(DesignHomeV1.serializer(), DesignHomeV1.Repo("designs/authoritative.uid"))},"dryRun":true}""",
          )
        assertEquals("move-design-home", moveDecision["decision"]!!.jsonPrimitive.content)
        assertEquals(
          listOf("move", "cancel"),
          moveDecision["options"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content },
        )
        assertEquals(dryMoveHome, snapshot().state.document.home)
        val replaced =
          assertIs<AcceptedOutcomeV1>(
            assertIs<OperationOutcomeResponseV1>(
                response(
                  envelope(server, ServeUiBuilderMcp.REPLACE_DESIGN_DOCUMENT, replaceArguments),
                ),
              )
              .outcome,
          )
        assertEquals(1, replaced.committedRevision)
        assertEquals("Saved from a temporary copy", snapshot().state.document.title)
        // A retry with the same operation id returns the original outcome without a second
        // revision.
        val replaceReplay =
          assertIs<AcceptedOutcomeV1>(
            assertIs<OperationOutcomeResponseV1>(
                response(
                  envelope(server, ServeUiBuilderMcp.REPLACE_DESIGN_DOCUMENT, replaceArguments),
                ),
              )
              .outcome,
          )
        assertEquals(replaced.copy(idempotentReplay = true), replaceReplay)
        assertEquals(1, snapshot().state.document.revision)

        val sourceHome = assertNotNull(snapshot().state.document.home)
        val targetHome = DesignHomeV1.Repo("designs/authoritative.uid")
        val moveArguments =
          """{"designId":"authoritative","operationId":"move-1","baseRevision":1,"sourceHome":${json.encodeToString(DesignHomeV1.serializer(), sourceHome)},"targetHome":${json.encodeToString(DesignHomeV1.serializer(), targetHome)}}"""
        val moved =
          assertIs<AcceptedOutcomeV1>(
            assertIs<OperationOutcomeResponseV1>(
                response(envelope(server, ServeUiBuilderMcp.MOVE_DESIGN_HOME, moveArguments)),
              )
              .outcome,
          )
        assertEquals(2, moved.committedRevision)
        assertEquals(targetHome, snapshot().state.document.home)
        val moveReplay =
          assertIs<AcceptedOutcomeV1>(
            assertIs<OperationOutcomeResponseV1>(
                response(envelope(server, ServeUiBuilderMcp.MOVE_DESIGN_HOME, moveArguments)),
              )
              .outcome,
          )
        assertEquals(moved.copy(idempotentReplay = true), moveReplay)
        assertEquals(2, snapshot().state.document.revision)

        val stale =
          assertIs<RejectedOutcomeV1>(
            assertIs<OperationOutcomeResponseV1>(
                response(
                  envelope(
                    server,
                    ServeUiBuilderMcp.MOVE_DESIGN_HOME,
                    """{"designId":"authoritative","operationId":"stale-move","baseRevision":1,"sourceHome":${json.encodeToString(DesignHomeV1.serializer(), sourceHome)},"targetHome":${json.encodeToString(DesignHomeV1.serializer(), targetHome)}}""",
                  ),
                ),
              )
              .outcome,
          )
        assertEquals(RejectionCodeV1.REVISION_MISMATCH, stale.code)
      }

      test("an agent renames its design and deletes it when it is done") {
        val server = start()
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"probe","document":${json.encodeToString(DesignDocumentV1.serializer(), document().copy(id = "probe", title = "Delegation works"))}}""",
        )

        val renamed =
          Json.parseToJsonElement(
              envelope(
                server,
                ServeUiBuilderMcp.RENAME_DESIGN,
                """{"designId":"probe","title":"Discord client"}""",
              ),
            )
            .jsonObject
        assertEquals(
          "compose-preview/ui-builder-design-renamed/v1",
          renamed["schema"]!!.jsonPrimitive.content,
        )
        val entry = renamed["design"]!!.jsonObject
        assertEquals("Discord client", entry["title"]!!.jsonPrimitive.content)
        // The revision did not move: a title is not design content, and an edit in flight against
        // revision 0 is still against revision 0.
        assertEquals("0", entry["revision"]!!.jsonPrimitive.content)
        val listed =
          assertIs<DesignsResponseV1>(
            response(envelope(server, ServeUiBuilderMcp.LIST_DESIGNS, """{"limit":10}""")),
          )
        assertEquals("Discord client", listed.designs.single { it.designId == "probe" }.title)

        val deleted =
          Json.parseToJsonElement(
              envelope(server, ServeUiBuilderMcp.DELETE_DESIGN, """{"designId":"probe"}"""),
            )
            .jsonObject
        assertEquals(
          "compose-preview/ui-builder-design-deleted/v1",
          deleted["schema"]!!.jsonPrimitive.content,
        )
        assertEquals("probe", deleted["designId"]!!.jsonPrimitive.content)
        assertNotNull(deleted["restorableUntilEpochMillis"]?.jsonPrimitive?.longOrNull)
        // Gone from every angle, and a second delete is the service's own "not found" rather than a
        // silent yes.
        assertEquals(
          ServiceErrorCodeV1.NOT_FOUND,
          assertIs<ErrorResponseV1>(
              response(envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"probe"}""")),
            )
            .error
            .code,
        )
        assertEquals(
          ServiceErrorCodeV1.NOT_FOUND,
          assertIs<ErrorResponseV1>(
              response(
                envelope(server, ServeUiBuilderMcp.DELETE_DESIGN, """{"designId":"probe"}"""),
              ),
            )
            .error
            .code,
        )
        assertTrue(
          assertIs<DesignsResponseV1>(
              response(envelope(server, ServeUiBuilderMcp.LIST_DESIGNS, """{"limit":10}""")),
            )
            .designs
            .none { it.designId == "probe" },
        )

        // But it is in the trash, and comes back whole, title and all.
        val trash =
          Json.parseToJsonElement(envelope(server, ServeUiBuilderMcp.LIST_TRASH, "{}")).jsonObject
        assertEquals("compose-preview/ui-builder-trash/v1", trash["schema"]!!.jsonPrimitive.content)
        assertEquals(
          listOf("probe"),
          trash["designs"]!!.jsonArray.map { it.jsonObject["designId"]!!.jsonPrimitive.content },
        )
        val restored =
          Json.parseToJsonElement(
              envelope(server, ServeUiBuilderMcp.RESTORE_DESIGN, """{"designId":"probe"}"""),
            )
            .jsonObject
        assertEquals(
          "compose-preview/ui-builder-design-restored/v1",
          restored["schema"]!!.jsonPrimitive.content,
        )
        assertEquals(
          "Discord client",
          restored["design"]!!.jsonObject["title"]!!.jsonPrimitive.content,
        )
        assertTrue(
          assertIs<DesignsResponseV1>(
              response(envelope(server, ServeUiBuilderMcp.LIST_DESIGNS, """{"limit":10}""")),
            )
            .designs
            .any { it.designId == "probe" },
          "listed again",
        )
      }

      test("the tools are listed only where a UI builder is actually served") {
        val withBuilder = tools(start())
        assertTrue(ServeUiBuilderMcp.TOOL_NAMES.all { it in withBuilder }, withBuilder.toString())

        running?.close()
        running = null
        // A box that serves no builder does not advertise the door. Listed-and-failing would tell
        // an
        // agent this server can do something it cannot, which is worse than silence.
        val without = tools(start(withUiBuilder = false))
        assertTrue(ServeUiBuilderMcp.TOOL_NAMES.none { it in without }, without.toString())
        assertTrue("catalog_render_preview" in without, without.toString())
      }

      test("home mutation schema advertises the closed server and repo variants") {
        val move =
          toolDefinitions(start()).single {
            it["name"]!!.jsonPrimitive.content == ServeUiBuilderMcp.MOVE_DESIGN_HOME
          }
        val properties = move["inputSchema"]!!.jsonObject["properties"]!!.jsonObject
        val target = properties["targetHome"]!!.jsonObject
        val sourceChoices = properties["sourceHome"]!!.jsonObject["anyOf"]!!.jsonArray
        assertEquals("null", sourceChoices.first().jsonObject["type"]!!.jsonPrimitive.content)
        assertHomeSchema(sourceChoices.last().jsonObject)
        assertHomeSchema(target)
      }

      test("the native render tool returns a stable refusal where the host cannot compile") {
        // A server with a builder advertises the same authoring surface with or without a compiler,
        // so
        // clients branch on a stable code.
        val server = start()
        val withoutCompiler = tools(server)
        assertTrue(
          ServeUiBuilderMcp.TOOL_NAMES.all { it in withoutCompiler },
          withoutCompiler.toString(),
        )
        assertTrue(ServeUiBuilderMcp.NATIVE_TOOL_NAMES.all { it in withoutCompiler })

        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        val refusal =
          json.decodeFromString<NativePreviewRefusalV1>(
            envelope(
              server,
              ServeUiBuilderMcp.RENDER_NATIVE,
              """{"designId":"agent-screen"}""",
            ),
          )
        assertEquals(ServeUiBuilderMcp.NATIVE_RENDER_UNAVAILABLE, refusal.code)
        assertTrue(refusal.reasons.single().contains("no native render lane"), refusal.toString())
      }

      test("the asset tool appears only where the host keeps design assets, and puts a picture") {
        val withoutStore = tools(start())
        assertTrue(
          ServeUiBuilderMcp.ASSET_TOOL_NAMES.none { it in withoutStore },
          withoutStore.toString(),
        )
        running?.close()
        running = null

        val server = start(withAssets = true)
        assertTrue(ServeUiBuilderMcp.ASSET_TOOL_NAMES.all { it in tools(server) })
        val designId = document().id
        val documentJson = json.encodeToString(DesignDocumentV1.serializer(), document())
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          "{\"designId\":\"$designId\",\"document\":$documentJson}",
        )

        // Bytes behind a key, then a node naming the key.
        val stored =
          response(
            envelope(
              server,
              ServeUiBuilderMcp.PUT_ASSET,
              putAssetArguments(designId, "avatar-lain", PNG_HEADER),
            ),
          )
        val accepted =
          assertIs<AcceptedOutcomeV1>(assertIs<OperationOutcomeResponseV1>(stored).outcome)
        assertEquals(1, accepted.committedRevision)

        val snapshot =
          assertIs<SnapshotResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.GET_DESIGN,
                "{\"designId\":\"$designId\",\"includeCatalog\":true}",
              ),
            ),
          )
        val binding = snapshot.snapshot.state.document.assets.getValue("avatar-lain")
        assertEquals("image/png", binding.mediaType)
        assertTrue(binding.contentDigest.startsWith("sha256:"), binding.contentDigest)

        // Not an image: the service's refusal, in the envelope, rather than a tool error.
        val refused =
          response(
            envelope(
              server,
              ServeUiBuilderMcp.PUT_ASSET,
              putAssetArguments(designId, "junk", "nope".encodeToByteArray()),
            ),
          )
        assertEquals(ServiceErrorCodeV1.BAD_REQUEST, assertIs<ErrorResponseV1>(refused).error.code)

        // A node naming the key: unresolvable `assetKey`s are refused at commit, so the pinned
        // key's
        // node commits and a guessed key's doesn't.
        fun insertPhoto(operationId: String, baseRevision: Long, key: String) =
          response(
            envelope(
              server,
              ServeUiBuilderMcp.APPLY,
              "{\"designId\":\"$designId\",\"operationId\":\"$operationId\",\"baseRevision\":" +
                "$baseRevision,\"operations\":[{\"type\":\"insertNode\",\"node\":{\"id\":" +
                "\"$operationId\",\"componentId\":\"asset/image\",\"properties\":{\"assetKey\":" +
                "{\"type\":\"assetKey\",\"value\":\"$key\"}},\"modifiers\":[{\"type\":\"size\"," +
                "\"widthDp\":40,\"heightDp\":40}]},\"location\":{\"parent\":{\"nodeId\":" +
                "\"column\",\"slot\":\"children\"}}}]}",
            ),
          )
        val committed =
          assertIs<OperationOutcomeResponseV1>(
            insertPhoto("photo", accepted.committedRevision, "avatar-lain"),
          )
        assertIs<AcceptedOutcomeV1>(committed.outcome, committed.toString())
        val guessed =
          assertIs<OperationOutcomeResponseV1>(
            insertPhoto("guess", accepted.committedRevision + 1, "avatar-nobody"),
          )
        val rejection = assertIs<RejectedOutcomeV1>(guessed.outcome)
        assertEquals(RejectionCodeV1.INVALID_PROPERTY, rejection.code)
        assertTrue(rejection.message.contains("avatar-nobody"), rejection.message)
      }

      test("the reference tools exist only where references are kept, with typed replies") {
        assertTrue(
          ServeUiBuilderMcp.REFERENCE_TOOL_NAMES.none { it in tools(start(withPngExport = true)) },
        )
        running?.close()
        val server = start(withPngExport = true, withReferences = true)
        val definitions = toolDefinitions(server)
        ServeUiBuilderMcp.REFERENCE_TOOL_NAMES.forEach { name ->
          val definition = definitions.single { it["name"]!!.jsonPrimitive.content == name }
          assertNotNull(definition["outputSchema"], definition.toString())
        }
      }

      test("an agent attaches a reference and is told what it is against the frame") {
        val server = start(withPngExport = true, withReferences = true)
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        // A 2x crop of a 160 x 28 dp label: a region, comparable only at its actual size.
        val attached =
          envelope(
            server,
            ServeUiBuilderMcp.SET_REFERENCE,
            referenceArguments(
              "agent-screen",
              png(320, 56) { fillRect(0, 0, 320, 56) },
              extra =
                ",\"name\":\"title\",\"density\":2," +
                  "\"sourceUrl\":\"https://www.figma.com/design/AbCdEf1234567890/App?node-id=1-2\"",
            ),
          )
        val reply = Json.parseToJsonElement(attached).jsonObject
        assertEquals("true", reply["attached"]!!.jsonPrimitive.content)
        assertEquals("title@2x", reply["reference"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        val facts = reply["facts"]!!.jsonObject
        assertEquals("region", facts["kind"]!!.jsonPrimitive.content)
        assertEquals(160, facts["widthDp"]!!.jsonPrimitive.content.toInt())
        assertEquals("actual", facts["recommendedFit"]!!.jsonPrimitive.content)
        assertTrue(reply["notes"]!!.jsonArray.isNotEmpty(), attached)

        // A picture that is not one is refused with the reason, and the attached one survives.
        val refused =
          call(
            server,
            ServeUiBuilderMcp.SET_REFERENCE,
            """{"designId":"agent-screen","imageBase64":"${java.util.Base64.getEncoder().encodeToString("hello".toByteArray())}"}""",
          )
        assertEquals("true", refused["isError"]?.jsonPrimitive?.content, refused.toString())

        val cleared =
          envelope(
            server,
            ServeUiBuilderMcp.SET_REFERENCE,
            """{"designId":"agent-screen","clear":true}""",
          )
        assertEquals(
          "false",
          Json.parseToJsonElement(cleared).jsonObject["attached"]!!.jsonPrimitive.content,
        )
        val nothing =
          call(server, ServeUiBuilderMcp.COMPARE_REFERENCE, """{"designId":"agent-screen"}""")
        assertEquals("true", nothing["isError"]?.jsonPrimitive?.content, nothing.toString())
      }

      test("comparing finds the differences and proposes the edit that lines a layer up") {
        val box = ServeUiBuilderView.Box(16, 24, 200, 40)
        val server =
          start(
            withPngExport = true,
            withReferences = true,
            nativePreview =
              UiBuilderNativePreviewLane { _, _ ->
                UiBuilderNativePreviewOutcome.Rendered(
                  response =
                    PlaygroundRunResponse(
                      previewId = "generated",
                      previewToken = "token",
                      image =
                        java.util.Base64.getEncoder()
                          .encodeToString(png(400, 800) { label(this, 24, 34) }),
                    ),
                  taggedNodeIds = listOf("column", "session"),
                  nodeBounds =
                    mapOf(
                      "column" to AnnotationBounds(x = 0, y = 0, width = 400, height = 800),
                      "session" to
                        AnnotationBounds(
                          x = box.x,
                          y = box.y,
                          width = box.width,
                          height = box.height,
                        ),
                    ),
                )
              },
          )
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        // The mock: the same label, 10 dp right and 6 dp down.
        envelope(
          server,
          ServeUiBuilderMcp.SET_REFERENCE,
          referenceArguments("agent-screen", png(400, 800) { label(this, 34, 40) }),
        )

        // Differences alone measure the PNG export, which reports no boxes: regions, unattributed.
        val differences =
          Json.parseToJsonElement(
              envelope(
                server,
                ServeUiBuilderMcp.COMPARE_REFERENCE,
                """{"designId":"agent-screen"}""",
              ),
            )
            .jsonObject
        assertEquals("export", differences["renderer"]!!.jsonPrimitive.content)
        assertEquals("screen", differences["facts"]!!.jsonObject["kind"]!!.jsonPrimitive.content)
        val diff = differences["differences"]!!.jsonObject
        assertTrue(diff["mismatch"]!!.jsonPrimitive.content.toDouble() > 0.0, diff.toString())
        assertTrue(diff["regions"]!!.jsonArray.isNotEmpty(), diff.toString())
        assertTrue(differences["notes"]!!.jsonArray.isNotEmpty(), differences.toString())

        // Naming a layer measures the native render and proposes the edit.
        val matched =
          Json.parseToJsonElement(
              envelope(
                server,
                ServeUiBuilderMcp.COMPARE_REFERENCE,
                """{"designId":"agent-screen","nodeIds":["session"],"differences":false}""",
              ),
            )
            .jsonObject
        assertEquals("native", matched["renderer"]!!.jsonPrimitive.content)
        val layer = matched["layers"]!!.jsonArray.single().jsonObject
        assertEquals("pixels", layer["source"]!!.jsonPrimitive.content, layer.toString())
        val alignment = layer["alignment"]!!.jsonObject
        assertEquals(10, alignment["moveXDp"]!!.jsonPrimitive.content.toInt(), layer.toString())
        assertEquals(6, alignment["moveYDp"]!!.jsonPrimitive.content.toInt(), layer.toString())
        val operations = layer["operations"]!!.jsonArray
        assertEquals("setModifiers", operations.single().jsonObject["type"]!!.jsonPrimitive.content)

        // And the operations are exactly what ui_builder_apply takes.
        val applied =
          envelope(
            server,
            ServeUiBuilderMcp.APPLY,
            """{"designId":"agent-screen","operationId":"align-1","baseRevision":0,"operations":$operations}""",
          )
        assertIs<AcceptedOutcomeV1>(
          assertIs<OperationOutcomeResponseV1>(response(applied)).outcome,
          applied,
        )
      }

      test("ui_builder_view is declared read-gated and opens in the MCP App viewer") {
        val server = start(withPngExport = true)

        val view =
          toolDefinitions(server).single {
            it["name"]!!.jsonPrimitive.content == ServeUiBuilderMcp.VIEW
          }
        assertEquals(
          ServeCatalogMcp.MCP_APP_VIEWER_URI,
          view["_meta"]!!.jsonObject["ui"]!!.jsonObject["resourceUri"]!!.jsonPrimitive.content,
        )
        val properties = view["inputSchema"]!!.jsonObject["properties"]!!.jsonObject
        assertTrue(
          listOf("designId", "revision", "viewport", "include", "selection", "renderer", "inline")
            .all {
              it in properties
            },
          properties.toString(),
        )
      }

      test(
        "ui_builder_view outlines the selection, reports its box and the pins, and links a PNG that resolves",
      ) {
        val selected = ServeUiBuilderView.Box(16, 24, 200, 40)
        val server =
          start(
            withComments = true,
            nativePreview =
              UiBuilderNativePreviewLane { _, _ ->
                UiBuilderNativePreviewOutcome.Rendered(
                  response =
                    PlaygroundRunResponse(
                      previewId = "generated",
                      previewToken = "token",
                      image = java.util.Base64.getEncoder().encodeToString(VIEW_FRAME),
                    ),
                  taggedNodeIds = listOf("column", "session"),
                  nodeBounds =
                    mapOf(
                      "column" to AnnotationBounds(x = 0, y = 0, width = 400, height = 800),
                      "session" to
                        AnnotationBounds(
                          x = selected.x,
                          y = selected.y,
                          width = selected.width,
                          height = selected.height,
                        ),
                    ),
                )
              },
          )
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        envelope(
          server,
          ServeUiBuilderMcp.POST_COMMENT,
          """{"designId":"agent-screen","nodeId":"session","body":"The keynote title is cramped"}""",
        )
        envelope(
          server,
          ServeUiBuilderMcp.POST_COMMENT,
          """{"designId":"agent-screen","x":0.5,"y":0.25,"body":"Too much empty space here"}""",
        )

        val result =
          call(
            server,
            ServeUiBuilderMcp.VIEW,
            """{"designId":"agent-screen","selection":["session"],"renderer":"native","include":["selection","comments","bounds"]}""",
          )
        assertEquals(null, result["isError"], result.toString())
        val content = result["content"]!!.jsonArray.map { it.jsonObject }
        val view =
          Json.parseToJsonElement(content.first()["text"]!!.jsonPrimitive.content).jsonObject
        assertTypedView(server, result, view)
        assertFalse("imageBase64" in view, "the picture must not travel as text")
        assertEquals("agent-screen", view["designId"]!!.jsonPrimitive.content)
        assertEquals(0L, view["revision"]!!.jsonPrimitive.content.toLong())
        assertEquals("native", view["renderer"]!!.jsonPrimitive.content)

        // The selected node's box, in the returned image's pixels.
        val session =
          view["nodes"]!!
            .jsonArray
            .map { it.jsonObject }
            .single { it["nodeId"]!!.jsonPrimitive.content == "session" }
        assertEquals("true", session["selected"]!!.jsonPrimitive.content)
        assertEquals(
          listOf(selected.x, selected.y, selected.width, selected.height),
          listOf("x", "y", "width", "height").map { session[it]!!.jsonPrimitive.content.toInt() },
        )

        // Both threads are pinned: one at the node's corner, one at its frame fraction.
        val pins = view["comments"]!!.jsonArray.map { it.jsonObject }
        assertEquals(2, pins.size, pins.toString())
        assertTrue(pins.all { it["placed"]!!.jsonPrimitive.content == "true" }, pins.toString())
        val nodePin = pins.single { it["anchor"]!!.jsonPrimitive.content == "node" }
        assertEquals(selected.x, nodePin["x"]!!.jsonPrimitive.content.toInt())
        assertEquals(selected.y, nodePin["y"]!!.jsonPrimitive.content.toInt())
        val pointPin = pins.single { it["anchor"]!!.jsonPrimitive.content == "point" }
        assertEquals(200, pointPin["x"]!!.jsonPrimitive.content.toInt())
        assertEquals(200, pointPin["y"]!!.jsonPrimitive.content.toInt())

        // A link by default, not bytes; and the link is a picture anybody holding it can fetch.
        assertTrue(
          content.none { it["type"]!!.jsonPrimitive.content == "image" },
          content.toString(),
        )
        val link = content.single { it["type"]!!.jsonPrimitive.content == "resource_link" }
        val url = link["uri"]!!.jsonPrimitive.content
        assertTrue(url.startsWith("$PUBLIC_ORIGIN${ServeCatalogMcp.IMAGE_URL_PATH}?"), url)
        assertEquals(url, view["image"]!!.jsonObject["url"]!!.jsonPrimitive.content)
        val png =
          client
            .newCall(
              Request.Builder()
                .url(url.replace(PUBLIC_ORIGIN, "http://127.0.0.1:${server.server.port}"))
                .build(),
            )
            .execute()
            .use {
              assertEquals(200, it.code)
              assertEquals("image/png", it.header("Content-Type"))
              it.body.bytes()
            }
        val picture = javax.imageio.ImageIO.read(png.inputStream())
        assertEquals(400, picture.width)
        assertEquals(800, picture.height)
        // The outline is drawn on the selected node's edge, and the frame elsewhere is untouched.
        val edge = java.awt.Color(picture.getRGB(selected.x, selected.y + selected.height / 2))
        assertTrue(edge.blue > 200 && edge.red < 100, "selection outline at the node's edge: $edge")
        assertEquals(java.awt.Color.WHITE.rgb, picture.getRGB(380, 780))

        // A tampered signature is a 404, not a picture.
        client
          .newCall(
            Request.Builder()
              .url(
                url
                  .replace(PUBLIC_ORIGIN, "http://127.0.0.1:${server.server.port}")
                  .replace("sig=", "sig=x"),
              )
              .build(),
          )
          .execute()
          .use { assertEquals(404, it.code) }
      }

      test("ui_builder_view from the PNG export says it has no bounds and inlines on request") {
        val server = start(withPngExport = true)
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )

        val result =
          call(
            server,
            ServeUiBuilderMcp.VIEW,
            """{"designId":"agent-screen","selection":["session"],"inline":true,"viewport":{"width":200,"height":200}}""",
          )
        assertEquals(null, result["isError"], result.toString())
        val content = result["content"]!!.jsonArray.map { it.jsonObject }
        val view =
          Json.parseToJsonElement(content.first()["text"]!!.jsonPrimitive.content).jsonObject
        assertTypedView(server, result, view)
        assertEquals("export", view["renderer"]!!.jsonPrimitive.content)
        assertNotNull(view["boundsUnavailable"], view.toString())
        assertTrue(view["nodes"]!!.jsonArray.isEmpty(), view.toString())
        // Never outlined at a guessed position: the note says why the selection is not drawn.
        assertTrue(
          view["notes"]!!.jsonArray.any { it.jsonPrimitive.content.contains("`session`") },
          view.toString(),
        )
        // The viewport fits a 400x800 frame into 200x200 by height.
        assertEquals(100, view["image"]!!.jsonObject["widthPx"]!!.jsonPrimitive.content.toInt())
        assertEquals(200, view["image"]!!.jsonObject["heightPx"]!!.jsonPrimitive.content.toInt())
        val image = content.single { it["type"]!!.jsonPrimitive.content == "image" }
        val picture =
          javax.imageio.ImageIO.read(
            java.util.Base64.getDecoder()
              .decode(image["data"]!!.jsonPrimitive.content)
              .inputStream(),
          )
        assertEquals(100, picture.width)
        assertEquals(200, picture.height)
        assertTrue(content.any { it["type"]!!.jsonPrimitive.content == "resource_link" })
      }

      test("ui_builder_view outlines a selection with no renderer named, on the native frame") {
        // The eval call: a node id in `selection` and nothing else. It used to draw the PNG export,
        // which reports no boxes, so the picture came back identical to one with no selection.
        val selected = ServeUiBuilderView.Box(16, 24, 200, 40)
        val server =
          start(
            withPngExport = true,
            nativePreview =
              UiBuilderNativePreviewLane { _, _ ->
                UiBuilderNativePreviewOutcome.Rendered(
                  response =
                    PlaygroundRunResponse(
                      previewId = "generated",
                      previewToken = "token",
                      image = java.util.Base64.getEncoder().encodeToString(VIEW_FRAME),
                    ),
                  taggedNodeIds = listOf("session"),
                  nodeBounds =
                    mapOf(
                      "session" to
                        AnnotationBounds(
                          x = selected.x,
                          y = selected.y,
                          width = selected.width,
                          height = selected.height,
                        ),
                    ),
                )
              },
          )
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )

        val result =
          call(
            server,
            ServeUiBuilderMcp.VIEW,
            """{"designId":"agent-screen","selection":["session"],"inline":true}""",
          )
        assertEquals(null, result["isError"], result.toString())
        val content = result["content"]!!.jsonArray.map { it.jsonObject }
        val view =
          Json.parseToJsonElement(content.first()["text"]!!.jsonPrimitive.content).jsonObject
        assertEquals("native", view["renderer"]!!.jsonPrimitive.content, view.toString())
        val image = content.single { it["type"]!!.jsonPrimitive.content == "image" }
        val picture =
          javax.imageio.ImageIO.read(
            java.util.Base64.getDecoder()
              .decode(image["data"]!!.jsonPrimitive.content)
              .inputStream(),
          )
        val edge = java.awt.Color(picture.getRGB(selected.x, selected.y + selected.height / 2))
        assertTrue(edge.blue > 200 && edge.red < 100, "selection outline at the node's edge: $edge")

        // With no selection the view stays the cheap export frame.
        val bare = call(server, ServeUiBuilderMcp.VIEW, """{"designId":"agent-screen"}""")
        val bareView =
          Json.parseToJsonElement(
              bare["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content,
            )
            .jsonObject
        assertEquals("export", bareView["renderer"]!!.jsonPrimitive.content, bareView.toString())
      }

      test(
        "ui_builder_view falls back to the export, saying why, when the chosen native render fails",
      ) {
        val server =
          start(
            withPngExport = true,
            nativePreview =
              UiBuilderNativePreviewLane { _, _ ->
                UiBuilderNativePreviewOutcome.Refused("compile_failed", listOf("no such symbol"))
              },
          )
        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )

        val result =
          call(
            server,
            ServeUiBuilderMcp.VIEW,
            """{"designId":"agent-screen","selection":["session"]}""",
          )
        assertEquals(null, result["isError"], result.toString())
        val view =
          Json.parseToJsonElement(
              result["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content,
            )
            .jsonObject
        assertEquals("export", view["renderer"]!!.jsonPrimitive.content)
        assertTrue(
          view["notes"]!!.jsonArray.any { it.jsonPrimitive.content.contains("no such symbol") },
          view.toString(),
        )
      }

      test("ui_builder_view refuses a design the actor cannot read and an unknown overlay") {
        val server = start(withPngExport = true)
        val missing = call(server, ServeUiBuilderMcp.VIEW, """{"designId":"nobody-made-this"}""")
        assertEquals("true", missing["isError"]?.jsonPrimitive?.content, missing.toString())

        envelope(
          server,
          ServeUiBuilderMcp.CREATE_DESIGN,
          """{"designId":"agent-screen","document":${json.encodeToString(DesignDocumentV1.serializer(), document())}}""",
        )
        val unknown =
          call(server, ServeUiBuilderMcp.VIEW, """{"designId":"agent-screen","include":["grid"]}""")
        assertEquals("true", unknown["isError"]?.jsonPrimitive?.content, unknown.toString())
        val text = unknown["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        assertTrue(text.contains("grid"), text)
      }

      test("a caller without the capability is refused by name rather than served") {
        // The service is configured; the authorization is not. The refusal has to say which grant
        // is
        // missing, because "unauthorized" on a surface with three capabilities is not actionable.
        val server = start(withAuthorization = false)
        val result = call(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"agent-screen"}""")

        assertEquals(true, result["isError"]?.jsonPrimitive?.content?.toBoolean())
        val text = result["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        assertTrue(text.contains("read grant"), text)
      }

      test("agents create in either visibility and can switch without changing collaborators") {
        val server = start()
        val doc =
          json.encodeToString(DesignDocumentV1.serializer(), document().copy(id = "visible-screen"))
        val created =
          assertIs<SnapshotResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.CREATE_DESIGN,
                """{"designId":"visible-screen","document":$doc,"visibility":"public","includeCatalog":true}""",
              ),
            ),
          )
        assertTrue(ServeUiBuilderVisibility.isPublic(created.snapshot.access!!))
        fun visibility(authenticated: Boolean): Pair<Int, String> =
          client
            .newCall(
              Request.Builder()
                .url(
                  "http://127.0.0.1:${server.server.port}/api/ui-builder/v1/designs/visible-screen/visibility",
                )
                .apply { if (authenticated) header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN) }
                .build(),
            )
            .execute()
            .use { it.code to it.body.string() }
        val (status, body) = visibility(true)
        assertEquals(200, status)
        assertTrue(body.contains("\"visibility\":\"public\""), body)
        assertTrue(body.contains("\"canManage\":true"), body)
        assertEquals(404, visibility(false).first, "private host still requires authentication")

        val shared =
          assertIs<DesignAccessResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.SHARE_DESIGN,
                """{"designId":"visible-screen","actorId":"github:collaborator","role":"editor"}""",
              ),
            ),
          )
        val private =
          assertIs<DesignAccessResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.SHARE_DESIGN,
                """{"designId":"visible-screen","visibility":"private"}""",
              ),
            ),
          )
        assertEquals(
          shared.access.actorGrants.filterNot {
            ServeUiBuilderVisibility.isReservedActor(it.actorId)
          },
          private.access.actorGrants,
        )
        assertTrue(!ServeUiBuilderVisibility.isPublic(private.access))
        assertTrue(visibility(true).second.contains("\"visibility\":\"private\""))

        val publicAgain =
          assertIs<DesignAccessResponseV1>(
            response(
              envelope(
                server,
                ServeUiBuilderMcp.SHARE_DESIGN,
                """{"designId":"visible-screen","visibility":"public"}""",
              ),
            ),
          )
        assertTrue(ServeUiBuilderVisibility.isPublic(publicAgain.access))
      }
    }
}

private data class ServeUiBuilderMcpIntegrationRunningServer(
  val server: ServeHttpServer,
  val registry: ServeSessionRegistry,
) : AutoCloseable {
  override fun close() {
    server.stop()
    registry.close()
  }
}

/** A PNG signature and an IHDR chunk, which is what the asset lane sniffs. */
private val PNG_HEADER: ByteArray =
  byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) +
    byteArrayOf(0, 0, 0, 0x0D) +
    "IHDR".encodeToByteArray() +
    byteArrayOf(0, 0, 0, 40, 0, 0, 0, 40) +
    byteArrayOf(8, 6, 0, 0, 0) +
    ByteArray(4)

/** A plain white 400x800 frame: the document's environment at density 1. */
private val VIEW_FRAME: ByteArray by lazy {
  run {
    val image = java.awt.image.BufferedImage(400, 800, java.awt.image.BufferedImage.TYPE_INT_RGB)
    image.createGraphics().apply {
      color = java.awt.Color.WHITE
      fillRect(0, 0, 400, 800)
      dispose()
    }
    java.io
      .ByteArrayOutputStream()
      .also { javax.imageio.ImageIO.write(image, "png", it) }
      .toByteArray()
  }
}

private const val OPERATOR_TOKEN = "ui-builder-mcp-operator-token"

private const val PUBLIC_ORIGIN = "https://designs.example"

private const val CATALOG_SYSTEM_ID = "m3-catalog"

private val JSON_MEDIA_TYPE = "application/json".toMediaType()

private val json = Json {
  encodeDefaults = true
  explicitNulls = false
}

private fun putAssetArguments(designId: String, assetKey: String, bytes: ByteArray): String {
  val encoded = java.util.Base64.getEncoder().encodeToString(bytes)
  return "{\"designId\":\"$designId\",\"assetKey\":\"$assetKey\"," +
    "\"${ServeUiBuilderMcp.ASSET_BYTES_ARGUMENT}\":\"$encoded\"}"
}

/** `set_reference`'s arguments for [bytes]. */
private fun referenceArguments(designId: String, bytes: ByteArray, extra: String = "") =
  """{"designId":"$designId","imageBase64":"${java.util.Base64.getEncoder().encodeToString(bytes)}"$extra}"""

/** A white [width] x [height] PNG with [draw] applied in dark grey. */
private fun png(width: Int, height: Int, draw: java.awt.Graphics2D.() -> Unit): ByteArray {
  val image = java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB)
  image.createGraphics().apply {
    color = java.awt.Color.WHITE
    fillRect(0, 0, width, height)
    color = java.awt.Color(0x20, 0x20, 0x20)
    draw()
    dispose()
  }
  return java.io
    .ByteArrayOutputStream()
    .also { javax.imageio.ImageIO.write(image, "png", it) }
    .toByteArray()
}

/** Bars of different lengths at [left], [top]: enough texture to be found, as a label is. */
private fun label(graphics: java.awt.Graphics2D, left: Int, top: Int) {
  graphics.fillRect(left, top, 12, 16)
  graphics.fillRect(left + 16, top + 5, 20, 11)
  graphics.fillRect(left + 40, top, 4, 16)
  graphics.fillRect(left + 52, top + 8, 20, 8)
}

private fun assertHomeSchema(schema: JsonObject) {
  val variants = schema["oneOf"]!!.jsonArray.map { it.jsonObject }
  assertEquals(
    listOf("server", "repo"),
    variants.map { variant ->
      variant["properties"]!!.jsonObject["kind"]!!.jsonObject["const"]!!.jsonPrimitive.content
    },
  )
  assertEquals(
    setOf("kind", "url", "designId"),
    variants.first()["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(),
  )
  assertEquals(
    setOf("kind", "path"),
    variants.last()["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(),
  )
  variants.forEach { assertEquals("false", it["additionalProperties"]!!.jsonPrimitive.content) }
}

/**
 * A column holding one text, so the mutation has a slot and the export has nesting. Pinned to the
 * packaged M3 catalog.
 */
private fun document(): DesignDocumentV1 =
  DesignDocumentV1(
    schema = "compose-ui-builder-document/v1-candidate",
    id = "agent-screen",
    title = "Agent screen",
    revision = 0,
    catalogPin = CatalogReferenceV1(CATALOG_SYSTEM_ID, "candidate", "candidate", "candidate"),
    environment =
      DesignEnvironmentV1(
        widthDp = 400,
        heightDp = 800,
        density = 1.0,
        theme = ThemeV1.LIGHT,
        locale = "en-US",
        fontScale = 1.0,
        layoutDirection = LayoutDirectionV1.LTR,
        windowPosture = WindowPostureV1.FLAT,
        animations = AnimationStateV1.SETTLED,
        networkAccess = false,
      ),
    roots = listOf("column"),
    nodes =
      mapOf(
        "column" to
          DesignNodeV1(
            id = "column",
            componentId = "layout/column",
            slots = mapOf("children" to listOf("session")),
          ),
        "session" to
          DesignNodeV1(
            id = "session",
            componentId = "m3/text",
            properties = mapOf("text" to StringValueV1("Opening keynote")),
          ),
      ),
  )
