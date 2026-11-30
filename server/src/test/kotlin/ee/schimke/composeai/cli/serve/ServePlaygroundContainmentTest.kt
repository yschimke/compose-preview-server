package ee.schimke.composeai.cli.serve

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServePlaygroundContainmentTest {

  private val none = PlaygroundSandbox.parseProfile(null).getOrThrow()
  private val bwrap = PlaygroundSandbox.parseProfile("bwrap").getOrThrow()
  private val contained =
    PlaygroundSandboxProbe.Report(
      ran = true,
      egressBlocked = true,
      filesystemContained = true,
      processIsolated = true,
      workDirWritable = true,
    )

  @Test
  fun `a token-gated host keeps its posture whatever the jail did`() {
    assertNull(ServePlaygroundContainment.refusal(isPublic = false, none, probe = null))
    assertNull(
      ServePlaygroundContainment.refusal(
        isPublic = false,
        bwrap,
        PlaygroundSandboxProbe.Report(ran = false, detail = "bwrap: not found"),
      ),
    )
  }

  @Test
  fun `a public host with no sandbox is refused`() {
    val reason = assertNotNull(ServePlaygroundContainment.refusal(isPublic = true, none, null))
    assertTrue("no sandbox configured" in reason, reason)
  }

  @Test
  fun `a public host whose jail cannot launch is refused, not dropped`() {
    val reason =
      assertNotNull(
        ServePlaygroundContainment.refusal(
          isPublic = true,
          bwrap,
          PlaygroundSandboxProbe.Report(ran = false, detail = "bwrap: setting up uid map: denied"),
        ),
      )
    assertTrue("could not launch" in reason && "uid map" in reason, reason)
    assertTrue("never falls back to running uncontained" in reason, reason)
  }

  @Test
  fun `a public host whose jail leaks is refused`() {
    val reason =
      assertNotNull(
        ServePlaygroundContainment.refusal(
          isPublic = true,
          bwrap,
          contained.copy(egressBlocked = false),
        ),
      )
    assertTrue("outbound network" in reason, reason)
  }

  @Test
  fun `a public host whose jail proved containment serves`() {
    assertNull(ServePlaygroundContainment.refusal(isPublic = true, bwrap, contained))
  }
}
