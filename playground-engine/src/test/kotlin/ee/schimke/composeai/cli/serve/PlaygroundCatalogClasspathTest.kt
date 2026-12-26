package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.bundle.BundleReader
import ee.schimke.composeai.bundle.coordinates.CoordinateResolver
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The pure classpath-assembly half of the catalog liveBundle → playground compile classpath
 * resolver.
 */
val PlaygroundCatalogClasspathTest by testSuite {
  testFixture {
    object {
      val root: File = Files.createTempDirectory("pg-catalog-cp").toFile()
    }
  }
    .asContextForEach {
      test("catalog classes come first, then libs, then resolved jars") {
        val classes = File(root, "classes")
        val embeddedLib = File(root, "app-project.jar")
        val material3 = File(root, "material3.jar")
        val foundation = File(root, "foundation.jar")

        val cp =
          PlaygroundCatalogClasspath.assemble(
            system = "compose-m3",
            classesDir = classes,
            libJars = listOf(embeddedLib),
            resolvedJars = listOf(material3, foundation),
          )

        assertEquals("playground-compose-m3", cp.moduleName)
        assertEquals(
          listOf(classes, embeddedLib, material3, foundation).map { it.absolutePath },
          cp.entries.map { it.toString() },
          "the snippet compiles against the catalog classes first, then its resolved dependencies",
        )
      }

      test("skiko bindings without their native gain this host's runtime at the same version") {
        val bindings = maven("org.jetbrains.skiko", "skiko-awt", "0.150.1")
        val material3 = maven("org.jetbrains.compose.material3", "material3-desktop", "1.12.0")

        val coords =
          PlaygroundCatalogClasspath.withHostSkikoNative(
            listOf(material3, bindings),
            osName = "Linux",
            osArch = "amd64",
          )

        assertEquals(
          listOf(
            material3,
            bindings,
            maven("org.jetbrains.skiko", "skiko-awt-runtime-linux-x64", "0.150.1"),
          ),
          coords,
          "the bindings must travel with their own libskiko, not pair with the sidecar's older one",
        )
      }

      test("a bundle that already carries the native, or no skiko at all, is left alone") {
        val paired =
          listOf(
            maven("org.jetbrains.skiko", "skiko-awt", "0.150.1"),
            maven("org.jetbrains.skiko", "skiko-awt-runtime-linux-arm64", "0.150.1"),
          )
        assertEquals(
          paired,
          PlaygroundCatalogClasspath.withHostSkikoNative(
            paired,
            osName = "Linux",
            osArch = "aarch64",
          ),
        )
        val android = listOf(maven("androidx.compose.material3", "material3", "1.4.0"))
        assertEquals(
          android,
          PlaygroundCatalogClasspath.withHostSkikoNative(
            android,
            osName = "Linux",
            osArch = "amd64",
          ),
        )
      }

      test("a native at another version is replaced, not joined") {
        val coords =
          PlaygroundCatalogClasspath.withHostSkikoNative(
            listOf(
              maven("org.jetbrains.skiko", "skiko-awt", "0.150.1"),
              maven("org.jetbrains.skiko", "skiko-awt-runtime-macos-arm64", "0.144.6"),
              maven("org.jetbrains.skiko", "skiko-awt-runtime-linux-x64", "0.144.6"),
            ),
            osName = "Mac OS X",
            osArch = "aarch64",
          )
        assertEquals(
          listOf(
            maven("org.jetbrains.skiko", "skiko-awt", "0.150.1"),
            // Another host's native is never loaded here, so it is left as the bundle recorded it.
            maven("org.jetbrains.skiko", "skiko-awt-runtime-linux-x64", "0.144.6"),
            maven("org.jetbrains.skiko", "skiko-awt-runtime-macos-arm64", "0.150.1"),
          ),
          coords,
          "the stale host native would be promoted first and loaded ahead of the right one",
        )
      }

      test("a stale host native beside the matching one is dropped") {
        val matching = maven("org.jetbrains.skiko", "skiko-awt-runtime-linux-x64", "0.150.1")
        val coords =
          PlaygroundCatalogClasspath.withHostSkikoNative(
            listOf(
              maven("org.jetbrains.skiko", "skiko-awt", "0.150.1"),
              maven("org.jetbrains.skiko", "skiko-awt-runtime-linux-x64", "0.144.6"),
              matching,
            ),
            osName = "Linux",
            osArch = "amd64",
          )
        assertEquals(listOf(maven("org.jetbrains.skiko", "skiko-awt", "0.150.1"), matching), coords)
      }

      test("a platform skiko publishes no native for gains nothing") {
        val coords = listOf(maven("org.jetbrains.skiko", "skiko-awt", "0.150.1"))
        assertEquals(
          coords,
          PlaygroundCatalogClasspath.withHostSkikoNative(
            coords,
            osName = "SunOS",
            osArch = "sparcv9",
          ),
        )
      }

      test("duplicate jars are collapsed while preserving first-seen order") {
        val classes = File(root, "classes")
        val material3 = File(root, "material3.jar")

        val cp =
          PlaygroundCatalogClasspath.assemble(
            system = "compose-m3",
            classesDir = classes,
            libJars = listOf(material3),
            resolvedJars = listOf(material3, File(root, "runtime.jar")),
          )

        assertEquals(
          listOf(classes, material3, File(root, "runtime.jar")).map { it.absolutePath },
          cp.entries.map { it.toString() },
          "a jar that appears as both an embedded lib and a resolved dep is listed once",
        )
      }

      test("an empty dependency set still yields the catalog classes") {
        val classes = File(root, "classes")
        val cp = PlaygroundCatalogClasspath.assemble("bespoke", classes, emptyList(), emptyList())
        assertEquals(listOf(classes.absolutePath), cp.entries.map { it.toString() })
      }

      test("every coordinate resolving yields the jar list in order") {
        val m3 = File(root, "material3.jar")
        val runtime = File(root, "runtime.jar")
        val resolved =
          PlaygroundCatalogClasspath.requireAllResolved(
            system = "compose-m3",
            resolutions =
              listOf(
                resolution("androidx.compose.material3", "material3", m3),
                resolution("androidx.compose.runtime", "runtime", runtime),
              ),
            onLog = {},
          )
        assertEquals(listOf(m3, runtime), resolved)
      }

      test("an unresolved coordinate makes the mode unavailable rather than a partial classpath") {
        val logs = mutableListOf<String>()
        val resolved =
          PlaygroundCatalogClasspath.requireAllResolved(
            system = "compose-m3",
            resolutions =
              listOf(
                resolution("androidx.compose.material3", "material3", File(root, "material3.jar")),
                resolution("androidx.compose.runtime", "runtime", null), // couldn't be resolved
              ),
            onLog = { logs.add(it) },
          )
        assertNull(resolved, "a missing dependency fails the whole classpath closed")
        assertTrue(
          logs.any { it.contains("unavailable") && it.contains("runtime") },
          "the miss is logged with the offending coordinate: $logs",
        )
      }

      test("the android platform is appended last so a catalog jar still wins") {
        val classes = File(root, "classes")
        val glanceWear = File(root, "glance-wear.jar")
        val androidJar = File(root, "android.jar")

        val cp =
          PlaygroundCatalogClasspath.assemble(
            system = "remote-m3",
            classesDir = classes,
            libJars = emptyList(),
            resolvedJars = listOf(glanceWear),
            platformJars = listOf(androidJar),
          )

        assertEquals(
          listOf(classes, glanceWear, androidJar).map { it.absolutePath },
          cp.entries.map { it.toString() },
          "android.jar is a stubbed bootclasspath, so anything the catalog declares takes precedence",
        )
      }

      test("a classpath with no platform jars is unchanged") {
        val classes = File(root, "classes")
        val skiko = File(root, "skiko.jar")

        assertEquals(
          PlaygroundCatalogClasspath.assemble("compose-m3", classes, emptyList(), listOf(skiko))
            .entries,
          PlaygroundCatalogClasspath.assemble(
              "compose-m3",
              classes,
              emptyList(),
              listOf(skiko),
              platformJars = emptyList(),
            )
            .entries,
          "a desktop bundle resolves exactly the classpath it did before the platform was added",
        )
      }

      // The decision the platform jar turns on. `assemble` above proves where it lands on the
      // classpath; these prove when it is looked for at all — the half that decides whether a
      // `compose-android` snippet naming `android.util.Base64` compiles
      // (yschimke/compose-preview-server#544).
      test("an android bundle carries the platform") {
        val androidJar = File(root, "android.jar")
        val logs = mutableListOf<String>()

        assertEquals(
          listOf(androidJar),
          PlaygroundCatalogClasspath.requiredAndroidPlatformJars(
            system = "remote-m3",
            backend = "android",
            resolveAndroidJar = { androidJar },
            onLog = { logs.add(it) },
          ),
        )
        assertTrue(logs.isEmpty(), "nothing to report when the SDK is where it should be: $logs")
      }

      test("a desktop bundle never looks for an SDK") {
        var asked = false

        listOf("desktop", null).forEach { backend ->
          assertEquals(
            emptyList(),
            PlaygroundCatalogClasspath.requiredAndroidPlatformJars(
              system = "compose-m3",
              backend = backend,
              resolveAndroidJar = {
                asked = true
                File(root, "android.jar")
              },
              onLog = {},
            ),
            "a $backend bundle resolves the classpath it always did",
          )
        }
        assertFalse(asked, "a CMP catalog must not be taken down by a missing Android SDK")
      }

      test("a missing SDK makes an android catalog unavailable") {
        val logs = mutableListOf<String>()

        assertNull(
          PlaygroundCatalogClasspath.requiredAndroidPlatformJars(
            system = "remote-m3",
            backend = "android",
            resolveAndroidJar = { null },
            onLog = { logs.add(it) },
          ),
          "an Android catalog must not compile against a partial classpath",
        )
        assertTrue(
          logs.single().let { "android.jar" in it && "ANDROID_HOME" in it && "unavailable" in it },
          "the miss names what is absent, how to supply it, and the resulting mode state: $logs",
        )
      }
    }
}

private fun maven(group: String, artifact: String, version: String) =
  BundleReader.ClasspathEntry.Maven(group, artifact, version, type = "jar", sha256 = null)

private fun maven(group: String, artifact: String) =
  BundleReader.ClasspathEntry.Maven(group, artifact, "1.0", "jar")

private fun resolution(group: String, artifact: String, file: File?) =
  CoordinateResolver.Resolution(maven(group, artifact), file, verified = true, mismatch = false)
