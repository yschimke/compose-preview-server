package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.agentgrants.AgentGrantScope
import ee.schimke.composeai.uibuilder.export.CatalogSeedTemplates
import ee.schimke.composeai.uibuilder.export.UiBuilderBuildFeatures
import ee.schimke.composeai.uibuilder.export.toDesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.CatalogBenchmarkV1
import ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.CatalogTemplateDocumentsV1
import ee.schimke.composeai.uibuilder.protocol.DiagnosticSeverityV1
import ee.schimke.composeai.uibuilder.protocol.ErrorResponseV1
import ee.schimke.composeai.uibuilder.protocol.ExportArtifactV1
import ee.schimke.composeai.uibuilder.protocol.ExportDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.ExportDiagnosticV1
import ee.schimke.composeai.uibuilder.protocol.ExportEncodingV1
import ee.schimke.composeai.uibuilder.protocol.ExportFormatV1
import ee.schimke.composeai.uibuilder.protocol.HttpRequestEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.HttpResponseEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.ListCatalogsRequestV1
import ee.schimke.composeai.uibuilder.protocol.ListDesignsRequestV1
import ee.schimke.composeai.uibuilder.protocol.PresenceDesignUpdateV1
import ee.schimke.composeai.uibuilder.protocol.PresenceUpsertV1
import ee.schimke.composeai.uibuilder.protocol.PresenceV1
import ee.schimke.composeai.uibuilder.protocol.PreviewCatalogUpgradeRequestV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.protocol.UpdatePresenceRequestV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceError
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import java.io.Closeable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

