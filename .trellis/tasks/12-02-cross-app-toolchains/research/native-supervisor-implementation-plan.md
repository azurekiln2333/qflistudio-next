# Next Android native-supervisor implementation plan

Status: **READY for root review; implementation and device gates remain open.**
This is an independent plan-only slice of `12-02-cross-app-toolchains`.
It changes no source, API, request/event field, capability, workflow or task state.
Root owns implementation approval, commits, pushes and hosted execution.
Core CLI work is merged and is not reopened, copied or replanned here.

## 1. Authority and inspected revisions

- Host worktree: `E:/MyNewProjects/Temp/qflistudio-next-toolchain-host-20261203`.
  Inspected HEAD: `546585cd5322d8a0c91334b25cd809505b249e7f`.
- Contract authority: frozen revision 1 amendment 5,
  `67b384e0be946af43796852ceb920f15ee0b5c42`.
  Its design Git blob is `40c81bc0e2da3c9339ecaab8c0069627d92c637a`.
  Read the A5 text at
  `E:/MyNewProjects/Temp/qflistudio-next-toolchain-contract-20261202/.trellis/tasks/12-02-cross-app-toolchains/design.md`.
  That path had no uncommitted design change. The host worktree's `design.md`
  still says amendment 4; it must not be mistaken for the A5 receipt.
- Below, **A5** means that immutable design, not the host's older heading.
  A5 `:26-49` assigns Next supervision and requires Next-app-UID execution.
  A5 `:125-140` requires the two-APK foreign-native-directory execution gate.
  A5 `:530-551`, `:627-680`, `:951-990` define package/snapshot retention,
  deadline, process ownership and honest stop.
- **Gate** means this task's `release-gate/next-gate-contract-draft.md`.
  Its status at `:3-13` adopts record shapes, not implementation acceptance.
  Gate `:295-328`, `:358-368`, `:568-579` require actual app-origin probes and
  immutable source/run/evidence bindings before eligibility.
- Read repository `AGENTS.md`, `.trellis/workflow.md`, existing task PRD/design/
  implementation plan, spec indexes, frontend process-lifecycle and interop
  specs, and the snapshot research. Desktop supervision is not an Android API.
  Older research line numbers and A3/A4 pins do not override A5.

## 2. Present gap and exact consumer seams

Paths in this table are relative to the host worktree. `K` abbreviates
`android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/`.

| Source evidence | What exists | What is still missing |
| --- | --- | --- |
| `K/ToolchainProjectSnapshot.kt:179-196` | Cleanup DTO with generation and five Boolean assertions. Its comment explicitly says it observes no process, stream, fd or sender. | A trusted producer of those facts from actual owned execution. All-true construction is not evidence. |
| Same file `:199-235` | Generation-bound lease confirmation/release, with no unconditional close/delete. | Session identity, spawn fencing and native cleanup observation belong outside the model. |
| `K/ToolchainProjectSnapshotMaterializer.kt:79-92,155-212` | A private staged tree, recorded inode ownership, retained anchor descriptor, session/generation, staged root and entry. | Dependency completeness, assets lease and process launch are separate gates. |
| Same file `:234-246` | `verifyBeforeLaunch(sessionId, generation)` checks current tree integrity and state. | It does not check cancellation/deadline or atomically prevent a later spawn. |
| Same file `:248-300` | `confirmAndRelease(sessionId, cleanup)` verifies facts, checks recorded tree, removes only owned entries and closes its anchor after removal. | Only the owning supervisor/session observer may call it after actual cleanup. Non-`RELEASED` results remain retained. |
| Same file `:685-698`; `K/ToolchainSnapshotFileSource.kt:50-91` | Descriptor ownership and single-close failure rules. | A supervisor needs its own execution/stream/control fd ledger; it must not borrow or consume the materializer's anchor. |
| `K/ToolchainPackageDiscovery.kt:13-57` | Capture/recheck of installed package identity and current signer equality. | Discovery success is not a verified-assets lease, supported action, live process or availability receipt. |
| `K/NativeToolchainSnapshotDescriptors.kt:11-62,117-126` | Next-owned filesystem JNI operations and explicit helper loading. | No supervisor launcher, process observer, kill/reap or stream-drain implementation. Do not load extension runtimes through this helper. |
| `android/app/src/main/cpp/CMakeLists.txt:1-9`; `android/app/build.gradle.kts:69-76` | A shared descriptor-library target and its selected Gradle target. | No packaged `libqfli_supervisor.so` executable target. A shared-library filename is not proof of PIE execution. |
| `android/app/src/main/kotlin/com/azurekiln/qflistudio/MainActivity.kt:15-35,105-109` | Share/form-factor channels and share teardown. | No Android toolchain supervisor channel or disposal wiring. This plan adds neither. |

