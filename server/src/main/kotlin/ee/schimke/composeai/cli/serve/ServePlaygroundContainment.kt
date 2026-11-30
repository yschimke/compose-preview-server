package ee.schimke.composeai.cli.serve

/**
 * The compile lane on a **public** host serves only inside a jail that has just proven containment.
 *
 * [PlaygroundPublicGate] admits a public lane that is repo-access-gated whether or not it is
 * contained, treating the jail as defence in depth; and a jail that could not launch was then
 * dropped ([PlaygroundSandbox.droppingJail]) so snippets ran capped but uncontained. On a box where
 * that JVM shares a PID namespace and an environment with the server's secrets, "a collaborator's
 * snippet" is a design generated from a signed-in user's document, or a guest's, and repo-access
 * gating is not containment. So a public host now fails closed:
 *
 * - no sandbox configured → refused;
 * - a sandbox whose preflight did not run, could not launch the jail, or failed a check → refused,
 *   never dropped.
 *
 * A token-gated (non-public) host keeps the older behaviour: the token is the admission basis.
 */
internal object ServePlaygroundContainment {

  /** Null when the lane may serve; otherwise the actionable reason it stays disabled. */
  fun refusal(
    isPublic: Boolean,
    sandbox: PlaygroundSandbox,
    probe: PlaygroundSandboxProbe.Report?,
  ): String? {
    if (!isPublic) return null
    val remedy =
      "On a public host the compile lane runs only inside a jail that passed the preflight; it " +
        "never falls back to running uncontained. Run it where the jail works (bubblewrap needs " +
        "user namespaces, which Docker's default seccomp profile refuses — use a KVM guest, not " +
        "a loosened container) or keep the lane off."
    if (!sandbox.isActive) {
      return "playground disabled: no sandbox configured (SERVE_PLAYGROUND_SANDBOX / " +
        "--playground-sandbox). $remedy"
    }
    if (probe == null) {
      return "playground disabled: the '${sandbox.profile.id}' preflight did not run. $remedy"
    }
    if (!probe.ran) {
      return "playground disabled: the '${sandbox.profile.id}' jail could not launch on this " +
        "host (${probe.detail}). $remedy"
    }
    val failures = probe.failedChecks()
    if (failures.isNotEmpty()) {
      return "playground disabled: the '${sandbox.profile.id}' jail did not contain the " +
        "preflight (${failures.joinToString("; ")}). $remedy"
    }
    return null
  }
}
