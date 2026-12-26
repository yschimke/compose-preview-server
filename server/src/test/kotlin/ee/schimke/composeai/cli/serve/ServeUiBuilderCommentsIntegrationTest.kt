package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.protocol.AnimationStateV1
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import ee.schimke.composeai.uibuilder.protocol.CreateDesignRequestV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessActionV1
import ee.schimke.composeai.uibuilder.protocol.DesignAccessRoleV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignEnvironmentV1
import ee.schimke.composeai.uibuilder.protocol.DesignNodeV1
import ee.schimke.composeai.uibuilder.protocol.GrantActorAccessMutationV1
import ee.schimke.composeai.uibuilder.protocol.HttpRequestEnvelopeV1
import ee.schimke.composeai.uibuilder.protocol.LayoutDirectionV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.ThemeV1
import ee.schimke.composeai.uibuilder.protocol.UpdateDesignAccessRequestV1
import ee.schimke.composeai.uibuilder.protocol.WindowPostureV1
import ee.schimke.composeai.uibuilder.service.FileUiBuilderStateStorage
import ee.schimke.composeai.uibuilder.service.PersistentUiBuilderService
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * One discussion through three doors: the browser's REST calls, its socket, and an agent's MCP
 * tools (including the waiting one). An integration test because the claim is wiring — routes
 * registered only with a store, the socket subscribing before reading, MCP reaching the same store,
 * access control gating all of it — which fails silently against mocks. Starts the real server
 * wired as `ServeRunner` wires it.
 */
