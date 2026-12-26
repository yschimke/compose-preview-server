package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.export.CatalogSeedTemplates
import ee.schimke.composeai.uibuilder.export.UiBuilderNewDesignSeed
import ee.schimke.composeai.uibuilder.protocol.CatalogReferenceV1
import kotlin.test.assertEquals

/** Every surface offers exactly the catalog's published templates, or a generic blank. */
val UiBuilderCatalogSeedsTest by testSuite {
  testFixture {
    object {
      val published: CatalogSeedTemplates =
        (CatalogSeedTemplates.read(
            "wear-m3",
            listOf("ui-builder/designs/wear-screen.json", "ui-builder/designs/wear-list.json"),
          ) { path ->
            val id = path.substringAfterLast('/').removeSuffix(".json")
            """
        {"schema":"compose-ui-builder-document/v1-candidate","id":"$id","title":"$id","revision":0,
         "catalogPin":{"systemId":"wear-m3","catalogRevision":"candidate",
           "capabilityDigest":"candidate","nativeRuntimeId":"candidate"},
         "environment":{"widthDp":192,"heightDp":192,"density":2.0},
         "stateVariables":{},"roots":["s"],
         "nodes":{"s":{"id":"s","componentId":"wear-m3/screen-scaffold","properties":{},
           "modifiers":[],"slots":{}}}}
        """
          } as CatalogSeedTemplates.Result.Read)
          .templates
    }
  }
    .asContextForEach {
      for (catalog in listOf("m3-catalog", "wear-m3", "remote-m3", "a2ui-catalog", "new-catalog")) {
        test("a catalog without published templates starts with a generic blank: $catalog") {
          val seeds = UiBuilderCatalogSeeds.EMPTY

          assertEquals(setOf(UiBuilderNewDesignSeed.BLANK_TEMPLATE), seeds.templateIds(catalog))
          assertEquals(UiBuilderNewDesignSeed.BLANK_TEMPLATE, seeds.defaultTemplate(catalog))
        }
      }

      test("an owned catalog offers what it publishes, in its order, and starts from the first") {
        val seeds = UiBuilderCatalogSeeds() { published.takeIf { _ -> it == "wear-m3" } }
        assertEquals(listOf("wear-screen", "wear-list"), seeds.templateIds("wear-m3").toList())
        assertEquals("wear-screen", seeds.defaultTemplate("wear-m3"))
        // Catalogs without published templates use a generic blank.
        assertEquals(setOf(UiBuilderNewDesignSeed.BLANK_TEMPLATE), seeds.templateIds("m3-catalog"))
      }

      test("published creation delegates with the served pin and needs no benchmark fixture") {
        val seeds = UiBuilderCatalogSeeds() { published }
        val pin =
          CatalogReferenceV1("wear-m3", "released-revision", "served-digest", "released-runtime")
        val actual = seeds.document("new-design", pin, "wear-list", emptyList())
        assertEquals(
          UiBuilderNewDesignSeed.document("new-design", "wear-list", pin, published),
          actual,
        )
        assertEquals("new-design", actual.id)
        assertEquals(0, actual.revision)
      }
    }
}
