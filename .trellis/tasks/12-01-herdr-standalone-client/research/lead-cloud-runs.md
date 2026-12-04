# Hosted candidate evidence

## Current handoff state — 2026-12-02, source-only

**App installer package gate: NOT ACCEPTED** for App
`685f1fbb3689a05e406934f5d807823474e8f675` / Core
`acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`. The required iOS integration job
hit the 25-minute job cap and was cancelled. The Runner never reported a VM
Service URI. A narrow transport repair is under way; it has no source commit,
no App SHA and no run. This section hands over current state. It adds no new
API poll, log download, workflow dispatch or validation result.

| Item | Current fact |
| --- | --- |
| Installer workflow | [46793152177](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46793152177), `completed/cancelled` at `2026-12-02T03:32:52Z`. |
| Required jobs | 17 success, 1 cancelled (iOS integration). Conditional publish job skipped. No other required job failed. |
| Cancelled job | iOS `143162064624`, `03:06:49Z`–`03:32:51Z` (26m02s). Annotation `143162064624` states `The job has exceeded the maximum execution time of 25m0s`; second annotation `The operation was canceled.` at `03:32:02Z`. |
| Integration step | `03:12:34Z`–`03:32:02Z` (19m28s), cancelled. Simulator boot `1m31s` and log-reader preparation `2m52s` both succeeded before it. |
| Last Runner output before the cap | App launch `03:18:15.7613580Z`; `Waiting for VM Service port to be available...` `03:18:19.7164760Z`; Pi 2 source-log sample `03:19:21.593` with no VM Service URI. |
| Passing comparison | Job `142951512142` in run [46730667931](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931) on a different App/Core pair. Device URL `20:53:35.6324860Z`, DDS URI `20:53:37.5151310Z` (2026-12-01 UTC), flow complete `20:53:41.9403150Z`. Pi 2 reports a `0.406s` URI handoff on this job from source logs. |
| Repair ownership | Pi 5 owns the narrow transport repair for the missing URI. Repair scope stays narrow: the URI handoff, not the plugin flow, the packaging matrix or the 25-minute budget. |
| Repair status | Under way. No commit, no push, no new App SHA, no run ID, no hosted result. The 25-minute cap and the earlier cancelled job remain the only terminal evidence. |

Evidence provenance: the Pi 2 sample at `03:19:21.593` is source-log text taken
from the hosted Runner stream, not the `03:32` cancellation echo. Pi 2 reports
`0.406s` for the URI handoff on job `142951512142`. The two absolute lines
recorded here are 1.8826s apart, so `0.406s` comes from different adjacent
source-log lines. This handoff did not reopen the log to enumerate them.

Not established by any current evidence: package acceptance for the
`685f1fbb` / `acf0720a` pair, physical-device behavior, production signing,
remote integration and Android/iOS package installation.

Next gate: Pi 5 repair source, then root push, then the full installer matrix
on one immutable App/Core pair. A repair is accepted only when the required
iOS integration job reports success inside the 25-minute cap and every other
required job stays green on the same SHA.

## Core post-merge terminal gates — main SHA acf0720a

### Narrow transport repair review — read-only, 2026-12-02

No newer helper is saved. The latest pair is committed in `cf75283`, an ancestor
of `685f1fbb`, and `git status` is clean for both paths. Source reviewed:
`tool/ci/watch_ios_vm_service.py` (82 lines,
`a9ca02e55166197665624fc57a7ec1a9dabcea5d462517c8636d4e8772cc4862`) and
`tool/ci/prepare_ios_log_reader.py` (121 lines). Findings, in order of impact on
the current failure:

1. The watcher's internal deadline is 18 minutes from step start. The cancelled
   step started `03:12:34Z`, so the watcher should have stopped at `03:30:34Z`,
   about 1m28s before the `03:32:02Z` cancellation. The watcher had time to
   write `git-ios-vm-wait.log`. The evidence ledger records no dump of that
   file for run `46793152177`, so whether the PID match and capture fired is
   unverified here. Resolving it needs the job log, which root owns.
2. `prepare_ios_log_reader.py` dedupes a single initialization future and
   awaits it before launch, which is the intended ordering fix. Its `_stop()`
   patch resets `_startFuture` without awaiting an in-flight `_startLogging()`.
   A stop that lands before the log process is spawned can leave one
   `simctl spawn log stream` running, and a restart then spawns a second. This
   is a narrow residual race. It does not explain a missing VM Service URI on
   a single start.
3. Restoration deletes `flutter_tools.snapshot` and `flutter_tools.stamp`, so
   the next `flutter` call rebuilds the tool. Apply and restore both pay that
   cost inside the iOS job. The repair must shorten the URI wait. It cannot
   extend timeouts: the step cap is 20 minutes and the job cap is 25 minutes,
   and the job cap binds first because boot and preparation consume 4m23s
   before the test step.
