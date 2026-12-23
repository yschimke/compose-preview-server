package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.daemon.protocol.InteractiveInputKind
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.StreamCodec
import ee.schimke.composeai.daemon.protocol.StreamFrameParams
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import okhttp3.OkHttpClient
import okhttp3.Request

/** [ServeTerminalGrid], and `GET /render/{id}.ansi?animate=` that plays a preview with it. */
class ServeTerminalStreamTest {

  private val open = AtomicInteger()
  private val frameRates = CopyOnWriteArrayList<Int?>()

  private val registry = ServeSessionRegistry(open = { null })
  private val server by lazy {
    registry.register("catalog", host = Catalog())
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
  fun `only the changed cell is sent, and the cursor returns below the picture`() {
    val before = grid("....", "....")
    val after = grid("....", ".R..")
    assertEquals(
      "\u001b[1A\u001b[1C\u001b[48;2;255;0;0m \u001b[0m\r\u001b[1B",
      after.changesFrom(before),
    )
    assertEquals("", after.changesFrom(grid("....", ".R..")))
  }

  @Test
  fun `a run of changed cells shares one move and one colour`() {
    assertEquals(
      "\u001b[2A\u001b[1C\u001b[48;2;255;0;0m  \u001b[0m\r\u001b[2B",
      grid(".RR.", "....").changesFrom(grid("....", "....")),
    )
  }

  @Test
  fun `applying the changes to any frame draws the next one`() {
    val random = Random(7)
    repeat(300) {
      val columns = random.nextInt(1, 9)
      val rows = random.nextInt(1, 6)
      fun frame() =
        List(rows) { (1..columns).map { ".RB▚".random(random) }.joinToString("") }.toTypedArray()
      val screen = Screen()
      screen.write("$ curl\n")
      var shown = grid(*frame())
      screen.write(shown.full())
      repeat(4) {
        // Sometimes another size, as when a held session takes over from a replay.
        val next = if (random.nextInt(6) == 0) grid("R".repeat(columns + 1)) else grid(*frame())
        screen.write(next.changesFrom(shown))
        shown = next
        val expected = Screen().also { it.write("$ curl\n" + next.full()) }
        assertEquals(expected.picture(), screen.picture())
        assertEquals(expected.cursor(), screen.cursor())
        assertTrue(screen.styleReset)
      }
    }
  }

  @Test
  fun `the picture shrinks to leave a line of the window for the cursor`() {
    val square = png(400, 400) { _, _ -> RED }
    val grid = ServeTerminalImage.grid(square, ServeTerminalImage.Options(rows = 24))!!
    assertEquals(46 to 23, grid.columns to grid.rows)
  }

  @Test
  fun `the seconds are a whole number in range`() {
    assertEquals(30.seconds, ServeTerminalStream.parseDuration(""))
    assertEquals(5.seconds, ServeTerminalStream.parseDuration("5"))
    listOf("0", "301", "-1", "long").forEach { assertNull(ServeTerminalStream.parseDuration(it)) }
  }

  @Test
  fun `curl gets the whole first frame, then the changes, and the live session closes`() {
    get("/render/Spinner.ansi?animate=2&cols=4&bg=off", acceptGzip = true).use { response ->
      assertEquals(200, response.code)
      assertEquals("text/plain; charset=UTF-8", response.header("Content-Type"))
      assertEquals("private, no-store", response.header("Cache-Control"))
      assertNull(response.header("Content-Encoding"), "frames held back by gzip")
      val text = response.body.string()
      val first = "\u001b[48;2;255;0;0m \u001b[48;2;0;0;255m   \u001b[0m\n"
      assertTrue(text.startsWith(first), text)
      val changes = text.removePrefix(first)
      assertTrue("\u001b[1A" in changes, changes)
      assertTrue('\n' !in changes, "nothing after the first frame scrolls the window")
      val screen = Screen().also { it.write(text) }
      assertEquals(1, screen.picture().single().count { it.endsWith("48;2;255;0;0") })
    }
    assertEquals(0, open.get(), "the live session outlived the reply")
    assertEquals(listOf<Int?>(ServeTerminalStream.DEFAULT_FPS), frameRates)
  }

  @Test
  fun `a preview that cannot play is drawn once`() {
    val started = System.nanoTime()
    get("/render/Still.ansi?animate=60&cols=4&bg=off").use { response ->
      assertEquals(200, response.code)
      assertEquals("\u001b[48;2;255;0;0m    \u001b[0m\n", response.body.string())
    }
    assertTrue((System.nanoTime() - started) / 1_000_000_000 < 30)
  }

  @Test
  fun `bad requests are refused before anything plays`() {
    get("/render/Spinner.ansi?animate=0").use { assertEquals(400, it.code) }
    get("/render/Spinner.ansi?animate=5&cols=0").use { assertEquals(400, it.code) }
    get("/render/Spinner.ansi?animate=5&rows=1").use { assertEquals(400, it.code) }
    get("/render/Spinner.ansi?animate=5&bg=chartreuse").use { assertEquals(400, it.code) }
    get("/render/Spinner.ansi?animate=5&at=abcdef0").use { assertEquals(400, it.code) }
    get("/render/Missing.ansi?animate=5").use { response ->
      assertEquals(404, response.code)
      assertEquals("no such preview\n", response.body.string())
    }
    assertTrue(frameRates.isEmpty())
  }

  private fun get(path: String, acceptGzip: Boolean = false) =
    client
      .newCall(
        Request.Builder()
          .url("http://127.0.0.1:${server.port}$path")
          .apply { if (acceptGzip) header("Accept-Encoding", "gzip") }
          .build(),
      )
      .execute()

  /** One character per cell: `R` and `B` filled, `▚` red on blue, `.` the terminal's own. */
  private fun grid(vararg lines: String): ServeTerminalGrid {
    val none = ServeTerminalGrid.NO_COLOR
    val grid = ServeTerminalGrid(lines.first().length, lines.size, indexedColors = false)
    lines.forEachIndexed { row, line ->
      line.forEachIndexed { column, cell ->
        when (cell) {
          'R' -> grid.set(column, row, ' ', none, RED and 0xffffff)
          'B' -> grid.set(column, row, ' ', none, BLUE and 0xffffff)
          '▚' -> grid.set(column, row, '▚', RED and 0xffffff, BLUE and 0xffffff)
          else -> grid.set(column, row, ' ', none, none)
        }
      }
    }
    return grid
  }

  /** As much of a terminal as the frames use; anything else fails the test. */
  private class Screen {
    private val lines = mutableListOf(mutableListOf<String>())
    private var row = 0
    private var column = 0
    private var foreground = ""
    private var background = ""

    val styleReset: Boolean
      get() = foreground.isEmpty() && background.isEmpty()

    fun cursor() = row to column

    /** Rows of `glyph foreground/background`; a blank's foreground can't be seen. */
    fun picture(): List<List<String>> =
      lines.map { line -> line.dropLastWhile { it == BLANK } }.dropLastWhile { it.isEmpty() }

    fun write(text: String) {
      var at = 0
      while (at < text.length) {
        val char = text[at++]
        if (char == '\u001b') {
          assertEquals('[', text[at++])
          val end = (at until text.length).first { text[it].isLetter() }
          escape(text[end], text.substring(at, end))
          at = end + 1
          continue
        }
        when (char) {
          '\r' -> column = 0
          '\n' -> {
            row++
            column = 0
            while (lines.size <= row) lines += mutableListOf<String>()
          }
          else -> {
            val line = lines[row]
            while (line.size <= column) line += BLANK
            line[column++] = "$char ${if (char == ' ') "" else foreground}/$background"
          }
        }
      }
    }

    private fun escape(command: Char, argument: String) {
      when (command) {
        'A' -> row -= argument.toInt()
        'B' -> row += argument.toInt()
        'C' -> column += argument.toInt()
        'J' -> {
          while (lines.size > row) lines.removeLast()
          lines += mutableListOf<String>()
        }
        'm' ->
          when {
            argument == "0" -> {
              foreground = ""
              background = ""
            }
            argument == "49" -> background = ""
            argument.startsWith("48;") -> background = argument
            argument.startsWith("38;") -> foreground = argument
            else -> error("unexpected style $argument")
          }
        else -> error("unexpected escape $command")
      }
      assertTrue(row in lines.indices, "the cursor left the picture")
    }

    private companion object {
      const val BLANK = "  /"
    }
  }

  /** `Spinner` plays a red cell moving along a blue bar; `Still` has no live lane. */
  private inner class Catalog : ServeHost {
    override val previews =
      listOf(ServePreview("Spinner", "Spinner"), ServePreview("Still", "Still"))
    override val label = "Catalog"

    override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
      RenderOutcome.Ok(png(80, 40) { _, _ -> RED })

    override fun subscribeStream(
      previewId: String,
      overrides: PreviewOverrides,
      codec: StreamCodec?,
      maxFps: Int?,
      onUnavailable: ((String) -> Unit)?,
      onFrame: (StreamFrameParams) -> Unit,
    ): StreamHandle? {
      if (previewId != "Spinner") return null
      assertEquals(StreamCodec.PNG, codec)
      frameRates += maxFps
      open.incrementAndGet()
      val seq = AtomicLong()
      fun frame(position: Int) =
        onFrame(
          StreamFrameParams(
            frameStreamId = "spinner",
            seq = seq.getAndIncrement(),
            ptsMillis = 0,
            widthPx = 80,
            heightPx = 40,
            codec = StreamCodec.PNG,
            keyframe = true,
            final = false,
            payloadBase64 =
              Base64.getEncoder()
                .encodeToString(png(8, 4) { x, _ -> if (x / 2 == position) RED else BLUE }),
          ),
        )
      frame(0)
      val thread = Thread {
        runCatching {
          for (position in generateSequence(1) { (it + 1) % 4 }) {
            Thread.sleep(200)
            frame(position)
          }
        }
      }
        .apply {
          isDaemon = true
          start()
        }
      return object : StreamHandle {
        override fun input(
          kind: InteractiveInputKind,
          pixelX: Int?,
          pixelY: Int?,
          pointerId: Int?,
          scrollDeltaY: Float?,
          keyCode: String?,
          text: String?,
          pointerType: String?,
        ) = Unit

        override fun close() {
          thread.interrupt()
          open.decrementAndGet()
        }
      }
    }

    override fun activeStreamCount(): Int = open.get()

    override fun close() {}
  }

  private companion object {
    const val RED = 0xFFFF0000.toInt()
    const val BLUE = 0xFF0000FF.toInt()

    fun png(width: Int, height: Int, argb: (Int, Int) -> Int): ByteArray {
      val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
      for (y in 0 until height) for (x in 0 until width) image.setRGB(x, y, argb(x, y))
      return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }
  }
}
