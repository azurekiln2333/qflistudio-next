# iOS plugin integration timeout investigation

## Scope and current conclusion

Pi 6 initially owns this research file. After attempt 2 confirmed the same
startup stall, lead conditionally granted only the App workflow's
`git-ios-integration` runtime selection and bounded Runner diagnostics.
Lead retains Git, workflow dispatch and integration. Inspection uses GitHub
job/check APIs, job-log text and immutable source files. No local build, test,
analyzer, formatter, install, simulator, product process, artifact download,
Git mutation or extra agent was used.

**Attempt 1 stalled after a successful native build and simulator launch, while
Flutter waited for the Dart VM-service URI.** It is not an observed native build
failure or an observed Git clone/merge/push test failure. The underlying cause
of the missing VM-service log is not established. A repeat must not be labelled
runner-capacity failure merely because the check conclusion is `cancelled`.

The already-submitted attempt 2 is monitored only for the same iOS job. No
additional rerun was requested. At `2026-12-01T14:30:51Z`, its job API reports
terminal **failure**. Its terminal log confirms the same successful build,
successful PID launch and VM-service wait until the integration-step timeout.
This activates the lead's limited workflow ownership grant; the startup failure
is reproducible across two acquired runners, but its underlying cause is still
not proved.

## Immutable inputs and evidence

| Input | Revision / evidence |
| --- | --- |
| App | `2c1275c421450fc154d58acea3f146624a2c9810` |
| Core | `cc67ceafc97cf20df07b4868946a5ff875815e8d` |
| Separate Git plugin fixture | `azurekiln2333/qflistudio-git` at `697291a27818612ae9dc53d83d4f99fa5887908e`, version `0.1.0` |
| Flutter | `3.50.0`, framework `ab2912035e160d9cad6306df307576da6128ebdb`, engine revision `371f77202a`, Dart `3.14.0` |
| Attempt-1 runner | `macos-15`, GitHub Actions runner `1000005261`, Apple Silicon |
| Active Xcode / build SDK | Xcode `16.4`, build `16F6`; `iPhoneSimulator18.5.sdk` |
| Selected simulator | iPhone 17 Pro, iOS `26.2`; UDID `40A21894-B2EA-46E8-86C3-96B6C28B749F` |
| Installer workflow | [run 46656500538](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538), `workflow_dispatch` |
| Attempt 1 iOS job | [142674492215](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538/job/142674492215) |
| Attempt 2 iOS job | [142692130489](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538/job/142692130489) |

Both App and Core lockfiles pin the fixture's full Git SHA. The job prints
`PASS fixture HEAD 697291a27818612ae9dc53d83d4f99fa5887908e` at
13:28:44.437108Z. Native payload checking and example package resolution pass.
The fixture uses its own example project, not the new Core Agent UI.

Attempt-1 diagnostics remain on GitHub:

- Artifact `15493669324`, `git-ios-integration-46656500538`, 173247 bytes.
- API digest: `sha256:821af03d7f4c746715ec06bfceef86efbe414318575f457f7eba787d0326f9f0`.
- Created `2026-12-01T13:51:53Z`, expiry `2026-12-15T13:51:49Z`.
- Contains the workflow's Flutter verbose log and Runner system report. The
  archive was not downloaded or extracted. Full archive-only contents therefore
  remain unreviewed.

## Attempt 1 timeline (UTC, 2026-12-01)

| Time | Observed phase |
| --- | --- |
| 13:27:46 | Job starts on an acquired runner. This is not a queue-only cancellation. |
| 13:28:44 | Exact fixture HEAD and native lock checks pass. |
| 13:28:46–13:31:12 | Simulator boot step succeeds. Selection prints iOS 26.2 / iPhone 17 Pro at 13:29:19. |
| 13:31:13 | Integration step starts according to the job API. Its shell log begins at 13:31:18. |
| 13:33:18.522481 | Test runner reports `00:00 +0: loading .../integration_test/flow_test.dart`. |
| 13:35:23.879553 | `Running Xcode build...` with Xcode 16.4, simulator destination iOS 26.2 and SDK 18.5. |
| 13:38:36.585561 | `** BUILD SUCCEEDED **`; Flutter reports Xcode build complete in 192.1 seconds. |
| 13:39:17.363714 | `xcrun simctl launch <UDID> com.example.qfliGitExample --enable-dart-profiling --disable-vm-service-publication --enable-checked-mode --verify-entry-points`. |
| 13:39:20.989185 | Launch command returns `com.example.qfliGitExample: 22672`. A PID is not proof of Flutter engine readiness. |
| 13:39:21.030581 | `Waiting for VM Service port to be available...` is the final live-test phase. |
| 13:51:28.425379 | Action reaches its 20-minute timeout. Approximately 12m07s elapse after the VM-service wait starts. |
| 13:51:28–13:51:53 | System-log collection, diagnostics upload and summary complete. |
| 13:53:03 | Job API terminal conclusion is `cancelled`. Annotations also report the 25-minute job limit. |