4. Both helpers abort unless `GITHUB_ACTIONS=true` and
   `RUNNER_ENVIRONMENT=github-hosted`. No local execution is possible for them,
   which matches the cloud-only policy. Nothing here was executed.

Review is source-only. It establishes no repair result and no package acceptance.

## Core post-merge terminal gates — main SHA acf0720a

Merge commit `acf0720a4b75f2b27ce800b0f7259be0ae68f0c6` has parents
`b3e5c3f35d985647e281d65bc3474e9ea4e084f7` and Core PR head
`cd2a2d32d031ef664a4d2003cb096fe7cf149c3e`. Post-merge `push` checks on
`main`, exact SHA `acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`, are terminal and
successful:

| Workflow | Run | Result | Job evidence |
| --- | --- | --- | --- |
| `core-check` | [46793028408](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46793028408) | `completed/success`, 7/7 success; updated `2026-12-02T02:29:11Z`. | Main `check` 143160011520; screenshots 143160011107; canonical 143160011583; legacy 143160011469; relocated 143160011397; invalid-Java-root 143160011600; missing-App-root 143160011655. All succeeded; jobs API has no failed steps. |
| `core-consumer-check` | [46793028602](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46793028602) | `completed/success`, 2/2 success; updated `2026-12-02T02:13:38Z`. | Official 143160011346 and OHOS 143160011662 both succeeded. |

The lead independently confirmed `core-check` success after session recovery.
Earlier checks against PR head `cd2a2d32...` are distinct and remain below.

## Current App installer terminal result — head 685f1fbb

Current state is summarised in the handoff section above. The detail below is
the terminally recorded matrix for this pair.

App PR head `685f1fbb3689a05e406934f5d807823474e8f675` used Core
`acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`. Focused workflow
[46793152045](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46793152045)
remains `completed/success`, with both focused jobs successful.

Installer workflow
[46793152177](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46793152177)
ended `completed/cancelled` at `2026-12-02T03:32:52Z`. Its jobs API records
17 required jobs successful and the required iOS integration job cancelled;
the conditional publish job was skipped. The 17 successful required jobs
include both macOS DMG jobs, Android, both Linux packages, both Windows
installers, OHOS, iOS unsigned IPA, Core OHOS verification, Java, Node,
Flutter resolution, the hosted-runner guard and the Windows assistant package.
No other required job failed.

| iOS job | Result | Timing |
| --- | --- | --- |
| `143162064624` / [Studio Git iOS integration](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46793152177/job/143162064624) | `cancelled` | Job `03:06:49Z`–`03:32:51Z` (26m02s), exceeding 25 minutes; workflow terminal at `03:32:52Z`. |
| Step 9 — Boot an iPhone simulator | success | `03:08:10Z`–`03:09:41Z` (1m31s) |
| Step 10 — Prepare the pinned simulator log reader | success | `03:09:42Z`–`03:12:34Z` (2m52s) |
| Step 11 — Run the plugin integration test on the simulator | **cancelled** | `03:12:34Z`–`03:32:02Z` (19m28s) |

The iOS job passed checkout, Core setup, released plugin commit/fixture
identity and native-lock checks before launch. It used Core
`acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`, plugin
`697291a27818612ae9dc53d83d4f99fa5887908e`, an iPhone 16 simulator and iOS
18.5 runtime. The simulator-only log-start workaround was applied at
`03:10:17Z` and restored at `03:32:03Z`.

### Last observed iOS stage and concrete cancellation evidence

The hosted log shows the test loading at `03:13:48.4359500Z`, device probing at
`03:13:20Z`/`03:13:47Z`, and the Runner log stream starting at
`03:18:07.2784490Z`. Flutter launched the app at `03:18:15.7613580Z` and logged
`Waiting for VM Service port to be available...` at `03:18:19.7164760Z`. Pi 2
sampled the same Runner stream at `03:19:21.593` and still found no VM Service
URI. The `03:32` block in that log is the cancellation echo, not later Runner
output. No `VM Service URL`, DDS URI, `qfli-git-flow` stage, test result or `All
tests passed` line followed. The check-run annotation at `2026-12-02T03:32:51Z`
states `The job has exceeded the maximum execution time of 25m0s`; another
failure annotation records `The operation was canceled.` at `03:32:02Z`. Runner
cleanup restored the pinned log reader, collected the system log, uploaded
diagnostics and completed the summary. The optional diagnostic command itself
timed out at `03:32:17.8613140Z` with exit `-9`; this is separate from the
required integration test's cancellation.

### Comparison with the earlier passing iOS run

The historical iOS job `142951512142` in installer run
[46730667931](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931)
passed on its then-pinned App/Core pair. Pi 2 reports the URI handoff on that
pair at `0.406s`: device URL to DDS URI. The absolute lines recorded here are
`20:53:35.6324860Z` and `20:53:37.5151310Z` on 2026-12-01 UTC. Its corresponding
phases were:

