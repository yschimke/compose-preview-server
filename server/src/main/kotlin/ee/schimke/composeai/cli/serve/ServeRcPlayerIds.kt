package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.bundle.BundleReader
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.RemoteComposeOverride
import ee.schimke.composeai.daemon.protocol.RemoteComposePlayerKind

/**
 * The Remote Compose player ids this server speaks: what the viewer's renderer combo offers, what
 * `data-rc-default` / `data-rc-baked-player` report, and what minted links put in `?rcPlayer=`.
 *
 * |id                                |implementation                                     |where              |
 * |----------------------------------|---------------------------------------------------|-------------------|
 * |`androidx-view`                   |AndroidX `remote-player-view` `RemoteComposePlayer`|daemon,            |
 * |[RemoteComposePlayerKind.VIEW]    |                                                   |`androidx-embedded`|vendored AndroidX embedded player      |daemon,                          |
 * |[RemoteComposePlayerKind.EMBEDDED]|                                                   |`cmp-android`      |the CMP player (`rc-player-compose`) on|
 * |Android                           |daemon, by `playerId`                              |                   |`cmp-jvm`                              |the CMP player on the desktop JVM|this server's|
 * |`rc-render-jvm` subprocess        |                                                   |`cmp-wasm`         |the CMP player compiled to Wasm        |browser                          |
 * |`camaelon-js`                     |the vendored TypeScript player                     |browser            |
 *
 * Two vocabularies are kept apart. A `?rcPlayer=` request ([normalizeRequest]) accepts unambiguous
 * legacy spellings (`java`/`view`, `embedded`, `js`, `rcplayer-jvm`, `rcplayer-wasm`) and never
 * reinterprets `cmp-android`. A capture record ([fromCaptureRecord]) was written by daemons that
 * spelled the embedded player `cmp-android` and the view player `java`, so only there are those
 * remapped.
 *
 * [of] maps compose-ai-tools' [RcPlayerBackend] by daemon player kind rather than its
 * [RcPlayerBackend.wire] spelling, which changed in 2.32.
 */
internal object ServeRcPlayerIds {
  const val ANDROIDX_VIEW: String = "androidx-view"
  const val ANDROIDX_EMBEDDED: String = "androidx-embedded"
  const val CMP_ANDROID: String = "cmp-android"
  const val CMP_JVM: String = "cmp-jvm"
  const val SWIFT_APPKIT: String = "swift-appkit"
  const val RUST_GPUI: String = "rust-gpui"
  const val CMP_WASM: String = "cmp-wasm"
  const val CAMAELON_JS: String = "camaelon-js"

  /** A player the viewer can offer: its canonical id and the label its combo option carries. */
  data class Player(val id: String, val label: String, val serverSide: Boolean)

  /**
   * Every player the viewer lists on this host, in display order (browser, daemon, desktop
   * subprocess); unreported ones are listed disabled.
   *
   * [SWIFT_APPKIT] and [RUST_GPUI] are listed only on hosts that can run them at all
   * ([RcSwiftServerRenderer.isSupportedHost], [RcGpuiServerRenderer.isSupportedHost]). Anywhere
   * else they are not unavailable options but no option at all.
   */
  val UNIVERSE: List<Player> =
    universe(
      swiftAppKitHost = RcSwiftServerRenderer.isSupportedHost(),
      rustGpuiHost = RcGpuiServerRenderer.isSupportedHost(),
    )

  /**
   * [UNIVERSE] for a host that can or cannot run the Swift AppKit ([swiftAppKitHost]) and Rust GPUI
   * ([rustGpuiHost]) players.
   */
  internal fun universe(
    swiftAppKitHost: Boolean,
    rustGpuiHost: Boolean = RcGpuiServerRenderer.isSupportedHost(),
  ): List<Player> = buildList {
    add(Player(CAMAELON_JS, "Camaelon JS", serverSide = false))
    add(Player(CMP_WASM, "CMP Wasm", serverSide = false))
    add(Player(ANDROIDX_VIEW, "AndroidX View", serverSide = true))
    add(Player(ANDROIDX_EMBEDDED, "AndroidX Embedded", serverSide = true))
    add(Player(CMP_ANDROID, "CMP Android", serverSide = true))
    add(Player(CMP_JVM, "CMP JVM", serverSide = true))
    if (swiftAppKitHost) add(Player(SWIFT_APPKIT, "Swift AppKit", serverSide = true))
    if (rustGpuiHost) add(Player(RUST_GPUI, "Rust GPUI", serverSide = true))
  }

