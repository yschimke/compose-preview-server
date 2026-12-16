package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.agentgrants.AgentGrantProtocol
import ee.schimke.composeai.agentgrants.AgentGrantScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The scope lattice, the CSRF seal, and the small pure helpers the approval page is built on. */
class ServeAgentGrantsTest {

  // ------------------------------------------------------------------ scopes

  @Test
  fun `scopes imply everything below them and nothing above`() {
    assertTrue(AgentGrantScope.PLAYGROUND.implies(AgentGrantScope.PREVIEW))
    assertTrue(AgentGrantScope.LIVE.implies(AgentGrantScope.PREVIEW))
    assertTrue(AgentGrantScope.PREVIEW.implies(AgentGrantScope.PREVIEW))
    assertFalse(AgentGrantScope.PREVIEW.implies(AgentGrantScope.LIVE))
    assertFalse(AgentGrantScope.LIVE.implies(AgentGrantScope.PLAYGROUND))
  }

  @Test
  fun `a scope list resolves to its highest rung`() {
    assertEquals(AgentGrantScope.LIVE, AgentGrantScope.parseHighest("preview,live"))
    assertEquals(AgentGrantScope.LIVE, AgentGrantScope.parseHighest("live"))
    assertEquals(
      AgentGrantScope.PLAYGROUND,
      AgentGrantScope.parseHighest("preview playground"),
    )
    assertNull(AgentGrantScope.parseHighest(null))
    assertNull(AgentGrantScope.parseHighest("   "))
  }

  @Test
  fun `a typo in the scope list fails loudly instead of silently narrowing`() {
    val e =
      assertFailsWith<IllegalArgumentException> { AgentGrantScope.parseHighest("preview,liev") }
    assertTrue(e.message!!.contains("liev"))
  }

  @Test
  fun `playground is not in the default ceiling`() {
    assertEquals(AgentGrantScope.LIVE, AgentGrantScope.DEFAULT_MAX)
    assertFalse(AgentGrantScope.DEFAULT_MAX.implies(AgentGrantScope.PLAYGROUND))
  }

  // ---------------------------------------------------------------- approver

  @Test
  fun `an approver without repository access cannot pass playground on`() {
    val approver =
      ServeAgentGrants.Approver.github(
        login = "outsider",
        repositoryAccess = false,
        storeCeiling = AgentGrantScope.PLAYGROUND,
      )
    assertEquals(AgentGrantScope.LIVE, approver.ceiling)
    assertEquals(
      listOf("preview", "live"),
      ServeAgentGrants.selectableScopes(
          AgentGrantScope.PLAYGROUND,
          approver,
          AgentGrantScope.PLAYGROUND,
        )
        .map { it.wire },
    )
  }

  @Test
  fun `an approver with repository access may pass playground on`() {
    val approver =
      ServeAgentGrants.Approver.github(
        login = "maintainer",
        repositoryAccess = true,
        storeCeiling = AgentGrantScope.PLAYGROUND,
      )
    assertEquals(AgentGrantScope.PLAYGROUND, approver.ceiling)
    assertEquals("@maintainer", approver.name)
  }

  @Test
  fun `an open UI builder lets any approver pass on the UI builder's capabilities and nothing else`() {
    val approver =
      ServeAgentGrants.Approver.github(
        login = "outsider",
        repositoryAccess = false,
        storeCeiling = AgentGrantScope.PLAYGROUND,
        storeCapabilities =
          setOf(
            AgentGrantCapability.IMAGES,
            AgentGrantCapability.UI_BUILDER_READ,
            AgentGrantCapability.UI_BUILDER_WRITE,
            AgentGrantCapability.UI_BUILDER_EXPORT,
            AgentGrantCapability.UI_BUILDER_DESTRUCTIVE,
            AgentGrantCapability.UI_BUILDER_PUBLISH,
            AgentGrantCapability.UI_BUILDER_REPAIR,
          ),
        opensUiBuilder = true,
      )
    assertEquals(ServeAgentGrants.UI_BUILDER_CAPABILITIES, approver.capabilityCeiling)
    // The scope rungs still ask about the repository: the playground stays out of reach.
    assertEquals(AgentGrantScope.LIVE, approver.ceiling)
  }

