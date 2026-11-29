import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.tasks.bundling.Compression
import org.gradle.api.tasks.bundling.Tar

// `:simulator-service` — the Robolectric Android simulator as a service of its own (`sim.coo.ee`):
// operator-registered apps (and, later, published builds) run as phone, watch or paired sessions,
// streamed to a browser and driven over REST, in `simulator-launch`'s sandbox.
//
// Split out of `:server` because what it runs is other people's code: it shares no process, no
// volume and no secret with the preview server, and depends only on `:serve-auth` (sign-in and
// agent grants) and android-simulator's `simulator-launch`. `checkSimulatorServiceBoundary` keeps
// it
// that way.
plugins {
  application
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ktfmt)
}

group = "ee.schimke.composeai"

// The release's version (`PLUGIN_VERSION`, set by the release workflow), as `:server` does: the
// distribution sim.coo.ee's guest image installs is named for it.
version =
  providers.environmentVariable("PLUGIN_VERSION").orNull
    ?: run {
      val manifest = rootDir.resolve(".release-please-manifest.json").readText()
      val current = Regex(""""\.":\s*"([^"]+)"""").find(manifest)!!.groupValues[1]
      val (major, minor, patch) = current.split(".").map { it.toInt() }
      "$major.$minor.${patch + 1}-SNAPSHOT"
    }

kotlin { jvmToolchain(libs.versions.java.server.get().toInt()) }

ktfmt { googleStyle() }

application {
  mainClass.set("ee.schimke.composeai.simulator.service.SimulatorServiceMainKt")
  applicationName = "simulator-service"
}

dependencies {
  implementation(project(":serve-auth"))
  implementation(libs.android.simulator.launch)
  implementation(libs.composeai.common.io)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.ktor.server.core)
  implementation(libs.ktor.server.cio)
  implementation(libs.ktor.server.websockets)

  testImplementation(kotlin("test"))
  testImplementation(libs.okhttp)
  testImplementation(libs.ktor.server.test.host)
}

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
  // The end-to-end test runs real simulators from a distribution named here; absent, it skips.
  System.getenv("SIMULATOR_E2E_DIR")?.let { environment("SIMULATOR_E2E_DIR", it) }
}

/**
 * Keeps `:simulator-service` free of `:server` and everything that renders: the preview server, the
 * playground's compiler, the UI builder, the daemons. What it runs is untrusted, so what it carries
 * should be little more than the simulator launcher, Ktor and sign-in.
 */
abstract class CheckSimulatorServiceBoundary : DefaultTask() {
  @get:Input abstract val resolvedComponents: SetProperty<String>

  @get:Input abstract val forbiddenPrefixes: ListProperty<String>

  @TaskAction
  fun check() {
    val hits =
      resolvedComponents
        .get()
        .filter { component -> forbiddenPrefixes.get().any { component.startsWith(it) } }
        .sorted()
    check(hits.isEmpty()) {
      ":simulator-service must stay free of :server, :playground-engine, :watchface-*, the UI " +
        "builder and renderer/daemon implementations. Found on runtimeClasspath: " +
        hits.joinToString(", ")
    }
  }
}

val checkSimulatorServiceBoundary =
  tasks.register<CheckSimulatorServiceBoundary>("checkSimulatorServiceBoundary") {
    resolvedComponents.set(
      configurations.named("runtimeClasspath").map { classpath ->
        classpath.incoming.resolutionResult.allComponents
          .mapNotNull {
            when (val id = it.id) {
              is ProjectComponentIdentifier -> id.projectPath
              is ModuleComponentIdentifier -> "${id.group}:${id.module}"
              else -> null
            }
          }
          .toSet()
      },
    )
    forbiddenPrefixes.set(
      listOf(
        ":server",
        ":playground-engine",
        ":watchface-",
        ":ui-builder",
        ":usage-source-psi",
        "ee.schimke.composeai:render-",
        "ee.schimke.composeai:renderer-",
        "ee.schimke.composeai:daemon-",
        "ee.schimke.composeai:compose-preview-ui-builder",
        "ee.schimke.composeai:livery",
      ),
    )
  }

tasks.named("check") { dependsOn(checkSimulatorServiceBoundary) }

tasks.named<Tar>("distTar") {
  compression = Compression.GZIP
  archiveExtension.set("tar.gz")
}
