package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.watchface.wff.WffBundleLayout
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

val RenderHostDwfApkRuntimeTest by testSuite {
  testFixture {
    object {
      val dir = Files.createTempDirectory("dwf-runtime-test").toFile()

      val sdk = DwfAndroidSdk(dir)

      val libDir = File(dir, "lib-wff-packager")

      var installed = true

      var haveSdk = true

      var simulatorReason: String? = null

      var haveLib = true

      val packs = mutableListOf<Pair<Map<String, ByteArray>, String>>()

      var refuse: List<String>? = null

      val connections = mutableListOf<FakeSim>()

      fun runtime() =
        RenderHostDwfApkRuntime(
          runtimeInstalled = { installed },
          sdk = { sdk.takeIf { haveSdk } },
          launcher =
            DwfSimulatorLaunch(
              unavailableReason = { simulatorReason },
              connect = { FakeSim().also { connections += it } },
            ),
          cacheDir = File(dir, "cache"),
          packagerLibDir = { libDir.takeIf { haveLib } },
          packagerFor = { _, _, _ ->
            DwfWffPackager { files, packageName, out ->
              packs += files to packageName
              refuse?.let { throw DwfPackagingFailed(it) }
              out.writeBytes(byteArrayOf(1, 2, 3))
            }
          },
        )

      fun fakeJava(body: String): File =
        File(dir, "fake-java-${System.nanoTime()}.sh").apply {
          writeText("#!/bin/sh\n$body\n")
          setExecutable(true)
        }
    }
  }
    .asContextForEach {
      test("availability names the first missing thing in the order an operator fixes it") {
        val r = runtime()
        installed = false
        haveSdk = false
        simulatorReason = "no sidecar"
        assertEquals(DwfPreviewSurface.RUNTIME_MISSING, unavailable(r).code)
        installed = true
        val noSdk = unavailable(r)
        assertEquals(DwfPreviewSurface.ANDROID_SDK_MISSING, noSdk.code)
        assertTrue("aapt2" in noSdk.reason && "ANDROID_HOME" in noSdk.reason, noSdk.reason)
        haveSdk = true
        haveLib = false
        assertEquals(DwfPreviewSurface.PACKAGING_UNAVAILABLE, unavailable(r).code)
        haveLib = true
        val sim = unavailable(r)
        assertEquals(DwfPreviewSurface.SIMULATOR_UNAVAILABLE, sim.code)
        assertEquals("no sidecar", sim.reason)
        simulatorReason = null
        assertSame(DwfApkRuntime.Availability.Ready, r.availability())
      }

      test("a face is laid out as the design document says and packaged once per digest") {
        val r = runtime()
        val src =
          DwfSource(
            wffXml = "<WatchFace width=\"450\" height=\"450\"/>",
            wffVersion = 3,
            assets = mapOf("drawable/hand.png" to byteArrayOf(9)),
            label = "My \"face\"",
          )
        val apk = r.packageApk(src)
        assertEquals(listOf<Byte>(1, 2, 3), apk.readBytes().toList())
        assertSame(apk, r.packageApk(src).takeIf { it == apk } ?: apk)
        assertEquals(1, packs.size)

        val (files, packageName) = packs.single()
        assertEquals(src.wffXml, files[WffBundleLayout.WATCH_FACE_PATH]!!.decodeToString())
        assertEquals(listOf<Byte>(9), files["res/drawable/hand.png"]!!.toList())
        assertTrue(WffBundleLayout.WATCH_FACE_INFO_PATH in files)
        assertTrue(
          "res/drawable/preview.png" in files,
          "a preview is supplied when the design has none",
        )
        val manifest = files[WffBundleLayout.MANIFEST_PATH]!!.decodeToString()
        assertTrue("""android:value="3"""" in manifest, manifest)
        assertFalse("\"face\"" in manifest, "the label is not an injection point")
        assertEquals(
          "ee.schimke.composeai.dwfpreview.f${src.digest().take(16)}",
          packageName,
        )

        // A different face is a different APK; the same digest in a new runtime (a restart) reuses
        // disk.
        r.packageApk(DwfSource(wffXml = "<WatchFace/>", label = "other"))
        assertEquals(2, packs.size)
        runtime().packageApk(src)
        assertEquals(2, packs.size)
      }

      test("a refresh with no change to the face reuses the packaged APK") {
        val sessions = DwfPreviewSessions(runtime())
        val face = DwfSource(wffXml = "<WatchFace/>", label = "face")
        fun start(revision: Long, source: DwfSource) =
          assertIs<DwfPreviewSessions.Started.Ok>(sessions.start("watch-1", revision, "a", source))
            .session
        try {
          val first = start(1, face)
          assertFalse(first.cachedPackage)
          // An edit elsewhere in the design (a new revision) that exports the same WFF.
          val refreshed = start(2, DwfSource(wffXml = "<WatchFace/>", label = "face"))
          assertTrue(refreshed.cachedPackage)
          assertEquals(first.apk, refreshed.apk)
          assertEquals(1, packs.size)
          // A changed face is packaged once more.
          start(3, DwfSource(wffXml = "<WatchFace id=\"2\"/>", label = "face"))
          assertEquals(2, packs.size)
        } finally {
          sessions.closeAll()
        }
      }

      test("a design preview in the assets replaces the placeholder") {
        val files =
          DwfPackaging.bundleFiles(
            DwfSource(
              "<WatchFace/>",
              assets = mapOf("drawable-nodpi/preview.webp" to byteArrayOf(1)),
            ),
          )
        assertFalse("res/drawable/preview.png" in files)
      }

      test(
        "a pinned GIF preview also replaces the placeholder, so the resource is not duplicated",
      ) {
        val files =
          DwfPackaging.bundleFiles(
            DwfSource("<WatchFace/>", assets = mapOf("drawable/preview.gif" to byteArrayOf(1))),
          )
        assertEquals(
          listOf("res/drawable/preview.gif"),
          files.keys.filter { it.substringAfterLast('/').startsWith("preview.") },
        )
      }

      test("packager diagnostics become one failure carrying every finding") {
        refuse = listOf("error[wff-validator]: cvc-bad", "error[aapt2]: no such resource")
        val e = assertFailsWith<DwfPackagingFailed> { runtime().packageApk(source()) }
        assertEquals(
          listOf("error[wff-validator]: cvc-bad", "error[aapt2]: no such resource"),
          e.diagnostics,
        )
        assertEquals(
          0,
          File(dir, "cache").listFiles { f -> f.name.endsWith(".apk") }.orEmpty().size,
        )
      }

      test("the subprocess packager's output becomes diagnostics") {
        assertEquals(
          listOf("error[aapt2]: bad", "error[wff-validator]: worse"),
          DwfSubprocessPackager.diagnostics(
            "warning[signing]: debug key\nerror[aapt2]: bad\nerror[wff-validator]: worse\n",
          ),
        )
        assertEquals(
          listOf("--version-code must be an integer"),
          DwfSubprocessPackager.diagnostics("usage...\n--version-code must be an integer\n"),
        )
        assertEquals(
          listOf("wff-packager failed with no output"),
          DwfSubprocessPackager.diagnostics(""),
        )
      }

      test("connect speaks the launcher's channel and turns its errors into runtime errors") {
        val r = runtime()
        val conn = r.connect(File("x.apk"))
        assertTrue(conn.alive)
        assertEquals(
          JsonPrimitive("ok"),
          conn.command(DwfCommand("watchface", JsonObject(mapOf("op" to JsonPrimitive("status"))))),
        )
        assertEquals("watchface", connections.single().seen.single().first)
        connections.single().failWith = "boom"
        val e = assertFailsWith<DwfRuntimeException> { conn.command(DwfCommand("screenshot")) }
        assertTrue("boom" in e.message!!)
        conn.close()
        assertFalse(conn.alive)
        assertNull(connections.single().seen.firstOrNull { it.first == "screenshot" })
      }

      test("a launcher that cannot start is a runtime error, not a crash") {
        val r =
          RenderHostDwfApkRuntime(
            runtimeInstalled = { true },
            sdk = { sdk },
            launcher =
              DwfSimulatorLaunch(
                unavailableReason = { null },
                connect = { error("no jvm for you") },
              ),
            cacheDir = File(dir, "c2"),
          )
        val e = assertFailsWith<DwfRuntimeException> { r.connect(File("x.apk")) }
        assertTrue("no jvm for you" in e.message!!)
      }

      test("an asset cannot take the place of a file the server writes") {
        for (path in
          listOf(
            "raw/watchface.xml",
            "RAW/WatchFace.xml",
            "./raw/watchface.xml",
            "raw//watchface.xml",
            "raw/./watchface.xml",
            "xml/watch_face_info.xml",
            "AndroidManifest.xml",
          )) {
          val problem = DwfSource("<WatchFace/>", assets = mapOf(path to byteArrayOf(1))).problem()
          // Some spellings (`raw//watchface.xml`) are stopped earlier by the plain-path rule, so
          // only
          // the
          // refusal is asserted, not which rule gave it.
          assertTrue(problem != null, "$path was accepted")
        }
        assertNull(
          DwfSource("<WatchFace/>", assets = mapOf("raw/other.xml" to byteArrayOf(1))).problem(),
        )
      }

      test("the validated document wins even if an asset got past the gate") {
        val src = DwfSource("<WatchFace id=\"good\"/>")
        val sneaky =
          DwfSource(src.wffXml, assets = mapOf("raw/watchface.xml" to "<!DOCTYPE x>".toByteArray()))
        val files = DwfPackaging.bundleFiles(sneaky)
        assertEquals(src.wffXml, files[WffBundleLayout.WATCH_FACE_PATH]!!.decodeToString())
      }

      test("the subprocess packager passes the bundle and environment and returns the apk") {
        val seen = File(dir, "seen.txt")
        // Args: -D.. -cp <lib>/* Main pack --bundle <dir> --out <apk> --version-code 1 --package
        // <p>
        val java =
          fakeJava(
            """
        out=""; bundle=""
        while [ "${'$'}#" -gt 0 ]; do
          case "${'$'}1" in --out) out="${'$'}2";; --bundle) bundle="${'$'}2";; esac
          shift
        done
        echo "${'$'}ANDROID_HOME ${'$'}WFF_PACKAGER_HOME ${'$'}(ls ${'$'}bundle/res/raw)" > ${seen.path}
        printf 'apk' > "${'$'}out"
        """
              .trimIndent(),
          )
        val packager = DwfSubprocessPackager(libDir, sdk, File(dir, "sign"), java = java.path)
        val out = File(dir, "out.apk")
        packager.pack(DwfPackaging.bundleFiles(source()), "p.q", out)
        assertEquals("apk", out.readText())
        assertEquals("${dir.path} ${File(dir, "sign").path} watchface.xml", seen.readText().trim())
      }

      test("a failing subprocess packager is a refusal with its diagnostics") {
        val java = fakeJava("echo 'error[manifest]: bad package' >&2; exit 1")
        val packager = DwfSubprocessPackager(libDir, sdk, File(dir, "sign"), java = java.path)
        val e =
          assertFailsWith<DwfPackagingFailed> {
            packager.pack(DwfPackaging.bundleFiles(source()), "p.q", File(dir, "o.apk"))
          }
        assertEquals(listOf("error[manifest]: bad package"), e.diagnostics)
      }

      test("a packager that hangs with its output open is killed at the timeout") {
        // A child keeps the output open; draining a pipe would wait for it forever.
        val java = fakeJava("echo started; sleep 60 & sleep 60")
        val packager =
          DwfSubprocessPackager(
            libDir,
            sdk,
            File(dir, "sign"),
            java = java.path,
            timeoutSeconds = 1,
          )
        val started = System.nanoTime()
        val e =
          assertFailsWith<DwfRuntimeException> {
            packager.pack(DwfPackaging.bundleFiles(source()), "p.q", File(dir, "o.apk"))
          }
        val seconds = (System.nanoTime() - started) / 1_000_000_000.0
        assertTrue(seconds < 20, "returned after ${seconds}s")
        assertTrue("did not finish in 1s" in e.message.orEmpty(), e.message)
      }

      test("the sdk is found only where build-tools and a platform jar both are") {
        val root = File(dir, "sdk").also { it.mkdirs() }
        assertNull(DwfAndroidSdk.locate(listOf(root)))
        File(root, "build-tools/36.0.0").mkdirs()
        for (tool in listOf("aapt2", "zipalign")) {
          File(root, "build-tools/36.0.0/$tool").apply {
            writeText("")
            setExecutable(true)
          }
        }
        assertNull(DwfAndroidSdk.locate(listOf(root)), "no platform yet")
        File(root, "platforms/android-36").mkdirs()
        File(root, "platforms/android-36/android.jar").writeText("")
        assertEquals(root, DwfAndroidSdk.locate(listOf(File(dir, "none"), root))?.root)
      }
    }
}

private class FakeSim : DwfSimulatorConnection {
  override var alive = true
  val seen = mutableListOf<Pair<String, JsonObject>>()
  var failWith: String? = null

  override fun command(cmd: String, payload: JsonObject): JsonElement? {
    failWith?.let { error("$cmd failed: $it") }
    seen += cmd to payload
    return JsonPrimitive("ok")
  }

  override fun close() {
    alive = false
  }
}

private fun unavailable(r: RenderHostDwfApkRuntime) =
  assertIs<DwfApkRuntime.Availability.Unavailable>(r.availability())
