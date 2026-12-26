package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.discovery.ComponentRecordFile
import ee.schimke.composeai.uibuilder.export.ScreenExportGate
import ee.schimke.composeai.uibuilder.protocol.BooleanValueV1
import ee.schimke.composeai.uibuilder.protocol.CatalogBenchmarkV1
import ee.schimke.composeai.uibuilder.protocol.CatalogCapabilityV1
import ee.schimke.composeai.uibuilder.protocol.ColorTokenValueV1
import ee.schimke.composeai.uibuilder.protocol.ColorValueV1
import ee.schimke.composeai.uibuilder.protocol.DecimalValueV1
import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1
import ee.schimke.composeai.uibuilder.protocol.DesignNodeV1
import ee.schimke.composeai.uibuilder.protocol.EnumValueV1
import ee.schimke.composeai.uibuilder.protocol.ExportCapabilitiesV1
import ee.schimke.composeai.uibuilder.protocol.ExportFormatV1
import ee.schimke.composeai.uibuilder.protocol.FillMaxWidthModifierV1
import ee.schimke.composeai.uibuilder.protocol.HorizontalScrollModifierV1
import ee.schimke.composeai.uibuilder.protocol.IntegerValueV1
import ee.schimke.composeai.uibuilder.protocol.SizeModifierV1
import ee.schimke.composeai.uibuilder.protocol.StringValueV1
import ee.schimke.composeai.uibuilder.protocol.UiValueV1
import ee.schimke.composeai.uibuilder.protocol.VerticalScrollModifierV1
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import ee.schimke.composeai.uibuilder.service.RevisionPinnedUiBuilderExport
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive

/**
 * A screen built from the palette without special knowledge produces Kotlin with no diagnostics.
 * One test per gap: every arrangement value, `fontStyle` and four components lacking records, the
 * `verticalScroll` of a feed column, and the `alignment` property. The last test is the whole
 * screen.
 */
