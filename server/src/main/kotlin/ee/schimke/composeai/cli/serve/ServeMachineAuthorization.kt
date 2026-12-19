package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.agentgrants.AgentGrantScope
import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall

/**
 * Shared authentication boundary for headless clients of this server.
 *
 * Catalog MCP and UI-builder MCP are deliberately separate product surfaces, but they should not
 * grow separate bearer parsing, token comparison, or grant-lifetime rules. Both resolve the same
 * operator token, GitHub session, and short-lived agent grant here; each then asks a different
 * authorization question (the catalog scope ladder or a UI-builder capability).
 */
class ServeMachineAuthorization(
  private val serverToken: String,
  private val githubAuth: ServeGithubAuth?,
  private val agentGrants: ServeAgentGrantStore?,
  /**
   * Whether this box serves its published catalogs token-free — `--public`.
   *
   * It decides one thing here: whether `preview` scope is satisfied by presenting nothing. On a
   * public box it is, because that is already what `--public` means everywhere else on the server —
   * `GET /api/previews` answers an anonymous caller with the whole preview listing, and the viewer
   * is a page anyone can open. Demanding a grant for the *same* reads over MCP protected nothing;
   * it only meant an agent had to ask a human for permission to see what any passer-by can already
   * see, and — because the refusal arrives during the handshake, on `resources/list` — that a
   * client showed the whole server as needing authorization rather than as connected.
   *
   * A token-gated box is unchanged. There `preview` still requires the operator token, a GitHub
   * session, or a grant, exactly as before.
   */
  private val isPublic: Boolean = false,
  /**
   * Whether a call arrived over HTTPS, as the browser saw it: the browser cookies are read under
   * their `__Host-` names then ([ServeBrowseCookie.HOST_NAME]), as [ServeHttpServer] writes them.
   */
  private val secureRequest: (ApplicationCall) -> Boolean = { false },
  private val trustForwardedHeaders: Boolean = false,
) {
  sealed interface Decision {
    /**
     * [onBehalfOfActorId] is the human this credential delegates for, and only an agent grant has
     * one: a grant exists because a person clicked *approve*, so the actor behind it is that
     * person's delegate rather than a stranger who happens to hold a bearer token. Null for every
     * credential that speaks for itself — the operator token and a GitHub session.
     *
     * What consumes it is the UI builder, where authority is per design and a design outlives any
     * grant. Nothing else reads it: a scope ladder asks how much of the machine may be spent, not
     * whose it is.
     */
    data class Authorized(
      val actorId: String,
      val onBehalfOfActorId: String? = null,
      /**
       * True when the agent grant behind this decision carries `ui-builder-destructive`: the human
       * who approved it also let it delete their designs, not only the ones it created. Only a
       * grant sets it, and it means nothing without [onBehalfOfActorId].
       */
      val mayDeleteForPrincipal: Boolean = false,
      /**
       * True when the agent grant behind this decision carries `ui-builder-publish`: the human who
       * approved it also let it publish their watch faces to watches (and to every watch, for a
       * public design). Only a grant sets it, and it means nothing without [onBehalfOfActorId].
       */
      val mayPublishForPrincipal: Boolean = false,
      /**
       * True when the agent grant behind this decision carries `ui-builder-repair`: the human who
       * approved it also let it put back their designs this host could not read, dropping the edit
       * history the damage lost. Only a grant sets it, and it means nothing without
       * [onBehalfOfActorId].
       */
      val mayRepairForPrincipal: Boolean = false,
      /**
       * True when the agent grant behind this decision carries `ui-builder-admin-repair`. It means
       * something only when [onBehalfOfActorId] is a configured UI-builder administrator, which
       * [ServeUiBuilderBrokenDesignTools] checks where it is used.
       */
      val mayAdminRepairForPrincipal: Boolean = false,
    ) : Decision

    data object Missing : Decision

    data class Forbidden(val message: String) : Decision
  }

  fun authorizeScope(
    call: ApplicationCall,
    required: AgentGrantScope,
    presentedToken: String? = null,
    allowBrowserGrantCookie: Boolean = true,
  ): Decision {
    if (hasOperatorToken(call)) return Decision.Authorized(OPERATOR_ACTOR_ID)

    presentedGrant(call, presentedToken, allowBrowserGrantCookie)?.let { grant ->
      return if (grant.allows(required)) {
        grant.authorized()
      } else {
        Decision.Forbidden(
          "This agent grant covers ${grant.scopes.joinToString(", ") { it.wire }}; " +
            "'${required.wire}' was not approved.",
        )
      }
    }

    val login = githubAuth?.currentLogin(call)
    if (login == null) {
      // Nothing was presented. On a public box the bottom rung is still open, because the same
      // bytes are already served to anyone over HTTP; anything above it needs a real credential.
      return if (isPublic && required == AgentGrantScope.PREVIEW) {
        Decision.Authorized("anonymous")
      } else {
        Decision.Missing
      }
    }
    val allowed =
      when (required) {
        AgentGrantScope.PREVIEW,
        AgentGrantScope.LIVE -> true
        AgentGrantScope.PLAYGROUND -> githubAuth.hasRepositoryAccess(call)
      }
    return if (allowed) Decision.Authorized(ServeAgentGrants.githubActorId(login))
    else Decision.Forbidden("Repository access is required for '${required.wire}'.")
  }

  fun authorizeCapability(
    call: ApplicationCall,
    required: AgentGrantCapability,
    presentedToken: String? = null,
  ): Decision {
    if (hasOperatorToken(call)) return Decision.Authorized(OPERATOR_ACTOR_ID)

    val login = githubAuth?.currentLogin(call)
    if (login != null && githubAuth.hasRepositoryAccess(call)) {
      return Decision.Authorized(ServeAgentGrants.githubActorId(login))
    }
    // A member of a box that names its members — `--github-auth-users` or `--github-auth-orgs` —
    // was vouched for by the operator, so being one is enough to create and edit designs of their
    // own; each design's ACL still decides what they may touch. Without a restriction every GitHub
    // account is a member, so there repository access stays the bar and the UI builder is not an
    // open book.
    if (login != null && githubAuth.isRestrictedToAllowedUsers()) {
      return Decision.Authorized(ServeAgentGrants.githubActorId(login))
    }
    // `--github-auth-open-ui-builder`: the operator opened the UI builder to every signed-in
    // member,
    // so being one is enough for its three capabilities — and only those. The playground and image
    // uploads keep asking about the repository above.
    if (
      login != null &&
        githubAuth.opensUiBuilder() &&
        required in ServeAgentGrants.UI_BUILDER_CAPABILITIES
    ) {
      return Decision.Authorized(ServeAgentGrants.githubActorId(login))
    }

    presentedGrant(call, presentedToken)?.let { grant ->
      return if (grant.allows(required)) {
        grant.authorized()
      } else {
        Decision.Forbidden("This agent grant does not include '${required.wire}'.")
      }
    }

    // A person who asked for access themselves and was given it: their own session carries the
    // grant, under their own name, on behalf of whoever approved it — exactly the reach the
    // approver chose to lend, and no bearer for the browser to hold.
    githubAuth?.currentSignedInLogin(call)?.let { signedIn ->
      agentGrants
        ?.activeGrantForRequester(ServeAgentGrants.githubActorId(signedIn), required)
        ?.let { grant ->
          return grant.authorized()
        }
    }

    // Reading the UI builder needs only an identity. Any account GitHub vouched for — a member
    // without repository access, or a guest (`--github-auth-guests`) — may look, because what it
    // can see is decided per design by the design service: a design nobody shared with it is not
    // listed and does not open. Writing and exporting still need the repository access above or a
    // grant, so an identity alone never reaches past read.
    if (required == AgentGrantCapability.UI_BUILDER_READ) {
      githubAuth?.currentSignedInLogin(call)?.let { signedIn ->
        return Decision.Authorized(ServeAgentGrants.githubActorId(signedIn))
      }
      // A signed-out visitor on a `--public` box reads as the anonymous actor: the design service
      // lets it open exactly the designs whose owner made them public and nothing else, so a
      // public design's link works — and unfurls — without an account.
      if (isPublic) return Decision.Authorized(ServeUiBuilderVisibility.ANONYMOUS_ACTOR_ID)
    }
    return Decision.Missing
  }

  /**
   * The grant behind this call, if any.
   *
   * [presentedToken] is a credential that arrived in the request *body* rather than on the call.
   * Only the MCP lane has one ([ServeCatalogMcp.TOKEN_ARGUMENT]), and only because an MCP client
   * fixes its headers when it connects: an agent handed a token by `poll_access` mid-session has no
   * other way to use it. It is looked up in the same store as every other token and is tried LAST,
   * so a call that already carries a credential keeps it — a body cannot quietly re-identify a
   * request that the transport already spoke for.
   */
  fun presentedGrant(
    call: ApplicationCall,
    presentedToken: String? = null,
    allowBrowserGrantCookie: Boolean = true,
  ): ServeAgentGrantStore.Grant? {
    val store = agentGrants ?: return null
    // A body token or ambient grant cookie cannot re-identify a transport that already presented
    // the operator's standing credential. The authorization entry points check this too, but keep
    // this public resolver's answer safe for every caller.
    if (hasOperatorToken(call)) return null
    val bearer =
      call.request.headers[HttpHeaders.Authorization]
        ?.takeIf { it.startsWith(BEARER_PREFIX, ignoreCase = true) }
        ?.substring(BEARER_PREFIX.length)
        ?.trim()
    val explicitlyPresented =
      sequenceOf(
          call.request.headers[ServeHttpServer.TOKEN_HEADER],
          bearer,
          call.request.queryParameters["token"],
          presentedToken,
        )
        .firstNotNullOfOrNull(store::grantForToken)
    if (explicitlyPresented != null) return explicitlyPresented
    // The browser cookie is ambient; unlike an explicit cpat above, it must not replace the
    // person's own signed-in identity.
    if (githubAuth?.currentSignedInLogin(call) != null) return null
    if (!allowBrowserGrantCookie) return null
    return ServeAgentGrantCookie.grant(call, store, secureRequest(call), trustForwardedHeaders)
  }

  /**
   * The long-lived operator token, and only ever off the call.
   *
   * Deliberately not read from a request body: the in-band door exists for a short-lived grant a
   * human just approved, and widening it to the box's own standing credential would let one leak
   * into a place it was never meant to travel — a tool argument, in a transcript, chosen by a
   * model. An operator who can set a header has no need of it.
   */
  /**
   * Whether [call] presents a credential this server recognises: the operator token, a live agent
   * grant (header, bearer, query or the in-band [presentedToken]) or a GitHub session. An expired,
   * revoked or unknown token is not one. The MCP transport answers `401` only when this is false,
   * so a client whose OAuth token lapsed is told to sign in again, and a refusal of a credential
   * that was recognised but is not enough stays a tool error.
   */
  fun presentsRecognisedCredential(call: ApplicationCall, presentedToken: String? = null): Boolean =
    hasOperatorToken(call) ||
      presentedGrant(call, presentedToken, allowBrowserGrantCookie = false) != null ||
      githubAuth?.currentLogin(call) != null

  private fun hasOperatorToken(call: ApplicationCall): Boolean {
    if (serverToken.isBlank()) return false
    // A browser that exchanged its `?token=` link for the browse cookie holds the same credential.
    if (ServeBrowseCookie.presents(call, serverToken, secureRequest(call), trustForwardedHeaders)) {
      return true
    }
    return sequenceOf(
        call.request.headers[ServeHttpServer.TOKEN_HEADER],
        call.request.queryParameters["token"],
      )
      .filterNotNull()
      .any { ServeUrls.tokensMatch(serverToken, it) }
  }

  internal companion object {
    private const val BEARER_PREFIX = "Bearer "

    private const val OPERATOR_ACTOR_ID = ServeAgentGrants.OPERATOR_ACTOR_ID

    /**
     * The agent's own identity, and the approver it acts for.
     *
     * The delegation is dropped when the store never recorded an approver — a grant restored from
     * an older process, or minted by a test — because an actor that claims to act for nobody must
     * not silently become that nobody.
     */
    fun ServeAgentGrantStore.Grant.authorized(): Decision.Authorized =
      Decision.Authorized(
        // A grant a person asked for themselves acts under their name, so the design history says
        // who did it; an agent's grant keeps its own fingerprinted identity. A grant that names its
        // designs is held to them where the design service is called — see
        // [ServeUiBuilderGrantScope] — because only there is the design known.
        actorId = holderActorId,
        onBehalfOfActorId = approvedByActorId.takeIf { it.isNotBlank() },
        mayDeleteForPrincipal = allows(AgentGrantCapability.UI_BUILDER_DESTRUCTIVE),
        mayPublishForPrincipal = allows(AgentGrantCapability.UI_BUILDER_PUBLISH),
        mayRepairForPrincipal = allows(AgentGrantCapability.UI_BUILDER_REPAIR),
        mayAdminRepairForPrincipal = allows(AgentGrantCapability.UI_BUILDER_ADMIN_REPAIR),
      )
  }
}
