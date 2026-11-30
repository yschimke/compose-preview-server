package ee.schimke.composeai.cli.serve

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class BundleEntriesBoundsTest {

  private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray =
    ByteArrayOutputStream()
      .also { out ->
        ZipOutputStream(out).use { zos ->
          for ((name, bytes) in entries) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(bytes)
            zos.closeEntry()
          }
        }
      }
      .toByteArray()

  @Test
  fun `lists sizes and the text of small xml files`() {
    val listed =
      bundleEntries(
        zip("res/raw/watchface.xml" to "<WatchFace/>".toByteArray(), "a.png" to ByteArray(10)),
      )
    assertEquals(2, listed.size)
    val xml = listed[0].jsonObject
    assertEquals("<WatchFace/>", xml["text"]!!.jsonPrimitive.content)
    assertEquals(10L, listed[1].jsonObject["sizeBytes"]!!.jsonPrimitive.long)
    assertFalse("text" in listed[1].jsonObject)
  }

  @Test
  fun `an xml file over the text cap is listed without its text`() {
    val big = ByteArray(300 * 1024) { 'a'.code.toByte() }
    val entry = bundleEntries(zip("big.xml" to big))[0].jsonObject
    assertEquals(big.size.toLong(), entry["sizeBytes"]!!.jsonPrimitive.long)
    assertFalse("text" in entry)
  }

  @Test
  fun `a compression bomb is refused rather than inflated`() {
    // 64 MiB of zeros deflates to ~64 KiB: a ratio far past the cap.
    val bomb = zip("res/raw/zeros.bin" to ByteArray(64 * 1024 * 1024))
    val failure = assertFailsWith<IllegalStateException> { bundleEntries(bomb) }
    assertTrue("inflates past" in failure.message.orEmpty(), failure.message)
  }

  @Test
  fun `too many entries are refused`() {
    val many = (0..4096).map { "f$it.txt" to ByteArray(1) }.toTypedArray()
    assertFailsWith<IllegalStateException> { bundleEntries(zip(*many)) }
  }
}
