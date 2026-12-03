# Research: Android preview broker and inherited listener plan

- Query: Specify the smallest Next-owned Android broker/launcher change that continuously retains the actual FRONT and BRIDGE listeners, identifies the required startup-contract amendment, and defines hosted proof.
- Scope: mixed; exact frozen contract and owner receipts, local integration seams, public Android/Dart APIs.
- Date: 2026-12-03
- Status: READY for bounded owner review. This file is a proposal, not a freeze, a wire change, an implemented launcher, or runtime evidence.
- Authority: Next `2ceb001003b4185b01544242116bb7fb0d07e1e4` remains the frozen contract.

## Findings

### 1. Exact inputs and source conclusions

The three required receipts were read through the GitHub contents API at their full immutable revisions:

| Repository / revision | File and lines | Finding |
| --- | --- | --- |
| Web `936f902107e70dbdb42929fa2f4ede9bf47f7ef1` | `.trellis/tasks/12-02-cross-app-toolchains/research/nginx-inherited-listener.md:10` | Android `scripts/build_nginx_android.sh` produces `libnginx_exec.so` and retains inherited-listener support. |
| Same Web receipt | `research/nginx-inherited-listener.md:14` | `build_nginx_embedded.sh` applies `embedded.patch`, which removes `ngx_add_inherited_sockets`. That build is not this Android executable. |
| Same Web receipt | `research/nginx-inherited-listener.md:29` | `NGINX` takes actual decimal descriptors delimited by `;` or `:`. The final delimiter is required. Canonical single-FD spelling is `NGINX=7;` when the actual inherited FD is 7. |
| Same Web receipt | `research/nginx-inherited-listener.md:36` | Nginx compares socket type/address/port with configuration. An unmatched listener can enter a fresh-bind path. An environment string alone proves no adoption. |
| Same Web receipt | `research/nginx-inherited-listener.md:44` | Next must retain FRONT independently of driver/master/worker lifetime, with a separate held BRIDGE, through view disposal and confirmed tree/pipe cleanup. |
| Next `01b0ebb8072410beb109f78ed7e6be884ca35eaa` | `research/preview-http-draft.md:87` | HMAC proves a path at one instant. It does not close the proof-to-browser rebind window. The native handoff and continuous ownership remain an open gate. |
| Next `2ceb001003b4185b01544242116bb7fb0d07e1e4` | `design.md:551`, `design.md:648`, `design.md:879` | Driver argv is fixed. Child environment is allowlisted. Kotlin launches a Next-owned supervisor PIE using ProcessBuilder. |
| Same frozen Next receipt | `design.md:933`, `design.md:964`, `design.md:977` | Preview options are closed schema 1. The old front candidate is released before launch. Results say no secret, despite bearer paths. These provisions need an explicit amendment. |
| Same frozen Next receipt | `implement.md:268`, `implement.md:309`, `implement.md:317` | S4 already owns native supervision and preview; its three-candidate text and immediate listener shutdown order must change together with design. |

The Web receipt pins Nginx 1.31.6 archive SHA-256
`974ed5298a5e398e008704ed5db284e655fc270c596493dbccada452448fc9f1`.
Its source-member table is the authority for `nginx.c:481`,
`ngx_connection.c:134`, `ngx_cycle.c:511`, and process-cycle close behavior.
This research did not extract or execute the archive and does not promote
those source findings to an Android descriptor-transfer result.

### 2. Current code seams and missing implementation

The following are local source observations on December 3, not green implementation pins:

