package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.daemon.client.DaemonClientFactory
import ee.schimke.composeai.daemon.client.WorkspaceId
import ee.schimke.composeai.daemon.protocol.DaemonLaunchDescriptor
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

val ServeSpareSandboxesTest by testSuite {
  test("no budget or no worker slot means no pool") {
    assertNull(ServeSpareSandboxes.config(maxSpares = 0, sandboxCount = 3))
    assertNull(ServeSpareSandboxes.config(maxSpares = -1, sandboxCount = 3))
    // A single-sandbox daemon has no worker slot to adopt into.
    assertNull(ServeSpareSandboxes.config(maxSpares = 4, sandboxCount = 1))
    assertNull(ServeSpareSandboxes.forBudget(maxSpares = 0, sandboxCount = 3, log = {}))
  }

  test("one signature keeps a daemon's worth of workers warm, within the budget") {
    // The image's shape: three sandboxes per daemon, so two workers to adopt.
    val config = ServeSpareSandboxes.config(maxSpares = 4, sandboxCount = 3)!!
    assertEquals(4, config.maxSpares)
    assertEquals(2, config.perSignature)
    // A budget smaller than a daemon's worker count is honoured as the cap.
    assertEquals(1, ServeSpareSandboxes.config(maxSpares = 1, sandboxCount = 3)!!.perSignature)
  }

  test("a pool for a budget closes cleanly without ever launching") {
    val lines = mutableListOf<String>()
    val spares = ServeSpareSandboxes.forBudget(maxSpares = 2, sandboxCount = 3, log = lines::add)!!
    val snapshot = spares.snapshot()
    assertEquals(0, snapshot.warm)
    assertEquals(0, snapshot.booting)
    assertEquals(
      listOf("keeping up to 2 warm Android sandbox worker(s), 2 per daemon classpath"),
      lines,
    )
    spares.close()
  }

  test("a jailed daemon never takes spares it cannot reach") {
    val launches = mutableListOf<String>()
    fun recording(name: String) = DaemonClientFactory { _, _ ->
      launches += name
      error("not launched")
    }
    val clients = ServeSpareSandboxes.routeByReach(recording("pooled"), recording("cold"))
    fun spawn(jailCommand: List<String>) {
      val descriptor =
        DaemonLaunchDescriptor.Builder(
            schemaVersion = 2,
            modulePath = ":catalog",
            variant = "android",
            enabled = true,
            mainClass = "Main",
            classpath = emptyList(),
            jvmArgs = emptyList(),
            systemProperties = emptyMap(),
            workingDirectory = "/tmp",
            manifestPath = "/tmp/previews.json",
          )
          .also { it.jailCommand = jailCommand }
          .build()
      assertFailsWith<IllegalStateException> { clients.spawn(WorkspaceId("w"), descriptor) }
    }

    spawn(emptyList())
    spawn(listOf("render-run", "exec"))
    assertEquals(listOf("pooled", "cold"), launches)
  }
}
