# Local conversation cloud validation candidate

## Core post-merge PR check update — head cd2a2d32

Lead reports Core PR head `cd2a2d32d031ef664a4d2003cb096fe7cf149c3e` after
main integration. Both checks were pending at the lead's handoff. At Pi 8's
subsequent GitHub API read, Core check run
[46788671094](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46788671094)
was not terminal: the run endpoint said `queued`, while its `check` and
canonical interop jobs were `in_progress` and five other jobs were queued.
Core consumer run
[46788671089](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46788671089)
completed success with both official and OHOS jobs successful. Both runs use
Core head `cd2a2d32d031ef664a4d2003cb096fe7cf149c3e`. The lead reports an
initial TLS push failure was retried successfully; the transport retry is not
a CI result. These Core-head checks do not change the exact Core SHA recorded
for the App installer/focused runs below.

## Latest PR package and focused validation — run 46730667931

**Installer/package workflow: SUCCESS** for PR #1, App head
`4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`, pinned Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`. GitHub run
[46730667931](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931)
was a `pull_request` event on `feat/agent-conversation-ui`, attempt 1, created
`2026-12-01T19:49:20Z`. The terminal run API reports `completed/success`,
updated `2026-12-01T21:58:07Z`, with 18 successful required jobs and one
skipped job. Pi 8 read the run/job/log/artifact APIs on 2026-12-02; the lead
independently read the complete iOS job log. The skipped job is the
conditional `Publish verified release or preview` job, which only runs for
versioned release/preview tags. The workflow produced packages and verification
artifacts; it did not publish a release.

GitHub's PR workflow checked out synthetic merge commit
`18b9c301ac6573149545ef62545773514331fd7d`, whose parents are base
`9b727ecb26fdaba4bcca2a5294e620ad3e971588` and PR head
`4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`. The tested Core checkout was
`cc67ceafc97cf20df07b4868946a5ff875815e8d`; the iOS integration also pinned
Flutter `3.50.0` / `ab2912035e160d9cad6306df307576da6128ebdb`, Java fixture
`60d97c783f29da767fafe503980812101f6aa61f`, and qfli_git plugin
`697291a27818612ae9dc53d83d4f99fa5887908e`.

All 18 required installer jobs concluded success: hosted-runner guard, App
OHOS verification, Node companion on Ubuntu and Windows, Java foreground
receiver, Flutter stable resolution, Core OHOS verification, iOS unsigned IPA,
Linux x64 and arm64 packages, macOS arm64 and x86_64 DMGs, Windows arm64 and
x64 installers, Studio Git iOS integration, Android release APKs, Windows
assistant package, and OHOS unsigned HAP. The release/publish job concluded
`skipped`, not success.

The iOS integration job
[142951512142](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931/job/142951512142)
completed success on an iPhone 16 simulator using iOS 18.5 runtime
`com.apple.CoreSimulator.SimRuntime.iOS-18-5` (UDID
`E60E0F56-3267-4D04-A12E-6645AD9F21FC`). Job API timestamps are
`2026-12-01T20:43:41Z` to `2026-12-01T20:54:58Z`. The following hosted log
lines establish VM discovery and real flow completion. All times are UTC on
2026-12-01; URI authentication paths are redacted here and remain in the
original GitHub job log.

| Log time | Evidence |
| --- | --- |
| 20:53:35.6324860Z | `VM Service URL on device: http://127.0.0.1:52435/<redacted-token>/` |
| 20:53:37.5151310Z | `VM Service uri is available at http://127.0.0.1:52452/<redacted-token>/` |
| 20:53:37.8659520Z | `[qfli-git-flow] setup: ensureInitialized start` |
| 20:53:38.0594150Z | `[qfli-git-flow] setup: ensureInitialized done` |
| 20:53:38.7658210Z | `[qfli-git-flow] stage: clone done` |
| 20:53:38.9522020Z | `[qfli-git-flow] stage: diverged branch created` |
| 20:53:38.9641090Z | `[qfli-git-flow] stage: merge done with conflicts` |
| 20:53:38.9750480Z | `[qfli-git-flow] stage: merge commit done` |
| 20:53:39.0097480Z | `[qfli-git-flow] stage: push done` |
| 20:53:39.0225200Z | `[qfli-git-flow] stage: remote verified` |
| 20:53:41.9403150Z | `00:04 +1: All tests passed!` |
| 20:53:41.9633690Z | `test package returned with exit code 0` |
| 20:53:43.1798110Z | `simulator_log_start_workaround=restored` |