| Files found | Existing pattern / proposed use |
| --- | --- |
| Next `android/app/src/main/kotlin/com/azurekiln/qflistudio/MainActivity.kt:15` | `configureFlutterEngine` registers owned MethodChannels. Add only registration of a session bridge here; keep listener ownership in an application-scoped registry. |
| Same file, `:105` | Current `onDestroy` disposes the share bridge. Preview Activity/engine disposal must request the common cancellation path, rather than immediately closing a held listener. |
| Next `android/app/build.gradle.kts:43` | NDK is pinned at `27.0.12077973` on line 47. No CMake/externalNativeBuild or preview JNI target exists in the inspected checkout. Add the Next-owned native targets through this build seam. |
| Next `lib/main.dart:33` | StudioProfile currently supplies InteropRunner/background transport; this is the app-level integration point for a Core-owned typed preview host adapter. |
| Next host worktree `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainPackageDiscovery.kt:14`, `:36` | New `capture` and `recheck` validate installed snapshots. Use the recheck before launch; it does not launch or transfer FDs. |
| Same worktree `toolchain/AndroidToolchainPackageSource.kt:19` | PackageManager supplies installed `nativeLibraryDir`, current signers, and manifest identity. It does not load extension Java/native code into Next. |
| Core `lib/services/process_supervisor.dart:12`, `:58`, `:647` | ProcessStarter/ProcessSupervisor expose standard Dart Process.start parameters only. They have no arbitrary descriptor map. Do not extend Android preview by assuming descriptor inheritance from this implementation. |
| Core `lib/services/local_web_server.dart:73`, `:81` | Existing simple server binds loopback port 0 and closes the listener in stop. This is a lifecycle/source example, not the reviewed preview bridge. |
| Web `lib/services/web_dev_server.dart:15`, `:52`, `:91` | The actual WebDevServer remains in Web. It binds its configured port and stop closes its listener at line 108. Next/Core must own the adapted bridge and split revoke/drain from final listener close. |
| Web `scripts/build_nginx_android.sh:37`, `:78` | Separate executable builder patches the retained source and copies `objs/nginx` to `libnginx_exec.so`. Keep this builder identity in gate provenance. |
| Web `scripts/build_nginx_embedded.sh:91` | Applies the embedded patch; cannot substitute this build for inherited-FD proof. |

The host worktree inspected was
`E:/MyNewProjects/Temp/qflistudio-next-toolchain-host-20261203`.
It contained discovery Kotlin sources but no supervisor C/C++, preview native
broker, JNI loader, or FD-aware launch bridge. Those are new work, not reuse
claims. The task worktree and canonical Next checkout have the MethodChannel
and Gradle seams above. Core and Web code were read from their canonical sibling
checkouts. Mutable local files are integration references only.

### 3. Selected minimal architecture

Keep the existing planned Kotlin ProcessBuilder launch of the fixed Next
`libqfli_supervisor.so`. Transfer FRONT to that supervisor after launch over
the already required private control channel, using Unix `SCM_RIGHTS`.
Do not attempt to make Dart Process.start or ProcessBuilder forward an
arbitrary application FD through exec.

Next adds a small, Next-owned JNI library, proposed name
`libqfli_preview_broker.so`, for socket creation, duplication, native socket
inspection, and closing. It loads no extension library. The library creates
and retains FRONT in the Next application process. Kotlin uses public
`ParcelFileDescriptor.adoptFd` for a temporary transfer duplicate and public
`LocalSocket.setFileDescriptorsForSend` to send it to the supervisor.
The supervisor performs native `recvmsg`, validation and launch remapping.
This preserves the fixed ProcessBuilder seam and avoids forking the Flutter
VM/JVM from a custom JNI launcher.

The native helper is deliberate: Android's public `Os.fcntlInt` is API 30,
while frozen design line 1656 requires API 29+ coverage. Do not implement
the API 29 path using reflection, private FileDescriptor fields, hidden
Android methods, or an unverified Dart listener-FD extraction trick.

BRIDGE remains the actual Next/Core Dart HttpServer listener, bound once to
IPv4 `127.0.0.1:0` with sharing disabled. Next retains that server object and
its actual listening socket until the same final release barrier as FRONT.
It is never passed to the extension. Native FRONT and Dart BRIDGE are two
different sockets and two different live ports. Direct mode needs only BRIDGE.
The native broker's retained FRONT reference is separate from every transfer,
supervisor, driver and Nginx duplicate. Next owns the retained references;
child ownership never substitutes for them.

Proposed code boundaries:

- Next Kotlin: `toolchain/PreviewSessionBridge.kt` for MethodChannel/EventChannel adaptation, and `toolchain/PreviewListenerBroker.kt` for application-scoped ownership, generation fencing and private-channel transfer.
- Next native: `android/app/src/main/cpp/preview_listener_broker.cpp` and `preview_listener.h`; integrate receive/remap logic into the planned `qfli_supervisor.cpp`. Add CMake/Gradle targets and package both supported ABIs in hosted CI.
- Next Dart/Core: typed PreviewSession/NativePreviewHost interface, session registry, held BRIDGE lifecycle, reviewed proof/config/URL validation, and explicit view-disposal acknowledgement. Reuse the Web server behavior under Next/Core ownership rather than loading the Web Flutter app.
- Web: action driver validates inherited FD 7, owns the actual Nginx process tree, and launches the selected executable with the reviewed protected config. Its executable builder must enforce the inherited-only failure rule below.

### 4. Proposed internal interface and launch transaction

These are proposed host-internal interfaces, not additional driver request
keys, capability fields, or driver JSONL event kinds:

```text
prepareFront(sessionId, generation, pinnedLease) -> {handle, host, port}
duplicateForTransfer(handle, sessionId, generation) -> owned CLOEXEC fd
inspectFront(handle) -> {family, type, accepting, address, port, dev, ino}
startOwned(handle, requestLease, deadline) -> owned supervisor session
invalidate(sessionId, generation, reason) -> idempotent teardown transition
ackViewDisposed(sessionId, generation)
releaseAfterCleanup(sessionId, generation, ownedCleanupReceipt)
```

`handle` is an opaque lookup key, not a public integer FD or a capability a
project supplies. Native state binds it to sessionId, generation, pinned
package lease, socket identity and actual port. Bridge registration binds the
same session/generation to its independently held socket. Never derive this
registration from incoming HTTP headers, a claimed PID, or an extension event.

1. Register session/generation and one monotonic deadline before asynchronous preparation. Capture source/assets/package leases under the frozen rules. Bind BRIDGE and, for nginx mode, allocate FRONT with `socket(AF_INET, SOCK_STREAM | SOCK_CLOEXEC, IPPROTO_TCP)`, bind `127.0.0.1:0`, and listen. Do not enable SO_REUSEPORT or SO_REUSEADDR. Check every syscall and require getsockname's actual nonzero port. Retain the socket without accepting from it.
2. Record `SO_TYPE=SOCK_STREAM`, `SO_ACCEPTCONN=1`, AF_INET, exact loopback address/port, and `fstat` socket identity. Allocate no second FRONT for the same live generation. Generate keys, register the bridge proof context, and write the exact mode-0600 config using those actual endpoints. Config bytes remain leased and host-owned.
3. Create the private control endpoint before ProcessBuilder starts the supervisor. Use a random endpoint name and a fresh bootstrap nonce in the existing private session area; authenticate the connection with peer UID and the session/generation/bootstrap challenge. Bind the verified peer identity to the exact owned Process handle. The bootstrap record is bounded, mode 0600, no-follow and tied to the pinned lease. Never expose its nonce in argv, program stdout or logs. Reject unknown/duplicate/stale attachment; same-UID hostile isolation is outside the contract.
4. Recheck the package lease, generation, cancellation and remaining deadline. Start only the fixed Next supervisor path. Serialize the LocalSocket write that carries exactly one SCM_RIGHTS FRONT duplicate. The next ordinary write is the one ancillary-bearing frame; do not let another writer consume the queued descriptor. Check the bounded control frame and nonce separately from program stdin.
5. Supervisor receives with `MSG_CMSG_CLOEXEC`. Reject EOF, deadline expiry, control truncation, wrong ancillary type, absent/multiple descriptors, wrong frame/session/generation/lease or any socket mismatch. Close all received descriptors on rejection. Verify its duplicate's `fstat`, getsockname, SO_TYPE and SO_ACCEPTCONN against the broker record and protected config. An FD number alone never authenticates a socket.
6. Return an authenticated validation acknowledgement over the private control channel. Next closes the temporary transfer duplicate after successful transfer or failure cleanup; the native retained FRONT stays open. A canceled late acknowledgement cannot authorize spawn. The supervisor retains its received reference until it has launched and supervised the exact driver or completed rollback.
7. Launch the exact frozen driver argv. In the forked child, safely remap the reserved listener to actual FD 7. Move conflicting source/control descriptors above the reserved range before remapping. Close every unrelated descriptor; only stdin/stdout/stderr and FRONT 7 cross the driver exec. Do not pass BRIDGE, broker control sockets, bootstrap records, unrelated app files or another session's sockets. Parent-side descriptors remain CLOEXEC.
8. The Web driver requires FD 7 for nginx mode and validates its type, accepting state and exact configured endpoint before any Nginx launch. It retains its reference through startup. Only the Nginx fork/exec child clears CLOEXEC on FD 7, exports exactly `NGINX=7;`, and inherits only FD 7 plus its intended standard streams. The driver parent keeps FD 7 CLOEXEC so unrelated subprocesses cannot inherit it. In direct mode, no FRONT FD or NGINX environment is supplied.
9. Run the reviewed challenge proof over that exact held FRONT, or BRIDGE in direct mode. Note imports the verified HTML first, then obtains final live proof within the same deadline. Recheck session/generation, retained-listener identity, process state, cancellation and view ownership before publishing ready. The driver's preview-ready event is provisional; only Next can authorize display.

