package ee.schimke.composeai.cli.serve

import io.ktor.websocket.CloseReason
import java.util.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The far end of a live lane: a browser's WebSocket, or a terminal's `curl`. */
internal interface ServeLiveClient {
  /** Frames a second when the request names no `maxFps`; null leaves it to the player. */
  val defaultMaxFps: Int?
    get() = null

  /** Whether frames must be PNG, whatever `codec` asks for. */
  val pngOnly: Boolean
    get() = false

  /** One [ServeStreamProtocol] message. Never blocks: a slow client loses frames instead. */
  fun send(text: String)

  /** Turn the client away, or end what it is watching. */
  fun end(code: Short, reason: String)

  /**
   * Hold the lane open until the client leaves, handing over each message it sends. [animates] is
   * false when no more frames follow unless the client asks for one.
   */
  suspend fun attend(animates: Boolean, onMessage: suspend (String) -> Unit)
}

/**
 * An animated preview for a terminal: `curl -N <host>/<system>/render/<id>.ansi?animate=10`.
 *
 * The first frame is drawn whole; each later one sends only the cells that changed
 * ([ServeTerminalGrid.changesFrom]). Every frame leaves the colours reset and the cursor below the
 * picture, so interrupting `curl` at any point leaves a usable terminal. For the same reason the
 * cursor is never hidden: nothing could show it again.
 */
internal class ServeTerminalStream(
  private val options: ServeTerminalImage.Options,
  private val duration: Duration,
  maxFps: Int = DEFAULT_FPS,
  /** Applied to each PNG first: the catalog's own background. */
  private val stage: suspend (ByteArray) -> ByteArray = { it },
  private val firstFrameWait: Duration = FIRST_FRAME_WAIT,
  /** Starts the reply, once there is a first frame to send. */
  private val respond: suspend (body: suspend (write: suspend (String) -> Unit) -> Unit) -> Unit,
) : ServeLiveClient {

  private val frameInterval = (1000 / maxFps.coerceIn(1, MAX_FPS)).milliseconds

  /** Only the newest frame waits: a slow terminal skips frames rather than falling behind. */
  private val frames = Channel<ByteArray>(Channel.CONFLATED)

  /** Why nothing was drawn, when [attend] returned (or was never reached) without a reply. */
  @Volatile
  var refusal: Refusal? = null
    private set

  data class Refusal(val code: Short?, val reason: String)

  override val defaultMaxFps: Int = maxFps.coerceIn(1, MAX_FPS)

  override val pngOnly: Boolean = true

  override fun send(text: String) {
    val message = Json.parseToJsonElement(text).jsonObject
    when (message["type"]?.jsonPrimitive?.contentOrNull) {
      "frame" ->
        message["dataBase64"]?.jsonPrimitive?.contentOrNull?.let {
          frames.trySend(Base64.getDecoder().decode(it))
        }
      "error" -> stop(null, message["message"]?.jsonPrimitive?.contentOrNull ?: "render failed")
    }
  }

  override fun end(code: Short, reason: String) = stop(code, reason)

  private fun stop(code: Short?, reason: String) {
    if (refusal == null) refusal = Refusal(code, reason)
    frames.close()
  }

  override suspend fun attend(animates: Boolean, onMessage: suspend (String) -> Unit) {
    val first =
      withTimeoutOrNull(firstFrameWait) { frames.receiveCatching() }
        ?: return stop(CloseReason.Codes.TRY_AGAIN_LATER.code, "the player is still starting")
    val firstGrid = first.getOrNull()?.let { draw(it) }
    if (firstGrid == null) {
      stop(null, "that render is too large to draw in a terminal")
      return
    }
    refusal = null
    respond { write ->
      write(firstGrid.full())
      if (animates) play(firstGrid, write)
    }
  }

  private suspend fun play(first: ServeTerminalGrid, write: suspend (String) -> Unit) {
    var shown = first
    val started = TimeSource.Monotonic.markNow()
    while (true) {
      delay(frameInterval)
      val remaining = duration - started.elapsedNow()
      if (!remaining.isPositive()) return
      val next = withTimeoutOrNull(minOf(remaining, QUIET_LIMIT)) { frames.receiveCatching() }
      if (next == null) {
        // Nothing changed. A harmless reset finds out whether anyone is still there.
        write(RESET)
        continue
      }
      val grid = draw(next.getOrNull() ?: return) ?: return
      val changes = grid.changesFrom(shown)
      if (changes.isNotEmpty()) write(changes)
      shown = grid
    }
  }

  private suspend fun draw(png: ByteArray): ServeTerminalGrid? {
    val staged = stage(png)
    return withContext(Dispatchers.Default) { ServeTerminalImage.grid(staged, options) }
  }

  companion object {
    /** `?animate=<seconds>`; blank for [DEFAULT_SECONDS]. */
    const val ANIMATE_PARAM: String = "animate"
    const val DEFAULT_SECONDS: Int = 30

    /** Long enough to watch, short enough that a forgotten `curl` gives its live seat back. */
    const val MAX_SECONDS: Int = 300
    const val DEFAULT_FPS: Int = 10
    const val MAX_FPS: Int = 30

    /** A window's usual height, for a client that did not say (`rows=`). */
    const val DEFAULT_ROWS: Int = 24

    private val FIRST_FRAME_WAIT = 45.seconds
    private val QUIET_LIMIT = 5.seconds
    private const val RESET = "${ServeTerminalGrid.CSI}0m"

    /** The length [value] asks for, or null when it is not a number of seconds in range. */
    fun parseDuration(value: String): Duration? =
      if (value.isBlank()) DEFAULT_SECONDS.seconds
      else value.toIntOrNull()?.takeIf { it in 1..MAX_SECONDS }?.seconds
  }
}
