package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.agentgrants.AgentGrantScope
import ee.schimke.composeai.uibuilder.protocol.ExportFormatV1
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The whole `design` surface as a pure function of argv and the environment — no socket, no disk.
 *
 * The point of pinning it here is the same as [ServerCommandsTest]'s: a command anyone can discover
 * is a command whose defaults must not drift silently, and every one of these defaults is a promise
 * to a shell script somebody has already written.
 */
val DesignCommandTest by testSuite {
  testFixture {
    object {
      val noEnvironment: (String) -> String? = { null }

      fun run(vararg args: String, env: (String) -> String? = noEnvironment) =
        assertIs<DesignCommand.Parsed.Run>(DesignCommand.parse(args.toList(), env)).options

      fun invalid(vararg args: String) =
        assertIs<DesignCommand.Parsed.Invalid>(DesignCommand.parse(args.toList(), noEnvironment))
          .message
    }
  }
    .asContextForEach {
      test("no verb prints usage rather than failing") {
        assertEquals(DesignCommand.Parsed.Help, DesignCommand.parse(emptyList(), noEnvironment))
        assertEquals(
          DesignCommand.Parsed.Help,
          DesignCommand.parse(listOf("--help"), noEnvironment),
        )
        assertEquals(
          DesignCommand.Parsed.Help,
          DesignCommand.parse(listOf("render", "-h"), noEnvironment),
        )
      }

      test("render defaults to a PNG file named after the design") {
        val options = run("render", "spotify-wear-widget")
        assertEquals(DesignCommand.RENDER, options.verb)
        assertEquals("spotify-wear-widget", options.designId)
        assertEquals(ExportFormatV1.PNG, options.format)
        assertEquals("spotify-wear-widget.png", options.destination)
        assertNull(options.revision)
      }

      /** Bytes are not sprayed at a terminal, but text is: a pipe is the obvious use for both. */
      test("text verbs default to stdout and pictures default to a file") {
        assertEquals(DesignCommand.STDOUT, run("get", "widget").destination)
        assertEquals(DesignCommand.STDOUT, run("list").destination)
        assertEquals(DesignCommand.STDOUT, run("export", "widget").destination)
        assertEquals("widget.svg", run("render", "widget", "--format", "svg").destination)
      }

      test("an explicit out wins over every default") {
        assertEquals("cover.png", run("render", "w", "--out", "cover.png").destination)
        assertEquals("Widget.kt", run("export", "w", "-o", "Widget.kt").destination)
        assertEquals(DesignCommand.STDOUT, run("render", "w", "--out", "-").destination)
      }

      test("a revision pins and an absent one means the current committed revision") {
        assertEquals(7L, run("render", "w", "--revision", "7").revision)
        assertNull(run("render", "w").revision)
        assertTrue(invalid("render", "w", "--revision", "later").contains("non-negative"))
      }

      /**
       * The two capability checks the server makes are separate on purpose, so the command asks for
       * the one it needs rather than for everything it might ever need.
       */
      test("each verb asks for the least it needs") {
        assertEquals(listOf(AgentGrantCapability.UI_BUILDER_READ), run("list").capabilities)
        assertEquals(listOf(AgentGrantCapability.UI_BUILDER_READ), run("get", "w").capabilities)
        assertEquals(
          listOf(AgentGrantCapability.UI_BUILDER_EXPORT),
          run("export", "w").capabilities,
        )
        assertEquals(
          listOf(AgentGrantCapability.UI_BUILDER_EXPORT),
          run("render", "w").capabilities,
        )
        // A made-to-order render is not a published preview.
        assertEquals(AgentGrantScope.LIVE, run("render", "w").scope)
        assertEquals(AgentGrantScope.PREVIEW, run("get", "w").scope)
      }

      test("the server defaults locally and is overridable by flag and by environment") {
        assertEquals(DesignCommand.defaultServer(), run("list").server)
        assertEquals(
          "https://preview.coo.ee",
          run(
              "list",
              env = { if (it == DesignCommand.SERVER_ENV) "https://preview.coo.ee" else null },
            )
            .server,
        )
        assertEquals(
          "https://elsewhere.example",
          run(
              "list",
              "--server",
              "https://elsewhere.example",
              env = { if (it == DesignCommand.SERVER_ENV) "https://preview.coo.ee" else null },
            )
            .server,
        )
      }

      /**
       * Two names for one grant existed before this command — the header's own and the one
       * `design-sync.mjs` reads — and reconciling them beat inventing a third. The header's name
       * wins; the older one still works.
       */
      test("the token comes from either environment name, header spelling first") {
        assertNull(DesignCommand.token(noEnvironment))
        assertEquals(
          "legacy",
          DesignCommand.token { if (it == DesignCommand.LEGACY_TOKEN_ENV) "legacy" else null },
        )
        assertEquals(
          "primary",
          DesignCommand.token {
            when (it) {
              DesignCommand.TOKEN_ENV -> "primary"
              DesignCommand.LEGACY_TOKEN_ENV -> "legacy"
              else -> null
            }
          },
        )
      }

      /** A `--token` flag would put the credential in a shell history; the refusal says why. */
      test("there is no token flag and the message explains itself") {
        val message = invalid("render", "w", "--token", "abc")
        assertTrue(message.contains("shell history"), message)
        assertTrue(message.contains(DesignCommand.TOKEN_ENV), message)
      }

      test("view writes the canvas beside a render and carries its own flags") {
        val options =
          run(
            "view",
            "w",
            "--select",
            "a,b",
            "--select",
            "c",
            "--include",
            "selection,bounds",
            "--viewport",
            "800x600",
            "--renderer",
            "native",
          )
        assertEquals(DesignCommand.VIEW, options.verb)
        assertEquals("w.view.png", options.destination)
        assertNull(options.format)
        assertEquals(listOf("a", "b", "c"), options.selection)
        assertEquals(listOf("selection", "bounds"), options.include)
        assertEquals(800 to 600, options.viewport)
        // Looking is reading; the native frame compiles the design, which is an export.
        assertEquals(
          listOf(AgentGrantCapability.UI_BUILDER_READ, AgentGrantCapability.UI_BUILDER_EXPORT),
          options.capabilities,
        )
        assertEquals(listOf(AgentGrantCapability.UI_BUILDER_READ), run("view", "w").capabilities)
        assertNull(run("view", "w").include)

        assertTrue(invalid("view").contains("design id is required"))
        assertTrue(invalid("view", "w", "--include", "grid").contains("grid"))
        assertTrue(invalid("view", "w", "--viewport", "wide").contains("<width>x<height>"))
        assertTrue(invalid("view", "w", "--renderer", "wasm").contains("wasm"))
        assertTrue(invalid("view", "w", "--format", "png").contains("render and export only"))
        assertTrue(invalid("render", "w", "--select", "a").contains("apply to view only"))
        assertTrue(invalid("view", "w", "--local").contains("--local applies to"))
      }

      test("a verb that needs a design id says so") {
        assertTrue(invalid("render").contains("design id is required"))
        assertTrue(invalid("get").contains("design id is required"))
        assertTrue(invalid("list", "widget").contains("takes no design id"))
      }

      test("formats are checked against the verb") {
        assertEquals(ExportFormatV1.COMPOSE, run("export", "w").format)
        assertTrue(
          invalid("render", "w", "--format", "compose").contains("--format must be one of"),
        )
        assertTrue(invalid("export", "w", "--format", "png").contains("--format must be one of"))
        assertTrue(invalid("get", "w", "--format", "png").contains("render and export only"))
      }

      test("unknown verbs and flags are refused by name") {
        assertTrue(invalid("apply", "w").contains("unknown verb 'apply'"))
        assertTrue(invalid("render", "w", "--pretty").contains("unknown option '--pretty'"))
        assertTrue(invalid("render", "w", "--out").contains("needs a value"))
      }

      test("authorising is the default and can be turned off for CI") {
        assertTrue(run("render", "w").authorize)
        assertTrue(!run("render", "w", "--no-authorize").authorize)
      }

      test("status is bounded non-authorising and takes workspace output modes") {
        val options = run("status", "--workspace", "/work", "--summary")
        assertEquals(DesignCommand.STATUS, options.verb)
        assertEquals("/work", options.workspace)
        assertTrue(options.summary)
        assertTrue(!options.authorize)
        assertEquals(5L, options.timeoutSeconds)
        assertEquals(3L, run("status", "--timeout", "3", "--json").timeoutSeconds)
        assertTrue(invalid("status", "design-id").contains("takes no design id"))
        assertTrue(invalid("status", "--json", "--summary").contains("mutually exclusive"))
        assertTrue(invalid("list", "--json").contains("apply to status only"))
      }

      /** `design` is reachable from the binary's front door, and it is not a serving command. */
      test("the binary routes design to a client invocation") {
        assertEquals(
          ServerCommands.Invocation.Client(ServerCommands.DESIGN, listOf("render", "widget")),
          ServerCommands.parse(listOf("design", "render", "widget")),
        )
        assertEquals(
          ServerCommands.Invocation.Help(ServerCommands.DESIGN),
          ServerCommands.parse(listOf("help", "design")),
        )
        assertTrue(ServerCommands.commandListing().contains("design"))
      }

      test("reference attaches a file or clears, and asks for write") {
        val attach =
          run("reference", "home", "--attach", "mock@2x.png", "--source-url", "https://x.test/f")
        assertEquals("mock@2x.png", attach.attach)
        assertEquals(DesignCommand.STDOUT, attach.destination)
        assertEquals(
          listOf(ee.schimke.composeai.agentgrants.AgentGrantCapability.UI_BUILDER_WRITE),
          attach.capabilities,
        )
        assertEquals(2.0, run("reference", "home", "--attach", "a.png", "--density", "2").density)
        assertEquals(true, run("reference", "home", "--clear").clear)
        invalid("reference", "home")
        invalid("reference", "home", "--attach", "a.png", "--clear")
        invalid("reference", "home", "--attach", "a.png", "--density", "0")
        invalid("view", "home", "--attach", "a.png")
      }

      test("compare matching layers measures the native render, so it asks for export too") {
        val compare = run("compare", "home", "--node", "title,card", "--fit", "actual")
        assertEquals(listOf("title", "card"), compare.nodes)
        assertEquals("actual", compare.fit)
        assertTrue(
          ee.schimke.composeai.agentgrants.AgentGrantCapability.UI_BUILDER_EXPORT in
            compare.capabilities,
        )
        val differencesOnly = run("compare", "home", "--renderer", "export")
        assertEquals(
          listOf(ee.schimke.composeai.agentgrants.AgentGrantCapability.UI_BUILDER_READ),
          differencesOnly.capabilities,
        )
        assertEquals(false, run("compare", "home", "--node", "t", "--no-differences").differences)
        invalid("compare", "home", "--fit", "stretch")
        invalid("compare", "home", "--select", "title")
        invalid("view", "home", "--node", "title")
      }
    }
}
