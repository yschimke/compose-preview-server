package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.CatalogUpgradePreviewStatusV1
import ee.schimke.composeai.uibuilder.protocol.CatalogUpgradePreviewV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceError
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import java.io.Closeable
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request

val ServeUiBuilderCatalogRecoveryRoutesTest by testSuite {
  testFixture {
    object {
      val client = OkHttpClient()

      val builderDir =
        Files.createTempDirectory("catalog-recovery-builder").toFile().also {
          it.resolve("index.html").writeText("<!doctype html><title>Recovery builder</title>")
        }

      val calls = mutableListOf<UiBuilderServiceCall>()

      var refusal: UiBuilderServiceError? = null

      val service =
        object : UiBuilderServicePort {
          override suspend fun execute(call: UiBuilderServiceCall): UiBuilderServiceResponse {
            calls += call
            refusal?.let {
              return UiBuilderServiceResponse.Error(it)
            }
            return when (val request = call.request) {
              is UiBuilderServiceRequest.PreviewCurrentCatalogUpgrade ->
                UiBuilderServiceResponse.CatalogUpgradePreview(
                  CatalogUpgradePreviewV1(
                    designId = request.designId,
                    baseRevision = 7,
                    sourceCatalogPin = SOURCE,
                    targetCatalogPin = TARGET,
                    sourceDocumentHash = "source-hash",
                    status = CatalogUpgradePreviewStatusV1.BLOCKED,
                    previewDigest = "preview-digest",
                  ),
                )
              // The service's quarantine gate answers every request naming a stranded design this
              // way,
              // the shell's `GetDesignActions` as much as a snapshot.
              is UiBuilderServiceRequest.GetDesignActions,
              is UiBuilderServiceRequest.GetSnapshot ->
                UiBuilderServiceResponse.Error(
                  UiBuilderServiceError(
                    ServiceErrorCodeV1.CATALOG_UNAVAILABLE,
                    "the stored pin is unavailable",
                  ),
                )
              else -> error("unexpected request $request")
            }
          }

          override fun subscribe(
            call: UiBuilderSubscriptionCall,
            listener: (UiBuilderServiceUpdate) -> Unit,
          ): Closeable = error("not used")
        }

      val registry = ServeSessionRegistry(open = { null })

      val server =
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = TOKEN,
            sessions = registry,
            defaultSessionId = "unused",
            uiBuilderDir = builderDir,
            uiBuilderService = service,
            uiBuilderAuthorization =
              ServeUiBuilderAuthorization { call, _, _ ->
                when (call.request.headers[ServeHttpServer.TOKEN_HEADER]) {
                  TOKEN -> UiBuilderAuthorizationDecision.Authorized("owner")
                  else -> UiBuilderAuthorizationDecision.Missing
                }
              },
          )
          .also(ServeHttpServer::start)

      fun tearDown() {
        server.stop()
        registry.close()
        client.dispatcher.executorService.shutdown()
        builderDir.deleteRecursively()
      }

      fun get(token: String?): Pair<Int, String> {
        return getPath(
          "/api/ui-builder/v1/designs/stranded-design/catalog-recovery",
          token,
        )
      }

      fun getPath(path: String, token: String?): Pair<Int, String> {
        val request =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}$path")
            .apply { token?.let { header(ServeHttpServer.TOKEN_HEADER, it) } }
            .build()
        client.newCall(request).execute().use {
          return it.code to it.body.string()
        }
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("the owner receives a server-selected recovery preview") {
        val (code, body) = get(TOKEN)

        assertEquals(200, code, body)
        assertTrue(body.contains("compose-preview-serve/ui-builder-catalog-recovery/v1"), body)
        assertTrue(body.contains("preview-digest"), body)
        assertEquals("owner", calls.single().actor.actorId)
        assertEquals(
          "stranded-design",
          assertIs<UiBuilderServiceRequest.PreviewCurrentCatalogUpgrade>(calls.single().request)
            .designId,
        )
      }

      test("missing authentication cannot probe recovery") {
        assertEquals(401, get(null).first)
        assertTrue(calls.isEmpty())
      }

      test("a service refusal keeps its status and reason") {
        refusal =
          UiBuilderServiceError(
            ServiceErrorCodeV1.CATALOG_UNAVAILABLE,
            "the current catalog is unavailable",
          )

        val (code, body) = get(TOKEN)

        assertEquals(409, code, body)
        assertTrue(body.contains("the current catalog is unavailable"), body)
      }

      test("stranded and unknown design URLs load the same shell without querying the service") {
        val stranded = getPath("/ui-builder/stranded-design", TOKEN)

        assertEquals(200, stranded.first, stranded.second)
        assertTrue(stranded.second.contains("Recovery builder"), stranded.second)
        assertTrue(calls.isEmpty(), "the shell must not probe design state: $calls")

        // The shell carries no design data. A guessed or missing id therefore gets the same
        // response;
        // the authenticated API decides whether a document or recovery preview may be read.
        refusal = UiBuilderServiceError(ServiceErrorCodeV1.NOT_FOUND, "not found")
        val unknown = getPath("/ui-builder/private-design", TOKEN)
        assertEquals(200, unknown.first, unknown.second)
        assertTrue(unknown.second.contains("Recovery builder"), unknown.second)
        assertTrue(calls.isEmpty(), "an unknown design must not be queried by the shell: $calls")
      }
    }
}

private const val TOKEN = "catalog-recovery-token"

private val SOURCE = CatalogReferenceV1("remote-m3", "old", "old-digest", "runtime")

private val TARGET = CatalogReferenceV1("remote-m3", "current", "current-digest", "runtime")