  private val CANONICAL: Set<String> = UNIVERSE.mapTo(mutableSetOf()) { it.id }

  /**
   * Canonical id of a `?rcPlayer=` value: canonical ids as-is, unambiguous legacy spellings mapped,
   * anything else lower-cased. Never remaps `cmp-android`.
   */
  fun normalizeRequest(raw: String): String =
    when (val v = raw.trim().lowercase()) {
      "java",
      "view" -> ANDROIDX_VIEW
      "embedded" -> ANDROIDX_EMBEDDED
      "js" -> CAMAELON_JS
      "rcplayer-jvm" -> CMP_JVM
      "rcplayer-wasm" -> CMP_WASM
      else -> v
    }

  /**
   * Canonical id of a capture record's player, or null when unknown. Older daemons wrote
   * `cmp-android` for embedded and `java` for view.
   */
  fun fromCaptureRecord(raw: String?): String? {
    val v = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    return when (v) {
      "cmp-android" -> ANDROIDX_EMBEDDED
      else -> normalizeRequest(v).takeIf { it in CANONICAL }
    }
  }

  /** The daemon built-in a canonical id renders through, or null for every other lane. */
  fun playerKindOf(id: String?): RemoteComposePlayerKind? =
    when (id) {
      ANDROIDX_VIEW -> RemoteComposePlayerKind.VIEW
      ANDROIDX_EMBEDDED -> RemoteComposePlayerKind.EMBEDDED
      else -> null
    }

  /** The canonical id of a daemon built-in. */
  fun ofKind(kind: RemoteComposePlayerKind): String =
    when (kind) {
      RemoteComposePlayerKind.VIEW -> ANDROIDX_VIEW
      RemoteComposePlayerKind.EMBEDDED -> ANDROIDX_EMBEDDED
    }

  /**
   * Canonical id of an [RcPlayerBackend], keyed on daemon player kind first, since up to 2.31 the
   * EMBEDDED backend was spelled `cmp-android`.
   */
  fun of(backend: RcPlayerBackend): String =
    backend.playerKind?.let(::ofKind) ?: normalizeRequest(backend.wire)

  /**
   * Default order without a configured preference: `androidx-embedded`, `androidx-view`, then
   * `camaelon-js` (see [defaultPlayer]).
   */
  val DEFAULT_ORDER: List<String> = listOf(ANDROIDX_EMBEDDED, ANDROIDX_VIEW, CAMAELON_JS)

  /**
   * The player the viewer opens on (`data-rc-default`) among this preview's [enabled] players.
   * [preferred] (`serve --rc-default-player`, normalised by [parsePreferredPlayer]) wins only when
   * enabled for this preview; otherwise [DEFAULT_ORDER] applies, so a preference never opens a
   * disabled option.
   *
   * Embedded leads by default for the data tier (#3936): `androidx-view` reaches Compose as a
   * single interop leaf (one raster in SVG export, an opaque semantics node), while embedded emits
   * real Compose nodes. Pixel differences between the two are mostly text rasterization.
   * `?rcPlayer=androidx-view` still selects the old lane. Making `cmp-android` the default is just
   * a preference setting; previews whose catalog can't run it ([carriesCmpAndroidPlayer]) keep this
   * order.
   */
  fun defaultPlayer(enabled: Collection<String>, preferred: String? = null): String {
    if (preferred != null && preferred in enabled) return preferred
    return DEFAULT_ORDER.firstOrNull { it in enabled } ?: enabled.firstOrNull().orEmpty()
  }