| Phase | Earlier passing run | Current run |
| --- | --- | --- |
| Boot simulator | `20:44:58Z`–`20:47:25Z` (2m27s) | `03:08:10Z`–`03:09:41Z` (1m31s), success |
| Prepare log reader | `20:47:26Z`–`20:49:58Z` (2m32s) | `03:09:42Z`–`03:12:34Z` (2m52s), success |
| VM Service | Device URL at `20:53:35.6324860Z`, DDS URI at `20:53:37.5151310Z` (2026-12-01 UTC). Pi 2 reports a `0.406s` URI handoff. | No VM Service URL or DDS URI before cancellation |
| Integration flow | Setup, clone, divergent branch, conflicted merge, merge commit, push, remote verification and `00:04 +1: All tests passed!` by `20:53:41.9403150Z` | No flow-stage output; cancellation at `03:32:02.5973710Z` |

The earlier run completed its integration step in about 3m44s after step start
and its full job in 11m17s. The current job reached app launch and the VM-port
wait but never produced a VM URI or executed the plugin flow to a result. The
historical pass does not establish package acceptance for current App/Core
revisions. No artifact was downloaded, no rerun was dispatched and no local
validation ran.

## Latest App PR package gate — SUCCESS, run 46730667931

**All 18 required installer jobs succeeded.** The single release publication
job was conditionally skipped, not passed. The prior failed package attempts
remain below as historical evidence; this new run does not rewrite them.

| Source / gate | Immutable identity and terminal evidence |
| --- | --- |
| App run head | `4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`, `feat/agent-conversation-ui`, PR #1. |
| Actual App checkout | PR synthetic merge `18b9c301ac6573149545ef62545773514331fd7d`; commit API parents `9b727ecb26fdaba4bcca2a5294e620ad3e971588` and `4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`. |
| Actual Core checkout | `cc67ceafc97cf20df07b4868946a5ff875815e8d`, confirmed by hosted checkout and immutable-source logs. Not Core head `cd2a2d32d031ef664a4d2003cb096fe7cf149c3e`. |
| Java fixture | `60d97c783f29da767fafe503980812101f6aa61f`. |
| Installer | [46730667931](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931), `App installers`, `pull_request`, attempt 1, `completed/success`; created `2026-12-01T19:49:20Z`, terminal API update `2026-12-01T21:58:07Z`. |
| Focused | [46730667926](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667926), `Agent conversation UI`, same head/merge/Core, `pull_request`, attempt 1, `completed/success`; terminal API update `2026-12-01T20:01:25Z`. |

Pi 8 directly read GitHub run, job, job-log, commit/source and artifact metadata
APIs on 2026-12-02. The lead independently read the complete iOS job log. No
workflow was dispatched, retried or cancelled by Pi 8. No artifact archive was
downloaded and no local validation command ran.

### Installer job inventory

All completion times are UTC on 2026-12-01. Run `46730667931` has 19 jobs:
18 `success`, one `skipped`, zero failed or cancelled jobs.

| Job ID | Job | Conclusion | Completed UTC |
| --- | --- | --- | --- |
| 142940834694 | Require GitHub-hosted execution | success | 19:50:31Z |
| 142941624416 | Verify app with OHOS Flutter | success | 20:06:29Z |
| 142941624486 | Verify Node companion on ubuntu-24.04 | success | 20:17:14Z |
| 142941624509 | Verify Node companion on windows-2022 | success | 20:15:18Z |
| 142941624559 | Verify pinned Java foreground receiver | success | 20:00:02Z |
| 142941624566 | Resolve the Flutter stable version | success | 20:05:05Z |
| 142941624716 | Verify core with OHOS Flutter | success | 20:21:58Z |
| 142951512073 | iOS unsigned IPA | success | 20:51:52Z |
| 142951512110 | Linux x64 packages | success | 20:12:46Z |
| 142951512128 | macOS arm64 DMG | success | 20:28:14Z |
| 142951512131 | Windows arm64 installer | success | 20:16:26Z |
| 142951512133 | macOS x86_64 DMG | success | 21:58:07Z |
| 142951512142 | Studio Git iOS integration test | success | 20:54:58Z |
| 142951512272 | Android release APKs | success | 20:32:16Z |
| 142951512316 | Verify and package Windows assistant | success | 20:28:12Z |
| 142951512319 | OHOS unsigned HAP | success | 20:09:50Z |
| 142951512431 | Windows x64 installer | success | 20:31:17Z |
| 142951513588 | Linux arm64 packages | success | 20:15:51Z |
| 143026877275 | Publish verified release or preview | skipped | 21:58:07Z |

Publication is tag-only: the workflow's `publish-release` condition accepts
`refs/tags/v5.0.14`, `refs/tags/v5.0.14-remote.*`, or
`refs/tags/v5.0.14-git.*`. This PR event does not satisfy it. Skipping this job
is intentional and does not fail the required CI gate; no release publication
is established by this run.

