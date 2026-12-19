package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.uibuilder.protocol.AssetBindingV1
import ee.schimke.composeai.uibuilder.protocol.CatalogAssetSourceV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.EmbeddedAssetSourceV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.UploadedAssetSourceV1
import ee.schimke.composeai.uibuilder.service.UiBuilderAssetStore
import ee.schimke.watchface.wff.WffElement
import ee.schimke.watchface.wff.WffXmlParser
import java.util.Base64

/**
 * A watch-face design's pinned assets (`ui_builder_put_asset`) as the drawables its WFF refers to,
 * shared by every lane that packages a design: the `bundle` export
 * ([WatchFaceBundleExportExecutor]), the dwf-preview session and the Watch Face Push build.
 *
 * An asset pinned under `key` is `drawable/<key>.<ext>` (relative to `res/`, as [DwfSource.assets]
 * holds it): a WFF `resource="key"` attribute names a drawable by its file name without the
 * extension, so the asset key is the resource name, and must be one Android accepts. A font asset
 * (TTF or OTF) is `font/<key>.<ext>` instead: a WFF `<Font family="key">` names a font resource the
 * same way.
 */
internal object WatchFaceDrawables {
  /** A `resource` attribute naming a bitmap the face does not carry. */
  const val MISSING_RESOURCE = "WFF_BUNDLE_MISSING_RESOURCE"

  /** A pinned asset whose bytes this host cannot read, or whose key is no drawable name. */
  const val UNUSABLE_ASSET = "WFF_BUNDLE_UNUSABLE_ASSET"

  /** The drawable `watch_face_info.xml` names as the face's preview. */
  const val PREVIEW = "preview"

  /** An Android resource file name, which is what a WFF `resource` attribute refers to. */
  private val RESOURCE_NAME = Regex("[a-z][a-z0-9_]*")

  private val EXTENSIONS =
    mapOf(
      "image/png" to "png",
      "image/jpeg" to "jpg",
      "image/webp" to "webp",
      "image/gif" to "gif",
    )

  /** The font media types a face can carry as `res/font/<key>.<ext>`. */
  private val FONT_EXTENSIONS =
    mapOf(
      "font/ttf" to "ttf",
      "font/otf" to "otf",
      "font/sfnt" to "ttf",
      "application/x-font-ttf" to "ttf",
      "application/x-font-truetype" to "ttf",
      "application/font-sfnt" to "ttf",
      "application/x-font-opentype" to "otf",
      "application/vnd.ms-opentype" to "otf",
    )

  /**
   * The `<Font family>` values the watch resolves itself rather than from the package. A family
   * spelt as a resource name (lowercase) is a font resource; these upper-case names are not.
   */
  private val SYSTEM_FAMILIES =
    setOf("SYNC_TO_DEVICE", "DEFAULT", "DEFAULT_BOLD", "MONOSPACE", "SANS_SERIF", "SERIF")

  /**
   * One finding about the drawables. [required] is whether the face cannot be packaged without
   * fixing it (the asset is referenced, or is the preview), as opposed to an asset left out.
   */
  data class Problem(
    val code: String,
    val message: String,
    val required: Boolean,
    val nodeId: String? = null,
  )

  /** [files] keyed `drawable/<key>.<ext>`; [problems] are the assets that could not be used. */
  class Pinned(val files: Map<String, ByteArray>, val problems: List<Problem>)

  /**
   * [document]'s pinned assets as drawables, their bytes read from [assets] (uploads) or the
   * binding itself (embedded). [referenced] are the resource names the face draws; an unusable
   * asset among them, or the `preview`, is a [Problem.required] finding, any other a note that it
   * is left out.
   */
  fun pinned(
    document: DesignDocumentV1,
    assets: UiBuilderAssetStore?,
    referenced: Set<String>,
  ): Pinned {
    val files = LinkedHashMap<String, ByteArray>()
    val problems = mutableListOf<Problem>()
    for ((key, binding) in document.assets.toSortedMap()) {
      val required = key in referenced || key == PREVIEW
      fun unusable(why: String) {
        problems +=
          Problem(
            UNUSABLE_ASSET,
            "assets.$key: $why" + if (required) "" else "; it is left out of the package",
            required,
          )
      }
      if (!RESOURCE_NAME.matches(key)) {
        unusable(
          "an asset key becomes a drawable name, which is lowercase letters, digits and " +
            "underscores starting with a letter",
        )
        continue
      }
      val mediaType = binding.mediaType.substringBefore(';').trim().lowercase()
      val fontExtension = FONT_EXTENSIONS[mediaType]
      val extension = EXTENSIONS[mediaType] ?: fontExtension
      if (extension == null) {
        unusable("${binding.mediaType} is not a bitmap or a font a watch face can draw")
        continue
      }
      val bytes = bytesOf(binding, assets)
      if (bytes == null) {
        unusable("the bytes behind this asset are not on this host")
        continue
      }
      val directory = if (fontExtension != null) "font" else "drawable"
      files["$directory/$key.$extension"] = bytes
    }
    return Pinned(files, problems)
  }