### 5. FD lifetime and fail-closed rules

| Boundary | Required FD_CLOEXEC state and owner |
| --- | --- |
| Next broker / temporary transfer copy | CLOEXEC set from creation/duplication. The broker copy remains open through the final release barrier. |
| SCM_RIGHTS receive in supervisor | CLOEXEC set by receive. Validate before making any child inheritable. |
| Supervisor parent | Retained/control descriptors stay CLOEXEC. No temporary clearing in the multithreaded application process. |
| Supervisor fork child -> driver exec | Actual FD 7 alone has CLOEXEC cleared. Standard streams follow their intended pipe map. All other descriptors are closed. |
| Driver after initial validation | Set its FD 7 CLOEXEC. Clear it only in the Nginx child immediately before that exec. Close other inherited/temporary descriptors. |
| Nginx master/worker | Inherit the one intended socket through the audited Nginx startup/fork path. Disable hot binary replacement/re-exec for this preview profile. Their closes do not release the broker reference. |

Never call `shutdown` on retained FRONT during revoke: shutdown acts on the
shared socket, unlike closing one duplicate. Broker also never calls accept.
An unrelated child may open new FDs for its own work after exec; the gate checks
what crossed exec, not a false claim that Nginx never opens log/event FDs.

The Web receipt demonstrates a generic fallback fresh-bind branch. Strict
preview startup must close that branch, not merely assume it will be unused.
The concrete proposed Web change is a preview-only inherited-listener guard in
the selected executable build, enabled only by driver-owned
`QFLI_PREVIEW_INHERITED_ONLY=1` alongside `NGINX=7;`. Capture that guard before
Nginx environment processing. Under the guard, require exactly one imported
valid listener and exactly one matching configured listener; fail before any
new bind/listen attempt if the descriptor is missing, invalid, ignored,
unmatched, or if configuration asks for an additional/reuseport/wildcard/IPv6
listener. No bind-then-check fallback and no alternate-port retry exist.
The driver rejects a binary without the reviewed guard implementation pin.
This marker/guard is a new proposed startup behavior, not a feature claimed
by Web receipt `936f902` or an adopted environment allowance.

Keep Nginx's actual master/worker lifecycle in the acceptance matrix. Inherited
sockets suppress the daemon fork, not the master/worker model. Driver death,
master exit and worker loss must each be exercised. The supervisor still owns
the whole process group; top-level exit or a JSONL terminal event is not cleanup.
Worker replacement, if allowed by the reviewed driver policy, must use the same
held socket and cannot create a second listener or revive an invalidated view.

### 6. Teardown barrier and retry semantics

Use one latched state sequence:

```text
registered -> listenersHeld -> handoffValidated -> running -> ready
any nonterminal state -> revoking -> viewDisposed + treeAndPipesClosed -> released
```

