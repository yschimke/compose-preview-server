package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.discovery.ComponentRecordFile
import ee.schimke.composeai.uibuilder.export.CatalogSeedTemplates
import ee.schimke.composeai.uibuilder.export.UiBuilderNewDesignSeed
import ee.schimke.composeai.uibuilder.export.toDesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.*
import ee.schimke.composeai.uibuilder.service.*
import java.util.zip.GZIPInputStream
import kotlin.test.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** An A2UI catalog's JSON export is its A2UI messages, in every build; nothing else changes. */
val A2uiJsonExportExecutorTest by testSuite {
  testFixture {
    object {
      val a2ui by lazy {
        val record = Json.decodeFromString<ComponentRecordFile>(publishedFile("components.json.gz"))
        val exports =
          ExportCapabilitiesV1.Builder()
            .also {
              it.composeCode = true
              it.svg = false
              it.png = false
            }
            .build()
        val result =
          PublishedUiBuilderCatalog.compose(publishedFile("ui-builder.json.gz"), record, exports)
        assertTrue(
          result is PublishedUiBuilderCatalog.Result.Composed,
          "the published A2UI catalog must compose: ${(result as? PublishedUiBuilderCatalog.Result.Unusable)?.reason}",
        )
        val published = (result as PublishedUiBuilderCatalog.Result.Composed).catalog
        benchmarkCatalogExecutor(
            catalogSystemIds = setOf(CurrentM3UiBuilderCatalogExecutor.A2UI_CATALOG_SYSTEM_ID),
            published =
              mapOf(CurrentM3UiBuilderCatalogExecutor.A2UI_CATALOG_SYSTEM_ID to published),
          )
          .listCatalogs()
          .single()
      }

      // a2ui-catalog's own published `a2ui-column` template, as its `/templates` route serves it.
      val seed by lazy {
        val path = "ui-builder/designs/a2ui-column.json"
        val templates =
          when (
            val read =
              CatalogSeedTemplates.read(
                CurrentM3UiBuilderCatalogExecutor.A2UI_CATALOG_SYSTEM_ID,
                listOf(path),
              ) {
                publishedFile("a2ui-column.json.gz")
              }
          ) {
            is CatalogSeedTemplates.Result.Read -> read.templates
            is CatalogSeedTemplates.Result.Unusable -> fail(read.reason)
          }
        UiBuilderNewDesignSeed.document(
            designId = "a2ui-seed",
            templateId = "a2ui-column",
            catalogPin =
              CatalogReferenceV1(
                CurrentM3UiBuilderCatalogExecutor.A2UI_CATALOG_SYSTEM_ID,
                a2ui.benchmark.catalogRevision,
                "candidate",
                a2ui.benchmark.nativeRuntimeId,
              ),
            published = templates,
          )
          .toDesignDocumentV1()
      }

      fun request(format: ExportFormatV1, catalog: CatalogCapabilityV1 = a2ui) =
        RevisionPinnedUiBuilderExport(
          AuthenticatedUiBuilderActor("operator"),
          seed.id,
          seed.revision,
          "digest",
          seed,
          catalog,
          format,
        )
    }
  }
    .asContextForEach {
      test("an A2UI design's JSON is its createSurface and updateComponents messages") {
        val artifact = A2uiJsonExportExecutor {
          fail("an A2UI JSON export must not reach the delegate")
        }
          .export(request(ExportFormatV1.JSON))

        assertEquals(ExportFormatV1.JSON, artifact.format)
        assertEquals(ExportEncodingV1.UTF8, artifact.encoding)
        assertTrue(artifact.diagnostics.none { it.severity == DiagnosticSeverityV1.ERROR })
        val lines =
          artifact.content.trimEnd().lines().map { Json.parseToJsonElement(it) as JsonObject }
        assertEquals(
          listOf("createSurface", "updateComponents"),
          lines.map { line -> line.keys.single { it != "version" } },
        )
        assertEquals(
          "Column",
          lines
            .last()
            .getValue("updateComponents")
            .jsonObject
            .getValue("components")
            .jsonArray
            .first()
            .jsonObject
            .getValue("component")
            .jsonPrimitive
            .content,
        )
      }

      test("other formats and other catalogs pass through untouched") {
        val executor = A2uiJsonExportExecutor { passedThrough }
        assertSame(passedThrough, executor.export(request(ExportFormatV1.COMPOSE)))
        val m3 =
          benchmarkCatalogExecutor(catalogSystemIds = setOf("m3-catalog")).listCatalogs().single()
        assertSame(passedThrough, executor.export(request(ExportFormatV1.JSON, m3)))
      }
    }
}

// Captured from a2ui-catalog's published files, as served after the Kotlin catalog was deleted.
private fun publishedFile(name: String): String =
  checkNotNull(object {}.javaClass.getResourceAsStream("/catalog-cutover/a2ui-catalog/$name")).use {
    GZIPInputStream(it).bufferedReader().readText()
  }

private val passedThrough =
  ExportArtifactV1(ExportFormatV1.JSON, "text/plain", ExportEncodingV1.UTF8, "delegate", "")
