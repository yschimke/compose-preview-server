# render-run: preview.coo.ee's code-running lanes in a guest with no network card

Status: **proposed** (2026-11-30). Step 3 of the preview.coo.ee security handover. Nothing here is
built yet; Steps 1 and 2 (trust, the `watchface-push` network, sign-in for uploads, fail-closed
compile lanes, child environments, verified Maven coordinates, bounded archive reads) are the
interim containment it replaces.

## Decision

Every lane that runs code someone else supplied moves out of the secret-holding server containers
and into **`render-run`**, a process in a KVM guest on the same box, shaped exactly like
[`sim-run`](https://github.com/yschimke/android-simulator/blob/main/docs/design/SIMULATOR_BUILD_PUBLISHING.md#where-it-runs-one-box-a-guest-vm-on-it):

- the guest has **no network card** (`-nic none`) and **holds no secret**;
- its only link is **one vsock port**, reached from a host socket only the server containers can
  open;
- **every JVM it starts runs in bubblewrap**, which works there because the guest's kernel is ours
  and Docker's seccomp is not in the way;
- **bytes cross by SHA-256**: the server resolves and verifies, the guest stores what it is sent
  under the hash it was sent as and refuses anything else.

The server keeps its secrets, its HTTP surface, sign-in and every decision about trust; it stops
executing anything it did not compile itself.

We do **not** loosen Docker's seccomp or AppArmor profile so bubblewrap can run inside a container:
that would make the containment depend on a profile edit nobody re-reads, and it would still leave
a jail escape one step from the server's secrets in the same kernel.

## What runs there today, and what it holds

The 2026-11-30 survey, re-verified where marked:

| Lane | Code it runs | Runs in | Today |
| --- | --- | --- | --- |
| Catalog live bundles | A trusted branch's bundle (`classes/`, `libs/`, Maven deps) | `preview` | Unjailed daemon per catalog (`ServeBundleDaemon` → `SubprocessDaemonClientFactory`, no `jailCommand`). Env cleared by daemon-client's allowlist (verified, 3.29.1). |
| Compile engine / playground | Kotlin from a signed-in collaborator, or generated from a UI-builder design | `preview`, `ui-builder` | Off on public hosts since compose-preview-server#2161: bubblewrap cannot launch in these containers. |
| RC players | An `.rc` document: uploaded, or published in a catalog | `preview` | `RcJvmWorkerPool`, `RcJvmServerRenderer`; env allowlisted since compose-ai-tools#6787; uploads need sign-in since compose-preview-server#2160. |
| DWF runtime | Google's `DeclarativeWatchFaceRuntime.apk`, plus user and catalog WFF | `preview` | Long-running Robolectric JVM, dex2jar and `aapt2` on user zips (`DwfApkDaemonBridge`); env allowlisted since #6787. |
| Source builds | Gradle on a third-party checkout | — | Off (`SERVE_REVISIONS_ALLOW`, `SERVE_CATALOG_SOURCE_REPO` unset). Stays off; out of scope here. |

The containers those lanes run in hold the admin token, the GitHub OAuth client and cookie secrets,
the OpenRouter, Kobento and VAPID keys and a GitHub token. They run as root, share
`preview_config:/config` read-write, and are on the network that reaches `watchface-push`. One
escaped catalog daemon is all of that. Steps 1 and 2 narrowed the doors; they did not move the
code.

## The one primitive: a jailed exec over vsock

Every lane above already reduces to the same act: **start a JVM with an argv and a classpath, then
talk to it over stdin/stdout.**

- Catalog daemons: `DaemonLaunchDescriptor` → `SubprocessDaemonClientFactory`, JSON-RPC on stdio.
  The descriptor already takes a `jailCommand` prefix.
- RC players: `RcJvmWorkerPool`'s length-prefixed frames on stdio; `RcJvmServerRenderer` is
  one-shot argv in, PNG file out.
- DWF: `LaunchMain` with `-D` properties, JSON commands on stdio; dex2jar and `aapt2` are one-shot
  argv in, files out.
- Compile engine: `PlaygroundJailedCompiler` already runs the compile as a child when a sandbox is
  active, and the snippet daemon is a `DaemonLaunchDescriptor`.

So `render-run` offers one operation, **`exec`**, and the server reaches it through a small host-side
shim that **is** the `jailCommand`:

```
server JVM ──spawns──▶ render-exec --lane catalog:m3 -- java -cp … Main   (host, in the container)
                          │  stdin/stdout/stderr ⇄ one runner session
                          │  /run/render/run.sock (group render-web)
                        socat (render-vsock.service)
                          │  vsock CID 43 : 7000
════════════════════════════╪═════════════════════════════════════ KVM
                        socat (guest)
                          │  /run/render-run/run.sock
                        render-run ── bwrap ── java -cp /cas/… Main         (guest, no NIC)
```

From the server's side nothing about the lanes changes except the argv prefix: the daemon client
still owns a process whose stdio speaks the lane's protocol. `render-exec` is a tiny static program
(or a `java -cp render-exec.jar`) that:

1. rewrites every host path in the argv that names an input (classpath entries, `-D…=<file>`,
   positional files) to `cas:<sha256>`, and every output path to `out:<n>`;
2. asks `render-run` which hashes it lacks and streams those in `put` frames, which the guest keeps
   only if the bytes hash to the name;
3. opens the session and pumps stdin, stdout and stderr through it as frames;
4. on exit, fetches each `out:<n>` and writes it to the host path the argv originally named.

### Files a session writes while it is still running

Exit-time copying covers one-shot children (`RcJvmServerRenderer`, dex2jar, `aapt2`), not the
long-lived ones. A render daemon writes a frame and reports its path on stdout *mid-session*, and the
host reads it at once: `PlaygroundAndroidRenderService.renderFirstFrame` takes
`renderFinished.pngPath` and calls `File(path).readBytes()` before it closes the session, and the
catalog daemons' `renderFinished` works the same way. An argv prefix plus exit-time copy would hand
the host a path that names a guest file.

So each session has a **mirrored work directory**, transparent to the lane protocols:

- `render-exec` creates the session's host work dir (as the lane does today) and the guest binds its
  own session dir **at the same absolute path** inside bubblewrap, so every path a child prints is
  valid on both sides and nothing in the lane protocol is rewritten.
- `render-run` watches that dir (inotify `IN_CLOSE_WRITE`) and sends each closed file to the host as
  `file` frames `{session, path, sha256, size, chunk, last}`; `render-exec` writes it into the host
  work dir. Paths are checked to stay inside the session dir, and files and totals are capped as the
  CAS is.
- **Ordering is what makes it transparent:** before relaying any `stdout` bytes, `render-run` drains
  pending inotify events and flushes their `file` frames. A child closes its PNG before it writes the
  `renderFinished` line, so the close event is already queued when that line is read, and the host
  has the file before it sees the path.

Lanes that keep a file open and rewrite it in place would need an explicit `get`; none of the
current ones do, and a lane that starts to fails visibly (a missing file), not silently.

### The wire

`RunnerWire` as `sim-run` uses it: a big-endian length, then one JSON object, every frame checked
against `MAX_FRAME` before anything is allocated. The ops:

| Op | Direction | Meaning |
| --- | --- | --- |
| `have` | host → guest | `{hashes:[…]}` → the subset the guest lacks. |
| `put` | host → guest | `{sha256, chunk, last}`; kept only if the assembled bytes hash to `sha256`. |
| `exec` | host → guest | `{lane, argv, caps}` → `{session}`. `argv` may name only `cas:` inputs and `out:` outputs, never a host path. |
| `stdin` / `stdout` / `stderr` | both | `{session, bytes}` (base64), flow-controlled by a per-session window. |
| `exit` | guest → host | `{session, code, signal, outs:[{n, sha256, size}]}`. |
| `get` | host → guest | `{session, n}` → the output's bytes in chunks. |
| `file` | guest → host | `{session, path, sha256, size, chunk, last}`: a file closed in the session's mirrored work dir, sent before any later `stdout`. |
| `kill` | host → guest | Ends a session; idle and TTL kills come from the guest's own timers too. |

The guest refuses an `exec` whose argv names a path outside its CAS and the session's own work
directory, so a compromised host-side shim cannot point a JVM at anything but content it was sent.

### The guest's store

A content-addressed directory on the guest's state disk (`/var/lib/render-run/cas/<sha256>`), with an
LRU cap. Catalog jars, Maven dependencies, the DWF runtime APK and the RC player distribution are the
same bytes across thousands of sessions, so after warm-up an `exec` sends nothing but its argv. The
store is formatted afresh at every boot (as `sim-run`'s is), so a reboot is a full reset.

The **daemon sidecar** (the desktop and Android daemon distributions, android-all, Robolectric's
dependencies, the RC player and the Kotlin compiler) is **baked into the guest image** from pinned
releases, as `sim-run`'s android-all is. Only per-catalog bytes travel.

### The jail inside the guest

`simulator-launch`'s `Sandbox` / `Bubblewrap` from android-simulator 0.9.0, not a new jail:
`--unshare-user --disable-userns --cap-drop ALL` with its network namespace unshared, a sized `/tmp`, the session work dir
the only writable bind, the CAS and the baked distributions read-only, bounded reads of child output
(`BoundedLines`). There is **no `SandboxProxy`**: no lane here needs the network, and the guest has
none to give. Each lane runs under its own guest uid (`rr-catalog`, `rr-rc`, `rr-dwf`, `rr-compile`)
so one lane's escape does not read another's work directories.

## Who does what

**The server (host, unchanged containers):**

- holds every secret, serves every page, signs every user in;
- decides trust: which branches may go live (`producers.json`), who may compile, who may upload;
- **resolves and verifies every input**: bundle zips by origin, Maven coordinates by recorded
  SHA-256 (`CoordinateResolver(requireVerified = true)`, compose-ai-tools#6790), the DWF runtime by
  its pinned hash;
- parses only what it must to route (manifests, `catalog.json`), with the bounded readers from Step 2;
- spawns lanes through `render-exec`, so its own JVM never loads a bundle's classes.

**`render-run` (guest):**

- runs every catalog daemon, the RC players, the DWF runtime and its tools, and the compile engine's
  compile and snippet JVMs, each in bubblewrap;
- holds no secret and refuses to start if its environment carries one (as `sim-run` does);
- has no network card, so a lane that wants a download fails rather than reaching anything.

## Sizing

`preview` today runs with `PREVIEW_MEM_LIMIT=16g` and `SERVE_LIVE_SEATS=8`. Catalog daemons are
seat-limited and LRU-evicted (`ServePerPreviewDaemonPool`), so "about 50 catalogs" is about 8
concurrent live daemons plus warm spares, not 50 resident JVMs. Each catalog daemon is 0.5–1.5 GB;
the DWF daemon is capped at `768m`; RC workers are small and pooled.

- **Guest: 12 GB, 6 vCPUs** to start, fixed at boot and capped again by systemd. That holds 8 live
  daemons at ~1 GB, the DWF daemon, an RC pool and two compile slots, with headroom.
- **`preview` drops to about 6 GB** once it no longer hosts daemons: what is left is HTTP, catalog
  metadata and image serving.
- **The box:** 10 GB `sim-run` guest + 12 GB `render-run` guest + ~6 GB `preview` + ~4 GB
  `ui-builder` + the rest. Check against the host's RAM before boot; if it does not fit, lower
  `SERVE_LIVE_SEATS` first, not the guest's fixed size.
- **State disk:** a fixed-size file (start at 20 GB) for the CAS and work dirs.

## What it costs

- **Latency:** an `exec` adds a vsock round trip and, cold, a CAS upload. Catalog daemons are
  long-lived, so this is paid at open, not per render. RC one-shot renders pay a JVM start in the
  guest, as they do today in the container.
- **Two pinned images** to keep current (`sim-run`, `render-run`). Renovate pins them in
  `deploy/render/versions.env` the way `deploy/sim/versions.env` does.
- **Debuggability:** a lane's stderr is relayed through `render-exec`, so the server's logs read
  the same; the guest's own console is at `/var/log/render-vm/console.log`.

## Order of work

1. **Hostile test first.** A test bundle and a test `.rc` that read `/proc/1/environ`, `~/.ssh`,
   `169.254.169.254` and the host's loopback, open a raw socket and fork-bomb, run under
   `render-run` end to end. Nothing below ships until it is green (as for `sim-run`).
2. **`render-run` and `render-exec`** in a module of their own (`:render-run`), reusing
   `simulator-launch`'s jail and the shape of `simulator-service`'s runner protocol (`RunnerWire`,
   the SHA-256 transfer in `SimulatorRunner`). Those moved to yschimke/android-simulator with the
   service; copy the small wire, or publish it from there, rather than depend on the service. Unit-tested over a socketpair; no VM needed.
3. **`deploy/render/`** in preview-coo-ee, copied from `deploy/sim/`: `host/install.sh`,
   `render-vm.service` (CID 43, `-nic none`, `snapshot=on`), `render-vsock.service`, the guest
   image from pins, `test-render-layout.sh` in `verify.yml`.
4. **Catalog daemons first**, behind `rendering.remoteRunner` in `settings.json` (default off): the
   descriptor's `jailCommand` becomes `render-exec --lane catalog:<system>`. Roll one catalog, then
   all.
5. **RC players and DWF**, the same switch per lane.
6. **The compile engine**, which brings the UI builder's native preview back on ui.coo.ee: with
   `render-exec` as the jail, `ServePlaygroundContainment` sees a jail whose preflight runs in the
   guest and passes.
7. **Then tighten the containers**, now that they run no foreign code: `/config` read-only outside
   the admin writer, non-root users, `cap_drop: [ALL]`, `read_only: true` with tmpfs, and a
   `preview` memory limit sized to what is left.

## Open questions

1. **One guest or one per lane?** One guest with per-lane uids is the starting point. If the
   compile engine (arbitrary Kotlin from collaborators) should not share a kernel with catalog
   daemons, a second guest is the same image with its own CID; `render-exec --lane` already names
   where a session goes.
2. **Catalog daemon restarts across guest reboots.** The server must notice a dead session and
   reopen it (it already reopens a crashed local daemon); a guest update is then a rolling blip,
   not an outage.
3. **Import registry catalogs.** Once step 4 is live, the registry can be trusted again for the
   live lane, because trust would then grant execution in the guest, not in `preview`. That is a
   `producers.json` decision to make then, not a default.
