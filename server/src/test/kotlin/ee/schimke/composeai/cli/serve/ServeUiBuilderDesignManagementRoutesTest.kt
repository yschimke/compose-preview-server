package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.AnimationStateV1
import ee.schimke.composeai.uibuilder.protocol.CatalogBenchmarkV1
import ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessActionV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessControlV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessRoleV1
import ee.schimke.composeai.uibuilder.protocol.DesignActorAccessV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignEnvironmentV1
import ee.schimke.composeai.uibuilder.protocol.DesignListItemV1
import ee.schimke.composeai.uibuilder.protocol.DesignStateV1
import ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1
import ee.schimke.composeai.uibuilder.protocol.GrantActorAccessMutationV1
import ee.schimke.composeai.uibuilder.protocol.LayoutDirectionV1
import ee.schimke.composeai.uibuilder.protocol.RevokeActorAccessMutationV1
import ee.schimke.composeai.uibuilder.protocol.ServiceErrorCodeV1
import ee.schimke.composeai.uibuilder.protocol.ServiceSnapshotV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.WindowPostureV1
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceCall
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceError
import ee.schimke.composeai.uibuilder.service.UiBuilderServicePort
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceRequest
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceResponse
import ee.schimke.composeai.uibuilder.service.UiBuilderServiceUpdate
import ee.schimke.composeai.uibuilder.service.UiBuilderSubscriptionCall
import ee.schimke.composeai.uibuilder.service.UiBuilderTrashedDesign
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Managing designs from the page they are listed on: copy one, delete one, and see both offered.
 *
 * The three routes here are what turned `/ui-builder/designs` from a list into a file manager, and
 * each of them is a mutation reached by a form, so what is asserted is the same in every case: the
 * same-origin guard, the capability, and that a refusal changes nothing. The service is a stub
 * because none of that is the service's behaviour — `DeleteDesign`'s owner-only rule is already
 * `PersistentUiBuilderServiceTest`'s, and what this file pins is that the route asks it.
 */
