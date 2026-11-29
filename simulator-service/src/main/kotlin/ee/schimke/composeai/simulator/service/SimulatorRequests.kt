package ee.schimke.composeai.simulator.service

import ee.schimke.composeai.cli.serve.ServeSameOriginRequests
import io.ktor.http.HttpMethod
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.httpMethod

/**
 * Whether [call] is a state change, or a socket, that a browser sent on the strength of the session
 * cookie alone from a page this service did not serve, or whose body is not the JSON a page's own
 * `fetch` labels. Every `*.coo.ee` host is same-site with every other, so `SameSite=Lax` alone
 * would let a sibling host's page start sessions as the visitor. A request with a header
 * credential, or with neither `Origin` nor `Sec-Fetch-Site` (not a browser page), is not judged.
 */
internal fun refusesBrowserRequest(call: ApplicationCall): Boolean {
  if (!ServeSameOriginRequests.isStateChangingOrUpgrade(call)) return false
  if (ServeSameOriginRequests.isForeignSessionRequest(call, emptySet())) return true
  val method = call.request.httpMethod
  return (method == HttpMethod.Post || method == HttpMethod.Put) &&
    ServeSameOriginRequests.isNonJsonSessionRequest(call)
}

/**
 * The visitor's address, for per-address limits: behind a trusted proxy ([trustForwarded]), the
 * last `X-Forwarded-For` entry, the one the proxy appended and a client cannot forge; else the
 * peer.
 */
internal fun clientAddress(call: ApplicationCall, trustForwarded: Boolean): String {
  val forwarded =
    if (!trustForwarded) null
    else
      call.request.headers["X-Forwarded-For"]
        ?.split(',')
        ?.map { it.trim() }
        ?.lastOrNull { it.isNotEmpty() }
  return forwarded ?: call.request.local.remoteAddress
}
