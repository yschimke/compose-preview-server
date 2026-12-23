package ee.schimke.composeai.cli.serve

/**
 * One drawn terminal frame: a character and two colours per cell, kept so the next frame can be
 * sent as [changesFrom] this one.
 *
 * Colours are what goes on the wire: `0xRRGGBB`, or an xterm palette index when [indexedColors]. So
 * two source colours a terminal could not tell apart compare equal and are not sent again.
 */
internal class ServeTerminalGrid(
  val columns: Int,
  val rows: Int,
  private val indexedColors: Boolean,
) {
  private val glyphs = CharArray(columns * rows) { ' ' }
  private val foregrounds = IntArray(columns * rows) { NO_COLOR }
  private val backgrounds = IntArray(columns * rows) { NO_COLOR }

  /** [foreground] is [NO_COLOR] for a blank; [background] is for the terminal's own background. */
  fun set(column: Int, row: Int, glyph: Char, foreground: Int, background: Int) {
    val at = row * columns + column
    glyphs[at] = glyph
    foregrounds[at] = foreground
    backgrounds[at] = background
  }

  /** Every cell, one line of text per row, each ending with the colours reset. */
  fun full(): String {
    val out = StringBuilder(columns * rows * 8)
    for (row in 0 until rows) {
      val pen = Pen(out)
      for (column in 0 until columns) pen.cell(row * columns + column)
      pen.reset()
      out.append('\n')
    }
    return out.toString()
  }

  /**
   * What turns [previous], already on screen, into this frame: only the cells that differ, or
   * nothing at all when none do.
   *
   * The cursor starts and ends at the left of the line below the picture, where [full] leaves it.
   * Moves are relative, so the picture is redrawn wherever in the scrollback it was printed; the
   * whole picture must fit in the window, since a cursor cannot move up into scrollback.
   */
  fun changesFrom(previous: ServeTerminalGrid): String {
    if (columns != previous.columns || rows != previous.rows) {
      return "${CSI}${previous.rows}A${CSI}J" + full()
    }
    val out = StringBuilder()
    val pen = Pen(out)
    var cursorRow = rows
    var cursorColumn = 0
    for (row in 0 until rows) {
      for (column in 0 until columns) {
        val at = row * columns + column
        if (sameCell(previous, at)) continue
        if (row != cursorRow) {
          val down = row - cursorRow
          out.append(CSI).append(if (down < 0) -down else down).append(if (down < 0) 'A' else 'B')
          cursorRow = row
        }
        if (column < cursorColumn) {
          out.append('\r')
          cursorColumn = 0
        }
        if (column > cursorColumn) out.append(CSI).append(column - cursorColumn).append('C')
        pen.cell(at)
        cursorColumn = column + 1
        // Past the last column a terminal may or may not have wrapped; column 0 is certain.
        if (cursorColumn == columns) {
          out.append('\r')
          cursorColumn = 0
        }
      }
    }
    if (out.isEmpty()) return ""
    pen.reset()
    if (cursorColumn != 0) out.append('\r')
    return out.append(CSI).append(rows - cursorRow).append('B').toString()
  }

  private fun sameCell(other: ServeTerminalGrid, at: Int): Boolean =
    glyphs[at] == other.glyphs[at] &&
      foregrounds[at] == other.foregrounds[at] &&
      backgrounds[at] == other.backgrounds[at]

  /** Writes cells, repeating a colour escape only when the colour changes. */
  private inner class Pen(private val out: StringBuilder) {
    private var foreground = NO_COLOR
    private var background = NO_COLOR

    fun cell(at: Int) {
      if (backgrounds[at] != background) {
        background = backgrounds[at]
        if (background == NO_COLOR) out.append(CSI).append("49m") else color(48, background)
      }
      // A blank shows no foreground, so whatever is set can stay.
      if (foregrounds[at] != NO_COLOR && foregrounds[at] != foreground) {
        foreground = foregrounds[at]
        color(38, foreground)
      }
      out.append(glyphs[at])
    }

    fun reset() {
      if (foreground != NO_COLOR || background != NO_COLOR) out.append(CSI).append("0m")
      foreground = NO_COLOR
      background = NO_COLOR
    }

    private fun color(layer: Int, color: Int) {
      out.append(CSI).append(layer)
      if (indexedColors) out.append(";5;").append(color)
      else {
        out.append(";2;").append(color ushr 16 and 0xff)
        out.append(';').append(color ushr 8 and 0xff)
        out.append(';').append(color and 0xff)
      }
      out.append('m')
    }
  }

  companion object {
    const val NO_COLOR: Int = -1
    const val CSI: String = "\u001b["
  }
}
