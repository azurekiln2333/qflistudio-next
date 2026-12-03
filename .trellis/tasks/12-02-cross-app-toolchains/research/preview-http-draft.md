# Preview HTTP ownership proposal — December 3, 2026

Status: revised owner-review draft, not a freeze. Authority is
`2ceb001003b4185b01544242116bb7fb0d07e1e4`.
This replaces the insecure raw-token exchange in draft `0e3f184`.
Web identified the foreign-listener spoof. Web and Core must review this revision.

## Challenge proof

Next retains its actual bridge socket for the whole session. The front candidate
is not reserved. Process liveness, fixed HTTP body and public header echoes do
not prove a successful bind. Never send a reusable token to an unproven front.

bridgeToken and frontToken each encode 32 independent CSPRNG bytes as 64 lowercase
hex characters. Next privately registers sessionId, mode, bridge port, selected
front port and both keys before launching its protected config. HTTP inputs
cannot create, select or replace this registration.

For each attempt the probe generates a fresh 32-byte challenge, encoded as 64
lowercase hex characters. Send GET /__qfli/health with exactly one
X-QFLI-Preview-Challenge header. Send no body, Authorization, cookie, query,
token-bearing URL, bridgeToken or frontToken. Use no proxy settings or redirects.

The bridge computes HMAC-SHA-256 with decoded token bytes over these ASCII lines,
with exactly one LF after each line, including the last:

```text
qfli-preview-proof/1
<32-lowercase-hex-sessionId>
<none-or-nginx>
127.0.0.1
<actual-facing-port-in-canonical-decimal>
<64-lowercase-hex-challenge>
```

Direct mode uses bridgeToken and the held bridge port. Nginx mode uses frontToken
and the actual accepted front connection port authenticated by the protected
proxy path below. Mode/port binding prevents a direct proof satisfying a front
proof. Never accept an arbitrary requested MAC domain.

The exact body is ASCII `qfli-preview-proof/1 `, 64 lowercase hex MAC characters,
then LF. Require status 200, text/plain with charset=utf-8, Cache-Control
containing no-store, exact bounded body and constant-time expected-MAC comparison.
Parse metadata tokens case-insensitively; conflicting Content-Type or malformed
metadata fails. No cached response, retry challenge reuse or redirect follows.
Never log keys or challenge responses.

## Protected proxy path

Next writes and leases the mode-0600 config. It allows exactly one selected
127.0.0.1 listening endpoint: no wildcard/IPv6/alternate listener, reuseport,
project include, alternate upstream or separate health responder.

The exact health location uses proxy directives already present in Web Nginx.
It requires no rewrite, auth_basic, regex or map. Disable incoming-header
forwarding, request-body forwarding, caching and upstream retry. Clear
Content-Length. Set only these proof headers from the specified sources:

| Header | Source |
| --- | --- |
| X-QFLI-Preview-Proxy-Key | protected config literal frontToken |
| X-QFLI-Preview-Challenge | $http_x_qfli_preview_challenge |
| X-QFLI-Preview-Front-Port | $server_port |
| X-QFLI-Preview-Original-Target | $request_uri |

Use proxy_pass_request_headers off, proxy_pass_request_body off, proxy_set_header,
proxy_cache off and proxy_next_upstream off. Forward only to the held bridge
health endpoint. Preserve the original method. proxy_redirect off suppresses
Location rewriting only; the probe still rejects all non-200 responses.

The bridge requires actual GET, the exact config-held key, one strict challenge,
the selected front port and original target exactly /__qfli/health. Comma-joined
duplicates, query/encoded/normalized aliases and malformed headers fail.
The existing held listener selects its registered session. HTTP values never
select a session or expected key. Compare the proxy key without disclosing it.

In direct mode accept challenge-only requests with no proxy headers and compute
only the direct proof. In Nginx mode a direct request without the correct proxy
key gets no proof. bridgeToken cannot authorize a front-mode MAC. No key is echoed.

