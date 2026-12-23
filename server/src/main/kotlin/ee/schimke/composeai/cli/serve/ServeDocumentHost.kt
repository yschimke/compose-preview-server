package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import ee.schimke.composeai.daemon.protocol.StreamCodec
import ee.schimke.composeai.daemon.protocol.StreamFrameParams

/**
 * One Remote Compose document as a catalog of one preview, so a document nobody published plays on
 * the live lane a document-only catalog's previews do. It draws nothing itself: only a player that
 * is handed the document can.
 */
internal class ServeDocumentHost(
  private val document: ByteArray,
  private val spec: RcJvmRenderSpec,
) : ServeHost {
  override val previews: List<ServePreview> = listOf(ServePreview(PREVIEW_ID, "Document"))
  override val label: String = "Remote Compose document"

  override fun remoteComposeDoc(previewId: String): ByteArray? = document.takeIf {
    previewId == PREVIEW_ID
  }

  override fun remoteComposeRenderSpec(previewId: String): RcJvmRenderSpec? = spec.takeIf {
    previewId == PREVIEW_ID
  }

  override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
    RenderOutcome.NotFound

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

  companion object {
    const val PREVIEW_ID: String = "document"
  }
}