val ServeUiBuilderCommentsIntegrationTest by testSuite {
  testFixture {
    object {
      val stateDirectory: Path = createTempDirectory()

      val client = OkHttpClient()

      var running: ServeUiBuilderCommentsIntegrationRunningServer? = null

      fun tearDown() {
        running?.close()
        client.dispatcher.executorService.shutdown()
      }

      /** Share the design with [actorId] as a viewer, as its owner. */
      fun shareAsViewer(server: ServeUiBuilderCommentsIntegrationRunningServer, actorId: String) {
        val envelope =
          HttpRequestEnvelopeV1(
            requestId = "share-1",
            actorId = "operator",
            request =
              UpdateDesignAccessRequestV1(
                designId = DESIGN_ID,
                baseAccessRevision = 0,
                mutations =
                  listOf(
                    GrantActorAccessMutationV1(
                      actorId,
                      DesignAccessRoleV1.VIEWER,
                      listOf(DesignAccessActionV1.READ, DesignAccessActionV1.EXPORT),
                    ),
                  ),
              ),
          )
        val response =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.server.port}/api/ui-builder/v1/requests")
                .header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN)
                .post(json.encodeToString(envelope).toRequestBody(JSON_MEDIA_TYPE))
                .build(),
            )
            .execute()
        response.use { assertEquals(200, it.code, it.body.string()) }
      }

      fun openCommentSocket(
        server: ServeUiBuilderCommentsIntegrationRunningServer,
        frames: CopyOnWriteArrayList<String>,
        received: List<CountDownLatch>,
      ): WebSocket =
        client.newWebSocket(
          Request.Builder()
            .url(
              "ws://127.0.0.1:${server.server.port}/api/ui-builder/v1/designs/$DESIGN_ID/comments/updates",
            )
            .header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN)
            .build(),
          object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
              frames += text
              received.forEach(CountDownLatch::countDown)
            }
          },
        )

      /** One comment route call, as its status and body. */
      fun comments(
        server: ServeUiBuilderCommentsIntegrationRunningServer,
        method: String,
        path: String,
        body: String?,
        token: String = OPERATOR_TOKEN,
      ): Pair<Int, String> {
        val request =
          Request.Builder()
            .url("http://127.0.0.1:${server.server.port}$path")
            .header(ServeHttpServer.TOKEN_HEADER, token)
            .method(method, body?.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return client.newCall(request).execute().use { it.code to it.body.string() }
      }

      /**
       * The operator and a second collaborator, both with every UI-builder capability. Two are
       * needed to test a design's access control: with one, every design is owned by the caller.
       */
      fun twoCredentials(): ServeUiBuilderAuthorization =
        ServeUiBuilderAuthorization { call, _, presented ->
          when (presented ?: call.request.headers[ServeHttpServer.TOKEN_HEADER]) {
            OPERATOR_TOKEN -> UiBuilderAuthorizationDecision.Authorized("operator")
            REVIEWER_TOKEN -> UiBuilderAuthorizationDecision.Authorized("github:reviewer")
            else -> UiBuilderAuthorizationDecision.Missing
          }
        }

      fun createDesign(server: ServeUiBuilderCommentsIntegrationRunningServer) {
        val envelope =
          HttpRequestEnvelopeV1(
            requestId = "create-1",
            actorId = "operator",
            request = CreateDesignRequestV1(document()),
          )
        val response =
          client
            .newCall(
              Request.Builder()
                .url("http://127.0.0.1:${server.server.port}/api/ui-builder/v1/requests")
                .header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN)
                .post(json.encodeToString(envelope).toRequestBody(JSON_MEDIA_TYPE))
                .build(),
            )
            .execute()
        response.use { assertEquals(200, it.code, it.body.string()) }
      }

      fun start(withComments: Boolean = true): ServeUiBuilderCommentsIntegrationRunningServer {
        val store =
          if (!withComments) null
          else ServeUiBuilderCommentStore(stateDirectory.resolve("comments-$withComments"))
        val registry = ServeSessionRegistry(open = { null })
        val service =
          PersistentUiBuilderService(
            storage = FileUiBuilderStateStorage(stateDirectory),
            catalogs =
              benchmarkCatalogExecutor(
                catalogSystemIds = setOf(CATALOG_SYSTEM_ID),
                exportCapabilities =
                  ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1.Builder()
                    .also {
                      it.composeCode = true
                      it.svg = false
                      it.png = false
                    }
                    .build(),
              ),
            exporter =
              ScreenGeneratorComposeExportExecutor(
                ComponentRecordSource(
                  mapOf(CATALOG_SYSTEM_ID to ScreenGeneratorScreenFixture.componentsFile()),
                )::record,
              ),
          )
        val server =
          ServeHttpServer(
              host = "127.0.0.1",
              requestedPort = 0,
              token = OPERATOR_TOKEN,
              sessions = registry,
              defaultSessionId = "unused",
              catalogMcpEnabled = true,
              machineAuthorization = ServeMachineAuthorization(OPERATOR_TOKEN, null, null),
              uiBuilderService = service,
              uiBuilderAuthorization = twoCredentials(),
              uiBuilderCommentStore = store,
            )
            .also(ServeHttpServer::start)
        return ServeUiBuilderCommentsIntegrationRunningServer(server, registry, store).also {
          running = it
        }
      }

      fun envelope(
        server: ServeUiBuilderCommentsIntegrationRunningServer,
        tool: String,
        arguments: String = "{}",
      ): String {
        val result = call(server, tool, arguments)
        val text = result["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        assertEquals(null, result["isError"], text)
        return text
      }

      fun call(
        server: ServeUiBuilderCommentsIntegrationRunningServer,
        tool: String,
        arguments: String,
      ) =
        post(
            server,
            """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$tool","arguments":$arguments}}""",
          )["result"]!!
          .jsonObject

      fun tools(server: ServeUiBuilderCommentsIntegrationRunningServer): List<String> =
        post(server, """{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")["result"]!!
          .jsonObject["tools"]!!
          .jsonArray
          .map { it.jsonObject["name"]!!.jsonPrimitive.content }

      fun post(server: ServeUiBuilderCommentsIntegrationRunningServer, body: String) =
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
      test("a comment in the browser wakes an agent that is waiting for one") {
        val server = start()
        createDesign(server)

        // The agent parks on the feed at sequence 0. Nothing has been said, so this call is holding
        // rather than returning — which is the whole point of it existing.
        val awaited = CompletableTool()
        val waiter = Thread {
          awaited.complete(
            envelope(
              server,
              ServeUiBuilderMcp.AWAIT_COMMENTS,
              """{"designId":"$DESIGN_ID","afterSequence":0,"waitSeconds":30}""",
            ),
          )
        }
          .also { it.isDaemon = true }
          .also { it.start() }

        // Meanwhile, a designer types into the page.
        val posted =
          comments(
            server,
            "POST",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            """{"body":"This row should be a card.","displayName":"Yuri"}""",
          )
        assertEquals(201, posted.first, posted.second)

        val reply = awaited.await()
        waiter.join(5_000)
        assertTrue(reply.contains("This row should be a card."), reply)
        assertTrue(reply.contains("\"sequence\":1"), reply)
      }

      test("an agent's reply reaches a page that is already open, over the socket") {
        val server = start()
        createDesign(server)
        val opening =
          comments(
            server,
            "POST",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            """{"body":"Why is the padding 24?"}""",
          )
        val threadId = threadIdOf(opening.second)

        val frames = CopyOnWriteArrayList<String>()
        // Wait for the connect frame first: posting before it would test the case the connect frame
        // covers, not an already-open page.
        val connected = CountDownLatch(1)
        val replied = CountDownLatch(2)
        val socket = openCommentSocket(server, frames, listOf(connected, replied))
        try {
          assertTrue(connected.await(10, TimeUnit.SECONDS), "the socket sent no board on connect")
          assertTrue(frames.single().contains("Why is the padding 24?"), frames.toString())
          // The agent answers in the same thread, through MCP, as itself.
          val answered =
            envelope(
              server,
              ServeUiBuilderMcp.POST_COMMENT,
              """{"designId":"$DESIGN_ID","threadId":"$threadId","body":"Because the spec pins it."}""",
            )
          assertTrue(answered.contains("Because the spec pins it."), answered)

          assertTrue(replied.await(10, TimeUnit.SECONDS), frames.toString())
          val last = frames.last()
          assertTrue(last.contains("Because the spec pins it."), last)
          // Attributed to the agent's own grant, and marked as an agent — the panel draws a badge
          // off
          // this, and an agent that could post as a person would make the badge a lie.
          assertTrue(last.contains("\"authorKind\":\"agent\""), last)
        } finally {
          socket.close(1000, null)
        }
      }

      test("a thread resolved over MCP reads as resolved over HTTP") {
        val server = start()
        createDesign(server)
        val opening =
          comments(
            server,
            "POST",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            """{"body":"Spacing is off here.","anchor":{"x":0.5,"y":0.25}}""",
          )
        val threadId = threadIdOf(opening.second)

        envelope(
          server,
          ServeUiBuilderMcp.RESOLVE_COMMENT_THREAD,
          """{"designId":"$DESIGN_ID","threadId":"$threadId","resolved":true}""",
        )

        val read = comments(server, "GET", "/api/ui-builder/v1/designs/$DESIGN_ID/comments", null)
        assertEquals(200, read.first, read.second)
        assertTrue(read.second.contains("\"resolved\":true"), read.second)
        // The pin the panel draws survives the round trip: a resolved thread is still on the frame,
        // greyed rather than gone.
        assertTrue(read.second.contains("\"x\":0.5"), read.second)
      }

      test("the discussion is refused for a design this actor cannot read") {
        val server = start()
        // No design was created, so there is nothing here to discuss. A 404 rather than an empty
        // board
        // is what stops a caller enumerating which design ids exist by watching which posts
        // succeed.
        val read = comments(server, "GET", "/api/ui-builder/v1/designs/not-a-design/comments", null)
        assertEquals(404, read.first, read.second)
      }

      test(
        "a design that exists but was never shared is refused the same way as one that does not",
      ) {
        val server = start()
        createDesign(server)

        // A reviewer with a valid credential but no access to this design must get the same answer
        // as
        // for a nonexistent id, or the replies reveal which private design ids exist. Pinned
        // separately
        // because the two cases were once answered by different code.
        for (path in
          listOf(
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            "/api/ui-builder/v1/designs/no-such-design/comments",
          )) {
          val read = comments(server, "GET", path, null, token = REVIEWER_TOKEN)
          assertEquals(404, read.first, "$path -> ${read.second}")
          val posted =
            comments(server, "POST", path, """{"body":"can I see this?"}""", token = REVIEWER_TOKEN)
          assertEquals(404, posted.first, "$path -> ${posted.second}")
        }
      }

      test("a viewer shared into a design may still comment on it") {
        val server = start()
        createDesign(server)
        shareAsViewer(server, "github:reviewer")

        // The board deliberately stays on READ (the other sidecars need WRITE) so a view-only
        // reviewer
        // can comment; this pins it so tightening the sidecars must exclude it on purpose.
        val posted =
          comments(
            server,
            "POST",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            """{"body":"The play icon looks like a cross"}""",
            token = REVIEWER_TOKEN,
          )
        assertEquals(201, posted.first, posted.second)

        val read =
          comments(
            server,
            "GET",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            null,
            token = REVIEWER_TOKEN,
          )
        assertEquals(200, read.first, read.second)
        assertTrue(read.second.contains("looks like a cross"), read.second)
      }

      test("a viewer may delete their own thread and nobody else's, and the owner may delete any") {
        val server = start()
        createDesign(server)
        shareAsViewer(server, "github:reviewer")
        val base = "/api/ui-builder/v1/designs/$DESIGN_ID/comments"

        val ownersThread =
          threadIdOf(comments(server, "POST", base, """{"body":"Owner's question."}""").second)
        val refused =
          comments(server, "DELETE", "$base/$ownersThread", null, token = REVIEWER_TOKEN)
        assertEquals(403, refused.first, refused.second)
        assertTrue(
          comments(server, "GET", base, null).second.contains("Owner's question."),
          "a refused delete must leave the thread in place",
        )

        val reviewersThread =
          comments(
              server,
              "POST",
              base,
              """{"body":"Reviewer's question."}""",
              token = REVIEWER_TOKEN,
            )
            .second
            .let(::threadIdOfLast)
        val ownDelete =
          comments(server, "DELETE", "$base/$reviewersThread", null, token = REVIEWER_TOKEN)
        assertEquals(200, ownDelete.first, ownDelete.second)

        val reviewersSecond =
          comments(server, "POST", base, """{"body":"Another one."}""", token = REVIEWER_TOKEN)
            .second
            .let(::threadIdOfLast)
        // The owner holds the design's WRITE action, so may tidy anybody's thread away.
        val ownerDelete = comments(server, "DELETE", "$base/$reviewersSecond", null)
        assertEquals(200, ownerDelete.first, ownerDelete.second)
        assertTrue(!ownerDelete.second.contains("Another one."), ownerDelete.second)
      }

      test("a browser post cannot claim to be an agent") {
        val server = start()
        createDesign(server)
        shareAsViewer(server, "github:reviewer")
        val posted =
          comments(
            server,
            "POST",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
            """{"body":"Hello.","displayName":"Review agent","authorKind":"agent"}""",
            token = REVIEWER_TOKEN,
          )
        assertEquals(201, posted.first, posted.second)
        val comment =
          json
            .parseToJsonElement(posted.second)
            .jsonObject["threads"]!!
            .jsonArray
            .single()
            .jsonObject["comments"]!!
            .jsonArray
            .single()
            .jsonObject
        assertEquals("human", comment["authorKind"]!!.jsonPrimitive.content)
        // The label is kept as typed; the identity is carried beside it for a client to show.
        assertEquals("Review agent", comment["displayName"]!!.jsonPrimitive.content)
        assertEquals("github:reviewer", comment["authorId"]!!.jsonPrimitive.content)
      }

      test("an unauthenticated caller is refused before the store is touched") {
        val server = start()
        createDesign(server)
        val response =
          client
            .newCall(
              Request.Builder()
                .url(
                  "http://127.0.0.1:${server.server.port}/api/ui-builder/v1/designs/$DESIGN_ID/comments",
                )
                .build(),
            )
            .execute()
        response.use { assertEquals(401, it.code) }
      }

      test("the watch route says nothing rather than repeating what the caller already has") {
        val server = start()
        createDesign(server)
        comments(
          server,
          "POST",
          "/api/ui-builder/v1/designs/$DESIGN_ID/comments",
          """{"body":"First."}""",
        )
        // Already at sequence 1, so there is no news: 204, which a looping client reads as "ask
        // again"
        // rather than as "the discussion was emptied".
        val timedOut =
          comments(
            server,
            "GET",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments/watch?afterSequence=1&waitSeconds=1",
            null,
          )
        assertEquals(204, timedOut.first, timedOut.second)

        val behind =
          comments(
            server,
            "GET",
            "/api/ui-builder/v1/designs/$DESIGN_ID/comments/watch?afterSequence=0&waitSeconds=1",
            null,
          )
        assertEquals(200, behind.first, behind.second)
        assertTrue(behind.second.contains("First."), behind.second)
      }

      test("a comment the agent has not seen rides along on the reply it is already reading") {
        val server = start()
        createDesign(server)
        // A designer says something while the agent is mid-edit. Nothing tells it to look.
        server.comments!!.post(
          DESIGN_ID,
          "github:yuri",
          CommentPostRequest(
            anchor = StoredCommentAnchor(nodeId = "row"),
            body = "The play icon looks like a cross.",
            displayName = "Yuri",
          ),
        )

        val read = envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"$DESIGN_ID"}""")
        val readObject = Json.parseToJsonElement(read).jsonObject
        assertEquals(
          1,
          readObject[ServeUiBuilderMcp.UNACKNOWLEDGED_COMMENTS_KEY]!!.jsonPrimitive.content.toInt(),
        )
        val notice = readObject["comments"]!!.jsonObject
        assertEquals(1, notice["unacknowledged"]!!.jsonPrimitive.content.toInt())
        // The excerpt is the part that survives an agent skimming: a count is easy to skip past, a
        // quoted sentence naming a node it is holding is not.
        val thread = notice["threads"]!!.jsonArray.single().jsonObject
        assertEquals("The play icon looks like a cross.", thread["excerpt"]!!.jsonPrimitive.content)
        assertEquals("row", thread["nodeId"]!!.jsonPrimitive.content)
        assertEquals("Yuri", thread["author"]!!.jsonPrimitive.content)

        // Acknowledging is not resolving: the block goes, the thread stays open.
        val acknowledged =
          envelope(
            server,
            ServeUiBuilderMcp.ACKNOWLEDGE_COMMENT,
            """{"designId":"$DESIGN_ID","threadId":"${thread["id"]!!.jsonPrimitive.content}"}""",
          )
        assertTrue(acknowledged.contains("\"resolved\":false"), acknowledged)

        val quiet = envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"$DESIGN_ID"}""")
        val quietObject = Json.parseToJsonElement(quiet).jsonObject
        assertEquals(null, quietObject["comments"], quiet)
        assertEquals(
          0,
          quietObject[ServeUiBuilderMcp.UNACKNOWLEDGED_COMMENTS_KEY]!!
            .jsonPrimitive
            .content
            .toInt(),
        )

        // An error is not a snapshot. It must not reveal whether a guessed design has a discussion.
        val missing =
          envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"not-a-design"}""")
        val missingObject = Json.parseToJsonElement(missing).jsonObject
        assertEquals(null, missingObject[ServeUiBuilderMcp.UNACKNOWLEDGED_COMMENTS_KEY], missing)
      }

      test("native lane capability refusal does not expose comments on a private design") {
        val server = start()
        createDesign(server)
        server.comments!!.post(
          DESIGN_ID,
          "github:yuri",
          CommentPostRequest(body = "Private review note."),
        )

        val refused =
          call(
            server,
            ServeUiBuilderMcp.RENDER_NATIVE,
            """{"designId":"$DESIGN_ID","token":"$REVIEWER_TOKEN"}""",
          )
        assertEquals(true, refused["isError"]!!.jsonPrimitive.content.toBoolean())
        assertTrue("Private review note." !in refused.toString(), refused.toString())
        assertTrue(
          ServeUiBuilderMcp.NATIVE_RENDER_UNAVAILABLE !in refused.toString(),
          refused.toString(),
        )
      }

      test("a socket frame over the size cap closes the socket instead of filling the heap") {
        val server = start()
        createDesign(server)
        val closed = CountDownLatch(1)
        val closeCode = java.util.concurrent.atomic.AtomicInteger(-1)
        val socket =
          client.newWebSocket(
            Request.Builder()
              .url(
                "ws://127.0.0.1:${server.server.port}/api/ui-builder/v1/designs/$DESIGN_ID/comments/updates",
              )
              .header(ServeHttpServer.TOKEN_HEADER, OPERATOR_TOKEN)
              .build(),
            object : WebSocketListener() {
              override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                webSocket.send(
                  "x".repeat(ServeHttpServer.MAX_CLIENT_WEBSOCKET_FRAME_BYTES.toInt() + 1),
                )
              }

              override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                closeCode.set(code)
                closed.countDown()
              }

              override fun onFailure(
                webSocket: WebSocket,
                t: Throwable,
                response: okhttp3.Response?,
              ) {
                closed.countDown()
              }
            },
          )
        try {
          assertTrue(
            closed.await(30, java.util.concurrent.TimeUnit.SECONDS),
            "the socket stayed open",
          )
          assertTrue(
            closeCode.get() == -1 || closeCode.get() == 1009,
            "close code ${closeCode.get()}",
          )
        } finally {
          socket.cancel()
        }
      }

      test("a tool that cannot read the design carries none of its discussion") {
        val server = start()
        createDesign(server)
        server.comments!!.post(
          DESIGN_ID,
          "github:yuri",
          CommentPostRequest(body = "Private review note.", displayName = "Yuri"),
        )

        // The reviewer holds every host capability but was never shared this design, so each of
        // these
        // answers with an error. None of those answers may carry the design's threads.
        val unreadable =
          listOf(
            ServeUiBuilderMcp.EXPORT to """{"designId":"$DESIGN_ID","format":"compose"}""",
            ServeUiBuilderMcp.APPLY to """{"designId":"$DESIGN_ID","operations":[]}""",
            ServeUiBuilderMcp.AWAIT_DESIGN to """{"designId":"$DESIGN_ID","waitSeconds":0}""",
          )
        for ((tool, arguments) in unreadable) {
          val result =
            call(server, tool, arguments.dropLast(1) + ""","token":"$REVIEWER_TOKEN"}""").toString()
          assertTrue("Private review note." !in result, "$tool: $result")
          assertTrue("github:yuri" !in result && "\"Yuri\"" !in result, "$tool: $result")
        }

        // The owner still gets the notice on the same tool.
        val owners =
          call(server, ServeUiBuilderMcp.EXPORT, """{"designId":"$DESIGN_ID","format":"compose"}""")
        assertTrue(owners.toString().contains("Private review note."), owners.toString())
      }

      test("a reaction is the lightest acknowledgement, and reaches the page as one") {
        val server = start()
        createDesign(server)
        val posted =
          server.comments!!.post(DESIGN_ID, "github:yuri", CommentPostRequest(body = "Padding?"))
        val commentId =
          (posted as CommentWriteResult.Stored).board.threads.single().comments.single().id

        val reacted =
          envelope(
            server,
            ServeUiBuilderMcp.REACT_TO_COMMENT,
            """{"designId":"$DESIGN_ID","commentId":"$commentId","reaction":"👀"}""",
          )
        assertTrue(reacted.contains("👀"), reacted)

        // Read back over HTTP as the panel does: the chip is there, the thread open, and the agent
        // no
        // longer nagged.
        val read = comments(server, "GET", "/api/ui-builder/v1/designs/$DESIGN_ID/comments", null)
        assertEquals(200, read.first, read.second)
        assertTrue(read.second.contains("👀"), read.second)
        assertTrue(read.second.contains("\"resolved\":false"), read.second)
        val quiet = envelope(server, ServeUiBuilderMcp.GET_DESIGN, """{"designId":"$DESIGN_ID"}""")
        assertEquals(null, Json.parseToJsonElement(quiet).jsonObject["comments"], quiet)
      }

      test("the comment tools are listed only where the host keeps a discussion") {
        val withStore = tools(start())
        assertTrue(
          ServeUiBuilderMcp.COMMENT_TOOL_NAMES.all { it in withStore },
          withStore.toString(),
        )

        running?.close()
        running = null
        val without = tools(start(withComments = false))
        assertTrue(
          ServeUiBuilderMcp.COMMENT_TOOL_NAMES.none { it in without },
          without.toString(),
        )
        // The rest of the door is still open: absence here is about this host's storage, not about
        // the
        // builder.
        assertTrue(ServeUiBuilderMcp.TOOL_NAMES.all { it in without }, without.toString())
      }
    }
}

