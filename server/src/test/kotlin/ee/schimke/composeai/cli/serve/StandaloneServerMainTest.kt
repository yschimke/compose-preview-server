package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertFalse
import kotlin.test.assertTrue

val StandaloneServerMainTest by testSuite {
  test("standalone matcher preserves exact filter and preview reference semantics") {
    val id = "com.example.GreetingPreview.Dark"

    assertTrue(previewIdMatchesStandaloneRequest(id, id, null, null, null, null))
    assertTrue(previewIdMatchesStandaloneRequest(id, null, "greeting", null, null, null))
    assertTrue(
      previewIdMatchesStandaloneRequest(
        id,
        null,
        null,
        "GreetingPreview.Dark",
        "GreetingPreview",
        "Dark",
      ),
    )
    assertFalse(previewIdMatchesStandaloneRequest(id, "other", null, null, null, null))
  }
}