  /**
   * The keys of [document]'s assets that can name a drawable, whatever their bytes: every
   * resource-named key but a font's, which is packed as a font and so satisfies no `resource`.
   */
  fun pinnedNames(document: DesignDocumentV1): Set<String> =
    document.assets.filter { (key, binding) -> RESOURCE_NAME.matches(key) && !isFont(binding) }.keys

  /** The keys of [document]'s font assets (TTF, OTF), which a `<Font family>` can name. */
  fun pinnedFontNames(document: DesignDocumentV1): Set<String> =
    document.assets.filter { (key, binding) -> RESOURCE_NAME.matches(key) && isFont(binding) }.keys

  private fun isFont(binding: AssetBindingV1): Boolean =
    binding.mediaType.substringBefore(';').trim().lowercase() in FONT_EXTENSIONS

  /**
   * The bitmap names [xml]'s `resource` attributes refer to, in document order. An expression (a
   * complication's `[COMPLICATION.SMALL_IMAGE]`) is the watch's, not a file a package supplies.
   * Empty when [xml] does not parse: the packager reports that in its own words.
   */
  fun referenced(xml: String): List<String> {
    val root = WffXmlParser.parseOrNull(xml)?.root ?: return emptyList()
    val out = LinkedHashSet<String>()
    fun walk(element: WffElement) {
      element
        .attr("resource")
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.startsWith("[") }
        ?.let(out::add)
      element.childElements.forEach(::walk)
    }
    walk(root)
    return out.toList()
  }

  /**
   * The font resources [xml]'s `<Font family>` attributes name, in document order: every family but
   * the system ones ([SYSTEM_FAMILIES]) and expressions. A `<BitmapFont>`'s family names a
   * `<BitmapFonts>` entry in the face itself, not a resource, so it is not one. Empty when [xml]
   * does not parse.
   */
  fun referencedFonts(xml: String): List<String> {
    val root = WffXmlParser.parseOrNull(xml)?.root ?: return emptyList()
    val out = LinkedHashSet<String>()
    fun walk(element: WffElement) {
      if (element.name == "Font") {
        element
          .attr("family")
          ?.trim()
          ?.takeIf { it.isNotEmpty() && !it.startsWith("[") && it !in SYSTEM_FAMILIES }
          ?.let(out::add)
      }
      element.childElements.forEach(::walk)
    }
    walk(root)
    return out.toList()
  }

  /** The resource name of a package path such as `font/inter.ttf`, or null. */
  fun fontName(path: String): String? {
    val normalized = DwfSource.normalizedAssetPath(path)
    val directory = normalized.substringBefore('/', "")
    if (directory != "font" && !directory.startsWith("font-")) return null
    return normalized.substringAfter('/').substringBefore('.').takeIf { it.isNotEmpty() }
  }

  /** The resource name of a package path such as `drawable-hdpi/logo.png`, or null. */
  fun drawableName(path: String): String? = DwfSource.drawableName(path)

  /**
   * One [MISSING_RESOURCE] finding per bitmap [xml] names that [available] (resource names) does
   * not hold, with the node of [document] that names it when there is one.
   */
  fun missing(
    xml: String,
    available: Set<String>,
    document: DesignDocumentV1?,
    availableFonts: Set<String> = emptySet(),
  ): List<Problem> =
    referenced(xml)
      .filterNot { it in available }
      .map { name ->
        Problem(
          MISSING_RESOURCE,
          "resource \"$name\": the face draws a bitmap named $name, and the design pins no " +
            "asset under that key; upload one with ui_builder_put_asset (assetKey \"$name\")",
          required = true,
          nodeId = document?.let { nodeNaming(it, name) },
        )
      } +
      referencedFonts(xml)
        .filterNot { it in availableFonts }
        .map { name ->
          Problem(
            MISSING_RESOURCE,
            "family \"$name\": the face's text uses a font named $name, and the design pins no " +
              "TTF or OTF asset under that key; upload one with ui_builder_put_asset " +
              "(assetKey \"$name\"), or use a system family such as SYNC_TO_DEVICE",
            required = true,
            nodeId = document?.let { nodeNamingFamily(it, name) },
          )
        }

  /**
   * [pinned] drawables under [requested] (paths relative to `res/`). The request wins for the same
   * resource: the same directory, configuration qualifiers included, and the same name whatever the
   * extension, since `drawable/logo.png` and `drawable/logo.webp` are one resource to Android and
   * packaging both is a duplicate-resource error. A pinned file under another qualifier
   * (`drawable-hdpi/logo.png`) is a different variant and is kept. The result is still checked by
   * [DwfSource.problem] wherever it is packaged.
   */
  fun merged(
    pinned: Map<String, ByteArray>,
    requested: Map<String, ByteArray>,
  ): Map<String, ByteArray> {
    val requestedResources = requested.keys.map(::resourceIdentity).toSet()
    val out = LinkedHashMap<String, ByteArray>()
    for ((path, bytes) in pinned) {
      if (resourceIdentity(path) !in requestedResources) out[path] = bytes
    }
    out.putAll(requested)
    return out
  }

  /** A package path as Android identifies the resource: its directory and extensionless name. */
  private fun resourceIdentity(path: String): String {
    val normalized = DwfSource.normalizedAssetPath(path)
    val directory = normalized.substringBeforeLast('/', "")
    val name = normalized.substringAfterLast('/').substringBefore('.')
    return "$directory/$name"
  }

  private fun nodeNaming(document: DesignDocumentV1, resource: String): String? =
    document.nodes.entries
      .firstOrNull { (_, node) ->
        (node.properties["resource"] as? StringValueV1)?.value?.trim() == resource
      }
      ?.key

  private fun nodeNamingFamily(document: DesignDocumentV1, family: String): String? =
    document.nodes.entries
      .firstOrNull { (_, node) ->
        (node.properties["family"] as? StringValueV1)?.value?.trim() == family
      }
      ?.key

  private fun bytesOf(binding: AssetBindingV1, assets: UiBuilderAssetStore?): ByteArray? =
    when (val source = binding.source) {
      is UploadedAssetSourceV1 -> assets?.read(source.storageKey)
      is EmbeddedAssetSourceV1 ->
        runCatching { Base64.getDecoder().decode(source.base64) }.getOrNull()
      is CatalogAssetSourceV1 -> null
      else -> null
    }
}