### iOS VM discovery and plugin-flow proof

[Job 142951512142](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931/job/142951512142)
ran `2026-12-01T20:43:41Z`–`20:54:58Z`, on GitHub-hosted runner
`GitHub Actions 1000005790`, with Flutter `3.50.0` at
`ab2912035e160d9cad6306df307576da6128ebdb`, released qfli_git plugin
`697291a27818612ae9dc53d83d4f99fa5887908e`, and an iPhone 16 simulator on
`com.apple.CoreSimulator.SimRuntime.iOS-18-5`, UDID
`E60E0F56-3267-4D04-A12E-6645AD9F21FC`.

Exact hosted timestamps below are UTC on 2026-12-01. VM authentication paths
are redacted in this portable record; original URIs remain in the GitHub log.

| Timestamp | Hosted log evidence |
| --- | --- |
| 20:47:42.5289520Z | `simulator_log_start_workaround=applied` |
| 20:53:35.6324860Z | `VM Service URL on device: http://127.0.0.1:52435/<redacted-token>/` |
| 20:53:37.5151310Z | `VM Service uri is available at http://127.0.0.1:52452/<redacted-token>/` |
| 20:53:37.8659520Z | `[qfli-git-flow] setup: ensureInitialized start` |
| 20:53:38.0594150Z | `[qfli-git-flow] setup: ensureInitialized done` |
| 20:53:38.4742180Z | `[qfli-git-flow] stage: clone start` |
| 20:53:38.7658210Z | `[qfli-git-flow] stage: clone done` |
| 20:53:38.9522020Z | `[qfli-git-flow] stage: diverged branch created` |
| 20:53:38.9641090Z | `[qfli-git-flow] stage: merge done with conflicts` |
| 20:53:38.9750480Z | `[qfli-git-flow] stage: merge commit done` |
| 20:53:38.9996030Z | `[qfli-git-flow] stage: push start` |
| 20:53:39.0097480Z | `[qfli-git-flow] stage: push done` |
| 20:53:39.0225200Z | `[qfli-git-flow] stage: remote verified` |
| 20:53:41.9403150Z | `00:04 +1: All tests passed!` |
| 20:53:41.9633690Z | `test package returned with exit code 0` |
| 20:53:43.1798110Z | `simulator_log_start_workaround=restored` |

This is successful simulator execution of `integration_test/flow_test.dart`,
not just simulator boot, a build, or a syntax-only check. The test exercised
clone, branch divergence, conflicted merge, merge commit, push and verification
of the fixture remote. It does not establish physical-device behavior, all
runtime versions, or operation without the recorded tool workaround.

The original simulator source SHA-256 is
`8fd87b3480cd84dbed924eb1e067b04466e53282cea5959dc7e17895ab3a4a55`; the
applied source SHA-256 is
`584df6beb84e0289098adb2206ed624533b2523258e63b4ff6d49f1f4575568d`.
Restoration logged the original hash and `simulator_log_start_workaround=restored`.
Diagnostics upload succeeded: artifact `15537388528`,
`git-ios-integration-46730667931`, 122,231 bytes, created
`2026-12-01T20:54:06Z`, expires `2026-12-15T20:54:05Z`, digest
`sha256:7ed9938a59c30e1ba31122105abbe326a38407c04895d5b2e490e16ec34db60c`.

### Focused correctness and negative-control proof

Both focused jobs succeeded on run `46730667926`:

- `142940828929`, local conversation regressions, completed
  `2026-12-01T20:01:24Z`. Its immutable-source log says
  `app_sha=18b9c301ac6573149545ef62545773514331fd7d`,
  `core_sha=cc67ceafc97cf20df07b4868946a5ff875815e8d`,
  `java_sha=60d97c783f29da767fafe503980812101f6aa61f`.
  Formatting: `Formatted 74 files (0 changed) in 0.44 seconds.` Import boundary
  and analysis passed. Analysis reported 50 info-level lints under
  `--no-fatal-infos`; it is not a zero-diagnostic claim. Tests ended at
  `20:01:13.4362455Z` with `00:45 +691: All tests passed!` Workflow syntax:
  `77 bash run blocks parsed, 3 skipped, 0 failed`; both simulator diagnostic
  Python heredocs compiled and both App helper invocation paths were verified.
- `142940828291`, pinned iOS simulator log-start regression, completed
  `2026-12-01T19:56:06Z`. The pinned Flutter simulator source and ordering test
  analysis reported `No issues found!`, then 53 tests passed. Restoration
  passed. The final negative-control step ran the ordering test against the
  original source and required its failure. It logged `Expected: false`,
  `Actual: <true>`, and `qfli launch preceded log initialization`. That expected
  inner test failure is a successful defect-detection check, not a failed job.

Focused artifact `15534651705`,
`agent-ui-verification-18b9c301ac6573149545ef62545773514331fd7d`, is 19,247
bytes, created `2026-12-01T20:01:15Z`, expires `2026-12-15T20:01:13Z`,
digest `sha256:de83f38418b5f98212509aa764ff768002350f4eaa3ce6b12e28adcf80c7ec7a`.

