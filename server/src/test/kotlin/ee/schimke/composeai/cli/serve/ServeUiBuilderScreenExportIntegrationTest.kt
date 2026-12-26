package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.AnimationStateV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.CatalogsResponseV1
import ee.schimke.composeai.uibuilder.protocol.CreateDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignEnvironmentV1
import ee.schimke.composeai.uibuilder.protocol.DesignNodeV1
import ee.schimke.composeai.uibuilder.protocol.ExportDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.ExportFormatV1
import ee.schimke.composeai.uibuilder.protocol.ExportResponseV1
import ee.schimke.composeai.uibuilder.protocol.HttpRequestEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.HttpResponseEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.LayoutDirectionV1
import ee.schimke.composeai.uibuilder.protocol.ListCatalogsRequestV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.UiBuilderRequestV1
import ee.schimke.composeai.uibuilder.protocol.UiBuilderResponseV1
import ee.schimke.composeai.uibuilder.protocol.WindowPostureV1
import ee.schimke.composeai.uibuilder.service.FileUiBuilderStateStorage
import ee.schimke.composeai.uibuilder.service.PersistentUiBuilderService
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The whole export path, over HTTP, wired the way [ServeRunner] wires it.
 *
 * Every other test of this change constructs [ScreenGeneratorComposeExportExecutor] directly, which
 * proves the generator and the projection and proves nothing about the three seams between a
 * request and them: that `--ui-builder-components` reaches [ComponentRecordSource] under the
 * catalog id a document actually pins, that the executor is installed as the service's exporter
 * rather than the one it replaces, and that the advertised `composeCode` capability lets the
 * request through instead of refusing it before either is consulted. A wiring mistake in any of
 * those returns a perfectly good artifact from the wrong code path, or no artifact at all, with
 * every unit test still green.
 *
 * So this asks the running server, as an authenticated operator, and asserts on what comes back.
 */