  @Test
  fun `ui-builder-publish is offered only where the operator allows it, and the page says what it does`() {
    val withPublish =
      ServeAgentGrants.Approver.github(
        login = "owner",
        repositoryAccess = false,
        storeCeiling = AgentGrantScope.LIVE,
        storeCapabilities = ServeAgentGrants.UI_BUILDER_CAPABILITIES,
        opensUiBuilder = true,
      )
    assertTrue(AgentGrantCapability.UI_BUILDER_PUBLISH in withPublish.capabilityCeiling)
    // An operator who leaves it out of --agent-grant-capabilities: no approver can pass it on.
    val without =
      ServeAgentGrants.Approver.github(
        login = "owner",
        repositoryAccess = true,
        storeCeiling = AgentGrantScope.LIVE,
        storeCapabilities =
          ServeAgentGrants.UI_BUILDER_CAPABILITIES - AgentGrantCapability.UI_BUILDER_PUBLISH,
      )
    assertFalse(AgentGrantCapability.UI_BUILDER_PUBLISH in without.capabilityCeiling)
    val page =
      ServeWeb.agentGrantApprovalPage(
        requestId = "r",
        userCode = "KX7M-9QD4",
        label = "publish my face",
        client = "203.0.113.42",
        requestedScope = AgentGrantScope.PREVIEW,
        requestedTtlSeconds = 3600,
        expiresInSeconds = 540,
        approver = "@owner",
        selectableScopes = listOf(AgentGrantScope.PREVIEW),
        maxTtlSeconds = 8 * 3600,
        selectableCapabilities = listOf(AgentGrantCapability.UI_BUILDER_PUBLISH),
        approveCsrf = "a",
        denyCsrf = "d",
        formAction = "/agent-access/r",
      )
    assertTrue("ui-builder-publish" in page, "the approval page does not name the capability")
    assertTrue(
      "Publish this account&#39;s watch faces to watches" in page ||
        "Publish this account's watch faces to watches" in page,
      "the approval page does not say what ui-builder-publish does",
    )
  }

  @Test
  fun `without an open UI builder an approver without the repository passes on nothing`() {
    val approver =
      ServeAgentGrants.Approver.github(
        login = "outsider",
        repositoryAccess = false,
        storeCeiling = AgentGrantScope.PLAYGROUND,
        storeCapabilities = ServeAgentGrants.UI_BUILDER_CAPABILITIES,
      )
    assertEquals(emptySet(), approver.capabilityCeiling)
  }

  @Test
  fun `images follows the image repository, not the sign-in one`() {
    // The box gates uploads somewhere the approver has no rights, so `images` is withheld even
    // though every other capability rides in on their sign-in access.
    val approver =
      ServeAgentGrants.Approver.github(
        login = "maintainer",
        repositoryAccess = true,
        imageRepositoryAccess = false,
        storeCeiling = AgentGrantScope.PLAYGROUND,
        storeCapabilities =
          setOf(AgentGrantCapability.IMAGES, AgentGrantCapability.UI_BUILDER_READ),
      )
    assertEquals(setOf(AgentGrantCapability.UI_BUILDER_READ), approver.capabilityCeiling)
  }

  @Test
  fun `images may be passed on by someone who holds only the image repository`() {
    // The mirror image, and the reason this is not simply an extra `&&`: access to the upload repo
    // is the whole of what the image lane asks of a caller, so it is the whole of what an approver
    // needs to pass that one capability on.
    val approver =
      ServeAgentGrants.Approver.github(
        login = "uploader",
        repositoryAccess = false,
        imageRepositoryAccess = true,
        storeCeiling = AgentGrantScope.PLAYGROUND,
        storeCapabilities =
          setOf(AgentGrantCapability.IMAGES, AgentGrantCapability.UI_BUILDER_READ),
      )
    assertEquals(setOf(AgentGrantCapability.IMAGES), approver.capabilityCeiling)
    // …and it buys nothing on the scope ladder, which is still the sign-in repository's question.
    assertEquals(AgentGrantScope.LIVE, approver.ceiling)
  }

  @Test
  fun `one repository for both lanes behaves exactly as before`() {
    val approver =
      ServeAgentGrants.Approver.github(
        login = "maintainer",
        repositoryAccess = true,
        storeCeiling = AgentGrantScope.PLAYGROUND,
        storeCapabilities = setOf(AgentGrantCapability.IMAGES),
      )
    assertEquals(setOf(AgentGrantCapability.IMAGES), approver.capabilityCeiling)
  }

  @Test
  fun `a box that offers no capabilities grants none, whatever the approver holds`() {
    val approver =
      ServeAgentGrants.Approver.github(
        login = "maintainer",
        repositoryAccess = true,
        imageRepositoryAccess = true,
        storeCeiling = AgentGrantScope.PLAYGROUND,
      )
    assertEquals(emptySet(), approver.capabilityCeiling)
  }

  @Test
  fun `the page never offers more than the agent asked for`() {
    val approver = ServeAgentGrants.Approver.operator(AgentGrantScope.PLAYGROUND)
    assertEquals(
      listOf("preview"),
      ServeAgentGrants.selectableScopes(
          AgentGrantScope.PREVIEW,
          approver,
          AgentGrantScope.PLAYGROUND,
        )
        .map { it.wire },
    )
  }

  // -------------------------------------------------------------------- CSRF