The installer API lists 19 unexpired artifacts, all associated with run head
`4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`. The full names, IDs, byte sizes,
digests and expiries are recorded in [cloud-validation.md](cloud-validation.md).
In particular, unsigned iOS package artifact `15538983294`,
`qflistudio-5.0.14-ios-arm64`, is 18,246,671 bytes, created
`2026-12-01T20:51:22Z`, expires `2026-12-15T20:51:19Z`, digest
`sha256:0036b51877dba24a70a89fce517d4b62ddc33e0a6118d61946a7849f82da9aab`.
Artifact API digests identify GitHub artifact archives; no individual package
file checksum was independently read from an archive or inferred from them.

Signing limits remain explicit: Android uses CI debug signing, Windows is
unsigned, macOS is ad-hoc signed and not notarized, iOS/OHOS require owner
signing, and no physical-device acceptance or deferred remote-wave acceptance
is established. All artifacts remain on GitHub.

## Historical terminal package checkpoint — run 46679263746

**Installer/package acceptance: FAILED/BLOCKED** for App
`de9fba430f529b4e06f74375b5c033a597027a64` / Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

The exact-pair installer run [46679263746](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46679263746)
was dispatched once. Seventeen jobs completed successfully, including both
macOS jobs. The sole failing required job was iOS `142756103630`, whose
simulator integration timed out before producing a VM Service URI. The prior
SDK-matched runtime repair was therefore insufficient. This run is not package
acceptance.

The lead owns the next source-only repair: a simulator log-start workaround
plus a hosted ordering regression. It is pending a new App SHA and has no
hosted result yet. Do not conflate that future candidate with this terminal
failure or with the focused syntax/regression PASS below. Signing,
physical-device performance and the deferred remote wave remain unverified.

## Historical focused validation — terminal PASS