The check annotations identify both the 20-minute integration-step timeout and
the 25-minute job timeout. They also include a general macOS arm64 capacity
notice. That notice does not explain this already-running build/launch stall.
The separate macOS runner-acquisition cancellations belong to other jobs and
are outside this investigation.

No `[qfli-git-flow]` setup/stage marker or named clone/merge/push result appears
in the visible job log. With missing device output this cannot prove that no
Dart code ever ran, but it does mean **no plugin-flow execution or result was
observed**. Do not attribute the stall to `QfliGit.ensureInitialized`, libgit2,
merge, push, network access or a native ABI mismatch from this evidence.

## Source-backed boundary and diagnostic limitations

1. [Flutter simulator startup at the exact framework SHA](https://github.com/flutter/flutter/blob/ab2912035e160d9cad6306df307576da6128ebdb/packages/flutter_tools/lib/src/ios/simulators.dart#L497-L554)
   constructs `ProtocolDiscovery.vmService(getLogReader(app: package))`, launches
   the installed bundle, then awaits `vmServiceDiscovery.uri`. Its comment says
   it waits for the device to print the Dart VM-service listening URI. This is
   the exact message seen at 13:39:21. No tool-side launch failure is reported.
   This launch path is log-based, so a missing Bonjour plist entry alone does
   not explain the wait. The built Info.plist printed in the job actually has
   `_dartVmService._tcp` and `NSLocalNetworkUsageDescription`.
2. [The App workflow selector](https://github.com/azurekiln2333/qflistudio-next/blob/2c1275c421450fc154d58acea3f146624a2c9810/.github/workflows/app-installers.yml#L1574-L1610)
   sorts all installed runtime keys in reverse order, chooses the first iPhone,
   and never checks the runtime against active Xcode/SDK. It selects iOS 26.2
   while the build uses Xcode 16.4 / SDK 18.5. This is a concrete unpinned
   toolchain/runtime combination, **not proof that it caused this stall**.
   Installed-device output also lists iOS 18.5, allowing a controlled same-SDK
   comparison without changing the plugin or Flutter revision.
3. [The fixture flow test](https://github.com/azurekiln2333/qflistudio-git/blob/697291a27818612ae9dc53d83d4f99fa5887908e/example/integration_test/flow_test.dart#L20-L55)
   initializes the integration binding, then its first setup marker precedes
   `QfliGit.ensureInitialized`. The test uses local file-URL repositories and
   does not depend on a remote Git server. No observed stage marker identifies
   a blocked Git operation.
4. The fixture has the implicit-engine/scene lifecycle in
   [AppDelegate.swift](https://github.com/azurekiln2333/qflistudio-git/blob/697291a27818612ae9dc53d83d4f99fa5887908e/example/ios/Runner/AppDelegate.swift#L4-L16)
   and [SceneDelegate.swift](https://github.com/azurekiln2333/qflistudio-git/blob/697291a27818612ae9dc53d83d4f99fa5887908e/example/ios/Runner/SceneDelegate.swift).
   Its project includes both source files and the Main storyboard uses
   `FlutterViewController`. No missing-source registration defect was found.
   There is no evidence to justify changing this separate plugin's lifecycle.
5. [Current diagnostics](https://github.com/azurekiln2333/qflistudio-next/blob/2c1275c421450fc154d58acea3f146624a2c9810/.github/workflows/app-installers.yml#L1623-L1653)
   use `process == "Runner" OR processImagePath CONTAINS "Runner"`, then print
   only the last 200 lines of the report. The visible tail is dominated by
   `BackgroundShortcutRunner` (PID 4995), not the launched example PID 22672.
   This broad match can hide the relevant earlier process output. It is not
   evidence that the example crashed, that the simulator was idle, or that
   Runner emitted no messages. Crash **filenames** are listed, but crash report
   bodies and the full artifact report were not inspected.

## Attempt 2: same job only

The existing failed-job rerun created job `142692130489`, runner
`GitHub Actions 1000005279`:

- Runner starts `14:05:26Z` after queueing from `13:55:20Z`.
- Setup, exact fixture verification, native lock and example resolution pass.
- Simulator boot passes `14:06:27Z–14:09:24Z`.
- It was still `in_progress` at `14:17:12Z`, and its live log endpoint returned
  HTTP 404. That earlier checkpoint did not establish a repeat.
- Terminal evidence fetched at `14:30:51Z` confirms **failure**, completed at
  `14:30:16Z`. Integration step: `14:09:25Z–14:29:39Z`, **failure**.
- Same pins: plugin `697291a`, Flutter 3.50.0. Xcode 16.4 / build 16F6 again
  compiles against simulator SDK 18.5 while selection chooses iPhone 17 Pro /
  iOS 26.2 / the same image-provisioned device UDID.
- `14:13:41.628629Z`: `Running Xcode build...`.
- `14:15:49.985561Z`: `** BUILD SUCCEEDED **` (128.0 seconds).
- `14:16:19.081714Z`: `simctl launch` of `com.example.qfliGitExample`.
- `14:16:21.800917Z`: launch returns PID `20114`.
- `14:16:21.812356Z`: `Waiting for VM Service port to be available...`.
- `14:29:39.762727Z`: 20-minute step timeout, about 13m18s after the wait starts.
- No plugin flow marker appears in the observed startup/test log. Runner system
  collection and artifact upload finish. No archive is downloaded. This repeats
  the same startup boundary, not an observed Git operation failure.

## Narrow remedy proposal and ownership request

Both attempts are now terminal. Do not raise the 20/25-minute limits, skip this
job, remove plugin assertions, change unrelated native payloads, replace the
pinned fixture with a mutable branch, or submit another rerun.

Attempt 2 repeated successful build + launch + missing VM-service URI. Lead's
conditional ownership is active for the first controlled **App workflow-only**
repair/diagnostic:

1. Keep the exact App/Core/plugin/Flutter revisions for comparison. Select an
   installed iOS runtime compatible with the explicitly recorded active Xcode
   and `xcrun --sdk iphonesimulator --show-sdk-version`, rather than the newest
   runtime across all installed Xcodes. For the observed Xcode 16.4 image, use
   iOS 18.5 and an available iPhone; fail clearly if the requested pair is
   absent. Alternatively, an intentional Xcode 26.2 + iOS 26.2 pair is a
   separate controlled toolchain change, not an unexplained fallback.
2. Preserve the same `flutter test integration_test/flow_test.dart -d <UDID>`
   and all existing assertions. Record `xcode-select -p`, `xcodebuild -version`,
   simulator SDK version, runtime, model, Flutter SHA and fixture SHA.
3. Tighten post-failure log matching to the exact Runner executable/bundle (not
   every path containing `Runner`). Emit relevant startup lines to job logs,
   including `--info --debug` where supported, so diagnosis does not depend on
   downloading artifacts. Include simulator crash reports and exact process
   liveness evidence on GitHub if the VM-service wait recurs. Keep collection
   bounded and artifacts on GitHub. Lack of a VM-service URI remains a failure.
4. Only if this controlled pair still fails and exact Runner evidence identifies
   a lifecycle/engine crash should ownership move to specific files in the
   separately pinned `qflistudio-git` fixture. Such a fix needs its own immutable
   fixture revision and App dependency/pin review; no plugin edit is justified
   from the current log alone.

**Ownership granted:** App `.github/workflows/app-installers.yml`, restricted
to `git-ios-integration` simulator selection and diagnostics. The repeated
attempt-2 boundary activated the grant. Pi 1 is the read-only peer reviewer.
No plugin or production source ownership is requested.

## Saved workflow candidate (unverified)

Only these two existing `git-ios-integration` blocks changed:

- **Before:** reverse lexical runtime selection chose installed iOS 26.2 even
  when active Xcode 16.4 supplied SDK 18.5. **After:** record `xcode-select -p`,
  `xcodebuild -version` and active simulator SDK; join available iOS runtime
  metadata to that exact numeric SDK version (normalizing trailing zeroes),
  sort `(runtime, iPhone name, UDID)` and choose the first available match.
  If no compatible iPhone exists, fail with the SDK and available runtimes;
  never silently fall back to a different runtime. The observed image should
  select an available iOS 18.5 iPhone, not an arbitrary newer runtime.
- **Before:** broad `CONTAINS "Runner"` report, last-200-line output and crash
  filenames could be dominated by BackgroundShortcutRunner. **After:** resolve
  the exact example app container, match its executable path or exact bundle
  identifier, record a process snapshot and `--info --debug` unified logs,
  and print bounded matching crash text to the hosted log as well as the
  retained diagnostic report.

Diagnostic limits are explicit: a 25-second shared collection deadline;
get-app-container/ps default to five seconds; unified logs get at most twelve
seconds/64KiB; process output is at most 64KiB. Commands run in an independently
owned process group, which is killed/reaped on timeout/truncation. Crash scan
checks at most 256 entries per directory and eight candidate files, reads at
most 32KiB per candidate and emits at most two exact-fixture excerpts. Existing
job and integration-step timeouts remain 25 and 20 minutes.

Optional diagnostic failures do not change the test conclusion. Popen, capture,
kill/reap, pipe, crash-directory/metadata/read and report-write failures become
explicit error text. A `finally` block preserves and prints sections already
collected, even if another diagnostic fails. A shell warning fallback handles
an unavailable diagnostic interpreter. The separate integration step keeps its
original `pipefail`, exact test command and failure status; diagnostics cannot
turn its failure into success. Missing diagnostics remain recorded unknowns,
not a passing runtime result.

Unchanged: all App/Core/plugin/Flutter pins, fixture checks, integration test
and assertions, timeouts, job dependencies/publication requirements, actions,
artifact paths/retention, and every other workflow job. No plugin/Core/Herdr
source was edited. No local YAML/Python/Bash execution, formatting, analyzer,
test, simulator, install or build was run. Lead must commit/pin this candidate
and run hosted syntax/behavior verification; this source-only change is not a
confirmed fix for VM-service startup.

Attempt-2 diagnostics remain on GitHub under the same artifact name but a
separate artifact ID `15497067290` (168547 bytes), SHA-256
`7be89efc70380bd939b8dbd73c49c5a94520b300d3c20f0f896c29cc1904d21f`,
created `14:29:52Z`, expiry `2026-12-15T14:29:50Z`. Neither attempt's archive
was downloaded. Attempt-2 check annotations confirm the 20-minute action
timeout; its terminal job conclusion is `failure`, unlike attempt 1's
`cancelled`.

## Read-only peer review and freeze

Pi 1 reviewed the saved workflow diff and reported no blocking source findings.
The review confirms the SDK-matched deterministic selection, failure on absent
runtime/device, retained pins/test command/timeouts/gates, bounded exact-fixture
diagnostics and best-effort error isolation. No YAML, shell, Python or runtime
execution was performed by the reviewer. The workflow is frozen for lead
integration, hosted syntax verification and an exact candidate rerun.

One non-blocking observability caveat remains: `ps -axo pid=,comm=` may truncate
or normalize an executable path on macOS, so the exact-path process snapshot
may miss a live process. Its negative result is best-effort, not proof of exit.
The exact unified-log predicate is independent. Change this snapshot only if
hosted output proves it unhelpful; do not broaden it to generic Runner matches.

## Final hosted installer run (terminal), 2026-12-01

The App candidate is `de9fba430f529b4e06f74375b5c033a597027a64`; Core is
`cc67ceafc97cf20df07b4868946a5ff875815e8d`. Installer run
[46679263746](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46679263746)
ended `failure` at `2026-12-01T15:51:58Z`. This section supersedes the earlier
attempt-2 `in_progress` checkpoint; both previous failed attempts above remain
historical evidence.

The final iOS job is `142756103630`
([job](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46679263746/job/142756103630)),
GitHub-hosted runner `1000005299`. It failed only at integration-test step 10.
Attempt-2 timing:

| Time (UTC) | Observed event |
| --- | --- |
| 15:28:16 | iOS job starts on acquired macOS runner. |
| 15:29:05–15:30:52 | Simulator-selection/boot step succeeds. |
| 15:29:07 | Active Xcode `/Applications/Xcode_16.4.app/Contents/Developer`, version Xcode 16.4 / build 16F6, simulator SDK 18.5. |
| 15:29:35 | Matching runtime selected: `com.apple.CoreSimulator.SimRuntime.iOS-18-5`, iPhone 16, UDID `E60E0F56-3267-4D04-A12E-6645AD9F21FC`. |
| 15:30:53 | Integration step starts. |
| 15:32:44.148643 | Test runner prints `00:00 +0: loading .../integration_test/flow_test.dart`. |
| 15:36:49.931215 | `** BUILD SUCCEEDED **`; Xcode build takes 142.9 seconds. |
| 15:37:22.731512 | `simctl launch` starts bundle `com.example.qfliGitExample`. |
| 15:37:29.354985 | Launch returns PID `18444`. |
| 15:37:29.364031 | Last runtime diagnostic: `Waiting for VM Service port to be available...`. |
| 15:51:07.249314 | Integration step fails after its 20-minute timeout, 13m38s after the VM-service wait starts. |
| 15:51:58 | Job and installer run conclude failure. |

The plugin fixture remains exact SHA
`697291a27818612ae9dc53d83d4f99fa5887908e`. Flutter remains 3.50.0,
framework `ab2912035e160d9cad6306df307576da6128ebdb`, engine revision
`371f77202a`. Thus attempt 2 exercised the new SDK/runtime-matched workflow
selection. It **still reproduced the same post-launch VM-service wait**. No
`[qfli-git-flow]` setup/operation marker or named flow test result appears in the
visible job log. This isolates the stall before an observed plugin flow
assertion; it does not prove no Dart code ran or identify why the VM service
line was absent.

Attempt-2 annotations state the 20-minute integration action timeout. The
separate diagnostics artifact remains on GitHub: ID `15507436717`,
`git-ios-integration-46679263746`, 120905 bytes, SHA-256
`53441025e85665c24a9edb78e1c5b9b9182c9eb50b200ec69242e5b8a47dbc40`, created
15:51:27Z and expiring 2026-12-15T15:51:26Z. No artifact was downloaded. Earlier
attempt-2 artifact ID `15497067290` remains separately preserved; no archives
were downloaded.

### Updated diagnosis and requested ownership

The SDK/runtime mismatch was a concrete and testable workflow defect, and the
repair selected iOS 18.5 matching active Xcode 16.4 / simulator SDK 18.5.
Because the identical startup boundary persists on this matched pair, the
mismatch is **not sufficient to explain or repair the VM-service stall**. The
runner is acquired; simulator boots; the native bundle builds and `simctl`
returns a PID. The plugin assertion suite never reaches an observed named test.
This is not macOS runner acquisition, Xcode compile, libgit2, repository network,
merge or push evidence. The underlying issue remains unknown pending interpretation
of the newly scoped diagnostics artifact and/or stronger test-runtime evidence.

Pi 6's granted workflow ownership is now used and frozen. No plugin/fixture,
Core or product source fix is justified. If the lead continues this diagnosis,
the next narrowly scoped ownership request should be the iOS fixture's
`example/ios` startup configuration/test harness (only if diagnostic evidence
shows Runner/scene bootstrap is broken), or another App workflow-only test
orchestration change that keeps the actual plugin test/result intact. Do not
raise timeouts, switch runtimes speculatively, drop the gate, replace the pinned
fixture or call the build/PID a passing integration result. The lead owns the
next integration step and hosted rerun decision.

Attempt-2 macOS jobs are no longer queued/cancelled: x86_64 job `142756103644`
and arm64 job `142756103703` both succeeded. Their packages do not change the
iOS job's failure or make installer run `46679263746` green.

## Acceptance still required
Core `cc67cea` and App `2c1275c`; this failed simulator job does not invalidate
those recorded results or complete the installer gate. Final iOS integration
acceptance requires the exact fixture's named flow test to finish successfully
on a recorded simulator/toolchain in a terminal hosted job. A successful Xcode
build, returned simulator PID, retained diagnostics artifact, unsigned IPA, or
queue-only cancellation is not that evidence. Physical-device latency and
production signing remain unverified.
