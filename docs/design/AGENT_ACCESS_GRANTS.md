# Agent access grants

**Status:** implemented (`compose-preview serve --agent-grants`, `compose-preview auth …`), with the
OAuth 2.1 façade an MCP client discovers on its own (`ServeMcpOAuth`)

## The problem

`compose-preview serve` protects itself two ways, and an agent can satisfy neither.

- A private box is **token-gated**: every route runs through `rejectBadToken`, which wants
  `--token`'s value in `?token=` or `X-Compose-Preview-Token`. Handing that to an agent hands over
  the whole server, forever, in a string that then lives in the agent's transcript.
- A public box is **GitHub-gated**: live preview wants a signed-in visitor
  (`rejectMissingGithubAuth`), the playground additionally wants access to `--github-auth-repo`
  (`rejectMissingGithubRepoAccess`). Both are cookie sessions minted by an interactive OAuth
  redirect. An agent has no browser to be redirected in, and asking a human to paste their session
  cookie is worse than the token.

So the practical answer today is "paste the operator token into the agent's context", which is a
permanent, unscoped, unrevocable, unattributable credential. That is the thing this replaces.

## The shape

The [OAuth 2.0 Device Authorization Grant (RFC 8628)](https://datatracker.ietf.org/doc/html/rfc8628),
narrowed to this server. It is exactly the right shape and for exactly the reason it was invented:
the party that needs the credential cannot render the authorization page, so it asks for a **link**
that someone who *can* render it will open.

```
agent                                   serve                              human's browser
  │                                       │                                       │
  │ POST /agent-access/request            │                                       │
  │  {label, scopes, ttlSeconds}          │                                       │
  ├──────────────────────────────────────►│                                       │
  │  {requestId, deviceSecret, userCode,  │                                       │
  │   approveUrl, pollUrl, …}             │                                       │
  │◄──────────────────────────────────────┤                                       │
  │                                       │                                       │
  │ prints approveUrl + userCode ─────────┼──────────────────────────────────────►│
  │                                       │  GET /agent-access/{requestId}        │
  │                                       │◄──────────────────────────────────────┤
  │                                       │  (GitHub sign-in, if configured)      │
  │                                       │  approval page: who, what, how long   │
  │                                       ├──────────────────────────────────────►│
  │                                       │  POST …/approve {scopes, ttl, csrf}   │
  │                                       │◄──────────────────────────────────────┤
  │ POST /agent-access/poll               │                                       │
  │  {requestId, deviceSecret}            │                                       │
  ├──────────────────────────────────────►│                                       │
  │  {status: "approved", token, …}       │                                       │
  │◄──────────────────────────────────────┤                                       │
```

The agent then presents that token the same way the operator token is presented — `?token=` or
`X-Compose-Preview-Token` — so **no route changes shape**. The four existing gates learn one new
way to say yes.

## Why the token is not in the link

This is the design's load-bearing property, and it is the reason the flow has two secrets rather
than one.

The link is going to be pasted into a chat window, a terminal, an issue comment, a Slack DM. It will
be logged by something. If the link *were* the credential, every one of those is a compromise.

So the link carries only `requestId` — a public handle. The token is delivered on the **poll** leg,
to whoever proves possession of `deviceSecret`, which never leaves the agent's process except in the
body of a POST to the server that minted it. A leaked link therefore buys an attacker nothing they
can use: the worst they can do is *approve* a request whose token is then handed to the agent that
asked for it, which is the outcome the human wanted anyway.

That is also why approval is a `POST`, never a `GET` with a magic query parameter. A link-unfurler,
a prefetcher, a corporate mail scanner, or an over-helpful chat client fetching the URL to build a
preview card must not be able to grant access by looking at it.

## Why there is a user code

`userCode` (`WXYZ-1234`) is printed by the agent *and* displayed on the approval page, and the human
is told to check that they match.

Without it the flow has a real hole: an attacker who can get a message in front of the operator
sends *their own* approval link, styled as the agent's. The operator, who is genuinely expecting to
approve something right now, clicks it and approves — and the attacker's poller collects the token.
The code closes it, because the attacker cannot make the agent's terminal print the attacker's code.
This is the same control, for the same reason, as the one on a TV's sign-in screen.

## Why a dead grant says which kind of dead

`GET /agent-access/whoami` answers an inactive credential with a `reason` and a human-readable
`message`, not merely `active: false`. An agent whose calls start failing has to choose between
retrying, re-running the approval flow, and stopping because a human revoked it — and those are
very different responses to what used to be one indistinguishable empty reply.

| `reason` | Means |
|---|---|
| `absent` | no credential on the request |
| `malformed` | not shaped like a grant token |
| `expired` | known here, past its TTL |
| `unknown` | revoked, **or** issued by a previous run of a server without a requests file |

`unknown` deliberately conflates revocation with a restart of a server that keeps no requests file.
With one, a collected bearer is recognised after a restart (below), so `unknown` there means revoked
or never issued; telling revoked from never-issued would mean keeping a
tombstone for every revoked token — retaining exactly what revocation is meant to discard. The
message names both causes so the reader can tell which happened from context the server does not
have.

## Scopes, and the ceiling on them

Three, ordered, each implying the ones below:

| Scope        | Unlocks                                             | Gate it satisfies                |
|--------------|-----------------------------------------------------|----------------------------------|
| `preview`    | browse catalogs, fetch baked renders, `/status`     | `rejectBadToken`                 |
| `live`       | live daemon streaming, the viewer WebSocket         | `rejectMissingGithubAuth`        |
| `playground` | compile and run a snippet on the box                | `rejectMissingGithubRepoAccess`  |

Two details of *how* those gates read a grant are load-bearing rather than incidental.

**Scope is checked before, and independently of, whether GitHub auth exists.** Written the other way
round — `githubAuth ?: return false` first — a private box with no OAuth configured let every grant
through the live and playground gates unread, because those gates had nothing else to say. A
presented grant is now judged on its own scope on every deployment shape, and a grant that falls
short gets a 403 naming the scope it lacks rather than a sign-in redirect it has no browser for.

**A route that commissions a render wants `live`, even when it looks like a read.**
`/render/{id}.png` replays baked bytes — until an override query or a non-PNG suffix turns it into
an on-demand daemon render, and `/bundle.zip` renders the whole catalog. Those are the CPU cost
`live` exists to describe, so they check the scope themselves; a bare replay stays `preview`,
because refusing it would break ordinary browsing for a grant that was given exactly that.

**A capability is not a rung, and is chosen separately.** Scope answers *how much of this machine
may the agent spend*; some permissions are not on that ladder at all. `images` is the one that
exists: uploading a PNG through the [image lane](../public-preview-server.md#uploading-a-preview-image---accept-images)
is not "more" than starting a render daemon and not "less" than compiling a snippet — it is sideways
from both. As a fourth rung it would have made every `playground` grant an uploader and every
uploader a daemon-starter, so it is a **set** beside the scope
([`ServeAgentGrantCapability`](../../cli/serve/src/main/kotlin/ee/schimke/composeai/cli/serve/ServeAgentGrantCapability.kt))
rather than a value on it, with its own operator ceiling (`--agent-grant-capabilities`, default
empty) and its own checkbox on the approval page. Radios for the ladder, checkboxes for the set:
independent boxes describe independent permissions honestly.

Those checkboxes **open ticked**, like the scope radio opens on the highest offered rung. A row only
appears once the request has been narrowed by the approver's ceiling and the box's, so every box on
the page is something the agent asked for and this approver may give; making the human re-enter that
ask one click at a time bought no safety and cost the clicks the page was already asking for. The
act of consent is pressing Approve, not re-typing the request: unticking a row is one click, the
POST honours exactly what comes back, and an approval with a row unticked confers nothing —
`asking is not granting` is a test, not a default.

What the image lane then accepts is a grant carrying `images` **instead of** a GitHub credential,
and the argument is that a grant says something stronger than the credential it replaces. The lane's
GitHub check asks *does this account have write access to the gating repo* — a proxy for "is this
person trusted here". A grant answers *a human operator of this box approved this specific agent,
for these minutes, and their name is on it*. So attribution improves rather than degrades:
`uploadedBy` reads `agent grant 682daf65 (approved by @yschimke)`, which is more than a login and
names the human who said yes. The rate-limit bucket is the grant, not an address or a login, because
a grant is already the bounded thing.

**`ui-builder-publish` lets an agent publish the approver's watch faces.** Publishing reaches
watches — every watch, for a public design — so it is its own capability, offered only where the
operator lists it (`--agent-grant-capabilities`; the hosted image does by default) and shown on the
approval page as "Publish this account's watch faces to watches, including to every watch for
public designs". It is never implied by `ui-builder-write` or `ui-builder-destructive`. A grant that
carries it may publish and unpublish designs its approver owns, through the owner's publication route
and `ui_builder_publish_watch_face` — only those the grant names, and their branches, for a grant
that names designs; it reaches nobody else's design, and linking or unlinking
watches stays the person's own. See [Watch Face Push](../serve/WATCHFACE_PUSH.md#publishing).

**`ui-builder-repair` lets an agent put back the approver's designs that the server cannot read.**
A design whose files the store cannot read, most often because a crash cut its edit journal short,
is quarantined. Until now only the operator could bring it back, through the admin routes. The
`ui_builder_repair_design` tool runs the same salvage for the design's owner. It rereads the files
already on disk and cuts a damaged journal back to its last whole record. The document is a separate
file and is kept whole, so what may be lost is recent edit history. That loss is permanent, so
repair is its own capability, offered only where the operator lists it in
`--agent-grant-capabilities`. It is never implied by `ui-builder-write` or `ui-builder-destructive`.
The tool takes no files, so an agent can only put back what is already stored. It reaches only a
design whose stored header names the approver as owner, and only the designs a design-limited grant
names. A person in their own session repairs their own designs without a grant. A design whose
owner is unknown stays with the operator.

**`ui-builder-admin-repair` lets an agent do the operator's recovery of broken designs.** Some
broken designs are out of the owner's reach: a quarantined design whose stored header is gone, so
the server cannot say who owns it, and a broken design the operator owns. Three tools reach any
design the server cannot serve, whoever owns it. `ui_builder_list_broken_designs` lists them, with
the stored document of one that reads. `ui_builder_admin_repair_design` salvages unreadable files,
or takes a repaired document for one that reads but does not open. For a design whose only fault
is a catalog revision the server no longer serves, it takes just `catalogPin` and swaps it into the
stored document on the server, so a document too large to send in a request is repaired too.
`ui_builder_admin_delete_design`
deletes one permanently, with its sidecars, past the trash. Two locks hold at every call. First, the
caller is a configured UI-builder administrator (`--ui-builder-admin-actors`) in their own session,
or an agent grant one of them approved with this capability. Only such an administrator is offered
the box on the approval page, and the tools check the approver again, so anybody else's approval of
it does nothing. Second, the design is one the server cannot serve. A design that opens is answered
as not found, so these tools never read, change or delete working designs. The tools bypass the
design service, so a grant that names designs does not narrow them. The tools exist only where an
administrator is configured.

Three edges are worth stating, since none of them is obvious:

1. **The approver must hold it themselves.** On a GitHub-gated box, ticking `images` requires the
   approver's own session to carry `repositoryAccess` — the identical rule, and the identical
   `repositoryAccess` bit, that governs `playground`. Someone who could not upload cannot mint a
   token that can. That bit speaks for `--github-auth-repo` and nothing else, so a box whose image
   lane gates on a **different** repository is refused this capability at startup: the verdict a
   session carries would not be about the repository the upload actually publishes to, and
   approximating it is how "the approver must hold it" quietly becomes false.
2. **A capability for a lane the box does not run is refused at startup.** `--agent-grant-capabilities
   images` without `--accept-images` fails `serve` rather than offering a checkbox whose grant would
   404 on a route that was never registered.
3. **Revoking a grant does not unpublish what it uploaded.** The grant dies in minutes; the image
   link lives for `--image-ttl` (7 days by default), because the upload was authorized when it
   happened. An operator who needs the picture gone needs the image lane's own controls, not the
   revoke button.

**A capability this server does not know is reported, not dropped in silence.** A request naming
one (a newer client's, or one this release does not have yet) still opens, without it; the
request's answer lists such names in `unsupportedCapabilities` with a `message` saying so, so an
agent can tell "this server cannot give that" from "the approver did not tick it". `request_access`
over MCP returns the same answer. Names are echoed trimmed, at most sixteen of up to 64 characters.

**The other ingest lanes are outside the scope system entirely.** `POST /bundles/{name}` and `POST /docs`
run through the same `rejectBadToken` as everything else, so a `preview` grant would have satisfied
them — letting an agent granted "browse this server's catalogs" publish a document or replace a
named runtime bundle. They take [`rejectBadTokenForIngest`](../../cli/serve/src/main/kotlin/ee/schimke/composeai/cli/serve/ServeHttpServer.kt)
instead, which no grant satisfies. Contributing content to someone else's box is the operator's
business, not a capability this flow should be able to hand out; the image lane already worked this
way for its own reasons.

Two ceilings apply, and both are enforced at approval rather than at request:

1. **The operator's ceiling** — `--agent-grant-scopes`, default `preview,live`. `playground` runs
   attacker-chosen Kotlin on the host, so it is never in a default grant; an operator who wants
   agents to reach it says so once, on the command line.
2. **The approver's ceiling** — an approver can never grant what they do not themselves hold. On a
   GitHub-gated box, approving `playground` requires the approver's own session to carry
   `repositoryAccess`; without it the checkbox is disabled and a forged POST is refused.

A request asks for scopes; the approval page is where they are actually chosen. The human may
approve less than was asked for, and the page defaults to exactly what was asked for so the ordinary
case is one click.

## Who may approve

An approver must be a **human operator of this box**, and that is checked in two parts, both of
which have to pass:

1. **The server's own front door.** On a non-`--public` box the approver must present `--token`. A
   GitHub session is *not* a substitute for it: on a private box that also configures OAuth, any
   account the (by default empty) `--github-auth-users` allowlist accepts could otherwise open an
   ungated request, sign in at its own approval URL, and mint itself a grant into a server whose
   browse token it never had.
2. **An identity, where there is one to have.** GitHub auth configured ⇒ a signed-in visitor,
   recorded by login, so `/status` and the server log say *who* let the agent in. No GitHub auth ⇒
   the `--token` holder from step 1, recorded as `operator (token)`.

Neither part can be satisfied by an agent grant — a GitHub session lives in a cookie no agent holds,
and the token compare is against `--token` specifically, which no minted bearer can equal. So a
grant can never approve or revoke another.

### Who manages which grants

On a box that is not `--public` every approver has presented `--token`, so every approver answers
for the whole box. On a `--public` box any signed-in member approves, and that alone says nothing
about anyone else's grants, so a member there:

- sees on `/status` only the live grants they approved, and only the waiting requests they opened
  for themselves (an agent's request reaches them through the link the agent printed);
- may revoke only a grant they approved — any other id answers like an unknown one;
- may hold at most 8 live grants at once, and is refused a ninth rather than ending someone else's.

The `--token` holder (signed in, with the token in the URL) and a configured UI-builder
administrator (`--ui-builder-admin-actors`) still see, and may revoke, every grant, and are held only to
the box-wide cap. A reader who is not an approver at all — an anonymous visitor, or an agent
reading `/status` with its grant — gets no grant rows, only a count of live grants, the same number
`/status.json` publishes.

A `--public` server with **no** GitHub auth has neither part: everyone is anonymous, and there is no
front door to pass. `--agent-grants` is refused at startup there rather than silently letting the
internet mint itself credentials.

## Lifetime, revocation, blast radius

- **Request TTL** 6 hours — the person asked may be in a meeting or away from their desk, and the
  agent waiting on them should not have to ask again; a link nobody opens is still gone by the next
  working day. This is the approval window only: the grant's own lifetime is the next item. The MCP
  OAuth authorization window matches it, and an authorization whose request is gone is reclaimed
  when that map fills rather than holding its slot for the full window.
- **Grant TTL** requested by the agent, capped by `--agent-grant-max-ttl` (default 8h, hard ceiling
  24h). Chosen by the approver on the page, so "give it 20 minutes" is available without the agent
  re-asking.
- **Revocation** from `/status` (one button per live grant the reader may manage — see
  [Who manages which grants](#who-manages-which-grants)), by the agent itself
  (`POST /agent-access/revoke`), and implicitly at expiry. Revoking also drops the grant's MCP
  OAuth refresh tokens.
- **Bounded** — `--agent-grant-max-active` (default 64) live grants on the box, and on a `--public`
  box at most 8 per signed-in approver. An approval over either limit is **refused**, with the
  request left waiting so it can be approved once a grant is revoked or expires; nothing live is
  ended to make room for it. Requests are bounded too — 128 pending or denied on the box, 4 per
  caller address — and a caller past its 4 replaces its own oldest (a denied one first) rather than
  being refused, so an agent that restarted and asked again is not locked out for the six hours its
  forgotten links stay open. Otherwise requests are
  shed only once denied or collected — an approval nobody has polled for yet still owes its owner a
  credential. Grants used to be in memory only, so every redeploy dropped every grant and stopped
  agents mid-task (yschimke/watchface-tools#45); with a requests file they now last the lifetime
  their approver chose, as below.
- **Requests and collected grants survive a restart; no credential is written.** A person slow to approve should not have to
  start over because the host was redeployed, so with a writable catalogs directory every request
  lives in `mcp-oauth/agent-access-requests.v2.json` beside the catalogs file (the OAuth client
  registry's directory, same file lock and atomic replace). A row holds what the approval page shows
  — id, user code, label, client, the requested scope, TTL, capabilities and designs, the requester,
  created and expiry times — plus the device secret as a **SHA-256**, which is what a poll is
  compared against. An approval is written as the **decision** (approver, granted scope,
  capabilities and designs, approval time and the grant's expiry), never as a token. Without a
  writable catalogs directory — tests, a local server — nothing is written and a grant is minted at
  approval, as it always was.
- **The file is the authority, not either process's memory.** A deploy runs the old and new
  processes side by side (`docker-rollout` scales up before it scales down), and both serve the
  same requests. So each process's memory is only a cache of the file, refreshed when the file
  changes, and every change of a request's state is a **compare-and-set on its row under the file
  lock**: `pending` → `approved` or `denied` (the first decision in any process wins; a losing
  approval or denial issues nothing and the page shows the decision that stands), `approved` →
  `collected` (the claim), and `approved`/`collected` → `revoked`. Rows are never deleted early;
  `collected`, `revoked` and `expired` stay exactly as long as the grant would have lived (the
  expiry decided at approval) — never shorter, so "gone" is never confused with "never seen", and no
  longer, so short grants do not pile up to the request's deadline; a pending or denied row keeps the
  request's deadline. Each process also remembers every revocation it has read until that grant's
  expiry, whatever later happens to the row.
- **Only the collector mints.** With the file, approving mints nothing. The grant and its bearer are
  minted by the one process that wins `approved` → `collected` — on a poll, or the MCP OAuth code
  exchange — from the decision as stored, and its lifetime is still counted from the approval, so
  neither a restart nor a late poll extends it. There are no grants waiting in an approver's process
  to be handed out by someone else. The `collected` row records the grant's id (not a credential),
  so revoking it on any process moves the row to `revoked`, and every process refuses that grant
  from its next token check: each keeps the set of revoked grant ids, re-read only when the file's
  modification time or size changes, so a check stays a stat. (A person's own request, carried by
  their session and never polled, is the exception: approving it is the claim, `pending` →
  `collected`, and mints there.)
- **A collected bearer is recognised by any process, after a restart too.** The collecting process
  also records the grant **as issued** — scope, capabilities and expiry after collection's clamp —
  with the bearer's **SHA-256**, a digest of 256 random bits, which checks a presented bearer and
  cannot produce one. That goes in `mcp-oauth/agent-grant-bearers.v1.json`, not in the request rows,
  because the outgoing release rewrites the shared v2 file in its own row shape during a rollout and
  would drop anything it does not know. A process that does not hold the grant (the new one during a
  deploy's overlap, or any process after a restart) looks a well-formed bearer it does not know up by
  that digest, constant-time, and rebuilds the grant under the same id while its request row is
  still `collected`, never wider than it was issued and clamped again to the ceilings it runs
  with now: no extra lifetime, no capability it has withdrawn (a grant whose every capability was withdrawn is not
  served at all), and nothing a revocation already reached. The browser and Wasm credentials derive
  from the presented bearer, so they work again once the agent has presented it. What still ends
  with a process: a person's own session-carried grant, which has no bearer to present, and the
  MCP OAuth layer's pending authorizations and refresh bindings, below.
  Without a file nothing is persisted and a restart drops every grant, as before.
- **Either process can show and revoke a grant.** `/status` lists the grants this process holds and,
  from their `collected` rows, the ones the other process holds (by fingerprint, under the same
  approver rule), and the approval, request-access and revoke forms are sealed with a key kept
  beside the file — `mcp-oauth/agent-grant-csrf.key`, 32 random bytes, owner-only, made once under
  the file lock — so a form drawn by one process is accepted by the other. Without the file each
  process keeps its own random key, as before.
- **No fallback when the file fails.** A decision, claim or revocation that cannot read or write the
  file changes nothing: the approval page says to try again (for a denial as for an approval —
  never "already decided"; for a revocation too, which then keeps the grant's refresh bindings
  rather than reporting it gone), and a poll answers `pending` — retry —
  never a bearer. A corrupt file is reported and treated as unreadable, not as empty; so is a file
  this process has seen that has since gone missing. While the file has changed in a way a process
  cannot read, that process accepts no grant bearer at all — a revocation may be in what it cannot
  read — and accepts them again once it can.
- **The file's format, and the first rollout of it.** The file says what it is
  (`"format": "compose-preview/agent-access-requests", "version": 2`), and anything else is refused
  as unreadable rather than half-read. Its name is new because the release before it reads and
  rewrites `mcp-oauth/agent-access-requests.json` with a row shape of its own, which would strip
  this format's fields (the collected grant's id among them) on every write. A new process reads
  that old file once, at start, and carries over its still-pending requests that are not already in
  the new one; approved and denied rows there are left to expire, decided under the old release,
  and the old file is never written. Two consequences last only for the overlap of that first
  rollout, old release beside new:
  - a request opened on the old replica after the new one started is not seen by the new one; the
    agent asks again;
  - a form drawn by one generation and posted to the other is rejected (404) — it fails closed,
    nothing is granted or revoked; reload the page and submit again. The old release cannot be
    taught the shared key. From the next rollout on, both replicas share the key file and the
    requests file.
- **A collected approval meets today's limits, not yesterday's.** An approval not yet collected, by
  any process, holds its grant's place: it counts towards `--agent-grant-max-active` and its
  approver's cap as if it were live, and so does a grant another process collected (its `collected`
  row, attributed to its approver), so the caps count every live grant once whichever process holds
  it. Collecting re-applies the server's *current* ceilings: the scope
  is clamped to the current maximum, the capabilities are intersected with the ones still allowed,
  and the lifetime with the current maximum, still counted from the approval. That clamped lifetime
  is also how long it reserves a place: one already past it holds none and is marked `expired` when
  polled. If the approval carried capabilities and none survive, or the caps are full (the operator
  lowered them), the request is refused instead: the poll answers `denied` with a `message` saying
  why, and the agent asks again. The refusal is kept until the approval would have expired, even past
  the request's own deadline, so a retry after another restart still reads `denied` rather than
  `unknown`.
- **Never printed.** The token appears exactly once, in the poll response. `/status`, the server log,
  and every error message carry only a fingerprint (`sha256` prefix). The audit line names the
  approver, the label, the scopes, the expiry, and that fingerprint.

## Acting for the person who approved

A grant is a **delegation**, not a stranger's bearer token: it exists because a named human clicked
*approve*. Everywhere else on this server that distinction is invisible, because a scope ladder asks
how much of the machine may be spent and not whose it is. In the UI builder it is the whole story,
because there authority is **per design**, designs outlive grants, and an actor id is what a design
stores.

Without the delegation, both directions failed, and both were the same bug:

- **A design an agent created was owned by `agent:<fingerprint>`.** That id stops existing when the
  grant expires. The person who approved the grant — who asked for the design, and whose link the
  agent sent them — opened it and got a blank editor and a `403`, permanently, with no way to grant
  themselves anything, because only the owner can manage access and the owner was a token that no
  longer exists.
- **A design the person owned could not be read by their agent.** "Use my design `scrappy-gecko`"
  answered `forbidden: actor may not read design scrappy-gecko`, and the only fix was a protocol
  call the agent was equally unable to make.

So an approved grant records its approver's **actor id** (`github:<login>`, or `operator`) beside
the display name it already recorded, and every UI-builder route carries both halves of the identity
to the service: the agent's own id, and the person it acts for. The service reads the pair in
exactly one place — the design's access check — where a delegate may do what its principal may do:

- A design an agent creates **is owned by the approver**. It outlives the grant, in the hands of the
  person who asked for it.
- A design the approver can open, their agent can open. Same for write and export, each still gated
  at the door by the `ui-builder-read` / `-write` / `-export` capability the grant carries.
- **Nothing widens.** The delegate reaches exactly the designs its principal reaches, with exactly
  the actions that design granted the principal — an agent whose approver is a viewer is a viewer.
- **Authorship stays the agent's.** Operations, comments, presence and undo eligibility are all
  recorded under `agent:<fingerprint>`. Delegation decides what may be touched; it never decides who
  touched it. So the audit record still says an agent did it, and a person and their agent never
  collide in one design's presence.
- **An operator-token approval delegates too**, as `operator` — the same id that token holder gets
  in a browser, so the two are the same person there as well.

A grant with no recorded approver — one restored across a process that predates the field — carries
no delegation at all rather than a blank one, and behaves exactly as it did before.

## Sharing a design with somebody else

Delegation answers "my agent and I are one session". It deliberately does not answer "let my
colleague in", and that is a separate door, per design, which now exists in both places a person or
an agent might look for it:

- **In the browser**, `GET /ui-builder/{designId}/access` — the owner sees who can open the
  design and shares it with an actor id, as `viewer` (read and export) or `editor` (also write).
- **Over MCP**, `ui_builder_design_access` reads that same list and `ui_builder_share_design`
  changes it. An agent acting under a grant shares as the person who approved it, so what it can
  share is what they can share.

Neither role carries `manageAccess` or `delete`: being shared with never becomes the power to share
on, and a design keeps exactly one owner. An agent that needs to know which id to name can read its
own from `GET /agent-access/whoami`, which now answers with `actorId` and — when it is acting for
somebody — `onBehalfOfActorId`.

The browser's creation forms preselect **Private**. Creation forms accept `visibility=private`
or `visibility=public`; `ui_builder_create_design` accepts the same optional `visibility` argument.
An explicit selection overrides `--ui-builder-default-visibility` for that creation, before a public
grant can be applied; a request without one (an older editor, an MCP client that omits it) keeps
the operator's default. Copies start with their own access list and the selected visibility.

An owner (or their authorized agent) can call `ui_builder_share_design` with `designId` and
`visibility` instead of `actorId` to change the mode. Public grants only read and export;
editing still requires a named collaborator grant. Returning to private removes public access
and retains invited collaborators. Public designs remain link-only, outside strangers' design lists.
The host's own authentication gate still applies on a private server.

The editor reads `GET /api/ui-builder/v1/designs/{designId}/visibility` for the current visibility
and the caller's edit/manage permissions. This endpoint exposes no collaborator identities, returns
404 when the caller cannot read the design, and is never cached. `/identity` advertises
`designVisibilitySupported` so a newer editor does not offer public creation on an older host.

## Asking for access yourself

Sharing needs the owner to act first. The other direction — a person who can see the UI builder
asking to edit it — goes through the same approval, from `/ui-builder/request-access`:

- **Anyone GitHub vouched for may read.** `ui-builder-read` is satisfied by any signed-in account,
  a member without repository access included, and — with `--github-auth-guests` — any account
  outside the `--github-auth-users` allowlist too, as a **guest**. Which designs they see is still
  the design service's per-design answer, so a new account sees what was shared with it and nothing
  else. A guest is an identity only: `currentLogin()` answers null for one, so live sessions, the
  playground, uploads, edit leases and approving grants all treat a guest as signed out.
- **Or the operator opens the builder to everyone.** With `--github-auth-open-ui-builder`, any
  signed-in member holds `ui-builder-read`, `-write` and `-export` without repository access, and so
  — never granting what they do not hold — may approve an agent grant carrying them. Nothing else
  rides in on it: the scope ceiling, `images` and the playground still ask about the repository.
- **The request names its requester, verified.** The page opens it from the reader's session, with
  a form seal minted for that login, rather than through the ungated JSON request route — so nobody
  can open a request in someone else's name. The approval page's *Asked from* line, which the asker
  cannot write, says `@login, signed in with GitHub`.
- **The approval is carried by their own session.** There is no bearer for a browser to hold: while
  the grant lives, the requester's signed-in session answers every UI-builder capability it carries.
  A bearer minted for such a request, where a client does collect one, behaves the same way.
- **They act under their own name, within the approver's reach.** The actor is `github:<requester>`
  on behalf of the approver: what they can touch is what the approver can, capped by the capabilities
  ticked and the lifetime chosen, and what they do is recorded as theirs. That is the one difference
  from an agent's grant, whose authorship stays `agent:<fingerprint>` — a person asking for
  themselves is somebody, and the design history should say who.
- **A request can name the design it is for.** On the designs page, a design shared with a reader
  who may not edit carries *Request edit access to this design*, which opens the same page with
  `?design=<id>`. The request records that id, the approval page names it (*Edit access to* its
  title and id, read as the approver), and the approver chooses between **this design only** — the
  default — and **every design you can edit**. The grant keeps the choice as `designIds`; `whoami`
  reports it.
- **A grant that names designs lends its approver's reach on those designs only.** Enforced at the
  design service port (`ServeUiBuilderGrantScope`), which every route, sidecar, stream and MCP tool
  reaches designs through: a call about a named design keeps `onBehalfOfActorId`, and a call about
  any other design — or about none, such as a create — goes to the service as the holder alone, with
  its own identity's access and nothing more. A listing is the holder's own, plus the named designs.
  Several grants from one approver to one holder reach the union of the designs they name. Once
  any of them names a design, one that names none does not widen that: the service call carries
  the approver, not the grant that authorised it, so an every-design read grant beside a one-design
  edit grant must not make the edit reach every design. A grant that names no design — every agent and MCP grant, and
  a request made from the designs page itself — behaves exactly as before.

## What it is not

- **Not a session.** No cookies, no refresh, no sliding expiry. It ends when it ends.
- **Not an identity.** A grant does not become a GitHub login. Where it now admits an upload
  (`images`, above) it does so **as itself** — the audit line and `uploadedBy` name the grant and its
  approver, never a GitHub account — and it confers nothing anywhere else that a login would.
- **Not admin.** `--admin-token` routes are outside every scope. Nothing an agent can be granted
  reconfigures the box — and nothing it can be granted reaches `/admin/ui-builder`, the operator's
  list-and-delete over every design on the host: a `ui-builder-*` grant lists what its actor owns
  or was given. The one delete it does reach, `ui_builder_delete_design`, is the design's
  **owner's**, and otherwise only the agent's that created the design under this same grant — not a
  grantee's whatever its role, and not a write grant's over somebody else's design — so a session
  can remove the probes it made and cannot wipe anybody's work. Even that delete only moves the
  design to the trash for a day, restorable with `ui_builder_restore_design`. A design whose owner no longer exists (one created under a pre-3.10 grant, which owned it
  as the agent rather than as the approver) is therefore still only the operator's to remove.

## Waiting for the decision

`POST /agent-access/poll` answers immediately by default — `pending`, with a `retryAfterSeconds` —
which is RFC 8628's shape and exactly right for a shell loop, where a `sleep` costs nothing.

It is wrong for an agent. Over MCP every poll is a **tool call through a model**: a human who takes
half a minute to find the tab costs a dozen round trips, each with its own latency and tokens, for
an answer that did not change. So the poll accepts an optional `waitSeconds` (clamped to 30) and
holds the request open, answering the moment somebody approves or denies. One call instead of a
dozen, and the human's click feels instant rather than landing up to three seconds early.

- **Absent or zero is the old behaviour**, unchanged, so an interval poller keeps working.
- **A wait that times out answers what an immediate poll would have** — `pending`, same retry
  interval — so a caller that gives up is where it would have been anyway.
- **Only `pending` waits.** `unknown` in particular answers at once: it is what a wrong device
  secret gets, and holding those open would turn guessing at a secret into a way to occupy a
  connection.
- **Waiting spends one permit, not one per second.** The caller holds the rate limiter's permit for
  the whole wait, which is the same budget an interval poller burns through much faster.

The MCP tool defaults to waiting rather than to spinning, since a client that says nothing is a
client that would otherwise call again in three seconds, through a model. Its default is **8
seconds, not the 30 second maximum**: a held call only helps if the client holds it too, and a
conservative HTTP client gives up sooner than this lane would like — OkHttp's default read timeout
is 10s. A default that outlives the caller's timeout turns a latency improvement into a transport
error, which is strictly worse than answering `pending`.

## Asking through MCP

The catalog MCP endpoint (`/mcp`) carries the same two legs as tools, `request_access` and
`poll_access`, so a client whose only transport is MCP can bootstrap itself. They are thin wrappers:
the same request and poll bodies documented above, produced by the same code, charged to the same
per-address budget. Nothing about the design changes — the link is still a handle, the token still
rides the poll leg to whoever holds the device secret, and a human still approves in a browser.

For clients that support MCP URL elicitation, `poll_access` also accepts `urlMode: true`. A pending
request then produces the protocol-standard `-32042` error containing the existing approval URL,
and the client retries the same poll after the browser interaction completes. The error never
contains the device secret or bearer; decline, cancellation and timeout mint nothing. Omitting the
flag preserves the link-and-code text fallback and held-poll behavior for every other client.

What did change is the gate. MCP used to authorize the whole endpoint before parsing, so a client
holding nothing could not complete `initialize` and therefore could not reach a tool that asks for a
credential; the flow existed and was unreachable from the transport that needed it most. The gate is
now asked per message: the handshake, `tools/list` and these two tools are open, everything that
reads a catalog is not, and an unrecognised method or tool name is gated by default. See
[the catalog MCP guide](CATALOG_MCP.md#or-ask-from-inside-the-protocol).

It is also how a client recovers from a restart of a host without a requests file, which
invalidates every live bearer at once: an agent mid-task meets a 401 with plenty of TTL left on a
token that no longer exists. Asking again is the whole remedy, and now it costs no out-of-band
tooling. On a host with one, a collected bearer keeps working across the restart. A request still waiting for its human, or approved and not yet
collected, is not lost: keep polling it after the restart.

## Using it without a header

A grant is presented on the call: `X-Compose-Preview-Token`, `Authorization: Bearer`, or `?token=`.
That is the right default — it keeps a secret out of the message body, and it is where an operator
token, a browser session and an OAuth bearer already live.

It assumes the caller can choose its own headers, and the caller this whole section exists for
cannot. An MCP client fixes its request headers when it connects, from static configuration; a
token it is handed *afterwards*, as the result of `poll_access`, reaches it in a place from which
it cannot reach its own transport. Before this, an agent could ask for access, watch a human
approve it, hold a valid token with an hour of TTL on it — and be refused by every gated tool for
the rest of the session, with no remedy inside the protocol. `request_access` gave it somewhere to
start and nowhere to finish.

So a gated MCP tool also accepts the token as a `token` argument (`ServeCatalogMcp.TOKEN_ARGUMENT`),
declared in each tool's input schema because a model only passes an argument it can see. It is
looked up in the same store as every other token, tried **last** so a call that already carries a
credential keeps it, and grants nothing the header does not. What it buys is the one thing the
header cannot: escalation inside the session that asked for it, on any client, without waiting for
one to grow mid-session re-authentication.

The two access tools do not offer the argument — there is no token to carry when you call them —
and the operator token is never accepted this way: a standing credential should not travel as a
tool argument chosen by a model. `resources/*` have no arguments and so keep the header.

## Asking without being told to ask

The two legs above are reachable from MCP, but only by a client that knows they exist. A general
MCP client does not: meeting a `401` it runs one fixed script, and there is no step in that script
where it reads prose. It looks for `resource_metadata` on the `WWW-Authenticate` header, fetches
[RFC 9728](https://datatracker.ietf.org/doc/html/rfc9728) protected-resource metadata, fetches
[RFC 8414](https://datatracker.ietf.org/doc/html/rfc8414) authorization-server metadata, registers
itself with [RFC 7591](https://datatracker.ietf.org/doc/html/rfc7591), and runs an authorization
code exchange with PKCE.

Before this, every one of those `404`d. The visible symptom was the last step failing —
`Dynamic Client Registration rejected (HTTP 404)` — which named the one part of the sequence that
was working as designed, and said nothing about discovery, which was the part that was missing.
A healthy server with a working grant flow read as broken, and the only way through was a human
relaying `approveUrl` and pasting a token back, or an agent dropping to `curl`.

So `ServeMcpOAuth` puts the standard surface in front of the flow that already exists. It is an
**adapter, not a second authorization system**:

| Endpoint | What it actually does |
| --- | --- |
| `/.well-known/oauth-protected-resource[/mcp]` | Names `/mcp` and points at this server. |
| `/.well-known/oauth-authorization-server[/mcp]`, `/.well-known/openid-configuration` | Names the three endpoints below and `S256`. |
| `POST /oauth/register` | Mints a `client_id`. Public client, no secret. |
| `GET /oauth/authorize` | Opens an ordinary grant request and **redirects to the approval page that already exists**. |
| `POST /oauth/token` | Returns **the grant's own `cpat_…` token**, which every gate already accepts as `Authorization: Bearer`. |

The load-bearing property is that nothing new is granted. There is one page on this server where
access is born, with one scope ladder, one set of approver ceilings and one audit line; all the
OAuth leg adds is a note that this particular request has somewhere to return to when it resolves.
An `access_denied` goes back to the client's redirect URI rather than stranding it on a page it
will never see.

**Registrations survive restarts; approvals do not.** Public OAuth client IDs and their registered
redirect URIs live in `mcp-oauth/clients.json` beside the catalogs configuration, or in
`~/.compose-preview/mcp-oauth/clients.json` when no catalogs file is configured or its directory
is read-only. A read-only catalogs file on a writable config volume still uses that volume. Keep this directory
on persistent storage. Overlapping processes sharing the directory coordinate through a file lock
and atomic replacement. Registration expires after 30 days without a client lookup; use renews that
idle window. Anonymous registration remains bounded at 256 clients.

Grants, pending authorizations and refresh bindings remain in memory. Refresh tokens rotate within
the approved grant's lifetime; they cannot extend the human decision. After a restart the client
can reuse its registered ID and start a new approval, but cannot redeem an old code or refresh token.

If an older deployment already lost a registration, the browser cannot safely reconstruct it from
an authorization URL. Disconnect or remove the MCP app in the host and reconnect it to force a new
`POST /oauth/register`. Retrying authorization with the missing ID cannot work. The server rejects
unknown IDs and unregistered redirects locally rather than redirecting an error to an unsafe URL.

**Nothing is configured client-side.** Registration is dynamic and the token is discovered, so a
session never edits an `mcp.json`, never holds a pasted secret, and never needs to be talked into
using the flow. A token that rotates mid-session is the ordinary `401` path, not a reconfiguration.

**A call that needs a rung anonymity does not reach is a `401` too.** A `--public` box answers
`initialize`, `tools/list` and published reads with no credential at all, so a client can connect
before anyone signs in. A tool call that then needs more, such as a live render or a UI-builder
tool, and presents **no credential at all**, is answered at the transport with `401` and the same
`WWW-Authenticate` challenge, not as a `200` tool error. That is the "sign in when needed" shape:
Claude's custom connectors, and the MCP authorization spec, start OAuth only on a transport-level
`401` and then retry the same call with the token, and a `200` with `isError` is never a reason to
sign in. The challenge carries no `scope`, so the client asks for every scope in
`scopes_supported` and the approver narrows it on the page. The body still carries the refusal's
text, `requiredScope` and `agentAccessRequestUrl`, for a client that cannot do OAuth and uses the
device flow and the `token` argument instead.

A credential that **is** presented and found wanting, a grant without `live` or a UI-builder
capability its approver left unticked, stays a `200` tool error. Signing in again would be declined
the same way, so a `401` there would only loop the client through authorization.
`CredentialRequiredException` (in `ServeCatalogMcp.kt`) marks the first kind, and
`ServeCatalogMcpCredentialChallengeTest`
pins which refusals carry it.

**The approval page leads with the redirect host.** A client registers its own `client_name` and
redirect URIs, so the name says nothing about where the code will go. For a request that came
through `/oauth/authorize` the page therefore shows the registered redirect's host under *Access
goes to*, labelled *External site* for anything that is not loopback (`127.0.0.1`, `[::1]`,
`localhost`) or an app scheme, with the client's name beneath it marked as the client's own choice.
It omits the *Asked from* line the device flow shows: here that address is the approver's own
browser, which followed the client's link to the page.

Two security choices are worth naming because getting either wrong is silent. A bad `redirect_uri`
is **rendered, never redirected to** — bouncing an error to an unvalidated URI is an open
redirector (RFC 6749 §4.1.2.1). And PKCE is mandatory with `S256` only: `plain` proves nothing, so
a stolen code without its verifier is inert.

## Client side

`compose-preview auth` drives the agent's half:

```
compose-preview auth request --server https://preview.coo.ee \
    --scope live --ttl 2h --label "fix wear-m3-catalog#68"
compose-preview auth request --server https://preview.coo.ee \
    --capability images --label "embed before/after in the PR body"
compose-preview auth status
compose-preview auth token      # prints the bearer, for scripting
compose-preview auth revoke
```

`request` prints the link and the code, then blocks on the poll until the human approves, and stores
the granted token in `~/.config/compose-preview/agent-access.json` (mode `0600`), keyed by server
origin. Every other CLI lane that talks to a serve host resolves its host token from
`--token` → `$COMPOSE_PREVIEW_TOKEN` → that store, so once a grant lands the rest of the CLI simply
starts working.

The store is written through a temp file and an atomic rename, under an advisory lock on a sibling
`.lock`. Both halves matter with more than one agent on a machine: without the lock two runs
finishing together each read the old list and the later writer drops the other's freshly approved
grant; without the atomic replace a concurrent reader can see a half-written file, report it as
empty, and then overwrite it.

**`--no-wait` persists the request** — the id, the device secret, the link and the code — so a later
`auth status` (or `auth token`) polls it and promotes the approval into a grant. Without that the
printed "re-run auth status when they approve" was an instruction nobody could follow: the device
secret is the only thing that can redeem an approval, and it had been thrown away. It is saved
before anything is printed, so an interrupted wait is recoverable too.

**`auth status` asks the server rather than trusting the file.** It collects any remembered request,
and verifies each stored grant with `whoami`: one the operator revoked, or one that died with a
server restart, is reported as gone and dropped instead of being listed as live until its local
expiry and then failing somewhere else with an unexplained 404. A server it cannot reach yields
`unverified`, never a deletion — an unreachable host is not evidence that a grant is dead.

**`--json` is JSON Lines**, one compact document per line. A waiting `auth request --json` emits two
— the request, so the link can be relayed immediately, and the grant once it lands — and two
pretty-printed objects concatenated would not parse as anything.
