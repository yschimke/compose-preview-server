package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.AnimationStateV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignEnvironmentV1
import ee.schimke.composeai.uibuilder.protocol.DesignNodeV1
import ee.schimke.composeai.uibuilder.protocol.LayoutDirectionV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.WindowPostureV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.FileUiBuilderStateStorage
import ee.schimke.composeai.uibuilder.service.PersistentUiBuilderService
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * `--ui-builder-default-visibility public` against the real design service: what the wrapper grants
 * is what the runtime then enforces, which a mock could only assert about itself.
 */
val ServeUiBuilderPublicDesignIntegrationTest by testSuite {
  testFixture {
    object {
      val stateDirectory: Path = createTempDirectory()

      val owner = AuthenticatedUiBuilderActor("github:owner")

      val anonymous = AuthenticatedUiBuilderActor(ServeUiBuilderVisibility.ANONYMOUS_ACTOR_ID)

      val stranger = AuthenticatedUiBuilderActor("github:stranger")

      fun service(visibility: UiBuilderDefaultVisibility): UiBuilderServicePort =
        ServeUiBuilderVisibility.withDefault(
          PersistentUiBuilderService(
            storage = FileUiBuilderStateStorage(stateDirectory),
            catalogs = benchmarkCatalogExecutor(catalogSystemIds = setOf(CATALOG)),
            exporter =
              ScreenGeneratorComposeExportExecutor(
                ComponentRecordSource(
                  mapOf(CATALOG to ScreenGeneratorScreenFixture.componentsFile()),
                )::record,
              ),
          ),
          visibility,
        )
    }
  }
    .closeWith { stateDirectory.toFile().deleteRecursively() }
    .asContextForEach {
      test(
        "a public default lets anyone open a new design, read-only, and lists it to nobody else",
      ) {
        val service = service(UiBuilderDefaultVisibility.PUBLIC)
        val created =
          assertIs<UiBuilderServiceResponse.Snapshot>(
            service.run(owner, UiBuilderServiceRequest.CreateDesign(document())),
          )
        // The answer describes the design as it now is — public, at the access revision the grant
        // moved it to — so the creator's next access update is not refused as stale.
        val access = assertNotNull(created.snapshot.access)
        assertEquals(1, access.accessRevision)
        assertTrue(access.actorGrants.any { ServeUiBuilderVisibility.isReservedActor(it.actorId) })

        for (reader in listOf(anonymous, stranger)) {
          assertIs<UiBuilderServiceResponse.Snapshot>(
            service.run(reader, UiBuilderServiceRequest.OpenDesign(DESIGN_ID)),
            "${reader.actorId} opens a public design",
          )
          val listed =
            assertIs<UiBuilderServiceResponse.Designs>(
              service.run(reader, UiBuilderServiceRequest.ListDesigns(null, 10)),
            )
          assertTrue(listed.designs.isEmpty(), "a public design is not in ${reader.actorId}'s list")
        }
        val renamed = service.run(stranger, UiBuilderServiceRequest.RenameDesign(DESIGN_ID, "Mine"))
        assertEquals(
          ServiceErrorCodeV1.FORBIDDEN,
          assertIs<UiBuilderServiceResponse.Error>(renamed).error.code,
        )
      }

      test("a private default keeps a new design to its owner") {
        val service = service(UiBuilderDefaultVisibility.PRIVATE)
        service.run(owner, UiBuilderServiceRequest.CreateDesign(document()))
        val refused = service.run(anonymous, UiBuilderServiceRequest.OpenDesign(DESIGN_ID))
        assertEquals(
          ServiceErrorCodeV1.FORBIDDEN,
          assertIs<UiBuilderServiceResponse.Error>(refused).error.code,
        )
      }

      test("an explicit private create never receives the public server default") {
        runBlocking {
          val service = service(UiBuilderDefaultVisibility.PUBLIC)
          val created =
            withDesignCreationVisibility(UiBuilderDefaultVisibility.PRIVATE) {
              service.execute(
                UiBuilderServiceCall(owner, UiBuilderServiceRequest.CreateDesign(document())),
              )
            }
          val snapshot = assertIs<UiBuilderServiceResponse.Snapshot>(created)
          assertEquals(0, snapshot.snapshot.access?.accessRevision)
          assertTrue(snapshot.snapshot.access!!.actorGrants.isEmpty())
          assertIs<UiBuilderServiceResponse.Error>(
            service.execute(
              UiBuilderServiceCall(
                anonymous,
                UiBuilderServiceRequest.OpenDesign(DESIGN_ID),
              ),
            ),
          )
        }
      }

      test("public create and private revocation preserve delegated owner editing") {
        runBlocking {
          val service = service(UiBuilderDefaultVisibility.PRIVATE)
          val agent = AuthenticatedUiBuilderActor("agent:owner", onBehalfOfActorId = owner.actorId)
          withDesignCreationVisibility(UiBuilderDefaultVisibility.PUBLIC) {
            service.execute(
              UiBuilderServiceCall(owner, UiBuilderServiceRequest.CreateDesign(document())),
            )
          }
          assertIs<UiBuilderServiceResponse.Snapshot>(
            service.execute(
              UiBuilderServiceCall(
                anonymous,
                UiBuilderServiceRequest.OpenDesign(DESIGN_ID),
              ),
            ),
          )
          assertIs<UiBuilderServiceResponse.Error>(
            service.execute(
              UiBuilderServiceCall(
                anonymous,
                UiBuilderServiceRequest.RenameDesign(DESIGN_ID, "Not allowed"),
              ),
            ),
          )
          assertIs<UiBuilderServiceResponse.Error>(
            service.setDesignVisibility(stranger, DESIGN_ID, UiBuilderDefaultVisibility.PRIVATE),
          )
          // An agent edits for its owner, but who may open the design stays the owner's decision.
          assertEquals(
            ServiceErrorCodeV1.FORBIDDEN,
            assertIs<UiBuilderServiceResponse.Error>(
                service.setDesignVisibility(agent, DESIGN_ID, UiBuilderDefaultVisibility.PRIVATE),
              )
              .error
              .code,
          )
          assertIs<UiBuilderServiceResponse.DesignAccess>(
            service.setDesignVisibility(owner, DESIGN_ID, UiBuilderDefaultVisibility.PRIVATE),
          )
          assertIs<UiBuilderServiceResponse.Error>(
            service.execute(
              UiBuilderServiceCall(
                anonymous,
                UiBuilderServiceRequest.OpenDesign(DESIGN_ID),
              ),
            ),
          )
          assertIs<UiBuilderServiceResponse.DesignRenamed>(
            service.execute(
              UiBuilderServiceCall(
                agent,
                UiBuilderServiceRequest.RenameDesign(DESIGN_ID, "Still mine"),
              ),
            ),
          )
          // Revocation is durable, and reopening with a public default does not republish old
          // designs.
          assertIs<UiBuilderServiceResponse.Error>(
            service(UiBuilderDefaultVisibility.PUBLIC)
              .execute(
                UiBuilderServiceCall(anonymous, UiBuilderServiceRequest.OpenDesign(DESIGN_ID)),
              ),
          )
        }
      }
    }
}

private const val CATALOG = "m3-catalog"

private const val DESIGN_ID = "public-screen"

private fun UiBuilderServicePort.run(
  actor: AuthenticatedUiBuilderActor,
  request: UiBuilderServiceRequest,
): UiBuilderServiceResponse = runBlocking { execute(UiBuilderServiceCall(actor, request)) }

private fun document(): DesignDocumentV1 =
  DesignDocumentV1(
    schema = "compose-ui-builder-document/v1-candidate",
    id = DESIGN_ID,
    title = "Public screen",
    revision = 0,
    catalogPin = CatalogReferenceV1(CATALOG, "candidate", "candidate", "candidate"),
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
    roots = listOf("text"),
    nodes =
      mapOf(
        "text" to
          DesignNodeV1(
            id = "text",
            componentId = "m3/text",
            properties = mapOf("text" to StringValueV1("Hello")),
          ),
      ),
  )