Existing materializer tests say they use an injected filesystem model
(`android/app/src/test/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainProjectSnapshotMaterializerTest.kt:13-18`).
Their `cleanup()` supplies all true values at `:233-240`, and their backend is
`FakeMutationApi` at `:243`. They test rejection/release policy, not real stop.

## 3. Minimum ownership and proposed internal interface

These are logical operations and proposed names, not existing symbols or APIs
approved for wiring. Keep one Next application-scoped owner per session.
An Activity, UI subscription, Dart Future or driver event cannot own cleanup.

| Proposed operation/value | Required meaning |
| --- | --- |
| `register(key, deadline, resourceHolds) -> PendingRun` | Synchronously reserve fresh sessionId/generation and busy ownership before the first asynchronous preparation. Return the owned pending handle immediately. |
| `launch(pending, FrozenLaunch) -> launch observation` | Start only the fixed Next supervisor. Native launch commit and abort are serialized for this generation. A start reply is not completion or cleanup. |
| `requestStop(handle, cause) -> bounded StopOutcome` | Idempotent cancel/timeout/disposal path. Repeats join the original stop and do not reset its grace periods. |
| `observe(handle)` | One durable consumer for output, private lifecycle observations and final settlement. UI consumers receive bounded projections, not ownership of process pipes. |
| `settlement(handle)` | Separate driver result/protocol failure, actual cleanup facts and resource-release outcome. A driver terminal alone settles none of the latter two. |

`key` binds sessionId, generation and an opaque owner identity. SessionId has
A5's fresh 16-CSPRNG-byte/32-lowercase-hex form. A handle cannot retarget to a
newer generation. Do not expose methods that accept arbitrary PID/PGID or
caller-supplied cleanup Booleans.

`FrozenLaunch` holds detached bounded request bytes, explicit `stdinPresent`,
finite detached stdin bytes, selected action/profile, pinned package identity,
verified SDK/assets lease, materialized snapshot handle, allowlisted environment,
and private request/output/HOME/TMP locations. It is not a mutable UI object,
a lazy workspace reader, arbitrary executable path or metadata environment map.
Package identity and verified resources remain different types/ownerships.

The session owner retains the `ProcessBuilder` handle, all Java/native pipe
owners, private control endpoint, pending-start ownership, timers and resource
holds. Native supervision owns the child group, wait statuses, finite-input
writer and child pipe ends. The materializer alone owns snapshot removal and
its retained anchor. SDK/assets owners alone decrement their verified leases.

## 4. Fixed launch, private control and finite stdin

1. Create the pending session and monotonic absolute deadline before assets or
   snapshot preparation. Enforce busy ownership without replacing another run.
   Recheck cancellation/generation/deadline after every asynchronous boundary.
2. Validate dependency completeness and assets separately. Use only the sealed
   snapshot's `projectRoot`/entry, never the original editor workspace. Recheck
   discovery after preparation and immediately before launch, then call the
   materializer's launch-integrity check. A change fails; it never retargets or
   automatically retries a mutating action (A5 `:537-551`, `:650-680`).
3. Kotlin launches only its own installed
   `<Next nativeLibraryDir>/libqfli_supervisor.so` with `ProcessBuilder`, no shell.
   The native supervisor execs exactly the leased extension driver plus
   `--qfli-request <Next-private request.json>` (A5 `:585-600`). No extension
   Java/Dex, extension-UID service, writable executable copy or in-process runtime.
4. Proposed bootstrap: keep a private app-owned local control socket and the
   supervisor's `ProcessBuilder` stdin pipe as independent parent-liveness input.
   The driver's stdin is a different native pipe. A bounded one-use bootstrap
   challenge sent only through the exact owned supervisor pipe binds the socket
   handshake to that Process handle, session/generation and lease. Check peer UID
   and native identity; UID equality alone is not ownership authentication.
   PID/PGID and cleanup travel only over this private channel. Never parse them
   from driver stdout, diagnostics, a PIDfile or a UI argument.
5. `ProcessBuilder` does not provide a general arbitrary-fd inheritance map.
   Do not pass a Kotlin integer fd in argv/environment and assume it survives.
   The minimum action-run path needs no inherited listener. Native child setup
   maps only its own stdin/stdout/stderr pipes and closes other descriptors.
   Private control/liveness descriptors remain inaccessible to the driver.
   Exact bounded bootstrap encoding/authentication is a root review gate, not
   a new `qfli-toolchain/1` field or adoption of the preview-listener proposal.
