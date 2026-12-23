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

  /** The window's height; the picture shrinks to fit it: `?rows=$(tput lines)`. */
  const val ROWS_PARAM: String = "rows"

  /** `256` for a terminal without 24-bit colour; `truecolor` is the default. */
  const val COLORS_PARAM: String = "colors"

  const val DEFAULT_COLUMNS: Int = 80
  private val COLUMNS_RANGE = 1..400
  private const val MAX_ROWS = 1000
  private val ROWS_RANGE = 2..MAX_ROWS

  /** Bounds the decode: a full-page capture can be far taller than any terminal. */
  private const val MAX_PIXELS = 40_000_000L

  /** Without `cols`, never fewer source pixels per cell than this, so an icon isn't blown up. */
  private const val MIN_PIXELS_PER_CELL = 4

  /** Indexed by mask: 1 top left, 2 top right, 4 bottom left, 8 bottom right. */
  private const val QUADRANTS = " ▘▝▀▖▌▞▛▗▚▐▜▄▙▟█"

  /** [columns] null means [DEFAULT_COLUMNS], or fewer for a small image. */
  data class Options(
    val columns: Int? = null,
    val indexedColors: Boolean = false,
    /** The window's height in lines, or null for a picture as tall as it needs. */
    val rows: Int? = null,
  )

  sealed interface Parsed {
    data class Ok(val options: Options) : Parsed

    data class Invalid(val message: String) : Parsed
  }

  fun parse(columns: String?, colors: String?, rows: String? = null): Parsed {
    val cols =
      if (columns.isNullOrBlank()) null
      else
        columns.toIntOrNull()?.takeIf { it in COLUMNS_RANGE }
          ?: return Parsed.Invalid(
            "'$COLUMNS_PARAM' must be a whole number from ${COLUMNS_RANGE.first} to " +
              "${COLUMNS_RANGE.last}\n",
          )
    val lines =
      if (rows.isNullOrBlank()) null
      else
        rows.toIntOrNull()?.takeIf { it in ROWS_RANGE }
          ?: return Parsed.Invalid(
            "'$ROWS_PARAM' must be a whole number from ${ROWS_RANGE.first} to " +
              "${ROWS_RANGE.last}\n",
          )
    val indexed =
      when (colors?.lowercase()) {
        null,
        "",
        "truecolor" -> false
        "256" -> true
        else -> return Parsed.Invalid("'$COLORS_PARAM' must be truecolor or 256\n")
      }
    return Parsed.Ok(Options(cols, indexed, lines))
  }

  /** [png] as terminal text, or null when it can't be decoded or is too large. */
  fun render(png: ByteArray, options: Options): String? = grid(png, options)?.full()

  /** [png] as terminal cells, or null when it can't be decoded or is too large. */
  internal fun grid(png: ByteArray, options: Options): ServeTerminalGrid? {
    val image = decode(png) ?: return null
    val wanted = options.columns ?: (image.width / MIN_PIXELS_PER_CELL).coerceIn(1, DEFAULT_COLUMNS)
    // The prompt, or an animation's cursor, takes the line below the picture.
    val maxRows = options.rows?.let { it - 1 } ?: MAX_ROWS
    // A cell is about twice as tall as it is wide.
    val rowsPerColumn = image.height / (2.0 * image.width)
    val columns = wanted.coerceAtMost((maxRows / rowsPerColumn).toInt()).coerceAtLeast(1)
    val rows = (columns * rowsPerColumn).roundToInt().coerceIn(1, maxRows)
    val pixels = scale(image, columns * 2, rows * 2)
    val grid = ServeTerminalGrid(columns, rows, options.indexedColors)
    for (row in 0 until rows) {
      for (column in 0 until columns) {
        val top = row * 2 * columns * 2 + column * 2
        val bottom = top + columns * 2
        val argb = intArrayOf(pixels[top], pixels[top + 1], pixels[bottom], pixels[bottom + 1])
        grid.draw(column, row, argb, options.indexedColors)
      }
    }
    return grid
  }

  private fun ServeTerminalGrid.draw(column: Int, row: Int, argb: IntArray, indexed: Boolean) {
    fun color(indices: List<Int>): Int =
      average(argb, indices).let {
        if (indexed) xterm256(it) else it
      }
    val none = ServeTerminalGrid.NO_COLOR
    val opaque = argb.indices.filter { argb[it] ushr 24 >= 128 }
    if (opaque.isEmpty()) {
      set(column, row, ' ', none, none)
      return
    }
    if (opaque.size < argb.size) {
      set(column, row, QUADRANTS[opaque.sumOf { 1 shl it }], color(opaque), none)
      return
    }
    // Bit 3 stays clear: a mask and its complement are the same cell with the colours swapped.
    val mask = (0 until 8).minBy { error(argb, it) }
    val (front, back) = argb.indices.partition { mask and (1 shl it) != 0 }
    set(column, row, QUADRANTS[mask], if (front.isEmpty()) none else color(front), color(back))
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
