package ee.schimke.composeai.cli.serve

import com.sun.net.httpserver.HttpServer
import de.infix.testBalloon.framework.core.testSuite
import java.io.File
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipInputStream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

val WatchFacePushServerClientTest by testSuite {
  test("client round trips readyz validate sideload and push") {
    val receivedPaths = mutableListOf<String>()
    val fakeApk = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x42)
    val server =
      HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/readyz") { ex ->
          val body =
            """{"ready":true,"sdkAvailable":true,"signingConfigured":true,"signerCertificateSha256":"${"a".repeat(64)}","version":"0.15.0"}"""
              .toByteArray(StandardCharsets.UTF_8)
          ex.responseHeaders.set("Content-Type", "application/json")
          ex.sendResponseHeaders(200, body.size.toLong())
          ex.responseBody.use { it.write(body) }
        }
        createContext("/v1/validate") { ex ->
          ZipInputStream(ex.requestBody).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
              receivedPaths += entry.name
              zis.closeEntry()
              entry = zis.nextEntry
            }
          }
          val body =
            """{"schemaVersion":1,"wffVersion":4,"passed":true,"checks":[]}"""
              .toByteArray(StandardCharsets.UTF_8)
          ex.responseHeaders.set("Content-Type", "application/json")
          ex.sendResponseHeaders(200, body.size.toLong())
          ex.responseBody.use { it.write(body) }
        }
        createContext("/v1/pack") { ex ->
          val query = ex.requestURI.rawQuery ?: ""
          ex.requestBody.readAllBytes()
          if (query.contains("faceName=fail")) {
            val body =
              """{"diagnostics":["error[wff]: bad element"]}""".toByteArray(StandardCharsets.UTF_8)
            ex.responseHeaders.set("Content-Type", "application/json")
            ex.sendResponseHeaders(422, body.size.toLong())
            ex.responseBody.use { it.write(body) }
          } else {
            if (query.contains("signWithEnv=true")) {
              ex.responseHeaders.set("X-Validation-Token", "push-tok-99")
            }
            ex.responseHeaders.set("Content-Type", "application/vnd.android.package-archive")
            ex.sendResponseHeaders(200, fakeApk.size.toLong())
            ex.responseBody.use { it.write(fakeApk) }
          }
        }
      }
    server.start()
    try {
      val base = "http://127.0.0.1:${server.address.port}"
      val client = WatchFacePushServerClient(base)

      val ready = assertNotNull(client.readyz())
      assertTrue(ready.ready)
      assertTrue(ready.signingConfigured)
      assertEquals("a".repeat(64), ready.signerCertificateSha256)

      val bundle =
        mapOf(
          "AndroidManifest.xml" to "<manifest/>".encodeToByteArray(),
          "res/raw/watchface.xml" to "<WatchFace/>".encodeToByteArray(),
        )
      val report = client.validate(bundle)
      assertTrue(report.contains("\"passed\":true"))
      assertEquals(listOf("AndroidManifest.xml", "res/raw/watchface.xml"), receivedPaths)

      val tmpDir = Files.createTempDirectory("push-client-test").toFile()
      val sideloadApk = File(tmpDir, "sideload.apk")
      client.packSideload(bundle, "com.example.preview", sideloadApk)
      assertContentEquals(fakeApk, sideloadApk.readBytes())

      val pushApk = File(tmpDir, "push.apk")
      val token = client.packPush(bundle, "ee.schimke.watchface.push", "aurora", 5, pushApk)
      assertEquals("push-tok-99", token)
      assertContentEquals(fakeApk, pushApk.readBytes())

      val failed =
        assertFailsWith<DwfPackagingFailed> {
          client.packPush(bundle, "ee.schimke.watchface.push", "fail", 5, File(tmpDir, "fail.apk"))
        }
      assertEquals(listOf("error[wff]: bad element"), failed.diagnostics)

      // Verify WatchFaceValidatorAvailability.production uses remoteUrl without local SDK/libDir
      val availability =
        WatchFaceValidatorAvailability.production(
          home = tmpDir,
          enabled = { true },
          sdk = { null },
          libDir = { null },
          remoteUrl = { base },
        )()
      assertIs<WatchFaceValidatorAvailability.Ready>(availability)
      tmpDir.deleteRecursively()
    } finally {
      server.stop(0)
    }
  }

  test("cached readyz does not block and refreshes in background") {
    val release = java.util.concurrent.CountDownLatch(1)
    val server =
      HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/readyz") { ex ->
          release.await(5, java.util.concurrent.TimeUnit.SECONDS)
          val body =
            """{"ready":true,"sdkAvailable":true,"signingConfigured":true,"signerCertificateSha256":"${"b".repeat(64)}"}"""
              .toByteArray(StandardCharsets.UTF_8)
          ex.responseHeaders.set("Content-Type", "application/json")
          ex.sendResponseHeaders(200, body.size.toLong())
          ex.responseBody.use { it.write(body) }
        }
      }
    server.start()
    try {
      val client = WatchFacePushServerClient("http://127.0.0.1:${server.address.port}")
      val startNanos = System.nanoTime()
      val initial = client.cachedReadyz()
      val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
      assertEquals(null, initial)
      assertTrue(elapsedMs < 500, "cachedReadyz blocked for ${elapsedMs}ms")

      release.countDown()
      val deadline = System.currentTimeMillis() + 5_000L
      var warm: WatchFacePushServerClient.ReadyStatus? = null
      while (System.currentTimeMillis() < deadline && warm == null) {
        warm = client.cachedReadyz()
        if (warm == null) Thread.sleep(25)
      }
      assertNotNull(warm)
      assertTrue(warm.ready)
      assertEquals("b".repeat(64), warm.signerCertificateSha256)
    } finally {
      release.countDown()
      server.stop(0)
    }
  }

  test("bearer token is sent on V1 calls but not on readyz") {
    val seen = java.util.concurrent.ConcurrentHashMap<String, String>()
    val server =
      HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/readyz") { ex ->
          seen["/readyz"] = ex.requestHeaders.getFirst("Authorization") ?: "<none>"
          val body = """{"ready":true}""".toByteArray(StandardCharsets.UTF_8)
          ex.sendResponseHeaders(200, body.size.toLong())
          ex.responseBody.use { it.write(body) }
        }
        createContext("/v1/validate") { ex ->
          seen["/v1/validate"] = ex.requestHeaders.getFirst("Authorization") ?: "<none>"
          ex.requestBody.readAllBytes()
          val body = """{"passed":true}""".toByteArray(StandardCharsets.UTF_8)
          ex.sendResponseHeaders(200, body.size.toLong())
          ex.responseBody.use { it.write(body) }
        }
      }
    server.start()
    try {
      val base = "http://127.0.0.1:${server.address.port}"
      WatchFacePushServerClient(base, token = "s3cret").run {
        readyz()
        validate(mapOf("res/raw/watchface.xml" to ByteArray(1)))
      }
      assertEquals("<none>", seen["/readyz"])
      assertEquals("Bearer s3cret", seen["/v1/validate"])

      WatchFacePushServerClient(base, token = null).validate(mapOf("a" to ByteArray(1)))
      assertEquals("<none>", seen["/v1/validate"])
    } finally {
      server.stop(0)
    }
  }

  test("configured token reads the environment and ignores blanks") {
    assertEquals(
      "t",
      WatchFacePushServerClient.configuredToken(mapOf("WATCHFACE_PUSH_SERVER_TOKEN" to " t ")),
    )
    assertEquals(
      null,
      WatchFacePushServerClient.configuredToken(mapOf("WATCHFACE_PUSH_SERVER_TOKEN" to "  ")),
    )
    assertEquals(null, WatchFacePushServerClient.configuredToken(emptyMap()))
  }
}
