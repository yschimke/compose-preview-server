# Prebuilt preview-host image (instant deploy)

New deployments should start with the independent [Compose example](../example/README.md). This
directory is the full-featured stack for the same image: zero-downtime rollouts, an auto-updating
edge, the deploy webhook, the playground container and sizing for a large host. Everything
host-specific (hostnames, catalogs, trust, accounts) belongs in your own deployment directory and
`.env`; see [deploying your own](../../docs/deployment/OWNERSHIP.md).

A **prebuilt** Docker image that runs the standalone `compose-preview-server` with **no build on
the host**. It installs the released server distribution and serves published catalogs/live
bundles without a local Gradle project. Built once in CI and pushed to GHCR, so hosts just pull it.

- **Image:** `ghcr.io/yschimke/compose-preview-host:<version>` (and `:latest`)
- **Render targets:** Compose **Desktop** live bundles (Skiko software GL) through a baked
  `lib-daemon-desktop/` + `lib-renderer/` sidecar pair, **plus** a baked
  **Android/Robolectric** daemon + minimal Android SDK so a served Android **Wear** catalog
  (`wear-m3`) renders live server-side. Both pairs are lifted from the matching
  `compose-ai-tools` release and located through `-Dcomposeai.cli.libDaemon*Dir` /
  `-Dcomposeai.cli.libRendererDir`; the server distribution itself carries neither, so a
  backend whose sidecar is absent publishes baked PNGs with `livebundle-unavailable`
  instead of failing loudly (guarded by `test-desktop-daemon-sidecar.sh`). None of those sidecars
  carries a Skiko **native** — `:cli` staging filters every `skiko-awt-runtime-*` out and leaves a
  CLI-only provisioner to fetch the host's, which this image never installs — so the host's jar is
  fetched into `/opt/lib-skiko` and named by `-Dcomposeai.cli.skikoDir`, and the native matching
  `lib-rcjvm/`'s own `skiko-awt` (a different release, so possibly a different Skiko) into
  `/opt/lib-rcjvm`, and likewise the native for the server tarball's own `lib-rc-player-desktop/`
  (the CMP player the desktop player daemon holds live `cmp-jvm` sessions with) into that
  directory; `check-skiko-pairing.sh` fails the build when any of those classpaths would load a
  native from another Skiko version (guarded by `test-skiko-pairing.sh`). Without it every
  Skiko-backed lane dies in `Library`'s static initialiser and `?rcPlayer=cmp-jvm` answers
  `500 … ExceptionInInitializerError: null` for every document. Lighting the Android live lane needs the catalog's stickers to
  carry the `previewId` daemon mapping **and** the bundle to carry the app's resource table under
  `android/`; both shipped in **0.16.50** (previewId #2492, app-resource carriage #2498 + missing-
  resource placeholder fallback #2499), so `wear-m3` renders live once the host rolls that image and
  re-fetches the regenerated bundle. The broader service design remains documented in
  [compose-ai-tools](https://github.com/yschimke/compose-ai-tools/blob/main/docs/public-preview-server.md).
- **Playground:** the baked `lib-bta/` carries the Kotlin Build Tools compiler, so a
  `SERVE_PLAYGROUND_BUNDLE` box compiles snippets server-side. See
  [Playground](#playground) — it is gated, not open.
- **Bundle uploads:** disabled. **Auth:** public browsing, optional GitHub sign-in gate for
  live/playground surfaces, shared token for private boxes. **TLS:** via Caddy.

## How it's fast

The standalone image skips the source build entirely:

| | From source (`deploy/cloudrun`) | Prebuilt (`deploy/image`) |
|---|---|---|
| Tool | compiled in the image (~8 min) | **release server tarball, staged by CI** |
| Server runtime | built locally | **release distribution, baked into the image** |
| Content served | the whole repo's `:samples:cmp` | published catalogs + live bundles |
| Host build | yes, every deploy | **none — `docker pull`** |

The image carries the release distribution and both live-render backends, so catalog bundles can
start without building a local project. Their declared third-party coordinates resolve from the
configured remote repositories; only Robolectric's large Android runtime is pre-fetched into the
image's Maven cache.

## Publishing the image (one-time / per release)

The [`preview-host-image.yml`](../../.github/workflows/preview-host-image.yml)
workflow builds and pushes to GHCR. The automatic path starts as soon as the
release tag exists and builds its inputs directly from that tag, in parallel
with the core release. Trigger it either way:

- **On a server release** (`v*` tag) — automatic; bundles that version + tags `latest`.
- **Manually** — Actions → *Publish preview-host image* → provide `server_version`, the
  `tools_version` supplying `lib-rcjvm/` and `lib-bta/`, and the `daemon_version` (a
  compose-preview-daemon release) supplying the Android and desktop daemons.

First publish makes the GHCR package; set it **public** (Packages → settings) if
you want hosts to pull without auth.

## Deploying (on any VPS — Hetzner, etc.)

DNS `A` record → host IP, ports 80/443 reachable, then:

```bash
git clone https://github.com/yschimke/compose-preview-server.git
cd compose-preview-server/deploy/image
DOMAIN=preview.example.com ./setup.sh
```

`setup.sh` installs Docker (if needed), writes `.env` (generated token), and
`docker compose pull && up -d` — **no build**. It prints your
`https://preview.example.com/?token=<TOKEN>` link once Caddy has a cert.

Pin a version with `IMAGE_TAG=0.16.33` in `.env` (a bare tag; defaults to the
`latest` tag when unset).

The image also serves its release-matched Compose/Wasm preview browser per catalog at
`/wasm/<system>/` (for example `/wasm/compose-m3/`). It is packaged inside the server distribution
and enabled automatically: no `.env` entry or host directory is required. A catalog-published Wasm
app or `SERVE_WASM_DIR` mapping (`system=/path`) takes precedence at the same URL; every explicit
path must exist inside the container. Old `/wasm/preview-ui/?session=<system>` links redirect to the
catalog-scoped form.

A Remote Compose preview opens on `androidx-embedded` where the daemon can render it, else
`androidx-view`, else the in-browser `camaelon-js` canvas. `SERVE_RC_DEFAULT_PLAYER` (`serve
--rc-default-player`) names a player to prefer instead — for example `cmp-android`, the CMP player
the Android daemon runs — and a preview that does not enable that player keeps the built-in order.
`cmp-android` is enabled only for a catalog whose live bundle lists
`ee.schimke.composeai:rc-player-compose` on its classpath; elsewhere the viewer shows it disabled.

UI-builder Wear widget designs are recorded by the AndroidX writer in the native preview lane and on
their design cards; `SERVE_UI_BUILDER_WIDGET_PLAYER` (`serve --ui-builder-widget-player`) picks the
player that draws them. Empty means `cmp-android`, used where the widget's bundle carries
`rc-player-compose` and otherwise falling back to `androidx`, upstream's `WearWidgetPreview`, which
draws a `RemoteButton` without its container (yschimke/compose-ui-builder#511).
Unset by default.

The Compose UI builder's Jetcaster benchmark preview is packaged alongside that browser and served
at `/ui-builder/`, with explicitly enabled catalog instances at `/ui-builder/<catalog>/`. The
packaged preview deployment enables `m3-catalog` only; name more in the selective allowlist
`SERVE_UI_BUILDER_CATALOGS`, for example `m3-catalog,remote-m3,wear-m3,a2ui-catalog`. An explicit
list is kept as written; `SERVE_UI_BUILDER_WEAR=0` strips `wear-m3` from it for an intentional
Wear/Android opt-out. `remote-m3` is the reviewed
Wear-widget subset (Small and Large host scaffolds plus the few components needed to fill them), not
a clone of all M3 capabilities. It is not a `compose=1` mode, a fake catalog, or a replacement for
`/wasm/<system>/`; both apps are installed and routed independently. The static Wasm shell is
public like other client assets, but every design read, write, subscription, render and export is
authenticated. GitHub collaborators use the existing OAuth session; agents use short-lived grants
with independent `ui-builder-read`, `ui-builder-write` and `ui-builder-export` capabilities. The
authoritative state defaults to `/config/ui-builder-state` on the persistent `preview_config`
volume, and `SERVE_UI_BUILDER_STATE_DIR=none` is the explicit static-only opt-out.

### Deployment settings: `settings.json` instead of `.env`

Every **non-secret** setting — the guidelines model and who may run it, the catalog MCP, upload
lanes, analytics, the public half of GitHub sign-in — lives in the deployment's `settings.json`
([`deploy/example/settings.json`](../example/settings.json) is a starting point), not in the host's
`.env`. Keep it in version control, validate it against
[`settings.schema.json`](settings.schema.json) (the `$schema` line gives an editor completion and
typo checks), and publish it over `PUT /admin/settings` or mount it read-only. No SSH, no `sed`, no
container recreate for the settings marked **live** when published over the admin API. [`SETTINGS.md`](SETTINGS.md) lists every one,
generated from `ServeSettings.kt`.

```json
{
  "$schema": "../image/settings.schema.json",
  "uiBuilder": { "guidelines": { "model": "deepseek/deepseek-v4.1-flash", "users": ["your-login"] } }
}
```

- **Precedence:** built-in default, then `settings.json`, then `.env`. An `.env` line still wins, so
  an emergency fix works without a pull request — and is reported: the startup log and
  `GET /admin/settings` say where each value came from (`default`, `settings.json` or
  `environment`) and flag every `.env` line shadowing a reviewed value.
- **Applying:** a **live** setting (the guidelines model, users, orgs, picture budget and triage)
  is re-read the moment it is published; the reply lists it under `applied`. A **restart** setting
  is stored and applies at the host's next start; the reply lists it under `pending`, and so does
  `GET /admin/settings` (`"pending": true`) until the host restarts. The deploy hook can do that
  restart for you — see [Applying config without SSH](#applying-config-without-ssh).
- **How it reaches the server:** the entrypoint reads `/config/settings.json` (written by the admin
  route, on the `preview_config` volume) and fills each `SERVE_*` variable compose left empty,
  *before* deriving anything from them — so a value there behaves exactly as the same line in
  `.env` would. Nothing passes through `docker-compose.yml`, so a host whose checkout lags the image
  still gets every setting. The playground container reads only the settings it must agree with
  `preview` on (sign-in, the upload repository, the registry, the start URL).
- **What stays in `.env`:** secrets (`SERVE_TOKEN`, `SERVE_OPERATOR_TOKEN`, `SERVE_ADMIN_TOKEN`, `DEPLOY_HOOK_TOKEN`, the
  OAuth client and cookie secrets, the OpenRouter key and its GitHub token) — the file is public —
  and facts about the machine: `PREVIEW_MEM_LIMIT`, `SERVE_JAVA_OPTS`, `COMPOSE_PROFILES`, the
  rollout cadence, `DOMAIN` / `SITE_DOMAINS` / `SERVE_UI_BUILDER_HOST` / `PLAYGROUND_UPSTREAM`
  (caddy reads them too), the playground sandbox, and the sizing knobs (`SERVE_LIVE_SEATS`,
  `SERVE_PLAYGROUND_COMPILE_SLOTS`, `SERVE_BACKGROUND_RENDERS`, `SERVE_CATALOG_CACHE_MAX_BYTES`).
  Those are sized against this box's memory and cores and have to move with `PREVIEW_MEM_LIMIT`,
  which is why they are not reviewed config of their own. The builder's catalog set stays in
  `catalogs.json`'s `uiBuilder` block (below) and top-level sites in its `sites`.

**Moving a box over.** Draft the file from the box's current `.env` — only keys the schema lists are
read, so no secret can reach the draft:

```bash
./env-to-settings.sh .env > settings.json.draft     # or, on a host without jq, from the image:
docker compose run --rm --no-deps -v "$PWD/.env:/tmp/box.env:ro" \
  --entrypoint /usr/local/bin/env-to-settings.sh preview /tmp/box.env
```

Commit it beside your deployment's other files and publish it. With the `.env` lines still in
place nothing changes — they still win. `./env-redundant.sh` then lists them under
**Duplicating settings.json** (same value: delete) or **Overriding settings.json** (different
value: decide which is right, then delete). Each deletion applies at the next
`docker compose up -d preview`.

### UI-builder catalog settings: `catalogs.json` instead of `.env`

Which catalogs the builder offers, and how each is defined, can be maintained in the deployment's
`catalogs.json` under `uiBuilder`, and changed over `PUT /admin/ui-builder/config` (admin token),
instead of in `.env`. A change applies at the host's next start (`GET /admin/ui-builder/config`
reports `restartRequired`, and what the environment alone, the running process and the next start
each serve); the deploy hook restarts the host with no downtime and no SSH — see
[Applying config without SSH](#applying-config-without-ssh). Switching a
catalog to `owned` is a one-line change to the committed `catalogs.json`.

The block holds **overrides of the environment**, not a replacement, so nothing is disrupted by
adopting it. A catalog it does not name keeps exactly what its `SERVE_UI_BUILDER_*` variables give
it, and a box with no block is unchanged. Each variable maps to one field:

| `.env` | `catalogs.json` `uiBuilder` |
| --- | --- |
| `SERVE_UI_BUILDER_CATALOGS` | `catalogs.<id>.serve` |
| `SERVE_UI_BUILDER_PUBLISHED_CATALOGS` | `catalogs.<id>.published` |
| `SERVE_UI_BUILDER_NATIVE_CATALOGS` | `catalogs.<id>.nativeCatalog` (`""` removes) |
| `SERVE_UI_BUILDER_PACKS` | `packs.<served catalog>` (`null` withdraws) |
| `SERVE_UI_BUILDER_WIDGET_PLAYER` | `widgetPlayer` |

```json
"uiBuilder": {
  "catalogs": {
    "remote-widgets": { "serve": true },
    "a2ui-catalog": { "serve": false }
  },
  "packs": { "confetti-wear": "wear" }
}
```

A catalog the block newly serves, with no `published` of its own, follows the entrypoint's rule:
published for `m3-catalog`, `remote-m3`, `wear-m3` and `remote-widgets`, built-in for the rest.
Settings that no longer fit together (an owned catalog that is withdrawn) are reported and dropped
at startup instead of stopping the box. To move a box over: name a catalog here, publish, restart,
then delete its `.env` value.

The `shadow` flag, a startup report on what owning a catalog would change, is retired. A
`catalogs.json` that still names it loads, and the flag is ignored; `PUT /admin/ui-builder/config` refuses it. Secrets and facts about the machine (`SERVE_UI_BUILDER_WEAR`,
`…_STATE_DIR`, `…_COMPONENTS`, `…_HOST`, the guidelines keys, the admin actors) stay in `.env`.
`SERVE_UI_BUILDER_PACKS` (`<catalog>=<platform>[,…]`, e.g.
`confetti-mobile=mobile,confetti-wear=wear`) offers served catalogs as **component packs** inside
every builder catalog of that platform — their own composables
on a shelf an author switches on from the editor's settings. A pack's component record is read from
the served catalog's delivery branch, so nothing else needs configuring. See
[`docs/design/UI_BUILDER_COMPONENT_PACKS.md`](https://github.com/yschimke/compose-ui-builder/blob/main/docs/design/UI_BUILDER_COMPONENT_PACKS.md).

`SERVE_UI_BUILDER_COMMENT_WEBHOOK` points a design's **Talk** activity outward: a new thread, a
reply and a resolution are POSTed to one incoming-webhook URL with the thread's permalink, so a
reviewer reading a chat window hears about a comment without opening the builder. Reactions and
acknowledgements deliberately do not fire. `SERVE_UI_BUILDER_COMMENT_WEBHOOK_FORMAT` picks the body
— `plain` (this server's own event JSON, the default), `slack`, `teams` or `google-chat`.

**The URL is a credential.** A Slack or Teams hook URL carries its secret in the path, so keep it in
the deployment's env file, never in a compose file or a log; the server accepts only `https`
(loopback aside) and names the hook by a digest wherever it has to mention one. Delivery is
fire-and-forget from a bounded queue, so a wedged chat platform never slows an accepted comment.
See [`docs/design/UI_BUILDER_COMMENTS.md`](https://github.com/yschimke/compose-ui-builder/blob/main/docs/design/UI_BUILDER_COMMENTS.md).

**Web Push** reaches a person rather than a room: a reply on a thread they are in, an `@mention`,
or a verdict on a design they own, pushed to each browser they turned notifications on in
(Settings → Notifications). It is offered whenever GitHub sign-in is configured;
`SERVE_WEB_PUSH=0` turns it off. The VAPID key pair is generated on first start into the UI-builder
state directory; pin it with `SERVE_VAPID_PUBLIC_KEY` / `SERVE_VAPID_PRIVATE_KEY` (both or neither —
the private key is a secret) if that directory is not durable, because a new pair strands every
subscriber. `SERVE_VAPID_SUBJECT` (a `mailto:` or `https:` URL) defaults to the callback base URL.
The box needs outbound HTTPS to the browsers' push services. See
[`docs/serve/NOTIFICATIONS.md`](../../docs/serve/NOTIFICATIONS.md).

**Watch Face Push** lets the Wear OS push app (yschimke/watchface-tools `:push-app`) list and install
the `wff-watchface` designs published here. It needs one secret: the marketplace signing key, set as
`WFF_SIGNING_KEYSTORE_B64`, `WFF_SIGNING_KEYSTORE_PASSWORD` and (recommended) the pin
`WFF_SIGNING_CERT_SHA256` in `.env`. Every face is signed with that one key, and a face installed from
this box only accepts updates signed by the same certificate, so generate it once, back it up, and
never rotate it. Without it the API stays up, lists nothing, and `GET /api/watchface-push/v1/status`
says why; no throwaway key is generated in its place. See
[`docs/serve/WATCHFACE_PUSH.md`](../../docs/serve/WATCHFACE_PUSH.md).

The compose deployment offers those three agent capabilities by default because the image always
packages the builder lane. `images` joins them when `SERVE_IMAGE_UPLOAD_REPO` names a repository —
that is, when this box runs the upload lane — so an approved agent can host a rendered preview
without holding a GitHub credential. It is conditional rather than flat because the server refuses
to start when the capability is offered with no lane behind it; the entrypoint drops it again for
the one shape the compose file cannot see, `SERVE_ACCEPT_IMAGES=0` with the repository still named.
A human still ticks it per grant, and only if they themselves have access to the repository uploads
are gated on. To narrow or widen either, set `SERVE_AGENT_GRANT_CAPABILITIES` explicitly in
`.env`. The grant token belongs in `COMPOSE_PREVIEW_UI_BUILDER_TOKEN` for the remote MCP process,
never in its argv; see [the live-session guide](https://github.com/yschimke/compose-ui-builder/blob/main/docs/design/UI_BUILDER_LIVE_SESSION.md) and
the [remote MCP reference](https://github.com/yschimke/compose-ai-tools/blob/main/docs/daemon/MCP.md#remote-ui-builder-tools).

Catalog MCP is a separate opt-in surface. Set `SERVE_CATALOG_MCP=1` to expose every catalog through
the aggregate `/mcp`; this requires `SERVE_AGENT_GRANTS=1` (or its authenticated automatic default).
Catalog discovery and published resources use the `preview` scope, while made-to-order rendering
uses `live`. It does not reuse the UI-builder tool namespace or its authoring capabilities; the two
surfaces only share the authenticated grant issuer, expiry, and revocation machinery. See the
[catalog MCP guide](../../docs/design/CATALOG_MCP.md).

### Onboarding a GitHub project (paste a URL)

Publishing a catalog by hand means knowing the delivery contract: a catalog is a
`design-artifacts/<system>` branch, and `<system>` is simultaneously the branch suffix, the
`/<system>/` route and the id in `catalogs.json`. A project that has run `compose-preview publish`
has already written all of that down — in its refs — so the box can read it instead of asking you
to restate it:

```bash
curl -sX POST -H "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" \
  -d '{"url":"https://github.com/yschimke/cadence"}' \
  https://<host>/admin/onboard
# {"repo":"yschimke/cadence","catalogs":[{"system":"cadence","status":"published"}]}
```

One `git ls-remote` enumerates the repository's delivery branches and each one is published through
the same path `POST /admin/catalogs` takes — so an onboarded catalog is an ordinary one, written
back to `catalogs.json` and served again after a restart. Any spelling of the URL works (`.git`, an
SSH remote, a `/tree/…` deep link, or a bare `owner/repo`), and `{"group":"design-systems"}` /
`{"listed":false}` apply this box's presentation choices to everything discovered.

Outcomes are **per catalog**, because a repository can deliver several and they fail independently:
`published`, `already-published` (re-posting a URL converges rather than erroring), `failed` (the
branch would not fetch), `invalid` (a branch whose suffix this server could never route). A
repository that has never published answers `404` — there is nothing to serve yet, and onboarding
does not build it. Onboarding grants **no trust**: the catalog badges `unverified` until its
producer is added with `POST /admin/trust`, exactly as a hand-published one does.

### Onboarding a project that has published nothing

The flow above reads what a repository already delivers, which is nothing at all for a project that
has never run `compose-preview publish` — and those are exactly the projects a URL gets pasted for.
Two things cover that case, and neither of them builds anything on this box.

**Scan, here.** `POST /admin/onboard/scan` reads a shallow clone of the repository and reports what
is in it. It executes nothing, so it needs no switch beyond the admin token:

```bash
curl -sX POST -H "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" \
  -d '{"url":"https://github.com/joreilly/PeopleInSpace"}' \
  https://<host>/admin/onboard/scan
# {"repo":"joreilly/PeopleInSpace","ref":"main",
#  "modules":[{"gradlePath":"shared","previewCount":12,"buildable":true,
#              "hostPlugins":["org.jetbrains.compose"]}, …]}
```

Every module in `settings.gradle[.kts]` is reported, with its `@Preview` count, the plugin ids the
preview plugin would be injected beside (version-catalog `alias(libs.plugins.…)` entries resolved
through `gradle/libs.versions.toml`), and a `skipReason` for each module passed over. A repository
with no previews is a *finding* with a `200`, not an error. `{"ref":"…"}` scans a branch or tag
other than the default. `--onboard-cache` moves those checkouts off the container's scratch space.

**Build, elsewhere.** The scan's output is what you write an *import* down from. An import is a
branch in the import staging repository naming the upstream project, its ref and its modules; its
workflow checks that project out on a GitHub Actions runner, injects the preview plugin with the
CLI's init script, renders, and force-pushes an ordinary `design-artifacts/<slug>` branch. This box
then serves it as it serves any other published catalog — refreshed on push by
`SERVE_CATALOG_REFRESH` like the rest. Nominate the staging repository as a **catalog registry**
(below) and that last step needs nothing from you at all: merging the import's pull request is the
whole import.

That split is deliberate. Building a pasted repository means running its build scripts, and the
runner is a better place for that than the preview box in every dimension: it is ephemeral and
isolated, it already has the JDK and Android SDK, its concurrency and timeouts are GitHub's problem,
and the import's pull request is a human reviewing what is about to be built. **This server has no
route that executes a pasted repository**, and adding one is not on the roadmap.

### Serving every catalog a project publishes (`SERVE_CATALOG_REGISTRY`)

Everything above onboards catalogs **one at a time, against this box** — a `curl`, or an entry in
`catalogs.json`. That is right when the box is choosing what to put on its front door. It is wrong
when the choosing already happened somewhere else: `yschimke/compose-preview-imports` exists so
that importing a third-party project is a reviewed pull request, and a merged import that still
needs a second, manual, out-of-band request here is an import that silently 404s until somebody
remembers. Its builds publish to its output repository, `yschimke/compose-preview-imports-out`,
which carries both the delivery branches and the registry document — and that output repository is
what a box nominates.

So a box can nominate one or more **registry projects** instead:

```bash
SERVE_CATALOG_REGISTRY=yschimke/compose-preview-imports-out
```

A box set up while that document still lived in the source repository nominates
`yschimke/compose-preview-imports`; re-running `setup.sh` re-points it (`env-migrations.sh`), or
edit the line by hand and `docker compose up -d`. The nomination has to follow the document because a
registry may serve only its own branches.

Each nominated project publishes `.compose-preview/catalogs.json` on its default branch — the same
document this box's own `catalogs.json` is, `groups` and `catalogs` included — and every catalog it
lists is served from that project's `design-artifacts/<system>` branch. The file is re-read on the
`SERVE_CATALOG_REFRESH` cadence, so a catalog the project starts listing is imported without a
restart, and one it stops listing is retired.

The document is read from `HEAD` — `raw.githubusercontent.com`'s alias for the project's default
branch, which is exactly the question being asked — and then, only if that does not answer, from
`main` and `master`. Those fallbacks are there for a repository whose default branch is pointing
somewhere unintended: `HEAD` then faithfully serves a tree without the document in it, and a box
booting against the registry reports it as absent. They are never reached when `HEAD` answers, so a
correctly-set default branch is never overridden. A project that needs a specific ref — a tag, a
release branch, a default branch that is neither name — can say so:
`SERVE_CATALOG_REGISTRY=owner/repo@ref`.

What nominating a registry delegates is **which of that project's catalogs are served, and how they
are grouped**. It deliberately does not delegate where bytes may come from:

* an entry may only be served from the nominated project's own branches — one naming another
  repository is dropped with a log line, because pointing this box at a third party stays your
  decision (`SERVE_CATALOGS=<system>@<owner>/<repo>`, or `POST /admin/catalogs`);
* group claims resolve against the registry document's **own** `groups`, never this box's, so a
  registry cannot file its catalogs under a heading you reserved for first-party design systems;
* your configuration wins every id collision, so nominating a registry can never re-attribute a
  catalog `catalogs.json` already names.

A registry entry is *derived* state and is never written back to `/config/catalogs.json`: the
registry document is the record, and the box holds its catalogs only while it is running. A
registry that is unreachable, absent or malformed costs its catalogs for that pass and nothing else
— it never retires anything, because a timeout is not a statement that a catalog is gone. Trust is
unaffected: a registry catalog badges `unverified` until its producer is added with
`POST /admin/trust`, exactly like a hand-published one.

### Managing UI-builder designs (`/admin/ui-builder`)

A box with a UI-builder lane and either `SERVE_ADMIN_TOKEN` or `SERVE_UI_BUILDER_ADMIN_ACTORS` set
serves an operator's screen over every design it holds, whoever owns it. The image deployment
names no actor by default (`none`); set it explicitly to a comma-separated list such as
`github:your-login`. Those people use `/admin/ui-builder` through their
normal GitHub sign-in. Each row names the design, its catalog, its owner, how many editors have it
open, and carries a **Delete** — the only way a design leaves a host. A delete is durable, closes any
open editor on the design, and drops its reference overlay and comment threads with it; there is no
undo.

The actor setting is UI Builder-only. It does not grant `/admin/catalogs`, `/admin/trust`,
`/admin/sites`, onboarding, or library administration. Administration is not delegated: a UI-builder
grant approved by a configured actor edits the designs that actor can edit, but does not reach the
admin pages or the shared folder map. Use the actor's own signed-in session for those.

The page drives two JSON routes that a script can use directly, gated by the same header as the
other admin routes and absent (404, not 401) without it. Every admin route reads the token from the
`X-Compose-Preview-Admin-Token` header only; a `?token=` query parameter is ignored. The one
exception is opening the page itself in a browser, which cannot set a header: `/admin/ui-builder?token=…`
still loads it, the page then drops `token` from the address bar and sends the header on every call.

```bash
curl -sH "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" https://<host>/admin/ui-builder/designs
curl -sX DELETE -H "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" \
  https://<host>/admin/ui-builder/designs/<designId>
```

For diagnosis without operator authority, set `SERVE_ADMIN_READ_TOKEN` and use it with the same
header on `GET /admin/ui-builder` or `GET /admin/ui-builder/designs`. That credential receives the
summary list, including each design's `unusableReason`, but it cannot download document bodies or
reach a write route:

```bash
curl -sH "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_READ_TOKEN" \
  https://<host>/admin/ui-builder/designs
```

An ordinary `ui-builder-read` / `ui-builder-write` grant remains actor-scoped. Only a grant approved
by an identity in `SERVE_UI_BUILDER_ADMIN_ACTORS` reaches the all-design administration routes.

### Pinning the UI-builder editor (`editor` in `catalogs.json`)

The image bundles a UI-builder editor, but an instance can serve a different compose-ui-builder
release without a server release or a deploy (#1035). Pin it beside the catalogs:

```json
{ "editor": { "version": "3.48.0", "sha256": "<contents of compose-preview-ui-builder-web-3.48.0.zip.sha256>" },
  "catalogs": [ … ] }
```

At startup the server fetches `compose-preview-ui-builder-web-<version>.zip` from the
compose-ui-builder GitHub release (or from `"url"`, which must be `https`), checks its SHA-256
against the pin, unpacks it under `/config/ui-builder-editors/`, and serves it in place of the bundled
editor. The archive's `ui-builder-web.json` declares the editor↔server API it speaks; a pin this
server does not support is refused. Any failure (unreachable, wrong digest, unsupported API) is
logged and the **bundled editor keeps serving**, so a bad pin never takes the builder down.

Change it on a running box through the admin API. The pin is verified before it is written and
takes effect on the next restart:

```bash
curl -H "X-Compose-Preview-Admin-Token: $ADMIN_TOKEN" https://<box>/admin/editor            # serving, bundled, pinned
curl -X PUT -H "X-Compose-Preview-Admin-Token: $ADMIN_TOKEN" -H 'Content-Type: application/json' \
  -d '{"version":"3.48.0","sha256":"…"}' https://<box>/admin/editor                          # pin (400 on a bad digest)
curl -X DELETE -H "X-Compose-Preview-Admin-Token: $ADMIN_TOKEN" https://<box>/admin/editor   # roll back to bundled
```

A config publish can PUT a committed `editor` entry the same way, and DELETE a pin the committed file
no longer declares. The runtime, export and render-bundle jars stay part of
the server release. The editor↔server API version is what keeps a pinned editor compatible with
them.

### Provisioning the Wear OS DWF runtime APK (`dwf-apk`)

Watch-face previews render with the built-in `dwf-rc` compiler by default. To enable the `dwf-apk`
renderer (`DeclarativeWatchFaceRuntime.apk` running in the simulator daemon), either mount the APK at
`/config/DeclarativeWatchFaceRuntime.apk` (the entrypoint auto-wires
`COMPOSE_PREVIEW_DWF_RENDERER_APK=/config/DeclarativeWatchFaceRuntime.apk` when no override is set)
or upload it at runtime through the admin API into `composeAiCacheDir("dwf-runtime")`:

```bash
curl -H "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_READ_TOKEN" https://<box>/admin/dwf-runtime
curl -X PUT -H "X-Compose-Preview-Admin-Token: $ADMIN_TOKEN" \
  --data-binary @DeclarativeWatchFaceRuntime.apk https://<box>/admin/dwf-runtime
curl -X DELETE -H "X-Compose-Preview-Admin-Token: $ADMIN_TOKEN" https://<box>/admin/dwf-runtime
```

`PUT` validates the APK (valid zip containing `classes*.dex` and `AndroidManifest.xml` declaring
`com.google.android.wearable.action.WATCH_FACE_CONTROL` or a known runtime package), atomically
writes `DeclarativeWatchFaceRuntime.apk` + `metadata.json`, and returns `409 Conflict` when the same
SHA-256 is already cached. `restartRequired` is `true` only when a previously cached runtime APK
was active at startup and the cached SHA-256 no longer matches it (or `false` when an environment
override is active).

### Serving a catalog on its own hostname

A published catalog can additionally be served on a hostname of its own, where it presents as the
whole server — `m3.preview.example.com` shows what `preview.example.com/m3-catalog/` shows, with the catalog's
landing at `/` and no front door. What that changes about the pages is
[the public-server design](https://github.com/yschimke/compose-ai-tools/blob/main/docs/public-preview-server.md#top-level-sites-one-catalog-on-a-hostname-of-its-own);
what it takes to stand one up is a DNS record, an entry in `catalogs.json`, and a caddy restart.

**1. DNS.** A `CNAME` to the host's existing hostname is the simplest form — for a subdomain such
as `m3.preview.example.com` it is a subdomain, so there is no apex-CNAME problem, the IP stays in one
place, and an `AAAA` added later is inherited for free:

```
m3.preview.example.com.    CNAME  preview.example.com.
wear.preview.example.com.  CNAME  preview.example.com.
```

An `A` record straight to the host IP works identically; it is just a second copy of the IP to keep
in step. Let it resolve before the restart below — Caddy needs it to answer the HTTP-01 challenge,
which follows the alias without caring that it is one.

**2. `catalogs.json`** — one entry beside the catalog it names:

```json
"sites": [
  { "host": "m3.preview.example.com",   "system": "m3-catalog" },
  { "host": "wear.preview.example.com", "system": "wear-m3-catalog" }
]
```

That one list now configures **both** processes. The app learns which catalog a `Host` means, and
the caddy container derives `SITE_DOMAINS` from the same file at start
([`caddy-entrypoint.sh`](caddy-entrypoint.sh)), which is what makes Caddy match the name **and**
provision its Let's Encrypt certificate. There is nothing else to configure for TLS, and no second
list to keep in step — the failure this used to invite was a name in one place and not the other,
which is either a site nothing routes to or a hostname the app doesn't recognise. Caddy passes the
visitor's `Host` through unchanged, so this works whether or not the app is told to read
`X-Forwarded-Host` (it does only with `SERVE_TRUST_FORWARDED_FOR` set).

It reaches a **running** host the same way a catalog does: POST each entry to `/admin/sites`, after
the catalogs (a site may only name a catalog the host already serves), or mount the file read-only
with the overlay below. `SERVE_SITES` in `.env` still works — it adds any host the file doesn't
already claim — but it is no longer how a site is added: it predates the admin route, and an
untracked file is exactly where a hostname goes to drift from version control. Same for `SITE_DOMAINS`: set
it only for a name the app doesn't serve as a site.

**3. Restart caddy.** The app needs no restart — `/admin/sites` applies the site live. Caddy reads
its config once at start, so the *edge* half lands on the next recreate. `./rollout.sh` won't do it:
it rolls `preview` only when the *image* changes, and `caddy` isn't rollable at all (fixed 80/443
ports).

```bash
docker compose up -d          # caddy re-reads catalogs.json and asks for any new certificate
curl -sI https://m3.preview.example.com/ | head -1                            # 200 — catalog landing at /
curl -sI https://m3.preview.example.com/m3-catalog/p/button-filled | head -1  # 308 → /p/button-filled
curl -sI https://m3.preview.example.com/wear-m3/ | head -1                    # 404 — neighbours unreachable
curl -sI https://wear.preview.example.com/ | head -1                          # 200 — the Wear catalog's landing
```

If this box uses GitHub sign-in, a site host signs in one of two ways — see *GitHub auth* below:
through a cookie domain shared with the callback host, or, with `auth.github.cookieDomain` set to
`none`, through a one-time handoff from the callback host that leaves every cookie host-only. The
entrypoint derives a cookie domain from `DOMAIN` whenever the box has a site configured at all —
`SERVE_SITES` or a `sites` entry in the catalogs file — so a site delivered by config gets the same
treatment as one spelled out in `.env`.

> On this image `/config/catalogs.json` is a volume the box seeds once and never overwrites, so the
> file the *app* reads is the box's copy, not the one in git. `/admin/sites` is what bridges them —
> it applies the committed entry live and rewrites the box's copy, so the two converge without the
> overlay below. Adopt the overlay if you'd rather the committed file be authoritative outright.

### Extra sites on the same edge

To put a sibling app on this host behind the same Caddy (same certificates, logs and security
headers), mount one Caddyfile fragment per hostname into `/etc/caddy/sites.d/` in a Compose
override you keep beside your `.env`, and name those hostnames in `EXTRA_SITE_DOMAINS` so the
main block does not claim them too:

```yaml
services:
  caddy:
    volumes:
      - ./sites/other.caddy:/etc/caddy/sites.d/other.caddy:ro
    environment:
      EXTRA_SITE_DOMAINS: other.example.com
```

```caddyfile
other.example.com {
	import edge_common
	import crawler_block
	reverse_proxy other-app:8080
}
```

`edge_common` (compression, the credential-filtered access log, security headers) and
`crawler_block` are snippets defined in the baked [`Caddyfile`](Caddyfile), so every hostname on the
edge gets the same treatment. The other app has to be reachable from the `caddy` container: put it
on the same Compose network, or join `caddy` to the app's network in the same override.

The entrypoint installs the mounted fragments on every start, so removing a mount and recreating
`caddy` removes the site. A fragment bind-mounted straight into `/run/caddy-sites/` instead is left
alone: the entrypoint only removes or replaces files it installed itself. Validate first with
`docker compose exec caddy caddy validate --config /etc/caddy/Caddyfile`.

### Config from version control (`docker-compose.deploy-config.yml`)

`/config/catalogs.json` and `/config/producers.json` live on the `preview_config` **named volume**,
seeded on first boot and never overwritten (#2879 / #2897) so an image roll can't stomp a runtime
edit. The cost is that config the host has never seen cannot arrive by `git pull` — only by a
hand-edit or through the additive admin API.

The opt-in overlay in this directory makes the committed deployment config authoritative instead:

```bash
docker compose -f docker-compose.yml -f docker-compose.deploy-config.yml up -d
```

or set `COMPOSE_FILE=docker-compose.yml:docker-compose.deploy-config.yml` in `.env` so every later
`docker compose` here picks it up. It bind-mounts `catalogs.json`, `producers.json` and `settings.json` read-only from `DEPLOY_CONFIG_DIR`
(default `../example`; point it at your own deployment directory), so deploying config becomes
`git pull && docker compose up -d`.

Read-only does **not** break the admin API: `ServeCatalogAdmin.persist()` fails soft, so
`POST /admin/catalogs` still registers and serves the catalog and only reports back
`"warning": "not persisted: …"`; an entry already in the file the host booted from answers `409`.
What you give up is a runtime edit outliving a restart, which is the point: that edit is drift from
version control.

> **Diff before adopting this on a host that has been running.** The volume file is a superset
> whenever anyone added a catalog or a trusted producer directly on the host, and the overlay swaps
> it wholesale — anything on the host and not in git stops being served at the next restart, with
> nothing logged. Compare first, and commit whatever is missing:
> ```bash
> curl -sH "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" https://<host>/admin/catalogs
> docker compose exec preview cat /config/catalogs.json
> ```

### Reading `/status.json` before you tune anything

Four readings mislead if taken at face value. Each cost real debugging time on a production host,
so they are written down rather than rediscovered.

**`pressure.reason` describes the HOLD, not the moment.** `host recovering` means a limb tripped at
some point and the gate is now waiting out `optimizerResumeQuietMillis` (30s) of *continuous* calm
before reopening — not that anything is over a threshold now. A box can read `memory available 81%`,
`CPU 29%`, `load 0.42 per CPU` — every limb comfortably inside its resume side — and still be held.
On a workload as bursty as rendering, the optimizer's own next burst re-trips a limb inside the
recovery window, so the gate can stay shut almost permanently while every individual sample looks
healthy. **If throughput is poor and the numbers look fine, this is why**, and
`optimizerResumeQuietMillis` is the knob.

**`daemons.running` counts sessions, not processes.** Thirteen "running" daemons on a box with four
JVMs is normal. Multiply that by a per-daemon memory estimate and you will invent a memory crisis
that does not exist. `docker compose exec preview ps -eo rss,comm --sort=-rss` is the honest answer.

**`pressure.memoryAvailableFraction` is a spot sample, and it is spiky.** One low reading is not a
trend — consecutive samples on one production host have run 0.19, 0.34, 0.23, 0.48, 0.08, 0.81. Take two before
believing one, and cross-check against `docker stats`.

**`pressure.loadPerCpu` is a queue depth, not a percentage.** One runnable task per core reads `1.0`;
a box rendering flat out sits above that. The thresholds take the same units.

### Sizing the host

| Knob | What it bounds | Default |
| --- | --- | --- |
| `PREVIEW_MEM_LIMIT` | Memory the whole container may use | `0` (unlimited) |
| `SERVE_LIVE_SEATS` | Concurrent daemon *residency*, weighted (Android costs 2) | derived: `min(memory over 75% of the limit, cores × 2)`, clamped to `[2, 32]` |
| `SERVE_BACKGROUND_RENDERS` | Optimizer renders admitted at once | derived from seats, clamped to 3 |

The seat budget derives from **both** memory and cores — a permit buys a render daemon and a render
is CPU-bound, so a RAM-rich, core-poor box must not derive a budget it cannot work. `cores × 2` is
one Android daemon per core, Android being the heaviest backend at two permits each.

**`SERVE_BACKGROUND_RENDERS` still clamps at 3**, though, so on a box deriving more than 8 seats the
optimizer lane becomes the binding constraint even once the seats are right. Name it explicitly
until that derivation scales too; `(seats − 2) / 2` is the arithmetic the seat budget can afford.

Measure before choosing, because the container's own `free` reports the HOST's memory and will
happily claim 60 GiB available inside a 3 GiB container:

```bash
free -h; nproc                                                   # what the host has
docker stats --no-stream --format \
  'table {{.Name}}\t{{.MemUsage}}\t{{.MemPerc}}\t{{.CPUPerc}}'          # what the container uses
docker compose exec preview ps -eo rss,comm --sort=-rss | head   # what is actually resident
```

### Tidying `.env`

An `.env` accumulates lines faster than anyone removes them — a value copied from this README during
setup, a knob turned once during an incident and turned back, a setting that later *became* the
default. The file then reads as configuration when most of it is decoration, and the few lines that
genuinely explain why this box differs from stock are buried.

```bash
./env-redundant.sh
```

It first refuses any line ending in a backslash — `.env` is not a shell script, and that typo takes
the box down with a 502 and no explanation. Then it reports which entries restate a compose or
entrypoint default and which are set but empty (the same as unset), then lists the keys that
genuinely differ — **by name only**. It never prints a value: the file holds `SERVE_TOKEN`,
`SERVE_ADMIN_TOKEN`, the GitHub OAuth secret and the deploy hook token, and the output is meant to
be safe to paste into an issue or a chat. A malformed line is located by **line number**, for the
same reason — a broken continuation's second line is a value fragment, not a key.

Its advice is acted on by deleting a line, so it follows Compose's own reading rather than
approximating it, and two of its sections exist because deleting is not always reversible:

- **`DUPLICATED`** comes first when a key is assigned twice. Compose uses the last assignment, so
  deleting the winning line exposes an earlier one — `SERVE_PUBLIC=1` over `SERVE_PUBLIC=0` takes a
  public box token-gated. Resolve those before acting on anything below.
- **"Set but empty, and NOT the same as unset"** covers keys whose `setup.sh` migration
  distinguishes missing from empty. `DEPLOY_HOOK_TOKEN=` left deliberately empty disarms the
  instant-roll webhook; deleting the line has `setup.sh` generate a token and arm it again.

It reads every compose file `COMPOSE_FILE` selects, so the deploy overlay's defaults count as stock;
it strips an inline comment from an unquoted value the way Compose does, so a line copied from this
README complete with its `# the default` still reads as redundant; and where a compose file only
passes a variable through (`${VAR:-}`), the entrypoint's default is the one compared against.

A line holding a setting the deployment's `settings.json` also sets is reported apart from the
rest: **Duplicating settings.json** when the values match (delete it), **Overriding settings.json**
when they differ — that `.env` line wins, so the reviewed value is not in force. It compares
`SETTINGS_FILE` (default: `settings.json` in the deployment directory `DEPLOY_SETTINGS_DIR` beside
this one, `example` unless set) and needs `jq`.

### Warming the theme cache aggressively

The pressure gate's defaults assume a box whose spare capacity belongs to visitors. While the cache
is still filling, that trade is backwards: an empty cache means every theme a visitor picks is a
cold render, so the fastest route to a *responsive* box is to let the optimizer have the machine for
a few hours and then hand it back.

> **One line, no backslashes.** `.env` is not a shell script: docker compose reads every line as its
> own `KEY=VALUE`, so a trailing `\` becomes part of the value and the continuation lines are parsed
> as junk keys. That backslash then reaches `JAVA_TOOL_OPTIONS`, the JVM refuses to start on an
> unrecognised option, and the container restart-loops behind a 502 — with nothing in the compose
> output naming the cause. This example is long; keep it on one line anyway.

```
SERVE_JAVA_OPTS=-Dcomposeai.serve.themeOptimizationIdleMillis=10000 -Dcomposeai.serve.optimizerResumeQuietMillis=5000 -Dcomposeai.serve.optimizerStopLoadPerCpu=3.0 -Dcomposeai.serve.optimizerResumeLoadPerCpu=2.0 -Dcomposeai.serve.optimizerStopCpuUtilization=0.98 -Dcomposeai.serve.optimizerResumeCpuUtilization=0.92
```

Read that as: start a pass after ten seconds of quiet rather than sixty, only stand down when the
box is genuinely saturated rather than merely busy, and — the one that usually matters most — stop
demanding half a minute of unbroken calm before coming back.

**`optimizerResumeQuietMillis` is the knob people miss.** Rendering is bursty by nature, so a
30-second recovery window is long enough for the optimizer's own next burst to re-trip whichever
limb it just cleared. The gate then holds more or less permanently on a box whose every individual
reading looks healthy — see *Reading `/status.json`* above for the signature. Measured on a
production host, gate-wait ran 5-35x the actual render time in that state, and roughly half of all
turns had to be granted by the ten-minute forced-turn ceiling rather than by the gate opening.

**Leave the memory thresholds alone.** CPU and load contention costs latency and recovers on its
own; running out of memory kills render daemons and takes the catalog with them. `0.15` stop /
`0.25` resume is the one limb where the conservative default is earning something.

**The load thresholds are per-CPU load averages, not percentages.** One runnable task per core reads
`1.0`, so a box rendering flat out sits *above* 1.0 — `3.0` means "three deep per core". Values
above `1.0` were silently discarded before the fix that added this section, which is why raising
this limb appeared to do nothing.

Watch `themeOptimizer.pressure.reason` on `/status.json` to see which limb is actually holding:
`load N per CPU`, `CPU N%`, `memory available N%`, or `host recovering` (a limb that tripped and has
not yet fallen back to its resume side). Tune the one that is named; the others are not the problem.

Undo it by removing the properties and restarting once the catalogs report converged.

### Regenerating a catalog's warmed theme renders

Two admin routes for pixels you suspect are wrong for a reason no fingerprint sees. A base-image
bump that changed the installed fonts was the case that motivated them; the fingerprint now reads
the font inventory and the rasteriser sonames itself, so these are for whatever is left over.

```bash
# Mark this catalog's warmed renders for re-render. Nothing is deleted: every preview keeps
# serving while the background pass replaces them. Answers {"queued": true, "entries": N}.
curl -sX POST -H "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" \
  https://<host>/admin/catalogs/m3-catalog/theme-cache/regenerate

# Take them instead. Every preview for that catalog goes cold at once and is re-rendered from
# nothing — the cost `regenerate` exists to avoid, so this is the second choice of the two.
curl -sX POST -H "X-Compose-Preview-Admin-Token: $SERVE_ADMIN_TOKEN" \
  https://<host>/admin/catalogs/m3-catalog/theme-cache/drop
```

Both wake the catalog's optimizer, so the work starts with the response rather than waiting on the
next rotation — and both skip the wake when theme optimization is switched off on this box, because
there is then no pass with a queue to work and resuming a suspended host would cold-start a daemon
and spend a live seat on a refill that cannot happen. A mistyped system is a `404`, not a silent
success.

**A `409` from either is "contended, retry"** — a render held the generation write lock as you
called, and reporting that as success is the one failure mode a drop must not have. From
`regenerate` it can also mean the request could not be made durable (a full or read-only cache
volume) or that theme optimization is switched off on this box, so nothing would ever work the
queue. Each route reports the refusal in its **own** field: `regenerate` answers `"queued": false`
rather than a count, and `drop` answers `"dropped": false`. Retry logic reading the wrong one finds
it absent and takes a refusal for a success.

**Deliberately not buttons on `/status`.** That page authenticates with `SERVE_TOKEN`; these routes
require `SERVE_ADMIN_TOKEN`, which is a different and much smaller audience. A button would have to
bridge that gap, and every way of bridging it either puts the admin credential in a page that
merely holding the serve token can read, or invents a second, weaker way into an admin route. These
are rare operator actions, and a drop takes a warm catalog cold across every one of its renders —
not a thing to make one click away from a page a wider audience can already see.

What `/status` *does* show is when a catalog needs one: a row reading
`themes optimized 10440/10440 · 10440 awaiting re-render` is warm everywhere and finished nowhere —
every one of those renders is still queued for replacement, and until the pass gets to them the
catalog is serving pixels it does not consider current. `/status.json` carries the same figure as
`catalogList[].themeOptimization.dirty`.

The row deliberately does not say where those pixels came from or what the pass is doing right now.
Both are usually "another build" and "re-rendering", but `regenerate` marks *this* build's renders
too, and the queue can be paused or waiting on admission — the count cannot tell you which, so it
does not claim to. A `· N failed` beside it is the one to act on: those are targets the pass has
given up re-rendering, and they stay on the old pixels until something changes.

### GitHub auth

To keep catalog browsing public while requiring GitHub sign-in for live sessions and playground,
create a GitHub OAuth app with callback:

```text
https://preview.example.com/auth/github/callback
```

Then add the OAuth values to the host `.env` and recreate the preview service:

```bash
SERVE_GITHUB_AUTH_CLIENT_ID=...
SERVE_GITHUB_AUTH_CLIENT_SECRET=...
SERVE_GITHUB_AUTH_COOKIE_SECRET=... # openssl rand -hex 32
```

The compose profile derives the callback base URL from `DOMAIN`; set
`SERVE_GITHUB_AUTH_CALLBACK_BASE_URL` to override.

### Optional UI Builder hostname

Set `SERVE_UI_BUILDER_HOST=ui.example.com` to serve the existing editor on an additional
hostname. Point its DNS A/AAAA records at this deployment (a CNAME to `preview.example.com`
also works). Compose passes the name to both the server and Caddy, which provisions
TLS using the existing proxy block. Recreate the preview and Caddy containers after
changing `.env`.

`https://ui.example.com/` redirects to `https://ui.example.com/ui-builder/`, preserving the query.
Editor assets, REST APIs, preview frames and WebSockets use that same origin and the
same backend/design store. Existing `preview.example.com/ui-builder/` links continue to work.

To make the hostname the builder — `https://ui.example.com/` the editor's home and
`https://ui.example.com/<design>` a design — also set `SERVE_UI_BUILDER_HOST_ROOT=true`
(`uiBuilder.hostRoot` in settings.json). On that host:

- every server route keeps its path: `/start`, `/api/…`, `/mcp`, `/agent-access/…`,
  `/oauth/…`, `/.well-known/…`, `/auth/…`, `/admin/…`, `/healthz`, `/readyz`, `/version`,
  `/status`, `/robots.txt`, `/sitemap.xml`, the icons and manifest, `/assets/…`, `/wasm/…`,
  the Remote Compose players and fonts. The list is `ServeSites.RESERVED_SYSTEMS`, the same
  allowlist a top-level site uses, so a route added later is carved out with it;
- the catalog namespace (`/<system>/…`) is given up — catalogs stay on every other host;
- a browser opening a `/ui-builder/…` page is redirected (302) to its rooted URL; assets,
  API calls and form posts under `/ui-builder/` are served where they are, so an older
  editor bundle keeps working;
- the editor shell carries `<meta name="ui-builder-base-path" content="/">`. An editor that
  reads it writes rooted links; one that does not keeps writing `/ui-builder/<design>` links,
  which still open (one redirect each).

A design whose id is a reserved segment (a design named `api`) has no rooted URL; its
`/ui-builder/<id>` link keeps working.

For shared GitHub sign-in between these sibling hosts, either keep the cookies host-only and let the
callback host hand each one its session (`auth.github.cookieDomain` `none`; see *Host-only sign-in
by handoff* below), or explicitly set a shared parent:

```dotenv
SERVE_UI_BUILDER_HOST=ui.example.com
SERVE_GITHUB_AUTH_COOKIE_DOMAIN=example.com
SERVE_GITHUB_AUTH_CALLBACK_BASE_URL=https://preview.example.com
SERVE_UI_BUILDER_START_URL=https://yschimke.github.io/compose-ui-builder/
SERVE_CLI_START_URL=https://yschimke.github.io/compose-ai-tools/
```

Keep the OAuth app's callback at `https://preview.example.com/auth/github/callback`.
The configured builder hostname joins the existing callback return allowlist and
browser-origin checks. The auth cookies retain `Secure`, `HttpOnly`, `SameSite=Lax`
and `Path=/`. A cookie domain of `preview.example.com` cannot cover `ui.example.com`; the image
never automatically widens it to `example.com`. Every subdomain of `example.com` receives the
shared session, so this configuration assumes control of that whole domain.

When widening an existing `Domain=preview.example.com` deployment to `example.com`, browsers keep
the old `Domain=preview.example.com` cookies beside the new ones. The server expires the
host-only variant and every variant scoped between the request's host and the configured
domain whenever it sees them, and the callback accepts a state matching any `cp_gh_state`
the browser sends, so existing visitors sign in again without clearing cookies by hand.

The optional start URL makes `/start` on the builder hostname redirect to the guide.
`SERVE_CLI_START_URL` (settings.json's `cli.startUrl`) does the same for `/start` on every other
host — `preview.example.com/start` and each top-level site — sending it to the CLI and project-previews
guide; unset, `/start` there stays the default catalog's landing.
To keep the guide at the short address instead of redirecting, see *Start pages served in place*
below; the edge then answers `/start` before the app does.

#### Start pages served in place

The caddy edge can serve each guide **at** `/start/`, proxying it from wherever it is hosted, so
`preview.example.com/start/install/` stays in the address bar:

```dotenv
START_SITE_URL=https://yschimke.github.io/compose-ai-tools/
UI_BUILDER_START_SITE_URL=https://yschimke.github.io/compose-ui-builder/
```

`START_SITE_URL` serves every hostname but the builder's (the catalog host and each top-level
site); `UI_BUILDER_START_SITE_URL` serves `SERVE_UI_BUILDER_HOST` and is ignored without it. Each
must be `https://`. `/start` redirects to `/start/`, a request for `/start/<path>` is fetched from
`<site>/<path>` with the site's own `Host`, and a redirect the site answers with (GitHub Pages adds
trailing slashes) is rewritten back under `/start/`. The site must be built with `/start` as its
base path, or its absolute asset and navigation links point at the host it was built for.

Both unset (the default), no route is generated and `/start` reaches the app exactly as before.
They are read by `caddy-entrypoint.sh` at container start, so a change needs
`docker compose up -d caddy`, not a new image. Once a guide is served in place, the app's own
`SERVE_UI_BUILDER_START_URL` / `SERVE_CLI_START_URL` redirect is never reached on that host and can
be left unset.

**With top-level sites configured, sign-in crosses hosts one of two ways.** A cookie domain
(`SERVE_GITHUB_AUTH_COOKIE_DOMAIN`) scopes both auth cookies to a parent domain, so one sign-in
covers this host and every site hostname under it — sign in on `preview.example.com` and
`m3.preview.example.com` is signed in too. The entrypoint derives it from `DOMAIN` when the box has
any site configured — `SERVE_SITES`, or a `sites` entry in `catalogs.json`; set it explicitly to
narrow it, or to `none` to keep cookies host-only:

```bash
SERVE_GITHUB_AUTH_COOKIE_DOMAIN=preview.example.com
```

Every host under that domain is inside the session's reach — the browser sends the session cookie
to any server answering there, yours or not — so name the narrowest one covering your sites, and
don't use one at all if anything else is hosted under it. A public suffix, or a domain that doesn't
cover the callback host, is refused at startup rather than producing cookies the browser drops
silently.

**Host-only sign-in by handoff.** With the cookie domain `none` (settings.json
`"auth": {"github": {"cookieDomain": "none"}}`) and a pinned callback, no cookie names a `Domain`,
and each configured site host — `SERVE_SITES`, the catalogs file's `sites`, `SERVE_UI_BUILDER_HOST`
and the white-labelled builder host — gets its own session from the callback host:

1. `/auth/github/start` on a site host sets a host-only nonce cookie (`__Host-cp_gh_handoff`) and
   redirects to the callback host's `/auth/github/start`, carrying the site host, the page and the
   nonce's SHA-256. The state cookie is set there, on the host GitHub returns to, so the CSRF check
   is the one it always was.
2. The callback signs the callback host in, mints a code — single-use, valid for 60 seconds, for
   that one site host and that nonce — and redirects to `https://<site>/auth/github/handoff?code=…`
   with `Referrer-Policy: no-referrer`. The site host must be configured: anything else returns to
   a path on the callback host, never an open redirect.
3. `/auth/github/handoff` spends the code on first use, checks it was minted for this host and
   that the browser holds the matching nonce, sets this host's own session, and returns to the
   page. A code read out of a URL, sent to another browser or to another host, signs no one in.
4. Already signed in on the callback host, a site host's sign-in skips GitHub and goes straight to
   step 2.

**Reusing the sign-in from another service on the same host.** `GET /auth/github/whoami` answers
`{"login": "…", "guest": false}` for the browser's session, or `401` without one, with `no-store`
and no CORS headers. A service that shares a site host and is routed beside the server can send it
the visitor's `Cookie` header over the internal network instead of running its own OAuth app; on
ha.coo.ee the HA card design server does this for `/my`, and starts sign-in at
`/auth/github/start?return=/my`.

Over HTTPS the cookies are named with the `__Host-` prefix (`__Host-cp_gh_auth`,
`__Host-cp_gh_state`), which a browser refuses to set with a `Domain`, so a sibling host can't plant
a session of its choosing either. Sessions written for a shared domain before the switch aren't
read, and are expired for every parent domain the first time the browser is seen; visitors sign in
once more (GitHub asks for no consent the second time). That includes a box with a pinned callback,
no cookie domain and no sites, which is in this mode already. The `preview` and `playground` services
read the same settings, so they switch together; they must agree on the cookie domain.

**Signing out** ends that GitHub sign-in on every host it was handed to, not only the host it was
pressed on: each copy carries the sign-in's time, and the server refuses all of them from then on.
Another browser or device, signed in separately, stays signed in. The record lives in the `preview`
process's memory until the sessions would have expired anyway, so a restart forgets it, and the
`playground` service only sees the sign-out of the cookie cleared on its own host. Empty `SERVE_GITHUB_AUTH_USERS` allows any
signed-in GitHub user to use live previews; playground additionally requires **write** access to
`SERVE_GITHUB_AUTH_REPO` (default `yschimke/compose-ai-tools`). Set `SERVE_GITHUB_AUTH_USERS` to a
comma-separated login list only if you want to narrow sign-in for both surfaces. With a list set,
`SERVE_GITHUB_AUTH_ORGS` (comma-separated GitHub organizations, e.g. `your-org`) admits every member
of those orgs as though they were on the list, which is how a whole team gets edit access without
anyone maintaining logins; it adds `read:org` to the requested scope, and a private membership only
counts where the org allows this OAuth app (a public membership always does). With a list or orgs set,
`SERVE_GITHUB_AUTH_GUESTS=1` lets every other GitHub account sign in as a **guest**: it sees the
UI-builder designs shared with it, read-only, can ask for edit access through an agent grant, and
counts as signed out everywhere else. `SERVE_GITHUB_AUTH_OPEN_UI_BUILDER=1` opens the UI builder
to every signed-in **member** — with no list or orgs set, that is any GitHub account: they may
create, edit and export designs, and approve agent grants carrying those three capabilities, without
access to `SERVE_GITHUB_AUTH_REPO`. The playground and image uploads still require it, guests stay
read-only, and each design's own sharing still decides who may touch it. The OAuth app
requests GitHub's `repo` scope so private repository access can be checked during sign-in; the
server stores only the signed login and the access verdict, not the OAuth token.

### UI-builder design visibility

`SERVE_UI_BUILDER_DEFAULT_VISIBILITY=public` starts every new UI-builder design **public**: anyone
with its link can open it read-only, signed in or not, and the link unfurls
with the design's own picture. Only the owner and the people they share with can change it, and a
public design is not listed on anybody else's designs page. Owners switch any one design between
public and private from its share page. Unset (or `private`) keeps the old behaviour: a design is
private to its owner and whoever it is shared with.

### Kobento `.rc` export

A catalog of [Kobento](https://mcp.kobento.dev/)'s components (`kobento`, from
`yschimke/kobento-catalog-out`) exports its designs as Kobento component JSON. Only Kobento's
hosted `convert` can expand those component calls, so a plain `.rc` of the same design is compiled
there, on **this box's** one service-account token:

```
SERVE_UI_BUILDER_KOBENTO_TOKEN=...   # a Kobento account's token; read by the server, never put on argv
```

With it set, the Kobento catalog advertises `remoteDocument` and the editor's Export menu offers
**Download .rc**; the server sends the design's Kobento JSON to `https://mcp.kobento.dev/mcp`
(`tools/call` `convert`) and serves the bytes Kobento returns. Unset, Kobento designs export as JSON
only. `SERVE_UI_BUILDER_KOBENTO_TOKEN_FILE` (a Docker secret) works in place of the variable.

### UI-builder guidelines check

`ui_builder_check_design` can also run a `guidelines` check: a model, reached through
[OpenRouter](https://openrouter.ai), judges a design against the Android design guides for its
platform (Wear OS for `wear-m3`/`remote-m3`, AI glasses for `glimmer`, phones and tablets for
`m3`) and reports each broken rule as a warning or note with its developer.android.com source. The
rules, the prompt and the pictures it is shown are compose-ui-builder's (`ui-builder-export`), so they
change with the `composeai-ui-builder` pin. It runs on **this box's** OpenRouter key, so it is off
unless both are set:

```
SERVE_UI_BUILDER_GUIDELINES_OPENROUTER_KEY=sk-or-...   # read by the server, never put on argv
SERVE_UI_BUILDER_GUIDELINES_USERS=your-login           # GitHub logins who may spend it, and/or
SERVE_UI_BUILDER_GUIDELINES_ORGS=your-org              # members of these GitHub orgs
```

Only the key (and the GitHub token below) belongs in `.env`. Who may spend it, the model, the
picture budget and the evidence triage are `uiBuilder.guidelines` in
[`settings.json`](SETTINGS.md), and they change **live** when it is published: no restart, no SSH.

A key with nobody named is refused at startup. An agent working under an access grant counts as the
person who approved it. Org membership is asked of GitHub and remembered for ten minutes; without
`SERVE_UI_BUILDER_GUIDELINES_GITHUB_TOKEN` (a token of an org member with `read:org`) only
**public** memberships are visible. `SERVE_UI_BUILDER_GUIDELINES_MODEL` picks the OpenRouter model
(default `deepseek/deepseek-v4.1-flash`, called directly: `typesafe/jev-router` routes to the same
model most of the time, but at random, through dearer providers, and reads no images). Each record
keeps the model that actually answered, its provider, cost and generation id, and a router's
reason. Before a check, the box asks Jev (`typesafe/jev-1.13`, a fraction of a cent) which extra
evidence would help — a dark render, a large-font render, the accessibility tree — and gathers
only that; `SERVE_UI_BUILDER_GUIDELINES_TRIAGE=off` skips it. Everyone else gets the check reported
as skipped, and can copy the agent prompt from the editor's Guidelines section to run the same rules
through their own agent (`ui_builder_guidelines_prompt` and `ui_builder_record_guidelines`).

A catalog that publishes `ui-builder.guidelines.json` beside its `ui-builder.json` (format
`compose-ui-builder/catalog-guidelines/v1`) has its designs checked against **its own** rules and
shown **its own** pictures; the box reads the file from the delivery branch with the catalog, and
serves it at `GET /api/ui-builder/v1/catalogs/{catalogId}/guidelines`, which a prompt's
`rules.source` links. A catalog that publishes none, or one whose file is malformed or written for
another catalog, falls back to the rules compose-ui-builder bundles.

Without any key, `ui_builder_guidelines_prompt` (and `GET /api/ui-builder/v1/designs/{id}/guidelines/prompt`,
which the editor's **Show the prompt** reads) hands out the same request, pictures included, so an
agent can judge it with its own model and record the verdicts with `ui_builder_record_guidelines`.
Each design keeps one latest result under `<ui-builder state>/guidelines/`, whoever ran it; the
editor reads and posts it at `/api/ui-builder/v1/designs/{id}/guidelines`.

An account on that list can also run the check from the editor on this box's key, without a key of
its own. The editor asks `GET /api/ui-builder/v1/designs/{id}/guidelines/access`, which answers
`{"serverCheck": true|false, "model": "…", "reason": "…"}` and never names the key or who else may
spend it. It then runs `POST /api/ui-builder/v1/designs/{id}/guidelines/check?revision=`, which checks
the current revision as `ui_builder_check_design` does with `rendered: true`, records the result as
that account's run and answers with it. That request answers 403 for an account that is not enabled
and 409 for a revision that is no longer current. Two editors asking at once spend the key once.

The prompt's pictures are native renders, kept per design revision under
`<ui-builder state>/thumbnails/guideline-frames/` and drawn again only when the design changes (about
30 seconds after its last edit, behind the design list's thumbnails). A prompt waits at most
`SERVE_UI_BUILDER_GUIDELINES_PICTURE_BUDGET` seconds (default 45) for pictures it has not drawn yet;
the rest are left out, named in its provenance, and attached the next time it is asked. A picture the
renderer drew at some other size than its frame is left out too, rather than shown as something it
is not.

### Playground

> **The engine can run without the playground.** `SERVE_COMPILE_ENGINE=1` starts the
> compile engine described below for the UI builder's native preview and inline Remote Compose
> capture, and leaves the public surface unmounted: `/playground` answers with the disabled page,
> `/pg/` and `POST /api/{v}/compiler/run` are absent, and no viewer or catalog page offers the
> handoff. `/status.json` → `playground.publicSurface` is `false`. Set `SERVE_PLAYGROUND=1` as well
> to mount the public surface over the same engine.
>
> Every `SERVE_PLAYGROUND_*` knob in this section configures the engine either way. A pinned
> `SERVE_PLAYGROUND_BUNDLE` without `SERVE_COMPILE_ENGINE` still enables the public playground, as
> it always has.

`/playground` is disabled unless the preview service is started with a catalog live bundle that can
seed the snippet classpath **and** the `--public` admission gate lets the lane through. On a public
host the gate admits on either of two independent bases (issue #3210):

| Posture | What admits it | What it costs |
|---|---|---|
| **repo-access-gated** | GitHub auth configured, so `/playground`, `POST /api/{v}/compiler/run` and `/pg/` all require a signed-in user with **write** access to `SERVE_GITHUB_AUTH_REPO` | Nothing beyond OAuth secrets — **this is the posture this image supports** |
| **contained** | `SERVE_PLAYGROUND_SANDBOX` set to a profile that both passes the startup containment probe *and* applies CPU/pid caps | A jail this image cannot currently provide (see below) |

Anonymous **and** uncontained is refused outright, with a startup log line naming both remedies.

Admission is not the last gate, and the one after it is easy to miss. The lane also needs a **Kotlin
compiler** to build the snippet with, which the serve host has no Gradle plugin to supply: it loads
`kotlin-build-tools-impl`, `kotlin-compiler-embeddable` and the Compose compiler plugin from
`lib-bta/` in the CLI install (`-Dcomposeai.cli.libBtaDir`, baked here as `/opt/lib-bta`). Earlier
images did not carry that directory at all, so a correctly configured box logged

```
serve: playground admitted — public host, repo-access-gated …
serve: playground compiler unavailable — no lib-bta/ in the CLI install. Playground disabled.
```

— admitted on the line above, gone on the line below, with `/playground` simply absent. If you see
the second line on a newer image, `JAVA_TOOL_OPTIONS` was replaced and took the flag with it; use
`SERVE_JAVA_OPTS` to *add* options instead (the entrypoint restores the sidecar flags and says so).

**Configure the repo-access-gated posture** — set the GitHub OAuth secrets from the section above,
then name a catalog this box already serves:

```bash
SERVE_PLAYGROUND_BUNDLE=compose-m3
SERVE_PLAYGROUND_COMPILE_SLOTS=1
```

For the opt-in incremental-editing trial, enable the single whole-host lease:

```bash
SERVE_PLAYGROUND_EDITING=1
SERVE_PLAYGROUND_EDIT_LEASE_TTL=900   # idle seconds; optional, default 15 minutes
```

This knob is ignored unless GitHub auth is configured. A signed-in user explicitly presses
**Acquire editing lease**; while they hold it, Run reuses that lease's source tree, class output,
and Kotlin Build Tools API incremental state. Exactly one user can hold the lease across the host,
and each successful revision still gets an immutable preview-token snapshot. Release it from the
same button or let the idle TTL expire.

The trial is deliberately easy to observe at `/status.json` → `playground.editing`: `active`,
`lastRevision`, `acquisitions`, `compileAttempts`, `incrementalCompiles`, `fullFallbacks`, and
`lastCompileMillis` are process-lifetime signals suitable for a production soak. No login or lease
capability is exposed there. With a configured sandbox, compilation remains in the capped child;
the current trial reuses its on-disk IC state but still starts a child for each Run. A recycled warm
jailed worker is the next latency step, not a prerequisite for safely collecting correctness data.

`SERVE_PLAYGROUND_BUNDLE` takes either a **served catalog system id** (as above) or a local
`.bundle` path (`/config/playground-cmp.bundle`); a value with a path separator, a `.bundle`/`.png`
suffix, or one that names an existing file is read as a path, anything else as a system id. Prefer
the system id: it reuses the bundle `--catalogs` already fetched and verified, so there is no file
to place on `/config` and nothing to go stale when the catalog's delivery branch moves. Naming a
system this box doesn't serve is a startup error listing the ones it does.

The classpath resolves the first time someone compiles, not at boot — the catalog it names is
fetched in the background after startup, so `serve: playground cmp classpath resolved from served
catalog 'compose-m3'` appears on the first run, and until then `/playground` reports the mode as
unavailable. Once resolved it is **pinned for the life of the process**: a later catalog refresh
does not move it, because live snippet JVMs hold those jars open. Restart the container to compile
against a newer catalog ABI.

### Playground in its own container

The public playground can run in a container of its own beside `preview`, so it has its own memory
cap and can be stopped, restarted or rolled back without touching catalog browsing or the UI
builder. It is opt-in, and three settings in `.env` turn it on:

```bash
COMPOSE_PROFILES=playground      # start the `playground` service
PLAYGROUND_UPSTREAM=playground   # caddy routes the playground's paths to it
SERVE_PLAYGROUND_EXTERNAL=1      # `preview` keeps linking to the editor it no longer serves
```

Keep `SERVE_COMPILE_ENGINE=1` on `preview` for the UI builder, and leave `SERVE_PLAYGROUND` unset
there. Then `docker compose up -d`.

**What runs where.** The `playground` service is the same image with `SERVE_ROLE=playground`:

| | `preview` | `playground` |
|---|---|---|
| Catalog pages, UI builder, sign-in, MCP, uploads | yes | no |
| Compile engine | for the UI builder | for visitors |
| `/playground`, `/api/<v>/compiler/…`, `/pg/…`, `/pg_<token>/…`, `/d/pg_<id>` | no | yes |
| Theme optimizer, background warming | yes | off |
| Memory cap | `PREVIEW_MEM_LIMIT` | `PLAYGROUND_MEM_LIMIT` (default `6g`) |

Caddy sends exactly those paths to `playground`; everything else, including the shared `/assets/`,
stays on `preview`. Both services run the same `IMAGE_TAG`.

- **Sign-in.** Visitors still sign in on `preview`. A session cookie carries a fingerprint of the
  sign-in repository, the image repository, the allowed users and orgs, and the guest setting, so
  the `playground` service is given all of them (and the cookie secret) to accept the same session.
  Change any of them in `.env` and both services pick it up together.
- **Catalogs.** The playground reads the same `catalogs.json`, trust store and blob cache, and loads
  catalogs only for their compile bundles. It never renders a catalog page, so it never warms one.
- **Remote Compose documents.** The playground's captures are minted as `/d/pg_<id>`, a prefix
  `preview` never mints, so a permalink always reaches the process holding it.
- **Not carried over:** agent grants with the `playground` scope. They are issued by `preview`, so
  an agent cannot compile against the split playground.

**Check it:** `docker compose ps` shows `playground` healthy; `/playground` serves the editor;
`/status.json` on `preview` still shows `playground.publicSurface: false` (that is its engine). A
catalog page offers "open in playground", and the editor's Run returns a frame.

**Turn it off** by unsetting the three settings and running `docker compose up -d`. Caddy then
sends the playground's paths back to `preview`, which shows its disabled page.

### Image lane

`POST /images` lets an agent that just rendered a preview hand the PNG to this box and get back an
embeddable `/i/<id>.png` for a pull-request body — the mechanism
[`share-preview --mechanism serve`](https://github.com/yschimke/compose-ai-tools/blob/main/docs/public-preview-server.md#uploading-a-preview-image---accept-images)
uses when it has neither `gh` nor push rights. Uploading is **never anonymous, on a `--public` box
too**: the caller presents `Authorization: Bearer <github-token>` and GitHub itself is asked whether
that account has access to the gating repository. Reading is open by design — GitHub's image proxy
fetches an embedded image anonymously, so the unguessable 128-bit id is the whole grant.

Turning it on is naming that repository:

```bash
SERVE_IMAGE_UPLOAD_REPO=your-org/your-repo
# optional: SERVE_IMAGE_TTL=604800 (7d default) · SERVE_IMAGE_RATE_LIMIT=60 (uploads/min/account)
```

`SERVE_ACCEPT_IMAGES` is derived from it (`entrypoint.sh`, guarded by
[`test-image-lane-default.sh`](test-image-lane-default.sh)), because that variable exists for
nothing but this lane — naming it and still getting a 404 from `POST /images` is nobody's intent,
and the miss is silent at both ends. Set `SERVE_ACCEPT_IMAGES=0` to keep the lane shut with the
repository named, or `=1` without one to get the server's own startup refusal.

**Which tokens may upload** is `SERVE_IMAGE_UPLOAD_TOKENS` (`--image-upload-tokens`), a comma
list of:

| Kind | What it is | Default |
|---|---|---|
| `app` | A user token issued to this box's own `SERVE_GITHUB_AUTH_CLIENT_ID`, checked with `POST /applications/{client_id}/token` | Always accepted when GitHub auth is configured |
| `personal` | Personal access tokens (`ghp_…`, `github_pat_…`) | On |
| `other-apps` | User tokens issued to any other OAuth or GitHub App — `gh auth token` is one, issued to the GitHub CLI | Off when GitHub auth is configured, on when it is not |
| `installation` | GitHub App installation tokens with write on the repository — a GitHub Actions job's `GITHUB_TOKEN` | On |

A user token says who the user is but not who holds it, so with GitHub auth configured a token
issued to some other app is refused (`403`, naming what this host accepts). Without GitHub auth
there is no app to check against, and user tokens are accepted as before. `installation` cannot be
narrowed to GitHub Actions: an installation token cannot name its app (`GET /app` and
`GET /repos/{owner}/{repo}/installation` both need the app's own JWT), so it admits every app
installed on the repository with write. Set `SERVE_IMAGE_UPLOAD_TOKENS=app,personal` to refuse
them. An agent with none of these asks for an agent access grant carrying `images` instead.

A verified token is reused for 60 seconds; a refusal from GitHub for 30. When GitHub can't be
reached the upload gets a `503` and nothing is cached.

The derivation deliberately does **not** key on GitHub auth being configured, the way
`SERVE_AGENT_GRANTS` does. The gating repository falls back to `SERVE_GITHUB_AUTH_REPO`, which this
image defaults to `yschimke/compose-ai-tools` for the playground — so keying on auth would open an
upload lane on every adopter's host gated by that repository's collaborators rather than theirs. An operator who
wants that fallback still gets it by naming the repository explicitly.

Verify after a roll — the row on `/status`, and the refusal an unauthenticated caller gets, which is
the same route answering rather than a 404:

```bash
curl -s https://preview.example.com/status.json | jq '.config | {acceptImages, imageUploadRepository}'
curl -sS -o /dev/null -w '%{http_code}\n' -X POST --data-binary @render.png \
  'https://preview.example.com/images?name=after.png'                  # 401 — lane is up, no credential
curl -sS -H "Authorization: Bearer $GITHUB_TOKEN" --data-binary @render.png \
  'https://preview.example.com/images?name=after.png'                  # 201 + the markdown to paste
```

### Widening the background render lane (`SERVE_BACKGROUND_RENDERS`)

The theme optimizer's renders run in their own server-wide lane, so a visitor's render is never
queued behind more than a bounded number of background ones. Unset, the server derives that lane
from `SERVE_LIVE_SEATS`:

```
(seats − stream reserve) / Android seat weight,  clamped to [1, 3]
```

**The clamp is reached at 8 seats**, so on a bigger box the lane stops widening while everything
else scales with the budget. Raising `SERVE_LIVE_SEATS` from 8 to 12 on a container allowed 24 GB
left the lane at 3, unchanged.

Name it explicitly to go past that:

```
SERVE_BACKGROUND_RENDERS=5
```

Deliberately un-clamped: the derivation is conservative because it is guessing, and an operator
naming a number has looked at their own box. The seat budget still bounds how many daemons those
renders can actually occupy, so this widens the queue rather than licensing unbounded memory.

Before this existed the knob was reachable only as a system property, and the prebuilt image bakes
`JAVA_TOOL_OPTIONS` into its own `ENV` — so on this deployment there was no way to set it short of
rebuilding the image. `SERVE_JAVA_OPTS` below is the general answer to that; this flag stays because
it is one an operator reaches for often enough to deserve a name.

### Setting any other JVM or `composeai.*` property (`SERVE_JAVA_OPTS`)

**Do not set `JAVA_TOOL_OPTIONS` in the compose file.** The image bakes its own — the heap ceiling,
the daemon library directories, the render timeouts, the sandbox boot settings — and an environment
entry *replaces* that whole string rather than adding to it. The container then starts without its
heap ceiling and without the paths the daemon lane needs, for the sake of one `-D`. Nothing in the
resulting failure points back at the change.

Since 2.3.5 the entrypoint re-adds any `-Dcomposeai.cli.lib*Dir` a replaced string dropped, and
logs that it did: losing those is what silently turns every live render lane into baked snapshots.
It once cost a production host its desktop catalogs, under a degradation that blamed a daemon which "could
not be started". A path you set yourself is left alone. Everything else the baked string carries —
the heap ceiling, the render timeouts, the sandbox boot budgets — is still yours to lose, so use
`SERVE_JAVA_OPTS`.

Use this instead. The entrypoint appends it to whatever the image already carries:

```
SERVE_JAVA_OPTS=-Dcomposeai.serve.themeOptimizationIdleMillis=10000
```

Space-separate several. Last wins within `JAVA_TOOL_OPTIONS`, so this can override a baked value as
well as add one.

It is **inherited by the daemon JVMs** the server spawns, exactly as the baked options are. That is
what makes it the right layer for a render-side property, and the thing to know before putting a
heap flag here — every sandbox would take it as its own.

The knobs this reaches that nothing else did:

| Property | What it does |
| --- | --- |
| `composeai.serve.themeOptimizationIdleMillis` | Quiet window before an optimizer pass may **start** (default 60000). See the section below. |
| `composeai.serve.themeOptimizationGateCeilingMillis` | How long the gate may withhold a turn before one is forced anyway (default 600000). The floor under throughput on a box that never goes quiet. |
| `composeai.serve.themeOptimizerSliceMillis` | How long one admitted catalog holds a lane before handing it back. |
| `composeai.serve.optimizerStopMemoryAvailableFraction` / `…Resume…` | Where the pressure gate stops and resumes on memory. |
| `composeai.serve.optimizerStopCpuUtilization` / `…Resume…` | The same for CPU, and `…LoadPerCpu` for load average. |
| `composeai.serve.optimizerStarvationCapMillis`, `…DutyCycleMillis` | How long a hold may last before the gate opens a window anyway, and how long that window is. |
| `composeai.serve.catalogRenderCacheMaxBytes` | Per-catalog memory window for rendered pixels. |
| `composeai.serve.themeOptimization` | `false` switches the optimizer off entirely. |

The pressure thresholds in particular are documented in the source as "a property of the host, not
of the code, and it needs to be settable without a rebuild" — which was true of the intent and not
of this image until now. A box whose steady state is 18% available memory has a resume threshold set
below its own baseline, so the gate latches on the first transient dip and never reopens.

### Letting the optimizer start on a busy box

A theme-optimizer pass may only *start* once the whole server has been untouched for a quiet window,
60 seconds by default. That is the "don't begin work on a box someone might be using" rule, and it
assumes a box that goes quiet.

**A public box serving many catalogs may never do so.** When it does not, the pass falls back on its
forced-turn ceiling — one preview per catalog per ten minutes — and throughput collapses to roughly
a hundred entries an hour against a warm render of well under a second. What that looks like on
`/status.json`, and worth confirming before reaching for this:

- `turnsGranted` and `turnsYielded` within a handful of each other on every catalog: every turn the
  gate hands out is being taken straight back.
- `gateWaitMillis` several times `renderMillis` — measured on a production host, 1,789s against 427s.
- `themeOptimizer.pressure.constrained` **false** and memory healthy, so nothing else is the cause.

```
SERVE_JAVA_OPTS=-Dcomposeai.serve.themeOptimizationIdleMillis=10000
```

This does not remove the courtesy the window encodes. It governs *entry*, asked once per pass; a
request arriving **during** a pass still takes the turn back within about two seconds, so a visitor
waits at most the render already in flight either way.

### Warmed theme renders survive a deploy (`SERVE_THEME_CACHE_DIR`)

The server pre-renders every catalog preview under every declared theme while the box is idle, so a
visitor's theme selection is instant rather than a cold render. On a host serving a large catalog
set that is 18,604 renders, and it takes the better part of a day of quiet to fill.

**That work is held on disk by default**, on the dedicated `preview_theme_cache` volume:

```
SERVE_THEME_CACHE_DIR=/theme-cache        # the default; `none` for a memory-only cache
SERVE_THEME_CACHE_MAX_BYTES=4294967296    # 4 GiB — see below for where that comes from
```

The default was `none` — memory-only — and while it was, **theme optimization could not finish**.
Without a disk tier the warmed renders live only in the serve process's heap, so every container
recreation starts the pass again from zero, and the rolling update is a container recreation.
Measured across one morning: 1,502 of 18,604 entries after a 40-hour uptime, then 0 an hour later,
then 0 again — three releases, three resets. A pass that needs a day to complete cannot outrun a
deploy cadence measured in hours. The in-memory tier is deliberately a 128 MB window onto a
generation several times that size, so it was never going to hold the whole answer by itself.

Sizing: a fully warmed set measures **~0.93 GiB** here — 1,503 cached renders occupied 76.8 MiB,
i.e. ~52 KiB/entry, across 18,604 declared targets. The 4 GiB cap is ~4x headroom for superseded
generations awaiting their sweep, and is deliberately below the server's own 8 GB default because
the catalog blob pool on the same disk really does sit at its full 8 GB.

Staleness is handled rather than assumed away. A generation is keyed by a fingerprint of everything
that decides the pixels; because an input nobody thought of could still escape it, the server
re-renders a sample of the adopted entries at startup and discards the entire generation on any
mismatch, so a fingerprint miss costs a re-render rather than serving wrong pixels.

**A release keeps the warmed renders; a new base image does not.** The tool version used to be part
of that fingerprint, which meant every release orphaned the whole store — and with four versions
shipping inside four hours here against a pass that needs the better part of a day, the cache was
invalidated faster than it could ever fill and was adopted exactly zero times. The version was never
proof of anything anyway: it stood *proxy* for the container image, which a base-image bump changes
without moving the version at all.

So the fingerprint reads the **render environment** directly instead — the JVM's own version, the
architecture, the inventory of `/usr/share/fonts` and friends, and the freetype / fontconfig /
harfbuzz sonames. Four builds out of one base image share a generation and adopt each other's
renders; one build on a bumped base image gets its own directory and warms from cold, which is the
correct answer and used to depend on a five-entry sample happening to draw one of the rows that
moved. Renders written by another build of the same image are adopted and treated like any other
adopted entry — withheld from reads until the re-rendered sample agrees, whole generation discarded
when it does not. Each generation's manifest names the build that last **opened** it (not
necessarily one that wrote a PNG there — a replica that fails readiness still leaves its version
behind).

For the case where you already **know** the pixels moved for a reason none of that reads, evict the
store outright:

```
SERVE_THEME_CACHE_EVICT=1
```

It fires on **every** start while set, so leave it in for one roll and then take it out again. The
eviction also leaves an `evicted-at` marker at the store root, because the rollout is zero-downtime:
the outgoing replica keeps rendering into the same volume while the incoming one boots, and anything
it writes inside the following grace window would otherwise repopulate the generation with exactly
the pixels you evicted. The marker makes those renders dirty instead, so you do not have to stop
every writer first. Clearing the marker by hand is safe once the roll has settled. An ordinary
renderer change needs none of this; the fingerprint and the sample verification are what that is
for.

Read `themeCache` on `/status.json` to confirm it is on — it
is `null` when there is no disk tier, and each catalog's `renderCache.persisted` is `null` beside
it. `renderCache.persistenceOff` names the reason when a catalog fell back to memory-only for some
*other* cause (an unreadable launch descriptor, a fingerprint it could not compute).

### Letting visitors pick the catalog

`SERVE_PLAYGROUND=1` adds a **Catalog** selector to the editor, offering every catalog this box
already serves instead of only the pinned one:

```bash
SERVE_PLAYGROUND=1
SERVE_PLAYGROUND_BUNDLE=compose-m3     # optional: preselected as "Server default"
SERVE_PLAYGROUND_CATALOG_LIMIT=6       # optional: how many may resolve at once (default 6)
```

The two compose — with both set, the pin stays the preselected default and the served catalogs
follow it, so adding `SERVE_PLAYGROUND=1` to a working deployment changes nothing about what it
already compiled. Set on its own it enables the lane with **nothing** pinned; the selector then
starts on the first catalog that has loaded, and `/playground` says "No catalogs available yet…"
until one does.

The selected catalog decides the mode too: its bundle `backend` is what picks the renderer, so a
`desktop` catalog offers Compose (Desktop) and an `android` one offers Compose (Android) + Remote
Compose. Catalogs whose modes this container can't render — Android ones without the
`lib-daemon-android` sidecar — are simply not listed.

**This image already carries the Android bits**, so that exclusion does not apply here: the
render-runtime base it is built `FROM` (compose-preview-daemon's
`ghcr.io/yschimke/compose-preview-render-runtime`) bakes the Robolectric sidecar at `/opt/lib-daemon-android`
(pointed at by `-Dcomposeai.cli.libDaemonAndroidDir` in `JAVA_TOOL_OPTIONS`) and a minimal Android
SDK at `/opt/android-sdk` (`ANDROID_HOME`), because the Wear catalog's *live* tier needs exactly the
same two things. Turning the selector on is therefore all it takes for an Android-backed catalog
here — `wear-m3`, `remote-m3`, the Wear app catalogs — to be offered and to compile. No image
change, no extra download, no `SERVE_PLAYGROUND_ANDROID_BUNDLE`.

Remote Compose mode has one extra requirement: it publishes its capture into the `/d/` document
store, so it needs `SERVE_ACCEPT_DOCS=1`. Without it the Android catalogs still offer Compose
(Android); only the Remote Compose mode stays absent.

Confirm what actually came up rather than assuming — the startup line
`serve: playground enabled (POST /api/1/compiler/run) — … android-render✓ catalog-selector✓(≤6)`
in `docker compose logs preview`, and `/status.json` at `playground.catalogSelector` (null means the
selector never came on) and `playground.modes`.

> **An existing box needs its `docker-compose.yml` updated too, not just its `.env`.** Compose does
> not forward the host environment — a variable absent from the `preview` service's `environment:`
> block never reaches the container, and the entrypoint then skips the flag silently. Every variable
> on this page is forwarded by the compose file in this directory, but a clone predating that is why
> `SERVE_PLAYGROUND` could be set in `.env` for months and do nothing. `git pull` the compose file
> before debugging a knob that appears to be ignored. CI guards the two files against drifting again
> (`deploy/image/test-compose-env-passthrough.sh`).

Each catalog resolves the first time someone compiles against it and is then held for the life of
the process (its jars are open in live snippet JVMs, so it can't be evicted). That is what
`SERVE_PLAYGROUND_CATALOG_LIMIT` bounds: past it, a run naming a *new* catalog is refused with a
message rather than unpacking yet another bundle onto the disk. Watch it on `/status.json` at
`playground.catalogSelector` (`offered`, `resolved`, `limit`).

Peak compile memory is `SERVE_PLAYGROUND_COMPILE_SLOTS × SERVE_PLAYGROUND_SANDBOX_MEMORY_MB`
(≈3 GB at defaults) on top of the catalogs already loaded, so review `SERVE_LIVE_SEATS` in the same
change on a small box.

### Fair sharing between callers

Compile slots, the compile timeout, the body cap, live seats and the token store are all
**whole-host** bounds — none of them stops one caller from holding every slot with back-to-back
compiles while everyone else is told the playground is busy. A per-caller budget is on by default
and needs no configuration:

```bash
SERVE_PLAYGROUND_RATE_LIMIT=10           # compiles per minute per caller (0 disables)
SERVE_PLAYGROUND_CALLER_CONCURRENCY=1    # compiles one caller may hold at once
```

The caller is the **signed-in GitHub login** where there is one — which on a repo-access-gated host
is every compile — and the client address otherwise. Over budget answers `429` with `Retry-After`,
before the request body is read, so a throttled caller costs the box nothing. Watch it on
`/status.json` at `playground.rateLimit` (`activeCallers`, `trackedCallers`).

> **Anonymous callers are told apart by `X-Forwarded-For`.** The compose file sets
> `SERVE_TRUST_FORWARDED_FOR=1` by default, which makes the limiter (and the grant approval page's
> "Asked from") key on the **last** `X-Forwarded-For` entry rather than the socket peer. That value
> is not client-chosen here: the bundled Caddy, which has no `trusted_proxies` configured,
> **replaces** any `X-Forwarded-For` a client sends with the peer address it saw, and `preview`
> publishes no host port of its own. Without it every anonymous caller shares the bucket keyed on
> Caddy's container address. Set `SERVE_TRUST_FORWARDED_FOR=0` if you publish `8080` directly or run
> the image without a proxy — the header is client-supplied there, so a caller could mint a fresh
> identity per request. Behind a different proxy, turn it on only if that proxy sets the final entry
> itself (nginx's `$proxy_add_x_forwarded_for` appends it). It assumes exactly one proxy hop.

### Containment

`bubblewrap` **is** installed in this image, so `bwrap` is the profile to use here:

```bash
SERVE_PLAYGROUND_SANDBOX=bwrap
SERVE_PLAYGROUND_SANDBOX_RO=/root/.m2/repository,/root/.cache/composeai/fonts
```

That gives a snippet no network, no host filesystem beyond the read-only binds, no view of host
processes, and a cleared environment (so it cannot read `--admin-token` or cloud credentials out of
`/proc/self/environ`). Exactly one path is writable — the session work dir, which is deleted with
the snippet's token. Confirm it took on `/status.json` → `playground.sandbox.probe`: all four of
`egressBlocked`, `filesystemContained`, `processIsolated`, `workDirWritable` should be `true`.

Two things to know about which profile admits the lane, because earlier revisions of this file got
it wrong in both directions:

- **Repo-access-gated (this image's posture).** `PlaygroundPublicGate.decide` returns `Allow` for a
  repo-access-gated host *before* it reaches any profile check, so `bwrap` is accepted here. The
  shipped Compose defaults do not impose container CPU, PID, or memory cgroup caps: operators must
  configure `--memory`, `--cpus`, and `--pids-limit` (or their orchestrator equivalents). The JVM
  ceilings (`-Xmx`, `-XX:ActiveProcessorCount`) are defense in depth, not host-level resource caps.
- **Anonymous (no GitHub auth).** There, and only there, `bwrap` is refused for declaring no CPU or
  process-count cap, and the gate points at `strict` — which needs `systemd-run` and so remains
  unreachable in a container. An anonymous public playground on this image is still not a thing;
  issue #3211 tracks that.

> **Do not reach for `custom:` to work around this.** A `custom:` argv is a **static prefix**
> (`PlaygroundSandbox.command`, `Profile.CUSTOM -> customCommand`) — it is handed no `Paths`, so it
> cannot bind the per-session work dir, whose path does not exist until a compile starts. The two
> reachable outcomes are a jail so tight the render cannot write (preflight fails `workDirWritable`)
> or one loose enough to contain nothing (preflight fails the other three) — and the second is
> admitted silently in the repo-access-gated posture, because admission never rested on the jail
> there. `Profile.BWRAP` builds its argv from `Paths` and binds the work dir correctly. Use it.

`SERVE_PLAYGROUND_ANDROID_BUNDLE` — and `SERVE_PLAYGROUND`'s runtime catalog selector, which offers
every Android-backed catalog — additionally enable the Android / Remote Compose modes. Those need
the `lib-daemon-android` sidecar plus `android.jar`; the sidecar lives in `/opt`, which is already
ro-bound, but Robolectric also resolves an `android-all` jar out of `~/.m2/repository` at run time
and the jail has no network to fetch it. Downloadable fonts are likewise prewarmed under
`/root/.cache/composeai/fonts`. Bind both with
`SERVE_PLAYGROUND_SANDBOX_RO=/root/.m2/repository,/root/.cache/composeai/fonts` —
**prewarm that cache before going public**, since a cold cache inside `--unshare-net` cannot fill
itself. Render an Android preview once with the sandbox off, then turn it on.

If the bundle vars are missing, `/playground` returns a styled “Playground unavailable” page instead
of falling through as a missing design system. If they are set but the gate refuses, you get the
same page plus a refusal line in the startup log saying why — check `docker compose logs preview`
for `serve: playground admitted` / `serve: --playground-bundle …` before assuming the config never
landed.

## Auto-updates (zero-downtime)

Updates are **rolling** — existing traffic keeps being served on the old
container until the new one is up and healthy, so a deploy never 502s. Two
services split the work:

- **`rollout`** updates the `preview` server with
  [docker-rollout](https://github.com/wowu/docker-rollout). It polls GHCR and,
  when a new `:latest` lands, boots a **second** `preview` replica alongside the
  live one, waits for that replica's `/readyz` healthcheck to pass, lets Caddy
  drain traffic onto it, then retires the old replica. The chain stays hands-off:

  > merge → cut a `v*` tag → core release + `preview-host-image.yml` start in
  > parallel → image publishes `:latest` →
  > `rollout` pulls it → new replica boots + goes healthy → traffic drains over →
  > old replica retired

- **`watchtower`** updates only the `caddy` reverse-proxy (below). Caddy publishes
  fixed `80`/`443` ports, so it can't be scaled/rolled; Watchtower's in-place
  recreate is a ~1s proxy blip, and only when the baked-Caddyfile image changes.

### Instant roll on publish (webhook — skips the poll wait)

The `rollout` poll only notices a new image on its next tick, so a fresh release
sits up to `ROLLOUT_INTERVAL` (default 1200s) before the box even *starts* rolling.
The **`hook`** service closes that gap: it exposes a token-gated
`POST /__hooks/rollout` (routed through Caddy) that runs `rollout.sh` immediately, so
the publish CI can push the roll the moment the image lands:

> merge → release tag → `preview-host-image.yml` builds & pushes `:latest` → **its final
> step POSTs `/__hooks/rollout`** → `hook` runs `rollout.sh` → new replica boots +
> goes healthy → traffic drains over → old replica retired

**Fire on the image, not the release.** The webhook is triggered from the *end of the
image build*, not a `release: published` event — at image-publish time the GHCR image is fully
self-contained for the server and daemon release inputs, so the box needs **only GHCR** to roll.
Catalog-declared third-party dependencies remain ordinary runtime resolution and are not part of
release convergence.
A `release: published` webhook would fire *before* the image exists and roll the box onto
the *old* `:latest`.

**Safe to expose (behind Caddy TLS):**
- A bearer `DEPLOY_HOOK_TOKEN` is required; **fail-closed** — with none set the `hook`
  service stays up but idle and never opens its port (never an unauthenticated exec
  endpoint).
- The only effect is `rollout.sh` on the **already-configured** image tag. The caller
  can't choose what image runs, so a leaked/replayed token forces at most a rollout
  *check* of the tag the box is already pinned to — a bounded no-op, and idempotent
  (`rollout.sh` rolls only if the pulled digest actually changed).
- Single-flight: overlapping calls fold into the in-progress roll instead of launching
  parallel rollouts.

**Wiring it up.** `setup.sh` generates `DEPLOY_HOOK_TOKEN` into `.env` and prints it. Whatever
publishes or watches your images calls the hook with that bearer token. If you build the image from
a fork of this repository, `preview-host-image.yml` does it for you once the repository has a
`DEPLOY_HOOK_URL` *variable* (`https://<your-domain>/__hooks/rollout`) and a `DEPLOY_HOOK_TOKEN`
secret holding the same value; with no variable the step does not run. The notification is
**best-effort** — any failure just falls back to the poll loop, which still rolls within one
interval. To disable the webhook entirely, comment out the `hook`
service **and** the Caddyfile `/__hooks/rollout` route; the poll loop keeps working.

### Applying config without SSH

The UI-builder catalog settings (`catalogs.json` `uiBuilder`), the editor pin and the **restart**
settings in `settings.json` are read once, when the server starts. Publishing one writes it through
the admin API and the reply says `restartRequired` (or `pending`) — written, not yet serving. The
hook's second route is what closes that: after a PUT that owes a restart, POST
`/__hooks/restart` with the same bearer token, and a fresh replica of the **same tag** boots on the
new config, goes healthy and takes the traffic.

```bash
curl -sX POST -H "Authorization: Bearer $DEPLOY_HOOK_TOKEN" https://<host>/__hooks/restart
```

- **Same zero-downtime swap** as an image update, minus the new digest: `rollout.sh --force`
  (`ROLLOUT_FORCE=1`) rolls even when the pulled image is the one running.
- **Same safety argument** as `/__hooks/rollout`: same token, same single-flight lock, and the
  caller still cannot choose the image — a leaked token buys at most a restart of the pinned tag.
- **A restart is never folded into a rollout already running**, which may have booted its replica
  before the config was written: the hook answers `409`, so retry. A forced `rollout.sh` that finds
  the cross-container lock held waits for it rather than skipping.
- **Check it took:** read `GET /admin/settings`, `/admin/ui-builder/config` and `/admin/editor`
  until none owes a restart. Read more than once in a row — both replicas answer mid-swap.
- The `hook` and `rollout` services run `deploy-hook.sh` and `rollout.sh` from this checkout
  (bind-mounted at `/workspace`), so a change to them reaches the host with its next `git pull`,
  not with the image roll.

**How the swap stays seamless.** `preview` has a Docker `healthcheck` on the
app's ungated `/readyz` **readiness** route — green only once the new replica has
actually rendered a preview, not merely bound its port (that's `/healthz`), so a
replica with a broken render pipeline never gets promoted. docker-rollout won't
retire the old replica until the new one reports `healthy`. Meanwhile the Caddyfile proxies to
`preview` via **dynamic upstreams** (re-resolving the service's Docker DNS every
few seconds) with cross-replica **retry**, so during the brief two-replica
overlap a request that hits the still-booting replica is retried onto the warm
one. Net effect: no dropped requests across an update.

Both `rollout` and `watchtower` poll every `1200`s (set `ROLLOUT_INTERVAL` in
`.env` to change the rollout cadence) and need the Docker socket (root-equivalent
on the host — fine for your own box). `rollout` also mounts this directory
read-only so it can `docker compose pull` + scale `preview`; the vendored
[`docker-rollout`](./docker-rollout) plugin is mounted into the container's CLI
plugins dir (no runtime download).

> **Manual rollout.** `setup.sh` also installs the plugin on the host, so you can
> force a zero-downtime update by hand with `sudo docker rollout preview` (or
> `./rollout.sh`, which pulls first and only rolls if the image changed).

**The reverse-proxy config auto-deploys too.** The `caddy` service runs
`ghcr.io/…/compose-preview-caddy:latest` — a `caddy:2` image with
`deploy/image/Caddyfile` **baked in** — rather than `caddy:2` + a bind-mounted
Caddyfile. Watchtower watches image digests, not files, so this is what lets a
Caddyfile change roll out on its own:

> edit `deploy/image/Caddyfile` → merge → `preview-caddy-image.yml` publishes
> `compose-preview-caddy:latest` → Watchtower pulls it → caddy recreated with the
> new config

Certs survive a recreate (they live in the `caddy_data` volume, so no
re-provision / rate-limit). `{$DOMAIN}` is still read from `.env` at runtime.
Pin a specific config with `CADDY_IMAGE_TAG=sha-<commit>` in `.env`.

> **First publish is private — make it public once.** GHCR packages default to
> private, so after `preview-caddy-image.yml`'s first run, set the new
> `compose-preview-caddy` package **public** (Packages → settings), exactly like
> `compose-preview-host` above. Otherwise a fresh host's unauthenticated
> `docker compose pull` fails on the caddy image *before Caddy can start* — no TLS,
> no proxy. (Alternatively, give the box registry creds — see *Private GHCR
> package* below; it now covers the caddy image too, not just the server.)

> **Image:** this uses the maintained
> [`nicholas-fedor/watchtower`](https://github.com/nicholas-fedor/watchtower) fork,
> pinned by tag+digest. The original `containrrr/watchtower` is effectively
> unmaintained and its baked Docker SDK negotiates API 1.25, which modern engines
> reject (`client version 1.25 is too old. Minimum supported API version is 1.40`) —
> so it silently never updates. Bump the tag **and** digest together to adopt a newer
> release.

Requirements / options:
- **Leave `IMAGE_TAG` unset (it defaults to the `latest` tag)** — both pollers only
  track a moving tag. A pinned `IMAGE_TAG=0.16.32` won't auto-update (by design).
  The value is a bare tag like `latest`, not `:latest` — the compose image string
  already supplies the colon (`…host:${IMAGE_TAG:-latest}`).
- **Zero-downtime updates:** the old `preview` keeps serving until the new replica
  is healthy, so there's no 502 window (contrast the old Watchtower recreate, which
  restarted `preview` in place for ~1 min). The swap briefly runs **two** `preview`
  replicas; on a memory-tight shared host cap the transient overlap with
  `PREVIEW_MEM_LIMIT` (which also lowers the derived live-seat budget per replica).
- **Private GHCR package:** mount registry creds so the in-container pull can
  authenticate — add `- ~/.docker/config.json:/root/.docker/config.json:ro` to the
  `rollout` service **and** the `hook` service (both run `rollout.sh` → `docker
  compose pull preview`) and `- ~/.docker/config.json:/config.json:ro` to
  `watchtower` (for `caddy`), after `docker login ghcr.io`. Public packages need
  nothing.
- **Pause auto-rollout:** comment out the `rollout` service and update `preview` by
  hand with `sudo docker rollout preview` (still zero-downtime) or the blunt
  `docker compose pull preview && docker compose up -d preview` (recreates in place).
- **Don't want any of it:** comment out both `rollout` and `watchtower` and update
  by hand with `docker compose pull && docker compose up -d`.

### Access log

Caddy writes one JSON line per request to stdout, which lands in the `caddy` container's json-file
log (`docker compose logs caddy`). Retention is by size only, from the compose file's `x-logging`
anchor: 50 MB × 5 files per container, roughly a day of history on a busy box, then the oldest file
is dropped. There is no time-based expiry beyond that.

Each line records the method, host, URI, status, sizes, timing, the response headers, and the
request headers — which include the client IP, `User-Agent` and `Referer`. The `Caddyfile`'s
`format filter` removes credentials before a line is written: `X-Compose-Preview-Token`,
`X-Compose-Preview-Admin-Token` and `X-Compose-Preview-Agent-Access` are dropped, the `token`,
`code` and `state` query parameters read `REDACTED` in the URI, in `Referer` and in a redirect's `Location`, and Caddy itself
already masks `Cookie`, `Set-Cookie` and `Authorization`. Change `max-size` / `max-file` in
`docker-compose.yml` to keep more or less.

### Even simpler (no Caddy/TLS — quick test)

```bash
docker run -d --restart always -p 8080:8080 \
  -e SERVE_TOKEN="$(openssl rand -hex 24)" \
  ghcr.io/yschimke/compose-preview-host:latest
```

(Token rides in the clear over HTTP — throwaway only.)

Leave `SERVE_TRUST_FORWARDED_FOR` unset (or `0`) on a box with nothing in front of it. With it set,
the server takes the client address, the public host and the scheme from `X-Forwarded-For`,
`X-Forwarded-Host` and `X-Forwarded-Proto`; without a proxy those are whatever the caller sends.
Unset, it uses the socket peer, the request's `Host` and the connection scheme.

## Files

| File | Purpose |
|------|---------|
| `Dockerfile` | Downloads the released server distribution and carries the live-render daemons. |
| `entrypoint.sh` | Applies `/config/settings.json`, then maps the `SERVE_*` environment onto serve flags; generous `--timeout`. |
| `settings.schema.json` + `SETTINGS.md` | The deployment `settings.json` schema the entrypoint maps from, and its reference — both generated from `ServeSettings.kt` (`UPDATE_SERVE_SETTINGS_REFERENCE=true`, or `scripts/regenerate-goldens.sh`). `test-settings-file.sh` exercises the merge. |
| `env-to-settings.sh` + `test-env-to-settings.sh` | Draft a deployment's `settings.json` from a box's `.env`, never reading a secret (see *Deployment settings*). |
| `docker-compose.yml` + `Caddyfile` | Pull the image + Caddy auto-HTTPS + zero-downtime (`rollout`) / Watchtower auto-updates + the `hook` instant-roll webhook. |
| `docker-compose.deploy-config.yml` + `test-deploy-config-mount.sh` | Opt-in overlay serving a deployment's `catalogs.json` / `producers.json` read-only from version control instead of the volume (see *Config from version control*), and its offline self-test (run by `ci.yml`). |
| `rollout.sh` | Poll loop / one-shot that pulls `preview` and rolls it via docker-rollout. |
| `deploy-hook.sh` | Token-gated webhook (the `hook` service): `POST /__hooks/rollout` runs `rollout.sh` on demand — instant roll on publish — and `POST /__hooks/restart` runs `rollout.sh --force`, so published config applies without SSH. |
| `docker-rollout` | Vendored [docker-rollout](https://github.com/wowu/docker-rollout) CLI plugin (adds `docker rollout`). |
| `prewarm-fonts.sh` + `test-prewarm-fonts.sh` | Bake the downloadable-font cache into the image at build time (see *Fonts* below), and its offline self-test (run by `ci.yml`). |
| `setup.sh` | Install Docker + the docker-rollout plugin, write `.env`, pull + start. |
| `env-migrations.sh` + `test-env-migrations.sh` | One-off `.env` rewrites `setup.sh` applies to an already-deployed box (currently: drop the legacy three-app `SERVE_CATALOGS` pin so the baked catalog default applies), and their tests. |

## Fonts

The Android renderer resolves `Font(DeviceFontFamilyName("roboto-flex"))` — the shape Wear
Material3's type scale uses — by downloading the matching Google Fonts TTF and seeding it into
Robolectric's system font map (`PixelSystemFontAliases`); Robolectric's own `/system/fonts` only
carries a small AOSP subset. A slug it can't resolve falls back to plain Roboto **silently**.

That is why the image bakes the faces rather than leaving them to a runtime fetch: it removes the
first-render download, works with no egress to `fonts.googleapis.com`, and pins the live daemon to
the same bytes CI rendered the catalog PNGs with — the live lane and the baked PNG of one preview
should never show two different typefaces.

- The render-runtime base image (built by compose-preview-daemon, which now owns the family list
  and `prewarm-fonts.sh`) runs `prewarm-fonts.sh` into `/opt/font-cache/fonts`, mirroring
  `GoogleFontInterceptor`'s cache filenames and CSS2 query exactly. A family that won't resolve
  **fails the build** — a silently font-less image would just reintroduce the drift.
- `entrypoint.sh` installs the baked faces into `~/.cache/composeai/fonts` on every boot. It has to
  be a copy, not a `COPY` to that path: the cache is a named volume, and a volume only inherits
  image content when first created, so a long-lived box would otherwise never see them. The baked
  bytes win on a mismatch — the volume's copy has no authority (the PNGs are rendered in CI from
  *its* cache, not this host), so an entry left by an earlier runtime fetch is unknown-provenance
  and an upgrade must be able to correct it. Replacement is temp + `mv`, before serve starts.
  Faces the image doesn't ship are left alone.
- **Licensing.** Baking redistributes font binaries, which the runtime fetch did not. All baked
  families except one are in the [google/fonts](https://github.com/google/fonts) corpus under
  OFL-1.1 or Apache-2.0. **`Google Sans Flex` is the exception** — the CSS2 endpoint serves it, but
  it is in no license directory of that repo, so its terms can't be read off the corpus; it is baked
  because the project owner confirmed redistribution is cleared for this deployment. **A fork does
  not inherit that clearance** — re-check it, or drop the family from `FONT_PREWARM_FAMILIES`.
  Dropping it only forgoes the baked copy; the renderer still fetches it at runtime, as every family
  did before the faces were baked. `FONT_PREWARM_FAMILIES` is now a build argument of the base
  image in compose-preview-daemon; a fork changes the set there, or builds its own base and points
  this image at it with `--build-arg RENDER_RUNTIME_IMAGE=…`.

## Notes / caveats

- The default runtime is module-less: it serves fetched catalogs and launches
  their trusted live bundles without running Gradle.
- Live bundles resolve coordinate dependencies from the configured remote repositories.
  Robolectric's large Android runtime is pre-fetched into the image cache; `SERVE_TIMEOUT`
  (default 1800s) guards slow first renders.
- `SERVE_CATALOG_MAX_IMAGES` forwards to `serve --catalog-max-images`; leave it empty for the CLI
  default, or raise it when the configured catalogs legitimately contain more images.

## Optional interaction analytics

The server can add an [Umami](https://umami.is) script to the pages it serves. Run Umami yourself;
the baked Caddyfile already exposes its two collection paths (`/__analytics/script.js` and
`/__analytics/api/send`) for a container named `umami` on the same Compose network, so add it in a
Compose override and keep its dashboard off the public edge. Set `SERVE_UMAMI_ENABLED=1`,
`SERVE_UMAMI_URL` and `SERVE_UMAMI_WEBSITE_ID` (or `analytics.umami` in `settings.json`) to enable
the browser integration. The switch defaults to `0`; configured URL/ID values alone never enable
analytics. The normal stack does not install Umami.

## An overlay outside this directory must be mounted into `rollout` and `hook`

`rollout` and `hook` run `docker compose` from inside their own containers, which mount only this
directory, at `/workspace`. A `COMPOSE_FILE` entry given by an absolute host path elsewhere —
`/srv/other-app/caddy.yaml`, say — loads on the host and fails in both of them, and with it every
rollout. Mount that directory into both services at the same path, in the host's
`docker-compose.override.yml`, then recreate only those two. An explicit `COMPOSE_FILE` turns
off Compose's automatic override discovery, so the override must itself be one of its entries:

```sh
COMPOSE_FILE=docker-compose.yml:docker-compose.override.yml:/srv/other-app/caddy.yaml
```

```yaml
services:
  rollout:
    volumes:
      - /srv/other-app:/srv/other-app:ro
  hook:
    volumes:
      - /srv/other-app:/srv/other-app:ro
```

```sh
docker compose up -d --no-deps rollout hook
docker compose exec -T rollout docker compose config --quiet   # must print nothing
```

Left unmounted, the hook answers `POST /__hooks/rollout` with a 500 naming the missing file, so a
release notification fails at once instead of the poller skipping every cycle in silence.
