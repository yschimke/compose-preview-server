package ee.schimke.composeai.cli.serve

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentType
import io.ktor.server.request.httpMethod

/**
 * Which requests carrying an ambient browser credential are accepted from where.
 *
 * The session cookie is `SameSite=Lax`, so a browser attaches it to a request from any page on the
 * same *site*, and the cookie domain can make that site a whole family of hosts. The routes that
 * change state on the strength of that cookie therefore also ask the browser where the request came
 * from, and accept it only from a page on this request's own host.
 *
 * Not from a sibling host, even one this server also answers for (a configured site host, the UI
 * builder's host, a white-label profile's host). Those hosts are all the same *site*, so the
 * browser attaches this host's cookie to a request a page on any of them sends here, and some of
 * those hostnames also serve content this server did not write (other backends behind the same
 * edge). A page that is not on this host has no business changing state with this host's session.
 *
 * Only the cookie is judged. A request carrying a header credential
 * ([ServeHttpServer.TOKEN_HEADER], [ServeHttpServer.ADMIN_TOKEN_HEADER] or `Authorization`) is a
 * machine client — the CLI, an agent, the MCP server, an editor extension — or a page that set the
 * header itself, which a page on another origin cannot do without a CORS approval this server never
 * gives. Neither is affected.
 */
object ServeSameOriginRequests {

  /** The browser's GitHub session cookie, as [ServeGithubAuth] writes it. */
  const val SESSION_COOKIE: String = "cp_gh_auth"

  /** The same cookie when it is host-only over HTTPS ([ServeGithubAuth.handleHandoff]). */
  const val HOST_SESSION_COOKIE: String = "__Host-cp_gh_auth"

  /**
   * Whether this request was sent by a page on this request's own host.
   *
   * `Sec-Fetch-Site` answers directly when the browser sent it as `same-origin` or `none`.
   * Otherwise `Origin` is compared with the host the request was addressed to. A request with
   * neither header is not from a browser page at all (curl, a script), and is left alone.
   */
  fun isSameOrigin(call: ApplicationCall, trustForwardedHeaders: Boolean = false): Boolean {
    val headers = call.request.headers
    val fetchSite = headers["Sec-Fetch-Site"]
    if (fetchSite == "same-origin" || fetchSite == "none") return true
    val origin = headers[HttpHeaders.Origin]
    if (origin != null) return originMatches(origin, call, trustForwardedHeaders)
    return fetchSite == null
  }

  /**
   * True when this request is authenticated by the session cookie alone and did not come from a
   * page on this server — the requests the session-cookie routes refuse.
   */
  fun isForeignSessionRequest(
    call: ApplicationCall,
    trustForwardedHeaders: Boolean = false,
  ): Boolean = carriesSessionOnly(call) && !isSameOrigin(call, trustForwardedHeaders)

  /**
   * True when a session-cookie request to a JSON route declares some other body type. A page's own
   * `fetch` always labels its JSON; a body a form or a no-CORS `fetch` can send (`text/plain`,
   * `application/x-www-form-urlencoded`, `multipart/form-data`) is not the JSON these routes read.
   */
  fun isNonJsonSessionRequest(call: ApplicationCall): Boolean =
    carriesSessionOnly(call) &&
      !runCatching { call.request.contentType().match(ContentType.Application.Json) }
        .getOrDefault(false)

  /**
   * Whether a request with this method changes state. A WebSocket upgrade is a `GET` that the
   * browser sends from any origin and whose frames the page can read, so it counts as well.
   */
  fun isStateChangingOrUpgrade(call: ApplicationCall): Boolean {
    val method = call.request.httpMethod
    if (method != HttpMethod.Get && method != HttpMethod.Head && method != HttpMethod.Options) {
      return true
    }
    return isWebSocketUpgrade(call)
  }

  fun isWebSocketUpgrade(call: ApplicationCall): Boolean =
    call.request.headers[HttpHeaders.Upgrade]?.equals("websocket", ignoreCase = true) == true

  /** A session or browser-auth cookie is present and no header credential is. */
  private fun carriesSessionOnly(call: ApplicationCall): Boolean {
    val request = call.request
    val cookies = request.cookies.rawCookies
    if (
      cookies[SESSION_COOKIE] == null &&
        cookies[HOST_SESSION_COOKIE] == null &&
        cookies[ServeBrowseCookie.NAME] == null &&
        cookies[ServeBrowseCookie.HOST_NAME] == null &&
        cookies[ServeAgentGrantCookie.NAME] == null &&
        cookies[ServeAgentGrantCookie.HOST_NAME] == null
    ) {
      return false
    }
    val headers = request.headers
    return headers[TOKEN_HEADER] == null &&
      headers[ADMIN_TOKEN_HEADER] == null &&
      headers[HttpHeaders.Authorization] == null
  }

  private const val TOKEN_HEADER: String = "X-Compose-Preview-Token"
  private const val ADMIN_TOKEN_HEADER: String = "X-Compose-Preview-Admin-Token"

  private fun originMatches(
    origin: String,
    call: ApplicationCall,
    trustForwardedHeaders: Boolean = false,
  ): Boolean {
    // `Origin` is scheme://host[:port], or `null` from an opaque origin, which matches nothing.
    // Authorities are compared rather than full origins: behind a proxy that terminates TLS the
    // schemes legitimately differ.
    if (!origin.contains("://")) return false
    val authority = origin.substringAfter("://").substringBefore('/')
    if (authority.isEmpty()) return false
    val headers = call.request.headers
    val addressed =
      listOfNotNull(
        headers[HttpHeaders.Host],
        if (trustForwardedHeaders) {
          headers["X-Forwarded-Host"]?.substringBefore(',')?.trim()
        } else {
          null
        },
      )
    return addressed.any { it.equals(authority, ignoreCase = true) }
  }
}
