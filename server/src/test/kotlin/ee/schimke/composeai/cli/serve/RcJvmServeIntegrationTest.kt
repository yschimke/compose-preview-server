package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.TestCompartment
import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.RemoteNamedValue
import ee.schimke.composeai.daemon.protocol.StreamCodec
import ee.schimke.composeai.daemon.protocol.StreamFrameParams
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The serve-side wiring of the cmp-jvm lane, exercised without Skiko: the render **spec** sourcing
 * (baked PNG size + capture density) and the chip **enablement** gate ([ServeHost.supportsCmpJvm]).
 * The actual pixel render runs in the isolated subprocess ([RcJvmServerRenderer]) and is covered by
 * the jvm module's skiko-gated tests; here the sidecar is faked with an empty jar dir, so nothing
 * native is touched.
 */
val RcJvmServeIntegrationTest by
  testSuite(compartment = { TestCompartment.Sequential }) {
    test("render spec uses the baked png size and the manifest density") {
      val host = ServeBundleHost(bundle(width = 120, height = 80, density = 3.0f), label = "b")
      assertEquals(RcJvmRenderSpec(120, 80, 3.0f), host.remoteComposeRenderSpec("Foo"))
    }

    /**
     * The replay's density comes from the DEVICE before it comes from the renderer's default.
     *
     * The default is 2.625 — a phone number, and the desktop renderer's own. This lane is
     * form-factor-shaped and that number is not: every Wear id in the device catalog is 2.0, so a
     * watch document replayed at the default was scaled by 1.31 against the very baked PNG the spec
     * sizes it to, which is the two lanes of one preview disagreeing about how big a dp is.
     */
    test("render spec takes the density from the device when the manifest states none") {
      val watch =
        ServeBundleHost(
          bundle(width = 120, height = 80, density = null, device = "id:wearos_large_round"),
          label = "b",
        )
      assertEquals(2.0f, watch.remoteComposeRenderSpec("Foo")?.density, "a watch is 2.0, not 2.625")

      val phone =
        ServeBundleHost(
          bundle(width = 120, height = 80, density = null, device = "id:pixel_5"),
          label = "b",
        )
      assertEquals(2.75f, phone.remoteComposeRenderSpec("Foo")?.density, "and a phone is its own")
    }

    test("an explicit manifest density still outranks the device it names") {
      val host =
        ServeBundleHost(
          bundle(width = 120, height = 80, density = 3.0f, device = "id:wearos_large_round"),
          label = "b",
        )
      assertEquals(3.0f, host.remoteComposeRenderSpec("Foo")?.density)
    }

    test(
      "render spec falls back to the default density when neither density nor device is stated",
    ) {
      val host = ServeBundleHost(bundle(width = 120, height = 80, density = null), label = "b")
      val spec = host.remoteComposeRenderSpec("Foo")
      assertEquals(120, spec?.widthPx)
      assertEquals(80, spec?.heightPx)
      // ServeBundleHost.DEFAULT_RENDER_DENSITY — the desktop renderer's own default, and the only
      // thing left to say when nothing in the manifest speaks for this preview.
      assertEquals(2.625f, spec?.density)
    }

    /**
     * Without a device, the document speaks for itself: a `.rc` that declares the density it was
     * generated at is replayed at that density, not the phone default.
     */
    test("render spec takes the document's declared generation density when no device states one") {
      val host =
        ServeBundleHost(
          bundle(
            width = 120,
            height = 80,
            density = null,
            doc = ServeDocFixtures.remoteComposeDoc(densityAtGeneration = 2.0f),
          ),
          label = "b",
        )
      assertEquals(RcJvmRenderSpec(120, 80, 2.0f), host.remoteComposeRenderSpec("Foo"))
      // It outranks the document-only fallback too.
      val docOnly =
        ServeBundleHost(
          bundle(
            width = 120,
            height = 80,
            density = null,
            doc = ServeDocFixtures.remoteComposeDoc(densityAtGeneration = 2.0f),
          ),
          label = "b",
          documentDensityFallback = 1f,
        )
      assertEquals(2.0f, docOnly.remoteComposeRenderSpec("Foo")?.density)
    }

    /**
     * A document-only catalog (remote-compose-examples) bakes one document unit per pixel, and its
     * documents declare no generation density; 2.625 magnified the replay ~2.6x against that PNG.
     */
    test("a document-only host replays an undeclared document at density 1") {
      val host =
        ServeBundleHost(
          bundle(
            width = 120,
            height = 80,
            density = null,
            doc = ServeDocFixtures.remoteComposeDoc(),
          ),
          label = "b",
          documentDensityFallback = 1f,
        )
      assertEquals(RcJvmRenderSpec(120, 80, 1.0f), host.remoteComposeRenderSpec("Foo"))
    }

    test("a device still outranks the document's density and the document-only fallback") {
      val watch =
        ServeBundleHost(
          bundle(
            width = 120,
            height = 80,
            density = null,
            device = "id:wearos_large_round",
            doc = ServeDocFixtures.remoteComposeDoc(densityAtGeneration = 1.0f),
          ),
          label = "b",
          documentDensityFallback = 1f,
        )
      assertEquals(2.0f, watch.remoteComposeRenderSpec("Foo")?.density)
    }

    test("render spec is null for a preview with no captured document") {
      val host = ServeBundleHost(bundle(120, 80, 3.0f, withDoc = false), label = "b")
      assertNull(host.remoteComposeRenderSpec("Foo"))
    }

    test("rc star seeds parse leniently by kind, skipping malformed values") {
      val seeds =
        ServeOverrides.rcNamedValueSeeds(
          mapOf(
            "rc.label" to "Hello", // bare → string
            "rc.progress" to "float:0.5",
            "rc.iconSize" to "dp:48",
            "rc.count" to "int:3",
            "rc.on" to "bool:true",
            "rc.tint" to "color:#FF00FF00",
            "rc.bad" to "float:notanumber", // malformed → skipped
            "knob.x" to "1", // not an rc. seed → ignored
          ),
        )
      assertEquals(RemoteNamedValue.StringValue("Hello"), seeds["label"])
      assertEquals(RemoteNamedValue.FloatValue(0.5f), seeds["progress"])
      assertEquals(RemoteNamedValue.DpValue(48f), seeds["iconSize"])
      assertEquals(RemoteNamedValue.IntValue(3), seeds["count"])
      assertEquals(RemoteNamedValue.BooleanValue(true), seeds["on"])
      assertEquals(RemoteNamedValue.ColorValue("#FF00FF00"), seeds["tint"])
      assertFalse("bad" in seeds)
      assertFalse("x" in seeds)
    }

    test("rc colors are opaque for six-digit hex, matching the JS parseRcColor") {
      // 6-digit #RRGGBB → opaque (alpha FF), not 0x00RRGGBB (fully transparent).
      assertEquals(0xFFFF8800.toInt(), RcJvmServerRenderer.rcColorToArgb("#FF8800"))
      // 8-digit #AARRGGBB is taken as-is.
      assertEquals(0x80FF8800.toInt(), RcJvmServerRenderer.rcColorToArgb("#80FF8800"))
      // A URL-encoded '#', and a bare (unprefixed) 6-digit value both normalize the same way.
      assertEquals(0xFFFF8800.toInt(), RcJvmServerRenderer.rcColorToArgb("%23FF8800"))
      assertEquals(0xFFFF8800.toInt(), RcJvmServerRenderer.rcColorToArgb("FF8800"))
      // Non-hex / wrong-length values don't parse (matching parseRcColor's 8-length requirement).
      assertNull(RcJvmServerRenderer.rcColorToArgb("nothex"))
      assertNull(RcJvmServerRenderer.rcColorToArgb("#FFF"))
    }

    test("cmp-jvm chip is enabled only when the desktop-player sidecar is installed") {
      val host = ServeBundleHost(bundle(120, 80, 3.0f), label = "b")
      // The JS lane always rides on a carried doc; cmp-jvm needs the sidecar, absent here.
      assertTrue(RcPlayerBackend.CAMAELON_JS in host.enabledRcPlayersFor("Foo"))
      assertFalse(RcPlayerBackend.CMP_JVM in host.enabledRcPlayersFor("Foo"))

      // Point both sidecar dirs at (empty-jar) temp dirs so RcJvmServerRenderer.isAvailable() is
      // true.
      System.setProperty("composeai.cli.libRcjvmDir", jarDir().absolutePath)
      System.setProperty("composeai.cli.libDaemonDesktopDir", jarDir().absolutePath)
      try {
        assertTrue(RcPlayerBackend.CMP_JVM in host.enabledRcPlayersFor("Foo"))
      } finally {
        System.clearProperty("composeai.cli.libRcjvmDir")
        System.clearProperty("composeai.cli.libDaemonDesktopDir")
      }
    }

    test("staged cmp-wasm parity output does not advertise an unavailable iframe player") {
      val host =
        object : ServeHost {
          override val previews = listOf(ServePreview("Foo", "Foo"))
          override val label = "staged"

          override fun hasRemoteComposeDoc(previewId: String) = true

          override fun stagedRcPlayers(previewId: String) = listOf(RcPlayerBackend.CMP_WASM)

          override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
            RenderOutcome.NotFound

          override fun activeStreamCount() = 0

          override fun subscribeStream(
            previewId: String,
            overrides: PreviewOverrides,
            codec: StreamCodec?,
            maxFps: Int?,
            onUnavailable: ((String) -> Unit)?,
            onFrame: (StreamFrameParams) -> Unit,
          ): StreamHandle? = null

          override fun close() {}
        }

      assertEquals(listOf(RcPlayerBackend.CAMAELON_JS), host.enabledRcPlayersFor("Foo"))
    }
  }