On cancellation, timeout, observed owned-process loss, health failure or page
disposal, invalidate ready immediately and deny further proof/resource access
for that generation. Stop navigation/reconnect and dispose the owned view.
Cancel watchers, close accepted HTTP/WebSocket connections and clients, but
keep the BRIDGE listening socket open until the barrier. Its revoked handler
may reject requests; it must not serve the old document or proof. An already
rendered/cached page is not evidence of live readiness.

In parallel, perform the frozen supervisor cancellation: close finite input,
TERM the exact owned group, wait up to 2 seconds, KILL remaining members,
reap descendants, drain or close every owned output/control pipe, and require
the authenticated cleanup receipt within the further 3-second budget.
Close transferred/driver/master/worker copies as part of that cleanup.
Dispose-before-show is acknowledged as no view attached; a late view creation
must be canceled and disposed before release.

Release FRONT and close BRIDGE only after BOTH view disposal and confirmed
child-tree/pipe cleanup. Then release config, keys, snapshot/assets/package
leases and unregister the generation. On stop-unconfirmed, report failure,
keep listeners and leases quarantined, and continue owned cleanup. A timeout
is not permission to free the port while execution cleanup is unconfirmed.
The UI may finish showing a failure while the application registry owns that
quarantine. This guarantee lasts while the Next owner process is alive; it
does not promise reservation after Next itself has died.

Remove the old release/probe/rebind three-candidate loop. For the minimal
proposal, one session/generation has one actual FRONT allocation and one
launch attempt. Any allocation/handoff/adoption failure ends that attempt
through the same cleanup barrier. An explicit later retry creates a new
session/generation, tokens, listeners and deadline; it never revives the old
ready state. Startup proof/import use the original attempt's remaining budget.
Cleanup retains the separate bounded stop acknowledgement semantics.

### 7. Exact amendment delta required before implementation adoption

| Frozen location | Proposed replacement/addition |
| --- | --- |
| `design.md:551` (§6.1) | Preserve driver argv and existing request fields. Add a startup ABI requirement: nginx preview receives one actual listening socket at reserved child FD 7; direct mode receives none. FD 7 is created by remapping, never assumed to be the broker's numeric FD. |
| `design.md:648` (§6.2) | Strip inherited NGINX/preview guard variables from general launch environments. Allow the validated Web adapter to set exactly `NGINX=7;` and proposed `QFLI_PREVIEW_INHERITED_ONLY=1` solely for the selected Nginx child. No request-supplied environment or FD selection. |
| `design.md:879` (§9) | Keep fixed ProcessBuilder supervisor launch. Add the Next-owned native broker, SCM_RIGHTS bootstrap, authenticated session/generation/lease binding, fixed FD map, CLOEXEC rules, receive rejection behavior and listener-release barrier. |
| `design.md:933` (§10 options) | Keep the current closed schema-1 key set and types. No `frontListenerFd`, generation or broker handle key is added. `frontPort` becomes the actual continuously held socket port; this changed meaning still requires a reviewed amendment. |
| `design.md:953` (§10 listener/config) | Require separate held BRIDGE/FRONT, exact address/type/port equality, selected executable identity, sole protected config and inherited-only guard. No reuseport or alternate listener/upstream. |
| `design.md:964` (§10 startup) | Replace released candidate/raw-token health/three tries with the single held-listener transaction and the separately reviewed challenge proof. Failure does not fall back to fresh bind. |
| `design.md:977` (§10 result) | Adopt the HTTP draft's explicit bearer exception for bridgeBasePath/startURL. Keep independent secret fields/frontToken out of results; redact bearer URLs, config, headers and proof responses. |
| `design.md:982` (§10 teardown), §9 natural completion | Invalidate first; dispose view and confirm tree/pipe cleanup before closing listeners/releasing leases. Define quarantine for stop-unconfirmed. |
| `design.md:1025` (Note) | Direct mode holds BRIDGE through the same barrier; verify/import artifact and perform final challenge proof before display. |
| `design.md:1672` (§13.3) | Require the hosted FD/ownership/adversarial matrix below in addition to frozen packaging, UID, ABI, page-size and process-cleanup gates. |
| `implement.md:268`, `:309`, `:317`, `:543` | Add broker/native transfer work to S4, replace candidate retry/early close, and expand A12 from Web-only stop checks to Next/Core/Web integrated ownership evidence. |

