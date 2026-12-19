#!/usr/bin/env bash
# Runtime entrypoint for the prebuilt preview-host image. Serves the baked-in
# project; maps the platform's $PORT + $SERVE_TOKEN onto serve flags.
set -euo pipefail
cd /project

# Seed the downloadable-font cache from the faces baked into the image (see the Dockerfile's
# `fonts` stage). `~/.cache/composeai/fonts` is a named volume, and a volume only inherits image
# content when it is FIRST created, so a box whose volume predates this change would otherwise
# never get them — copying on every boot covers both cases.
#
# The BAKED bytes win on a mismatch. The volume's copy has no authority: the catalog PNGs are
# rendered in CI from ITS font cache, never from this host, so an entry left here by an earlier
# runtime fetch is of unknown provenance and may already differ from what the PNG was rendered
# with. The baked set is the deterministic, release-pinned one, so on a long-lived box an upgrade
# has to be able to correct a drifted entry — otherwise the first stale fetch sticks forever.
# Replacement is via temp + `mv` so a torn copy is never visible to a render, and it happens before
# serve starts, so no daemon is holding the old typeface.
#
# Faces the image doesn't ship (e.g. a runtime-fetched Google Sans Flex) are left alone.
# Best-effort throughout — the renderer still fetches on a miss, exactly as it did before.
FONT_CACHE_SRC="${FONT_CACHE_SRC:-/opt/font-cache/fonts}"
FONT_CACHE_DST="${XDG_CACHE_HOME:-${HOME:-/root}/.cache}/composeai/fonts"
if [[ -d "${FONT_CACHE_SRC}" ]]; then
  if mkdir -p "${FONT_CACHE_DST}" 2>/dev/null; then
    seeded=0
    refreshed=0
    for f in "${FONT_CACHE_SRC}"/*.ttf; do
      [[ -e "$f" ]] || continue
      dst="${FONT_CACHE_DST}/$(basename "$f")"
      if [[ -s "${dst}" ]]; then
        cmp -s "$f" "${dst}" && continue
        action=refreshed
      else
        action=seeded
      fi
      if cp -p "$f" "${dst}.tmp" 2>/dev/null && mv -f "${dst}.tmp" "${dst}" 2>/dev/null; then
        [[ "${action}" == "seeded" ]] && seeded=$((seeded + 1)) || refreshed=$((refreshed + 1))
      else
        rm -f "${dst}.tmp" 2>/dev/null || true
        echo "entrypoint: warn: could not install baked font $(basename "$f")" >&2
      fi
    done
    if [[ "${seeded}" -gt 0 || "${refreshed}" -gt 0 ]]; then
      echo "entrypoint: baked fonts → ${FONT_CACHE_DST} (${seeded} new, ${refreshed} refreshed)" >&2
    fi
  else
    echo "entrypoint: warn: could not create ${FONT_CACHE_DST}; fonts will be fetched at runtime" >&2
  fi
fi

PORT="${PORT:-8080}"

args=(serve --host 0.0.0.0 --port "${PORT}")
[[ -n "${SERVE_CATALOG_MAX_IMAGES:-}" ]] &&
  args+=(--catalog-max-images "${SERVE_CATALOG_MAX_IMAGES}")

# The release tarball carries the matching CMP/Wasm Remote Compose player as a static sidecar.
# Older releases simply omit it and retain the existing player set.
if [[ -f /opt/compose-preview-server/rc-player-wasm/index.html ]]; then
  args+=(--rc-player-wasm-dir /opt/compose-preview-server/rc-player-wasm)
fi

# Auth posture (see deploy/cloudrun/entrypoint.sh): SERVE_PUBLIC=1 → the open
# public preview server; otherwise token-gated (SERVE_TOKEN
# required, fail closed).
if [[ "${SERVE_PUBLIC:-}" == "1" || "${SERVE_PUBLIC:-}" == "true" ]]; then
  args+=(--public)
  # A public box has no operator: without `--token` the server makes up a random one at each start,
  # so nothing can act as `operator` on the UI-builder API. SERVE_OPERATOR_TOKEN gives it a stable
  # one, for a service co-hosted on this box that creates and shares designs on people's behalf
  # (the Home Assistant card design server's Card Studio). Reads stay as open as before; only the
  # holder of this token gains the operator's authority. Unset, the box is exactly as it was.
  [[ -n "${SERVE_OPERATOR_TOKEN:-}" ]] && args+=(--token "${SERVE_OPERATOR_TOKEN}")
else
  if [[ -z "${SERVE_TOKEN:-}" ]]; then
    echo "entrypoint: SERVE_TOKEN unset and SERVE_PUBLIC off — refusing to start an" >&2
    echo "            unauthenticated server. Set SERVE_TOKEN, or SERVE_PUBLIC=1." >&2
    exit 64
  fi
  args+=(--token "${SERVE_TOKEN}")
fi

# The playground's own container (`playground` compose service, SERVE_ROLE=playground). Decided
# first, because its defaults below must be in place before the blocks that read them. It shares
# `preview`'s config volume to read the catalog set and trust store, so everything that would WRITE
# beside them — engagement counts, UI-builder designs, agent grants, push subscriptions — is off
# here: one writer per file, and that writer is `preview`. An explicit value in the compose file
# still wins.
case "${SERVE_ROLE:-}" in
  "") ;;
  playground)
    args+=(--role playground)
    : "${SERVE_ENGAGEMENT_FILE:=none}"
    : "${SERVE_AGENT_GRANTS:=0}"
    : "${SERVE_WEB_PUSH:=0}"
    : "${SERVE_ACCEPT_IMAGES:=0}"
    # It loads catalogs only for their compile bundles and never serves a catalog page, so the
    # theme optimizer and background warming would only duplicate the main server's work.
    # Appended before SERVE_JAVA_OPTS (applied further down, last wins), which can still turn
    # either back on.
    export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dcomposeai.serve.themeOptimization=false -Dcomposeai.serve.warmInBackground=false"
    echo "entrypoint: playground role — no UI builder, engagement, grants, push, optimizer or warming" >&2
    ;;
  ui-builder)
    args+=(--role ui-builder)
    : "${SERVE_ENGAGEMENT_FILE:=none}"
    : "${SERVE_WEB_PUSH:=0}"
    : "${SERVE_ACCEPT_IMAGES:=0}"
    export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dcomposeai.serve.themeOptimization=false -Dcomposeai.serve.warmInBackground=false"
    echo "entrypoint: ui-builder role — UI builder host; no catalog engagement, push, optimizer or warming" >&2
    ;;
  *)
    echo "entrypoint: SERVE_ROLE='${SERVE_ROLE}' is not a role — supported roles are playground, ui-builder" >&2
    exit 64
    ;;
esac

# The deployment's settings.json: every NON-SECRET setting, reviewed in the repository and published
# to /config by PUT /admin/settings (or mounted read-only, as deploy/example does), instead of
# lines in this host's private .env. See deploy/image/SETTINGS.md for the list.
#
# Applied HERE, as environment variables, and before anything below reads them: much of this file
# derives one setting from another (the image lane from the upload repository, the grant
# capabilities from the image lane, the GitHub auth flags from the client id), and filling the
# variables first makes a value from settings.json behave exactly as the same line in .env would.
# Reading it from the config volume is also what keeps a setting from depending on the box's
# docker-compose.yml, which lags whenever the checkout is not pulled: nothing here is passed through
# compose.
#
# Precedence: default < settings.json < environment. A variable the environment sets non-empty is
# left alone, so an emergency .env line still wins — and SERVE_SETTINGS_SOURCES records which won,
# so the server can say so at startup and on GET /admin/settings, and a stale .env line shows up.
#
# The variable for each key comes from the schema (generated from ServeSettings.kt, so the mapping
# is written once). Only the keys the schema lists for this container's role are read: the
# playground shares /config but must not, say, turn on the catalog MCP its role does not run.
# Applied best-effort: an unreadable or invalid file is reported and skipped, never fatal, because
# a box has to come up on what it has.
: "${SERVE_SETTINGS_FILE:=/config/settings.json}"
: "${SERVE_SETTINGS_SCHEMA:=/etc/compose-preview/settings.schema.json}"
apply_settings_file() {
  local file="$1" schema="$2" role="$3" sources=() applied=0 overridden=0 env value
  [[ "${file}" != "none" && -f "${file}" ]] || return 0
  if ! command -v jq > /dev/null 2>&1 || [[ ! -f "${schema}" ]]; then
    echo "entrypoint: warn: ${file} not applied — this image lacks jq or ${schema}" >&2
    return 0
  fi
  local pairs
  # One `VAR<TAB>value` line per setting the file sets, for this role. Booleans become 1/0 and
  # lists comma-joined; an empty list is the setting's own "nobody" spelling (`x-empty`, e.g.
  # `none` for SERVE_UI_BUILDER_ADMIN_ACTORS, whose default is not empty).
  if ! pairs="$(jq -r --arg role "${role}" --slurpfile schema "${schema}" '
      . as $doc
      | [$schema[0] | paths(type == "object" and has("x-env")) as $p
          | getpath($p) as $leaf
          | select(($leaf."x-roles" // ["preview"]) | index($role))
          | {path: [$p[] | select(. != "properties")], env: $leaf."x-env",
             empty: ($leaf."x-empty" // "")}]
      | .[]
      | . as $s
      | ($doc | getpath($s.path)) as $v
      | select($v != null)
      | [$s.env,
          (if ($v | type) == "boolean" then (if $v then "1" else "0" end)
           elif ($v | type) == "array" then
             ($v | join(",")) as $joined | if $joined == "" then $s.empty else $joined end
           else ($v | tostring) end)]
      | @tsv' "${file}" 2>&1)"; then
    echo "entrypoint: warn: ${file} is not valid settings JSON — not applied: ${pairs}" >&2
    return 0
  fi
  while IFS=$'\t' read -r env value; do
    [[ "${env}" =~ ^SERVE_[A-Z0-9_]+$ ]] || continue
    if [[ -n "${!env:-}" ]]; then
      sources+=("${env}=environment")
      overridden=$((overridden + 1))
    else
      export "${env}=${value}"
      sources+=("${env}=settings.json")
      applied=$((applied + 1))
    fi
  done <<< "${pairs}"
  # Variables the environment set that the file does not: reported as the environment's too, so
  # the server can tell "from .env" from "default" for every managed setting.
  local managed
  managed="$(jq -r --arg role "${role}" '[paths(type == "object" and has("x-env")) as $p
      | getpath($p) | select((."x-roles" // ["preview"]) | index($role)) | ."x-env"] | .[]' \
    "${schema}" 2>/dev/null || true)"
  while IFS= read -r env; do
    [[ "${env}" =~ ^SERVE_[A-Z0-9_]+$ && -n "${!env:-}" ]] || continue
    [[ " ${sources[*]} " == *" ${env}="* ]] || sources+=("${env}=environment")
  done <<< "${managed}"
  SERVE_SETTINGS_SOURCES="$(IFS=,; printf '%s' "${sources[*]}")"
  export SERVE_SETTINGS_SOURCES
  echo "entrypoint: ${file}: ${applied} setting(s) applied, ${overridden} overridden by the environment" >&2
}
settings_role="${SERVE_ROLE:-preview}"
[[ "${settings_role}" == "ui-builder" ]] && settings_role="preview"
apply_settings_file "${SERVE_SETTINGS_FILE}" "${SERVE_SETTINGS_SCHEMA}" "${settings_role}"
[[ "${SERVE_SETTINGS_FILE}" != "none" ]] && args+=(--settings-file "${SERVE_SETTINGS_FILE}")

# The Remote Compose player the viewer opens on, where a preview enables it (e.g. `cmp-android`,
# offered on catalogs whose live bundle carries rc-player-compose, and on document-only previews
# through the server's player daemon and its `lib-rc-players-android/`). Empty ⇒ the server's
# built-in order: androidx-embedded, then androidx-view, then camaelon-js.
[[ -n "${SERVE_RC_DEFAULT_PLAYER:-}" ]] &&
  args+=(--rc-default-player "${SERVE_RC_DEFAULT_PLAYER}")


# The public-server pillars. The prebuilt image has no catalog modules to build a
# Wasm app from, so its in-browser tier rides --catalogs: `serve` fetches each
# system's web/wasm/ from the trusted design-artifacts branch. (--wasm-dir is for
# the from-source image's local build.)
#
# The published catalog set is CONFIG, NOT IMAGE CONTENT. It lives in a catalogs.json
# on the mounted /config volume: which catalogs to serve, the repo each one's
# design-artifacts branch lives in, whether it's on the front door, and the front-page
# section it's published under. Editing that file (or POSTing to /admin/catalogs) is
# how a catalog is added — no image rebuild, no CLI release, no compose edit.
#
# The image carries only a SEED (/etc/compose-preview/catalogs.default.json), copied in
# on first boot when the config file doesn't exist yet — so a bare `docker run` with an
# empty volume still comes up serving the standard set, while an operator's existing
# config is never overwritten by an image pull.
: "${SERVE_CATALOGS_FILE:=/config/catalogs.json}"
if [[ "${SERVE_CATALOGS_FILE}" != "none" ]]; then
  if [[ ! -f "${SERVE_CATALOGS_FILE}" && -f /etc/compose-preview/catalogs.default.json ]]; then
    if mkdir -p "$(dirname "${SERVE_CATALOGS_FILE}")" 2>/dev/null &&
      cp /etc/compose-preview/catalogs.default.json "${SERVE_CATALOGS_FILE}" 2>/dev/null; then
      echo "entrypoint: seeded ${SERVE_CATALOGS_FILE} from the image default" >&2
    else
      # Read-only / unwritable config dir: serve the baked seed directly rather than
      # coming up with no catalogs at all. Admin writes will report they can't persist.
      SERVE_CATALOGS_FILE=/etc/compose-preview/catalogs.default.json
      echo "entrypoint: ${SERVE_CATALOGS_FILE} not writable — serving the baked default" >&2
    fi
  fi
  args+=(--catalogs-file "${SERVE_CATALOGS_FILE}")
fi
# Optional ADDITIONS to the config file, for a box that wants one extra catalog without
# editing its config: <system>@<owner>/<repo>, comma-separated. Unset by default — the
# config file is the source of truth. A system named in both keeps its config entry.
[[ -n "${SERVE_CATALOGS:-}" && "${SERVE_CATALOGS}" != "none" ]] && args+=(--catalogs "${SERVE_CATALOGS}")
[[ -n "${SERVE_CATALOGS_UNLISTED:-}" && "${SERVE_CATALOGS_UNLISTED}" != "none" ]] &&
  args+=(--catalogs-unlisted "${SERVE_CATALOGS_UNLISTED}")
# Catalog REGISTRY projects: <owner>/<repo>, comma-separated. Each nominated project publishes
# `.compose-preview/catalogs.json` on its default branch listing the catalogs it serves, and this
# box serves all of them — so a project onboarded there by pull request needs no edit here at all.
# Re-read on the SERVE_CATALOG_REFRESH cadence, so a catalog listed after boot is picked up without
# a restart. Entries may only serve from the nominated project's own branches. The document is read
# from HEAD (raw's alias for the default branch), falling back to main and master only if that does
# not answer — which covers a repository whose default branch points somewhere unintended. Append
# @<ref> to a nomination to pin a tag or branch explicitly.
[[ -n "${SERVE_CATALOG_REGISTRY:-}" && "${SERVE_CATALOG_REGISTRY}" != "none" ]] &&
  args+=(--catalog-registry "${SERVE_CATALOG_REGISTRY}")
# Top-level sites: <host>=<system>, comma-separated. A catalog this box already serves is ALSO
# reachable on a hostname of its own, where it presents as the only thing here (its landing at /,
# links inside the domain, no front door, /status scoped to it). Same sessions and same baked
# pixels — a site is a view of this server, not a second one, so it costs no extra memory or
# render. The reverse proxy in front must route the hostname here and hold a certificate for it;
# catalogs.json's "sites" says the same thing as durable config.
[[ -n "${SERVE_UI_BUILDER_HOST:-}" ]] && args+=(--ui-builder-host "${SERVE_UI_BUILDER_HOST}")
[[ -n "${SERVE_UI_BUILDER_START_URL:-}" ]] && args+=(--ui-builder-start-url "${SERVE_UI_BUILDER_START_URL}")
# /start on every other host (the catalog host and top-level sites): the CLI and project-previews guide.
[[ -n "${SERVE_CLI_START_URL:-}" ]] && args+=(--cli-start-url "${SERVE_CLI_START_URL}")
[[ -n "${SERVE_UI_BUILDER_IMPORT_ORIGINS:-}" ]] &&
  args+=(--ui-builder-import-origins "${SERVE_UI_BUILDER_IMPORT_ORIGINS}")
# A white-labelled builder on one more hostname (settings uiBuilder.profile.*). The rest of the
# profile is passed only with its host, so a stray name alone cannot fail the start.
if [[ -n "${SERVE_UI_BUILDER_PROFILE_HOST:-}" ]]; then
  args+=(--ui-builder-profile-host "${SERVE_UI_BUILDER_PROFILE_HOST}")
  [[ -n "${SERVE_UI_BUILDER_PROFILE_NAME:-}" ]] &&
    args+=(--ui-builder-profile-name "${SERVE_UI_BUILDER_PROFILE_NAME}")
  [[ -n "${SERVE_UI_BUILDER_PROFILE_CATALOGS:-}" ]] &&
    args+=(--ui-builder-profile-catalogs "${SERVE_UI_BUILDER_PROFILE_CATALOGS}")
  [[ -n "${SERVE_UI_BUILDER_PROFILE_ACCENT:-}" ]] &&
    args+=(--ui-builder-profile-accent "${SERVE_UI_BUILDER_PROFILE_ACCENT}")
  [[ -n "${SERVE_UI_BUILDER_PROFILE_HOME_URL:-}" ]] &&
    args+=(--ui-builder-profile-home-url "${SERVE_UI_BUILDER_PROFILE_HOME_URL}")
fi
# The builder at the ROOT of SERVE_UI_BUILDER_HOST (ui.example.com/<design>) instead of under /ui-builder/.
# Opt in once the served editor bundle reads its `ui-builder-base-path` meta; ignored without a host.
[[ -n "${SERVE_UI_BUILDER_HOST:-}" && ( "${SERVE_UI_BUILDER_HOST_ROOT:-}" == "1" || "${SERVE_UI_BUILDER_HOST_ROOT:-}" == "true" ) ]] &&
  args+=(--ui-builder-host-root)
[[ -n "${SERVE_SITES:-}" && "${SERVE_SITES}" != "none" ]] && args+=(--sites "${SERVE_SITES}")
# Runtime catalog administration (GET/POST /admin/catalogs, DELETE /admin/catalogs/<system>),
# gated by its own secret — never the browse token, which a public box hands to every visitor.
# Unset (the default) means the admin routes don't exist at all.
[[ -n "${SERVE_ADMIN_TOKEN:-}" ]] && args+=(--admin-token "${SERVE_ADMIN_TOKEN}")
[[ -n "${SERVE_ADMIN_READ_TOKEN:-}" ]] && args+=(--admin-read-token "${SERVE_ADMIN_READ_TOKEN}")
# Administrator identities are deployment policy. Empty disables cross-owner administration;
# settings.json's uiBuilder.adminActors or an explicit environment override enables it.
: "${SERVE_UI_BUILDER_ADMIN_ACTORS:=none}"
[[ "${SERVE_UI_BUILDER_ADMIN_ACTORS}" != "none" ]] &&
  args+=(--ui-builder-admin-actors "${SERVE_UI_BUILDER_ADMIN_ACTORS}")
# New UI-builder designs start `private` (the default) or `public` — readable by anyone with the
# link, never writable. An owner makes any one design private either way.
[[ -n "${SERVE_UI_BUILDER_DEFAULT_VISIBILITY:-}" ]] &&
  args+=(--ui-builder-default-visibility "${SERVE_UI_BUILDER_DEFAULT_VISIBILITY}")
# Aggregate view counts live beside catalog/trust config so container restarts and image updates do
# not erase engagement. Set to `none` to keep counters process-local.
: "${SERVE_ENGAGEMENT_FILE:=/config/engagement.json}"
[[ "${SERVE_ENGAGEMENT_FILE}" != "none" ]] && args+=(--engagement-file "${SERVE_ENGAGEMENT_FILE}")
# The public origin this box is reached at, stated once and used by everything that has to write a
# URL a person will click: the OAuth callback, and the UI-builder comment webhook's thread
# permalinks. Derived from DOMAIN when it is not pinned explicitly.
#
# Forwarded independently of whether GitHub OAuth is configured. It used to be passed only inside
# the credential block below, which meant a box with a DOMAIN and no OAuth fell back to the bind
# address and posted http://127.0.0.1:8080/... links into a chat channel — the one thing the
# notification exists to carry, unusable for everyone who received it.
github_auth_callback_base_url="${SERVE_GITHUB_AUTH_CALLBACK_BASE_URL:-}"
if [[ -z "${github_auth_callback_base_url}" && -n "${DOMAIN:-}" ]]; then
  github_auth_callback_base_url="https://${DOMAIN}"
fi
[[ -n "${github_auth_callback_base_url}" ]] &&
  args+=(--github-auth-callback-base-url "${github_auth_callback_base_url}")
if [[ -n "${SERVE_GITHUB_AUTH_CLIENT_ID:-}" ||
  -n "${SERVE_GITHUB_AUTH_CLIENT_SECRET:-}" ||
  -n "${SERVE_GITHUB_AUTH_COOKIE_SECRET:-}" ]]; then
  args+=(--github-auth-client-id "${SERVE_GITHUB_AUTH_CLIENT_ID:-}")
  args+=(--github-auth-client-secret "${SERVE_GITHUB_AUTH_CLIENT_SECRET:-}")
  args+=(--github-auth-cookie-secret "${SERVE_GITHUB_AUTH_COOKIE_SECRET:-}")
  [[ -n "${SERVE_GITHUB_AUTH_REPO:-}" ]] && args+=(--github-auth-repo "${SERVE_GITHUB_AUTH_REPO}")
  # Scope the auth cookies to the parent domain so ONE sign-in covers this host and every
  # SERVE_SITES hostname under it. With `none` the cookies stay host-only and each site host is
  # handed its own session by the pinned callback host instead (README: "Host-only sign-in by
  # handoff") — the choice for a domain that also hosts servers that aren't this one.
  #
  # Derived from DOMAIN, but only when sites are actually configured — a single-hostname box has
  # nothing to widen for, and a cookie domain is the blast radius of a session. Set it explicitly to
  # override, or to `none` to keep cookies host-only. Note the derivation is only as narrow as
  # DOMAIN itself: on a box whose DOMAIN is an apex, set this to the subdomain the sites live under
  # rather than letting one session span the whole zone.
  #
  # "Configured" means SERVE_SITES **or** a `sites` entry in the catalogs file. Reading only the env
  # var was right when that was the only way to declare a site; now that the committed config
  # delivers them (and /admin/sites publishes them), a box with sites and no SERVE_SITES would have
  # kept host-only cookies and silently withheld sign-in on every site host.
  github_auth_cookie_domain="${SERVE_GITHUB_AUTH_COOKIE_DOMAIN:-}"
  if [[ -z "${github_auth_cookie_domain}" && -n "${DOMAIN:-}" ]]; then
    # `none` is this file's documented "explicitly off" spelling for SERVE_SITES, so it must not
    # read as a configured site here either.
    sites_configured="${SERVE_SITES:-}"
    [[ "${sites_configured}" == "none" ]] && sites_configured=""
    if [[ -z "${sites_configured}" && "${SERVE_CATALOGS_FILE}" != "none" ]]; then
      sites_configured="$(sh /usr/local/bin/site-domains.sh "${SERVE_CATALOGS_FILE}" 2>/dev/null || true)"
    fi
    [[ -n "${sites_configured}" ]] && github_auth_cookie_domain="${DOMAIN}"
  fi
  [[ -n "${github_auth_cookie_domain}" && "${github_auth_cookie_domain}" != "none" ]] &&
    args+=(--github-auth-cookie-domain "${github_auth_cookie_domain}")
  [[ -n "${SERVE_GITHUB_AUTH_USERS:-}" ]] && args+=(--github-auth-users "${SERVE_GITHUB_AUTH_USERS}")
  # Admit every member of these GitHub orgs as a member too (e.g. `your-org`), so a team
  # gets edit access without anyone maintaining SERVE_GITHUB_AUTH_USERS.
  [[ -n "${SERVE_GITHUB_AUTH_ORGS:-}" ]] && args+=(--github-auth-orgs "${SERVE_GITHUB_AUTH_ORGS}")
  # With an allowlist set, admit every other GitHub account as a read-only UI-builder guest that can
  # ask for edit access through an agent grant. Guests count as signed out everywhere else.
  [[ "${SERVE_GITHUB_AUTH_GUESTS:-}" == "1" || "${SERVE_GITHUB_AUTH_GUESTS:-}" == "true" ]] &&
    args+=(--github-auth-guests)
  # Let every signed-in GitHub member create, edit and export UI-builder designs, and approve agent
  # grants for them, without push access to SERVE_GITHUB_AUTH_REPO. With no USERS/ORGS allowlist that
  # is any GitHub account. Playground and image uploads still require the repository.
  [[ "${SERVE_GITHUB_AUTH_OPEN_UI_BUILDER:-}" == "1" || "${SERVE_GITHUB_AUTH_OPEN_UI_BUILDER:-}" == "true" ]] &&
    args+=(--github-auth-open-ui-builder)
  # Unset asks for read:user only (plus read:org with SERVE_GITHUB_AUTH_ORGS). Only read-only
  # identity scopes (read:user, user:email, read:org) are accepted; repo is refused at startup.
  [[ -n "${SERVE_GITHUB_AUTH_SCOPE:-}" ]] && args+=(--github-auth-scope "${SERVE_GITHUB_AUTH_SCOPE}")
fi
# ui_builder_check_design's `guidelines` check: a model judges a design against the Android design
# guides, on this box's OpenRouter key. The server reads the key itself from
# SERVE_UI_BUILDER_GUIDELINES_OPENROUTER_KEY (never a flag, so it stays out of `ps`), and only the
# GitHub logins and orgs named here may spend it. Everyone else can run the same check in the
# editor with their own key.
[[ -n "${SERVE_UI_BUILDER_GUIDELINES_USERS:-}" ]] &&
  args+=(--ui-builder-guidelines-users "${SERVE_UI_BUILDER_GUIDELINES_USERS}")
[[ -n "${SERVE_UI_BUILDER_GUIDELINES_ORGS:-}" ]] &&
  args+=(--ui-builder-guidelines-orgs "${SERVE_UI_BUILDER_GUIDELINES_ORGS}")
[[ -n "${SERVE_UI_BUILDER_GUIDELINES_MODEL:-}" ]] &&
  args+=(--ui-builder-guidelines-model "${SERVE_UI_BUILDER_GUIDELINES_MODEL}")
[[ -n "${SERVE_UI_BUILDER_GUIDELINES_PICTURE_BUDGET:-}" ]] &&
  args+=(--ui-builder-guidelines-picture-budget "${SERVE_UI_BUILDER_GUIDELINES_PICTURE_BUDGET}")
[[ -n "${SERVE_UI_BUILDER_GUIDELINES_TRIAGE:-}" ]] &&
  args+=(--ui-builder-guidelines-triage "${SERVE_UI_BUILDER_GUIDELINES_TRIAGE}")
# The producer-trust store is CONFIG, on the same /config volume as catalogs.json — for the
# same reason. It used to live only in the image, which meant trusting a new producer needed a
# code change, a release and an image publish, while a *catalog* could be published at runtime in
# one HTTP call. That asymmetry made runtime catalog registration close to useless: the catalog
# served, but badged `unverified` until the image caught up.
#
# The image still carries the seed (/trust/producers.json) and it is copied to the volume on
# first boot only, never overwritten — so an operator edit, or a POST to /admin/trust (which
# rewrites this same file), survives every subsequent image roll. Falls back to serving the
# baked file read-only when /config isn't writable, exactly like the catalogs seed.
# `:=` fills it when SERVE_TRUST_STORE is unset OR empty (an older host compose passes ""), so a
# bare image pull self-heals a box without editing compose. Override with your own path to pin
# different producers, or the literal `none` to run trustless (catalogs then show Unverified).
# NB opt-out is `none`, not empty — empty deliberately falls back to the default.
#
# Seeding applies ONLY to the default path. An operator who names their own SERVE_TRUST_STORE and
# whose file is missing — a typo, an unmounted secret, a broken deploy — must NOT silently get the
# image's allowlist instead: with SERVE_ALLOW_RENDER_TRUSTED=1 that would execute producers they
# never configured. For an explicit override the file has to already be there, and a missing one
# keeps the old hard failure (the CLI exits non-zero on an absent --trust-store).
serve_trust_store_defaulted=0
[[ -z "${SERVE_TRUST_STORE:-}" ]] && serve_trust_store_defaulted=1
: "${SERVE_TRUST_STORE:=/config/producers.json}"
if [[ "${SERVE_TRUST_STORE}" != "none" ]]; then
  if [[ "${serve_trust_store_defaulted}" == 1 && ! -f "${SERVE_TRUST_STORE}" &&
    -f /trust/producers.json ]]; then
    if mkdir -p "$(dirname "${SERVE_TRUST_STORE}")" 2>/dev/null &&
      cp /trust/producers.json "${SERVE_TRUST_STORE}" 2>/dev/null; then
      echo "entrypoint: seeded ${SERVE_TRUST_STORE} from the image default" >&2
    else
      # Read-only /config (or a bind mount pointing somewhere unwritable): serve the baked store
      # rather than refusing to start. Admin trust writes will report themselves unpersisted.
      echo "entrypoint: ${SERVE_TRUST_STORE} not writable — using the baked trust store" >&2
      SERVE_TRUST_STORE=/trust/producers.json
    fi
  fi
  args+=(--trust-store "${SERVE_TRUST_STORE}")
fi
# The release tarball carries the matching Compose/Wasm catalog browser. It is a fallback, not a
# fake `preview-ui` catalog: the server projects it at `/wasm/<system>/` for each known catalog.
if [[ -f /opt/compose-preview-server/wasm-ui/index.html ]]; then
  args+=(--wasm-ui-dir /opt/compose-preview-server/wasm-ui)
fi
# The Compose UI builder is an independent application and route. Do not register it as a
# `preview-ui` catalog or as the `/wasm/<system>/` fallback above. When `SERVE_UI_BUILDER_EXTERNAL=1`,
# a dedicated `ui-builder` container owns `/config/ui-builder-state` and this process leaves it untouched.
if [[ -f /opt/compose-preview-server/ui-builder/index.html && "${SERVE_ROLE:-}" != "playground" && "${SERVE_UI_BUILDER_EXTERNAL:-0}" != "1" ]]; then
  args+=(--ui-builder-dir /opt/compose-preview-server/ui-builder)
  # Catalog publication does not imply authoring support. Enable only the explicitly reviewed
  # catalog adapters; this deployment carries M3, the Remote Compose M3 catalog, and Wear M3.
  #
  # The default is `m3-catalog` alone: Material 3 is the one catalog the builder defines and draws
  # itself, and it needs nothing beyond this image. Wear (`wear-m3`), Remote Compose (`remote-m3`)
  # and A2UI (`a2ui-catalog`) are opt-ins a deployment names in SERVE_UI_BUILDER_CATALOGS — each
  # carries a cost the image should not impose on every adopter (a Wear/Android native lane needs
  # Robolectric and an Android SDK). A deployment that wants them names its full set in its own `.env`.
  #
  # An explicit value is an operator's choice and is kept as written. The one exception is
  # `m3-catalog,remote-m3,wear-m3-catalog`, a broken image default that named Wear's delivery
  # system rather than its Builder id; it is corrected to `wear-m3` below. `wear-m3` is the
  # Builder's logical id — its delivery branch and Android compile bundle are `wear-m3-catalog`,
  # named by the native mapping further down — so the delivery-system id never belongs here.
  # SERVE_UI_BUILDER_WEAR=0 still strips `wear-m3` from whatever list is in force.
  #
  # These variables are the BASELINE the server starts from. catalogs.json's `uiBuilder` block,
  # maintained over PUT /admin/ui-builder/config, overrides them per catalog at startup
  # (ServeUiBuilderSettings.kt), so a catalog can be turned on or off without editing this .env.
  ui_builder_catalogs="${SERVE_UI_BUILDER_CATALOGS:-m3-catalog}"
  if [[ "${SERVE_UI_BUILDER_WEAR:-1}" == "0" ]]; then
    ui_builder_catalogs=",${ui_builder_catalogs},"
    ui_builder_catalogs="${ui_builder_catalogs//,wear-m3,/,}"
    ui_builder_catalogs="${ui_builder_catalogs#,}"
    ui_builder_catalogs="${ui_builder_catalogs%,}"
  elif [[ "${ui_builder_catalogs}" == "m3-catalog,remote-m3,wear-m3-catalog" ]]; then
    # The previous image release named Wear's delivery system, not the Builder catalog declared by
    # its policy. Migrate only that inherited broken default; custom allowlists remain untouched.
    ui_builder_catalogs="m3-catalog,remote-m3,wear-m3"
  fi
  args+=(--ui-builder-catalogs "${ui_builder_catalogs}")
  # Which of those may take their definition from the catalog repository's own published
  # `ui-builder.json` rather than from the catalog this build writes in Kotlin: `all`, `none`, or a
  # subset of the list above.
  #
  # DEFAULT `remote-m3`: that catalog is served from the `ui-builder.json` its own repository
  # publishes. The other two are not, for different reasons, and all three are measured against the
  # frozen goldens with .github/scripts/ui-builder-equivalence.sh rather than assumed:
  #
  #   remote-m3   IN. 0 differences, 0 unstated facts, 0 unusable exemptions and 0 unreviewed
  #               fields under `--strict`, against the document the delivery branch carries. 28
  #               record components, a 26-entry menu.
  #
  #               IT COSTS `remote-m3/lottie`, and that is a decision rather than an oversight.
  #               The published catalog cannot offer it — an asset player has no component call for
  #               the record to find, and `remote-m3/` is not one of the donor namespaces
  #               `withBuilderVocabulary` unions back in — so a new author cannot place a Lottie
  #               animation and a document holding one fails validation as UNKNOWN_COMPONENT. The
  #               differences list said "NOT deliberate — a stated cutover blocker" until this
  #               change accepted the loss to get the published path serving traffic. Restoring it
  #               is work in wear-m3-catalog: issue #795.
  #
  #               A SECOND COST IS UNVERIFIED AND WORTH KNOWING BEFORE YOU RESTART A BOX WITH
  #               SAVED WORK ON IT. Changing a catalog's source changes its reference, and
  #               `ProductionUiBuilderRuntime.resolve` accepts only the exact current one, so any
  #               persisted `remote-m3` design pinned to the synthesised catalog becomes
  #               CATALOG_UNAVAILABLE with no upgrade path. Whether this deployment has such
  #               designs is not knowable from the repository. Issue #796.
  #   wear-m3     IN, since #807. 0 differences under `--strict` against a fixture re-captured
  #               from the catalog repository, with its 82 acceptance entries each pinning both
  #               values, and a `--strict` row in the ui-builder-contract job beside the others.
  #               Two of those entries record a KNOWN-WRONG shelf (`app-scaffold`, `time-text`),
  #               a file-level `@file:CatalogGroup` collision that belongs upstream — see
  #               wear-m3-catalog#491. They are differences to DELETE when it is fixed, not to
  #               amend.
  #   m3-catalog  IN. This paragraph said NO until this change, on a premise that had stopped
  #               being true, so the reasoning is worth keeping rather than just the verdict.
  #
  #               It publishes a 188 KB file the gate scores ZERO differences on under `--strict`,
  #               declaring 110 components with a 102-entry menu over 39 shelves, and its 112
  #               acceptance entries all carry the full `{field, why, policy, frozen}` shape — both
  #               values pinned, so a moved value fails the gate rather than passing under a
  #               blanket waiver. None of the 112 records a blocker.
  #
  #               THE OBJECTION THAT USED TO STAND HERE was that it declares ZERO builtins, so a
  #               catalog composed from it has no screen root to put any component into, and that
  #               somebody had to decide whether the builder materialises its own vocabulary or the
  #               catalog declares it anyway. That decision was already made and shipped in #664:
  #               `ProductionUiBuilderRuntime.withBuilderVocabulary` hands a published catalog every
  #               `BUILDER_NAMESPACES` component (`layout/`, `shape/`, `asset/`, `remote-compose/`)
  #               its donor offers and it does not — additively, catalog wins every collision, with
  #               the donor's asset registry and menu shelves travelling along. The donor for a
  #               published `m3-catalog` is the synthesised `m3-catalog`, which has all sixteen.
  #
  #               `PublishedM3CatalogEquivalenceTest."a published catalog is still served the
  #               builder's own vocabulary"` pins exactly that, against this catalog, and asserts
  #               the source stays `published`. The catalog's policy — that declaring `layout/box`
  #               "would be this catalog claiming to own the builder's own vocabulary" — is right,
  #               and the server is what honours it.
  #
  # Naming a catalog turns it on and removing it turns it off, in this one variable. Reversing it
  # used to mean asking another repository to withdraw a file; that is what this lever exists to
  # avoid — though see #796 before assuming a reversal is free for saved designs.
  # DERIVED FROM THE SERVED LIST, not written independently of it.
  # `ServeCommandOptions.uiBuilderPublishedCatalogs` REFUSES a published id that
  # `--ui-builder-catalogs` does not serve — `require(unknown.isEmpty())`, so a startup failure
  # rather than a warning, on the grounds that naming an unserved catalog is a typo with a silent
  # failure mode. That is right, and it means these two defaults cannot be chosen separately: an
  # operator who drops the Wear/Android lane with SERVE_UI_BUILDER_WEAR=0 (a supported override,
  # and one this image's own tests exercise) would otherwise have to know that a second variable
  # needs narrowing too, or the box would not boot.
  #
  # Both published catalogs are derived the same way, by intersecting the served list with the
  # set that HAS a usable published file. Adding wear-m3 to a literal string would have
  # reintroduced exactly the startup failure the paragraph above describes, one catalog later.
  ui_builder_served=",${ui_builder_catalogs},"
  # The catalogs served from their own published file unless told otherwise. One list for the
  # derivation below AND for the server, which applies it to a catalog catalogs.json's `uiBuilder`
  # block starts serving (--ui-builder-published-default, passed below), so the two can never
  # disagree.
  ui_builder_published_default="m3-catalog remote-m3 wear-m3 remote-widgets"
  if [[ -n "${SERVE_UI_BUILDER_PUBLISHED_CATALOGS:-}" ]]; then
    ui_builder_published="${SERVE_UI_BUILDER_PUBLISHED_CATALOGS}"
    if [[ "${ui_builder_published}" == "m3-catalog,remote-m3,wear-m3-catalog" ]]; then
      # #994 documented this exact value before the logical/delivery identity distinction was
      # corrected. It can only have been the broken image default, not a meaningful custom subset.
      ui_builder_published="m3-catalog,remote-m3,wear-m3"
    fi
  else
    ui_builder_published=""
    # `remote-widgets` (Mobile Launcher Widgets, published from yschimke/remote-m3-catalog beside
    # remote-m3) has NO built-in catalog in this build at all: the builder knows its launcher root,
    # exporter and hello template, but its definition only exists as the `ui-builder.json` its
    # delivery branch publishes. So a box that serves it must take it from there, and it is derived
    # here like the others rather than left for an operator to remember in a second variable.
    for candidate in ${ui_builder_published_default}; do
      if [[ "${ui_builder_served}" == *",${candidate},"* ]]; then
        ui_builder_published="${ui_builder_published:+${ui_builder_published},}${candidate}"
      fi
    done
    ui_builder_published="${ui_builder_published:-none}"
  fi
  args+=(--ui-builder-published-catalogs "${ui_builder_published}")
  # Keep collaborative designs on the deployment's persistent config volume by default. `none`
  # remains an explicit escape hatch for a static-only builder shell.
  args+=(--ui-builder-state-dir "${SERVE_UI_BUILDER_STATE_DIR:-/config/ui-builder-state}")
  # The component record the Compose export generates from. Until it shipped, this image passed
  # none, so `composeCode` was false and the builder withdrew the export action on every deployed
  # box — the code pane, the export tool and the native render all refuse without it.
  #
  # `m3-catalog` only, deliberately. `remote-m3` has no record and is not meant to: Remote Compose
  # is kept out of the Compose exporter by design, and the capability is advertised per catalog, so
  # naming one here enables it there and leaves the other honestly unable.
  UI_BUILDER_RECORD="${SERVE_UI_BUILDER_COMPONENTS:-/opt/compose-preview-server/ui-builder-components/m3-catalog-components-v1.json}"
  if [[ -f "${UI_BUILDER_RECORD}" ]]; then
    args+=(--ui-builder-components "m3-catalog=${UI_BUILDER_RECORD}")
  fi
  # Which served bundle each builder catalog's designs are COMPILED against for the native preview.
  #
  # `wear-m3` is the reason this exists. Its interactive canvas uses the Compose Multiplatform port
  # of Wear Material 3, while native verification deliberately compiles the generated Kotlin against
  # genuine AndroidX Wear Compose from a different repository's catalog. That bundle is Android, so
  # mapping it here also sends the compile to the Robolectric daemon rather than to Skiko.
  #
  # A catalog absent from the map compiles against a served catalog of its own name, which is what
  # `m3-catalog` has always done and why it is not listed.
  #
  # The `wear-m3` mapping carried this lane through the period when `wear-m3` was not served: inert
  # while the catalog was off — nothing asked for a wear-m3 compile — and keeping it meant putting
  # `wear-m3` back in SERVE_UI_BUILDER_CATALOGS restores the whole lane in one variable rather than
  # producing a catalog whose native render silently compiles against the wrong bundle.
  args+=(--ui-builder-native-catalog "${SERVE_UI_BUILDER_NATIVE_CATALOGS:-wear-m3=wear-m3-catalog}")
  # The published default above, for a catalog catalogs.json's `uiBuilder` block starts serving.
  args+=(--ui-builder-published-default "${ui_builder_published_default// /,}")
  # The Wear opt-out is a fact about this machine, so catalogs.json's `uiBuilder` block must not be
  # able to undo it: tell the server which catalog it cannot serve, whatever the block says.
  if [[ "${SERVE_UI_BUILDER_WEAR:-1}" == "0" ]]; then
    args+=(--ui-builder-unavailable-catalogs wear-m3)
  fi
  # Which player draws a Wear widget design in that lane and on its design cards: `cmp-android`
  # (the server's default, used only where the bundle carries rc-player-compose) or `androidx`,
  # upstream's WearWidgetPreview. Empty ⇒ the server's default.
  [[ -n "${SERVE_UI_BUILDER_WIDGET_PLAYER:-}" ]] &&
    args+=(--ui-builder-widget-player "${SERVE_UI_BUILDER_WIDGET_PLAYER}")
  # Served catalogs offered as COMPONENT PACKS inside the builder's catalogs: `confetti-mobile=mobile`
  # puts Confetti's own composables on a shelf of their own in every Material 3 design, drawn as
  # placeholders on the canvas and rendered natively against the confetti-mobile bundle, and
  # `confetti-wear=wear` does the same for Wear screens against the confetti-wear bundle. The pack's
  # component record is read from the served catalog's own delivery branch (the published
  # components.json, or the one inside its live bundle), so nothing else needs configuring; a
  # catalog whose bundle predates records is logged as not offered until it republishes. Off by
  # default: admitting a pack is a per-deployment decision. See
  # docs/design/UI_BUILDER_COMPONENT_PACKS.md.
  [[ -n "${SERVE_UI_BUILDER_PACKS:-}" ]] && args+=(--ui-builder-packs "${SERVE_UI_BUILDER_PACKS}")
  # Outbound comment activity: a new thread, a reply and a resolution on any design's Talk board,
  # posted to one incoming-webhook URL so a reviewer who is not in the editor hears about it.
  # Nothing else fires — a reaction is one actor catching up, not news the room has to hear.
  #
  # TREAT THE VALUE AS A SECRET. A Slack, Teams or Google Chat hook URL carries its credential in
  # the path, so it belongs in the deployment's env file and never in a log line; the server
  # refuses anything but https (loopback aside) and identifies the hook by a digest.
  #
  # The format is named rather than sniffed from the hostname: a hook behind a relay or a workflow
  # runner has a host that says nothing about what parses the body at the far end.
  if [[ -n "${SERVE_UI_BUILDER_COMMENT_WEBHOOK:-}" ]]; then
    args+=(--ui-builder-comment-webhook "${SERVE_UI_BUILDER_COMMENT_WEBHOOK}")
    [[ -n "${SERVE_UI_BUILDER_COMMENT_WEBHOOK_FORMAT:-}" ]] &&
      args+=(--ui-builder-comment-webhook-format "${SERVE_UI_BUILDER_COMMENT_WEBHOOK_FORMAT}")
  fi
  # Web Push: a reply, an @mention or a review verdict, pushed to a signed-in person's installed
  # browser. Offered whenever GitHub sign-in is configured; nobody receives anything until they turn
  # it on in Settings. The VAPID key pair is generated on first start and kept in the UI-builder
  # state directory; pin it here when that directory is not durable, because a new pair silently
  # strands every existing subscriber. The private key is a SECRET. The box needs outbound HTTPS to
  # the push services (fcm.googleapis.com, *.push.services.mozilla.com, web.push.apple.com, …).
  # See docs/serve/NOTIFICATIONS.md.
  [[ "${SERVE_WEB_PUSH:-1}" == "0" ]] && args+=(--no-web-push)
  [[ -n "${SERVE_VAPID_SUBJECT:-}" ]] && args+=(--vapid-subject "${SERVE_VAPID_SUBJECT}")
  if [[ -n "${SERVE_VAPID_PUBLIC_KEY:-}" || -n "${SERVE_VAPID_PRIVATE_KEY:-}" ]]; then
    args+=(--vapid-public-key "${SERVE_VAPID_PUBLIC_KEY:-}" --vapid-private-key "${SERVE_VAPID_PRIVATE_KEY:-}")
  fi
fi
# The dedicated container holds the designs, so this process must not open a store of its own: the
# `catalogs.json` editor pin alone would otherwise give it one, defaulting to the same
# `ui-builder-state` directory beside /config/catalogs.json that the builder's container owns. Agents'
# `ui_builder_*` MCP calls here then edited a second copy the editor never saw. With
# SERVE_UI_BUILDER_UPSTREAM_URL (http://ui-builder:8080 on preview.coo.ee) those calls are answered
# by that container instead; without it, this /mcp lists no builder tools.
if [[ "${SERVE_UI_BUILDER_EXTERNAL:-0}" == "1" && "${SERVE_ROLE:-}" != "ui-builder" ]]; then
  args+=(--ui-builder-state-dir none)
  [[ -n "${SERVE_UI_BUILDER_UPSTREAM_URL:-}" ]] && args+=(--ui-builder-upstream "${SERVE_UI_BUILDER_UPSTREAM_URL}")
fi
# Explicit per-catalog apps remain additive and take precedence over the packaged fallback.
[[ -n "${SERVE_WASM_DIR:-}" ]] && args+=(--wasm-dir "${SERVE_WASM_DIR}")
# Trusted server-side re-render — ON by default, and cheap: for a Trusted catalog
# that carries an executable `liveBundle` (the desktop CMP `compose-m3` does), serve
# fetches that bundle from the trusted branch and launches a render daemon straight
# from it — NO source checkout, NO Gradle build. So a bare image pull "just works"
# with live CMP; set SERVE_ALLOW_RENDER_TRUSTED=0 to opt out (Wasm still carries CMP).
# Safe/fail-closed: only Trusted catalogs execute, and a catalog with no runnable
# bundle (the Android wear/remote) simply falls back to baked PNG.
: "${SERVE_ALLOW_RENDER_TRUSTED:=1}"
[[ -n "${SERVE_REVISIONS_ALLOW:-}" ]] && args+=(--revisions-allow "${SERVE_REVISIONS_ALLOW}")
if [[ "${SERVE_ALLOW_RENDER_TRUSTED}" == "1" || "${SERVE_ALLOW_RENDER_TRUSTED}" == "true" ]]; then
  args+=(--allow-render-trusted)
  # Optional SOURCE-BUILD FALLBACK (not needed for the bundle path above). For a
  # catalog that declares a Gradle `source` but no `liveBundle`, the prebuilt image
  # has no checkout to worktree from; set SERVE_CATALOG_SOURCE_REPO to clone one and
  # point serve at it with --catalog-source-root. This DOES pay a one-time cold Gradle
  # build at startup — leave it unset (the default) unless you specifically need the
  # source path; the bundle path covers the published catalogs with no build.
  if [[ -n "${SERVE_CATALOG_SOURCE_REPO:-}" ]]; then
    src_root="${SERVE_CATALOG_SOURCE_ROOT:-/catalog-src}"
    src_ref="${SERVE_CATALOG_SOURCE_REF:-main}"
    if [[ ! -d "${src_root}/.git" ]]; then
      echo "entrypoint: cloning ${SERVE_CATALOG_SOURCE_REPO}@${src_ref} → ${src_root} for trusted live render" >&2
      git clone --branch "${src_ref}" "https://github.com/${SERVE_CATALOG_SOURCE_REPO}.git" "${src_root}"
    else
      git -C "${src_root}" fetch --quiet origin "${src_ref}" && \
        git -C "${src_root}" checkout --quiet -B "${src_ref}" "origin/${src_ref}" || \
        echo "entrypoint: refresh of ${src_root} failed — building from the existing checkout" >&2
    fi
    args+=(--catalog-source-root "${src_root}")
  fi
fi

# Playground compile lane. Off by default because it compiles and runs visitor-supplied Kotlin.
# SERVE_PLAYGROUND=1 enables it with NOTHING pinned: the editor offers a runtime selector over the
# catalogs this host already serves, and the chosen catalog's bundle backend picks the renderer and
# the dependencies. SERVE_PLAYGROUND_BUNDLE still pins a default (a served catalog system id like
# `compose-m3`, or a local .bundle path) and the two compose — a pinned bundle becomes the
# selector's preselected "Server default" entry.
# A public server must be admitted by one of the two postures the CLI gate accepts — GitHub auth
# configured (repo-access-gated), or a sandbox profile that passes the preflight — otherwise serve
# refuses the lane and `/playground` shows an explanatory disabled page.
[[ -n "${SERVE_PLAYGROUND:-}" && "${SERVE_PLAYGROUND}" != "0" ]] &&
  args+=(--playground)
# The same compile engine WITHOUT the public playground: the UI builder's native preview and inline
# Remote Compose capture compile through it, while `/playground`, the run route and `/pg/` stay
# unmounted. Every SERVE_PLAYGROUND_* knob below still configures the engine; a pinned bundle no
# longer implies the public page once this is set.
[[ -n "${SERVE_COMPILE_ENGINE:-}" && "${SERVE_COMPILE_ENGINE}" != "0" ]] &&
  args+=(--compile-engine)
# Split deployment: the `playground` compose service runs this image with SERVE_ROLE=playground and
# serves only the playground's paths; the main `preview` service sets SERVE_PLAYGROUND_EXTERNAL=1
# so its pages still link to the editor that sibling serves. See README "Playground in its own
# container".
[[ -n "${SERVE_PLAYGROUND_EXTERNAL:-}" && "${SERVE_PLAYGROUND_EXTERNAL}" != "0" ]] &&
  args+=(--playground-external)
[[ -n "${SERVE_PLAYGROUND_CATALOG_LIMIT:-}" ]] &&
  args+=(--playground-catalog-limit "${SERVE_PLAYGROUND_CATALOG_LIMIT}")
[[ -n "${SERVE_PLAYGROUND_BUNDLE:-}" ]] &&
  args+=(--playground-bundle "${SERVE_PLAYGROUND_BUNDLE}")
[[ -n "${SERVE_PLAYGROUND_ANDROID_BUNDLE:-}" ]] &&
  args+=(--playground-android-bundle "${SERVE_PLAYGROUND_ANDROID_BUNDLE}")
[[ -n "${SERVE_PLAYGROUND_SANDBOX:-}" ]] &&
  args+=(--playground-sandbox "${SERVE_PLAYGROUND_SANDBOX}")
[[ -n "${SERVE_PLAYGROUND_SANDBOX_MEMORY_MB:-}" ]] &&
  args+=(--playground-sandbox-memory-mb "${SERVE_PLAYGROUND_SANDBOX_MEMORY_MB}")
[[ -n "${SERVE_PLAYGROUND_SANDBOX_CPUS:-}" ]] &&
  args+=(--playground-sandbox-cpus "${SERVE_PLAYGROUND_SANDBOX_CPUS}")
[[ -n "${SERVE_PLAYGROUND_SANDBOX_PIDS:-}" ]] &&
  args+=(--playground-sandbox-pids "${SERVE_PLAYGROUND_SANDBOX_PIDS}")
[[ -n "${SERVE_PLAYGROUND_SANDBOX_TTL:-}" ]] &&
  args+=(--playground-sandbox-ttl "${SERVE_PLAYGROUND_SANDBOX_TTL}")
[[ -n "${SERVE_PLAYGROUND_SANDBOX_RO:-}" ]] &&
  args+=(--playground-sandbox-ro "${SERVE_PLAYGROUND_SANDBOX_RO}")
[[ -n "${SERVE_PLAYGROUND_COMPILE_SLOTS:-}" ]] &&
  args+=(--playground-compile-slots "${SERVE_PLAYGROUND_COMPILE_SLOTS}")
# Per-caller compile budget (issue #3214). Every other playground bound is a whole-host one, so
# without this one caller can hold every compile slot. Default 10/min, 1 concurrent; set
# SERVE_PLAYGROUND_RATE_LIMIT=0 to turn the limiter off. SERVE_TRUST_FORWARDED_FOR is only safe
# behind a reverse proxy that sets the final X-Forwarded-For entry from the peer address it saw —
# the bundled Caddy replaces the header outright, so docker-compose.yml defaults it to 1 there;
# empty or 0 keys on the socket peer. See the CLI flag's docs.
[[ -n "${SERVE_PLAYGROUND_RATE_LIMIT:-}" ]] &&
  args+=(--playground-rate-limit "${SERVE_PLAYGROUND_RATE_LIMIT}")
[[ -n "${SERVE_PLAYGROUND_CALLER_CONCURRENCY:-}" ]] &&
  args+=(--playground-caller-concurrency "${SERVE_PLAYGROUND_CALLER_CONCURRENCY}")
# Experimental stateful BTA editing: exactly one GitHub-authenticated lease across the host.
[[ "${SERVE_PLAYGROUND_EDITING:-0}" == "1" ]] && args+=(--playground-editing)
[[ -n "${SERVE_PLAYGROUND_EDIT_LEASE_TTL:-}" ]] &&
  args+=(--playground-edit-lease-ttl "${SERVE_PLAYGROUND_EDIT_LEASE_TTL}")
[[ -n "${SERVE_TRUST_FORWARDED_FOR:-}" && "${SERVE_TRUST_FORWARDED_FOR}" != "0" ]] &&
  args+=(--trust-forwarded-for)

# Bound concurrent live (daemon-backed) stream sessions by a PERMIT BUDGET — each live session
# charges permits by backend weight (a desktop CMP daemon = 1, a heavier Robolectric Android one = 2,
# see LiveSeatLimiter), so one heavy catalog can't hog a flat seat count and starve the cheap CMP
# lanes. An over-budget viewer is refused (WS 1013) rather than OOM-ing the box.
#
# The seat arithmetic, kept as a function so `test-derive-live-seats.sh` can exercise it with
# synthetic values instead of faking /proc/meminfo and /sys/fs/cgroup.
SEATS_PER_CPU=2
SEATS_FLOOR=2
SEATS_CEILING=32
# What a seat is assumed to cost, and what the host itself keeps. Named rather than inline so
# `test-derive-live-seats.sh` can assert the headroom invariant with the same numbers.
SEATS_MEM_RESERVE_MB=1024
SEATS_MEM_PER_SEAT_MB=1200
# Memory the budget must leave UNSPENT, as a percentage. Tracks the theme optimizer's
# `resumeMemoryAvailableFraction` (0.25) — see the note above the auto-derivation below.
SEATS_MEM_HEADROOM_PCT=25
derive_live_seats() {
  local eff_mb="$1" cpus="$2" usable_mb mem_seats cpu_seats seats
  mem_seats=${SEATS_FLOOR}
  if (( eff_mb > 0 )); then
    # Spend only part of the cgroup. Budgeting all of it is what sized boxes past the optimizer's
    # own resume threshold — see the note above the auto-derivation below.
    usable_mb=$(( eff_mb * (100 - SEATS_MEM_HEADROOM_PCT) / 100 ))
    mem_seats=$(( (usable_mb - SEATS_MEM_RESERVE_MB) / SEATS_MEM_PER_SEAT_MB ))
  fi
  # An unknown core count must not derive zero seats. Falling back to the memory figure keeps the
  # old behaviour exactly, which is the right answer when half the inputs are missing.
  if (( cpus > 0 )); then
    cpu_seats=$(( cpus * SEATS_PER_CPU ))
  else
    cpu_seats=${mem_seats}
  fi
  seats=$(( mem_seats < cpu_seats ? mem_seats : cpu_seats ))
  (( seats < SEATS_FLOOR )) && seats=${SEATS_FLOOR}
  (( seats > SEATS_CEILING )) && seats=${SEATS_CEILING}
  echo "${seats}"
}

# The server JVM's own heap ceiling, in MB, from the container's effective memory; 0 leaves the
# JVM's default (unknown memory).
#
# Without one the server took the JVM default, JAVA_TOOL_OPTIONS' MaxRAMPercentage=70, which is
# sized for a JVM that has the container to itself. This one shares it with its render daemons, and
# the seat budget above assumes it keeps about SEATS_MEM_RESERVE_MB. On preview.coo.ee (32 GB) that
# ceiling was 22 GB and G1 used it: 7-10 GB resident around a live heap of 1.7 GB, plus 10 GB pushed
# to swap. A quarter of memory, held between SERVER_HEAP_FLOOR_MB and SERVER_HEAP_CEILING_MB, covers
# that live set more than twice, and never more than SERVER_HEAP_MAX_PCT of a small box.
# ExitOnOutOfMemoryError turns a cap that proves too small into a restart, not a dead listener.
SERVER_HEAP_PCT=25
SERVER_HEAP_FLOOR_MB=2048
SERVER_HEAP_CEILING_MB=4096
SERVER_HEAP_MAX_PCT=60
derive_server_heap_mb() {
  local eff_mb="$1" heap
  (( eff_mb > 0 )) || { echo 0; return; }
  heap=$(( eff_mb * SERVER_HEAP_PCT / 100 ))
  (( heap < SERVER_HEAP_FLOOR_MB )) && heap=${SERVER_HEAP_FLOOR_MB}
  (( heap > SERVER_HEAP_CEILING_MB )) && heap=${SERVER_HEAP_CEILING_MB}
  local most=$(( eff_mb * SERVER_HEAP_MAX_PCT / 100 ))
  (( heap > most )) && heap=${most}
  echo "${heap}"
}

# The container's usable memory in MB: the tighter of the cgroup limit (v2, then v1) and physical
# RAM, so an "unlimited" sentinel (a huge number or the literal "max") falls back to the real total.
# 0 when neither is readable.
effective_memory_mb() {
  local mem_total_mb=0 limit_bytes="" mem_limit_mb=0
  if [[ -r /proc/meminfo ]]; then
    mem_total_mb=$(awk '/^MemTotal:/ {printf "%d", $2/1024}' /proc/meminfo 2>/dev/null || echo 0)
  fi
  if [[ -r /sys/fs/cgroup/memory.max ]]; then
    limit_bytes=$(cat /sys/fs/cgroup/memory.max 2>/dev/null)          # cgroup v2
  elif [[ -r /sys/fs/cgroup/memory/memory.limit_in_bytes ]]; then
    limit_bytes=$(cat /sys/fs/cgroup/memory/memory.limit_in_bytes 2>/dev/null)  # cgroup v1
  fi
  if [[ "${limit_bytes}" =~ ^[0-9]+$ ]]; then
    mem_limit_mb=$(( limit_bytes / 1024 / 1024 ))
  fi
  if (( mem_limit_mb > 0 && mem_total_mb > 0 )); then
    echo $(( mem_limit_mb < mem_total_mb ? mem_limit_mb : mem_total_mb ))
  elif (( mem_limit_mb > 0 )); then
    echo "${mem_limit_mb}"
  else
    echo "${mem_total_mb}"
  fi
}

# The CPU budget this container may actually use.
#
# `nproc` does not answer that. It reports the processors *visible* to this process — the affinity
# mask — so a container constrained with `docker --cpus 2` (or any equivalent CFS quota) that has
# not also had its cpuset narrowed reports the host's core count. On a 16-core host that derived up
# to the 32-seat ceiling for a container entitled to two CPUs' worth of work, which is the same
# class of mistake as sizing from memory alone: a budget the box cannot work.
#
# So read the quota the way the memory path already reads its limit, and take the tighter of the
# two. cgroup v2 puts `<quota|max> <period>` in one file; v1 splits it across two, with `-1` for
# unlimited. Anything unreadable or non-numeric — including the literal `max` — leaves the visible
# count as the answer, which is the pre-existing behaviour and the right one when the input is
# missing rather than permissive.
#
# The file paths are parameters so the tests can drive both cgroup versions without a container.
effective_cpus() {
  local visible="${1:-0}" quota="" period="" quota_cpus=0
  local v2="${CPU_MAX_FILE:-/sys/fs/cgroup/cpu.max}"
  local v1_quota="${CPU_QUOTA_FILE:-/sys/fs/cgroup/cpu/cpu.cfs_quota_us}"
  local v1_period="${CPU_PERIOD_FILE:-/sys/fs/cgroup/cpu/cpu.cfs_period_us}"
  if [[ -r "${v2}" ]]; then
    read -r quota period < "${v2}" 2>/dev/null || true
  elif [[ -r "${v1_quota}" && -r "${v1_period}" ]]; then
    quota="$(cat "${v1_quota}" 2>/dev/null || true)"
    period="$(cat "${v1_period}" 2>/dev/null || true)"
  fi
  if [[ "${quota}" =~ ^[0-9]+$ && "${period}" =~ ^[0-9]+$ ]] && (( period > 0 )); then
    # Rounded DOWN, then floored at 1. Down because this figure exists to BOUND the budget and the
    # smaller answer is the safe one; floored at 1 because a sub-single-CPU quota is still a
    # container that renders, and 0 would read as "unknown" and be ignored entirely. The seat floor
    # in `derive_live_seats` is what actually decides the low end.
    quota_cpus=$(( quota / period ))
    (( quota_cpus < 1 )) && quota_cpus=1
  fi
  if (( quota_cpus > 0 && visible > 0 && quota_cpus < visible )); then
    echo "${quota_cpus}"
  elif (( quota_cpus > 0 && visible <= 0 )); then
    echo "${quota_cpus}"
  else
    echo "${visible}"
  fi
}

# When SERVE_LIVE_SEATS is unset we AUTO-DERIVE the budget from the box: reserve ~1 GB for the serve
# host + OS, budget ~1.2 GB of headroom per permit, and take the SMALLER of what memory affords and
# what the CPUs afford — over only PART of the cgroup, never all of it.
#
# **Budgeting the whole cgroup sized boxes into permanent optimizer suspension.** `mem_seats` used
# to be `(eff_mb - 1024) / 1200`, so the implied budget (`1024 + seats*1200`) landed within one seat
# of the entire limit: the derivation targeted ~93-96% utilisation by construction. The theme
# optimizer refuses to resume below `resumeMemoryAvailableFraction` (0.25) of memory free, so on any
# box where memory was the binding side those two could never both hold. Measured on a production
# host (~11 GiB, 8 cores, deriving 8 seats): 15.5% cgroup memory available against a 0.15 stop and a 0.25
# resume — 153 host suspensions to 48 resumes and 2.57 h of cumulative admission wait, while the
# HOST sat 55% free. Nothing failed; background theme optimisation simply stopped making progress.
#
# So spend at most `100 - SEATS_MEM_HEADROOM_PCT` percent. Because `seats*1200 <= usable - 1024`,
# the budget is `<= usable`, which bounds projected utilisation at 75% and leaves the optimizer the
# 25% it needs to resume. The one deliberate exception is SEATS_FLOOR: a 4 GB box still derives 2
# seats and still exceeds the headroom, because a reference box that cannot run two cheap CMP
# sessions is worse than one whose optimizer throttles.
#
# **Memory alone was the wrong input.** A permit buys a render daemon, and a render is CPU-bound —
# so a box with plenty of RAM and few cores derived a budget it could not actually work, while the
# [2, 8] clamp meant a large box stopped scaling entirely. Measured on a production host (48 GiB
# limit, 8 cores): memory afforded 40 permits, the clamp allowed 8, and the box ran a fifth of what
# its cores could have driven.
#
# `SEATS_PER_CPU` of 2 is one Android daemon per core, since Android costs two permits and is the
# heaviest backend. A render is not purely on-CPU — it waits on daemon startup and I/O — so one
# renderable slot per core would leave cores idle, and much more than two would thrash them.
#
# The floor of 2 keeps the reference 4 GB box running two cheap CMP sessions concurrently. The
# ceiling is now 32 rather than 8: still a bound (a runaway derivation should not spawn daemons
# without limit) but one a real box reaches rather than one every serious box exceeds.
# Set SERVE_LIVE_SEATS explicitly to override, or 0 for unbounded.
if [[ -z "${SERVE_LIVE_SEATS:-}" ]]; then
  # Effective memory = the tighter of the cgroup limit and physical RAM (0 = unknown → ignore).
  eff_mb="$(effective_memory_mb)"
  visible_cpus=$(nproc 2>/dev/null || echo 0)
  # The quota, not just the affinity mask — see [effective_cpus].
  cpus="$(effective_cpus "${visible_cpus}")"
  SERVE_LIVE_SEATS="$(derive_live_seats "${eff_mb}" "${cpus}")"
  quota_note=""
  (( cpus < visible_cpus )) && quota_note=" quota-limited from ${visible_cpus}"
  # Publish the projected utilisation too: it is the number that decides whether the optimizer can
  # resume, and its absence is why a box sized past its own threshold looked correctly configured.
  util_note=""
  (( eff_mb > 0 )) && util_note=", ~$(( (SEATS_MEM_RESERVE_MB + SERVE_LIVE_SEATS * SEATS_MEM_PER_SEAT_MB) * 100 / eff_mb ))% of memory budgeted"
  echo "entrypoint: auto live-seat budget ${SERVE_LIVE_SEATS}" \
    "(effective mem ${eff_mb} MB, ${cpus} cpus${quota_note}${util_note})" >&2
fi
[[ -n "${SERVE_LIVE_SEATS}" ]] && args+=(--live-seats "${SERVE_LIVE_SEATS}")
# The server JVM's heap ceiling (derive_server_heap_mb), through the start script's
# COMPOSE_PREVIEW_SERVER_OPTS so the render daemons, which inherit JAVA_TOOL_OPTIONS, keep their
# own. SERVE_SERVER_HEAP_MB sets it explicitly; 0 leaves the JVM's default.
if [[ -z "${SERVE_SERVER_HEAP_MB:-}" ]]; then
  SERVE_SERVER_HEAP_MB="$(derive_server_heap_mb "$(effective_memory_mb)")"
fi
if [[ "${SERVE_SERVER_HEAP_MB}" =~ ^[1-9][0-9]*$ ]]; then
  export COMPOSE_PREVIEW_SERVER_OPTS="${COMPOSE_PREVIEW_SERVER_OPTS:-} -Xmx${SERVE_SERVER_HEAP_MB}m"
  echo "entrypoint: server heap capped at ${SERVE_SERVER_HEAP_MB} MB" >&2
fi
# Background (theme-optimizer) renders admitted at once, server-wide. Unset leaves the server's own
# derivation from the seat budget, which clamps at 3 — a ceiling reached at 8 seats, so a box with
# more than that stops widening this lane while everything else scales with it. The underlying knob
# is a system property, and this image bakes JAVA_TOOL_OPTIONS into its own ENV, so without this
# there was no way to set it short of rebuilding.
[[ -n "${SERVE_BACKGROUND_RENDERS:-}" ]] &&
  args+=(--background-renders "${SERVE_BACKGROUND_RENDERS}")
if [[ "${SERVE_ACCEPT_BUNDLES:-}" == "1" || "${SERVE_ACCEPT_BUNDLES:-}" == "true" ]]; then
  args+=(--accept-bundles)
  [[ -n "${SERVE_ACCEPT_BUNDLES_FROM:-}" ]] &&
    args+=(--accept-bundles-from "${SERVE_ACCEPT_BUNDLES_FROM}")
fi

# Document lane: accept a generated Remote Compose / Lottie document and hand back an expiring
# permalink (GET /docs, POST /docs, GET /d/<id>). Data-only — the document is played back by a
# player in the visitor's browser, so nothing runs on the box. Off unless asked for.
if [[ "${SERVE_ACCEPT_DOCS:-}" == "1" || "${SERVE_ACCEPT_DOCS:-}" == "true" ]]; then
  args+=(--accept-docs)
  [[ -n "${SERVE_DOC_TTL:-}" ]] && args+=(--doc-ttl "${SERVE_DOC_TTL}")
  [[ -n "${SERVE_ACCEPT_DOCS_FROM:-}" ]] &&
    args+=(--accept-docs-from "${SERVE_ACCEPT_DOCS_FROM}")
fi

# Image lane: accept a rendered preview PNG from an authenticated GitHub collaborator and serve it
# back at an embeddable /i/<id>.png (POST /images). Unlike the document lane above this is never
# anonymous — an uploader must present a GitHub token with access to SERVE_IMAGE_UPLOAD_REPO (which
# falls back to SERVE_GITHUB_AUTH_REPO), and the lane refuses to start without one. Reading stays
# open, because GitHub's image proxy fetches a PR body's images anonymously.
# Unset means "on when the operator named the gate": naming SERVE_IMAGE_UPLOAD_REPO is not a
# preference about some other feature — that variable exists for nothing but this lane, so setting
# it and getting a box where POST /images 404s is never what was meant, and the failure is silent
# on both ends (no startup line, and an uploader's own 404 reads like a wrong --serve-url). The
# derivation cannot be widened to "any box that could gate uploads somehow": the repository also
# falls back to SERVE_GITHUB_AUTH_REPO, which a deployment sets for sign-in and the playground, so
# keying on that would open an upload lane on every box that merely enabled GitHub sign-in. An operator can still force either answer explicitly (`SERVE_ACCEPT_IMAGES=0` to
# name the repo and keep the lane shut, `=1` without a repository to get the server's own refusal,
# which is the honest failure).
if [[ -z "${SERVE_ACCEPT_IMAGES:-}" ]]; then
  if [[ -n "${SERVE_IMAGE_UPLOAD_REPO:-}" ]]; then
    SERVE_ACCEPT_IMAGES=1
  else
    SERVE_ACCEPT_IMAGES=0
  fi
fi

# The playground and ui-builder roles keep the lane off but still name its repository: the session
# cookie `preview` signs carries a fingerprint that includes it, and each role rejects any cookie
# whose fingerprint differs from its own. Without it, sign-in on the builder's own host (ui.coo.ee)
# loops: `preview` hands the session over, `ui-builder` refuses it, and the editor signs in again.
# Naming it without --accept-images opens nothing.
[[ ("${SERVE_ROLE:-}" == "playground" || "${SERVE_ROLE:-}" == "ui-builder") &&
  -n "${SERVE_IMAGE_UPLOAD_REPO:-}" && "${SERVE_ACCEPT_IMAGES:-}" != "1" && "${SERVE_ACCEPT_IMAGES:-}" != "true" ]] &&
  args+=(--image-upload-repo "${SERVE_IMAGE_UPLOAD_REPO}")

image_lane_on=0
if [[ "${SERVE_ACCEPT_IMAGES:-}" == "1" || "${SERVE_ACCEPT_IMAGES:-}" == "true" ]]; then
  args+=(--accept-images)
  # The flag alone is not a lane: the server needs a repository to gate uploads on, which is
  # SERVE_IMAGE_UPLOAD_REPO or the sign-in repo it falls back to. Same condition the server calls
  # `imageLaneConfigured`, and the grant capability below is fatal without it.
  if [[ -n "${SERVE_IMAGE_UPLOAD_REPO:-}" || -n "${SERVE_GITHUB_AUTH_REPO:-}" ]]; then
    image_lane_on=1
  fi
  [[ -n "${SERVE_IMAGE_UPLOAD_REPO:-}" ]] &&
    args+=(--image-upload-repo "${SERVE_IMAGE_UPLOAD_REPO}")
  [[ -n "${SERVE_IMAGE_TTL:-}" ]] && args+=(--image-ttl "${SERVE_IMAGE_TTL}")
  [[ -n "${SERVE_IMAGE_RATE_LIMIT:-}" ]] &&
    args+=(--image-rate-limit "${SERVE_IMAGE_RATE_LIMIT}")
  # Which GitHub token kinds may upload (app, personal, other-apps, installation). Unset takes the
  # server's default, which depends on whether SERVE_GITHUB_AUTH_* is configured; see README.md.
  [[ -n "${SERVE_IMAGE_UPLOAD_TOKENS:-}" ]] &&
    args+=(--image-upload-tokens "${SERVE_IMAGE_UPLOAD_TOKENS}")
fi

# Agent access grants: an agent with no credential POSTs /agent-access/request, prints a link and a
# verification code, and a human approves it in a browser — the agent then holds a short-lived,
# scoped, revocable bearer instead of this box's operator token. Approving requires a signed-in
# GitHub user here (SERVE_GITHUB_AUTH_* is what supplies the identity), so on the open profile the
# lane refuses to start without it rather than letting anonymous visitors mint credentials.
# Off unless asked for. See docs/design/AGENT_ACCESS_GRANTS.md.
# Unset means "on where it can work": the lane needs a human identity to approve against, which is
# exactly what SERVE_GITHUB_AUTH_* supplies, and on the open profile the server refuses to start
# without one rather than letting anonymous visitors mint credentials. So defaulting it to a flat
# `1` would take out every public box that has no OAuth app configured — while defaulting it off
# leaves the feature switched off on the one box it was built for. Deriving it from the approver's
# presence turns it on precisely where it is safe and useful, and an operator can still force either
# answer explicitly (`SERVE_AGENT_GRANTS=0` to opt out with auth configured, `=1` to insist without
# it and get the server's own refusal, which is the honest failure).
if [[ -z "${SERVE_AGENT_GRANTS:-}" ]]; then
  # There are exactly TWO ways to be an approver, and the server names both: a signed-in GitHub
  # visitor, or the holder of `--token` on a box that is not `--public`. Keying only on the first
  # left the lane switched off on every private token-gated deployment — a configuration
  # `buildAgentGrantStore` explicitly supports, and whose own refusal message recommends ("drop
  # --public (the --token holder then approves)").
  if [[ -n "${SERVE_GITHUB_AUTH_CLIENT_ID:-}" && -n "${SERVE_GITHUB_AUTH_CLIENT_SECRET:-}" &&
    -n "${SERVE_GITHUB_AUTH_COOKIE_SECRET:-}" ]]; then
    SERVE_AGENT_GRANTS=1
  elif [[ "${SERVE_PUBLIC:-}" != "1" && "${SERVE_PUBLIC:-}" != "true" &&
    -n "${SERVE_TOKEN:-}" ]]; then
    # Token-gated: the operator token IS the approver identity. Mirrors the posture test above,
    # which treats anything but 1/true as private and requires SERVE_TOKEN.
    SERVE_AGENT_GRANTS=1
  else
    SERVE_AGENT_GRANTS=0
  fi
fi

if [[ "${SERVE_AGENT_GRANTS:-}" == "1" || "${SERVE_AGENT_GRANTS:-}" == "true" ]]; then
  args+=(--agent-grants)
  [[ -n "${SERVE_AGENT_GRANT_SCOPES:-}" ]] &&
    args+=(--agent-grant-scopes "${SERVE_AGENT_GRANT_SCOPES}")
  # Independent of the scope ceiling above. Each named capability is admitted only when its
  # backing lane is enabled; the prebuilt image always carries the UI-builder lane, so its capabilities are
  # the default. Offering `ui-builder-destructive` only puts its box on the approval page: a grant
  # carries it only when the approver ticks it, and its deletes stay restorable from the trash.
  # `ui-builder-repair` is offered the same way: without it no grant can carry it, so an owner's
  # agent could never run `ui_builder_repair_design` on this image, and only the owner may approve it. The default is here rather than in docker-compose.yml so settings.json
  # (`agents.grantCapabilities`) can set it: it fills only what compose leaves empty.
  # >>> agent-grant-capabilities-default
  : "${SERVE_AGENT_GRANT_CAPABILITIES:=ui-builder-read,ui-builder-write,ui-builder-export,ui-builder-destructive,ui-builder-publish,ui-builder-repair${SERVE_IMAGE_UPLOAD_REPO:+,images}}"
  # <<< agent-grant-capabilities-default
  #
  # `images` is the one that can be fatal: the server refuses to start when it is offered on a box
  # with no image lane, because a human would tick a capability whose every upload then 404s. The
  # default adds it whenever SERVE_IMAGE_UPLOAD_REPO names a repository, which is one
  # variable short of the truth — `SERVE_ACCEPT_IMAGES=0` keeps the repository named and the lane
  # shut, a combination that file documents as supported. Drop it here, where both answers are
  # known, rather than let a documented configuration fail to boot. An operator who named the
  # capability by hand gets the same treatment and a line saying so, which beats a refusal to start
  # for a box that never wanted the lane.
  # >>> image-capability-guard
  if [[ "${image_lane_on:-0}" != "1" && "${SERVE_AGENT_GRANT_CAPABILITIES:-}" == *images* ]]; then
    SERVE_AGENT_GRANT_CAPABILITIES="$(printf '%s' "${SERVE_AGENT_GRANT_CAPABILITIES}" | tr ',' '\n' |
      grep -vx 'images' | paste -sd, -)"
    echo "entrypoint: dropped the 'images' agent-grant capability — this box does not run the" \
      "image lane (SERVE_ACCEPT_IMAGES is off, or no repository gates uploads). Name" \
      "SERVE_IMAGE_UPLOAD_REPO and leave SERVE_ACCEPT_IMAGES unset to run it." >&2
  fi
  # <<< image-capability-guard
  [[ -n "${SERVE_AGENT_GRANT_CAPABILITIES:-}" ]] &&
    args+=(--agent-grant-capabilities "${SERVE_AGENT_GRANT_CAPABILITIES}")
  [[ -n "${SERVE_AGENT_GRANT_MAX_TTL:-}" ]] &&
    args+=(--agent-grant-max-ttl "${SERVE_AGENT_GRANT_MAX_TTL}")
  [[ -n "${SERVE_AGENT_GRANT_MAX_ACTIVE:-}" ]] &&
    args+=(--agent-grant-max-active "${SERVE_AGENT_GRANT_MAX_ACTIVE}")
  [[ -n "${SERVE_AGENT_GRANT_RATE_LIMIT:-}" ]] &&
    args+=(--agent-grant-rate-limit "${SERVE_AGENT_GRANT_RATE_LIMIT}")
fi

# Remote, per-catalog MCP. This deliberately has its own switch: UI-builder MCP is an authoring
# surface with capability grants, while catalog MCP is a preview/live surface. The server refuses
# this flag unless the authenticated agent-grant flow above is also enabled.
if [[ "${SERVE_CATALOG_MCP:-}" == "1" || "${SERVE_CATALOG_MCP:-}" == "true" ]]; then
  args+=(--catalog-mcp)
fi

# The server's expensive optional work (ServeFeatureFlags.kt). The server reads these itself and
# treats each as OFF unless it is 1 or true; the image chooses the defaults here. The Native pane's
# Android runtime and the watch-face validator are ON unless the deployment sets them to false
# (settings.json's features.*, exported as 0): both run only on an explicit request — the pane
# opening or reloading, the Validate panel's Run button, ui_builder_validate_watch_face — never on
# an edit. A catalog's own faces on the Android runtime (wfRenderer dwf-apk) stay OFF unless set:
# that path still takes the render daemon down (watchface-tools#72).
export SERVE_NATIVE_PREVIEW="${SERVE_NATIVE_PREVIEW:-1}"
export SERVE_WATCH_FACE_VALIDATION="${SERVE_WATCH_FACE_VALIDATION:-1}"
export SERVE_CATALOG_NATIVE_RENDER="${SERVE_CATALOG_NATIVE_RENDER:-}"

# Extra Maven repositories the live-daemon classpath resolver may fetch from, beyond Maven Central +
# Google Maven. A served catalog whose module pulls deps from a non-default repo (e.g.
# meshcore-mobile's jitpack.io deps like usb-serial-for-android) otherwise has those coordinates
# skipped, so its live daemon can't build its classpath and the catalog falls back to baked PNGs.
# Defaults to the repos every baked live catalog needs: jitpack.io (meshcore-mobile's
# usb-serial-for-android etc.), the Apollo snapshots repo (Confetti's mapped Apollo artifacts), and
# Automattic's a8c-libs S3 repo (Pocket Casts' `com.automattic:eventhorizon`, which its
# `Theme.ThemeType` links against — without it the /pocketcasts live daemon dies on
# `NoClassDefFoundError: com/automattic/eventhorizon/AppThemeType` the moment a themed preview
# renders). Override with your own comma list to add another catalog's repo, or set `none` to send
# only Central + Google. Empty inherits this baked default.
: "${SERVE_EXTRA_MAVEN_REPOS:=https://jitpack.io,https://storage.googleapis.com/apollo-snapshots/m2,https://a8c-libs.s3.amazonaws.com/android}"
[[ "${SERVE_EXTRA_MAVEN_REPOS}" != "none" && -n "${SERVE_EXTRA_MAVEN_REPOS}" ]] &&
  args+=(--extra-maven-repos "${SERVE_EXTRA_MAVEN_REPOS}")

# The render guest's socket (render-run behind its vsock bridge, mounted from the host). A producer
# the trust store marks `"runner": "guest"` is rendered live only through it, in a VM with no
# network and no secret; unset, such producers serve their baked previews. `--render-run-provided`
# names what the guest image carries itself from the same render runtime, so it is never shipped.
# Not /opt/lib-renderer: this image adds window-core jars to it, so the guest gets its copy shipped.
[[ -n "${SERVE_RENDER_RUN_SOCKET:-}" ]] &&
  args+=(--render-run-socket "${SERVE_RENDER_RUN_SOCKET}"
    --render-run-provided "/opt/java/openjdk,/opt/lib-daemon-android,/opt/lib-daemon-desktop,/opt/lib-skiko,/opt/android-sdk,/opt/font-cache,/root/.m2/repository")

# Generous render/build timeout so a slow host's first render doesn't trip the
# CLI's 300s default (the warm cache is baked in, so it's normally fast anyway).
args+=(--timeout "${SERVE_TIMEOUT:-1800}")

# Optional: exit after N idle seconds (set SERVE_IDLE_EXIT>0) so a scale-to-zero
# platform can reclaim the instance. Default 0 = stay up.
if [[ -n "${SERVE_IDLE_EXIT:-}" && "${SERVE_IDLE_EXIT}" != "0" ]]; then
  args+=("--exit-when-idle=${SERVE_IDLE_EXIT}")
fi

# Keep the published catalogs fresh against their `design-artifacts/<system>` branches WITHOUT a
# restart: re-check each branch's head every SERVE_CATALOG_REFRESH seconds and re-fetch on change
# (via `git ls-remote`, no API rate limit). Defaults to the CLI's 600s; set 0 to disable (serve the
# boot snapshot until the container recycles). This is what lets a `design-artifacts.yml` regen
# reach a running host on its own — Watchtower only rolls the *image*, never the branch content.
[[ -n "${SERVE_CATALOG_REFRESH:-}" ]] && args+=(--catalog-refresh-interval "${SERVE_CATALOG_REFRESH}")
# RSS history is demand-activated: each feed request renews this inactivity lease. Once it expires,
# its branch worker sleeps while retaining the generated XML + shallow Git cache under /config.
[[ -n "${SERVE_CATALOG_FEED_IDLE:-}" ]] &&
  args+=(--catalog-feed-idle-timeout "${SERVE_CATALOG_FEED_IDLE}")

# Warmed theme renders survive a container recreation when this points at a mounted volume.
# Defaults beside catalogs.json (/config/theme-cache) — the server declines to persist at all
# rather than fall back to a temp dir, since a theme cache thrown away with the container costs
# disk and render time to buy nothing.
[[ -n "${SERVE_THEME_CACHE_DIR:-}" ]] && args+=(--theme-cache-dir "${SERVE_THEME_CACHE_DIR}")
[[ -n "${SERVE_THEME_CACHE_MAX_BYTES:-}" ]] &&
  args+=(--theme-cache-max-bytes "${SERVE_THEME_CACHE_MAX_BYTES}")
# One-shot: discard every persisted generation at startup. For when the pixels on the volume are
# known to be wrong (a base image that changed the installed fonts, say) — an ordinary renderer
# change needs no eviction, because entries from another build are withheld until a re-rendered
# sample agrees with them. Leave it set for one roll, then unset it: it fires on EVERY start.
if [[ "${SERVE_THEME_CACHE_EVICT:-}" == "1" || "${SERVE_THEME_CACHE_EVICT:-}" == "true" ]]; then
  args+=(--theme-cache-evict)
fi

# The heavy bytes a catalog fetches — its executable liveBundle, the per-preview splits and the
# externalised resource pool — kept on a volume so a rolled replica reads them instead of pulling
# ~100 MB per live catalog again. Unlike the theme cache, unset is NOT off: the server falls back
# to a temp-dir pool, which is what it always had. Only commit-pinned reads are cached.
[[ -n "${SERVE_CATALOG_CACHE_DIR:-}" ]] && args+=(--catalog-cache-dir "${SERVE_CATALOG_CACHE_DIR}")
[[ -n "${SERVE_CATALOG_CACHE_MAX_BYTES:-}" ]] &&
  args+=(--catalog-cache-max-bytes "${SERVE_CATALOG_CACHE_MAX_BYTES}")

# Operator-supplied JVM options, APPENDED to the image's own rather than replacing them.
#
# This exists because the obvious way to set a `composeai.*` system property on this deployment is
# a trap. The image bakes JAVA_TOOL_OPTIONS into its ENV (heap ceiling, daemon library dirs, render
# timeouts, sandbox boot), and setting JAVA_TOOL_OPTIONS from the compose file REPLACES that whole
# string — so the container comes up without its heap ceiling and without the paths the daemon lane
# needs, for the sake of one `-D`. The failure is silent and does not look related to the change.
#
# The workaround so far has been a dedicated CLI flag per knob (`--background-renders`,
# `--live-seats`), which is fine for the handful an operator sets often and does not scale: the
# twelve `composeai.serve.optimizer*` pressure thresholds are documented as "a property of the host,
# not of the code, and it needs to be settable without a rebuild", and on this image none of them
# were reachable at all. Appending covers the whole class, including knobs added later.
#
# Inherited by the daemon JVMs this process spawns, exactly as the baked options are — that is what
# makes it the right layer for a render-side property, and worth knowing before setting a heap flag
# here, which every sandbox would then take as its own.
#
#   SERVE_JAVA_OPTS=-Dcomposeai.serve.themeOptimizationIdleMillis=10000
#
# Last wins in JAVA_TOOL_OPTIONS, so an operator can also override a baked value rather than only
# add to it.
if [[ -n "${SERVE_JAVA_OPTS:-}" ]]; then
  export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} ${SERVE_JAVA_OPTS}"
  echo "entrypoint: appended SERVE_JAVA_OPTS to JAVA_TOOL_OPTIONS" >&2
fi

# Re-assert the daemon sidecar directories if the JAVA_TOOL_OPTIONS this container came up with
# lost them.
#
# The trap the append above documents has a second half. An operator who sets JAVA_TOOL_OPTIONS
# from the compose file replaces the baked string, and what that silently removes is not only the
# heap ceiling: it is the `-Dcomposeai.cli.lib*Dir` flags that are the ONLY way the render lanes
# find their sidecars. They live at /opt/lib-*, which is neither $APP_HOME (the start script does
# not export it) nor a classpath-relative path, so nothing else can locate them.
#
# The failure that produces is silent and reads like a content problem: catalogs still serve, still
# render, still look right — they just quietly stop offering live device/theme/knob controls, with
# `livebundle-unavailable` naming a daemon that "could not be started". A production host ran that way
# with a stale JAVA_TOOL_OPTIONS carrying the Android flag alone: every Android catalog was live and
# every desktop one was snapshots, which looks exactly like a desktop-lane bug and is not one.
#
# So: add back any sidecar flag that is missing AND whose directory this image actually has. Only
# missing ones — an operator who points a flag at their own sidecar keeps it, which is the whole
# reason this appends per-flag rather than re-appending the baked string wholesale.
#
# `libBtaDir` is in the list for the same mechanical reason and a different symptom: it is not a
# render lane at all but the PLAYGROUND's compiler, and losing it disables that lane outright
# ("playground compiler unavailable — no lib-bta/ in the CLI install") on a box that otherwise
# admits it. Same silent shape — a configured feature that simply is not there.
#
# `libRcjvmDir` is the third symptom and the loudest, which is exactly why it was missed here: the
# `cmp-jvm` render lane answers a visible 503 ("needs lib-rcjvm and lib-daemon-desktop on the CLI
# install") rather than degrading quietly, so it reads as a broken player rather than as a lost
# flag. The flag is baked and paired in the Dockerfile like every other, and was the one this
# stanza never re-asserted.

# `skikoDir` is not a sidecar of code but the one NATIVE the Skiko-backed lanes link against, and it
# fails in a fourth shape again: the classpath is complete, the lane starts, and `Library`'s static
# initialiser dies with `Cannot find libskiko-<platform>.so.sha256`. That surfaces as
# `ExceptionInInitializerError: null` — cause stripped — so `?rcPlayer=cmp-jvm` answers 500 for
# every document in every catalog and reads as a broken player rather than as a missing file.
#
# The directories are variables so the guard test can point them at fixtures; they default to the
# paths the Dockerfile COPYs into.
# >>> sidecar-restore
: "${LIB_DAEMON_ANDROID_DIR:=/opt/lib-daemon-android}"
: "${LIB_DAEMON_DESKTOP_DIR:=/opt/lib-daemon-desktop}"
: "${LIB_RENDERER_DIR:=/opt/lib-renderer}"
: "${LIB_BTA_DIR:=/opt/lib-bta}"
: "${LIB_RCJVM_DIR:=/opt/lib-rcjvm}"
: "${LIB_SIMULATOR_DIR:=/opt/lib-simulator}"
: "${LIB_DEX2JAR_DIR:=/opt/lib-dex2jar}"
: "${LIB_SKIKO_DIR:=/opt/lib-skiko}"
sidecar_restored=()
restore_sidecar_flag() {
  local prop="$1" dir="$2"
  # A flag naming a directory this image does not carry would be worse than no flag: it is the
  # FIRST candidate `locateBundleSidecarJars` tries, so it would mask the classpath-relative
  # fallback that a source build legitimately resolves through.
  [[ -d "${dir}" ]] || return 0
  [[ "${JAVA_TOOL_OPTIONS:-}" == *"-D${prop}="* ]] && return 0
  export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -D${prop}=${dir}"
  sidecar_restored+=("${prop}")
}
restore_sidecar_flag composeai.cli.libDaemonAndroidDir "${LIB_DAEMON_ANDROID_DIR}"
restore_sidecar_flag composeai.cli.libDaemonDesktopDir "${LIB_DAEMON_DESKTOP_DIR}"
restore_sidecar_flag composeai.cli.libRendererDir "${LIB_RENDERER_DIR}"
restore_sidecar_flag composeai.cli.libBtaDir "${LIB_BTA_DIR}"
restore_sidecar_flag composeai.cli.libRcjvmDir "${LIB_RCJVM_DIR}"
restore_sidecar_flag composeai.cli.libSimulatorDir "${LIB_SIMULATOR_DIR}"
restore_sidecar_flag composeai.cli.libDex2jarDir "${LIB_DEX2JAR_DIR}"
restore_sidecar_flag composeai.cli.skikoDir "${LIB_SKIKO_DIR}"
if ((${#sidecar_restored[@]})); then
  echo "entrypoint: JAVA_TOOL_OPTIONS was missing ${sidecar_restored[*]} — restored from the" \
    "image. Something replaced the baked JAVA_TOOL_OPTIONS (setting it in the compose file or" \
    ".env does that); use SERVE_JAVA_OPTS to ADD options instead. Without this the live render" \
    "lanes serve baked PNG snapshots only, the cmp-jvm player answers 503 (or 500 with" \
    "ExceptionInInitializerError when the Skiko native is the one lost), and the playground does" \
    "not start at all." >&2
fi
# <<< sidecar-restore

# Auto-wire a Wear OS DeclarativeWatchFaceRuntime.apk mounted into /config when no explicit
# override is set. A runtime uploaded via PUT /admin/dwf-runtime lives in ~/.cache/composeai/dwf-runtime
# and is discovered automatically when COMPOSE_PREVIEW_DWF_RENDERER_APK is unset.
if [[ -f /config/DeclarativeWatchFaceRuntime.apk ]] &&
  [[ -z "${COMPOSE_PREVIEW_DWF_RENDERER_APK:-}" ]] &&
  [[ -z "${COMPOSE_PREVIEW_DWF_RUNTIME_APK:-}" ]] &&
  [[ -z "${DWF_RUNTIME_APK:-}" ]] &&
  [[ "${JAVA_TOOL_OPTIONS:-}" != *"-Dcomposeai.watchface.apkRenderer="* ]]; then
  export COMPOSE_PREVIEW_DWF_RENDERER_APK=/config/DeclarativeWatchFaceRuntime.apk
  echo "entrypoint: DWF runtime APK → /config/DeclarativeWatchFaceRuntime.apk" >&2
fi

echo "entrypoint: compose-preview-server on 0.0.0.0:${PORT}" >&2
exec compose-preview-server "${args[@]}"
