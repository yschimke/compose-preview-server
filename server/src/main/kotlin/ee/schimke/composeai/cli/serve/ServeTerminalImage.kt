package ee.schimke.composeai.cli.serve

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A rendered PNG as text a terminal draws: `curl <host>/<system>/render/<id>.ansi`.
 *
 * Each character cell shows 2×2 pixels as one quadrant block in two colours, which keeps ordinary
 * labels readable at 80 columns where half blocks do not. It is a picture of the render, not a
 * second renderer: every player and override works because the pixels are already drawn.
 *
 * Mostly transparent pixels leave the terminal's own background showing.
 */
object ServeTerminalImage {
  /** The URL suffix that asks for terminal text instead of a PNG. */
  const val SUFFIX: String = ".ansi"

  /** Width in character cells; `?cols=$(tput cols)` fills the terminal. */
  const val COLUMNS_PARAM: String = "cols"

  /** `256` for a terminal without 24-bit colour; `truecolor` is the default. */
  const val COLORS_PARAM: String = "colors"

  const val DEFAULT_COLUMNS: Int = 80
  private val COLUMNS_RANGE = 1..400
  private const val MAX_ROWS = 1000

  /** Bounds the decode: a full-page capture can be far taller than any terminal. */
  private const val MAX_PIXELS = 40_000_000L

  /** Without `cols`, never fewer source pixels per cell than this, so an icon isn't blown up. */
  private const val MIN_PIXELS_PER_CELL = 4

  private const val ESC = '\u001b'

  /** Indexed by mask: 1 top left, 2 top right, 4 bottom left, 8 bottom right. */
  private const val QUADRANTS = " ▘▝▀▖▌▞▛▗▚▐▜▄▙▟█"

  /** [columns] null means [DEFAULT_COLUMNS], or fewer for a small image. */
  data class Options(val columns: Int? = null, val indexedColors: Boolean = false)

  sealed interface Parsed {
    data class Ok(val options: Options) : Parsed

    data class Invalid(val message: String) : Parsed
  }

  fun parse(columns: String?, colors: String?): Parsed {
    val cols =
      if (columns.isNullOrBlank()) null
      else
        columns.toIntOrNull()?.takeIf { it in COLUMNS_RANGE }
          ?: return Parsed.Invalid(
            "'$COLUMNS_PARAM' must be a whole number from ${COLUMNS_RANGE.first} to " +
              "${COLUMNS_RANGE.last}\n",
          )
    val indexed =
      when (colors?.lowercase()) {
        null,
        "",
        "truecolor" -> false
        "256" -> true
        else -> return Parsed.Invalid("'$COLORS_PARAM' must be truecolor or 256\n")
      }
    return Parsed.Ok(Options(cols, indexed))
  }

  /** [png] as terminal text, or null when it can't be decoded or is too large. */
  fun render(png: ByteArray, options: Options): String? {
    val image = decode(png) ?: return null
    val wanted = options.columns ?: (image.width / MIN_PIXELS_PER_CELL).coerceIn(1, DEFAULT_COLUMNS)
    // A cell is about twice as tall as it is wide.
    val rowsPerColumn = image.height / (2.0 * image.width)
    val columns = wanted.coerceAtMost((MAX_ROWS / rowsPerColumn).toInt()).coerceAtLeast(1)
    val rows = (columns * rowsPerColumn).roundToInt().coerceIn(1, MAX_ROWS)
    val pixels = scale(image, columns * 2, rows * 2)
    val out = StringBuilder(columns * rows * 8)
    for (row in 0 until rows) {
      val pen = Pen(out, options.indexedColors)
      for (column in 0 until columns) {
        val top = row * 2 * columns * 2 + column * 2
        val bottom = top + columns * 2
        pen.cell(intArrayOf(pixels[top], pixels[top + 1], pixels[bottom], pixels[bottom + 1]))
      }
      pen.endLine()
    }
    return out.toString()
  }

  /** Writes cells, repeating a colour escape only when the colour changes. */
  private class Pen(private val out: StringBuilder, private val indexed: Boolean) {
    private var foreground: String? = null
    private var background: String? = null