The simulator-only Flutter tool workaround was applied before launch and
restored after the test. This run clears the previously observed VM Service
wait for this recorded SDK/runtime/tool-correction combination; it is not
proof that unpatched upstream Flutter or every simulator runtime is fixed.
The iOS job uploaded diagnostics,
artifact `15537388528`, `git-ios-integration-46730667931`, 122,231 bytes,
`sha256:7ed9938a59c30e1ba31122105abbe326a38407c04895d5b2e490e16ec34db60c`,
expiring `2026-12-15T20:54:05Z`.

Focused App workflow [46730667926](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667926)
was also a `pull_request` event on App head `4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`,
attempt 1. Its run API reports `completed/success`, updated
`2026-12-01T20:01:25Z`, with both jobs successful:

- `142940828291` — pinned iOS simulator log-start regression. The workflow
  analyzed the simulator source with `No issues found!`, passed 53 simulator
  and ordering tests, restored the pinned source, and proved the ordering test
  rejects the original unpatched source. That intentional negative-control test
  emitted a test failure as expected; its enclosing verification step passed.
- `142940828929` — local conversation regressions. The log recorded App merge
  SHA `18b9c301ac6573149545ef62545773514331fd7d`, Core SHA
  `cc67ceafc97cf20df07b4868946a5ff875815e8d`, Java SHA
  `60d97c783f29da767fafe503980812101f6aa61f`, and run ID `46730667926`.
  Formatting passed: 74 files, zero changes. The import boundary and Core
  analysis steps passed; analysis reported 50 info-level lints under the
  configured no-fatal-infos policy. All 691 regression tests passed. Installer
  workflow parsing reported 77 Bash run blocks parsed, 3 skipped, 0 failed.

Focused artifact `15534651705`,
`agent-ui-verification-18b9c301ac6573149545ef62545773514331fd7d`, is 19,247
bytes with `sha256:de83f38418b5f98212509aa764ff768002350f4eaa3ce6b12e28adcf80c7ec7a`;
GitHub lists expiry `2026-12-15T20:01:13Z`.

Installer artifact metadata (GitHub API only; no archive downloads). Digests
identify the GitHub artifact archives, not individual package-file checksums:

| Artifact ID | Name | Size (bytes) | SHA-256 | Expires UTC |
| --- | --- | ---: | --- | --- |
| 15544442040 | `qflistudio-5.0.14-macos-x86_64` | 22989595 | `854545c4c4f7bde2195a4a3423ca72205a310248ef3d7fbd4b7679bb63dfdcba` | 2026-12-15T21:57:28Z |
| 15538983294 | `qflistudio-5.0.14-ios-arm64` | 18246671 | `0036b51877dba24a70a89fce517d4b62ddc33e0a6118d61946a7849f82da9aab` | 2026-12-15T20:51:19Z |
| 15537388528 | `git-ios-integration-46730667931` | 122231 | `7ed9938a59c30e1ba31122105abbe326a38407c04895d5b2e490e16ec34db60c` | 2026-12-15T20:54:05Z |
| 15537345006 | `qfli-remote-assistant-5.0.14-windows-x64` | 186360174 | `400a1cf38c815812608e643d8207737f1cf059ba9edbec097a1f7e050d91563b` | 2026-12-15T20:26:58Z |
| 15537021600 | `qflistudio-5.0.14-android-armeabi-v7a` | 17722114 | `0c96d5b0e879447ea23cda2dd5831a6ddf3a2144dcfa91ea8415cffbed6eb597` | 2026-12-15T20:31:46Z |
| 15536836802 | `qflistudio-5.0.14-android-x86_64` | 18123634 | `1e5956ed0d96b5f9e333e45301ef7bcbbd0c51b14075b0fa0db07bc2a2689a33` | 2026-12-15T20:31:44Z |
| 15536796199 | `verification-windows-assistant` | 2244 | `ae7c72ab3a85b85bb88606c8cdd65e3758b635214a7f05a3292125cf43fedd48` | 2026-12-15T20:27:17Z |
| 15536672529 | `qflistudio-5.0.14-macos-arm64` | 21812706 | `2f3f36160ee4ec9a29e4ca5eac0cbeb57ffc8bd3a8b0502e3b6a53d59f403b16` | 2026-12-15T20:27:36Z |
| 15536299601 | `qflistudio-5.0.14-android-arm64-v8a` | 17993014 | `9f93402eea5203ca0229afaa9961aae118ef365ac061694c5176c5f645bf0b32` | 2026-12-15T20:31:48Z |
| 15536103580 | `qflistudio-5.0.14-windows-x64` | 36801950 | `431658953821521ff9477fec91edda5f04ccfce8a2a107e6a49c4059fa73fe9e` | 2026-12-15T20:30:20Z |
| 15535792573 | `verification-flutter-core` | 220466 | `6868642d2d38ecf727680c7949a272bb53b5557449f4b4fd5808ccfedc8cfb79` | 2026-12-15T20:21:49Z |
| 15535790791 | `qflistudio-5.0.14-ohos-arm64` | 20333278 | `cdd2da1d9a95782d3c09838e31fd8c85c392a0eea08c7a284eb533f2d6c647ff` | 2026-12-15T20:09:44Z |
| 15535776875 | `verification-companion-ubuntu-24.04` | 8035 | `abcb448ea2727f7eee16769a7533352f1e4814bd9aa0b59a925334284e46468e` | 2026-12-15T20:17:05Z |
| 15535216808 | `qflistudio-5.0.14-windows-arm64` | 35450101 | `014b53765a277ffd59824cdae6e0ebd4b1c1d3c432bd3fdbf29b5e4ebce9a118` | 2026-12-15T20:15:41Z |
| 15534807701 | `verification-flutter-app` | 2268 | `5ecc229508fcdd91ef817693ef343a249102b18a3bf68a109a4b47ee79a2d37c` | 2026-12-15T20:06:20Z |
| 15534794804 | `verification-companion-windows-2022` | 7647 | `5d9273426d1d119ac905d089bd37a4da4b5017d91b05d3b8ae5ef4f302db1a66` | 2026-12-15T20:15:13Z |
| 15534522698 | `qflistudio-5.0.14-linux-arm64` | 32527332 | `41f38903b7e44cc5f45402a05d88a128b1dd5843c08e91ce78a1622df4f3054c` | 2026-12-15T20:15:40Z |
| 15533706877 | `verification-java-interop` | 801 | `82957081749c98144d69f96a8758e381a29028297d57694f945c554b47ac684f` | 2026-12-15T19:59:59Z |
| 15533509036 | `qflistudio-5.0.14-linux-x64` | 33245380 | `5a9a96d41d1ab0109dbe245ced71660ff4280cf2cfaea5b6a49b23aaf0f26610` | 2026-12-15T20:12:22Z |

