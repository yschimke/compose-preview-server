package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.agentgrants.AgentGrantCapability
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import io.ktor.server.application.ApplicationCall

enum class UiBuilderRouteCapability {
  READ,
  WRITE,
  EXPORT,
}

sealed interface UiBuilderAuthorizationDecision {
  /**
   * [onBehalfOfActorId] is the human an agent grant delegates for — see
   * [ServeMachineAuthorization.Decision.Authorized]. Null for a credential that speaks for itself.
   */
  data class Authorized(
    val actorId: String,
    val onBehalfOfActorId: String? = null,
    /** See [ServeMachineAuthorization.Decision.Authorized.mayDeleteForPrincipal]. */
    val mayDeleteForPrincipal: Boolean = false,
    /** See [ServeMachineAuthorization.Decision.Authorized.mayPublishForPrincipal]. */
    val mayPublishForPrincipal: Boolean = false,
    /** See [ServeMachineAuthorization.Decision.Authorized.mayRepairForPrincipal]. */
    val mayRepairForPrincipal: Boolean = false,
    /** See [ServeMachineAuthorization.Decision.Authorized.mayAdminRepairForPrincipal]. */
    val mayAdminRepairForPrincipal: Boolean = false,
  ) : UiBuilderAuthorizationDecision {
    init {
      require(actorId.isNotBlank()) { "UI-builder actor id must not be blank" }
    }

    /**
     * The identity to hand the design service, delegation included.
     *
     * Every route builds its actor through this rather than from [actorId], so an agent reaches a
     * design exactly where its approver does — the design service is where that question is
     * answered, and it can only answer it if the whole identity gets there.
     */
    val actor: AuthenticatedUiBuilderActor
      get() {
        val principal = onBehalfOfActorId?.takeIf { it.isNotBlank() && it != actorId }
        return AuthenticatedUiBuilderActor(
          actorId,
          principal,
          mayDeleteForPrincipal = principal != null && mayDeleteForPrincipal,
        )
      }
  }

  data object Missing : UiBuilderAuthorizationDecision

  data object Forbidden : UiBuilderAuthorizationDecision
}

fun interface ServeUiBuilderAuthorization {
  /**
   * [presentedToken] is a grant token that arrived in the request body rather than on the call —
   * the MCP lane's [ServeCatalogMcp.TOKEN_ARGUMENT], which exists because an MCP client cannot
   * change its request headers mid-session. Null everywhere a route reads the call itself.
   */
  fun authorize(
    call: ApplicationCall,
    capability: UiBuilderRouteCapability,
    presentedToken: String?,
  ): UiBuilderAuthorizationDecision

  companion object {
    fun fromServeIdentity(
      serverToken: String,
      githubAuth: ServeGithubAuth?,
      agentGrants: ServeAgentGrantStore?,
    ): ServeUiBuilderAuthorization =
      fromMachineAuthorization(ServeMachineAuthorization(serverToken, githubAuth, agentGrants))

    fun fromMachineAuthorization(
      authorization: ServeMachineAuthorization,
    ): ServeUiBuilderAuthorization = ServeUiBuilderAuthorization { call, capability, presented ->
      when (
        val decision =
          authorization.authorizeCapability(call, capability.agentGrantCapability(), presented)
      ) {
        is ServeMachineAuthorization.Decision.Authorized ->
          UiBuilderAuthorizationDecision.Authorized(
            decision.actorId,
            decision.onBehalfOfActorId,
            decision.mayDeleteForPrincipal,
            decision.mayPublishForPrincipal,
            decision.mayRepairForPrincipal,
            decision.mayAdminRepairForPrincipal,
          )
        ServeMachineAuthorization.Decision.Missing -> UiBuilderAuthorizationDecision.Missing
        is ServeMachineAuthorization.Decision.Forbidden -> UiBuilderAuthorizationDecision.Forbidden
      }
    }
  }
}

/** How a UI-builder route's capability names itself in a grant. */
internal fun UiBuilderRouteCapability.agentGrantCapability(): AgentGrantCapability =
  when (this) {
    UiBuilderRouteCapability.READ -> AgentGrantCapability.UI_BUILDER_READ
    UiBuilderRouteCapability.WRITE -> AgentGrantCapability.UI_BUILDER_WRITE
    UiBuilderRouteCapability.EXPORT -> AgentGrantCapability.UI_BUILDER_EXPORT
  }

/**
 * [ServeUiBuilderAuthorization] that refuses a session-cookie request from a page on another origin
 * when it changes state or opens a socket. Reads over plain `GET` are unchanged: a page elsewhere
 * cannot read their answers.
 */
internal fun ServeUiBuilderAuthorization.acceptingSessionWritesFromSameOrigin(
  trustForwardedHeaders: Boolean = false,
): ServeUiBuilderAuthorization {
  val delegate = this
  return ServeUiBuilderAuthorization { call, capability, presented ->
    if (
      ServeSameOriginRequests.isStateChangingOrUpgrade(call) &&
        ServeSameOriginRequests.isForeignSessionRequest(call, trustForwardedHeaders)
    ) {
      UiBuilderAuthorizationDecision.Forbidden
    } else {
      delegate.authorize(call, capability, presented)
    }
  }
}

/** The ordinary call-only form: routes that read the credential off the request present nothing. */
fun ServeUiBuilderAuthorization.authorize(
  call: ApplicationCall,
  capability: UiBuilderRouteCapability,
): UiBuilderAuthorizationDecision = authorize(call, capability, presentedToken = null)
