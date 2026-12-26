package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

val UiBuilderOwnedCatalogHealthTest by testSuite {
  testFixture {
    object {
      val logged = mutableListOf<String>()

      val health = UiBuilderOwnedCatalogHealth(log = logged::add)
    }
  }
    .asContextForEach {
      test(
        "an owned catalog whose publish does not compose is withheld with its reason, not served",
      ) {
        health.withhold(
          "wear-m3",
          "ui-builder.json was generated against a record not available here",
        )

        assertTrue(health.isWithheld("wear-m3"))
        assertEquals(setOf("m3-catalog", "remote-m3"), health.served(enabled))
        assertEquals(
          mapOf(
            "wear-m3" to
              "unavailable: ui-builder.json was generated against a record not available here",
          ),
          health.problems(),
        )
        assertTrue(logged.single().contains("ERROR UI-builder catalog wear-m3"), logged.toString())
        assertTrue(logged.single().contains("no built-in fallback"), logged.toString())
      }

      test("a refresh that composes again restores the catalog and says so") {
        health.withhold("wear-m3", "no published ui-builder.json")
        val before = health.stateOf("wear-m3")

        health.healthy("wear-m3")

        assertFalse(health.isWithheld("wear-m3"))
        assertEquals(enabled, health.served(enabled))
        assertTrue(health.problems().isEmpty())
        // A changed state is what makes the refresher swap the served catalogs.
        assertTrue(before != health.stateOf("wear-m3"))
        assertEquals("serve: UI-builder catalog wear-m3 is available again", logged.last())
      }

      test("the same reason is said once, a new one again") {
        repeat(3) { health.withhold("m3-catalog", "no published ui-builder.json") }
        health.withhold("m3-catalog", "does not compose")

        assertEquals(2, logged.size, logged.toString())
      }

      test("unreadable templates degrade a served catalog until they read") {
        health.degrade("m3-catalog", "ui-builder/designs/hello.json is missing")

        assertEquals(enabled, health.served(enabled), "a degraded catalog is still served")
        assertTrue(health.problems().getValue("m3-catalog").startsWith("served, but its templates"))

        health.templatesRead("m3-catalog")
        assertTrue(health.problems().isEmpty())
      }

      test("a withheld catalog restored with unreadable templates stays reported as degraded") {
        health.withhold("wear-m3", "no published ui-builder.json")

        // The order a refresh records them in: templates first, then the withhold is lifted.
        health.degrade("wear-m3", "ui-builder/designs/hello.json is missing")
        health.healthy("wear-m3")

        assertFalse(health.isWithheld("wear-m3"))
        assertEquals(enabled, health.served(enabled))
        assertTrue(health.problems().getValue("wear-m3").startsWith("served, but its templates"))
      }

      test("every catalog is withheld when its publication fails including M3 and unknown ids") {
        for (id in listOf("m3-catalog", "remote-m3", "wear-m3", "a2ui-catalog", "new-catalog")) {
          assertTrue(health.withhold(id, "no usable published file"))
          assertTrue(health.withhold(id, "no usable published file"))
          assertTrue(health.isWithheld(id))
        }
        assertEquals(5, logged.size)
        assertEquals(emptySet(), health.served(enabled))
      }

      test("unreadable templates are reported for a previously unknown catalog") {
        health.degrade("new-catalog", "template is missing")
        assertTrue(
          health.problems().getValue("new-catalog").startsWith("served, but its templates"),
        )
      }
    }
}

private val enabled = setOf("wear-m3", "m3-catalog", "remote-m3")
