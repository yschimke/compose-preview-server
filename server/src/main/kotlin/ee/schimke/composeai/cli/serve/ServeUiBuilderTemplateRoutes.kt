package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.uibuilder.export.toDesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.CatalogTemplateDocumentsV1
import ee.schimke.composeai.uibuilder.protocol.HttpResponseEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.ListCatalogsRequestV1
import ee.schimke.composeai.uibuilder.service.CurrentM3UiBuilderCatalogExecutor
import ee.schimke.composeai.uibuilder.service.UiBuilderProtocolMapper
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject

/**
 * Starting documents are public catalog data, gated like the catalog list, never private designs.
 *
 * Also `GET /api/ui-builder/v1/catalogs`: the catalog list, answered exactly as a `listCatalogs`
 * request to [UI_BUILDER_REQUEST_PATH] is (same envelope, same white-label narrowing), but
 * revalidatable. The list is megabytes of JSON that changes only when a catalog does, and a `POST`
 * is never cached, so every editor launch downloaded it in full. Both routes answer with a strong
 * `ETag` and `private, no-cache`: the browser keeps its copy and a launch costs a `304`.
 */
internal fun Route.installUiBuilderTemplateRoutes(
  service: UiBuilderServicePort,
  authorization: ServeUiBuilderAuthorization,
  seeds: UiBuilderCatalogSeeds,
  catalogScope: (ApplicationCall) -> Set<String>?,
) {
  get(UI_BUILDER_CATALOGS_PATH) {
    val actor =
      when (val decision = authorization.authorize(call, UiBuilderRouteCapability.READ)) {
        is UiBuilderAuthorizationDecision.Authorized -> decision.actor
        UiBuilderAuthorizationDecision.Missing -> {
          call.response.headers.append(HttpHeaders.WWWAuthenticate, "Bearer")
          call.respondUncached("authentication is required", status = HttpStatusCode.Unauthorized)
          return@get
        }
        UiBuilderAuthorizationDecision.Forbidden -> {
          call.respondUncached("catalog access is forbidden", status = HttpStatusCode.Forbidden)
          return@get
        }
      }
    val view = call.request.queryParameters["view"]
    if (view != null && view != UI_BUILDER_CATALOGS_SUMMARY_VIEW) {
      call.respondUncached(
        "unknown catalog list view `$view`; omit it, or ask for `$UI_BUILDER_CATALOGS_SUMMARY_VIEW`",
        status = HttpStatusCode.BadRequest,
      )
      return@get
    }
    val listed = service.executeMapped(ListCatalogsRequestV1, actor)
    if (listed is UiBuilderServiceResponse.Error) {
      call.respondUncached(
        listed.error.message,
        status = HttpStatusCode.fromValue(listed.httpStatusValue()),
      )
      return@get
    }
    val scoped = listed.withinCatalogs(catalogScope(call))
    val answer =
      if (view == UI_BUILDER_CATALOGS_SUMMARY_VIEW && scoped is UiBuilderServiceResponse.Catalogs) {
        UiBuilderServiceResponse.Catalogs(scoped.catalogs.map { it.catalogSummary() })
      } else {
        scoped
      }
    call.respondRevalidatableJson(
      UI_BUILDER_JSON.encodeToString(
        HttpResponseEnvelopeV1(
          requestId = UI_BUILDER_CATALOGS_REQUEST_ID,
          response = UiBuilderProtocolMapper.toProtocolResponse(answer),
        ),
      ),
    )
  }
  get("/api/ui-builder/v1/catalogs/{system}/templates") {
    val actor =
      when (val decision = authorization.authorize(call, UiBuilderRouteCapability.READ)) {
        is UiBuilderAuthorizationDecision.Authorized -> decision.actor
        UiBuilderAuthorizationDecision.Missing -> {
          call.respondUncached("authentication is required", status = HttpStatusCode.Unauthorized)
          return@get
        }
        UiBuilderAuthorizationDecision.Forbidden -> {
          call.respondUncached("catalog access is forbidden", status = HttpStatusCode.Forbidden)
          return@get
        }
      }
    val system = call.parameters["system"].orEmpty()
    val scope = catalogScope(call)
    if (scope != null && system !in scope) {
      call.respondUncached("catalog not found", status = HttpStatusCode.NotFound)
      return@get
    }
    val listed = service.executeMapped(ListCatalogsRequestV1, actor)
    if (listed is UiBuilderServiceResponse.Error) {
      call.respondUncached(
        listed.error.message,
        status = HttpStatusCode.fromValue(listed.httpStatusValue()),
      )
      return@get
    }
    val benchmark =
      (listed as? UiBuilderServiceResponse.Catalogs)
        ?.catalogs
        ?.singleOrNull { it.benchmark.catalogSystemId == system }
        ?.benchmark
    if (benchmark == null) {
      call.respondUncached("catalog not found", status = HttpStatusCode.NotFound)
      return@get
    }
    val pin =
      CatalogReferenceV1(
        system,
        benchmark.catalogRevision,
        CurrentM3UiBuilderCatalogExecutor.CURRENT_CAPABILITY_DIGEST,
        benchmark.nativeRuntimeId,
      )
    val documents = seeds.publishedDocuments(pin)
    if (documents == null) {
      call.respondUncached(
        "catalog templates are refreshing; retry",
        status = HttpStatusCode.Conflict,
      )
      return@get
    }
    // Clients cache this whole envelope under its exact catalog pin. A refresh between listing and
    // fetching must never silently attach the new templates to the old remembered capability.
    // The ETag covers the pin, so a refreshed publication is never answered with a `304`.
    call.respondRevalidatableJson(
      UI_BUILDER_JSON.encodeToString(
        CatalogTemplateDocumentsV1.Builder(pin)
          .also { response ->
            response.templates = documents.mapValues { (_, document) ->
              document.toDesignDocumentV1()
            }
          }
          .build(),
      ),
    )
  }
}