All package artifacts remain on GitHub. No artifact archive was downloaded.
Build success does not establish production signing: Android uses a CI debug
key, Windows packages are unsigned, macOS DMGs are ad-hoc signed and not
notarized, and iOS/OHOS packages require owner signing. Physical-device
acceptance is not established. This successful run is a different immutable
App candidate from the failed installer run `46679263746` recorded below; that
failure remains historical and unchanged.

## Historical terminal package checkpoint — run 46679263746

**Installer/package acceptance: FAILED/BLOCKED** for App
`de9fba430f529b4e06f74375b5c033a597027a64` / Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

The terminal installer run [46679263746](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46679263746)
was dispatched once for this exact pair. Seventeen jobs succeeded, including
both macOS package jobs. The sole failing required job was iOS
`142756103630`: its simulator integration timed out before a VM Service URI
was produced. This is a terminal package failure, not package acceptance.

The prior SDK-matched simulator-runtime repair was insufficient to recover the
iOS integration. The lead now owns a source-only simulator log-start
workaround and a hosted ordering regression. That repair is pending a new App
SHA and has no accepted hosted result in this checkpoint. The successful
focused run below remains separate from this package failure. Signing,
physical-device performance and the deferred remote wave remain unverified.

## Historical focused validation — terminal PASS

App `de9fba430f529b4e06f74375b5c033a597027a64` pins Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`. Focused workflow
[46676719395](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46676719395),
job `142746516488`, completed **success** at `2026-12-01T15:17:44Z`.

- `Check installer workflow Bash and Python syntax`: **success**. The hosted
  step installed `PyYAML==6.0.2`, ran
  `tool/ci/check_run_blocks.py .github/workflows/app-installers.yml`, and
  reported `75 bash run blocks parsed, 3 skipped, 0 failed`. The two expected
  `git-ios-integration` blocks, `Boot an iPhone simulator` and
  `Collect the Runner system log`, each emitted `compiled <step name>`.
  This statically compiled both quoted `PY` heredoc bodies; it did not run the
  simulator or diagnostic snippets.
- `Check all Dart formatting changed by this task`: **success**; log reports
  `Formatted 74 files (0 changed) in 0.41 seconds.`
- `Run local Agent regression suites`: **success**; log ends
  `00:43 +691: All tests passed!`
- GitHub artifact `15504225665`,
  `agent-ui-verification-de9fba430f529b4e06f74375b5c033a597027a64`, is
  19,365 bytes with digest
  `sha256:9b3db55b21180a6662b96d4baf5e567f419fb23502d2cad419e6c46aa5d113de`;
  API metadata lists expiry `2026-12-15T15:17:37Z`. It remains on GitHub and
  was not downloaded.
- At an earlier checkpoint, the lead reported run `46679263746` queued for this
  exact App/Core pair. That queue observation is superseded by the terminal
  failure recorded above. Pi 8 did not dispatch or poll the installer run.

This focused PASS is separate from the historical App
`2c1275c421450fc154d58acea3f146624a2c9810` installer failure below. The old
pair remains **FAILED/BLOCKED**; the new focused syntax pass does not change
that terminal outcome or establish package acceptance.

## Historical acceptance — terminal attempt 2

**Installer/package acceptance: FAILED/BLOCKED** for App
`2c1275c421450fc154d58acea3f146624a2c9810` / Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

This terminal checkpoint supersedes the pending/queued statements in the
historical snapshots below. Source: Pi5's
[`local-cloud-receipt.json`](local-cloud-receipt.json), observed
`2026-12-01T14:35:49.2360390Z`, and the lead's run API confirmation.
The receipt observation time is not the failure completion time.

| Gate on this exact App/Core pair | Terminal result |
| --- | --- |
| Core check [46654460206](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460206) | **PASS**, all seven jobs. |
| Core consumers [46654460207](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460207) | **PASS**, official and OHOS. |
| Focused App [46656458358](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656458358) | **PASS**, job `142674162796`: 691 tests, analysis, import boundary and formatting (74 files, zero changes). |
| Installer [46656500538 attempt 2](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538/attempts/2) | **FAILED/BLOCKED**, run `completed/failure` at `2026-12-01T14:30:17Z`; 15 successful jobs were reused, not freshly executed retries. |
| iOS integration retry `142692130489` | `completed/failure` at `2026-12-01T14:30:16Z`; the integration step timed out after the same post-launch VM Service wait. No deeper application/plugin root cause is established. |
| macOS arm64 retry `142692130026` / x86_64 retry `142692130340` | Both `completed/cancelled` at `2026-12-01T14:10:35Z`, with empty runner names and zero steps. Hosted acquisition/capacity cancellation, not source/build/signing failure and not a pass. |

The non-required publish job was skipped, not passed. Pi6's workflow-only
runtime-selection/diagnostic repair is a next-candidate source change with no
accepted hosted result yet; it does not repair this pair's terminal evidence.
Physical-device performance, production signing and the deferred remote wave
remain unverified. Artifacts remain on GitHub; none were downloaded.

## Historical acceptance snapshot — 2026-12-01 14:17 UTC

The pending/nonterminal statements in this subsection describe only that
historical observation. The terminal checkpoint above is authoritative.

App `2c1275c421450fc154d58acea3f146624a2c9810` pins Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

| Gate | Run and source | Result |
| --- | --- | --- |
| Core full check | [46654460206](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460206), Core `cc67ceafc97cf20df07b4868946a5ff875815e8d` | **PASS**, seven jobs including main, legacy, canonical, relocated, screenshots and both negative-root cases. |
| Core consumers | [46654460207](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460207), same Core SHA | **PASS**, official and OHOS jobs. |
| Focused App regression | [46656458358](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656458358), App `2c1275c421450fc154d58acea3f146624a2c9810`, Core `cc67ceafc97cf20df07b4868946a5ff875815e8d` | **PASS**, job `142674162796`: 74 Dart files, zero formatting changes; neutral import boundary, analysis and all 691 tests pass. |
| Installer/package attempt 1 | [46656500538 attempt 1](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538/attempts/1), same pair | **INCOMPLETE**: 15 required jobs passed. macOS arm64/x86_64 were cancelled without runner acquisition. iOS integration test failed at its 20-minute timeout; enclosing job concluded cancelled. |
| Installer/package attempt 2 | [46656500538 attempt 2](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538/attempts/2), same pair | **PENDING at the 2026-12-01 14:17 UTC snapshot**: Pi2 observed iOS in progress and both macOS jobs cancelled. Pi7's direct annotation review confirms both macOS jobs cancelled before runner acquisition, with zero execution steps and hosted capacity annotations. |

Attempt 1 iOS simulator setup and boot passed. The integration step ran about
20 minutes before timing out. The two macOS jobs had no runner assigned and no
execution steps. Attempt 2 is a failed-job rerun, not a second workflow
dispatch. Its run endpoint first reported queued while the job endpoint showed
iOS in progress. Pi2 later observed the run in progress at 14:10 UTC, with iOS
still running and both macOS retries cancelled. Pi7's direct API/annotation
review at 14:17 UTC confirms both macOS retries ended without a runner or any
execution steps; hosted annotations cite runner acquisition/capacity. This is
an infrastructure blocker, not a code failure or package success. Pi5's
14:08:30 UTC receipt is historical, not the current package status. Pi7 owns
the annotation diagnosis. No additional polling or duplicate dispatch was
performed here. The installer attempt remains nonterminal because iOS has no
conclusion yet.

The focused log says all 691 tests passed, formatting produced no changes for
74 Dart files, and analysis and import-boundary steps passed. Its retained
GitHub artifact is `15491844889`, SHA-256
`98a57c688a00bc77e033c52c9fcb37aa9b94a3f5e71f3a656e7c72d40591f8f1`, expiring
2026-12-15T13:29:02Z. Installer artifacts remain on GitHub; none were
 downloaded.

**Package acceptance remains pending** until the required iOS integration and
both macOS DMG jobs pass on the same App/Core revisions. Do not count runner
cancellations as passes, substitute a different platform, or infer a terminal
attempt-2 result from an intermediate snapshot. Device latency and production
signing remain unverified. Remote integration remains deferred.

## Lead integration evidence, 2026-12-01

This section supersedes the candidate/pending statements in the historical
Pi 8 checkpoints below. Those checkpoints describe earlier source snapshots.

- App: ff1b84babe22b46b3b3220b64b5c2bb816acc643.
- Core: cc67ceafc97cf20df07b4868946a5ff875815e8d.
- Focused App run 46654572319, job 142667437850: success. All 691 tests pass;
  74 Dart files formatted with zero changes; analysis and neutral import
  boundary pass. This includes real local readers, Herdr leases, standalone
  entry, workspace operations, conversation rendering and existing actions.
- Core consumer run 46654460207: official and OHOS jobs success.
- Core check 46654460206: success. All seven jobs pass: main, legacy,
  canonical, relocated, screenshots and both negative root rows.
- Standard App installer/package gate is not yet accepted on this pair.
- Physical-device latency and production signing remain unverified. The remote
  integration wave remains deferred; this record covers the local-first wave.

Hosted artifacts (metadata only; no downloads):

| Run | Artifact ID | SHA-256 |
| --- | --- | --- |
| 46654572319 | 15491837741 | 0a352cab086a8ed5821515e3539513c97696636fb866c7255cdf34f79b566f59 |
| 46654460207, official | 15492142149 | a9d5fb0425b41d56bcf06d440b9a2adf1aa64f8419806416cfe8581df8eea713 |
| 46654460207, OHOS | 15491202444 | 5b299c4dcef2275428e31e61f734798a9480785dab2b6659890584e253785935 |
| 46654460206, main | 15490807913 | 1bd69c74b8d37e758228eb05235a7c9907f86f817fe367a033efa83c6d3aeeef |
| 46654460206, legacy | 15492138239 | acc2e4c8afd44bdd25d20a0c8d67c04140c87da87cf4234fbc9f95b726861057 |
| 46654460206, canonical | 15491673754 | 94f8f9fe91e0d84c9c332121d8f55e70c03e650bd6a9b690d8c199944b3ebd12 |
| 46654460206, relocated | 15491489198 | 24dff6b3af1fe6f96f3fbb5bcd3262eed6d7f8ae22d8f55640711f9663f5d4cc |
| 46654460206, screenshots | 15490452464 | 6da705feb0e88b993e9abfd1ffccf634586b9285236b1d9a4eace022b3278a25 |
| 46654460206, missing App | 15490582231 | 0b763188121af104f2725839fec2592342e742f5a14db4c1439824447dcf918b |
| 46654460206, invalid Java | 15492037079 | da1bdbc9d18a94a368d19a62e21aabe3a101ffa5c98428d84b9646a871a7bf4f |

Failures and source repairs are recorded in research/lead-cloud-runs.md. Final
lease cleanup uses real-zone cancellation/detach. Workspace persistence observes
the store completion signal while pumping fake-time continuations and real IO.
These are test-fixture repairs; production contracts and assertions are retained.
All builds, tests, analysis, formatting and dependency work ran only on GitHub.

## Status and scope

Pi 8 resumed the existing task from `research/pi8-test-resume.md` on
2026-12-01. The task record is `in_progress`. The first saved source was
Core `test/agent_ui/agent_workspace_regression_test.dart`. The local harness
regressions were saved next in
`test/agent_ui/local_harness_regression_test.dart`.

These are source-only regression candidates, not executed results. No formatter,
analyzer, build, test, dependency installation, package restore, product process,
WSL session, Git command or cloud dispatch was run by Pi 8. Herdr messages went
only to the existing owner panes. No extra agents were created.

Pi 8 changed only the two paths above and this document. The lead-owned App
`.github/workflows/agent-conversation-ui.yml` was read but not modified. Pi 1's
controller suite, Pi 2's widget suite, Pi 4's facade suite and Pi 5's store suite
were not modified. Pi 7 owns the separate local-session-view suite. Pi 4 now
owns the separate provider-parser suite; direct parser feature coverage stays
there rather than being duplicated here.

## Workspace regression source

The workspace suite drives the real `AgentWorkspaceController`,
`HerdrWorkspaceSource`, workspace projection and CLI argument serialization.
Injected metadata futures and process-runner callbacks prevent real Herdr/PTY
process creation when the suite eventually runs on GitHub.

Covered candidate behaviors:

- A source that throws synchronously from refresh clears loading and retries.
- Stream errors are surfaced, then cleared by a valid snapshot.
- Stop/start does not open a second mutation lane while delivery is pending.
- Concurrent refreshes coalesce. A pre-stop response cannot overwrite a resumed
  generation.
- A mutation adopts `source.current` without a second controller refresh.
- Lost mutation responses are not automatically replayed.
- Server workspace/tab/pane order and layout are retained without status sorting.
- Real focus, prompt, split, resize, swap, move and zoom commands use explicit IDs.
- Changing the captured source or target session during validation rejects the
  swap/move before command delivery, even with unchanged pane ID/title/cwd.

## Local harness regression source

The harness suite uses synthetic temporary JSONL files created only at hosted
test runtime. `_FixtureReader` delegates shared byte/cursor work to the real
`TranscriptLogReader` engine. Its legacy read method throws so a whole-history
fallback cannot accidentally satisfy the bounded-reader tests. Controlled
lease readers isolate activity/generation behavior without product processes.

Covered candidate behaviors:

- Bounded recent tail, source-order IDs and exclusive backward paging.
- A multi-event JSONL row is returned completely across earlier pages.
- An aligned LF boundary retains its first complete record.
- Empty metadata-only windows keep advancing toward earlier history.
- Oversized payloads produce explicit unavailable-record markers rather than
  silently deleting history or later events.
- Page and delta cursors reject another provider/path. Lease cursors additionally
  reject another original source tuple that resolves to the same file.
- Initial pages capture live continuation so an append is not lost between page
  loading and subscription.
- A burst drains across byte/record budgets after the producer stops writing,
  including already-buffered complete rows on an unchanged file.
- Partial JSON and split UTF-8 survive append. Complete JSON without LF emits
  once and is not replayed by a later LF.
- Missing reads propagate and retain retryable cursors. Truncation, same-size
  replacement and larger replacement are fenced from the prior generation.
- Independent leases retain stable IDs/raw approval fields. Detach and hidden
  activity affect only their own lease. A hidden in-flight final batch remains
  visible. Late initial responses cannot revive a detached lease.
- Pi message-tree paging follows the selected leaf ancestry, excluding an
  abandoned sibling. A direct leaf continuation remains incremental, while a
  sibling branch change requires reset before the replacement is opened. These
  are acceptance cases for Pi 3's branch integration, not claims that
  intermediate reader chunks already implement them.

## Evidenced exact-source tuples

Tests use the real Herdr metadata contract rather than treating an invented
`file/file` tuple as the only supported source:

- Pi: `agent=pi`, `kind=path`, `source=herdr:pi`, absolute JSONL value.
- Codex: `agent=codex`, `kind=id`, `source=herdr:codex`, exact UUID value.

Codex fixture discovery uses the frozen
`resolveExactLocalTranscriptSource(source:, homeDirectory:)` seam. Tests select
the exact UUID filename and bounded `session_meta.payload.id`, reject duplicate
filenames regardless of header validity, reject missing/malformed/mismatched
metadata and malformed UUIDs, and keep large malformed bodies outside header
validation. The metadata budget is 256KiB, with 1KiB read chunks. The helper also
bounds streamed directory metadata to 50,000 entries and depth 4. Exhaustion is
an error, never a partial match.

The Codex lease test injects the resolved fixture path into
`ExactLocalTranscriptLease` while preserving the original ID tuple in its
identity. It does not change the process home or create files in a developer's
Codex directory. The frozen production factory is exercised with the real Pi
path tuple. Existing explicit local file forms remain covered. Unknown
provider/kind/source forms return null without consulting an invalid path/home;
no unproven Herdr Claude binding is inferred.

## Integration handoff and limitations

Pi 1 saved the exact-source resolver and published its error/budget contract.
Pi 7's saved factory imports the resolver, uses only `resolved.filePath` for I/O
and keeps the original source tuple. Pi 3's reader methods were still landing
while these tests were authored. `startDelta` is awaited everywhere; its return
type is `Future<LogReadCursor>`. Pi 8 must not infer compile/readiness from the
first saved chunk. Consult `research/reader-candidate-review.md` and the final
owner handoff before accepting source readiness.

No local timing or physical-device performance measurement occurred. Bounded
byte/record assertions establish intended correctness and work budgets only
after the hosted run passes; they are not latency benchmarks. Cloud correctness
cannot establish physical-device latency or production-signing acceptance.

## Foundation repair runs (not the final reader candidate)

Pi 8 inspected the GitHub run/job APIs, hosted log output, artifact metadata
and the Core source-directory API for the following completed runs. Only log
text and metadata were read. No artifact archive was downloaded. All entries
below are run attempt 1.

Immutable foundation pair from focused-run logs:

- App: `95a16714c7ad2f613058ee937cded293ad18f0ab`.
- Core: `b43c530a19a6411a28e8187a35401bfb1a73f27d`.
- Java fixture: `60d97c783f29da767fafe503980812101f6aa61f`.

| Repository / workflow | Run | Actual conclusions |
| --- | --- | --- |
| App / Agent conversation UI | [46636845692](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46636845692) | Overall **failure**. Job `142605477687`: focused regressions **success** (`+540: All tests passed!`), import boundary **success**, formatting **failure**, analysis **failure**. |
| Core / core-check | [46636702673](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46636702673) | Overall **failure**. Main `check` job `142604979607`: complete test suite **success** (terminal `success:true`), formatting **failure**, analysis **failure**. Screenshot job **success**. |
| Core / core-consumer-check | [46636702685](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46636702685) | Overall **success**. OHOS consumer job `142604978552` and official Flutter consumer job `142604978941` both **success**. |

The failing analysis logs report three `invalid_use_of_protected_member`
warnings for `hasListeners` in `test/thinking_bubble_test.dart`, at the run's
lines 158, 166 and 183. The lead owns the emitted formatting repair and warning
fix. No later repair conclusion is inferred from that plan.

Core portability rows need separate treatment: missing-App-root and
invalid-Java-root negative-case jobs succeeded. Legacy/canonical/relocated
positive-layout jobs failed their analysis step; their subsequent full test
steps were **skipped**, not passed. A successful main full-suite step does not
turn these skipped matrix steps into successes.

The focused and Core workflows run formatting before tests, and hosted
formatting emitted source differences. The later test-step success therefore
belongs to that workflow's formatted runner copy, not a clean formatting or
analysis gate for the committed foundation source.

The Core contents API for foundation SHA
`b43c530a19a6411a28e8187a35401bfb1a73f27d` lists only the four completed
controller/widget/facade/store files under `test/agent_ui`. The new Pi 8
workspace/harness suites, the resolver, provider-parser suite and pending reader
integration are not validated by these foundation results. Do not mark the
final candidate ready or mark either Pi 8 suite passed from these runs.

### Hosted artifacts and SHA-256 digests

These artifacts remain on GitHub. Digests come from the artifact API and, for
the two main verification artifacts, also appear in the upload log.

| Run / artifact ID | Artifact name | SHA-256 | Expires |
| --- | --- | --- | --- |
| 46636845692 / 15483625188 | `agent-ui-verification-95a16714c7ad2f613058ee937cded293ad18f0ab` | `1303c14fef0ef89507ad95cd7ac40be2d29c29c6318ecdd6645ce40de46d5331` | 2026-12-15T11:31:43Z |
| 46636702673 / 15481748019 | `core-verification-b43c530a19a6411a28e8187a35401bfb1a73f27d` | `6e134c6bc091e3c7ba890eb4e229fa9aae2a034187c58198d09a04c8ef0bc293` | 2027-03-01T11:28:07Z |
| 46636702685 / 15482920271 | `core-consumer-ohos-b43c530a19a6411a28e8187a35401bfb1a73f27d-1` | `8d590e4f2eceffb84ed5a6debdeb0cde17e87b7a0c5bc8cb2fef6cfbd7bbae4c` | 2026-12-15T11:30:08Z |
| 46636702685 / 15481952031 | `core-consumer-official-b43c530a19a6411a28e8187a35401bfb1a73f27d-1` | `c677523049a05e8faab82037449bd5e43bf00ed827a812a71923e381de1279ac` | 2026-12-15T11:29:08Z |

Consumer checks exercise the dependency boundary; they do not establish device
performance or signed platform release acceptance. Screenshots were retained
on GitHub but were not downloaded or visually reviewed by Pi 8.

## Final reader candidate evidence ledger

The lead owns candidate integration, immutable Core pinning and GitHub dispatch.
The focused App workflow already includes `test/agent_ui` and `test/harness`,
legacy local Herdr suites and the selected chat/navigation/session suites. It
records the immutable source pair, validates the neutral import boundary, and
runs formatting/analysis/regressions on a GitHub-hosted Ubuntu runner. Workflow
text is not proof of a successful run.

| Evidence field | Current record |
| --- | --- |
| Candidate App SHA | Pending lead commit/pin; not inferred from a mutable checkout. |
| Candidate Core SHA | Pending lead commit/pin; not inferred from the workflow's prior pin. |
| GitHub workflow | App `.github/workflows/agent-conversation-ui.yml`, lead-owned. |
| Run ID / URL | Not dispatched by Pi 8; pending lead evidence. |
| Formatting conclusion | Not run. |
| Analysis conclusion | Not run. |
| Workspace suite conclusion | Not run. |
| Local harness suite conclusion | Not run. |
| Other required suites / full Core gate | Pending hosted conclusions for the same immutable pair. |
| Log artifact / checksum | Pending hosted artifact reference and digest; nothing downloaded. |
| Device/signing acceptance | Not established by these checks. |

Before reporting validation, replace pending fields with immutable revisions,
run/job conclusions, hosted log/artifact references and available checksums.
Retain failed-job evidence and fixes; do not describe an earlier green SHA as
validation of these source candidates.

## Foundation repair checkpoint 2 (distinct from the prior failed foundation run)

Terminal evidence supplied on 2026-12-01 reports the following separate hosted
checkpoint. It remains foundation-only and does not validate the uncommitted
Pi 8 local integration suites or the pending reader integration.

| Repository / workflow | Run | Immutable source / actual state |
| --- | --- | --- |
| App / Agent conversation UI | [46638451194](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46638451194) | **Success**. App SHA `63d1c71736e32d5e886aa01d0007f78a7929202d`; Core SHA `52a64fd2fb6275f74c03ce8fee147acf272e8b91`. |
| Core / core-consumer-check | [46638292095](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46638292095) | Both consumer jobs **success**. The exact Core source is the Core SHA recorded above. |
| Core / core-check | [46638292472](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46638292472) | **Failure**. Main `check`, canonical, legacy, missing-App-root, invalid-Java-root and screenshot rows passed. The only failing row was relocated: its complete suite failed at `test/main_workspace_sessions_test.dart:360` because the expected output was `cpp` while the actual output was `dart+cpp`. |

This checkpoint must not be merged with runs 46636845692, 46636702673 or
46636702685. The earlier run conclusions and artifact digests remain historical
evidence for the earlier immutable pair. No artifact digest was supplied for
this checkpoint. Do not infer one from the workflow or download artifacts
locally.

The App focused success and consumer successes establish only the foundation
repair checkpoint at their stated immutable revisions. The Core check's main
and standard portability rows passed, but its relocated row remains a distinct
failure at the recorded workspace-session expectation. Full local integration
has not been committed. Pi 8's workspace and local-harness regression sources
remain unexecuted candidates, Pi 3's reader integration remains pending, and
this task is not final-candidate-ready. Physical-device latency and
production-signing acceptance remain unverified.

## Pi 8 source freeze checkpoint

Read-back on 2026-12-01 confirms these exclusive source files are frozen and
source-ready for lead integration:

- `qflistudio-core/test/agent_ui/agent_workspace_regression_test.dart`
- `qflistudio-core/test/agent_ui/local_harness_regression_test.dart`

The workspace suite covers controller refresh/watch errors, generation fencing,
one mutation lane, authoritative workspace order/layout and exact Herdr
operation targets. The local harness suite covers bounded pages, exclusive
same-record paging, empty earlier windows, oversized markers, no-LF and partial
UTF-8/JSON continuation, pending burst draining, replacement fences, exact Pi
and Codex source tuples, resolver failures, independent leases, activity
pausing, late callbacks, and Pi branch acceptance cases.

The saved engine part is
`qflistudio-core/lib/harness/local/transcript_cursor_engine.dart`. Read-back
confirmed the unchanged public API names `readPage`, awaited `startDelta` and
`readDelta`, plus source-scoped cursor/fence fields and branch metadata. This
is source readiness only. Neither Pi 8 suite has been executed or marked passed,
and no claim is made about formatting, analysis, compilation or hosted
candidate acceptance for these frozen files. The lead still owns integration,
repair of the relocated foundation row and the next immutable cloud evidence.