Next owns this startup amendment; Web reviews FD/guard/driver semantics and
Core reviews lifecycle/proof/typed host integration. Note reviews direct-mode
artifact/proof ordering. Existing runtime and release eligibility remain
closed until exact implementation pins pass their gates. No capability revision,
OHOS change, driver event kind, or production wire change is made by this file.
The HTTP draft still needs review of its exact proof/config/encoding bytes.

### 8. Hosted implementation order and acceptance gates

Implement in three dependency-ordered slices after amendment review: (1) Next
broker/control/FD launcher with a real test child, (2) Web inherited-only
executable/driver and Core proof/bridge lifecycle, (3) integrated two-APK
preview and view-disposal matrix. Keep all execution in GitHub-hosted jobs.
Unit/mocked channel results cannot satisfy Android socket ownership gates.

| Gate | Owner / hosted evidence | Required assertion |
| --- | --- | --- |
| P1 API/build/identity | Next + Web packaging | API 29 and required 16 KiB-page Android runtime; actual x86_64 execution, both ABI inventories; fixed Next broker/supervisor and Web executable path/digests. ARM64 packaging alone is not ARM64 execution. |
| P2 continuous acquisition | Next Android instrumentation | FRONT binds once before child start; BRIDGE is separate and live. Foreign-UID binder fails before launch, during transfer, during proof, and between proof and the first browser request. No probe release. |
| P3 same socket across chain | Next + Web native instrumentation | Broker/received supervisor/driver/NGINX FD observations agree on live socket identity and actual endpoint. Validate family/type/accepting state and `fstat` identity while broker retains it; exercise a real request on the adopted socket. Environment text and equal port numbers alone do not pass. |
| P4 exact descriptors/CLOEXEC | Next child fixtures + real Web executable | Inspect the child at exec entry. Only intended standard streams and FRONT FD 7 cross the boundary. An unrelated child inherits neither FRONT nor BRIDGE/control/another session FD. Fail missing/closed/wrong-type/not-listening/stale/wrong-generation/incorrect-port FD, duplicate ancillary FD, control truncation, early EOF and delayed acknowledgements. |
| P5 inherited-only failure | Web executable, not just driver mocks | Remove/close FD 7, omit delimiter, use `7`, `7;;`, nondecimal/multiple FDs, wrong socket or mismatched config. No fresh bind occurs and ready never emits. Reject wildcard/IPv6/alternate listeners, reuseport and alternate upstream. Guard-disabled/unreviewed executable is ineligible. |
| P6 worker/master/driver death | Two APKs plus foreign-UID binder | Kill worker, master and driver separately, with the Next broker alive. Delay exit delivery and view disposal deliberately. Repeated hostile bind attempts fail throughout the delay and tree/pipe cleanup. Worker respawn, if retained by policy, stays on the same socket. A valid prior proof cannot authorize a foreign listener or a new generation. |
| P7 teardown barrier | Next UI/native integration | Pause view-disposal acknowledgement, then independently pause descendant exit and output-pipe closure. Neither held listener releases until every required gate is complete. Driver done/exit alone does not release. Test native stop-unconfirmed quarantine and retry cleanup. |
| P8 complete final release | Next + foreign-UID binder | After acknowledged disposal and cleanup, verify no descendant/owned pipe/FD remains and both listeners release. In an isolated fixture with no accepted-connection TIME_WAIT ambiguity, the foreign process can bind/listen on the released ports. Deliberately retain a duplicate and require this gate to fail. |
| P9 cancellation/deadline | Next + Core | Cancel/timeout before bind, during duplicate/SCM transfer, after receive but before exec, during config/proof/import, after proof but before ready, and during teardown. No late launch/view attach; one startup deadline; idempotent cancel; stale generation cannot close the new session. |
| P10 proof on actual listener | Core + Web + Next | Run draft challenge vectors, missing/duplicate/comma/malformed headers, wrong session/port/mode/key, direct-bridge bypass, fixed-200/echo/replay/cross-port relay, non-GET, target alias/query, redirect, oversized body and metadata/MAC failures on the inherited socket. No reusable key reaches a foreign front. |
| P11 UI/cache/path/Note | Core + Next + Note | Dispose/revoke blocks new navigation; no-store includes health/document/assets/errors; final health follows verified Note import; canonical nested path vectors and token/config/log redaction pass. |