/** `GET` path of the revalidatable catalog list; see [installUiBuilderTemplateRoutes]. */
internal const val UI_BUILDER_CATALOGS_PATH = "/api/ui-builder/v1/catalogs"

/**
 * `?view=summary` of [UI_BUILDER_CATALOGS_PATH]: each catalog without what only editing reads (see
 * [catalogSummary]). It is what a chooser needs, about a hundredth of the full list's bytes.
 */
internal const val UI_BUILDER_CATALOGS_SUMMARY_VIEW = "summary"

/**
 * The `statusSemantics` entries a summary leaves out: per-component and built-in semantics, which
 * the editor reads only once a catalog is opened, and which with [CatalogCapabilityV1.components]
 * are nearly all of a catalog's bytes.
 */
private val EDITING_ONLY_SEMANTICS = setOf("components", "builtins")

/**
 * [this] as the summary view lists it: the same capability with no components and without
 * [EDITING_ONLY_SEMANTICS]. Identity (benchmark, schema), New design metadata (`newDesign`,
 * `templates`, `platformLabel`, listing) and export capabilities are kept, so a summary still
 * carries its catalog pin and everything a chooser shows. A client opening a design takes the full
 * catalog from the design's snapshot, or the full list.
 */
internal fun CatalogCapabilityV1.catalogSummary(): CatalogCapabilityV1 =
  newBuilder()
    .also {
      it.components = emptyList()
      it.statusSemantics = JsonObject(statusSemantics - EDITING_ONLY_SEMANTICS)
    }
    .build()

/** The fixed request id of [UI_BUILDER_CATALOGS_PATH]'s envelope, so equal lists hash equally. */
internal const val UI_BUILDER_CATALOGS_REQUEST_ID = "list-catalogs"

/**
 * [json] with a strong `ETag`, or a `304` when `If-None-Match` names it. `private`: what a caller
 * may list depends on who they are and which host they asked, so no shared cache may keep it.
 * `no-cache`: always revalidated, so a catalog refresh is seen on the next launch.
 */
private suspend fun ApplicationCall.respondRevalidatableJson(json: String) {
  val etag = ServeHttpServer.contentEtag(json.encodeToByteArray())
  response.headers.apply {
    append(HttpHeaders.ETag, etag)
    append(HttpHeaders.Vary, HttpHeaders.Cookie)
    append(HttpHeaders.Vary, HttpHeaders.Authorization)
  }
  response.headers.append(HttpHeaders.CacheControl, "private, no-cache")
  if (ServeHttpServer.ifNoneMatchHits(request.headers[HttpHeaders.IfNoneMatch], etag)) {
    respond(HttpStatusCode.NotModified)
    return
  }
  respondText(json, ContentType.Application.Json)
}

/** A refusal, never stored: a cached `404` or `409` would outlive the catalog it describes. */
private suspend fun ApplicationCall.respondUncached(text: String, status: HttpStatusCode) {
  response.headers.append(HttpHeaders.CacheControl, "no-store")
  respondText(text, status = status)
}