App `de9fba430f529b4e06f74375b5c033a597027a64` pins Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`. Focused run
[46676719395](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46676719395),
job `142746516488`, completed **success** at `2026-12-01T15:17:44Z`.

- `Check installer workflow Bash and Python syntax` passed. The hosted log
  shows `PyYAML==6.0.2` installed, invokes
  `python3 tool/ci/check_run_blocks.py .github/workflows/app-installers.yml`,
  and reports `75 bash run blocks parsed, 3 skipped, 0 failed`. It then prints
  `compiled Boot an iPhone simulator` and
  `compiled Collect the Runner system log`; these are the two quoted `PY`
  heredoc bodies in the `git-ios-integration` job. The check compiles these
  bodies only; it does not execute them.
- Formatting passed: `Formatted 74 files (0 changed) in 0.41 seconds.`
- Regression step passed: terminal log line `00:43 +691: All tests passed!`
- Analysis, import-boundary, setup, source-pair recording, artifact retention,
  and all post-job cleanup steps passed. Job conclusion is success.
- Artifact `15504225665` (`agent-ui-verification-de9fba430f529b4e06f74375b5c033a597027a64`)
  has size 19,365 bytes and digest
  `sha256:9b3db55b21180a6662b96d4baf5e567f419fb23502d2cad419e6c46aa5d113de`.
  GitHub API metadata gives expiry `2026-12-15T15:17:37Z`. It remains on
  GitHub; no download was made.
- The installer run `46679263746` was dispatched once for this exact candidate.
  Its terminal failure is recorded above; Pi 8 did not dispatch or poll it.

The separate historical package failure for App `2c1275c421450fc154d58acea3f146624a2c9810`
remains failed/blocked as recorded below. This newer focused PASS does not
rewrite or repair that older immutable pair's installer result.

## Historical terminal package checkpoint — 2026-12-01 14:35:49 UTC observation

**Installer/package acceptance: FAILED/BLOCKED** for App
`2c1275c421450fc154d58acea3f146624a2c9810` / Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

The lead API confirmed run `46656500538` attempt 2 completed with
`failure` at `2026-12-01T14:30:17Z`. Pi5's
`research/local-cloud-receipt.json` records the terminal observation at
`2026-12-01T14:35:49.2360390Z`; that later observation time is not a new run.

- Fifteen successful jobs were reused and remain preserved as successful
  workflow results, not fresh retry executions.
- iOS retry `142692130489` completed with `failure` at `14:30:16Z`. The
  integration step reproduced the same post-launch VM Service wait and then
  timed out. No deeper application/plugin root cause is inferred.
- macOS retries `142692130026` (arm64) and `142692130340` (x86_64) completed
  cancelled at `14:10:35Z`, with no runner and zero steps. This is hosted
  runner acquisition/capacity failure, not a pass and not a source/build/
  signing conclusion.
- The non-required publish job was skipped. Pi6's workflow-only repair has no
  accepted hosted result and does not alter this terminal pair status.

Correctness remains accepted separately: Core check `46654460206`, Core
consumers `46654460207`, and focused App run `46656458358` passed on this exact
pair. Physical-device performance, production signing and the deferred remote
wave remain unverified. No installer artifact was downloaded.

## Historical package snapshots

The following material is retained as historical evidence. Its earlier queued,
in-progress, or 14:17 UTC nonterminal descriptions do not override the
terminal checkpoint above.



Core source: 263642506cdba3938164de44be498bff6814dc71.
Commit: feat(agent-ui): share conversation timeline and cache local sessions.
Branch: feat/agent-conversation-ui.

This candidate contains the reusable conversation models/controller/widgets,
neutral workspace UI, built-in chat/vibe adaptation and session store optimization.
Four new suites cover controller, widgets, facade persistence and store tails.
The local harness reader, independent entry and Herdr integration are still in
progress and are not part of this first commit. This is not final acceptance.

- core-check run 46631716813: failure. Main check and three full-suite path
  variants failed; screenshots and missing/invalid-root checks succeeded.
- core-consumer-check run 46631717125: success. Official and OHOS consumers
  both succeeded on the exact foundation Core revision.
- Focused App SHA: 7d300fa64e1e1dadb2685762ab65d85b8f32b1fd.
- Focused App run 46631916718: failure, 508 tests passed and four failed.
  The import boundary and Core analysis succeeded. Formatting required changes.

The focused failures concern old tool labels/failure detail, tool status key,
and automatic earlier-page loading. The complete Core suite also found old
thinking/file-card selectors in existing integration tests. Owners are repairing
actual regressions and adapting explicit expansion assertions to intentional
collapsed detail; no assertions may simply be deleted to make a gate pass.

The lead read the formatting diff from the hosted job log and applied it to
16 unchanged foundation source/test files. The source patch remains outside
the repository under the approved Temp root. No build artifact was fetched.
This repair and remaining local reader integration require a new exact run.

Metadata inspection of the active Herdr workspace confirmed two real bindings:
Pi uses agent=pi, kind=path, source=herdr:pi and an absolute JSONL path; Codex
uses agent=codex, kind=id, source=herdr:codex and its exact session UUID. The
first exact-source factory accepted only synthetic file-kind bindings and
would have fallen back to terminals for both. Pi 1 owns exact source resolution,
Pi 7 integrates the resolved file path while retaining the original tuple, and
Pi 8 adds cloud regressions. No cwd/title/latest-log matching is permitted.

No local formatter, analyzer, test, build or dependency command was executed.

## Foundation repair candidate

Core source: b43c530a19a6411a28e8187a35401bfb1a73f27d.
Commit: fix(agent-ui): preserve tool status and expanded conversation actions.
This includes the hosted formatting patch, visible provider tool labels and
status, and existing regression updates that explicitly expand lazy details.
The paging test reaches the real minimum instead of relying on a fixed drag.
No production scroll behavior changed. The focused workflow now includes the
file-card, reasoning and narrow-editor tests that failed in the complete suite.
The reader/Herdr/standalone integration is still separate and uncommitted.
New hosted runs are required; first-candidate consumer success is not acceptance
of this repair or the in-progress integration.

App source: 95a16714c7ad2f613058ee937cded293ad18f0ab.
- core-check: 46636702673, initially in progress.
- core-consumer-check: 46636702685, initially in progress.
- Focused Agent conversation UI: 46636845692, initially in progress.
Cloud formatting diffs may be read as source text from logs and applied locally.
Build artifacts, SDKs and caches stay on GitHub. Device latency and signing
acceptance remain unverified.

Terminal results for the repair pair:
- Focused run 46636845692 passed its regression suite and import boundary.
  Formatting and analysis failed. The three analyzer warnings were direct
  protected hasListeners accesses in thinking_bubble_test.dart.
- Core run 46636702673 passed its main test step, screenshots and negative
  fixture-root checks. Formatting and analysis failed; analysis also stopped
  the three complete-suite fixture-path jobs.
- Consumer run 46636702685 passed both official and OHOS jobs.

Core source 52a64fd2fb6275f74c03ce8fee147acf272e8b91 applies the six-file
formatting diff emitted by focused run 46636845692 and uses a test notifier
subclass to expose listener presence without protected-member violations.
No local formatter or validation command was run. The integration remains
uncommitted while reader owners finish source and branch handling.

App source 63d1c71736e32d5e886aa01d0007f78a7929202d pins that repair.
- Focused run 46638451194: in progress; formatting, import boundary and
  analysis passed at the first inspection. Regression step still running.
- Core check 46638292472: in progress with no failed steps at that inspection.
- Core consumers 46638292095: in progress.

Subsequent terminal results: focused run 46638451194 succeeded, including
formatting, analysis, import boundary and regressions. Consumer run 46638292095
succeeded for both official and OHOS. These are foundation-only results.

Read-only integration review found follower visibility races before owner
handoff: resume during an old poll must preserve the scheduling lane, and a
hidden legacy read must not advance its accepted file stamp without delivery.
Pi 5 owns the repairs and associated regression source. The exact leased
reader separately preserves its in-flight final batch while hidden.

## Full local integration checkpoint

Core 6cfc76475280c6b38afcd52a67f83c5b54af8afd is committed and pushed.
Core consumers 46643297558 succeeded. Core check 46643297402 found a missing
test wrapper in live_log_follower_test.dart, a nullable ownership-key access in
hub_session_view.dart and one unused import in workbench_local_session_view.dart.
The positive portability rows failed analysis; screenshots failed compilation.
The main job was still running when these findings were recorded. Lead repaired
the source findings without local execution. New exact hosted checks are required.

The earlier foundation Core check 46638292472 ended in failure only in the
relocated workspace-session regression. Pi 1 is reviewing the stale saved owner
list; this is not classified as harmless or accepted.

Read-only engine review identified same-size rewrites outside the fixed samples.
Lead adds same-size stat invalidation for live/history cursors, fresh stat checks,
and fence checks before the unchanged shortcut. Pi 8 owns matching regressions.
The bounded reader supports append-only logs; portable stat plus byte sampling
cannot guarantee detection of an arbitrary rewrite preserving all observed
metadata and sampled bytes. No whole-log polling or local validation is used.

The integration main job also reported four legacy parser/host expectations
where recognized Pi session metadata or Claude title summaries preceded real
messages. Lead restored their metadata-only behavior while retaining unknown
event preservation. Existing exact role/timestamp/first-message assertions stay.
Six legacy Herdr tests timed out in open(). Pi 6 traced the completion callback
returning the same wrapper Future from Map.remove, repaired it with a void block,
and added concurrent-open and retry coverage. The 15 exact-view cases passed in
that job; they bypass the legacy opening map. No terminal behavior was weakened.

Pi 1 replaced the workspace regression's fixed wall-clock polling with the
existing WorkspaceStore.settle completion signal. Both disk and memory owner
assertions are unchanged. This repairs the synchronization defect; the next
hosted full-suite results must establish whether it resolves the recorded failure.

Repair Core b82843380865b16b226898f6a8f8a778eb51b68f is pushed with these fixes.
The App setup, installer and focused workflow pins all use this immutable SHA.
Both formatting workflows now emit their source diff even if another source
file fails parsing, while still failing that gate. No local formatter runs.
The next App push triggers the complete focused integration suite, including
the newly committed local, Herdr, workspace and standalone session tests.

App repair e413932fd916ad65c21b05c07507141fc243de52 pins that Core revision.
- Focused App: 46646187169, in progress at dispatch inspection.
- Core check: 46646096031, in progress at dispatch inspection.
- Core consumers: 46646096171, in progress at dispatch inspection.

The prior Core check 46643297402 concluded cancelled after the repair push
superseded it. Its recorded failures remain evidence; it is not a passing run.

## Integration runtime repair checkpoint

On b828433, analysis and the import boundary passed. Consumer run 46646096171
passed both jobs. Focused run 46646187169 reached 631 passed / 11 failed by
1m15s, then remained on the independent lease polling widget test. Lead cancelled
it after ten minutes to retrieve the log. Core run 46646096031 showed the same
lease test reaching a ten-minute timeout; lead cancelled its remaining work.
Neither cancelled run is acceptance. The screenshot job also found a predicate
still expecting ChatMessageTile instead of the shared event tile.

Lead applied the 31-file formatting source patch emitted by the focused job.
No formatter was run locally. Pi 2 owns stale standalone-entry and screenshot
test fixtures, Pi 5 owns follower delivery synchronization, and Pi 8 owns the
stalled lease fixture investigation. Production repairs require concrete source
evidence; assertions for ownership, independent views and delivery stay intact.

Hosted consumer artifact metadata for b828433 (nothing downloaded):
- Official: 15486549137, SHA-256
  1fe58875d79a6bb76f959017e12d93d9f2bb4f77b02fa0b559733f767369aff8.
- OHOS: 15488090840, SHA-256
  cd88eb9081a5053c05f6049f3301fa743f8411a9339ff604c3432d4fe7e33f6e.

Lead completed the private independent-view fixture and updated desktop entry
tests to assert no project registration/editor, exact view ownership and safe
hub replacement. Screenshot and local-title predicates follow the shared row
and nested header contracts. Follower tests wait for asynchronous delivery
before sampling counts. Existing behavior assertions remain in place.

The next candidate temporarily prints lease test phases and gives those two
tests a 45-second timeout. The focused regression step has an eight-minute cap.
These diagnostics are not acceptance and must be removed after the hosted
failure location is established. No production lease change is made in this
candidate. All local activity was source, text, Git or Herdr coordination.

## Lease cleanup diagnosis

App fff1631b4c5d0ac7b3c95a7523e3bd195090987e pins Core
d1c53da266207d64434cc7c510e8f87d039be5a1. Focused run 46651595697,
job 142656955699, finished with 675 passed and two failed. All eleven prior
fixture failures are resolved in this run. Analysis and import boundary pass;
formatting still fails. Both failures are the instrumented lease tests, each
timing out after 45 seconds during final cleanup.

The independent test completed polling, hide/resume, first detach and both
subscription cancellations. Its last marker is the final second detach at
13:00:21Z. The lease detach method contains no await and never waits for stream
close. Source review traced cleanup across an SDK root-zone cancellation
completion and a fake-zone async detach. Lead moved each final cancel/detach
sequence into tester.runAsync and removed all diagnostic prints. Poll counts,
independence and final-output assertions remain unchanged. No production
reader or lease behavior changed. Core cb392295025c67aafb686b3145a78f4c5d9ea75b
contains the repair and the runner's formatting patch; hosted proof is pending.

Core d1c53da consumers run 46651448551 passed both jobs. Core check
46651448332 passed screenshots and both negative root-contract rows before
the next candidate superseded its still-running complete suites. A cancelled
or superseded job is not acceptance. No artifacts were downloaded.

## Focused gate green; full-suite fixture follow-up

Core cb392295025c67aafb686b3145a78f4c5d9ea75b with App
4fdafc246d0bf852985518083fa178c37c88b9a0 passed focused run 46653141424,
job 142662378193: formatting, import boundary, analysis and all selected tests.
The two lease cleanup regressions no longer stall. Core consumers 46653037735
also passed. Full Core run 46653037646 still requires final acceptance.

The previous relocated full-suite job exposed a separate R4 retained-workbench
fixture with no independent-view capability (detach expected 1, actual 0).
Lead updated its private host, asserted the actual HubChatView handle and null
shared activeHandle, and retained editor identity/project switching/detach/stop
assertions. The workspace shrink fixture also remained active for minutes.
Its runAsync(settle) waits on continuations already queued in fake time, which
saved-workspaces.md explicitly forbids. Lead now observes the same settle
completion signal while alternating bounded frame pumps and real IO turns,
following main_workspace_actions_test.dart. It fails explicitly if the queue
does not complete; exact persisted and in-memory owner assertions are unchanged.

Core cc67ceafc97cf20df07b4868946a5ff875815e8d contains these two test repairs.
The focused App workflow includes both suites to expose their result sooner.
No production behavior changed and no local validation ran. New exact gates
remain required before packaging or integration acceptance.

## Local correctness accepted for packaging

Focused App 46654572319 passed all 691 tests, formatting (74 files, zero changes),
analysis and import boundary on App ff1b84babe22b46b3b3220b64b5c2bb816acc643
and Core cc67ceafc97cf20df07b4868946a5ff875815e8d. Core check 46654460206
passed all seven jobs, including complete main/legacy/canonical/relocated suites,
screenshots and both negative fixture-root contracts. Core consumers 46654460207
passed official and OHOS jobs. Artifact IDs/digests are in cloud-validation.md.

The following App commit changes only durable evidence. Its Core pin remains
cc67ceafc97cf20df07b4868946a5ff875815e8d. Lead will dispatch App installers on
that final App revision and record the exact run before integration acceptance.
No main merge, release tag, publication, cleanup or device acceptance is implied.

## Final exact-pair correctness and package gate

App `2c1275c421450fc154d58acea3f146624a2c9810` pins Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

- Core check [46654460206](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460206): **success**, seven of seven jobs.
- Core consumers [46654460207](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460207): **success**, official and OHOS.
- Focused App [46656458358](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656458358), job `142674162796`: **success**. Formatting passed with 74 Dart files and zero changes. Import boundary and analysis passed. All 691 tests passed.

Installer run [46656500538](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538) uses that exact App/Core pair.

Attempt 1 ended incomplete. Fifteen required jobs passed. macOS jobs
`142674492300` and `142674492388` were cancelled without runner acquisition;
both had no runner name and no execution steps. iOS job `142674492215` booted
the simulator, ran its plugin integration test for about 20 minutes, then the
step failed and the enclosing job ended cancelled. This is not a package pass.

Attempt 2 was already submitted as GitHub's failed-job rerun. At the latest
single API snapshot, 15 jobs had succeeded. iOS job `142692130489` was still in
progress on a runner. macOS jobs `142692130026` and `142692130340` had ended
cancelled without runner acquisition. The run endpoint still showed queued at
that same snapshot. No additional polling or dispatch was done here, so the
attempt-2 terminal conclusion remains unknown.

Package acceptance is **pending** the required iOS integration and both macOS
DMG jobs passing on the exact pair. Preserve the failed first-attempt history.
Do not substitute platforms or infer a result from an in-progress run. All
artifacts remain on GitHub. No artifact archives were downloaded. Physical
device latency and production-signing acceptance remain unverified. Remote
integration remains deferred.
