package ee.schimke.composeai.simulator.service

import java.io.File
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** The service's configuration fails closed: what it was not told, it does not do. */
class SimulatorServiceConfigTest {

  @TempDir lateinit var dir: Path

  private val token = "t".repeat(SimulatorServiceConfig.MIN_ADMIN_TOKEN_CHARS)

  private fun config(vararg env: Pair<String, String>) =
    SimulatorServiceConfig.fromEnv(mapOf(*env), defaultStateDir = { dir.toFile() })

  private fun refused(vararg env: Pair<String, String>): String =
    assertFailsWith<IllegalArgumentException> { config(*env) }.message!!

  @Test
  fun `the defaults are a jailed simulator with no network and no sign-in`() {
    val c = config("SIM_ADMIN_TOKEN" to token)
    assertTrue(c.sandboxed)
    assertNull(c.allowHosts, "no network at all")
    assertNull(c.github, "only the operator, and embeds")
    assertEquals(8080, c.port)
    assertEquals(dir.toFile(), c.stateDir)
    assertTrue(token !in c.toString(), "the token is never printed")
  }

  @Test
  fun `no admin token, or a short one, is refused`() {
    assertTrue("SIM_ADMIN_TOKEN" in refused())
    assertTrue("at least" in refused("SIM_ADMIN_TOKEN" to "short"))
  }

  @Test
  fun `the admin token may come from a file, out of the environment`() {
    val file = File(dir.toFile(), "admin").apply { writeText("$token\n") }
    assertEquals(token, config("SIM_ADMIN_TOKEN_FILE" to file.path).adminToken)
  }

  @Test
  fun `running apps unsandboxed takes saying so twice`() {
    assertTrue(
      "SIM_ALLOW_UNSANDBOXED" in refused("SIM_ADMIN_TOKEN" to token, "SIM_SANDBOX" to "none"),
    )
    val c =
      config("SIM_ADMIN_TOKEN" to token, "SIM_SANDBOX" to "none", "SIM_ALLOW_UNSANDBOXED" to "1")
    assertTrue(!c.sandboxed)
    refused("SIM_ADMIN_TOKEN" to token, "SIM_SANDBOX" to "unshare")
  }

  @Test
  fun `a proxy network names its hosts, never every host`() {
    assertTrue("SIM_ALLOW_HOSTS" in refused("SIM_ADMIN_TOKEN" to token, "SIM_NETWORK" to "proxy"))
    assertEquals(
      setOf("api.example.com", "cdn.example.com"),
      config(
          "SIM_ADMIN_TOKEN" to token,
          "SIM_NETWORK" to "proxy",
          "SIM_ALLOW_HOSTS" to "API.example.com, cdn.example.com",
        )
        .allowHosts,
    )
    refused(
      "SIM_ADMIN_TOKEN" to token,
      "SIM_NETWORK" to "proxy",
      "SIM_ALLOW_HOSTS" to "http://x.example.com/",
    )
    refused("SIM_ADMIN_TOKEN" to token, "SIM_ALLOW_HOSTS" to "api.example.com")
  }

  @Test
  fun `sign-in needs its own secrets and host-only cookies`() {
    assertTrue(
      "SIM_GITHUB_COOKIE_SECRET" in
        refused(
          "SIM_ADMIN_TOKEN" to token,
          "SIM_GITHUB_CLIENT_ID" to "id",
          "SIM_GITHUB_CLIENT_SECRET" to "secret",
          "SIM_GITHUB_REPOSITORY" to "owner/repo",
        ),
    )
    val github =
      config(
          "SIM_ADMIN_TOKEN" to token,
          "SIM_GITHUB_CLIENT_ID" to "id",
          "SIM_GITHUB_CLIENT_SECRET" to "secret",
          "SIM_GITHUB_COOKIE_SECRET" to "c".repeat(40),
          "SIM_GITHUB_REPOSITORY" to "owner/repo",
          "SIM_PUBLIC_URL" to "https://sim.coo.ee",
          "SIM_GITHUB_ALLOWED_USERS" to "someone",
        )
        .github!!
    assertNull(github.cookieDomain, "never a cookie another host shares")
    assertEquals("https://sim.coo.ee", github.callbackBaseUrl)
  }

  private val signIn =
    arrayOf(
      "SIM_ADMIN_TOKEN" to token,
      "SIM_GITHUB_CLIENT_ID" to "id",
      "SIM_GITHUB_CLIENT_SECRET" to "secret",
      "SIM_GITHUB_COOKIE_SECRET" to "c".repeat(40),
      "SIM_GITHUB_REPOSITORY" to "owner/repo",
    )

  @Test
  fun `sign-in by allowlist needs a list, since an empty one admits every account`() {
    assertTrue("SIM_GITHUB_ALLOWED_USERS" in refused(*signIn))
    assertTrue("SIM_GITHUB_ALLOWED_USERS" in refused(*signIn, "SIM_GITHUB_ACCESS" to "allowlist"))
    val byOrg = config(*signIn, "SIM_GITHUB_ALLOWED_ORGS" to "some-org")
    assertFalse(byOrg.requireRepositoryAccess)
  }

  @Test
  fun `sign-in by repository access needs no list, and is the only other mode`() {
    val config = config(*signIn, "SIM_GITHUB_ACCESS" to "repository")
    assertTrue(config.requireRepositoryAccess)
    assertTrue(config.github!!.allowedUsers.isEmpty())
    assertTrue("allowlist or repository" in refused(*signIn, "SIM_GITHUB_ACCESS" to "anyone"))
    assertFalse(
      config("SIM_ADMIN_TOKEN" to token, "SIM_GITHUB_ACCESS" to "repository")
        .requireRepositoryAccess,
      "without sign-in there is no repository to ask about",
    )
  }
}
