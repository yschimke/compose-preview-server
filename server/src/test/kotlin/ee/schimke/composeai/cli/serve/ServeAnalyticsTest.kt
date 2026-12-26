package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

val ServeAnalyticsTest by testSuite {
  test("configured analytics stays disabled unless explicitly enabled") {
    val config =
      mapOf(
        "SERVE_UMAMI_URL" to "https://preview.test/__analytics",
        "SERVE_UMAMI_WEBSITE_ID" to website,
      )
    assertEquals("", ServeAnalytics.scriptTag(config))
    for (disabled in listOf("0", "false", "", "yes")) {
      assertEquals("", ServeAnalytics.scriptTag(config + ("SERVE_UMAMI_ENABLED" to disabled)))
    }
  }

  test("analytics is explicitly configured and rejects invalid endpoints") {
    assertEquals("", ServeAnalytics.scriptTag(emptyMap()))
    for (url in
      listOf(
        "javascript:alert(1)",
        "http://example.com",
        "https://user:pass@example.com",
        "https://example.com?token=secret",
      )) {
      assertEquals(
        "",
        ServeAnalytics.scriptTag(
          mapOf(
            "SERVE_UMAMI_ENABLED" to "1",
            "SERVE_UMAMI_URL" to url,
            "SERVE_UMAMI_WEBSITE_ID" to website,
          ),
        ),
      )
    }
    val tag =
      ServeAnalytics.scriptTag(
        mapOf(
          "SERVE_UMAMI_ENABLED" to "1",
          "SERVE_UMAMI_URL" to "https://preview.test/__analytics/",
          "SERVE_UMAMI_WEBSITE_ID" to website,
        ),
      )
    assertTrue(tag.contains("analytics.js"))
    assertTrue(tag.contains("data-umami-url=\"https://preview.test/__analytics\""))
    assertTrue(tag.contains("data-website-id=\"$website\""))
  }

  test("the endpoint origin is offered only when the tag is") {
    val enabled =
      mapOf(
        "SERVE_UMAMI_ENABLED" to "1",
        "SERVE_UMAMI_URL" to "https://Preview.Test/__analytics/",
        "SERVE_UMAMI_WEBSITE_ID" to website,
      )
    assertEquals("https://preview.test", ServeAnalytics.origin(enabled))
    assertEquals(
      "https://preview.test:8443",
      ServeAnalytics.origin(enabled + ("SERVE_UMAMI_URL" to "https://preview.test:8443/a")),
    )
    assertNull(ServeAnalytics.origin(enabled - "SERVE_UMAMI_ENABLED"))
    assertNull(ServeAnalytics.origin(enabled + ("SERVE_UMAMI_URL" to "http://preview.test")))
    assertNull(ServeAnalytics.origin(enabled + ("SERVE_UMAMI_WEBSITE_ID" to "not-an-id")))
  }
}

private val website = "e676c9b4-11e4-4ef1-a4d7-87001773e9f2"