private fun pngBytes(width: Int, height: Int): ByteArray {
  val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
  val out = ByteArrayOutputStream()
  ImageIO.write(image, "png", out)
  return out.toByteArray()
}

/**
 * A bundle with a baked `previews/Foo.png` of the given size, optionally an `ir/Foo.rc` doc and a
 * `previews.json` declaring [density] and/or [device].
 */
private fun bundle(
  width: Int,
  height: Int,
  density: Float?,
  withDoc: Boolean = true,
  device: String? = null,
  doc: ByteArray = byteArrayOf(1, 2, 3),
): File {
  val dir =
    java.nio.file.Files.createTempDirectory("rcjvm-bundle").toFile().also { it.deleteOnExit() }
  File(dir, "previews").mkdirs()
  File(dir, "previews/Foo.png").writeBytes(pngBytes(width, height))
  if (withDoc) {
    File(dir, "ir").mkdirs()
    File(dir, "ir/Foo.rc").writeBytes(doc)
  }
  if (density != null || device != null) {
    val params =
      listOfNotNull(
          density?.let { "\"density\":$it" },
          device?.let { "\"device\":\"$it\"" },
        )
        .joinToString(",")
    File(dir, "previews.json")
      .writeText(
        """
          {"module":":m","variant":"debug","previews":[
            {"id":"Foo","functionName":"Foo","className":"FooKt","params":{$params}}]}
          """
          .trimIndent(),
      )
  }
  return dir
}

private fun jarDir(): File {
  val dir = java.nio.file.Files.createTempDirectory("sidecar").toFile().also { it.deleteOnExit() }
  File(dir, "x.jar").writeText("")
  return dir
}
