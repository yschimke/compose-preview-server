package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.StreamCodec
import ee.schimke.composeai.daemon.protocol.StreamFrameParams
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request

/** [ServeTerminalImage], and `GET /render/{id}.ansi` that serves it. */
class ServeTerminalImageTest {

  private val red = 0xFFFF0000.toInt()
  private val blue = 0xFF0000FF.toInt()

  private val registry = ServeSessionRegistry(open = { null })
  private val server by lazy {
    registry.register("catalog", host = host(png(80, 40) { x, _ -> if (x < 40) red else 0 }))
    ServeHttpServer(
        host = "127.0.0.1",
        requestedPort = 0,
        token = "unused",
        sessions = registry,
        defaultSessionId = "catalog",
        isPublic = true,
      )
      .also { it.start() }
  }
  private val client = OkHttpClient()

  @AfterTest
  fun stop() {
    runCatching { server.stop() }
    runCatching { registry.close() }
  }

  @Test
  fun `a cell is one quadrant block in its two colours`() {
    val leftRed = png(2, 2) { x, _ -> if (x == 0) red else blue }
    assertEquals("\u001b[48;2;0;0;255m\u001b[38;2;255;0;0m▌\u001b[0m\n", render(leftRed, 1))
  }

  @Test
  fun `a colour is written once for a run of cells and reset at the end of the line`() {
    assertEquals("\u001b[48;2;255;0;0m    \u001b[0m\n", render(png(8, 4) { _, _ -> red }, 4))
  }

  @Test
  fun `transparent pixels leave the terminal background`() {
    assertEquals("  \n", render(png(4, 2) { _, _ -> 0 }, 2))
    assertEquals(
      "\u001b[38;2;255;0;0m▘\u001b[0m\n",
      render(png(2, 2) { x, y -> if (x == 0 && y == 0) red else 0 }, 1),
    )
  }

  @Test
  fun `the default width is eighty columns, or fewer for a small image`() {
    fun size(width: Int, height: Int) =
      render(png(width, height) { _, _ -> 0 }, null)!!.lines().dropLast(1).let {
        it.first().length to it.size
      }
    assertEquals(80 to 40, size(800, 800))
    assertEquals(12 to 6, size(48, 48))
  }

  @Test
  fun `256 colours use the palette`() {
    assertEquals(
      "\u001b[48;5;196m \u001b[0m\n",
      ServeTerminalImage.render(
        png(2, 2) { _, _ -> red },
        ServeTerminalImage.Options(1, indexedColors = true),
      ),
    )
    assertEquals(16, ServeTerminalImage.xterm256(0x000000))
    assertEquals(231, ServeTerminalImage.xterm256(0xFFFFFF))
    assertEquals(244, ServeTerminalImage.xterm256(0x808080))
  }

  @Test
  fun `bad options are refused and bytes that are not an image are null`() {
    assertIs<ServeTerminalImage.Parsed.Invalid>(ServeTerminalImage.parse("0", null))
    assertIs<ServeTerminalImage.Parsed.Invalid>(ServeTerminalImage.parse("wide", null))
    assertIs<ServeTerminalImage.Parsed.Invalid>(ServeTerminalImage.parse(null, "8"))
    assertNull(render(byteArrayOf(1, 2, 3), 80))
  }

  @Test
  fun `the ansi suffix serves the preview's png as terminal text`() {
    get("/render/Card.ansi?cols=4&bg=off").use { response ->
      assertEquals(200, response.code)
      assertEquals("text/plain; charset=UTF-8", response.header("Content-Type"))
      assertEquals("\u001b[48;2;255;0;0m  \u001b[49m  \n", response.body.string())
    }
    get("/catalog/render/Card.ansi").use { assertEquals(200, it.code) }
    get("/render/Card.png").use { assertEquals("image/png", it.header("Content-Type")) }
  }

  @Test
  fun `the ansi suffix refuses bad options and passes refusals through`() {
    get("/render/Card.ansi?cols=0").use { assertEquals(400, it.code) }
    get("/render/Card.ansi?bg=chartreuse").use { assertEquals(400, it.code) }
    get("/render/Missing.ansi").use { response ->
      assertEquals(404, response.code)
      assertTrue("no such preview" in response.body.string())
    }
  }

  private fun get(path: String) =
    client.newCall(Request.Builder().url("http://127.0.0.1:${server.port}$path").build()).execute()

  private fun render(png: ByteArray, columns: Int?) =
    ServeTerminalImage.render(png, ServeTerminalImage.Options(columns))

  private fun png(width: Int, height: Int, argb: (Int, Int) -> Int): ByteArray {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until height) for (x in 0 until width) image.setRGB(x, y, argb(x, y))
    return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
  }

  private fun host(png: ByteArray) =
    object : ServeHost {
      override val previews = listOf(ServePreview("Card", "Card"))
      override val label = "Catalog"

      override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
        if (previewId == "Card") RenderOutcome.Ok(png) else RenderOutcome.NotFound

      override fun subscribeStream(
        previewId: String,
        overrides: PreviewOverrides,
        codec: StreamCodec?,
        maxFps: Int?,
        onUnavailable: ((String) -> Unit)?,
        onFrame: (StreamFrameParams) -> Unit,
      ): StreamHandle? = null

      override fun activeStreamCount(): Int = 0

      override fun close() {}
    }
}