6. Freeze stdin before asynchronous launch. Bound it by the effective manifest
   limit and A5's 1048576-byte maximum (`:496`), rejecting excess without truncation.
   A proposed mode-0600 no-follow session input blob can carry those exact frozen
   bytes to the supervisor. The native owner pumps them to the driver pipe while
   concurrently draining output; it never forwards the supervisor's liveness
   stream. `false` requires zero bytes. `true` permits zero bytes. Both close the
   driver writer at completion, giving EOF. Cancellation stops pumping and closes
   it. No interactive terminal writes, global stdin or control messages enter it
   (A5 `:611-625`). Keep the input blob leased until execution cleanup.
7. The final native launch arbiter serializes commit/abort. Abort before commit
   permanently prevents a child for this generation. Commit already in progress
   means possible spawn: retain ownership until no-spawn or full cleanup is
   observed. A late ProcessBuilder return attaches to its old pending handle and
   is stopped/drained immediately; it never completes or joins a newer UI run.

Use A5's allowlisted environment (`:682-710`), not inherited `LD_PRELOAD`, SDK
or package-manager overrides. Keep request bytes at most 64 KiB and mode 0600.
A5's exact decoded lease package grammar (`:742-776`) applies to the echoed
lease; a valid but different `accepted` lease is `protocol_error`, not success.

## 5. Process-tree, deadline and honest stop

The native supervisor remains outside the target group. Before fork, establish
and verify subreaper behavior for orphaned descendants; child setup establishes
`setsid()`/PGID and parent-death handling before exec. Return setup/exec failures
through owned channels. `waitpid` on the driver alone cannot reap arbitrary
orphaned grandchildren. Failure to establish the required ownership fails closed.

Drivers/adapters must keep descendants in the owned group. They must not daemonize
or escape with `setsid`/`setpgid`. Subreaping is not a hostile-code sandbox.
Never compensate with kill-all-for-UID, an app-wide process sweep or an extension
service. An escaping/unaccounted descendant prevents confirmed tree cleanup.

Preserve actual waitable process identity until the last group signal. For
example, non-consuming wait observation can retain the leader while descendants
are stopped. Do not reap/release the identity and later signal its potentially
reused PID/PGID. An implementation must prove its wait/signal ordering; checking
a saved numeric PID, a PIDfile or one `kill(..., 0)` call is insufficient.

The single stop path performs these operations while output draining continues:

- Latch the cause/generation and prohibit later start or output promotion.
- Stop finite input and close the driver stdin writer.
- Signal SIGTERM to the exact owned group; allow at most 2 seconds.
- SIGKILL remaining owned members, then reap descendants and driver, drain both
  streams to actual EOF, and close owned execution descriptors.
- Allow at most another 3 seconds for final cleanup acknowledgement. Missing,
  malformed or incomplete acknowledgement produces `confirmedStop=false`, not
  stopped/success. A signal syscall's success is not cleanup evidence.

Natural completion follows the same reap/drain barrier. A driver `done` is
provisional; leftover descendants must be stopped/reaped before settlement.
The deadline does not restart at spawn or between compile/run phases. Expiry
starts this bounded stop path, not a fresh runtime budget. Timeout remains 124;
user cancellation is 130. A late driver result or cancellation does not turn an
already timed-out run into success. Repeated stops share the original clocks.

The native owner treats liveness EOF/parent loss as stop and uses parent-death
handling to enter cleanup, not to exit before cleaning its children. Sudden
supervisor death may kill its direct child without proving grandchildren stopped;
no private acknowledgement then means unconfirmed. Do not infer cleanup from
app death or replay stored PID numbers as authority after restart.

## 6. Bounded output and completion ordering

A5 `:713-856` is the existing driver event grammar. Keep private supervisor
observations separate; add no driver event kind for PID, cleanup or cancellation.

- Drain driver stdout and raw diagnostic stderr concurrently from launch, even
  before UI attachment and after UI detach. Native relay queues and Java/UI
  queues must all be bounded. One owner drains each pipe exactly once.
- Driver stdout is strict UTF-8 protocol-only JSONL. Use a bounded incremental
  frame decoder, not unbounded `readLine`. Require matching `accepted` first,
  exact lease/session, seq starting at 1 and increasing by one, known closed
  event shapes, one terminal and no trailing frame. Do not apply a capability
  JSON parser's independent numeric restrictions as a request/event grammar.
