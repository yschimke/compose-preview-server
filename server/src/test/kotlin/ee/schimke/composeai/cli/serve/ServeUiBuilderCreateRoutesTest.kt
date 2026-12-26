package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.CatalogBenchmarkV1
import ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessActionV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessRoleV1
import ee.schimke.composeai.uibuilder.protocol.DesignActorAccessV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignHomeV1
import ee.schimke.composeai.uibuilder.protocol.DesignListItemV1
import ee.schimke.composeai.uibuilder.protocol.DesignStateV1
import ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.protocol.ServiceSnapshotV1
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceError
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.coroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Creating a design is a request with a method, and its answer is where the design lives.
 *
 * Two routes, one rule: the id is chosen by the caller, and neither route ever overwrites. The form
 * `POST` exists so a browser can submit it and follow the `303` itself; the `PUT` exists so a
 * programmatic caller can say the same thing about a document it already has, with the precondition
 * (`If-None-Match: *`) spelled out rather than implied.
 */
val ServeUiBuilderCreateRoutesTest by testSuite {
  testFixture {
    object {
      val created = CopyOnWriteArrayList<String>()

      val visibility = ConcurrentHashMap<String, UiBuilderDefaultVisibility>()

      val createdDocuments = java.util.concurrent.ConcurrentHashMap<String, DesignDocumentV1>()

      val documents = ConcurrentHashMap<String, DesignDocumentV1>()

      val service =
        object : UiBuilderServicePort {
          override suspend fun execute(call: UiBuilderServiceCall): UiBuilderServiceResponse =
            when (val request = call.request) {
              is UiBuilderServiceRequest.OpenDesign ->
                documents[request.designId]?.let { document ->
                  UiBuilderServiceResponse.Snapshot(
                    ServiceSnapshotV1(
                      designId = document.id,
                      state = DesignStateV1(lastSequence = 0, document = document),
                      catalog = catalog,
                      retainedFromSequence = 0,
                    ),
                  )
                }
                  ?: UiBuilderServiceResponse.Error(
                    UiBuilderServiceError(ServiceErrorCodeV1.NOT_FOUND, "missing"),
                  )
              is UiBuilderServiceRequest.GetSnapshot ->
                documents[request.designId]
                  ?.takeIf { request.revision == null || request.revision == it.revision }
                  ?.let { document ->
                    UiBuilderServiceResponse.Snapshot(
                      ServiceSnapshotV1(
                        designId = document.id,
                        state = DesignStateV1(lastSequence = 0, document = document),
                        catalog = catalog,
                        retainedFromSequence = 0,
                      ),
                    )
                  }
                  ?: UiBuilderServiceResponse.Error(
                    UiBuilderServiceError(ServiceErrorCodeV1.NOT_FOUND, "missing"),
                  )
              is UiBuilderServiceRequest.ListCatalogs ->
                UiBuilderServiceResponse.Catalogs(listOf(catalog))
              is UiBuilderServiceRequest.CreateDesign ->
                if (request.document.id.startsWith("refused")) {
                  // The service says "bad request" for every refusal, a design limit as much as a
                  // duplicate id.
                  UiBuilderServiceResponse.Error(
                    UiBuilderServiceError(ServiceErrorCodeV1.BAD_REQUEST, "design limit reached"),
                  )
                } else {
                  visibility[request.document.id] =
                    coroutineContext[CreationVisibility]?.value ?: UiBuilderDefaultVisibility.PUBLIC
                  created += request.document.id
                  createdDocuments[request.document.id] = request.document
                  documents[request.document.id] = request.document
                  UiBuilderServiceResponse.Catalogs(emptyList())
                }
              is UiBuilderServiceRequest.RenameDesign -> {
                val document = documents[request.designId]
                when {
                  document == null ->
                    UiBuilderServiceResponse.Error(
                      UiBuilderServiceError(ServiceErrorCodeV1.NOT_FOUND, "missing"),
                    )
                  call.actor.actorId == "reader" ->
                    UiBuilderServiceResponse.Error(
                      UiBuilderServiceError(ServiceErrorCodeV1.FORBIDDEN, "actor may not write"),
                    )
                  request.title.isBlank() ->
                    UiBuilderServiceResponse.Error(
                      UiBuilderServiceError(
                        ServiceErrorCodeV1.BAD_REQUEST,
                        "design title is blank",
                      ),
                    )
                  else -> {
                    val renamed = document.copy(title = request.title.trim())
                    documents[request.designId] = renamed
                    UiBuilderServiceResponse.DesignRenamed(
                      DesignListItemV1(
                        designId = renamed.id,
                        title = renamed.title,
                        revision = renamed.revision,
                        accessRevision = 1,
                        catalogPin = renamed.catalogPin,
                        createdAtEpochMillis = 1_000,
                        updatedAtEpochMillis = 2_000,
                        ownerActorId = call.actor.actorId,
                        requesterAccess =
                          DesignActorAccessV1(
                            actorId = call.actor.actorId,
                            role = DesignAccessRoleV1.OWNER,
                            allowedActions = DesignAccessActionV1.entries,
                          ),
                      ),
                    )
                  }
                }
              }
              else -> UiBuilderServiceResponse.Catalogs(emptyList())
            }

          override fun subscribe(
            call: UiBuilderSubscriptionCall,
            listener: (UiBuilderServiceUpdate) -> Unit,
          ): Closeable = Closeable {}
        }

      val authorization = ServeUiBuilderAuthorization { call, _, _ ->
        when (val actor = call.request.headers["X-Test-Actor"]) {
          null -> UiBuilderAuthorizationDecision.Missing
          "forbidden" -> UiBuilderAuthorizationDecision.Forbidden
          else -> UiBuilderAuthorizationDecision.Authorized(actor)
        }
      }

      val builderDir =
        Files.createTempDirectory("serve-ui-builder-create").toFile().also { dir ->
          dir.deleteOnExit()
          File(dir, "index.html").writeText("<!doctype html><title>Compose UI builder</title>")
        }

      val registry = ServeSessionRegistry(open = { null })

      val server =
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            canonicalOrigin = PUBLIC_ORIGIN,
            token = "operator-token",
            sessions = registry,
            defaultSessionId = "unused",
            uiBuilderDir = builderDir,
            uiBuilderCatalogs = setOf("m3-catalog"),
            uiBuilderService = service,
            uiBuilderAuthorization = authorization,
          )
          .also(ServeHttpServer::start)

      val client = OkHttpClient.Builder().followRedirects(false).build()

      fun tearDown() {
        server.stop()
        registry.close()
      }

      fun url(path: String) = "http://127.0.0.1:${server.port}$path"

      fun create(id: String) {
        client
          .newCall(
            Request.Builder()
              .url(url("/ui-builder/designs"))
              .header("X-Test-Actor", "operator")
              .post(
                FormBody.Builder()
                  .add("designId", id)
                  .add("catalog", "m3-catalog")
                  .add("template", "blank")
                  .build(),
              )
              .build(),
          )
          .execute()
          .use { assertEquals(303, it.code) }
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("creation form carries explicit visibility and otherwise keeps the operator default") {
        for ((name, choice) in
          listOf(
            "default" to null,
            "private" to "private",
            "public" to "public",
            "invalid" to "invalid",
          )) {
          val form =
            FormBody.Builder()
              .add("designId", name)
              .add("catalog", "m3-catalog")
              .add("template", "blank")
          choice?.let { form.add("visibility", it) }
          client
            .newCall(
              Request.Builder()
                .url(url("/ui-builder/designs"))
                .header("X-Test-Actor", "operator")
                .post(form.build())
                .build(),
            )
            .execute()
            .use { assertEquals(if (choice == "invalid") 400 else 303, it.code) }
        }
        assertEquals(
          mapOf(
            // No field (an older editor or form): the operator's default — PUBLIC in this fake.
            "default" to UiBuilderDefaultVisibility.PUBLIC,
            "private" to UiBuilderDefaultVisibility.PRIVATE,
            "public" to UiBuilderDefaultVisibility.PUBLIC,
          ),
          visibility,
        )
      }

      test("the New design form creates once and redirects to the design's permalink") {
        val form =
          FormBody.Builder()
            .add("designId", "mywidget3")
            .add("catalog", "m3-catalog")
            .add("template", "blank")
            .build()
        val request =
          Request.Builder()
            .url(url("/ui-builder/designs?token=t"))
            .header("X-Test-Actor", "operator")
            .header("Origin", "http://127.0.0.1:${server.port}")
            .post(form)
            .build()
        client.newCall(request).execute().use { response ->
          assertEquals(303, response.code)
          assertEquals("/ui-builder/mywidget3?token=t", response.header("Location"))
        }
        assertEquals(listOf("mywidget3"), created)

        // Submitting the same form again is not an error and is not a second design: creation never
        // overwrites, so the answer is the same redirect to the design that is already there.
        client
          .newCall(
            Request.Builder()
              // The old catalog-prefixed action remains a compatibility input, but its output is
              // the
              // same catalog-free permalink.
              .url(url("/ui-builder/m3-catalog"))
              .header("X-Test-Actor", "operator")
              .post(
                FormBody.Builder().add("designId", "mywidget3").add("template", "blank").build(),
              )
              .build(),
          )
          .execute()
          .use { response ->
            assertEquals(303, response.code)
            assertEquals("/ui-builder/mywidget3", response.header("Location"))
          }
        assertEquals(listOf("mywidget3"), created)
      }

      test("the New design form carries the author's title, and a blank one keeps the template's") {
        fun create(id: String, title: String?) {
          val form =
            FormBody.Builder()
              .add("designId", id)
              .add("catalog", "m3-catalog")
              .add("template", "blank")
          title?.let { form.add("title", it) }
          client
            .newCall(
              Request.Builder()
                .url(url("/ui-builder/designs"))
                .header("X-Test-Actor", "operator")
                .post(form.build())
                .build(),
            )
            .execute()
            .use { assertEquals(303, it.code) }
        }
        create("titled", "  Checkout screen  ")
        create("untitled", "   ")
        create("older-form", null)

        val titled = createdDocuments.getValue("titled")
        assertEquals("Checkout screen", titled.title)
        assertEquals("titled", titled.id, "the title never becomes the id")
        val templateTitle = createdDocuments.getValue("older-form").title
        assertTrue(templateTitle.isNotBlank())
        assertEquals(templateTitle, createdDocuments.getValue("untitled").title)
      }

      test("PUT title renames a design without touching its id or revision") {
        create("renamed")
        val before = documents.getValue("renamed")
        fun putTitle(
          id: String,
          body: String,
          actor: String? = "operator",
          contentType: String = "application/json",
        ): Pair<Int, String> {
          val builder =
            Request.Builder()
              .url(url("/api/ui-builder/v1/designs/$id/title"))
              .put(body.toRequestBody(contentType.toMediaType()))
          if (actor != null) builder.header("X-Test-Actor", actor)
          return client.newCall(builder.build()).execute().use { it.code to it.body.string() }
        }

        val (code, body) = putTitle("renamed", """{"title":"Order summary"}""")
        assertEquals(200, code, body)
        assertTrue("\"title\":\"Order summary\"" in body, body)
        assertTrue("\"designId\":\"renamed\"" in body, body)
        val after = documents.getValue("renamed")
        assertEquals("Order summary", after.title)
        assertEquals(before.id, after.id)
        assertEquals(before.revision, after.revision)

        assertEquals(400, putTitle("renamed", """{"title":"  "}""").first)
        assertEquals(400, putTitle("renamed", """{"name":"x"}""").first)
        assertEquals(415, putTitle("renamed", "title=x", contentType = "text/plain").first)
        assertEquals(404, putTitle("missing", """{"title":"x"}""").first)
        assertEquals(403, putTitle("renamed", """{"title":"x"}""", actor = "reader").first)
        assertEquals(403, putTitle("renamed", """{"title":"x"}""", actor = "forbidden").first)
        assertEquals(401, putTitle("renamed", """{"title":"x"}""", actor = null).first)
        assertEquals("Order summary", documents.getValue("renamed").title)
      }

      test("the designs page renames by form and redirects back to the index") {
        create("paged")
        fun post(title: String, origin: String? = null): Int {
          val builder =
            Request.Builder()
              .url(url("/ui-builder/paged/rename"))
              .header("X-Test-Actor", "operator")
              .post(FormBody.Builder().add("title", title).build())
          if (origin != null) builder.header("Origin", origin)
          return client.newCall(builder.build()).execute().use { it.code }
        }
        assertEquals(403, post("Cross-site", origin = "https://evil.example"))
        assertEquals(400, post(" "))
        assertEquals(303, post("Paged title"))
        assertEquals("Paged title", documents.getValue("paged").title)
      }

      test(
        "a create the service refuses is reported, not redirected to a design that is not there",
      ) {
        val request =
          Request.Builder()
            .url(url("/ui-builder/designs"))
            .header("X-Test-Actor", "operator")
            .post(
              FormBody.Builder()
                .add("designId", "refused-design")
                .add("catalog", "m3-catalog")
                .add("template", "blank")
                .build(),
            )
            .build()
        client.newCall(request).execute().use { response ->
          assertEquals(400, response.code)
          assertTrue("design limit reached" in response.body.string())
        }
        assertTrue(created.isEmpty())
      }

      test("a create form refuses what it cannot honour") {
        fun post(
          path: String,
          form: FormBody,
          actor: String? = "operator",
          origin: String? = null,
        ): Int {
          val builder = Request.Builder().url(url(path)).post(form)
          if (actor != null) builder.header("X-Test-Actor", actor)
          if (origin != null) builder.header("Origin", origin)
          return client.newCall(builder.build()).execute().use { it.code }
        }
        val blank =
          FormBody.Builder()
            .add("designId", "another")
            .add("catalog", "m3-catalog")
            .add("template", "blank")
            .build()

        assertEquals(
          404,
          post(
            "/ui-builder/designs",
            FormBody.Builder()
              .add("designId", "another")
              .add("catalog", "not-served")
              .add("template", "blank")
              .build(),
          ),
        )
        assertEquals(401, post("/ui-builder/designs", blank, actor = null))
        assertEquals(403, post("/ui-builder/designs", blank, actor = "forbidden"))
        assertEquals(403, post("/ui-builder/designs", blank, origin = "https://evil.example"))
        assertEquals(
          400,
          post(
            "/ui-builder/designs",
            FormBody.Builder()
              .add("designId", "../escape")
              .add("catalog", "m3-catalog")
              .add("template", "blank")
              .build(),
          ),
        )
        assertEquals(
          400,
          post(
            "/ui-builder/designs",
            FormBody.Builder()
              .add("designId", "fine")
              .add("catalog", "m3-catalog")
              .add("template", "wear-widget-small")
              .build(),
          ),
        )
        assertTrue(created.isEmpty(), "no refusal may have created a design: $created")
      }

      test("PUT creates a design at its own URL, and only when it is not there yet") {
        val document =
          """
          {"schema":"compose-ui-builder/v1","id":"put-design","title":"Put","revision":0,
           "catalogPin":{"systemId":"m3-catalog","catalogRevision":"candidate",
           "capabilityDigest":"candidate","nativeRuntimeId":"candidate"},
           "environment":{"widthDp":1280,"heightDp":800,"density":1.0,"theme":"dark","locale":"en-US",
           "fontScale":1.0,"layoutDirection":"ltr"},
           "stateVariables":{},"roots":[],"nodes":{}}
          """
            .trimIndent()
        fun put(id: String, body: String, ifNoneMatch: String? = "*"): Pair<Int, String?> {
          val builder =
            Request.Builder()
              .url(url("/api/ui-builder/v1/designs/$id"))
              .header("X-Test-Actor", "operator")
              .put(body.toRequestBody())
          if (ifNoneMatch != null) builder.header("If-None-Match", ifNoneMatch)
          return client.newCall(builder.build()).execute().use { it.code to it.header("Location") }
        }

        // Without the precondition the request is asking for PUT-as-replace, which this route does
        // not
        // do — and it is told so rather than being quietly treated as a create.
        assertEquals(428, put("put-design", document, ifNoneMatch = null).first)
        assertTrue(created.isEmpty())

        val repoOwned =
          document
            .replace("put-design", "repo-owned")
            .replace(
              "\"stateVariables\":{}",
              "\"home\":{\"kind\":\"repo\",\"path\":\"designs/repo-owned.uid\"},\"stateVariables\":{}",
            )
        assertEquals(409, put("repo-owned", repoOwned).first)
        val foreignServer =
          document
            .replace("put-design", "foreign-owned")
            .replace(
              "\"stateVariables\":{}",
              "\"home\":{\"kind\":\"server\",\"url\":\"https://other.example\",\"designId\":\"foreign-owned\"},\"stateVariables\":{}",
            )
        assertEquals(409, put("foreign-owned", foreignServer).first)
        assertTrue(created.isEmpty(), "refused canonical homes must not be adopted")

        val (code, location) = put("put-design", document)
        assertEquals(201, code)
        assertEquals("/ui-builder/put-design", location)
        assertEquals(listOf("put-design"), created)

        // The second one fails its own precondition rather than replacing the first.
        assertEquals(412, put("put-design", document).first)
        assertEquals(listOf("put-design"), created)

        // A refusal that is not "already exists" is not a failed precondition either.
        assertEquals(400, put("refused-put", document.replace("put-design", "refused-put")).first)
        assertEquals(listOf("put-design"), created)

        // A re-import of the canonical server copy is still a failed conditional create. The body
        // gives the more useful R3 instruction without changing HTTP precondition semantics.
        val canonical =
          document.replace(
            "\"stateVariables\":{}",
            "\"home\":{\"kind\":\"server\",\"url\":\"$PUBLIC_ORIGIN\",\"designId\":\"put-design\"},\"stateVariables\":{}",
          )
        val refused =
          client
            .newCall(
              Request.Builder()
                .url(url("/api/ui-builder/v1/designs/put-design"))
                .header("X-Test-Actor", "operator")
                .header("If-None-Match", "*")
                .put(canonical.toRequestBody())
                .build(),
            )
            .execute()
        refused.use { response ->
          assertEquals(412, response.code)
          assertTrue(response.body.string().contains("apply changes to the original instead"))
        }

        // The URL names the design, so a document that claims to be another one is a bad request.
        assertEquals(400, put("elsewhere", document).first)
      }

      test("GET reads back the document a PUT created, at the same URL") {
        val document =
          """
          {"schema":"compose-ui-builder/v1","id":"read-back","title":"Read back","revision":0,
           "catalogPin":{"systemId":"m3-catalog","catalogRevision":"candidate",
           "capabilityDigest":"candidate","nativeRuntimeId":"candidate"},
           "environment":{"widthDp":1280,"heightDp":800,"density":1.0,"theme":"dark","locale":"en-US",
           "fontScale":1.0,"layoutDirection":"ltr"},
           "stateVariables":{},"roots":[],"nodes":{}}
          """
            .trimIndent()
        fun get(path: String, actor: String? = "operator"): Pair<Int, String> {
          val builder = Request.Builder().url(url(path))
          actor?.let { builder.header("X-Test-Actor", it) }
          return client.newCall(builder.get().build()).execute().use { it.code to it.body.string() }
        }

        client
          .newCall(
            Request.Builder()
              .url(url("/api/ui-builder/v1/designs/read-back"))
              .header("X-Test-Actor", "operator")
              .header("If-None-Match", "*")
              .put(document.toRequestBody())
              .build(),
          )
          .execute()
          .use { assertEquals(201, it.code) }

        val (code, body) = get("/api/ui-builder/v1/designs/read-back")
        assertEquals(200, code, body)
        val read = UI_BUILDER_JSON.decodeFromString(DesignDocumentV1.serializer(), body)
        assertEquals("read-back", read.id)
        assertEquals("Read back", read.title)
        assertEquals(createdDocuments.getValue("read-back"), read)

        assertEquals(200, get("/api/ui-builder/v1/designs/read-back?revision=0").first)
        assertEquals(404, get("/api/ui-builder/v1/designs/read-back?revision=7").first)
        assertEquals(400, get("/api/ui-builder/v1/designs/read-back?revision=-1").first)
        assertEquals(400, get("/api/ui-builder/v1/designs/read-back?revision=latest").first)
        assertEquals(404, get("/api/ui-builder/v1/designs/never-made").first)
        assertEquals(401, get("/api/ui-builder/v1/designs/read-back", actor = null).first)
        assertEquals(403, get("/api/ui-builder/v1/designs/read-back", actor = "forbidden").first)
      }

      test("published library reopen is idempotent across equivalent canonical origins") {
        runBlocking {
          val document =
            UI_BUILDER_JSON.decodeFromString(
              DesignDocumentV1.serializer(),
              """
              {"schema":"compose-ui-builder/v1","id":"published","title":"Published","revision":0,
               "catalogPin":{"systemId":"m3-catalog","catalogRevision":"candidate",
               "capabilityDigest":"candidate","nativeRuntimeId":"candidate"},
               "environment":{"widthDp":1280,"heightDp":800,"density":1.0,"theme":"dark","locale":"en-US",
               "fontScale":1.0,"layoutDirection":"ltr"},"stateVariables":{},"roots":[],"nodes":{}}
              """
                .trimIndent(),
            )
          val creator = ServeUiBuilderCreate(service, PUBLIC_ORIGIN)
          val actor = ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor("library")

          assertIs<ServeUiBuilderCreate.Outcome.Created>(creator.installPublished(actor, document))
          val equivalent =
            document.copy(home = DesignHomeV1.Server("HTTPS://Designs.Example:443/", "published"))
          assertIs<ServeUiBuilderCreate.Outcome.AlreadyExists>(
            creator.installPublished(actor, equivalent),
          )
          assertEquals(1, created.count { it == "published" })
          // Reopening is idempotent whatever home the entry carries.
          assertIs<ServeUiBuilderCreate.Outcome.AlreadyExists>(
            creator.installPublished(
              actor,
              document.copy(home = DesignHomeV1.Repo("designs/p.uid")),
            ),
          )
          // A library entry whose canonical home is its repository opens as a copy pointing back at
          // it,
          // rather than being refused like an ad-hoc import.
          val repoHomed =
            document.copy(
              id = "repo-published",
              home = DesignHomeV1.Repo("designs/repo-published.uid"),
            )
          assertIs<ServeUiBuilderCreate.Outcome.Created>(creator.installPublished(actor, repoHomed))
          assertEquals(
            DesignHomeV1.Repo("designs/repo-published.uid"),
            createdDocuments.getValue("repo-published").home,
          )
          assertEquals(
            DesignHomeV1.Server(PUBLIC_ORIGIN, "published"),
            createdDocuments.getValue("published").home,
          )
          // With no configured public origin nothing is stamped: a bind address is not an identity.
          val unconfigured = ServeUiBuilderCreate(service, serverOrigin = null)
          assertIs<ServeUiBuilderCreate.Outcome.Created>(
            unconfigured.installPublished(actor, document.copy(id = "unhomed")),
          )
          assertEquals(null, createdDocuments.getValue("unhomed").home)
          assertEquals(
            "https://preview.coo.ee/base",
            normalizeServerHomeUrl("HTTPS://Preview.Coo.Ee:443/base/"),
          )
        }
      }
    }
}

private val catalog =
  CatalogCapabilityV1.Builder(
      "compose-catalog-capabilities/v1",
      CatalogBenchmarkV1.Builder(
          "m3",
          "source",
          "m3-catalog",
          "candidate",
          "candidate",
        )
        .build(),
      emptyList(),
    )
    .also {
      it.exportCapabilities =
        ExportCapabilitiesV1.Builder()
          .also {
            it.composeCode = true
            it.svg = false
            it.png = false
          }
          .build()
    }
    .build()

private const val PUBLIC_ORIGIN = "https://designs.example"