/** [source] as it is packaged; [missing] are the reasons it cannot be, empty when it can. */
internal class PackagedWatchFace(val source: DwfSource, val missing: List<String>)

/**
 * [source] carrying [document]'s pinned drawables ([WatchFaceDrawables.pinned]) under its own
 * assets and [requested] (both of which win for the same path), and the bitmaps its XML names that
 * none of them supplies. The one place the dwf-preview session and the Watch Face Push build turn a
 * design's assets into package files, so the two cannot disagree with the `bundle` export.
 */
internal fun packagedWithPinnedDrawables(
  document: DesignDocumentV1,
  source: DwfSource,
  requested: Map<String, ByteArray>,
  assets: UiBuilderAssetStore?,
): PackagedWatchFace {
  val referenced =
    (WatchFaceDrawables.referenced(source.wffXml) +
        WatchFaceDrawables.referencedFonts(source.wffXml))
      .toSet()
  val pinned = WatchFaceDrawables.pinned(document, assets, referenced)
  val files = WatchFaceDrawables.merged(pinned.files, source.assets + requested)
  val available = files.keys.mapNotNull(WatchFaceDrawables::drawableName).toSet()
  val fonts = files.keys.mapNotNull(WatchFaceDrawables::fontName).toSet()
  val missing = WatchFaceDrawables.missing(source.wffXml, available, document, fonts)
  // Why a referenced asset the design does pin could not be used, beside the name it leaves bare.
  val unusable =
    if (missing.isEmpty()) emptyList()
    else pinned.problems.filter { it.required && it.code == WatchFaceDrawables.UNUSABLE_ASSET }
  return PackagedWatchFace(
    DwfSource(
      wffXml = source.wffXml,
      wffVersion = source.wffVersion,
      assets = files,
      label = source.label,
    ),
    (missing + unusable).map { it.message },
  )
}