/** One value handed between threads, with a bounded wait and a legible failure. */
private class CompletableTool {
  private val latch = CountDownLatch(1)
  @Volatile private var value: String? = null

  fun complete(result: String) {
    value = result
    latch.countDown()
  }

  fun await(): String {
    assertTrue(latch.await(30, TimeUnit.SECONDS), "the awaiting agent was never woken")
    return requireNotNull(value)
  }
}

private data class ServeUiBuilderCommentsIntegrationRunningServer(
  val server: ServeHttpServer,
  val registry: ServeSessionRegistry,
  /**
   * The store the routes and MCP tools reach, held so a test can speak as a second actor (the doors
   * both use the operator token, and an agent is never notified of its own comments).
   */
  val comments: ServeUiBuilderCommentStore?,
) : AutoCloseable {
  override fun close() {
    server.stop()
    registry.close()
  }
}

private const val OPERATOR_TOKEN = "ui-builder-comments-operator-token"

private const val REVIEWER_TOKEN = "ui-builder-comments-reviewer-token"

private const val CATALOG_SYSTEM_ID = "m3-catalog"

private const val DESIGN_ID = "discussed-screen"

private val JSON_MEDIA_TYPE = "application/json".toMediaType()

private val json = Json {
  encodeDefaults = true
  explicitNulls = false
}

/** The id of the newest thread on a board. */
private fun threadIdOfLast(board: String): String =
  json
    .parseToJsonElement(board)
    .jsonObject["threads"]!!
    .jsonArray
    .last()
    .jsonObject["id"]!!
    .jsonPrimitive
    .content

private fun threadIdOf(board: String): String =
  Json.parseToJsonElement(board)
    .jsonObject["threads"]!!
    .jsonArray
    .first()
    .jsonObject["id"]!!
    .jsonPrimitive
    .content

private fun document(): DesignDocumentV1 =
  DesignDocumentV1(
    schema = "compose-ui-builder-document/v1-candidate",
    id = DESIGN_ID,
    title = "Discussed screen",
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
            slots = mapOf("children" to listOf("row")),
          ),
        "row" to
          DesignNodeV1(
            id = "row",
            componentId = "m3/text",
            properties = mapOf("text" to StringValueV1("Opening keynote")),
          ),
      ),
  )