val OrdinaryScreenExportTest by testSuite {
  testFixture {
    object {
      val record: ComponentRecordFile = ExportRecords.m3Catalog()

      fun source(document: DesignDocumentV1): String =
        when (val outcome = ScreenExportGate.export(document, record)) {
          is ScreenExportGate.Outcome.Emitted -> outcome.source
          is ScreenExportGate.Outcome.Refused -> error("refused: ${outcome.reasons}")
        }

      fun refusals(document: DesignDocumentV1): List<String> =
        ScreenExportGate.refusals(document, record)
    }
  }
    .asContextForEach {
      // Every value the catalog allows on `horizontalArrangement`, as the `Arrangement` member it
      // names.
      for ((value, member) in
        listOf(
          "start" to "Start",
          "center" to "Center",
          "end" to "End",
          "spaceBetween" to "SpaceBetween",
          "spaceAround" to "SpaceAround",
          "spaceEvenly" to "SpaceEvenly",
        )) {
        test("a row exports each of its six arrangements: $value") {
          val source = source(layout("layout/row", "horizontalArrangement" to EnumValueV1(value)))
          assertTrue("horizontalArrangement = Arrangement.$member" in source, "$value:\n$source")
          assertTrue("import androidx.compose.foundation.layout.Arrangement" in source, source)
        }
      }

      for ((value, member) in
        listOf(
          "top" to "Top",
          "center" to "Center",
          "bottom" to "Bottom",
          "spaceBetween" to "SpaceBetween",
          "spaceAround" to "SpaceAround",
          "spaceEvenly" to "SpaceEvenly",
        )) {
        test("a column exports each of its six arrangements: $value") {
          // Both wrappers: `enum` is written now, `string` remains in older committed documents.
          for (wrapper in listOf(EnumValueV1(value), StringValueV1(value))) {
            val source = source(layout("layout/column", "verticalArrangement" to wrapper))
            assertTrue("verticalArrangement = Arrangement.$member" in source, "$value:\n$source")
          }
        }
      }

      test("an arrangement with a gap composes the way the canvas draws it") {
        // An aligned arrangement plus spacing name one `Arrangement` via `spacedBy(space,
        // alignment)` —
        // with `Alignment.End`, not `Arrangement.End`.
        assertTrue(
          "horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)" in
            source(
              layout(
                "layout/row",
                "horizontalArrangement" to EnumValueV1("end"),
                "horizontalSpacingDp" to IntegerValueV1(8),
              ),
            ),
        )
        assertTrue(
          "verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)" in
            source(
              layout(
                "layout/column",
                "verticalArrangement" to EnumValueV1("center"),
                "verticalSpacingDp" to IntegerValueV1(12),
              ),
            ),
        )
        // A `space*` arrangement distributes free space itself and Compose cannot also add a gap,
        // so
        // the arrangement wins, as on the canvas.
        val spaced =
          source(
            layout(
              "layout/column",
              "verticalArrangement" to EnumValueV1("spaceBetween"),
              "verticalSpacingDp" to IntegerValueV1(8),
            ),
          )
        assertTrue("verticalArrangement = Arrangement.SpaceBetween" in spaced, spaced)
        assertTrue("spacedBy" !in spaced, spaced)
        // A zero gap beside an aligned arrangement is the bare member — `spacedBy(0.dp, Top)` is
        // `Top`, and the shorter spelling is the one a person writes.
        assertTrue(
          "verticalArrangement = Arrangement.Top" in
            source(
              layout(
                "layout/column",
                "verticalArrangement" to EnumValueV1("top"),
                "verticalSpacingDp" to IntegerValueV1(0),
              ),
            ),
        )
        // And a gap alone still exports as it always has.
        assertTrue(
          "horizontalArrangement = Arrangement.spacedBy(8.dp)" in
            source(layout("layout/row", "horizontalSpacingDp" to IntegerValueV1(8))),
        )
      }

      test("an arrangement nothing names refuses with the six it could be") {
        val alone = refusals(layout("layout/row", "horizontalArrangement" to EnumValueV1("middle")))
        assertEquals(
          listOf(
            "node `layout`.`horizontalArrangement` is the enum value `middle`, which is not one of " +
              "center, end, spaceAround, spaceBetween, spaceEvenly, start",
          ),
          alone,
        )
        // The same refusal beside a gap: the pair reads through the same table.
        assertEquals(
          alone,
          refusals(
            layout(
              "layout/row",
              "horizontalArrangement" to EnumValueV1("middle"),
              "horizontalSpacingDp" to IntegerValueV1(8),
            ),
          ),
        )
      }

      test("an italic caption exports its font style") {
        // The record's `Text` must declare `fontStyle`, or one italic caption refuses the whole
        // file.
        val source =
          source(
            document(
              roots = listOf("caption"),
              nodes =
                linkedMapOf(
                  "caption" to
                    label("caption", "Posted yesterday", "fontStyle" to EnumValueV1("italic")),
                ),
            ),
          )
        assertTrue("fontStyle = FontStyle.Italic" in source, source)
        assertTrue("import androidx.compose.ui.text.font.FontStyle" in source, source)
      }

      test("a box child's alignment property is the box's align modifier, and nothing else's") {
        // The authored `align` modifier under a property name: resolves inside a box slot, refuses
        // by
        // placement elsewhere, never silently dropped.
        fun inside(container: String) =
          document(
            roots = listOf("container"),
            nodes =
              linkedMapOf(
                "container" to
                  DesignNodeV1(
                    id = "container",
                    componentId = container,
                    slots = mapOf("children" to listOf("badge")),
                  ),
                "badge" to label("badge", "3", "alignment" to EnumValueV1("bottomEnd")),
              ),
          )
        assertTrue("modifier = Modifier.align(Alignment.BottomEnd)" in source(inside("layout/box")))
        val refused = refusals(inside("layout/column"))
        assertEquals(1, refused.size, refused.toString())
        assertTrue(
          "`Modifier.align` supplies from a box's scope" in refused.single(),
          refused.single(),
        )
        assertTrue("ColumnScope" in refused.single(), refused.single())
      }

      test("a list item fills ListItem's named regions") {
        fun item(accent: String?) =
          document(
            roots = listOf("item"),
            nodes =
              linkedMapOf(
                "item" to
                  DesignNodeV1(
                    id = "item",
                    componentId = "m3/list-item",
                    properties =
                      accent?.let { mapOf("startAccentColor" to StringValueV1(it)) } ?: emptyMap(),
                    slots =
                      mapOf(
                        "headline" to listOf("headline"),
                        "supporting" to listOf("supporting"),
                        "trailing" to listOf("trailing"),
                      ),
                  ),
                "headline" to label("headline", "Compose 1.9 released"),
                "supporting" to label("supporting", "2 hours ago"),
                "trailing" to
                  DesignNodeV1(
                    id = "trailing",
                    componentId = "m3/icon",
                    properties = mapOf("iconKey" to EnumValueV1("chevronRight")),
                  ),
              ),
          )
        val source = source(item(accent = null))
        assertTrue("ListItem(" in source, source)
        assertTrue("headlineContent = {" in source, source)
        assertTrue("supportingContent = {" in source, source)
        assertTrue("trailingContent = {" in source, source)
        // "Empty draws none" — the catalog's own words on the accent bar, so an empty one is spent.
        assertEquals(source, source(item(accent = "")))
        // A colour is a `drawBehind` with a statement in it, which no value here is; it refuses by
        // name rather than exporting a schedule's colour-coded tracks as a plain list.
        val refused = refusals(item(accent = "#6750A4"))
        assertEquals(1, refused.size, refused.toString())
        assertTrue("`Modifier.drawBehind { … }`" in refused.single(), refused.single())
      }

      test("a top app bar carries its colours and scroll behaviour under the opt-in they need") {
        val source =
          source(
            document(
              roots = listOf("bar"),
              nodes =
                linkedMapOf(
                  "bar" to
                    DesignNodeV1(
                      id = "bar",
                      componentId = "m3/center-aligned-top-app-bar",
                      properties =
                        mapOf(
                          "containerColor" to ColorTokenValueV1("surface"),
                          "scrolledContainerColor" to ColorTokenValueV1("surfaceContainer"),
                          "scrollBehavior" to EnumValueV1("enterAlways"),
                        ),
                      slots = mapOf("title" to listOf("title")),
                    ),
                  "title" to label("title", "Inbox"),
                ),
            ),
          )
        assertTrue("CenterAlignedTopAppBar(" in source, source)
        // Two roles, one bundle: read one at a time the second would have overwritten the first.
        assertTrue(
          "colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = " +
            "MaterialTheme.colorScheme.surface, scrolledContainerColor = " +
            "MaterialTheme.colorScheme.surfaceContainer)" in source,
          source,
        )
        // The factory the catalog promised the value "reaches the generated Kotlin as".
        assertTrue(
          "scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()" in source,
          source,
        )
        assertTrue("@kotlin.OptIn(ExperimentalMaterial3Api::class)" in source, source)
        assertTrue("import androidx.compose.material3.ExperimentalMaterial3Api" in source, source)
        assertTrue("title = {" in source, source)
      }

      test("a slider exports its value and steps, and refuses a range Material does not default") {
        fun slider(vararg properties: Pair<String, UiValueV1>) =
          document(
            roots = listOf("volume"),
            nodes =
              linkedMapOf(
                "volume" to
                  DesignNodeV1(
                    id = "volume",
                    componentId = "m3/slider",
                    properties = mapOf(*properties),
                    modifiers = listOf(FillMaxWidthModifierV1),
                  ),
              ),
          )
        val source =
          source(
            slider(
              "value" to DecimalValueV1(0.4),
              "steps" to IntegerValueV1(4),
              "enabled" to BooleanValueV1(false),
              // The default bounds, spelled out: omitting them leaves `valueRange` at exactly this.
              "valueFrom" to IntegerValueV1(0),
              "valueTo" to DecimalValueV1(1.0),
            ),
          )
        assertTrue("value = 0.4f" in source, source)
        // Required, and not a handler the document can bind; the placeholder the record licenses.
        assertTrue("onValueChange = {}" in source, source)
        assertTrue("steps = 4" in source, source)
        assertTrue("enabled = false" in source, source)
        assertTrue("valueRange" !in source, source)
        // A whole number is still a `Float` on this parameter.
        assertTrue("value = 1f" in source(slider("value" to IntegerValueV1(1))))
        // A range is `0f..100f`, and a range expression is outside the packages a screen may name.
        val refused =
          refusals(slider("value" to IntegerValueV1(50), "valueTo" to IntegerValueV1(100)))
        assertEquals(1, refused.size, refused.toString())
        assertTrue("`valueRange = valueFrom..valueTo`" in refused.single(), refused.single())
      }

      test("a colour dot is a clipped, tinted box") {
        fun dot(vararg properties: Pair<String, UiValueV1>) =
          document(
            roots = listOf("dot"),
            nodes =
              linkedMapOf(
                "dot" to
                  DesignNodeV1(
                    id = "dot",
                    componentId = "shape/colour-dot",
                    properties = mapOf(*properties),
                  ),
              ),
          )
        // The canvas draws `size(d).clip(CircleShape).background(colour)` on a `Box`; the export
        // writes
        // the same chain. A missing diameter is the canvas's 8dp.
        val source = source(dot("color" to ColorValueV1("#6750A4")))
        assertTrue(
          "Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color = Color(" in
            source,
          source,
        )
        assertTrue("import androidx.compose.foundation.shape.CircleShape" in source, source)
        assertTrue(
          "Modifier.size(12.dp).clip(CircleShape)" in
            source(dot("color" to StringValueV1("#00FF00"), "diameterDp" to IntegerValueV1(12))),
        )
        assertEquals(
          listOf("node `dot` sets no `color`, and a colour dot is nothing but its colour"),
          refusals(dot()),
        )
      }

      /**
       * The screen itself (centred top bar, arranged rows, italic caption, colour dot, list item,
       * slider, scrolling feed), exported through the served executor and checked by the artifact's
       * own diagnostics.
       */
      test("an ordinary screen built from the palette exports with no diagnostics") {
        val document =
          document(
            roots = listOf("screen"),
            nodes =
              linkedMapOf(
                "screen" to
                  DesignNodeV1(
                    id = "screen",
                    componentId = "layout/column",
                    properties = mapOf("verticalArrangement" to EnumValueV1("top")),
                    slots = mapOf("children" to listOf("bar", "header", "feed")),
                  ),
                "bar" to
                  DesignNodeV1(
                    id = "bar",
                    componentId = "m3/center-aligned-top-app-bar",
                    properties =
                      mapOf(
                        "containerColor" to ColorTokenValueV1("surfaceContainer"),
                        "scrolledContainerColor" to ColorTokenValueV1("surfaceContainerHigh"),
                        "scrollBehavior" to EnumValueV1("pinned"),
                      ),
                    slots = mapOf("title" to listOf("channel")),
                  ),
                "channel" to label("channel", "# general"),
                "header" to
                  DesignNodeV1(
                    id = "header",
                    componentId = "layout/row",
                    properties =
                      mapOf(
                        "horizontalArrangement" to EnumValueV1("spaceBetween"),
                        "verticalAlignment" to EnumValueV1("center"),
                      ),
                    modifiers = listOf(FillMaxWidthModifierV1),
                    slots = mapOf("children" to listOf("presence", "count", "settings")),
                  ),
                "presence" to
                  DesignNodeV1(
                    id = "presence",
                    componentId = "layout/row",
                    properties =
                      mapOf(
                        "horizontalArrangement" to EnumValueV1("start"),
                        "horizontalSpacingDp" to IntegerValueV1(6),
                        "verticalAlignment" to EnumValueV1("center"),
                      ),
                    slots = mapOf("children" to listOf("online", "name")),
                  ),
                "online" to
                  DesignNodeV1(
                    id = "online",
                    componentId = "shape/colour-dot",
                    properties = mapOf("color" to ColorValueV1("#23A55A")),
                  ),
                "name" to label("name", "yuri"),
                "count" to label("count", "42 members", "fontStyle" to EnumValueV1("italic")),
                "settings" to
                  DesignNodeV1(
                    id = "settings",
                    componentId = "m3/icon",
                    properties = mapOf("iconKey" to EnumValueV1("settings")),
                  ),
                "feed" to
                  DesignNodeV1(
                    id = "feed",
                    componentId = "layout/column",
                    properties =
                      mapOf(
                        "verticalArrangement" to EnumValueV1("top"),
                        "verticalSpacingDp" to IntegerValueV1(8),
                      ),
                    modifiers = listOf(FillMaxWidthModifierV1, VerticalScrollModifierV1),
                    slots = mapOf("children" to listOf("message", "chips", "volume")),
                  ),
                "message" to
                  DesignNodeV1(
                    id = "message",
                    componentId = "m3/list-item",
                    properties = mapOf("startAccentColor" to StringValueV1("")),
                    slots =
                      mapOf(
                        "headline" to listOf("who"),
                        "supporting" to listOf("what"),
                        "trailing" to listOf("unread"),
                      ),
                  ),
                "who" to label("who", "claude", "fontWeight" to EnumValueV1("semiBold")),
                "what" to label("what", "Every row with an arrangement exports now."),
                // A badge: a box whose child says where in the box it sits.
                "unread" to
                  DesignNodeV1(
                    id = "unread",
                    componentId = "layout/box",
                    modifiers = listOf(SizeModifierV1(JsonPrimitive(40), JsonPrimitive(40))),
                    slots = mapOf("children" to listOf("badge")),
                  ),
                "badge" to label("badge", "3", "alignment" to EnumValueV1("bottomEnd")),
                "chips" to
                  DesignNodeV1(
                    id = "chips",
                    componentId = "layout/row",
                    properties =
                      mapOf(
                        "horizontalArrangement" to EnumValueV1("spaceEvenly"),
                        "horizontalSpacingDp" to IntegerValueV1(8),
                      ),
                    modifiers = listOf(HorizontalScrollModifierV1),
                    slots = mapOf("children" to listOf("chip")),
                  ),
                "chip" to label("chip", "#announcements"),
                "volume" to
                  DesignNodeV1(
                    id = "volume",
                    componentId = "m3/slider",
                    properties =
                      mapOf(
                        "value" to DecimalValueV1(0.7),
                        "steps" to IntegerValueV1(9),
                        "enabled" to BooleanValueV1(true),
                      ),
                  ),
              ),
          )

        val artifact =
          ScreenGeneratorComposeExportExecutor(
              { ComponentRecordSource.Lookup.Found(record) },
              ScreenGeneratorScreenFixture.PACKAGE_NAME,
            )
            .export(
              RevisionPinnedUiBuilderExport(
                actor = AuthenticatedUiBuilderActor("tester"),
                designId = document.id,
                revision = document.revision,
                documentHash = "hash",
                document = document,
                catalog = catalog,
                format = ExportFormatV1.COMPOSE,
              ),
            )

        assertEquals(emptyList(), artifact.diagnostics, artifact.content)
        val source = artifact.content
        assertTrue("horizontalArrangement = Arrangement.SpaceBetween" in source, source)
        assertTrue("Arrangement.spacedBy(6.dp, Alignment.Start)" in source, source)
        assertTrue("Arrangement.spacedBy(8.dp, Alignment.Top)" in source, source)
        assertTrue(".verticalScroll(rememberScrollState())" in source, source)
        assertTrue("import androidx.compose.foundation.rememberScrollState" in source, source)
        // Kept where the compile check can pick it up: `ui-builder-generated-jetcaster` compiles
        // generated screens against real Material 3, and this is the file to hand it.
        File("build/ordinary-screen-export")
          .also(File::mkdirs)
          .resolve("OrdinaryScreen.kt")
          .writeText(source)
      }
    }
}

