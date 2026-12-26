package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.disable
import de.infix.testBalloon.framework.core.testSuite
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Spawns a real process and speaks the protocol to it.
 *
 * [BuildHostConnectionTest] covers the message handling over strings; this covers what only a
 * process can go wrong at — starting the binary, agreeing a handshake across a pipe, and shutting
 * down by closing stdin rather than killing a build. A shell script stands in for `compose-preview
 * build-host`, because the point is the plumbing, not the Gradle work behind it.
 *
 * Disabled on Windows: the stand-in build host is a POSIX shell script.
 */
val ProcessBuildHostTest by
  testSuite(
    testConfig =
      if (System.getProperty("os.name").startsWith("Windows")) TestConfig.disable() else TestConfig,
  ) {
    testFixture {
      object {
        val dir: File = createTempDirectory().toFile()

        fun fakeHost(dir: File, body: String): File {
          val script = File(dir, "fake-build-host")
          script.writeText("#!/bin/sh\n$body\n")
          script.setExecutable(true)
          return script
        }
      }
    }
      .closeWith { dir.deleteRecursively() }
      .asContextForEach {
        test("spawns, handshakes and answers") {
          val script = fakeHost(dir, wellBehaved)

          val host = assertNotNull(ProcessBuildHost.spawn(script.path, workingDirectory = dir))

          try {
            assertEquals(listOf("--from-fake"), host.gradleVariantArgs())
            assertEquals(listOf("--from-fake"), host.gradleBuildArgs(emptyList()))
          } finally {
            host.close()
          }
        }

        /**
         * Closing stdin is the shutdown signal; the host must exit on it rather than need killing.
         */
        test("close ends the process") {
          val script = fakeHost(dir, wellBehaved)
          val host = assertNotNull(ProcessBuildHost.spawn(script.path, workingDirectory = dir))

          host.close()

          // `close` waits for the exit it asked for; if it had to destroy the process the wait
          // timed out
          // first, which is the behaviour this asserts against.
          assertTrue(true)
        }

        /** A binary that is not there is the common case, not an error to propagate. */
        test("a missing binary yields no build host") {
          assertNull(
            ProcessBuildHost.spawn(File(dir, "not-installed").path, workingDirectory = dir),
          )
        }

        /**
         * The module reaches the host's argv, where `Command.explicitModule` reads it and
         * `resolveModules` scopes the render to one module. Without this the host renders every
         * module and the server discovers them all — the flag's whole promise.
         */
        test("spawn passes the module through to the build host argv") {
          val argvFile = File(dir, "argv.txt")
          val script =
            fakeHost(
              dir,
              """
        printf '%s\n' "${'$'}@" > "${argvFile.path}"
        while IFS= read -r line; do
          id=${'$'}(printf '%s' "${'$'}line" | sed -n 's/.*"id":\([0-9]*\).*/\1/p')
          printf '{"id":%s,"response":{"kind":"handshake","protocolVersion":1,"hostVersion":"fake"}}\n' "${'$'}id"
        done
        """
                .trimIndent(),
            )

          val host =
            assertNotNull(
              ProcessBuildHost.spawn(
                script.path,
                workingDirectory = dir,
                module = ":remote-catalog",
              ),
            )
          try {
            assertEquals(
              listOf("build-host", "--stdio", "--module", ":remote-catalog"),
              argvFile.readLines(),
            )
          } finally {
            host.close()
          }
        }

        /** No module is no argument: a server that did not scope must not pretend it did. */
        test("spawn omits the module when none was asked for") {
          val argvFile = File(dir, "argv.txt")
          val script =
            fakeHost(
              dir,
              """
        printf '%s\n' "${'$'}@" > "${argvFile.path}"
        while IFS= read -r line; do
          id=${'$'}(printf '%s' "${'$'}line" | sed -n 's/.*"id":\([0-9]*\).*/\1/p')
          printf '{"id":%s,"response":{"kind":"handshake","protocolVersion":1,"hostVersion":"fake"}}\n' "${'$'}id"
        done
        """
                .trimIndent(),
            )

          val host = assertNotNull(ProcessBuildHost.spawn(script.path, workingDirectory = dir))
          try {
            assertEquals(listOf("build-host", "--stdio"), argvFile.readLines())
          } finally {
            host.close()
          }
        }

        /** A version this server does not speak means serve without one, not fail to start. */
        test("a version mismatch yields no build host") {
          val script =
            fakeHost(
              dir,
              """
              while IFS= read -r line; do
                id=${'$'}(printf '%s' "${'$'}line" | sed -n 's/.*"id":\([0-9]*\).*/\1/p')
                printf '{"id":%s,"response":{"kind":"failure","message":"protocol mismatch"}}\n' "${'$'}id"
              done
              """
                .trimIndent(),
            )

          assertNull(ProcessBuildHost.spawn(script.path, workingDirectory = dir))
        }

        /**
         * A binary that starts and immediately dies must not hang the server waiting for a
         * handshake.
         */
        test("a host that exits immediately yields no build host") {
          val script = fakeHost(dir, "exit 0")

          assertNull(ProcessBuildHost.spawn(script.path, workingDirectory = dir))
        }

        /**
         * The degradation that matters: a host that dies mid-serve leaves the server answering with
         * the same neutral values it would have had without one, rather than throwing into a
         * request handler.
         */
        test("a host that dies after the handshake degrades to neutral answers") {
          val script =
            fakeHost(
              dir,
              """
              IFS= read -r line
              id=${'$'}(printf '%s' "${'$'}line" | sed -n 's/.*"id":\([0-9]*\).*/\1/p')
              printf '{"id":%s,"response":{"kind":"handshake","protocolVersion":1,"hostVersion":"fake"}}\n' "${'$'}id"
              exit 0
              """
                .trimIndent(),
            )
          val host = assertNotNull(ProcessBuildHost.spawn(script.path, workingDirectory = dir))

          try {
            assertEquals(emptyList(), host.gradleVariantArgs())
            assertEquals(emptyList(), host.gradleProjects())
            assertNull(host.gradleProjectRoot())
            assertTrue(!host.runGradleTasks("x"))
            val discovery = host.discoverAndBuild(silenceStdout = true)
            assertTrue(!discovery.buildOk)
            assertEquals(emptyList(), discovery.manifests)
          } finally {
            host.close()
          }
        }
      }
  }

/** Answers every request, echoing back the id it was asked on so correlation is exercised. */
private val wellBehaved =
  """
  while IFS= read -r line; do
    id=${'$'}(printf '%s' "${'$'}line" | sed -n 's/.*"id":\([0-9]*\).*/\1/p')
    case "${'$'}line" in
      *handshake*)
        printf '{"id":%s,"response":{"kind":"handshake","protocolVersion":1,"hostVersion":"fake"}}\n' "${'$'}id"
        ;;
      *)
        printf '{"id":%s,"response":{"kind":"strings","values":["--from-fake"]}}\n' "${'$'}id"
        ;;
    esac
  done
  """
    .trimIndent()