  /**
   * Whether a server-side player must name itself as `?rcPlayer=` on a `/render` URL: every player
   * except the one a bare URL already produces, [bakedPlayer] ([ServeHost.bakedRcPlayer]). Naming
   * that one would split the cache and read as a choice the visitor never made.
   *
   * The server-side mirror of the viewer's `backendRequiresRenderParam`
   * (`serve-web/src/viewer/laneState.ts`), kept in step with it: both decide whether the viewer's
   * very first snapshot request carries a player, and [ServeWeb.viewerPage] seeds the stage frame
   * from this answer. A browser lane paints from the `.rc` bytes and never calls `/render`, so it
   * names nothing whatever baked. An absent or unknown [bakedPlayer] names everything.
   */
  fun requiresRenderParam(backend: String, bakedPlayer: String?): Boolean {
    val id = normalizeRequest(backend)
    if (UNIVERSE.none { it.id == id && it.serverSide }) return false
    val baked = fromCaptureRecord(bakedPlayer) ?: return true
    return id != baked
  }

  /**
   * Canonical id of a configured default player, or null for none: blank, or unknown (reported via
   * [onInvalid] rather than failing the server).
   */
  fun parsePreferredPlayer(raw: String?, onInvalid: (String) -> Unit = {}): String? {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val id = normalizeRequest(value)
    if (id in CANONICAL) return id
    onInvalid(value)
    return null
  }

  /** The Maven group of the CMP Remote Compose player (yschimke/rc-players). */
  const val CMP_PLAYER_GROUP: String = "ee.schimke.composeai"

  /**
   * The CMP player's artifact; as a KMP library an Android classpath names
   * `rc-player-compose-android`, and the root coordinate is accepted too.
   */
  const val CMP_PLAYER_ARTIFACT: String = "rc-player-compose"

  private val CMP_PLAYER_ARTIFACTS: Set<String> =
    setOf(CMP_PLAYER_ARTIFACT, "$CMP_PLAYER_ARTIFACT-android")

  /**
   * Whether a bundle's resolved [classpath] carries the CMP player. The daemon always registers
   * `cmp-android`, but without these classes a render fails with `RemoteComposeLinkageException`
   * rather than declining.
   */
  fun carriesCmpAndroidPlayer(classpath: List<BundleReader.ClasspathEntry>): Boolean =
    classpath.any {
      it is BundleReader.ClasspathEntry.Maven &&
        it.group == CMP_PLAYER_GROUP &&
        it.artifact in CMP_PLAYER_ARTIFACTS
    }

  /**
   * [carriesCmpAndroidPlayer] for a bundle on disk; unreadable or manifest-less answers false
   * (offered only on positive evidence).
   */
  fun bundleCarriesCmpAndroidPlayer(bundleFile: java.io.File): Boolean =
    RcPlayerBackend.CMP_ANDROID in bundleCarriedPlayers(bundleFile)

  /**
   * The embedded AndroidX player's artifact (`ee/schimke/composeai/rcembedded/player/…`). The
   * Android sidecar deliberately never stages it, so a catalog daemon can draw `androidx-embedded`
   * only when the consumer's bundle brings it; the `-android` spelling covers a KMP publication.
   */
  const val EMBEDDED_PLAYER_ARTIFACT: String = "third-party-rc-embedded-player"

  private val EMBEDDED_PLAYER_ARTIFACTS: Set<String> =
    setOf(EMBEDDED_PLAYER_ARTIFACT, "$EMBEDDED_PLAYER_ARTIFACT-android")

  /**
   * Whether a bundle's resolved [classpath] carries the embedded player. The daemon always
   * registers `androidx-embedded`, but without these classes a render fails with
   * `RemoteComposeLinkageException` (`rcembedded/player/RcPlayerKt (class not found)`).
   */
  fun carriesEmbeddedPlayer(classpath: List<BundleReader.ClasspathEntry>): Boolean = classpath.any {
    it is BundleReader.ClasspathEntry.Maven &&
      it.group == CMP_PLAYER_GROUP &&
      it.artifact in EMBEDDED_PLAYER_ARTIFACTS
  }

  /**
   * The Android players whose libraries a bundle on disk carries ([carriesCmpAndroidPlayer],
   * [carriesEmbeddedPlayer]), read from one manifest parse. Unreadable or manifest-less answers
   * empty: a library-dependent player is offered only on positive evidence.
   */
  fun bundleCarriedPlayers(bundleFile: java.io.File): Set<RcPlayerBackend> = runCatching {
    val classpath = BundleReader.readMetadata(bundleFile).manifest.classpath
    buildSet {
      if (carriesCmpAndroidPlayer(classpath)) add(RcPlayerBackend.CMP_ANDROID)
      if (carriesEmbeddedPlayer(classpath)) add(RcPlayerBackend.ANDROIDX_EMBEDDED)
    }
  }
    .getOrDefault(emptySet())