private val catalog =
  CatalogCapabilityV1.Builder(
      "compose-catalog-capabilities/v1",
      CatalogBenchmarkV1.Builder("m3", "source", "m3-catalog", "candidate", "candidate").build(),
      emptyList(),
    )
    .also {
      it.exportCapabilities =
        ExportCapabilitiesV1.Builder()
          .also {
            it.composeCode = true
            it.svg = false
            it.png = false
          }
          .build()
    }
    .build()

private fun document(roots: List<String>, nodes: Map<String, DesignNodeV1>) =
  ScreenGeneratorScreenFixture.document().copy(roots = roots, nodes = nodes)

private fun label(
  id: String,
  text: String = "Label",
  vararg properties: Pair<String, UiValueV1>,
) =
  DesignNodeV1(
    id = id,
    componentId = "m3/text",
    properties = mapOf("text" to StringValueV1(text), *properties),
  )

/** A single layout holding one label, with the properties under test. */
private fun layout(componentId: String, vararg properties: Pair<String, UiValueV1>) =
  document(
    roots = listOf("layout"),
    nodes =
      linkedMapOf(
        "layout" to
          DesignNodeV1(
            id = "layout",
            componentId = componentId,
            properties = mapOf(*properties),
            slots = mapOf("children" to listOf("label")),
          ),
        "label" to label("label"),
      ),
  )