The binder for ownership proof runs under another Android UID with socket
permission; shell-only or same-process bind checks are insufficient. Synchronize
tests with explicit handoff/teardown barriers rather than timing sleeps. Keep
the broker alive during worker/master/driver death tests. A Next-process-death
test covers best-effort descendant cleanup separately and does not claim the
dead process continues holding a socket.

Record exact Next/Core/Web/Note revisions, selected builder/source archive
identity, APK/member hashes, run ID/attempt, device/API/ABI/page size, and each
job conclusion. Keep artifacts and full logs on GitHub. Publish only redacted
socket/session evidence; omit tokens, control nonces and proof responses.

### 9. Related specs and external references

Related local specs read:

- `.trellis/workflow.md:161`: complex work separates design, execution plan and research; this output remains research.
- `.trellis/spec/frontend/index.md`: frontend guideline entry point.
- `.trellis/spec/frontend/process-lifecycle.md:11`: register before asynchronous start, await streams/exit, idempotent disposal. Its desktop-specific implementation is not Android FD evidence.
- `.trellis/spec/frontend/interop.md:132`: subscribe/register before start, fence late callbacks, and distinguish cancellation request from confirmed worker stop.
- `.trellis/spec/guides/cross-layer-thinking-guide.md:35`: explicit data shapes and validation at each layer boundary.
- `.trellis/spec/frontend/quality-guidelines.md:19`: template placeholder, not a source of additional preview invariants.

Public primary references checked on 2026-12-03 (API documentation, not device proof):

- Android LocalSocket, `setFileDescriptorsForSend`, `getPeerCredentials`, `getAncillaryFileDescriptors`: `https://developer.android.com/reference/android/net/LocalSocket`. Sending queues descriptors for the next normal write; they must not be closed until that send completes. These APIs date to API 1.
- Android ParcelFileDescriptor, `adoptFd` (API 13): `https://developer.android.com/reference/android/os/ParcelFileDescriptor`. Ownership transfers to the wrapper; closing it closes that adopted duplicate.
- Android Os, `fcntlInt` (API 30): `https://developer.android.com/reference/android/system/Os`. This is why the plan uses a small native shim for the API 29-compatible FD checks.
- Dart Process.start: `https://api.dart.dev/dart-io/Process/start.html`. Its public signature has cwd/environment/shell/mode controls and no arbitrary FD mapping argument.
- Android Bionic socket header: `https://android.googlesource.com/platform/bionic/+/master/libc/include/sys/socket.h`. Primary declarations for sendmsg/recvmsg and their socket/control structures; Android runtime behavior still requires P3/P4.

## Caveats / Not Found

- No current Next native supervisor/broker/handoff implementation was found in the inspected task, canonical checkout, or discovery host worktree. The source-backed integration seam is READY; implementation and runtime gates remain unpassed.
- The selected Web executable retains the inherited primitive, but the receipt does not establish a preview-only inherited-only guard, actual FD handoff, or continuous ownership. The proposed guard must be reviewed and implemented before the strict no-fallback gate can pass.
- The exact HTTP proof draft and this startup proposal remain unfrozen. The authoritative contract is still `2ceb001003b4185b01544242116bb7fb0d07e1e4`.
- A same-UID process can interfere with shared resources. This contract addresses foreign-UID rebinding and cooperating session ownership; it does not create a hostile same-UID sandbox.
- All findings here are source/API review. No local build, test, analyzer, formatter, dependency install, artifact download, emulator, product execution, CI dispatch or Git write was performed.