- Enforce effective frame limit at most 65536 bytes including LF, text chunks
  at most 4096 UTF-8 bytes, at most 1048576 serialized JSONL bytes and 8192 events.
  Retain at most 131072 decoded text bytes across stdout/stderr/diagnostics.
  Retain a Unicode-boundary prefix, mark truncation and continue draining while
  dropping excess text. Artifact/final metadata must not be silently dropped.
- Protocol/frame/transport excess stops the owned tree with the existing
  `protocol_error`/`output_limit` outcome. Continue bounded discard/drain after
  failure. A stalled consumer cannot block private cancel/cleanup control; a
  relay that cannot deliver required frames fails instead of fabricating success.
- EOF without terminal, terminal/real-exit mismatch, unexpected signal, invalid
  UTF-8, sequence error or post-terminal output is failure. Pre-accept exit-2
  fixed-stderr rejection remains the explicit no-JSONL exception, associated
  through the already registered launcher handle (A5 `:798-812`).
- Publish normal completion only after matching real wait status, fully consumed
  streams and the cleanup barrier. A host-local 130/124 terminal after forced
  stop requires confirmed cleanup. Without it, publish the honest unconfirmed
  failure separately; do not invent a successful driver terminal.

## 7. Actual cleanup observation and fd/lease retention

Only an owner-private observation reducer can construct the existing cleanup
DTO for `confirmAndRelease`. Its inputs are authenticated native observations
and local stream/descriptor ownership, never a MethodChannel Boolean, driver
`done`, successful `kill`, fake test receipt or cancelled Future.

| Existing cleanup field | Required actual observation |
| --- | --- |
| `generation` | Exact registered owner/session/generation and pinned lease. Stale observations can settle only their original resources. |
| `processTreeStopped` | Serialized arbiter proves permanent no-spawn, or native reaper proves every owned descendant and driver exited/reaped, with no unresolved child/group identity. |
| `stdinClosed` | Finite-input pump ended and every owned driver-input writer/duplicate closed; no pending producer can reopen it. |
| `stdoutDrained` | Native child stdout EOF plus relay delivery/discard accounting and Java consumer EOF/join; no pending decoder/relay data. |
| `stderrDrained` | Equivalent actual EOF/join for diagnostic stderr, independently of stdout. |
| `fileDescriptorsClosed` | Execution, input, pipe, relay and bootstrap/control owners closed/consumed their exact fd references and pending launch cannot create more. The materializer's retained anchor is explicitly excluded. |

A native final record is sent before its last control fd closes. It therefore
cannot alone assert that every host/control fd has closed. The Kotlin owner
also waits for its exact supervisor Process exit/reap, joins output consumers,
closes its wrappers/control/liveness ends and checks the ownership ledger before
projecting `fileDescriptorsClosed=true`. A deliberately closed read end after
an I/O error is not proof of EOF/drain. Ambiguous close fails confirmation;
never retry a consumed numeric fd that could have been reused.

Only then call `snapshot.confirmAndRelease(sessionId, observedCleanup)`.
The materializer performs its separate inode/tree checks and closes its own
anchor after recorded removal. Distinguish native execution cleanup from storage
reclamation: `RETAINED_TREE_CHANGED`/`RETAINED_CLEANUP_FAILED` do not mean released.
Retain the quarantine handle and report the result; do not fall back to recursive
path deletion, unseal early, release its lease directly or erase another run.

Keep package, verified SDK/assets, snapshot and session-input resources until
actual execution/stream cleanup. Release each resource only through its owner;
an independently retained quarantine must not be advertised as fully reclaimed.
Unconfirmed sessions keep their handles/leases and busy fence under the original
identity. Bound retained-session admission instead of accumulating unbounded
orphans. Late authenticated cleanup can settle that old resource record, never
complete a new UI session or rewrite an already published unconfirmed result.
Preview listeners/watchers/tokens have a further owning teardown barrier under
A5 section 10; this minimum action-run plan does not implement preview handoff.

## 8. Proposed implementation ownership, not edits in this slice