val ServeUiBuilderRoutesTest by testSuite {
  testFixture {
    object {
      val calls = CopyOnWriteArrayList<UiBuilderServiceCall>()

      val capabilities = CopyOnWriteArrayList<UiBuilderRouteCapability>()

      val subscriptions = CopyOnWriteArrayList<UiBuilderSubscriptionCall>()

      val subscriptionOpened = CountDownLatch(1)

      val subscriptionClosed = CountDownLatch(1)

      @Volatile var updateListener: ((UiBuilderServiceUpdate) -> Unit)? = null

      var publicationRevision = "revision-7"

      var publicationRuntime = "runtime-7"

      var publicationDigest = "candidate"

      var listedCatalogs = emptyList<CatalogCapabilityV1>()

      val published =
        (CatalogSeedTemplates.read(
            "custom-kit",
            listOf("ui-builder/designs/card.json"),
          ) {
            """{"schema":"compose-ui-builder-document/v1-candidate","id":"card","title":"Published card","revision":0,
      "catalogPin":{"systemId":"custom-kit","catalogRevision":"candidate","capabilityDigest":"candidate","nativeRuntimeId":"candidate"},
      "environment":{"widthDp":192,"heightDp":192,"density":2.0,"theme":"dark","locale":"en-US","fontScale":1.0,"layoutDirection":"ltr"},"stateVariables":{},"roots":["root"],
      "nodes":{"root":{"id":"root","componentId":"custom/card","properties":{},"modifiers":[],"slots":{}}}}"""
          } as CatalogSeedTemplates.Result.Read)
          .templates

      val service =
        object : UiBuilderServicePort {
          override suspend fun execute(call: UiBuilderServiceCall): UiBuilderServiceResponse {
            calls += call
            val request = call.request
            if (request is UiBuilderServiceRequest.ExportDesign) return exportAnswer(request)
            return UiBuilderServiceResponse.Catalogs(listedCatalogs)
          }

          override fun subscribe(
            call: UiBuilderSubscriptionCall,
            listener: (UiBuilderServiceUpdate) -> Unit,
          ): Closeable {
            subscriptions += call
            updateListener = listener
            subscriptionOpened.countDown()
            return Closeable {
              updateListener = null
              subscriptionClosed.countDown()
            }
          }
        }

      val authorization = ServeUiBuilderAuthorization { call, capability, _ ->
        capabilities += capability
        when (val actor = call.request.headers[ACTOR_HEADER]) {
          null -> UiBuilderAuthorizationDecision.Missing
          "forbidden" -> UiBuilderAuthorizationDecision.Forbidden
          // A caller that may look but not change anything: a guest, or a member without write
          // access.
          "reader" ->
            if (capability == UiBuilderRouteCapability.READ) {
              UiBuilderAuthorizationDecision.Authorized(actor)
            } else {
              UiBuilderAuthorizationDecision.Missing
            }
          else -> UiBuilderAuthorizationDecision.Authorized(actor)
        }
      }

      val registry = ServeSessionRegistry(open = { null })

      val server =
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = "operator-token",
            sessions = registry,
            defaultSessionId = "unused",
            uiBuilderService = service,
            uiBuilderSeeds =
              UiBuilderCatalogSeeds(
                publication = {
                  CatalogReferenceV1(
                    "custom-kit",
                    publicationRevision,
                    publicationDigest,
                    publicationRuntime,
                  ) to published
                },
              ) {
                published.takeIf { _ -> it == "custom-kit" }
              },
            uiBuilderAuthorization = authorization,
          )
          .also(ServeHttpServer::start)

      val client = OkHttpClient()

      fun tearDown() {
        server.stop()
        registry.close()
      }

      /** A second fetch naming the first's `ETag` is answered `304` with no body. */
      fun assertRevalidates(path: String) {
        fun get(ifNoneMatch: String?) =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.port}$path")
                .header(ACTOR_HEADER, "reader")
                .apply { ifNoneMatch?.let { header("If-None-Match", it) } }
                .build(),
            )
            .execute()
        val etag = get(null).use { assertNotNull(it.header("ETag")) }
        get(etag).use { response ->
          assertEquals(304, response.code)
          assertEquals(etag, response.header("ETag"))
          assertEquals("", response.body.string())
        }
        get("W/$etag").use { assertEquals(304, it.code) }
      }

      /**
       * What the stub answers an export with: an artifact of the requested format, or the refusal
       * the real service would give a design that is not there. `missing` is the design id that
       * does not exist; everything else renders.
       */
      @Volatile
      var exportAnswer: (UiBuilderServiceRequest.ExportDesign) -> UiBuilderServiceResponse =
        { request ->
          if (request.designId == "missing") {
            UiBuilderServiceResponse.Error(
              UiBuilderServiceError(
                ServiceErrorCodeV1.NOT_FOUND,
                "design missing does not exist",
              ),
            )
          } else {
            val provenance =
              ExportDiagnosticV1(
                severity = DiagnosticSeverityV1.INFO,
                code = "REVISION_PINNED_DAEMON_RENDER",
                message =
                  "Rendered design ${request.designId} revision ${request.revision ?: 7} (hash) " +
                    "through the packaged Compose UI-builder preview.",
              )
            when (request.format) {
              ExportFormatV1.SVG ->
                UiBuilderServiceResponse.Export(
                  ExportArtifactV1(
                    format = ExportFormatV1.SVG,
                    mediaType = "image/svg+xml; charset=utf-8",
                    encoding = ExportEncodingV1.UTF8,
                    content = LIVE_SVG,
                    contentDigest = "svg-digest",
                    diagnostics = listOf(provenance),
                  ),
                )
              ExportFormatV1.PNG ->
                UiBuilderServiceResponse.Export(
                  ExportArtifactV1(
                    format = ExportFormatV1.PNG,
                    mediaType = "image/png",
                    encoding = ExportEncodingV1.BASE64,
                    content = java.util.Base64.getEncoder().encodeToString(LIVE_PNG),
                    contentDigest = "png-digest",
                    diagnostics = listOf(provenance),
                  ),
                )
              ExportFormatV1.COMPOSE -> error("the live routes never ask for Compose")
              ExportFormatV1.BUNDLE -> error("the live routes never ask for a bundle")
              ExportFormatV1.JSON -> error("the live routes never ask for remote JSON")
              ExportFormatV1.RC -> error("the live routes never ask for a remote document")
              ExportFormatV1.WFF_XML,
              ExportFormatV1.WFF_BUNDLE,
              ExportFormatV1.WFF_APK -> error("the live routes never ask for a watch face")
              ExportFormatV1.KOBENTO_JSON -> error("the live routes never ask for Kobento JSON")
            }
          }
        }

      fun liveExport(
        authenticatedActor: String?,
        suffix: String,
        designId: String = "design-1",
      ): Response {
        val builder =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}/api/ui-builder/v1/designs/$designId/$suffix")
        if (authenticatedActor != null) builder.header(ACTOR_HEADER, authenticatedActor)
        return client.newCall(builder.build()).execute()
      }

      fun post(
        authenticatedActor: String?,
        request: ee.schimke.composeai.uibuilder.protocol.UiBuilderRequestV1,
        envelopeActor: String = authenticatedActor.orEmpty(),
      ): Response {
        val body =
          json.encodeToString(
            HttpRequestEnvelopeV1(
              requestId = "request-${capabilities.size}",
              actorId = envelopeActor,
              request = request,
            ),
          )
        val builder =
          Request.Builder()
            .url("http://127.0.0.1:${server.port}$UI_BUILDER_REQUEST_PATH")
            .post(body.toRequestBody())
        if (authenticatedActor != null) builder.header(ACTOR_HEADER, authenticatedActor)
        return client.newCall(builder.build()).execute()
      }

      fun status(
        authenticatedActor: String?,
        request: ee.schimke.composeai.uibuilder.protocol.UiBuilderRequestV1,
        envelopeActor: String = authenticatedActor.orEmpty(),
      ): Int = post(authenticatedActor, request, envelopeActor).use { it.code }

      fun authenticatedPost(
        port: Int,
        actorId: String,
        request: ee.schimke.composeai.uibuilder.protocol.UiBuilderRequestV1,
        bearer: String? = null,
        serverToken: String? = null,
        cookie: String? = null,
        origin: String? = null,
      ): Int {
        val body =
          json.encodeToString(
            HttpRequestEnvelopeV1(requestId = "real-auth", actorId = actorId, request = request),
          )
        val builder =
          Request.Builder()
            .url("http://127.0.0.1:$port$UI_BUILDER_REQUEST_PATH")
            .post(body.toRequestBody())
        if (bearer != null) builder.header("Authorization", "Bearer $bearer")
        if (serverToken != null) builder.header(ServeHttpServer.TOKEN_HEADER, serverToken)
        if (cookie != null) builder.header("Cookie", cookie)
        if (origin != null) builder.header("Origin", origin)
        return client.newCall(builder.build()).execute().use { it.code }
      }

      fun identity(authenticatedActor: String?): Response {
        val builder =
          Request.Builder().url("http://127.0.0.1:${server.port}$UI_BUILDER_IDENTITY_PATH")
        if (authenticatedActor != null) builder.header(ACTOR_HEADER, authenticatedActor)
        return client.newCall(builder.build()).execute()
      }

      fun devicePresets(authenticatedActor: String?): Response {
        val builder =
          Request.Builder().url("http://127.0.0.1:${server.port}$UI_BUILDER_DEVICE_PRESETS_PATH")
        if (authenticatedActor != null) builder.header(ACTOR_HEADER, authenticatedActor)
        return client.newCall(builder.build()).execute()
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test(
        "published templates are readable without write access and carry the served catalog pin",
      ) {
        listedCatalogs =
          listOf(
            CatalogCapabilityV1.Builder(
                "compose-ui-builder-catalog/v1",
                CatalogBenchmarkV1.Builder(
                    "custom-kit",
                    "source",
                    "custom-kit",
                    "revision-7",
                    "runtime-7",
                  )
                  .build(),
                emptyList(),
              )
              .build(),
          )
        client
          .newCall(
            Request.Builder()
              .url(
                "http://127.0.0.1:${server.port}/api/ui-builder/v1/catalogs/custom-kit/templates",
              )
              .header(ACTOR_HEADER, "reader")
              .build(),
          )
          .execute()
          .use { response ->
            assertEquals(200, response.code)
            val payload =
              UI_BUILDER_JSON.decodeFromString<CatalogTemplateDocumentsV1>(response.body.string())
            assertEquals(1, payload.schemaVersion)
            assertEquals(
              CatalogReferenceV1("custom-kit", "revision-7", "candidate", "runtime-7"),
              payload.catalogPin,
            )
            assertEquals(
              mapOf("card" to published["card"]!!.document.toDesignDocumentV1()),
              payload.templates,
            )
            assertEquals("private, no-cache", response.header("Cache-Control"))
            assertNotNull(response.header("ETag"))
          }
        assertEquals(UiBuilderRouteCapability.READ, capabilities.last())
        assertRevalidates("/api/ui-builder/v1/catalogs/custom-kit/templates")
        // Refreshing templates must not be cached under a capability that still names the old pin.
        for (changed in listOf("revision", "runtime", "digest")) {
          publicationRevision = if (changed == "revision") "revision-8" else "revision-7"
          publicationRuntime = if (changed == "runtime") "runtime-8" else "runtime-7"
          publicationDigest = if (changed == "digest") "digest-8" else "candidate"
          client
            .newCall(
              Request.Builder()
                .url(
                  "http://127.0.0.1:${server.port}/api/ui-builder/v1/catalogs/custom-kit/templates",
                )
                .header(ACTOR_HEADER, "reader")
                .build(),
            )
            .execute()
            .use { response ->
              assertEquals(409, response.code)
              assertEquals("no-store", response.header("Cache-Control"))
            }
        }
      }

      test("the catalog list is a revalidatable GET answering exactly what listCatalogs does") {
        listedCatalogs =
          listOf(
            CatalogCapabilityV1.Builder(
                "compose-ui-builder-catalog/v1",
                CatalogBenchmarkV1.Builder("custom-kit", "source", "custom-kit", "revision-7", "rt")
                  .build(),
                emptyList(),
              )
              .build(),
          )
        val etag =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.port}$UI_BUILDER_CATALOGS_PATH")
                .header(ACTOR_HEADER, "reader")
                .build(),
            )
            .execute()
            .use { response ->
              assertEquals(200, response.code)
              assertEquals("private, no-cache", response.header("Cache-Control"))
              val envelope = json.decodeFromString<HttpResponseEnvelopeV1>(response.body.string())
              assertEquals(UI_BUILDER_CATALOGS_REQUEST_ID, envelope.requestId)
              assertEquals(
                listedCatalogs,
                assertIs<ee.schimke.composeai.uibuilder.protocol.CatalogsResponseV1>(
                    envelope.response,
                  )
                  .catalogs,
              )
              assertNotNull(response.header("ETag"))
            }
        assertEquals(UiBuilderRouteCapability.READ, capabilities.last())
        assertRevalidates(UI_BUILDER_CATALOGS_PATH)
        // A catalog refresh changes the body, so the old validator no longer answers 304.
        listedCatalogs = emptyList()
        client
          .newCall(
            Request.Builder()
              .url("http://127.0.0.1:${server.port}$UI_BUILDER_CATALOGS_PATH")
              .header(ACTOR_HEADER, "reader")
              .header("If-None-Match", etag)
              .build(),
          )
          .execute()
          .use { assertEquals(200, it.code) }
      }

      test("the summary view lists every catalog without what only editing reads") {
        val full =
          CatalogCapabilityV1.Builder(
              "compose-ui-builder-catalog/v1",
              CatalogBenchmarkV1.Builder("custom-kit", "source", "custom-kit", "revision-7", "rt")
                .build(),
              emptyList(),
            )
            .also {
              it.statusSemantics =
                kotlinx.serialization.json.buildJsonObject {
                  put("newDesign", kotlinx.serialization.json.JsonObject(emptyMap()))
                  put("platform", kotlinx.serialization.json.JsonPrimitive("mobile"))
                  put("components", kotlinx.serialization.json.JsonObject(emptyMap()))
                  put("builtins", kotlinx.serialization.json.JsonObject(emptyMap()))
                }
            }
            .build()
        listedCatalogs = listOf(full)
        fun list(query: String) =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.port}$UI_BUILDER_CATALOGS_PATH$query")
                .header(ACTOR_HEADER, "reader")
                .build(),
            )
            .execute()
        val summary =
          list("?view=summary").use { response ->
            assertEquals(200, response.code)
            assertEquals("private, no-cache", response.header("Cache-Control"))
            assertNotNull(response.header("ETag"))
            val envelope = json.decodeFromString<HttpResponseEnvelopeV1>(response.body.string())
            assertIs<ee.schimke.composeai.uibuilder.protocol.CatalogsResponseV1>(envelope.response)
              .catalogs
              .single()
          }
        assertEquals(full.benchmark, summary.benchmark)
        assertEquals(full.schema, summary.schema)
        assertEquals(emptyList(), summary.components)
        assertEquals(setOf("newDesign", "platform"), summary.statusSemantics.keys)
        // The full list is untouched by the view.
        list("").use {
          val envelope = json.decodeFromString<HttpResponseEnvelopeV1>(it.body.string())
          assertEquals(
            listOf(full),
            assertIs<ee.schimke.composeai.uibuilder.protocol.CatalogsResponseV1>(envelope.response)
              .catalogs,
          )
        }
        list("?view=everything").use {
          assertEquals(400, it.code)
          assertEquals("no-store", it.header("Cache-Control"))
        }
      }

      for ((actor, expected) in listOf(null to 401, "forbidden" to 403)) {
        test(
          "the catalog list refuses missing credentials and forbidden identities uncached: $actor",
        ) {
          val request =
            Request.Builder().url("http://127.0.0.1:${server.port}$UI_BUILDER_CATALOGS_PATH")
          if (actor != null) request.header(ACTOR_HEADER, actor)
          client.newCall(request.build()).execute().use {
            assertEquals(expected, it.code)
            assertEquals("no-store", it.header("Cache-Control"))
          }
        }
      }

      for ((actor, expected) in listOf(null to 401, "forbidden" to 403, "reader" to 404)) {
        test(
          "templates refuse missing credentials forbidden identities and unknown catalogs: $actor",
        ) {
          val request =
            Request.Builder()
              .url("http://127.0.0.1:${server.port}/api/ui-builder/v1/catalogs/missing/templates")
          if (actor != null) request.header(ACTOR_HEADER, actor)
          client.newCall(request.build()).execute().use { assertEquals(expected, it.code) }
        }
      }

      test("a catalog upgrade preview needs read access, not write") {
        // It writes nothing -- it answers what moving a design would cost -- and the designs it
        // exists
        // for are ones the catalog has already refused. A WRITE classification locked a read-only
        // caller out of the only answer such a design can still give.
        assertEquals(
          UiBuilderRouteCapability.READ,
          PreviewCatalogUpgradeRequestV1(
              "design",
              0,
              CatalogReferenceV1("m3", "a", "a", "runtime"),
              CatalogReferenceV1("m3", "b", "b", "runtime"),
            )
            .requiredCapability(),
        )
      }

      test("disabled document routes cannot reach the service") {
        if (UiBuilderBuildFeatures.remoteCompose) return@test
        // JSON is served in every build, because an A2UI catalog's JSON is its messages; the
        // capability
        // gate in the service still refuses it for any other catalog. `{}` is not a design
        // document,
        // so it is turned away before the service is called.
        client
          .newCall(
            Request.Builder()
              .url("http://127.0.0.1:${server.port}/api/ui-builder/v1/documents/export.json")
              .header(ACTOR_HEADER, "tester")
              .post("{}".toRequestBody())
              .build(),
          )
          .execute()
          .use { assertEquals(400, it.code) }
        for (format in listOf("png", "rc")) {
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.port}/api/ui-builder/v1/documents/export.$format")
                .header(ACTOR_HEADER, "tester")
                .post("{}".toRequestBody())
                .build(),
            )
            .execute()
            .use { assertEquals(404, it.code) }
        }
        assertTrue(calls.isEmpty())
      }

      test("authenticated actor and independent capabilities reach the same service port") {
        assertEquals(200, status("actor", ListCatalogsRequestV1))
        assertEquals(200, status("actor", ListDesignsRequestV1()))
        assertEquals(
          200,
          status("actor", ExportDesignRequestV1("design", format = ExportFormatV1.SVG)),
        )

        assertEquals(
          listOf(
            UiBuilderRouteCapability.READ,
            UiBuilderRouteCapability.READ,
            UiBuilderRouteCapability.EXPORT,
          ),
          capabilities,
        )
        assertEquals(listOf("actor", "actor", "actor"), calls.map { it.actor.actorId })
      }

      test("serve grant authorizer keeps read write and export capabilities independent") {
        val grantStore =
          ServeAgentGrantStore(
            maxCapabilities =
              setOf(
                AgentGrantCapability.UI_BUILDER_READ,
                AgentGrantCapability.UI_BUILDER_WRITE,
                AgentGrantCapability.UI_BUILDER_EXPORT,
              ),
          )
        val request =
          requireNotNull(
            grantStore.openRequest(
              label = "read-only builder",
              client = "test",
              requestedScope = AgentGrantScope.PREVIEW,
              requestedTtlSeconds = 60,
              requestedCapabilities = setOf(AgentGrantCapability.UI_BUILDER_READ),
            ),
          )
        val grant =
          requireNotNull(
            grantStore.approve(
              id = request.id,
              approvedBy = "owner",
              scope = AgentGrantScope.PREVIEW,
              ttlSeconds = 60,
              capabilities = setOf(AgentGrantCapability.UI_BUILDER_READ),
            ),
          )
        val isolatedRegistry = ServeSessionRegistry(open = { null })
        val isolated =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "operator-token",
              sessions = isolatedRegistry,
              defaultSessionId = "unused",
              agentGrants = grantStore,
              uiBuilderService = service,
              uiBuilderAuthorization =
                ServeUiBuilderAuthorization.fromServeIdentity(
                  serverToken = "operator-token",
                  githubAuth = null,
                  agentGrants = grantStore,
                ),
            )
            .also(ServeHttpServer::start)
        try {
          assertEquals(
            200,
            authenticatedPost(
              isolated.port,
              actorId = "agent:${grant.fingerprint}",
              request = ListCatalogsRequestV1,
              bearer = grant.token,
            ),
          )
          assertEquals(
            403,
            authenticatedPost(
              isolated.port,
              actorId = "agent:${grant.fingerprint}",
              request = ExportDesignRequestV1("design", format = ExportFormatV1.SVG),
              bearer = grant.token,
            ),
          )
          assertEquals(
            200,
            authenticatedPost(
              isolated.port,
              actorId = "operator",
              request = ExportDesignRequestV1("design", format = ExportFormatV1.SVG),
              serverToken = "operator-token",
            ),
          )
        } finally {
          isolated.stop()
          isolatedRegistry.close()
        }
      }

      test("browser exchange keeps the grant actor and capabilities without carrying its token") {
        val grantStore =
          ServeAgentGrantStore(
            maxCapabilities =
              setOf(
                AgentGrantCapability.UI_BUILDER_READ,
                AgentGrantCapability.UI_BUILDER_WRITE,
                AgentGrantCapability.UI_BUILDER_EXPORT,
              ),
          )
        val request =
          requireNotNull(
            grantStore.openRequest(
              label = "browser collaborator",
              client = "test",
              requestedScope = AgentGrantScope.PREVIEW,
              requestedTtlSeconds = 600,
              requestedCapabilities = setOf(AgentGrantCapability.UI_BUILDER_READ),
            ),
          )
        val grant =
          requireNotNull(
            grantStore.approve(
              id = request.id,
              approvedBy = "operator (token)",
              approvedByActorId = "operator",
              scope = AgentGrantScope.PREVIEW,
              ttlSeconds = 600,
              capabilities = setOf(AgentGrantCapability.UI_BUILDER_READ),
            ),
          )
        val isolatedRegistry = ServeSessionRegistry(open = { null })
        val isolated =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = "operator-token",
              sessions = isolatedRegistry,
              defaultSessionId = "unused",
              agentGrants = grantStore,
              uiBuilderService = service,
              uiBuilderAuthorization =
                ServeUiBuilderAuthorization.fromServeIdentity(
                  serverToken = "operator-token",
                  githubAuth = null,
                  agentGrants = grantStore,
                ),
            )
            .also(ServeHttpServer::start)
        val browser = OkHttpClient.Builder().followRedirects(false).build()
        try {
          val cookie =
            browser
              .newCall(
                Request.Builder()
                  .url(
                    "http://127.0.0.1:${isolated.port}/ui-builder/?session=live&" +
                      "actor=agent%3A${grant.fingerprint}&token=${grant.token}",
                  )
                  .header("Accept", "text/html,application/xhtml+xml")
                  .build(),
              )
              .execute()
              .use { response ->
                assertEquals(302, response.code)
                assertEquals(
                  "/ui-builder/?session=live&actor=agent%3A${grant.fingerprint}",
                  response.header("Location"),
                )
                val setCookie =
                  response.headers("Set-Cookie").single {
                    it.startsWith("${ServeAgentGrantCookie.NAME}=")
                  }
                assertFalse(
                  setCookie.contains(grant.token),
                  "the cookie must not contain the bearer",
                )
                assertTrue(setCookie.contains("HttpOnly"), setCookie)
                assertTrue(setCookie.contains("SameSite=Lax"), setCookie)
                assertTrue(setCookie.contains("Path=/"), setCookie)
                setCookie.substringBefore(';')
              }

          val identityBody =
            browser
              .newCall(
                Request.Builder()
                  .url("http://127.0.0.1:${isolated.port}$UI_BUILDER_IDENTITY_PATH")
                  .header("Cookie", cookie)
                  .build(),
              )
              .execute()
              .use {
                assertEquals(200, it.code)
                it.body.string()
              }
          assertEquals(
            "agent:${grant.fingerprint}",
            json.decodeFromString(UiBuilderIdentityV1.serializer(), identityBody).actorId,
          )
          browser
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${isolated.port}/status")
                .header("Cookie", cookie)
                .build(),
            )
            .execute()
            .use {
              assertEquals(200, it.code)
              assertFalse(
                it.body.string().contains(grant.token),
                "browser links must stay token-free",
              )
            }
          assertEquals(
            200,
            authenticatedPost(
              isolated.port,
              actorId = "agent:${grant.fingerprint}",
              request = ListCatalogsRequestV1,
              cookie = cookie,
            ),
          )
          assertEquals(
            403,
            authenticatedPost(
              isolated.port,
              actorId = "agent:${grant.fingerprint}",
              request = ExportDesignRequestV1("design", format = ExportFormatV1.SVG),
              cookie = cookie,
            ),
          )
          assertEquals(
            403,
            authenticatedPost(
              isolated.port,
              actorId = "agent:${grant.fingerprint}",
              request = ListCatalogsRequestV1,
              cookie = cookie,
              origin = "https://attacker.example",
            ),
          )

          browser
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${isolated.port}/status")
                .header(ServeHttpServer.TOKEN_HEADER, "operator-token")
                .header("Cookie", cookie)
                .build(),
            )
            .execute()
            .use {
              assertEquals(200, it.code)
              assertTrue(
                it.body.string().contains("token=operator-token"),
                "an ambient grant cookie must not replace explicit operator authority",
              )
            }
          browser
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${isolated.port}/api/presence")
                .header(ServeHttpServer.TOKEN_HEADER, "operator-token")
                .header("Cookie", cookie)
                .post("{}".toRequestBody())
                .build(),
            )
            .execute()
            .use {
              assertEquals(
                204,
                it.code,
                "the preview-only ambient grant must not block a live lane",
              )
              assertTrue(
                it.headers("Set-Cookie").any { value ->
                  value.startsWith("${ServeAgentGrantCookie.NAME}=") && value.contains("Max-Age=0")
                },
              )
            }
          browser
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${isolated.port}/api/presence")
                .header(
                  "Cookie",
                  "$cookie; ${ServeBrowseCookie.NAME}=${ServeBrowseCookie.value("operator-token")}",
                )
                .header("Origin", "http://127.0.0.1:${isolated.port}")
                .post("{}".toRequestBody())
                .build(),
            )
            .execute()
            .use {
              assertEquals(204, it.code, "the operator browse cookie must outrank an ambient grant")
            }
          browser
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${isolated.port}${ServeAgentGrants.LEAVE_PATH}")
                .header("Cookie", cookie)
                .post("".toRequestBody())
                .build(),
            )
            .execute()
            .use {
              assertEquals(204, it.code)
              val cleared =
                it.headers("Set-Cookie").single { value ->
                  value.startsWith("${ServeAgentGrantCookie.NAME}=")
                }
              assertTrue(cleared.contains("Max-Age=0"), cleared)
              assertTrue(cleared.contains("HttpOnly"), cleared)
            }

          assertTrue(grantStore.revoke(grant.id, "test"))
          browser
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${isolated.port}$UI_BUILDER_IDENTITY_PATH")
                .header("Cookie", cookie)
                .build(),
            )
            .execute()
            .use { assertEquals(401, it.code) }
        } finally {
          isolated.stop()
          isolatedRegistry.close()
        }
      }

      test("missing forbidden and spoofed actors never reach the service") {
        val missing = post(null, ListCatalogsRequestV1)
        assertEquals(401, missing.code)
        assertEquals("no-store", missing.header("Cache-Control"))
        assertEquals("Bearer", missing.header("WWW-Authenticate"))
        assertEquals(
          ServiceErrorCodeV1.UNAUTHORIZED,
          assertIs<ErrorResponseV1>(decode(missing).response).error.code,
        )

        val forbidden = post("forbidden", ListCatalogsRequestV1)
        assertEquals(403, forbidden.code)
        assertEquals(
          ServiceErrorCodeV1.FORBIDDEN,
          assertIs<ErrorResponseV1>(decode(forbidden).response).error.code,
        )

        val spoofed = post("authenticated", ListCatalogsRequestV1, envelopeActor = "somebody-else")
        assertEquals(403, spoofed.code)
        spoofed.close()

        val nestedSpoof =
          post(
            "authenticated",
            UpdatePresenceRequestV1(
              designId = "design",
              presence =
                PresenceV1(
                  actorId = "somebody-else",
                  clientId = "browser",
                  displayName = "Spoof",
                  colorArgbHex = "FF000000",
                  observedRevision = 0,
                ),
            ),
          )
        assertEquals(401, nestedSpoof.code)
        assertEquals(
          ServiceErrorCodeV1.UNAUTHORIZED,
          assertIs<ErrorResponseV1>(decode(nestedSpoof).response).error.code,
        )
        assertTrue(calls.isEmpty())
      }

      test("websocket authenticates read reconnect cursor and closes its subscription") {
        val opened = CountDownLatch(1)
        val received = CountDownLatch(1)
        val closed = CountDownLatch(1)
        var receivedText: String? = null
        val socket =
          client.newWebSocket(
            Request.Builder()
              .url(
                "ws://127.0.0.1:${server.port}/api/ui-builder/v1/designs/design/updates?afterSequence=41",
              )
              .header(ACTOR_HEADER, "browser")
              .build(),
            object : WebSocketListener() {
              override fun onOpen(webSocket: WebSocket, response: Response) {
                opened.countDown()
              }

              override fun onMessage(webSocket: WebSocket, text: String) {
                receivedText = text
                received.countDown()
                webSocket.close(1000, "test complete")
              }

              override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                closed.countDown()
              }
            },
          )

        assertTrue(opened.await(5, TimeUnit.SECONDS))
        assertTrue(subscriptionOpened.await(5, TimeUnit.SECONDS))
        val presence =
          PresenceV1(
            actorId = "collaborator",
            clientId = "browser-two",
            displayName = "Collaborator",
            colorArgbHex = "FF336699",
            observedRevision = 12,
          )
        updateListener?.invoke(UiBuilderServiceUpdate.Presence(PresenceUpsertV1(presence)))
        assertTrue(received.await(5, TimeUnit.SECONDS))
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        assertTrue(subscriptionClosed.await(5, TimeUnit.SECONDS))
        assertEquals(1, subscriptions.size)
        assertEquals("browser", subscriptions.single().actor.actorId)
        assertEquals("design", subscriptions.single().designId)
        assertEquals(41L, subscriptions.single().afterSequence)
        assertEquals(UiBuilderRouteCapability.READ, capabilities.last())
        val update =
          json.decodeFromString(
            ee.schimke.composeai.uibuilder.protocol.DesignUpdateEnvelopeV1.serializer(),
            requireNotNull(receivedText),
          )
        assertEquals("design", update.designId)
        assertEquals(
          presence,
          assertIs<PresenceDesignUpdateV1>(update.update).update.let {
            assertIs<PresenceUpsertV1>(it).presence
          },
        )
        socket.cancel()
      }

      test("websocket rejects missing authentication before subscribing") {
        val terminated = CountDownLatch(1)
        var closeCode: Int? = null
        var failure: Throwable? = null
        val socket =
          client.newWebSocket(
            Request.Builder()
              .url("ws://127.0.0.1:${server.port}/api/ui-builder/v1/designs/design/updates")
              .build(),
            object : WebSocketListener() {
              override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                closeCode = code
                terminated.countDown()
              }

              override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                closeCode = code
                terminated.countDown()
              }

              override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                failure = t
                terminated.countDown()
              }
            },
          )

        assertTrue(terminated.await(5, TimeUnit.SECONDS))
        assertTrue(closeCode == 1008 || failure != null)
        assertTrue(subscriptions.isEmpty())
        assertNull(updateListener)
        socket.cancel()
      }

      test("live svg export is export-gated and serves the current revision as svg") {
        assertEquals(401, liveExport(null, "export.svg").use { it.code })
        assertEquals(403, liveExport("forbidden", "export.svg").use { it.code })

        liveExport("github:someone", "export.svg").use { response ->
          assertEquals(200, response.code)
          assertEquals(UiBuilderRouteCapability.EXPORT, capabilities.last())
          assertEquals("image/svg+xml; charset=utf-8", response.header("Content-Type"))
          assertEquals("no-store", response.header("Cache-Control"))
          assertEquals("\"svg-digest\"", response.header("ETag"))
          assertEquals("inline; filename=\"design-1.svg\"", response.header("Content-Disposition"))
          // The URL named no revision, so the header is how a consumer learns which one it got.
          assertEquals("7", response.header(UI_BUILDER_REVISION_HEADER))
          assertEquals(LIVE_SVG, response.body.string())
        }
        // The route is the protocol export by another name: same request, same actor, no revision
        // pin.
        val export = assertIs<UiBuilderServiceRequest.ExportDesign>(calls.last().request)
        assertEquals("design-1", export.designId)
        assertEquals(ExportFormatV1.SVG, export.format)
        assertNull(export.revision)
        assertEquals("github:someone", calls.last().actor.actorId)
      }

      test("live png export decodes the artifact and honours download and revision") {
        liveExport("actor", "export.png?download=1&revision=3").use { response ->
          assertEquals(200, response.code)
          assertEquals("image/png", response.header("Content-Type"))
          assertEquals(
            "attachment; filename=\"design-1.png\"",
            response.header("Content-Disposition"),
          )
          assertEquals("3", response.header(UI_BUILDER_REVISION_HEADER))
          assertTrue(LIVE_PNG.contentEquals(response.body.bytes()))
        }
        val export = assertIs<UiBuilderServiceRequest.ExportDesign>(calls.last().request)
        assertEquals(ExportFormatV1.PNG, export.format)
        assertEquals(3L, export.revision)
      }

      test("a live picture export refuses placeholders unless the link opts into them") {
        liveExport("actor", "export.png").use { assertEquals(200, it.code) }
        assertEquals(
          false,
          assertIs<UiBuilderServiceRequest.ExportDesign>(calls.last().request).allowPlaceholders,
        )
        liveExport("actor", "export.svg?placeholders=allow").use { assertEquals(200, it.code) }
        assertEquals(
          true,
          assertIs<UiBuilderServiceRequest.ExportDesign>(calls.last().request).allowPlaceholders,
        )
        // Only `allow` opts in.
        liveExport("actor", "export.png?placeholders=yes").use { assertEquals(200, it.code) }
        assertEquals(
          false,
          assertIs<UiBuilderServiceRequest.ExportDesign>(calls.last().request).allowPlaceholders,
        )
      }

      test("an opt into placeholders reaches only an export request") {
        val actor = AuthenticatedUiBuilderActor("actor")
        val export =
          UiBuilderServiceCall(
            actor,
            UiBuilderServiceRequest.ExportDesign("design-1", null, ExportFormatV1.PNG),
          )
        assertEquals(
          true,
          assertIs<UiBuilderServiceRequest.ExportDesign>(export.allowingPlaceholders(true).request)
            .allowPlaceholders,
        )
        assertEquals(export, export.allowingPlaceholders(false))
        val other = UiBuilderServiceCall(actor, UiBuilderServiceRequest.ListCatalogs)
        assertEquals(other, other.allowingPlaceholders(true))
      }

      test(
        "live export answers a refusal with the refusal's status and a bad revision before asking",
      ) {
        assertEquals(404, liveExport("actor", "export.svg", designId = "missing").use { it.code })
        val before = calls.size
        assertEquals(400, liveExport("actor", "export.svg?revision=latest").use { it.code })
        assertEquals(before, calls.size, "a malformed revision must not reach the service")
      }

      test("document routes preserve pinned bytes and refuse diagnostic errors as HTTP failures") {
        val formats = ee.schimke.composeai.uibuilder.export.RemoteDocumentExportSupport.formats
        if (System.getenv("VERIFY_REMOTE_DOCUMENT_EXPORTS") == "true") assertEquals(2, formats.size)
        org.junit.jupiter.api.Assumptions.assumeTrue(formats.isNotEmpty())
        for (format in formats) {
          val binary = format.name == "RC"
          val bytes = if (binary) byteArrayOf(0, 127, -128, -1) else "{\"root\":{}}".toByteArray()
          exportAnswer = { request ->
            UiBuilderServiceResponse.Export(
              ExportArtifactV1(
                format = request.format,
                mediaType = if (binary) "application/octet-stream" else "application/json",
                encoding = if (binary) ExportEncodingV1.BASE64 else ExportEncodingV1.UTF8,
                content =
                  if (binary) java.util.Base64.getEncoder().encodeToString(bytes)
                  else bytes.decodeToString(),
                contentDigest = "document-digest",
                diagnostics =
                  listOf(
                    ExportDiagnosticV1(
                      DiagnosticSeverityV1.INFO,
                      "REVISION_PINNED_REMOTE_EXPORT",
                      "Exported design design-1 revision 3 (hash).",
                    ),
                  ),
              ),
            )
          }
          val suffix = "export.${format.name.lowercase()}?revision=3&download=1"
          assertEquals(401, liveExport(null, suffix).use { it.code })
          liveExport("actor", suffix).use {
            assertEquals(200, it.code)
            assertEquals("3", it.header(UI_BUILDER_REVISION_HEADER))
            assertEquals("\"document-digest\"", it.header("ETag"))
            assertTrue(bytes.contentEquals(it.body.bytes()))
          }
          val previous = exportAnswer
          exportAnswer = { request ->
            val artifact = (previous(request) as UiBuilderServiceResponse.Export).artifact
            UiBuilderServiceResponse.Export(
              artifact.copy(
                diagnostics =
                  listOf(
                    ExportDiagnosticV1(
                      DiagnosticSeverityV1.ERROR,
                      "REMOTE_EXPORT_UNSUPPORTED",
                      "nodes[choice]: unmapped component",
                    ),
                  ),
              ),
            )
          }
          liveExport("actor", suffix).use {
            assertEquals(422, it.code)
            assertTrue(it.body.string().contains("nodes[choice]"))
            assertNull(it.header("Content-Disposition"))
          }
        }
      }

      test("live Lovelace JSON preserves provenance headers without a requested revision") {
        val content = "{\"views\":[]}"
        exportAnswer = { request ->
          assertEquals(ExportFormatV1.JSON, request.format)
          assertNull(request.revision)
          UiBuilderServiceResponse.Export(
            ExportArtifactV1(
              format = ExportFormatV1.JSON,
              mediaType = "application/json; charset=utf-8",
              encoding = ExportEncodingV1.UTF8,
              content = content,
              contentDigest = "lovelace-digest",
              diagnostics =
                listOf(
                  ExportDiagnosticV1(
                    DiagnosticSeverityV1.INFO,
                    "REVISION_PINNED_LOVELACE_EXPORT",
                    "Exported design design-1 revision 12 (hash).",
                  ),
                ),
            ),
          )
        }
        assertEquals(401, liveExport(null, "export.json").use { it.code })
        liveExport("actor", "export.json?download=1").use { response ->
          assertEquals(200, response.code)
          assertEquals("12", response.header(UI_BUILDER_REVISION_HEADER))
          assertEquals("\"lovelace-digest\"", response.header("ETag"))
          assertEquals("application/json; charset=utf-8", response.header("Content-Type"))
          assertEquals(
            "attachment; filename=\"design-1.json\"",
            response.header("Content-Disposition"),
          )
          assertEquals(content, response.body.string())
        }
      }

      test("identity reports the authenticated actor the request lane demands") {
        assertEquals(401, identity(null).use { it.code })
        assertEquals(403, identity("forbidden").use { it.code })

        val body =
          identity("github:someone").use {
            assertEquals(200, it.code)
            // Admitted on READ; WRITE is then only asked, to report it.
            assertEquals(
              listOf(UiBuilderRouteCapability.READ, UiBuilderRouteCapability.WRITE),
              capabilities.takeLast(2),
            )
            assertEquals("no-store", it.header("Cache-Control"))
            it.body.string()
          }
        val payload = json.decodeFromString(UiBuilderIdentityV1.serializer(), body)
        assertEquals(1, payload.schemaVersion)
        assertEquals("github:someone", payload.actorId)
        assertEquals(true, payload.canWrite)
        assertEquals(null, payload.writeDeniedReason)
        // The point of the endpoint: an envelope declaring what it reports is accepted.
        assertEquals(200, status("github:someone", ListCatalogsRequestV1, payload.actorId))
      }

      test("identity reports that a read-only caller cannot write, and why") {
        val payload =
          identity("reader").use {
            assertEquals(200, it.code)
            json.decodeFromString(UiBuilderIdentityV1.serializer(), it.body.string())
          }

        assertEquals("reader", payload.actorId)
        assertEquals(false, payload.canWrite)
        assertTrue(payload.writeDeniedReason!!.isNotBlank())
        // No GitHub sign-in on this host, so there is nowhere to send anyone.
        assertEquals(null, payload.signInUrl)
      }

      test("an unauthenticated identity request is still a 401, now with a JSON body") {
        identity(null).use {
          assertEquals(401, it.code)
          assertEquals("Bearer", it.header("WWW-Authenticate"))
          val refusal =
            json.decodeFromString(UiBuilderIdentityRefusalV1.serializer(), it.body.string())
          assertEquals("authentication is required", refusal.message)
          assertEquals(null, refusal.signInUrl)
        }
      }

      test("device presets are public, CORS-open and derived from the render catalog") {
        // Compile-time data naming no design: a sandboxed MCP App frame with no credential reads
        // it.
        for (actor in listOf(null, "forbidden")) {
          devicePresets(actor).use {
            assertEquals(200, it.code)
            assertEquals("*", it.header("Access-Control-Allow-Origin"))
          }
        }

        val body =
          devicePresets("actor").use {
            assertEquals(200, it.code)
            assertEquals("public, max-age=300", it.header("Cache-Control"))
            it.body.string()
          }
        val payload = json.decodeFromString(UiBuilderDevicePresetsV1.serializer(), body)
        assertEquals(1, payload.schemaVersion)
        // The editor's whole reason for fetching this: the frames are the ones the backend renders.
        val tablet = payload.presets.single { it.id == "id:pixel_tablet" }
        assertEquals(1280, tablet.widthDp)
        assertEquals(800, tablet.heightDp)
        assertEquals(2.0, tablet.density)
        assertEquals("Pixel Tablet", tablet.label)
        assertEquals("Tablets", tablet.group)
      }
    }
}

private const val ACTOR_HEADER = "X-Test-Ui-Builder-Actor"

private val json = Json {
  encodeDefaults = true
  explicitNulls = false
}

private fun decode(response: Response): HttpResponseEnvelopeV1 = response.use {
  json.decodeFromString(HttpResponseEnvelopeV1.serializer(), it.body.string())
}

private const val LIVE_SVG =
  "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 4 4\"><rect width=\"4\" height=\"4\"/></svg>"

/** A PNG signature followed by a few bytes: enough to prove the base64 came back as bytes. */
private val LIVE_PNG =
  byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D)