  /** Whether a `?rcPlayer=` value selects the desktop-JVM subprocess lane. */
  fun isCmpJvm(raw: String?): Boolean = raw != null && normalizeRequest(raw) == CMP_JVM

  /**
   * Whether a `?rcPlayer=` value selects the native Swift player's AppKit subprocess
   * (`rc-swift-render`, [RcSwiftServerRenderer]).
   */
  fun isSwiftAppKit(raw: String?): Boolean = raw != null && normalizeRequest(raw) == SWIFT_APPKIT

  /**
   * Whether a `?rcPlayer=` value selects the headless Rust GPUI subprocess (`rc-gpui-render`,
   * [RcGpuiServerRenderer]).
   */
  fun isRustGpui(raw: String?): Boolean = raw != null && normalizeRequest(raw) == RUST_GPUI

  /**
   * The server-subprocess lane a `?rcPlayer=` value selects — [RcPlayerBackend.CMP_JVM],
   * [RcPlayerBackend.SWIFT_APPKIT], or [RcPlayerBackend.RUST_GPUI] — or null for every other
   * player.
   */
  fun subprocessLaneOf(raw: String?): RcPlayerBackend? =
    when {
      isCmpJvm(raw) -> RcPlayerBackend.CMP_JVM
      isSwiftAppKit(raw) -> RcPlayerBackend.SWIFT_APPKIT
      isRustGpui(raw) -> RcPlayerBackend.RUST_GPUI
      else -> null
    }

  /**
   * [ServeOverrides.parse] with `rcPlayer` normalised first ([normalizeRequest]), so legacy links
   * keep working, and `cmp-android` forwarded to the daemon as a `playerId` rather than the
   * embedded built-in (a no-op from compose-ai-tools 2.32).
   */
  fun parseOverrides(
    params: Map<String, String>,
    knobKinds: Map<String, String> = emptyMap(),
    declaredThemeFqns: Set<String>? = null,
    /**
     * Whether `cmp-jvm` names a daemon player here: true only on a document-only preview's live
     * lane, where the desktop player daemon plays the carried document by `playerId` ([asCmpJvm]).
     * Everywhere else cmp-jvm is the one-shot subprocess lane, which no daemon override reaches, so
     * it stays [OverrideParse.Invalid].
     */
    cmpJvmPlayerId: Boolean = false,
  ): OverrideParse {
    val raw = params["rcPlayer"]?.takeIf { it.isNotBlank() }
    val player = raw?.let { normalizeRequest(it) }
    if (player == CMP_JVM && cmpJvmPlayerId) {
      return when (
        val parsed = ServeOverrides.parse(params - "rcPlayer", knobKinds, declaredThemeFqns)
      ) {
        is OverrideParse.Ok -> OverrideParse.Ok(asCmpJvm(parsed.overrides))
        else -> parsed
      }
    }
    val normalized =
      if (player == null || player == raw) params else params + ("rcPlayer" to player)
    val parsed = ServeOverrides.parse(normalized, knobKinds, declaredThemeFqns)
    if (player != CMP_ANDROID || parsed !is OverrideParse.Ok) return parsed
    return OverrideParse.Ok(asCmpAndroid(parsed.overrides))
  }

  /** [o] asking the daemon for the `cmp-jvm` player by `playerId`. */
  private fun asCmpJvm(o: PreviewOverrides): PreviewOverrides =
    o.copy(
      remoteCompose =
        (o.remoteCompose?.newBuilder() ?: RemoteComposeOverride.Builder())
          .also {
            it.player = null
            it.playerId = CMP_JVM
          }
          .build(),
    )

  private fun asCmpAndroid(o: PreviewOverrides): PreviewOverrides {
    val rc = o.remoteCompose ?: return o
    if (rc.playerId == CMP_ANDROID && rc.player == null) return o
    return o.copy(
      remoteCompose =
        rc
          .newBuilder()
          .also {
            it.player = null
            it.playerId = CMP_ANDROID
          }
          .build(),
    )
  }
}