The possession argument requires the verified binary plus this sole protected
config. A foreign port winner sees only a challenge. It cannot authenticate to
the bridge and there is no second configured Nginx port from which to relay a
proof. The supervisor must still own the exact tree and reject ready after exit
or cleanup begins. Reject if these preconditions cannot be established.

This proves the path at that instant. It is not a permanent port reservation or
authenticated browser connection. Invalidate readiness and close the view on
owned process loss, health failure, cancellation or timeout. A prior proof never
authorizes another candidate or reconnect after the front exits.
**Open review gate:** hostile rebind between proof and a browser connection.
Next must continuously retain the actual BRIDGE listening socket through view
disposal and confirmed process/pipe cleanup. For Nginx, the proposed native
launcher retains a duplicate of the actual FRONT listening socket throughout
the same lifetime and passes that socket through driver/exec to Nginx. These
are separate sockets. There must be no release/rebind window. Driver-only
ownership is insufficient when the child dies before Next observes its exit.
This requires a reviewed startup amendment and actual Android FD-handoff proof;
the current Dart Process.start path does not establish that handoff. The proof
must identify the selected Nginx executable build, distinguish embedded patches,
cover CLOEXEC handling across every exec, verify the served listener is the
reserved one, and exercise worker death plus hostile rebind. A source-level
inherited-descriptor primitive alone does not satisfy this gate. Until accepted,
the draft remains unfrozen. HMAC alone does not solve continuous ownership.

## Startup, URL mapping and cache

startupTimeoutMs is one monotonic deadline covering prepare/start, config,
all candidates/retries, health I/O and required document import. Retries never
reset it. Reads use the remaining budget and a fixed small body cap. Exhaustion
prevents ready and starts owned cleanup. Note imports its verified HTML artifact
before ready, then performs final live health within the same deadline.

bridgeBasePath is / + bridgeToken + /. Web appends canonical source entry with
RFC3986 UTF-8 segment encoding: only ASCII unreserved characters literal,
uppercase hex escapes and slash only between segments. Note retains index.html
and assets/ mappings, but this proposal requires the same segment encoder for
assets, including !, apostrophe, parentheses and *. Note ACKed this direction
conditionally: shared hosted byte vectors must cover those characters, Unicode,
literal percent/query/hash and exactly one decode before implementation adoption.

Direct startURL uses actual bridgePort; Nginx uses actual frontPort. Both retain
the tokenized path. No query, fragment, userinfo, index guess or second decode.
Next validates the complete URL against the active session before display.
After the final proof, it rechecks cancellation, session identity and listener
ownership before ready. The final proof never resets the startup deadline.

Health, index.html, assets and error responses all use no-store. Do not return
conditional 304 from an older session or install a service worker for previews.
Revoke/close disposes the view. A cached body or already-rendered page does not
prove an old URL still works.

startURL and bridgeBasePath are bearer values. Adoption must narrow the design's
conflicting no-secret sentence in the same commit: the embedded bridgeToken in
startURL/bridgeBasePath is an explicit bearer exception, including direct mode
where it also supplies the HMAC key. No separate key field or frontToken may
appear in results. Redact bearer paths, credential headers, proof responses and
protected config from logs, persistence, screenshots and shared evidence.

## Hosted adversarial acceptance

- Foreign bind winner returning fixed200, echoing challenge, replaying a MAC or
  forwarding to direct bridge cannot make ready and receives no reusable key.
- Forged proxy headers, wrong key/port/session, cross-mode/session relay, or
  a genuine Nginx at an unselected port cannot satisfy the proof.
- Reject alternate listeners/reuseport/upstreams; bind failure with live Nginx
  cannot pass; process loss between proof and ready fails.
- Missing/duplicate/comma/malformed challenge, HEAD/POST, query/encoded aliases,
  302, wrong media/body/MAC, oversized response and stale challenge all fail.
- Exercise foreign rebind during active preview; resolve the open review gate.
- Total deadline across three candidates and Note import; final proof after import.
- Revocation/no-store for all resources, nested Unicode path spelling and secret
  redaction across headers, config and bearer URLs.

This is a design draft, not adopted HTTP behavior, implementation/device proof
or release eligibility.
