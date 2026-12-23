# Compose Preview Server

**Live instance:** <https://preview.coo.ee/> · **All Compose Preview tools:**
<https://preview.coo.ee/start/> · **UI Builder:** <https://ui.coo.ee/start>

The server behind `compose-preview serve`: catalog hosting, live render sessions, the playground,
and the browser viewer surfaces. Its history was extracted from
[`yschimke/compose-ai-tools`](https://github.com/yschimke/compose-ai-tools); the CLI remains there and
forwards to this repository's distribution.

## Install

```sh
curl -fsSL https://raw.githubusercontent.com/yschimke/compose-preview-server/main/scripts/install.sh | bash
```

Installs the newest `compose-preview-server` release under
`${XDG_DATA_HOME:-~/.local/share}/compose-preview-server/<version>/` and symlinks
`~/.local/bin/compose-preview-server` (pass a version argument to pin one, e.g. `bash -s -- 3.211.0`).
Once on `PATH`, both `compose-preview-server serve` and forwarded `compose-preview serve` /
`browse` / `ui-builder` / `design` / `a2ui` commands use it.

## What this repository ships

**Archives on each GitHub release, and nothing on Maven Central.**

| Asset | What it is |
| --- | --- |
| `compose-preview-server-<v>.tar.gz` | the server: catalog hosting, the HTTP routes, the playground, the viewer surfaces. What `compose-preview serve`, `browse` and `ui-builder` launch |
| `compose-preview-viewer.html` | the portable MCP App viewer; [yschimke/compose-preview-mcp](https://github.com/yschimke/compose-preview-mcp) re-publishes it with the local MCP server |
| `compose-preview-mcp-<v>.tar.gz` | a bridge, not this repository's build: compose-preview-mcp's newest distribution re-attached under this release's name, for CLIs older than compose-ai-tools#5929 that still fetch it from here |

The Compose/Wasm frontend is not an asset of these releases. It is built and released by
[`yschimke/compose-ui-builder`](https://github.com/yschimke/compose-ui-builder) as
`compose-preview-ui-builder-web-<v>.zip` on that repository's own releases, and this build resolves
it from there — the server archive carries an unpacked copy either way, and the standalone zip is
for serving the editor yourself or pointing an existing `serve` at with `--ui-builder-dir`.

Nothing here is a Maven coordinate. Six modules used to publish — `compose-preview-serve`,
`compose-preview-mcp`, and four more that existed on Central only because the first one's POM named
them — and the arrangement cost more than it bought. A project dependency reaches a published POM as
a coordinate, so adding one to `:server` meant publishing the dependency too; getting that wrong
shipped `compose-preview-server:ui-builder-export-jvm:unspecified` in 3.1.0 and an unresolvable
`compose-preview-serve` from 3.3.0 through 3.8.0. Six releases nobody could resolve, for transitives
nobody wanted.

The one library consumer was compose-ai-tools' `:cli`, which compiled two wire-drift tests against
`compose-preview-serve`. Those tests launch the distribution now
([compose-ai-tools#5436](https://github.com/yschimke/compose-ai-tools/pull/5436)) — the artifact
`serve` runs anyway, so they check the wire that actually ships. Released coordinates up to and
including 3.24.0 stay resolvable on Central; there simply will not be new ones.

`render-host` exists because rendering a packed bundle and reading a preview timeline out of git
open no sockets, and a caller doing only that should not link `ktor-server-*`, `jmdns` and
`kotlin-reflect` to do it. It is **published from
[compose-ai-tools](https://github.com/yschimke/compose-ai-tools)**, not from here: that is where
everything it depends on lives, and offline behaviour belongs in that layer
([#180](https://github.com/yschimke/compose-preview-server/issues/180)). It used to be this
repository's `:render-host` module, publishing as `compose-preview-render-host`; that coordinate
stays resolvable at its final 2.x for anyone pinned to it, and the new one is on compose-ai-tools'
version line. The measured before/after and the transitives it deliberately cannot drop are recorded
in its build file there, and `checkRenderHostIsServerFree` moved with it.

The UI builder is a second repository —
[`yschimke/compose-ui-builder`](https://github.com/yschimke/compose-ui-builder) — and `:server`
consumes it as releases. Its `:ui-builder-runtime` owns authoritative persistent design state, exact
catalog validation and revision-pinned export orchestration there; `:server` supplies
HTTP/authentication and adapts its narrow render request onto the render host. The runtime therefore
has no Ktor, daemon/render-host, MCP or Compose UI dependency, while the offline render host has no
UI-builder protocol or service edge. Three jars and a BOM come from Maven Central at
`composeai-ui-builder` in `gradle/libs.versions.toml`, and the editor archive from that repository's
GitHub release; `-PcomposeUiBuilderDir` swaps all four for a checkout when working on both at once.

The build is intentionally repository-independent. Compose Preview implementation artifacts resolve
from Maven Central at the version in `gradle/libs.versions.toml`; wire contracts resolve separately
from [`compose-preview-contracts`](https://github.com/yschimke/compose-preview-contracts). There is
no `mavenLocal()` repository and no shared version catalog outside this repository. A composite
build is opt-in only — `-PlocalBuilds=tools,daemon,contracts` for the upstreams,
`-PcomposeUiBuilderDir` for the UI builder — and for unreleased contract or generator changes an
explicit
[local dependency manifest](docs/development/LOCAL_DEPENDENCIES.md) selects artifacts compiled from
local checkouts. Leaving those options unset retains the released dependency graph.

## Java

**Run the distribution on Java 17 or newer. The UI builder's PNG/SVG export needs Java 21.**

The two numbers are one difference, and it is worth stating plainly rather than leaving to be
inferred from build files. The server itself, `mcp serve`, and every artifact this repository
publishes target Java 17, because `compose-ai-tools`' CLI compiles against them on a 17 toolchain
and its `serve` / `mcp serve` commands launch this distribution's start script as a separate
process, resolving `java` from `JAVA_HOME`/`PATH`. Only the UI builder's renderer is above that
floor: the design it rasterizes is drawn by a Compose preview compiled for Java 21, packaged into
the render bundle, and unpacked into a daemon that runs on the server's own JVM.

On an older JVM the server still starts and everything else works; the UI builder loses PNG and SVG
export and says so at startup, naming the version it found and the one it needs. Point `JAVA_HOME`
at a Java 21 JDK to get it back, or pass `--ui-builder-state-dir none` to run without the UI builder
at all. The published container image
([`deploy/image/Dockerfile`](deploy/image/Dockerfile)) is built on Temurin 21 and clears both.

Both floors are declared once, as `java-server` and `java-ui-builder` in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml), which is also where the reasoning lives.
`:server:checkServerJvmFloor` fails the build if anything above `java-server` reaches the
distribution's classpath, and the render bundle carries `java-ui-builder` as data so the startup
message cannot drift from the bytes it describes.

Renovate retains each Java 17/21 lane and the Temurin 21 image on its selected
major while allowing maintenance updates. The rationale, evidence from the
Java 25 proposal, and requirements for adopting a newer runtime are documented
in [Java version policy](docs/development/JAVA_VERSION_POLICY.md).

## Build

`./gradlew check` needs one JDK: 17. The UI builder's frontend lane compiles at 21 in its own
repository, and the only lane here that still wants both JDKs is `visual-harness`, which builds that
repository's Wasm distributions from a checkout. Gradle finds a 21 installed anywhere it already
scans (`/usr/lib/jvm`, SDKMAN, asdf, jabba); if it cannot, the failure is
`No matching toolchains found for requested specification: {languageVersion=21}` and the fix is to
install one, not to lower the target.

```shell
./gradlew check ktfmtCheckAll
npm --prefix serve-web ci
npm --prefix serve-web run verify
```

The independently installable visual harness lives in `preview-harness/`. The experimental
Compose/Wasm frontend lives in `wasm-ui/`. The UI builder itself — editor, renderer, artwork and the
Jetcaster fixtures — lives in
[`yschimke/compose-ui-builder`](https://github.com/yschimke/compose-ui-builder); this build resolves
its editor archive, runtime and export from that repository's releases, and the harness builds the
renderer and fixture distributions from a checkout of it. The server distribution packages the
editor at `/ui-builder/`; the existing catalog-scoped `/wasm/<system>/` preview application remains
a distinct feature and route. The editor route opens an interactive Wasm editor around the frozen
Jetcaster design; clean benchmark modes remain available to the independent visual harness. The
editor mounts an exact retained renderer runtime under `/ui-builder/runtime/<runtimeId>/` in a
sandboxed iframe and receives measured node/slot geometry without placing editor overlays in the
Compose tree. Catalog runtimes retain a small commit-pinned source descriptor after their catalog
generation is swept, so an older design revision can recover its exact runtime after a restart. The
compressed archive shares the bounded catalog blob pool; expanded historical trees are
process-local leases with an inactivity timeout and a hard count ceiling rather than an unbounded
second artifact store.

The Remote Compose authoring extension is behind the default-off compile-time option
`-PuiBuilderRemoteCompose=true`. It spans two repositories — the MCP adapter's half is generated
here, and the server's half is baked into the UI-builder export at *its* build time, so enabling the
server half means building against a UI-builder checkout with the option
(`-PcomposeUiBuilderDir=…`). See
[feature scope and verification](docs/development/UI_BUILDER_FEATURE_FLAGS.md).

After a restart, configured catalogs keep their home-page cards while they load. With
`--catalog-cache-dir` on a persistent volume, each card can show its last successful hero thumbnail
with a small “Loading catalog…” label. The thumbnail is scoped to the catalog's configured repository
and branch. Opening a pending catalog promotes it ahead of the remaining startup fetches; the fetch
already running finishes first. The loading page retries automatically until the catalog is available.

## Agent plugins

Experimental public Remote Compose component previews can be hosted from operator-installed immutable
bundles, with anonymous HTML/unfurls, descriptor discovery and an optional Livery viewer. Livery's
`livery-server` library owns these routes; this host supplies configuration and policy. This consumer
uses the published Livery 0.8.0 library from Maven Central. See
[component publication hosting](docs/development/COMPONENT_PUBLICATIONS.md) for installation,
configuration, cache/withdrawal behavior and the separate private-editor boundary.

Start at <https://preview.coo.ee/start/> (or <https://ui.coo.ee/start> to design a
new screen). A coding agent installs one plugin, `compose-preview` from
[yschimke/compose-agent-plugins](https://github.com/yschimke/compose-agent-plugins); it carries the
`compose-preview` and `compose-ui-builder` skills, the local MCP server and this server's hosted
catalog endpoint. In Claude Code:

```text
/plugin marketplace add yschimke/compose-agent-plugins
/plugin install compose-preview@compose-agent-plugins
```

A host with no shell or Java (Claude chat, Cowork, ChatGPT) uses the `compose-catalogs` plugin or
the hosted MCP URL `https://preview.coo.ee/mcp` instead, never both. Other hosts are in the
[host setup notes](https://github.com/yschimke/compose-agent-plugins/blob/main/docs/host-setup.md);
moving from the old marketplace is
[migration from `compose-ag-plugin`](https://github.com/yschimke/compose-agent-plugins#moving-from-compose-ag-plugin).

## Remote catalog MCP

The server can expose every hosted catalog through one aggregate Streamable HTTP MCP endpoint at
`/mcp`. Enable it with `--agent-grants --catalog-mcp`; published resources require a
short-lived `preview` grant, while made-to-order renders and structured data products require a
`live` grant. The endpoint is separate from the stateful UI-builder authoring MCP surface, but both
use the same authenticated user approval and revocation flow. See
[the catalog MCP design and setup guide](docs/design/CATALOG_MCP.md).

## Local daemon MCP

The local stdio MCP server agents and editor plugins use, `compose-preview-mcp`, moved to
[yschimke/compose-preview-mcp](https://github.com/yschimke/compose-preview-mcp) with its history
and releases there on its own version line. `compose-preview mcp serve` fetches it from that
repository's releases. Its tools, the `design_open` editor app and the `.rc` viewer are documented
there (`docs/LOCAL_MCP.md`). This repository keeps the MCP App pages the hosted `/mcp` serves
(`mcp-app/compose-preview-viewer.html`, `mcp-app/preview-library.html`); compose-preview-mcp copies
them from each release by tag.

## On a phone

The pages work on phones, and the site installs as an app with a share target: a screenshot shared
to it opens the bug report with the image attached. `serve --lan` prints a QR code for opening a
laptop's server on a phone. A plain-http LAN address is not a secure context, so installing the app,
Web Share and the clipboard need HTTPS or `adb reverse`. See
[Compose Preview on a phone](docs/serve/MOBILE.md).

## Spatial and WebXR previews

A portable bundle can publish an XR preview as a version-one `SpatialScene` document and its panel
textures:

```text
previews/<preview-id>.spatial/scene.json
previews/<preview-id>.spatial/<panel>.png
```

The viewer opens these scenes in an orbitable Three.js/WebGL stage and offers **Enter VR** when the
browser exposes an `immersive-vr` WebXR session. WebXR requires a secure context, so a headset must
reach the server over HTTPS (localhost remains suitable for desktop WebGL development). Uploaded
bundles may carry JSON scene documents and PNG/JPEG/WebP textures only; all assets are served from
the scene's same-origin `/spatial/` route.

Build and run the standalone distribution with:

```shell
./gradlew :server:distTar
tar -xzf server/build/distributions/compose-preview-server-*.tar.gz
./compose-preview-server-*/bin/compose-preview-server help
```

The binary has five commands, and `help` lists them:

| Command | What it does |
| --- | --- |
| `serve` | Host previews — fetched bundles, published catalogs, or a local module's `@Preview` functions with `--module` / `--discover`. |
| `ui` | Build this project's previews and open the Compose UI builder against them. |
| `playground` | `serve` with the snippet compile lane admitted. |
| `design` | Render, export or read a UI-builder design from a server that is already up. The one command that does not serve. |
| `help [command]` | The command list, or one command's options. |

Flags may still be passed with no command in front of them: `compose-preview-server --module app`
is exactly `compose-preview-server serve --module app`, and stays supported.

A local module's page (`serve --module` / `--discover`, and `compose-preview browse`) has a
**rebuild** button: after an edit it asks the build host for `:<module>:composePreviewCompile` and
shows the result without restarting the server. When only the classes changed, the running daemon
swaps them in and its cached renders are dropped; when the daemon's classpath or the preview set
changed, the session restarts on the new build. A failed build leaves the last good renders on
screen. The same `POST /{session}/rebuild` serves Bazel workspaces, whose build host answers the
compile with a rebuild of the module's targets.

`browse` also rebuilds on save (`--no-watch` turns it off; `serve` opts in with `--watch`). It
watches a Gradle module's project directory, skipping `build/` and tool state, or a Bazel module's
source directories, and rebuilds once a burst of saves has gone quiet. Open pages follow
`GET /{session}/reload`, a long poll: new renders replace the images in place, a restart reloads the
page, and a failed build shows `stale:` with the reason while the last good renders stay. A Gradle
edit outside the module (a sibling module, a shared build script) is not watched; press rebuild.

`ui` needs a build host — the `compose-preview` binary — because discovering and building a local
Gradle project is work this server asks for over a pipe rather than doing itself. The builder's
palette is a packaged design-system catalog; what `ui` adds is the project, by pointing
`--ui-builder-components` at the module's discovered `components.json` so the Compose export
generates call sites for your composables. From a checkout with the CLI installed:

```shell
compose-preview-server ui --module app
```

`design` is the client half of that lane, and the one command here that starts no server: it talks
to one that is already up — a local `serve`, or a deployment — and writes a design's pixels or its
generated source to a file, which is what a session otherwise re-invents as a `curl` into `/mcp`, a
`jq` to unwrap the envelope and a `base64 -d`
([#529](https://github.com/yschimke/compose-preview-server/issues/529)):

```shell
export COMPOSE_PREVIEW_TOKEN=...          # or let the command ask a human to approve a grant
compose-preview-server design list --server https://preview.example.com
compose-preview-server design status --workspace . --summary
compose-preview-server design render spotify-wear-widget -o cover.png
compose-preview-server design export spotify-wear-widget -o Widget.kt
compose-preview-server design get spotify-wear-widget > design.json
```

The credential is read from `$COMPOSE_PREVIEW_TOKEN` (or the older
`$COMPOSE_PREVIEW_UI_BUILDER_TOKEN` that `scripts/ui-builder/design-sync.mjs` reads), never from a
flag. With neither set — or after a restart has dropped the grant — the command runs the server's
own device-code flow: it prints an approval link and a code, waits for a human, and carries on.
A refused export prints the generator's own diagnostics to stderr and exits non-zero, writing
nothing, so it composes in CI.

`design status` is the bounded SessionStart probe: it reads the checkout's
`ui-builder/designs/index.json`, totals unacknowledged comments on server-home designs, and compares
each tracked temporary copy with the server's current document. It never starts an authorization
flow, never follows a tracked server URL to another origin, and `--summary` prints one redacted line
(or nothing when there is nothing to act on). `--json` emits the versioned status envelope.

`--local` is the half of that command which needs no server at all: it runs the same generator,
compiler and render daemon a server would, **here**, against a catalog bundle on disk — and says
why a frame is missing rather than only that it is, which the wire reply cannot
([#551](https://github.com/yschimke/compose-preview-server/issues/551)). That is what makes a
broken host debuggable: `design get` captures its document (a read, not the render lane under
suspicion) and the file replays anywhere.

```shell
compose-preview-server design get spotify-wear-widget --server https://preview.example.com > doc.json
compose-preview-server design render --document doc.json --local \
  --catalog wear-m3.bundle --assets ./assets -o replay.png
compose-preview-server design export --document doc.json --local   # the generated Kotlin, no server
```

A local render prints the classpath it resolved, the daemon opener it built and the compiler's own
diagnostics; `--components <catalog>=<components.json>` names the record a record-driven catalog's
call sites are proven against, exactly as `serve --ui-builder-components` does.

Browser clients can read a catalog's published starting documents with
`GET /api/ui-builder/v1/catalogs/{system}/templates`. It requires UI-builder read access and
respects the host's catalog restrictions. The shared `CatalogTemplateDocumentsV1` response includes
a schema version, the complete `catalogPin` (system, revision, capability digest and runtime), and a
`templates` map keyed by template id. Chooser order comes from the catalog's ordered metadata, rather
than the document map. A catalog refresh that has not yet aligned the documents with the served
capability returns 409; clients should retry and retain their last matching set. Responses use
`Cache-Control: no-store`; an offline editor explicitly stores validated documents under the complete
catalog pin in its browser store.

A signed-in person can browse every design the service permits them to read at
`/ui-builder/designs`. The page separates owned designs from designs shared by somebody else,
shows the exact service reason when one cannot open, and lets an owner manage sharing inline. It is
actor-scoped and has no connection to the all-designs operator surface at `/admin/ui-builder`.

`/ui-builder/projects` groups multiple design files, shared JSON resources and collaborators into
an app workspace. Projects can load commit-pinned `.uid` files from GitHub and propose reviewed
edits as a pull request while displaying each design's canonical home; see
[`UI_BUILDER_HOSTED_PROJECTS.md`](docs/design/UI_BUILDER_HOSTED_PROJECTS.md).

A served catalog's own composables can also be offered *inside* the builder's catalogs as a
component pack (`--ui-builder-packs confetti-mobile=mobile,confetti-wear=wear`), switched on by an
author from the editor's settings; see
[`docs/design/UI_BUILDER_COMPONENT_PACKS.md`](https://github.com/yschimke/compose-ui-builder/blob/main/docs/design/UI_BUILDER_COMPONENT_PACKS.md).

Releases attach that distribution to the GitHub release, then publish the reusable
`ghcr.io/yschimke/compose-preview-host` image. Start your own instance with
[`deploy/example`](deploy/example/), an independent Compose example with persistent state and
optional HTTPS, and grow into the full-featured stack in [`deploy/image`](deploy/image/README.md)
when you need rollouts, auto-updates or a large host. [Deploying your own](docs/deployment/OWNERSHIP.md)
covers what this repository ships and what belongs in your own deployment configuration.

## Previews in a terminal

Swap a render URL's `.png` for `.ansi` and `curl` draws it in the terminal, with nothing to install:

```shell
curl https://preview.coo.ee/remote-m3/render/button-filled__ideal__default__compact.ansi
```

It is the same render, so overrides and `rcPlayer=` work as they do on `.png`. Two more routes draw a
Remote Compose document that isn't in a catalog. They need `--accept-docs` and, because they run a
player on the server, a credential (the host token, or an agent grant with `live` scope):

```shell
# Your own document. It is drawn and not stored.
curl -H "X-Compose-Preview-Token: $COMPOSE_PREVIEW_TOKEN" \
  --data-binary @card.rc https://preview.coo.ee/docs/render.ansi

# One already shared at /d/<id>.
curl -H "X-Compose-Preview-Token: $COMPOSE_PREVIEW_TOKEN" https://preview.coo.ee/d/<id>/render.ansi
```

| Parameter | What it does |
| --- | --- |
| `cols=` | Width in characters, 1 to 400. The default is 80, or less for a small image; `cols=$(tput cols)` fills the window. |
| `rows=` | The window's height in lines, 2 to 1000: the picture shrinks to fit. `rows=$(tput lines)`. |
| `animate=` | Play it for this many seconds, 1 to 300 (blank is 30). See below. |
| `maxFps=` | With `animate=`: at most this many frames a second, up to 30. The default is 10; the player may be slower. |
| `colors=256` | For a terminal without 24-bit colour. |
| `bg=off` | Catalog renders only: leave the terminal's background showing instead of the catalog's. |

`animate=` keeps the connection open and redraws in place. Pass `-N` so `curl` prints each frame as
it arrives:

```shell
curl -N -H "X-Compose-Preview-Token: $COMPOSE_PREVIEW_TOKEN" --data-binary @card.rc \
  "https://preview.coo.ee/docs/render.ansi?animate=10&cols=$(tput cols)&rows=$(tput lines)"
```

The first frame is drawn whole. After that only the cells that changed are sent, and nothing but a
four-byte check every few seconds while the picture is still. The cursor is never hidden and
every frame resets its colours, so Ctrl-C needs no clean-up. The picture has to fit in the window to be redrawn, so without `rows=` it is
kept to 24 lines.

It plays on the live lane the viewer uses, so it needs the same access and takes a live seat. A
Remote Compose document also needs a player daemon on the host (`--allow-render-trusted`), or it is
refused with a 501. A preview with nothing to play is drawn once.

## Releasing

One lane in [`release.yml`](.github/workflows/release.yml): build
`compose-preview-server-<v>.tar.gz` and attach it, with `compose-preview-viewer.html`, to the GitHub
release, then build the `compose-preview-host` image.

The GitHub release stays a **draft** until that lane has succeeded, so a failed build never leaves a
tag whose assets do not exist.

There used to be a second, skippable Maven lane, with a `release:no-maven` label and a
`publish_maven` workflow input to turn it off. Both are gone with the publication — every release is
now what that label used to ask for.



## Repository boundary

`checkServeModuleBoundary` walks the resolved runtime classpath, transitives included. It rejects
project dependencies, renderer/daemon implementations, the Gradle plugin, and any unregistered
`ee.schimke.composeai` coordinate. Update its positive allowlist only when a reviewed dependency
floor change is intentional.

The source package remains `ee.schimke.composeai.cli.serve` for binary/source continuity. A package
rename is independent of repository ownership and is not part of the extraction.