| Future unit | Owner and bounded proposed files |
| --- | --- |
| Pending-session arbiter, frozen launch, observer and bounded output reducer | Next Android owner: new files such as `K/ToolchainNativeSupervisor.kt` and `K/ToolchainSupervisorSession.kt`; focused new Kotlin tests. Names need root approval. |
| Fixed native executable, private control, child setup, pumping, kill/reap/drain | Next native owner: new `android/app/src/main/cpp/qfli_supervisor.cpp` and private support header; focused hosted native subprocess tests. Do not change the frozen snapshot descriptor API. |
| PIE packaging for arm64-v8a/x86_64, extraction and 16 KiB alignment | Root-assigned native/build owner: additive CMake/Gradle/package checks. Prove a real executable and installed path; do not turn the existing shared JNI library into an extension loader. |
| Snapshot/SDK consumer and later UI/channel integration | Next session owner after interface review. Consume existing materializer/discovery boundaries; wire no guessed API now. Core CLI and OHOS remain unchanged. |
| Hosted execution, reusable gate, provenance and release | Root and release owners. This document neither creates a gate workflow nor marks a package available. |

Recommended sequence: review this internal boundary and bootstrap/identity/wait
ordering; implement native ownership plus isolated policy tests; prove native
packaging; integrate the snapshot consumer; then wire app/UI launch and run the
hosted two-APK matrix. Each source/workflow unit requires root-owned PR/CI.
Keep production availability disabled until its runtime gate passes. Rollback
removes that integration without freeing another live session's resources.

## 9. Host-policy tests versus device proof and remaining gate

No validation was run for this document. Existing workflow source is not a run
receipt. `.github/workflows/android-toolchain-host-check.yml` runs hosted JVM
unit tests and APK assembly; `.github/workflows/android-toolchain-snapshot-native-check.yml`
runs Linux descriptor/JNI cases and Android ABI cross-compilation. Neither
workflow source establishes a running Next-UID supervisor or two-APK acceptance.

| Evidence tier | Required coverage and what it cannot prove |
| --- | --- |
| Hosted Kotlin fakes | Delayed starter, cancel-before/after-commit, repeated/stale cancel, fake clock/deadline, busy, early terminal, wrong lease, partial cleanup, bounded consumer, no premature `confirmAndRelease`, retained/quarantine results. Proves policy only. Existing all-true cleanup helpers are not process observations. |
| Hosted Linux native subprocesses | Real binary stdin/EOF, concurrent streams, blocked input, child/grandchild, TERM ignored then KILL, natural exit with surviving child/open pipe, parent loss, exec/setup/control failure, wait identity retention, fd accounting and no-spawn races. Proves the tested Linux implementation, not Android app-domain/SELinux or foreign directory execution. |
| Hosted Android build/static | Both ABI PIE identity, interpreter/dependencies, ELF/ZIP 16 KiB alignment and actual packaged supervisor path. Compilation, filename and `canExecute` do not prove launch. |
| Hosted Android app-origin runtime | Install separate Next/extension test APKs with the same ephemeral current debug signer set. From the actual Next app process execute the candidate extension through this supervisor. Observe Next UID = supervisor/driver UID, distinct extension UID, actual extension native path, resources/dependency loading, page size and real I/O/kill/reap/drain. No adb-shell/run-as substitute. |

The runtime profiles are Gate `:318-328`: x86_64 API 29 with observed 4096-byte
pages, and x86_64 API >=35 with actual 16384-byte pages. Exercise every advertised
action/command required by the generated candidate plan, including exact finite
stdin, output bounds/protocol failures, timeout/cancel at prepare/launch/compile/
run, descendants, late start, stale/repeated stop, disposal and package update/
removal. Observe no remaining owned children, stream EOF and fd-owner completion
before the snapshot is unsealed/removed or SDK/assets leases release. Test an
unconfirmed stop that retains resources and cannot report clean completion.
ARM64 packaging is not ARM64 execution. OHOS/device gaps remain separate.

**Remaining gate:** root must approve and implement the Next-owned native
supervisor and observation reducer, then obtain the exact-source hosted native
and two-APK runtime evidence above. Fix Next/Core/contract pins and generated
per-candidate test source/plan hashes in the gate receipt. Record source SHA,
run ID/attempt, job IDs/conclusions, candidate/test APK hashes, signer sets,
UID/path/page observations and hashed bounded cleanup evidence in Trellis.
The candidate must not be rebuilt as a substitute. Ephemeral debug signatures
are not central-release signing (Gate `:295-307`). The adopted provenance,
attestation and promotion checks remain necessary; this plan supplies no valid
receipt, runtime pass, signing proof or availability approval.

Delivery boundary: only this research file was written. No source, API wiring,
Git write, CI dispatch, local build/test/analyze/format/lint/install/validation,
artifact download or nested agent belongs to this slice.
