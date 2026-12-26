package ee.schimke.composeai.cli.serve

import androidx.compose.runtime.Composable
import de.infix.testBalloon.framework.core.testSuite
import java.io.File
import java.nio.file.Path as NioPath
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import okio.FileSystem
import okio.Path.Companion.toOkioPath

val UiBuilderGeneratedPreviewAdapterTest by testSuite {
  testFixture {
    object {
      val tempDir: NioPath = createTempDirectory()
    }
  }
    .closeWith { tempDir.toFile().deleteRecursively() }
    .asContextForEach {
      test("preview entry is deterministic and calls the capability export") {
        val first =
          UiBuilderGeneratedPreviewAdapter.previewEntry(
            composableName = "JetcasterDiscoverExpanded",
            widthDp = 1280,
            heightDp = 800,
          )
        val second =
          UiBuilderGeneratedPreviewAdapter.previewEntry(
            composableName = "JetcasterDiscoverExpanded",
            widthDp = 1280,
            heightDp = 800,
          )

        assertEquals(first, second)
        assertEquals(
          first,
          UiBuilderGeneratedPreviewAdapter.previewEntry(
            "JetcasterDiscoverExpanded",
            1280,
            800,
            material3Theme = null,
          ),
        )
        assertEquals(
          """
          package generated.uibuilder.preview

          import androidx.compose.runtime.Composable
          import androidx.compose.ui.tooling.preview.Preview
          import generated.uibuilder.JetcasterDiscoverExpanded as GeneratedUiBuilderScreen

          @Preview(widthDp = 1280, heightDp = 800)
          @Composable
          fun UiBuilderGeneratedPreview() {
            GeneratedUiBuilderScreen()
          }

          """
            .trimIndent(),
          first,
        )
      }

      for (theme in listOf("light", "dark")) {
        test(
          "an explicit Material 3 environment wraps the generated screen in its color scheme: $theme",
        ) {
          val source =
            UiBuilderGeneratedPreviewAdapter.previewEntry(
              "Inbox",
              412,
              720,
              material3Theme = theme,
            )
          assertTrue(
            source.contains(
              "androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.${theme}ColorScheme()) { GeneratedUiBuilderScreen() }",
            ),
            source,
          )
        }
      }

      /**
       * A widget is recorded the same way under both players and played by the one the flag names.
       *
       * `cmp-android` is the default because AndroidX's player drops a `RemoteButton`'s container
       * (yschimke/compose-ui-builder#511); `androidx` keeps upstream's preview so the lane can go
       * back.
       */
      test("a widget entry plays its recording with the CMP player unless androidx is asked for") {
        val cmp = UiBuilderGeneratedPreviewAdapter.previewEntry("News", 232, 144, wearWidget = true)
        assertEquals(
          cmp,
          UiBuilderGeneratedPreviewAdapter.previewEntry(
            "News",
            232,
            144,
            wearWidget = true,
            widgetPlayer = UiBuilderWidgetPlayer.CMP,
          ),
        )
        assertTrue(
          cmp.startsWith("@file:Suppress(\"RestrictedApi\", \"RestrictedApiAndroidX\")"),
          cmp,
        )
        assertTrue("@Preview(widthDp = 232, heightDp = 144)" in cmp, cmp)
        assertTrue(
          "WearWidgetDocument(generatedWidgetBackground()) { GeneratedWidgetContent() }" in cmp,
          cmp,
        )
        assertTrue(
          ".captureRawContent(context, generatedWidgetParams(), isInspectionMode = true)" in cmp,
          cmp,
        )
        assertTrue("RcComposePlayer(" in cmp, cmp)
        assertTrue("import generated.uibuilder.NewsContent as GeneratedWidgetContent" in cmp, cmp)
        assertTrue("WearWidgetPreview" !in cmp, cmp)

        val androidx =
          UiBuilderGeneratedPreviewAdapter.previewEntry(
            "News",
            232,
            144,
            wearWidget = true,
            widgetPlayer = UiBuilderWidgetPlayer.ANDROIDX,
          )
        assertTrue(
          "import androidx.glance.wear.tooling.preview.WearWidgetPreview" in androidx,
          androidx,
        )
        assertTrue("WearWidgetPreview(" in androidx, androidx)
        assertTrue("RcComposePlayer" !in androidx, androidx)
      }

      test("the widget player reads the rc-default-player ids") {
        assertEquals(UiBuilderWidgetPlayer.CMP, UiBuilderWidgetPlayer.DEFAULT)
        assertEquals(UiBuilderWidgetPlayer.CMP, UiBuilderWidgetPlayer.fromFlag("cmp-android"))
        assertEquals(UiBuilderWidgetPlayer.CMP, UiBuilderWidgetPlayer.fromFlag(" CMP "))
        assertEquals(UiBuilderWidgetPlayer.ANDROIDX, UiBuilderWidgetPlayer.fromFlag("androidx"))
        assertEquals(null, UiBuilderWidgetPlayer.fromFlag("wasm"))
      }

      test("representative generated source compiles discovers and enters first-frame render") {
        val btaJars =
          System.getProperty("composeai.libBtaJars").split(File.pathSeparator).map(::File)
        val (composePlugin, btaImpl) =
          btaJars.partition { it.name.startsWith("kotlin-compose-compiler-plugin-embeddable") }
        assertTrue(
          btaImpl.isNotEmpty(),
          "the server test task must supply the installed BTA toolchain",
        )
        // This focused fixture uses annotation stand-ins from testClasses and deliberately omits
        // the
        // Compose plugin. Production's injected Playground compiler uses the real catalog runtime
        // and
        // plugin; here we are proving the adapter's staging -> BTA -> bytecode discovery -> render
        // seam
        // without starting a daemon or browser.
        assertTrue(composePlugin.isNotEmpty(), "the production test toolchain must include Compose")
        val testClasses =
          File(Composable::class.java.protectionDomain.codeSource.location.toURI()).toPath()
        val kotlinStdlib =
          File(Unit::class.java.protectionDomain.codeSource.location.toURI()).toPath()
        val compiler =
          PlaygroundBtaCompiler(
            btaImplJars = btaImpl.map(File::toPath),
            compilerPluginJars = emptyList(),
            icWorkingDir = tempDir.resolve("ic").also(NioPath::createDirectories),
            moduleName = "ui-builder-generated-preview-test",
          )
        val tokenStore =
          PlaygroundTokenStore(
            fileSystem = FileSystem.SYSTEM,
            mintId = { "pg_generated" },
          )
        var rendered: PlaygroundTokenStore.PlaygroundSnippet? = null
        val firstFrame = byteArrayOf(0x50, 0x4e, 0x47)
        val playground =
          PlaygroundCompileService(
            catalogClasspath = { mode, catalog ->
              assertEquals(PlaygroundMode.CMP, mode)
              assertEquals("m3-catalog", catalog)
              PlaygroundCompileService.Classpath(
                moduleName = "m3-catalog",
                entries = listOf(testClasses, kotlinStdlib).map { it.toOkioPath() },
              )
            },
            compiler = compiler,
            discoverer = PlaygroundPreviewDiscoverer(),
            tokenStore = tokenStore,
            newWorkDir = { tempDir.resolve("run").also(NioPath::createDirectories).toOkioPath() },
            renderFirstFrame = { snippet ->
              rendered = snippet
              firstFrame
            },
          )
        val adapter = UiBuilderGeneratedPreviewAdapter(playground)

        val result =
          adapter.compile(
            UiBuilderGeneratedCompose(
              source = REPRESENTATIVE_CAPABILITY_EXPORT,
              composableName = "JetcasterDiscoverExpanded",
              catalog = "m3-catalog",
              widthDp = 1280,
              heightDp = 800,
            ),
            isSecurityChecked = true,
          )

        assertEquals(null, result.exception, result.diagnostics.joinToString { it.message })
        assertEquals(UiBuilderGeneratedPreviewAdapter.PREVIEW_ID, result.previewId)
        assertEquals(listOf(UiBuilderGeneratedPreviewAdapter.PREVIEW_ID), result.previews)
        assertEquals("pg_generated", result.previewToken)
        assertTrue(result.image?.startsWith("data:image/png;base64,") == true)
        val snippet = assertNotNull(rendered)
        assertEquals(UiBuilderGeneratedPreviewAdapter.PREVIEW_ID, snippet.previewId)
        assertContentEquals(
          firstFrame,
          java.util.Base64.getDecoder().decode(result.image!!.substringAfter(',')),
        )
        assertTrue(snippet.classesDir in snippet.classpath)
      }

      test("adapter refuses an unpinned catalog or injectable symbol") {
        val unused =
          PlaygroundCompileService(
            catalogClasspath = { _, _ -> error("must not resolve") },
            compiler = PlaygroundCompileService.Compiler { _, _, _ -> error("must not compile") },
            discoverer = PlaygroundCompileService.PreviewDiscoverer { _, _ -> emptyList() },
            tokenStore = PlaygroundTokenStore(),
            newWorkDir = { error("must not allocate") },
          )
        val adapter = UiBuilderGeneratedPreviewAdapter(unused)

        assertFailsWith<IllegalArgumentException> {
          adapter.compile(
            UiBuilderGeneratedCompose(
              source = REPRESENTATIVE_CAPABILITY_EXPORT,
              composableName = "Screen(); error(\"injected\")",
              catalog = "m3-catalog",
              widthDp = 1280,
              heightDp = 800,
            ),
            isSecurityChecked = true,
          )
        }
        assertFailsWith<IllegalArgumentException> {
          adapter.compile(
            UiBuilderGeneratedCompose(
              source = REPRESENTATIVE_CAPABILITY_EXPORT,
              composableName = "JetcasterDiscoverExpanded",
              catalog = "",
              widthDp = 1280,
              heightDp = 800,
            ),
            isSecurityChecked = true,
          )
        }
      }
    }
}

private val REPRESENTATIVE_CAPABILITY_EXPORT =
  """
  package generated.uibuilder

  import androidx.compose.runtime.Composable

  // Representative of CapabilityComposeCodeExporter output. The complete Jetcaster document
  // uses the same package and top-level composable contract; component calls live in its body.
  @Composable
  fun JetcasterDiscoverExpanded() {
    Unit
  }
  """
    .trimIndent() + "\n"
