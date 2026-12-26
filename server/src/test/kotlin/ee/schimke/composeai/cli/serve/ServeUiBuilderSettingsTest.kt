package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.cli.serve.ServeCatalogsConfig.UiBuilderCatalogSettings
import ee.schimke.composeai.cli.serve.ServeCatalogsConfig.UiBuilderSettings
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okio.Path.Companion.toPath

/**
 * `catalogs.json`'s `uiBuilder` block over the `SERVE_UI_BUILDER_*` environment: the block names
 * only what changes, so a box moving onto it keeps everything its `.env` already serves.
 */
val ServeUiBuilderSettingsTest by testSuite {
  testFixture {
    object {
      /**
       * A box like preview.coo.ee: three catalogs, the entrypoint's derived published set, a pack.
       */
      val environment =
        ServeUiBuilderSettings.Effective(
          catalogs = setOf("m3-catalog", "remote-m3", "wear-m3"),
          publishedCatalogs = setOf("m3-catalog", "remote-m3", "wear-m3"),
          nativeCatalogs = mapOf("wear-m3" to "wear-m3-catalog"),
          packs = mapOf("confetti-mobile" to "mobile"),
          widgetPlayer = UiBuilderWidgetPlayer.DEFAULT,
          // As the image entrypoint passes it with --ui-builder-published-default.
          publishedDefault = setOf("m3-catalog", "remote-m3", "wear-m3", "remote-widgets"),
        )

      fun resolve(settings: UiBuilderSettings?) =
        ServeUiBuilderSettings.resolve(environment, settings)
    }
  }
    .asContextForEach {
      test("no block, or an empty one, changes nothing") {
        assertEquals(environment, resolve(null).effective)
        assertEquals(environment, resolve(UiBuilderSettings()).effective)
      }

      test("serving a catalog adds it to what the environment serves, published by default") {
        val effective =
          resolve(
              UiBuilderSettings(
                catalogs = mapOf("remote-widgets" to UiBuilderCatalogSettings(serve = true)),
              ),
            )
            .effective
        assertEquals(
          setOf("m3-catalog", "remote-m3", "wear-m3", "remote-widgets"),
          effective.catalogs,
        )
        // remote-widgets has no built-in catalog: like the entrypoint, it is read from its own
        // file.
        assertEquals(effective.catalogs, effective.publishedCatalogs)
        // Everything else the environment set is kept.
        assertEquals(environment.nativeCatalogs, effective.nativeCatalogs)
        assertEquals(environment.packs, effective.packs)
      }

      test("a catalog outside the published default is not allowed to read its definition") {
        val effective =
          resolve(
              UiBuilderSettings(
                catalogs = mapOf("a2ui-catalog" to UiBuilderCatalogSettings(serve = true)),
              ),
            )
            .effective
        assertTrue("a2ui-catalog" in effective.catalogs)
        assertTrue("a2ui-catalog" !in effective.publishedCatalogs!!)
      }

      test("withdrawing a catalog also drops what only made sense while it was served") {
        val resolution =
          resolve(
            UiBuilderSettings(
              catalogs = mapOf("wear-m3" to UiBuilderCatalogSettings(serve = false)),
            ),
          )
        val effective = resolution.effective
        assertEquals(setOf("m3-catalog", "remote-m3"), effective.catalogs)
        assertEquals(setOf("m3-catalog", "remote-m3"), effective.publishedCatalogs)
        assertEquals(emptyList(), resolution.problems)
      }

      test("the block cannot serve a catalog this machine opted out of") {
        // SERVE_UI_BUILDER_WEAR=0: the entrypoint strips wear-m3 and marks it unavailable.
        val noWear =
          environment.copy(
            catalogs = setOf("m3-catalog", "remote-m3"),
            publishedCatalogs = setOf("m3-catalog", "remote-m3"),
            unavailable = setOf("wear-m3"),
          )
        val resolution =
          ServeUiBuilderSettings.resolve(
            noWear,
            UiBuilderSettings(
              catalogs = mapOf("wear-m3" to UiBuilderCatalogSettings(serve = true)),
            ),
          )
        assertEquals(setOf("m3-catalog", "remote-m3"), resolution.effective.catalogs)
        assertTrue(resolution.problems.isNotEmpty())
      }

      test("a hand-edited block that would not validate leaves the box on its environment") {
        val fs = okio.fakefilesystem.FakeFileSystem()
        val path = "/config/catalogs.json".toPath()
        ServeCatalogsConfigFile(path, fs)
          .save(
            ServeCatalogsConfig(
              uiBuilder =
                UiBuilderSettings(
                  catalogs = mapOf("remote-widgets" to UiBuilderCatalogSettings(serve = true)),
                  packs = mapOf("confetti-mobile" to "toaster"),
                ),
            ),
          )
        val logs = mutableListOf<String>()
        val options =
          ServeCommandOptions(
            args = listOf("--catalogs-file", path.toString()),
            defaultTimeoutSeconds = 600L,
            previewMatcher = { _, _, _, _, _, _ -> true },
          )
        val overlaid = ServeUiBuilderSettings.overlay(options, logs::add, fs)
        assertTrue(overlaid === options, "an invalid block must not be applied")
        assertTrue(logs.any { "toaster" in it }, logs.toString())
      }

      test("the block cannot withdraw every catalog") {
        val resolution =
          resolve(
            UiBuilderSettings(
              catalogs =
                environment.catalogs.associateWith { UiBuilderCatalogSettings(serve = false) },
            ),
          )
        assertEquals(environment.catalogs, resolution.effective.catalogs)
        assertTrue(resolution.problems.isNotEmpty())
      }

      test("native catalogs, packs and the widget player override per entry") {
        val effective =
          resolve(
              UiBuilderSettings(
                catalogs = mapOf("wear-m3" to UiBuilderCatalogSettings(nativeCatalog = "")),
                packs = mapOf("confetti-mobile" to null, "confetti-wear" to "wear"),
                widgetPlayer = "androidx",
              ),
            )
            .effective
        assertEquals(emptyMap(), effective.nativeCatalogs)
        assertEquals(mapOf("confetti-wear" to "wear"), effective.packs)
        assertEquals("androidx", effective.widgetPlayer.flagValue)
      }

      test("a pilot is served, published and owned but unlisted, and only while it is served") {
        val pilot = UiBuilderCatalogSettings(serve = true, published = true, listed = false)
        val effective =
          resolve(
              UiBuilderSettings(
                catalogs =
                  mapOf(
                    "wear-m3-typed-pilot" to pilot,
                    // Unlisting a catalog nobody serves is dropped rather than carried.
                    "never-served" to UiBuilderCatalogSettings(listed = false),
                  ),
              ),
            )
            .effective
        assertTrue("wear-m3-typed-pilot" in effective.catalogs)
        assertEquals(setOf("wear-m3-typed-pilot"), effective.unlisted)
        assertEquals(listOf("wear-m3-typed-pilot"), effective.describe().unlistedCatalogs)

        // `listed: true` takes back an environment's unlisting.
        val relisted =
          ServeUiBuilderSettings.resolve(
              environment.copy(unlisted = setOf("remote-m3")),
              UiBuilderSettings(
                catalogs = mapOf("remote-m3" to UiBuilderCatalogSettings(listed = true)),
              ),
            )
            .effective
        assertEquals(emptySet(), relisted.unlisted)
      }

      test("an environment publishing everything stays that way unless a catalog opts out") {
        val all = environment.copy(publishedCatalogs = null)
        assertNull(
          ServeUiBuilderSettings.resolve(
              all,
              UiBuilderSettings(
                catalogs = mapOf("remote-widgets" to UiBuilderCatalogSettings(serve = true)),
              ),
            )
            .effective
            .publishedCatalogs,
        )
        assertEquals(
          setOf("m3-catalog", "remote-m3"),
          ServeUiBuilderSettings.resolve(
              all,
              UiBuilderSettings(
                catalogs = mapOf("wear-m3" to UiBuilderCatalogSettings(published = false)),
              ),
            )
            .effective
            .publishedCatalogs,
        )
      }

      test("validation refuses what the flags would refuse") {
        assertNotNull(
          ServeUiBuilderSettings.validate(
            UiBuilderSettings(catalogs = mapOf("../etc" to UiBuilderCatalogSettings(serve = true))),
          ),
        )
        assertNotNull(
          ServeUiBuilderSettings.validate(
            UiBuilderSettings(packs = mapOf("confetti" to "toaster")),
          ),
        )
        assertNotNull(ServeUiBuilderSettings.validate(UiBuilderSettings(widgetPlayer = "vlc")))
        assertNull(
          ServeUiBuilderSettings.validate(
            UiBuilderSettings(
              catalogs = mapOf("remote-widgets" to UiBuilderCatalogSettings(serve = true)),
            ),
          ),
        )
      }

      test("a block the server cannot resolve is refused by the admin and leaves the file alone") {
        val fs = okio.fakefilesystem.FakeFileSystem()
        val file = ServeCatalogsConfigFile("/config/catalogs.json".toPath(), fs)
        val all = environment.copy(publishedCatalogs = null)
        val admin = ServeUiBuilderSettingsAdmin(file, all, all)
        // Invalid catalog ids must be refused before persisting any settings.
        val result =
          admin.set(
            UiBuilderSettings(
              catalogs = mapOf("../Remote-M3" to UiBuilderCatalogSettings(serve = true)),
            ),
          )
        assertTrue(result is ServeUiBuilderSettingsAdmin.Result.Invalid, result.toString())
        assertNull(file.load().uiBuilder)
      }

      test("the image entrypoint passes the list it derives the published catalogs from") {
        val entrypoint =
          generateSequence(java.io.File(".").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "deploy/image/entrypoint.sh") }
            .first { it.isFile }
            .readText()
        // One variable feeds both the entrypoint's own derivation and the server's flag.
        assertTrue("for candidate in \${ui_builder_published_default}; do" in entrypoint)
        assertTrue(
          "--ui-builder-published-default \"\${ui_builder_published_default// /,}\"" in entrypoint,
        )
      }

      test("a box config still naming the retired shadow flag loads, and the flag is ignored") {
        // Boxes wrote `shadow` into their catalogs.json while shadow mode existed; a start must not
        // fail on one.
        val config =
          ServeCatalogsConfig.parse(
            """{"uiBuilder": {"catalogs": {"wear-m3": {"published": true, "shadow": true}}}}""",
          )
        val resolution = resolve(config.uiBuilder)
        assertEquals(emptyList(), resolution.problems)
        assertEquals(environment, resolution.effective)
      }

      for (owned in listOf(true, false)) {
        test(
          "retired ownership fields are ignored on read and dropped when settings are saved: $owned",
        ) {
          val config =
            ServeCatalogsConfig.parse("""{"uiBuilder":{"catalogs":{"wear-m3":{"owned":$owned}}}}""")
          assertEquals(environment, resolve(config.uiBuilder).effective)
          assertEquals(emptyList(), resolve(config.uiBuilder).problems)
          assertFalse("\"owned\"" in ServeCatalogsConfig.encode(config))
        }
      }
    }
}