val ServeUiBuilderDesignManagementRoutesTest by testSuite {
  testFixture {
    object {
      val documents = ConcurrentHashMap<String, DesignDocumentV1>()

      val deleted = CopyOnWriteArrayList<String>()

      val trashed = java.util.concurrent.ConcurrentHashMap<String, DesignDocumentV1>()

      val service =
        object : UiBuilderServicePort {
          override suspend fun execute(call: UiBuilderServiceCall): UiBuilderServiceResponse =
            when (val request = call.request) {
              is UiBuilderServiceRequest.OpenDesign -> {
                val stored = documents[request.designId]
                if (stored == null)
                  UiBuilderServiceResponse.Error(
                    UiBuilderServiceError(
                      ServiceErrorCodeV1.NOT_FOUND,
                      "no design ${request.designId}",
                    ),
                  )
                else
                  UiBuilderServiceResponse.Snapshot(
                    ServiceSnapshotV1(
                      designId = stored.id,
                      state = DesignStateV1(lastSequence = 4, document = stored),
                      catalog = catalog,
                      retainedFromSequence = 0,
                      presence = emptyList(),
                      access = access(stored.id),
                    ),
                  )
              }
              is UiBuilderServiceRequest.ListDesigns ->
                UiBuilderServiceResponse.Designs(
                  documents.values.map(::listItem),
                  null,
                )
              is UiBuilderServiceRequest.ListTrash ->
                UiBuilderServiceResponse.Trash(
                  trashed.values.map {
                    UiBuilderTrashedDesign(it.id, it.title, OWNER, 1_000, OWNER, 86_401_000)
                  },
                )
              is UiBuilderServiceRequest.RestoreDesign ->
                trashed.remove(request.designId)?.let {
                  documents[it.id] = it
                  UiBuilderServiceResponse.DesignRestored(listItem(it))
                }
                  ?: UiBuilderServiceResponse.Error(
                    UiBuilderServiceError(
                      ServiceErrorCodeV1.NOT_FOUND,
                      "no design ${request.designId}",
                    ),
                  )
              is UiBuilderServiceRequest.GetDesignAccess ->
                UiBuilderServiceResponse.DesignAccess(request.designId, access(request.designId))
              is UiBuilderServiceRequest.UpdateDesignAccess -> {
                val current = access(request.designId)
                var grants = current.actorGrants
                for (mutation in request.mutations) {
                  when (mutation) {
                    is GrantActorAccessMutationV1 -> {
                      grants =
                        grants.filterNot { it.actorId == mutation.actorId } +
                          ee.schimke.composeai.uibuilder.protocol.DesignActorGrantV1(
                            actorId = mutation.actorId,
                            role = mutation.role,
                            allowedActions = mutation.allowedActions,
                            grantedByActorId = call.actor.actorId,
                            grantedAtEpochMillis = 1_700_000_200_000,
                          )
                    }
                    is RevokeActorAccessMutationV1 -> {
                      grants = grants.filterNot { it.actorId == mutation.actorId }
                    }
                    else -> Unit
                  }
                }
                val updated =
                  current.copy(accessRevision = current.accessRevision + 1, actorGrants = grants)
                accessControls[request.designId] = updated
                UiBuilderServiceResponse.DesignAccess(request.designId, updated)
              }
              is UiBuilderServiceRequest.ListCatalogs ->
                UiBuilderServiceResponse.Catalogs(listOf(catalog))
              is UiBuilderServiceRequest.CreateDesign -> {
                documents[request.document.id] = request.document
                UiBuilderServiceResponse.Catalogs(emptyList())
              }
              is UiBuilderServiceRequest.DeleteDesign ->
                if (documents[request.designId]?.also { trashed[it.id] = it } == null)
                  UiBuilderServiceResponse.Error(
                    UiBuilderServiceError(
                      ServiceErrorCodeV1.NOT_FOUND,
                      "no design ${request.designId}",
                    ),
                  )
                else {
                  documents.remove(request.designId)
                  deleted += request.designId
                  UiBuilderServiceResponse.DesignDeleted(request.designId, 86_401_000)
                }
              else -> UiBuilderServiceResponse.Catalogs(emptyList())
            }

          override fun subscribe(
            call: UiBuilderSubscriptionCall,
            listener: (UiBuilderServiceUpdate) -> Unit,
          ): Closeable = Closeable {}
        }

      val accessControls = ConcurrentHashMap<String, DesignAccessControlV1>()

      fun access(designId: String): DesignAccessControlV1 {
        require(designId.isNotBlank())
        return accessControls.computeIfAbsent(designId) {
          DesignAccessControlV1(
            accessRevision = 1,
            ownerActorId = OWNER,
            actorGrants = emptyList(),
          )
        }
      }

      val authorization = ServeUiBuilderAuthorization { call, _, _ ->
        when (val actor = call.request.headers["X-Test-Actor"]) {
          null -> UiBuilderAuthorizationDecision.Missing
          "forbidden" -> UiBuilderAuthorizationDecision.Forbidden
          else -> UiBuilderAuthorizationDecision.Authorized(actor)
        }
      }

      val builderDir =
        Files.createTempDirectory("serve-ui-builder-manage").toFile().also { dir ->
          dir.deleteOnExit()
          File(dir, "index.html").writeText("<!doctype html><title>Compose UI builder</title>")
          File(dir, "jetcaster-discover-operations-v1.json")
            .writeText(
              File("../docs/design/fixtures/ui-builder/jetcaster-discover-operations-v1.json")
                .takeIf { it.isFile }
                ?.readText()
                ?: File("docs/design/fixtures/ui-builder/jetcaster-discover-operations-v1.json")
                  .readText(),
            )
        }

      val registry = ServeSessionRegistry(open = { null })

      val server =
        ServeHttpServer(
            host = "127.0.0.1",
            requestedPort = 0,
            token = "operator-token",
            sessions = registry,
            defaultSessionId = "unused",
            uiBuilderDir = builderDir,
            uiBuilderCatalogs = setOf("m3-catalog"),
            uiBuilderService = service,
            uiBuilderFolderStore =
              ServeUiBuilderFolderStore(Files.createTempDirectory("manage-folders")),
            uiBuilderAuthorization = authorization,
          )
          .also(ServeHttpServer::start)

      val client = OkHttpClient.Builder().followRedirects(false).build()

      init {
        documents["morning-player"] = document("morning-player", "Morning player")
      }

      fun tearDown() {
        server.stop()
        registry.close()
      }

      fun url(path: String) = "http://127.0.0.1:${server.port}$path"

      fun post(
        path: String,
        form: FormBody,
        actor: String? = OWNER,
        origin: String? = "same",
      ): Pair<Int, String?> {
        val builder = Request.Builder().url(url(path)).post(form)
        if (actor != null) builder.header("X-Test-Actor", actor)
        if (origin == "same") builder.header("Origin", "http://127.0.0.1:${server.port}")
        else if (origin != null) builder.header("Origin", origin)
        return client.newCall(builder.build()).execute().use { it.code to it.header("Location") }
      }

      fun designsPage(actor: String? = OWNER): String {
        val builder = Request.Builder().url(url("/ui-builder/designs"))
        if (actor != null) builder.header("X-Test-Actor", actor)
        return client.newCall(builder.build()).execute().use { it.body.string() }
      }
    }
  }
    .closeWith { tearDown() }
    .asContextForEach {
      test("copying an existing design creates a new one and redirects to it") {
        val (code, location) =
          post(
            "/ui-builder/designs/copy",
            FormBody.Builder()
              .add("sourceDesignId", "morning-player")
              .add("designId", "evening-player")
              .build(),
          )
        assertEquals(303, code)
        assertEquals("/ui-builder/evening-player", location)

        val copy = documents.getValue("evening-player")
        assertEquals(0, copy.revision, "a copy starts its own history")
        assertEquals("Morning player copy", copy.title)
        assertEquals("m3-catalog", copy.catalogPin.systemId)
        // The source is read, never written: its revision and title are exactly what they were.
        assertEquals(4, documents.getValue("morning-player").revision)
        assertEquals("Morning player", documents.getValue("morning-player").title)
      }

      test("a copy is refused when it cannot be honoured, and creates nothing") {
        val before = documents.keys.toSet()
        assertEquals(
          404,
          post(
              "/ui-builder/designs/copy",
              FormBody.Builder()
                .add("sourceDesignId", "never-existed")
                .add("designId", "wanted")
                .build(),
            )
            .first,
        )
        assertEquals(
          400,
          post(
              "/ui-builder/designs/copy",
              FormBody.Builder()
                .add("sourceDesignId", "morning-player")
                .add("designId", "morning-player")
                .build(),
            )
            .first,
          "a copy needs an id of its own",
        )
        assertEquals(
          400,
          post(
              "/ui-builder/designs/copy",
              FormBody.Builder()
                .add("sourceDesignId", "morning-player")
                .add("designId", "../escape")
                .build(),
            )
            .first,
        )
        val wanted =
          FormBody.Builder()
            .add("sourceDesignId", "morning-player")
            .add("designId", "wanted")
            .build()
        assertEquals(401, post("/ui-builder/designs/copy", wanted, actor = null).first)
        assertEquals(403, post("/ui-builder/designs/copy", wanted, actor = "forbidden").first)
        assertEquals(
          403,
          post("/ui-builder/designs/copy", wanted, origin = "https://evil.example").first,
        )
        assertEquals(before, documents.keys.toSet(), "no refusal may have created a design")
      }

      test("deleting is confirmed, same-origin, and answers with the index") {
        val confirmed = FormBody.Builder().add("confirm", "delete").build()

        // The confirmation is part of the request, so a form posted without it removes nothing.
        assertEquals(
          400,
          post("/ui-builder/morning-player/delete", FormBody.Builder().build()).first,
        )
        assertEquals(
          403,
          post("/ui-builder/morning-player/delete", confirmed, origin = "https://evil.example")
            .first,
        )
        assertEquals(401, post("/ui-builder/morning-player/delete", confirmed, actor = null).first)
        assertTrue(deleted.isEmpty(), "no refusal may have deleted a design: $deleted")

        val (code, location) = post("/ui-builder/morning-player/delete", confirmed)
        assertEquals(303, code)
        assertEquals("/ui-builder/designs", location)
        assertEquals(listOf("morning-player"), deleted)

        // The service's own refusal is the answer the second attempt gets.
        assertEquals(404, post("/ui-builder/morning-player/delete", confirmed).first)
      }

      test("a deleted design waits in the page's trash and its restore brings it back") {
        val confirmed = FormBody.Builder().add("confirm", "delete").build()
        assertEquals(303, post("/ui-builder/morning-player/delete", confirmed).first)
        var page = designsPage()
        assertTrue(page.contains("Trash (1)"), page)
        assertTrue(page.contains("/ui-builder/morning-player/restore"), page)

        val restore = FormBody.Builder().add("confirm", "restore").build()
        assertEquals(
          400,
          post("/ui-builder/morning-player/restore", FormBody.Builder().build()).first,
        )
        assertEquals(
          403,
          post("/ui-builder/morning-player/restore", restore, origin = "https://evil.example")
            .first,
        )
        val (code, location) = post("/ui-builder/morning-player/restore", restore)
        assertEquals(303, code)
        assertTrue(location.orEmpty().contains("morning-player"), location)
        page = designsPage()
        assertFalse(page.contains("Trash ("), "an empty trash is not shown")
        // Restoring twice is the service's own "not found".
        assertEquals(404, post("/ui-builder/morning-player/restore", restore).first)
      }

      test(
        "a folder move from the home API is visible in the designs page and survives a form move",
      ) {
        val moved =
          Request.Builder()
            .url(url("/api/ui-builder/v1/home-folders/morning-player"))
            .header("X-Test-Actor", OWNER)
            .put("""{"folder":"Music"}""".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(moved).execute().use { assertEquals(200, it.code) }
        var page = designsPage()
        assertTrue("""<section class="cp-design-folder" aria-label="Music" """ in page, page)
        assertTrue("""value="Music""" in page, page)
        assertEquals(
          303,
          post(
              "/ui-builder/morning-player/folder",
              FormBody.Builder().add("folder", "Watch").build(),
            )
            .first,
        )
        page = designsPage()
        assertTrue("""<section class="cp-design-folder" aria-label="Watch" """ in page, page)
        assertFalse("""aria-label="Music""" in page, page)
        assertEquals(
          303,
          post("/ui-builder/morning-player/folder", FormBody.Builder().add("folder", "").build())
            .first,
        )
        assertFalse("""<section class="cp-design-folder"""" in designsPage())
      }

      test("the designs page offers a preview, a duplicate and a delete for a design you own") {
        val page = designsPage()
        assertTrue(
          page.contains("/api/ui-builder/v1/designs/morning-player/export.svg"),
          "the card leads with the design's own render",
        )
        assertTrue(page.contains("/ui-builder/morning-player/delete"), "an owner may delete")
        assertTrue(page.contains("/ui-builder/designs/copy"), "and may start from it")
        assertTrue(page.contains("Start from an existing design"))
        assertTrue(page.contains("Start a new design"))
        // The starting points come from the seed, so the form cannot offer one the route would
        // refuse.
        assertTrue(page.contains("""<option value="m3-catalog|blank">"""))
        assertFalse(page.contains("wear-widget-small"), "a catalog this host does not author")
      }

      test("the New design form accepts one control carrying catalog and template") {
        val (code, location) =
          post(
            "/ui-builder/designs",
            FormBody.Builder().add("start", "m3-catalog|blank").add("designId", "from-one").build(),
          )
        assertEquals(303, code)
        assertEquals("/ui-builder/from-one", location)
        assertTrue(documents.containsKey("from-one"))
      }

      test("bulk folder move organizes multiple designs at once and rejects cross-origin") {
        documents["evening-player"] = document("evening-player", "Evening player")
        documents["night-player"] = document("night-player", "Night player")

        val (crossCode, _) =
          post(
            "/ui-builder/designs/bulk-folder",
            FormBody.Builder().add("designId", "morning-player").add("folder", "Media").build(),
            origin = "https://evil.example",
          )
        assertEquals(403, crossCode)

        val (moveCode, moveLocation) =
          post(
            "/ui-builder/designs/bulk-folder",
            FormBody.Builder()
              .add("designId", "morning-player")
              .add("designId", "evening-player")
              .add("folder", "Media")
              .build(),
          )
        assertEquals(303, moveCode)
        assertTrue(moveLocation?.startsWith("/ui-builder/designs?") == true, moveLocation)

        val page = designsPage()
        val mediaSection =
          page
            .substringAfter("""<section class="cp-design-folder" aria-label="Media" """)
            .substringBefore("</section>")
        assertTrue("morning-player" in mediaSection, mediaSection)
        assertTrue("evening-player" in mediaSection, mediaSection)
        assertFalse("night-player" in mediaSection, mediaSection)

        val (unfileCode, _) =
          post(
            "/ui-builder/designs/bulk-folder",
            FormBody.Builder()
              .add("designId", "morning-player")
              .add("designId", "evening-player")
              .add("folder", "")
              .build(),
          )
        assertEquals(303, unfileCode)
        assertFalse("""<section class="cp-design-folder"""" in designsPage())
      }

      test(
        "folder permissions apply to all owned designs in the folder and to designs moved in later",
      ) {
        documents["evening-player"] = document("evening-player", "Evening player")
        documents["later-player"] = document("later-player", "Later player")

        assertEquals(
          303,
          post(
              "/ui-builder/designs/bulk-folder",
              FormBody.Builder()
                .add("designId", "morning-player")
                .add("designId", "evening-player")
                .add("folder", "Media")
                .build(),
            )
            .first,
        )

        val (grantCode, _) =
          post(
            "/ui-builder/designs/folder-access",
            FormBody.Builder()
              .add("folder", "Media")
              .add("actorId", "github:alice")
              .add("role", "editor")
              .add("action", "share")
              .build(),
          )
        assertEquals(303, grantCode)
        assertEquals(
          listOf("github:alice" to DesignAccessRoleV1.EDITOR),
          access("morning-player").actorGrants.map { it.actorId to it.role },
        )
        assertEquals(
          listOf("github:alice" to DesignAccessRoleV1.EDITOR),
          access("evening-player").actorGrants.map { it.actorId to it.role },
        )
        assertEquals(emptyList(), access("later-player").actorGrants)

        val (publicCode, _) =
          post(
            "/ui-builder/designs/folder-access",
            FormBody.Builder().add("folder", "Media").add("visibility", "public").build(),
          )
        assertEquals(303, publicCode)
        assertTrue(ServeUiBuilderVisibility.isPublic(access("morning-player")))
        assertTrue(ServeUiBuilderVisibility.isPublic(access("evening-player")))
        assertFalse(ServeUiBuilderVisibility.isPublic(access("later-player")))

        // Moving a design into Media later inherits both the collaborator grant and public
        // visibility.
        assertEquals(
          303,
          post("/ui-builder/later-player/folder", FormBody.Builder().add("folder", "Media").build())
            .first,
        )
        assertTrue(ServeUiBuilderVisibility.isPublic(access("later-player")))
        assertTrue(
          access("later-player").actorGrants.any {
            it.actorId == "github:alice" && it.role == DesignAccessRoleV1.EDITOR
          },
        )

        // Revoking at the folder level removes the collaborator from every design in the folder.
        val (revokeCode, _) =
          post(
            "/ui-builder/designs/folder-access",
            FormBody.Builder()
              .add("folder", "Media")
              .add("actorId", "github:alice")
              .add("action", "revoke")
              .build(),
          )
        assertEquals(303, revokeCode)
        assertFalse(access("morning-player").actorGrants.any { it.actorId == "github:alice" })
        assertFalse(access("evening-player").actorGrants.any { it.actorId == "github:alice" })
        assertFalse(access("later-player").actorGrants.any { it.actorId == "github:alice" })
      }

      test("folder rename and disband move designs and carry over or clear folder permissions") {
        documents["evening-player"] = document("evening-player", "Evening player")
        post(
          "/ui-builder/designs/bulk-folder",
          FormBody.Builder()
            .add("designId", "morning-player")
            .add("designId", "evening-player")
            .add("folder", "Media")
            .build(),
        )
        post(
          "/ui-builder/designs/folder-access",
          FormBody.Builder()
            .add("folder", "Media")
            .add("actorId", "github:alice")
            .add("role", "viewer")
            .add("action", "share")
            .build(),
        )

        val (renameCode, renameLoc) =
          post(
            "/ui-builder/designs/folder-rename",
            FormBody.Builder()
              .add("folder", "Media")
              .add("newFolder", "Audio")
              .add("returnFolder", "Media")
              .add("action", "rename")
              .build(),
          )
        assertEquals(303, renameCode)
        assertTrue(renameLoc?.contains("folder=Audio") == true, renameLoc)
        val page = designsPage()
        assertTrue("""<section class="cp-design-folder" aria-label="Audio" """ in page, page)
        assertFalse("""aria-label="Media""" in page, page)

        // Creating a new design directly inside Audio files it there and inherits alice's grant.
        val (createCode, _) =
          post(
            "/ui-builder/designs",
            FormBody.Builder()
              .add("start", "m3-catalog|blank")
              .add("designId", "audio-new")
              .add("folder", "Audio")
              .build(),
          )
        assertEquals(303, createCode)
        assertTrue(
          access("audio-new").actorGrants.any {
            it.actorId == "github:alice" && it.role == DesignAccessRoleV1.VIEWER
          },
        )

        // Disbanding Audio moves all designs back to No folder without deleting them.
        val (disbandCode, _) =
          post(
            "/ui-builder/designs/folder-rename",
            FormBody.Builder().add("folder", "Audio").add("action", "disband").build(),
          )
        assertEquals(303, disbandCode)
        assertFalse("""<section class="cp-design-folder"""" in designsPage())
        assertTrue(documents.containsKey("morning-player"))
        assertTrue(documents.containsKey("audio-new"))
      }

      test("bulk access, folder sync, and bulk delete act on selected designs") {
        documents["evening-player"] = document("evening-player", "Evening player")

        val (shareCode, _) =
          post(
            "/ui-builder/designs/bulk-access",
            FormBody.Builder()
              .add("designId", "morning-player")
              .add("designId", "evening-player")
              .add("actorId", "github:bob")
              .add("role", "editor")
              .add("action", "share")
              .build(),
          )
        assertEquals(303, shareCode)
        assertTrue(
          access("morning-player").actorGrants.any {
            it.actorId == "github:bob" && it.role == DesignAccessRoleV1.EDITOR
          },
        )
        assertTrue(
          access("evening-player").actorGrants.any {
            it.actorId == "github:bob" && it.role == DesignAccessRoleV1.EDITOR
          },
        )

        // Put both in Media, set folder permission for alice, manually drift morning-player, then
        // sync.
        post(
          "/ui-builder/designs/bulk-folder",
          FormBody.Builder()
            .add("designId", "morning-player")
            .add("designId", "evening-player")
            .add("folder", "Media")
            .build(),
        )
        post(
          "/ui-builder/designs/folder-access",
          FormBody.Builder()
            .add("folder", "Media")
            .add("actorId", "github:alice")
            .add("role", "viewer")
            .add("action", "share")
            .build(),
        )
        accessControls["morning-player"] = access("morning-player").copy(actorGrants = emptyList())
        assertFalse(access("morning-player").actorGrants.any { it.actorId == "github:alice" })
        val (syncCode, _) =
          post(
            "/ui-builder/designs/folder-access",
            FormBody.Builder().add("folder", "Media").add("action", "sync").build(),
          )
        assertEquals(303, syncCode)
        assertTrue(access("morning-player").actorGrants.any { it.actorId == "github:alice" })

        val (deleteCode, _) =
          post(
            "/ui-builder/designs/bulk-delete",
            FormBody.Builder()
              .add("designId", "morning-player")
              .add("designId", "evening-player")
              .add("confirm", "delete")
              .build(),
          )
        assertEquals(303, deleteCode)
        assertFalse(documents.containsKey("morning-player"))
        assertFalse(documents.containsKey("evening-player"))
        assertTrue(trashed.containsKey("morning-player"))
        assertTrue(trashed.containsKey("evening-player"))
      }
    }
}

private const val OWNER = "operator"

private val catalog =
  CatalogCapabilityV1.Builder(
      "compose-catalog-capabilities/v1",
      CatalogBenchmarkV1.Builder("m3", "source", "m3-catalog", "candidate", "candidate").build(),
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

private fun document(id: String, title: String) =
  DesignDocumentV1(
    schema = "compose-ui-builder-document/v1-candidate",
    id = id,
    title = title,
    revision = 4,
    catalogPin = CatalogReferenceV1("m3-catalog", "candidate", "candidate", "candidate"),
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
    roots = emptyList(),
    nodes = emptyMap(),
    createdAtEpochMillis = 1_700_000_000_000,
    updatedAtEpochMillis = 1_700_000_100_000,
  )

private fun listItem(document: DesignDocumentV1): DesignListItemV1 =
  DesignListItemV1(
    designId = document.id,
    title = document.title,
    revision = document.revision,
    accessRevision = 1,
    catalogPin = document.catalogPin,
    createdAtEpochMillis = document.createdAtEpochMillis,
    updatedAtEpochMillis = document.updatedAtEpochMillis,
    ownerActorId = OWNER,
    requesterAccess =
      DesignActorAccessV1(
        actorId = OWNER,
        role = DesignAccessRoleV1.OWNER,
        allowedActions = DesignAccessActionV1.entries.toList(),
      ),
  )