    fun cell(argb: IntArray) {
      val opaque = argb.indices.filter { argb[it] ushr 24 >= 128 }
      if (opaque.isEmpty()) {
        background(null)
        out.append(' ')
        return
      }
      if (opaque.size < argb.size) {
        background(null)
        foreground(average(argb, opaque))
        out.append(QUADRANTS[opaque.sumOf { 1 shl it }])
        return
      }
      // Bit 3 stays clear: a mask and its complement are the same cell with the colours swapped.
      val mask = (0 until 8).minBy { error(argb, it) }
      background(average(argb, argb.indices.filter { mask and (1 shl it) == 0 }))
      if (mask != 0) foreground(average(argb, argb.indices.filter { mask and (1 shl it) != 0 }))
      out.append(QUADRANTS[mask])
    }

    fun endLine() {
      if (foreground != null || background != null) out.append(ESC).append("[0m")
      out.append('\n')
    }

    private fun foreground(rgb: Int) {
      val code = color(rgb)
      if (code != foreground) out.append(ESC).append("[38;").append(code).append('m')
      foreground = code
    }

    private fun background(rgb: Int?) {
      val code = rgb?.let { color(it) }
      if (code == background) return
      if (code == null) out.append(ESC).append("[49m")
      else out.append(ESC).append("[48;").append(code).append('m')
      background = code
    }

    private fun color(rgb: Int): String =
      if (indexed) "5;${xterm256(rgb)}"
      else "2;${channel(rgb, 16)};${channel(rgb, 8)};${channel(rgb, 0)}"
  }

  private fun channel(rgb: Int, shift: Int): Int = (rgb ushr shift) and 0xff

  private fun average(argb: IntArray, indices: List<Int>): Int =
    listOf(16, 8, 0).fold(0) { rgb, shift ->
      (rgb shl 8) or indices.map { channel(argb[it], shift) }.average().roundToInt()
    }

  /** Squared colour error of drawing the cell as [mask] and its complement, each in its mean. */
  private fun error(argb: IntArray, mask: Int): Double =
    argb.indices
      .groupBy { mask and (1 shl it) != 0 }
      .values
      .sumOf { side ->
        listOf(16, 8, 0).sumOf { shift ->
          val values = side.map { channel(argb[it], shift) }
          val mean = values.average()
          values.sumOf { (it - mean) * (it - mean) }
        }
      }

  private val CUBE_LEVELS = intArrayOf(0, 95, 135, 175, 215, 255)

  /** The nearest of xterm's 6×6×6 cube (16–231) and grey ramp (232–255). */
  internal fun xterm256(rgb: Int): Int {
    val channels = intArrayOf(channel(rgb, 16), channel(rgb, 8), channel(rgb, 0))
    fun distance(r: Int, g: Int, b: Int): Int {
      val dr = channels[0] - r
      val dg = channels[1] - g
      val db = channels[2] - b
      return dr * dr + dg * dg + db * db
    }
    val cube = channels.map { value ->
      CUBE_LEVELS.indices.minBy { kotlin.math.abs(CUBE_LEVELS[it] - value) }
    }
    val grey = ((channels.average() - 8) / 10).roundToInt().coerceIn(0, 23)
    val greyLevel = 8 + 10 * grey
    val cubeDistance = distance(CUBE_LEVELS[cube[0]], CUBE_LEVELS[cube[1]], CUBE_LEVELS[cube[2]])
    return if (distance(greyLevel, greyLevel, greyLevel) < cubeDistance) 232 + grey
    else 16 + 36 * cube[0] + 6 * cube[1] + cube[2]
  }

  /** Checks the size in the header before allocating the frame. */
  private fun decode(png: ByteArray): BufferedImage? = runCatching {
    ImageIO.createImageInputStream(ByteArrayInputStream(png)).use { input ->
      val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
      try {
        reader.input = input
        if (reader.getWidth(0).toLong() * reader.getHeight(0) > MAX_PIXELS) return null
        reader.read(0)
      } finally {
        reader.dispose()
      }
    }
  }
    .getOrNull()

  /**
   * Halves with bilinear filtering until the last step, so thin strokes average into the result
   * rather than being skipped. Premultiplied, so transparent pixels don't darken an edge.
   */
  private fun scale(source: BufferedImage, width: Int, height: Int): IntArray {
    var image = source
    do {
      val w = max(width, image.width / 2)
      val h = max(height, image.height / 2)
      val next = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE)
      val graphics = next.createGraphics()
      try {
        graphics.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION,
          RenderingHints.VALUE_INTERPOLATION_BILINEAR,
        )
        graphics.drawImage(image, 0, 0, w, h, null)
      } finally {
        graphics.dispose()
      }
      image = next
    } while (image.width != width || image.height != height)
    return image.getRGB(0, 0, width, height, null, 0, width)
  }
}