val ServeUiBuilderScreenExportIntegrationTest by testSuite {
  testFixture {
    object {
      val stateDirectory: Path = createTempDirectory()

      val client = OkHttpClient()

      fun startServer(
        records: Map<String, File> =
          mapOf(CATALOG_SYSTEM_ID to ScreenGeneratorScreenFixture.componentsFile()),
        catalogs: Set<String> = setOf(CATALOG_SYSTEM_ID),
      ): ServeUiBuilderScreenExportIntegrationRunningServer {
        val registry = ServeSessionRegistry(open = { null })
        // Wired exactly as `ServeRunner` wires it, including the catalog id the record is keyed
        // by.
        // The document below pins `m3-catalog`, so a record filed under any other id is a
        // `NO_COMPONENT_RECORD` refusal rather than a test that quietly passes.
        val source = ComponentRecordSource(records)
        val service =
          PersistentUiBuilderService(
            storage = FileUiBuilderStateStorage(stateDirectory),
            catalogs =
              benchmarkCatalogExecutor(
                catalogSystemIds = catalogs,
                exportCapabilities =
                  ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1.Builder()
                    .also {
                      it.svg = false
                      it.png = false
                    }
                    .build(),
                composeExportFor = { systemId -> systemId in records.keys },
                published = mapOf("remote-m3" to PublishedCutoverCatalogs.remote),
              ),
            exporter = ScreenGeneratorComposeExportExecutor(source::record),
          )
        val server =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = OPERATOR_TOKEN,
              sessions = registry,
              defaultSessionId = "unused",
              uiBuilderService = service,
              uiBuilderAuthorization =
                ServeUiBuilderAuthorization.fromServeIdentity(OPERATOR_TOKEN, null, null),
            )
            .also(ServeHttpServer::start)
        return ServeUiBuilderScreenExportIntegrationRunningServer(server, registry)
      }

      fun response(
        running: ServeUiBuilderScreenExportIntegrationRunningServer,
        request: UiBuilderRequestV1,
      ): UiBuilderResponseV1 {
        val envelope =
          HttpRequestEnvelopeV1(
            requestId = "request-${System.nanoTime()}",
            actorId = "operator",
            request = request,
          )
        val http =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${running.server.port}/api/ui-builder/v1/requests")
                .header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN)
                .post(
                  json
                    .encodeToString(HttpRequestEnvelopeV1.serializer(), envelope)
                    .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            )
            .execute()
        return http.use {
          val text = it.body.string()
          assertEquals(200, it.code, text)
          json.decodeFromString(HttpResponseEnvelopeV1.serializer(), text).response
        }
      }
    }
  }
    .closeWith { stateDirectory.toFile().deleteRecursively() }
    .asContextForEach {
      test("an operator exports compiling Compose from the record the host was configured with") {
        val running = startServer()
        try {
          // The capability gate first, because it is what a builder UI reads to decide whether to
          // offer the action at all — an export that works behind a capability nobody advertises is
          // not reachable from the product.
          val catalogs = assertIs<CatalogsResponseV1>(response(running, ListCatalogsRequestV1))
          assertEquals(
            listOf(true),
            catalogs.catalogs.map { catalog -> catalog.exportCapabilities.composeCode },
            "the configured catalog has to advertise Compose export",
          )

          assertIs<UiBuilderResponseV1>(response(running, CreateDesignRequestV1(document())))
          val exported =
            response(
              running,
              ExportDesignRequestV1(document().id, revision = 0, ExportFormatV1.COMPOSE),
            )
          val artifact = assertIs<ExportResponseV1>(exported).artifact

          // No diagnostic is the claim this whole change exists to make: the executor it replaces
          // attached `ALMOST_COMPILING_PROJECTION` to every artifact, so an empty list here is the
          // difference between "this is the screen you designed" and "this is nearly it".
          assertEquals(emptyList(), artifact.diagnostics)
          // The provenance header is asserted line by line rather than folded into the golden,
          // because
          // the document hash is computed by the service and is not a constant this test can name.
          val lines = artifact.content.lines()
          assertEquals(
            listOf(
              "// Generated by compose-preview serve from a UI-builder design.",
              "// Design served-schedule revision 0",
              "// Catalog m3-catalog@candidate; capability candidate",
            ),
            lines.take(4).filterNot { it.startsWith("// Document SHA-256: ") },
          )
          assertTrue(lines[3].length > "// Document SHA-256: ".length, artifact.content)

          // `Text` is imported and called by its simple name, as every component is now — including
          // the ones inside receiver-scoped slots, which the generator used to qualify on the
          // belief
          // that an import could not reach into one.
          assertEquals(
            """
            package generated.uibuilder

            import androidx.compose.material3.Text
            import androidx.compose.runtime.Composable

            @Composable
            fun ServedSchedule() {
                Text(text = "Opening keynote")
            }

            """
              .trimIndent(),
            artifact.content.substringAfter("\n\n"),
          )
        } finally {
          running.close()
        }
      }

      test("a catalog with a record advertises Compose export beside one without") {
        // The deployed shape: `m3-catalog` and `remote-m3` enabled together, a record for the first
        // and deliberately none for the second — Remote Compose is kept out of the Compose exporter
        // by
        // design. The capability was computed once and copied onto every catalog, so this
        // arrangement
        // advertised no export **anywhere** and the builder withdrew the action from the catalog
        // that
        // could have used it. `exportCapabilities` is a field of each `CatalogCapabilityV1`; the
        // host
        // now answers it per catalog.
        val running =
          startServer(
            records = mapOf(CATALOG_SYSTEM_ID to ScreenGeneratorScreenFixture.componentsFile()),
            catalogs = setOf(CATALOG_SYSTEM_ID, "remote-m3"),
          )
        try {
          val catalogs = assertIs<CatalogsResponseV1>(response(running, ListCatalogsRequestV1))
          assertEquals(
            mapOf(CATALOG_SYSTEM_ID to true, "remote-m3" to false),
            catalogs.catalogs.associate {
              it.benchmark.catalogSystemId to it.exportCapabilities.composeCode
            },
          )
        } finally {
          running.close()
        }
      }

      test("a host configured with no record advertises no Compose export") {
        // The packaged deployment's case, and the one visible change this PR makes to the builder
        // UI:
        // `deploy/image/entrypoint.sh` enables catalogs and passes no record, so the export action
        // is
        // withdrawn rather than offered and refused on every call. `PersistentUiBuilderService`
        // gates
        // the request on this same flag, so the boolean *is* the affordance.
        val running = startServer(records = emptyMap())
        try {
          val catalogs = assertIs<CatalogsResponseV1>(response(running, ListCatalogsRequestV1))
          assertEquals(
            listOf(false),
            catalogs.catalogs.map { catalog -> catalog.exportCapabilities.composeCode },
          )
        } finally {
          running.close()
        }
      }
    }
}

private data class ServeUiBuilderScreenExportIntegrationRunningServer(
  val server: ServeHttpServer,
  val registry: ServeSessionRegistry,
) : AutoCloseable {
  override fun close() {
    server.stop()
    registry.close()
  }
}

private const val OPERATOR_TOKEN = "screen-export-operator-token"

private const val CATALOG_SYSTEM_ID = "m3-catalog"

private val JSON_MEDIA_TYPE = "application/json".toMediaType()

private val json = Json {
  encodeDefaults = true
  explicitNulls = false
}

/**
 * One node, on purpose. The golden in `ScreenGeneratorComposeExportExecutorTest` is where the
 * generated shapes are pinned; what this document has to be is *valid against the real packaged M3
 * catalog*, which the fixture screen is not — it pins a test catalog id and uses components that
 * catalog does not declare.
 */
private fun document(): DesignDocumentV1 =
  DesignDocumentV1(
    schema = "compose-ui-builder-document/v1-candidate",
    id = "served-schedule",
    title = "Served schedule",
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
    roots = listOf("session"),
    nodes =
      mapOf(
        "session" to
          DesignNodeV1(
            id = "session",
            componentId = "m3/text",
            properties = mapOf("text" to StringValueV1("Opening keynote")),
          ),
      ),
  )