  @Test
  fun `a seal is bound to the request, the approver and the action`() {
    val csrf = ServeAgentGrants.Csrf()
    val seal = csrf.seal("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE)
    assertTrue(csrf.verify("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE, seal))
    assertFalse(csrf.verify("req-2", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE, seal))
    assertFalse(csrf.verify("req-1", "@other", ServeAgentGrants.Csrf.ACTION_APPROVE, seal))
    assertFalse(csrf.verify("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_DENY, seal))
    assertFalse(csrf.verify("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE, null))
    assertFalse(csrf.verify("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE, ""))
  }

  @Test
  fun `seals from one process do not verify in another`() {
    val seal = ServeAgentGrants.Csrf().seal("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE)
    assertFalse(
      ServeAgentGrants.Csrf().verify("req-1", "@yuri", ServeAgentGrants.Csrf.ACTION_APPROVE, seal),
    )
  }

  // --------------------------------------------------------------- durations

  @Test
  fun `durations parse the forms a human types`() {
    assertEquals(7200, AgentGrantProtocol.parseDurationSeconds("2h"))
    assertEquals(2700, AgentGrantProtocol.parseDurationSeconds("45m"))
    assertEquals(90, AgentGrantProtocol.parseDurationSeconds("90s"))
    assertEquals(3600, AgentGrantProtocol.parseDurationSeconds("3600"))
    assertEquals(7200, AgentGrantProtocol.parseDurationSeconds(" 2 H "))
    assertNull(AgentGrantProtocol.parseDurationSeconds("soon"))
    assertNull(AgentGrantProtocol.parseDurationSeconds("0h"))
    assertNull(AgentGrantProtocol.parseDurationSeconds(""))
    assertNull(AgentGrantProtocol.parseDurationSeconds(null))
  }

  @Test
  fun `durations format the way the page and the CLI print them`() {
    assertEquals("30s", AgentGrantProtocol.formatDuration(30))
    assertEquals("15m", AgentGrantProtocol.formatDuration(900))
    assertEquals("2h", AgentGrantProtocol.formatDuration(7200))
    assertEquals("2h 30m", AgentGrantProtocol.formatDuration(9000))
  }

  @Test
  fun `the ttl ladder always contains what was actually asked for`() {
    val choices = ServeWeb.ttlChoices(requestedSeconds = 1234, maxSeconds = 8 * 3600)
    assertTrue(1234L in choices)
    assertTrue(choices.all { it <= 8 * 3600 })
    assertEquals(choices.sorted(), choices)
  }

  @Test
  fun `the ttl ladder never offers more than the ceiling`() {
    val choices = ServeWeb.ttlChoices(requestedSeconds = 99_999, maxSeconds = 600)
    assertTrue(choices.all { it <= 600 })
    assertTrue(choices.isNotEmpty())
  }

  // -------------------------------------------------------------- form bodies

  @Test
  fun `form bodies parse repeated fields and encoded values`() {
    val parsed =
      ServeHttpServer.parseFormBody("scope=preview&scope=live&label=fix+%23123&ttl=2h&junk")
    assertEquals(listOf("preview", "live"), parsed["scope"])
    assertEquals("fix #123", parsed["label"]?.first())
    assertEquals("2h", parsed["ttl"]?.first())
    assertEquals("", parsed["junk"]?.first())
  }

  @Test
  fun `a public-box approver manages only what they approved, an administering one everything`() {
    fun grant(approvedBy: String, actorId: String) =
      ServeAgentGrantStore.Grant(
        id = "g-$actorId",
        token = "cpat_x",
        scope = AgentGrantScope.LIVE,
        label = "",
        approvedBy = approvedBy,
        approvedByActorId = actorId,
        issuedAtMillis = 0,
        expiresAtMillis = 1,
      )
    val alice =
      ServeAgentGrants.Approver.github(
        "alice",
        repositoryAccess = true,
        storeCeiling = AgentGrantScope.LIVE,
        administers = false,
      )
    val admin =
      ServeAgentGrants.Approver.github(
        "admin",
        repositoryAccess = true,
        storeCeiling = AgentGrantScope.LIVE,
      )
    val operator = ServeAgentGrants.Approver.operator(AgentGrantScope.LIVE)
    val alicesGrant = grant("@alice", "github:alice")
    val operatorsGrant = grant("operator (token)", ServeAgentGrants.OPERATOR_ACTOR_ID)
    assertTrue(alice.manages(alicesGrant))
    assertFalse(alice.manages(operatorsGrant))
    assertTrue(admin.manages(operatorsGrant))
    assertTrue(operator.manages(alicesGrant))
  }

  @Test
  fun `a public-box approver sees only the requests they opened for themselves`() {
    fun request(requester: String) =
      ServeAgentGrantStore.Request(
        id = "r-$requester",
        deviceSecret = "s",
        userCode = "AAAA-AAAA",
        label = "",
        client = "",
        requestedScope = AgentGrantScope.PREVIEW,
        requestedTtlSeconds = 60,
        requesterActorId = requester,
        createdAtMillis = 0,
        expiresAtMillis = 1,
      )
    val alice =
      ServeAgentGrants.Approver.github(
        "alice",
        repositoryAccess = true,
        storeCeiling = AgentGrantScope.LIVE,
        administers = false,
      )
    assertTrue(alice.sees(request("github:alice")))
    assertFalse(alice.sees(request("github:bob")))
    assertFalse(alice.sees(request("")), "an agent's request reaches her through its link")
    assertTrue(ServeAgentGrants.Approver.operator(AgentGrantScope.LIVE).sees(request("")))
  }
}
