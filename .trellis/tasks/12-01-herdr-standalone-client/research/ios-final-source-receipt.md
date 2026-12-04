# iOS repair: final hosted source receipt

## Result

The iOS startup repair passed its hosted source regression and its package-level simulator integration gate on the PR merge candidate. The integration test reached its named fixture flow and completed with exit code 0. This proves the exercised GitHub-hosted simulator path only. It does **not** claim physical-device acceptance, production signing, or NextUID/runtime behavior.

This receipt records source identity and hosted evidence separately. Root owns the final installer acceptance on main, any additional CI follow-up, and cleanup.

## Exact source and merge mapping

| Layer | Exact identity | Evidence |
| --- | --- | --- |
| PR | `azurekiln2333/qflistudio-next#1`, `feat/agent-conversation-ui`, merged at `2026-12-04T09:47:23Z` | PR API: <https://github.com/azurekiln2333/qflistudio-next/pull/1> |
| PR base | `main` at `5fd42d5127c22d735603470436127cfd6da31e37` | PR API and merge commit parents |
| PR head | `21c78c29000edf019639d2b70ae4be9168cfb05b` | PR API; both PR workflow run records |
| Synthetic PR merge checkout | `120b6a037e189a18f99bb3bbf01d66ec17d0ed4f` | Jobs `144900717258`, `144900717771`, `144900884385`, and host-test jobs checked out `refs/remotes/pull/1/merge`; logs say `HEAD is now at 120b6a0 Merge 21c78c2... into 5fd42d5...` |
| Actual main merge commit | `ea1a2c2705e271e400f217f40418b8364d906721` | Commit message `Merge pull request #1 from azurekiln2333/feat/agent-conversation-ui`; parents are exactly base `5fd42d5...` and PR head `21c78c2...`; PR API `merged_at` and main push runs identify this SHA |
| Current main at later metadata check | `411f0712f1bd5eba79936657930f18ca1ade1b2e` | A later docs-only descendant. Compare from `ea1a2c2...` lists only `.trellis/tasks/12-02-cross-app-toolchains/research/link-input-contract-proposal.md` and `link-input-final-review.md`. This later tip is **not** the source identity for the PR simulator result or the merge-SHA installer run. |

The PR's iOS log and workflow source files are in the merged change set: `.github/actions/app-setup/action.yml`, `.github/workflows/agent-conversation-ui.yml`, `.github/workflows/app-installers.yml`, `tool/ci/flutter_ios_log_start_negative_test.dart.template`, `tool/ci/flutter_ios_log_start_test.dart.template`, and `tool/ci/prepare_ios_log_reader.py`. The merge commit API lists these exact six paths.

## Source gates on PR head `21c78c2...`

### Focused Agent conversation UI

- Run `47291489505`, attempt 1, `pull_request`, head `21c78c29000edf019639d2b70ae4be9168cfb05b`, terminal `success`: <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47291489505>
- `Pinned iOS simulator log-start regression`, job `144900717258`: `success`, `07:43:21–07:44:31Z`; 62 upstream simulator and ordering tests passed. The injected ordering regression failed against restored original source as required, with `qfli launch preceded log initialization`.
- `Local conversation regressions`, job `144900717771`: `success`, `07:43:21–07:45:43Z`; 766 tests passed.
- These jobs ran against synthetic merge checkout `120b6a0...`, not a physical device. Run and job APIs identify PR head `21c78c2...`; checkout logs independently establish the checked-out merge tree.

### Android toolchain host-test gate (separate source gate)

- Run `47291489464`, attempt 1 on the PR head: failure in job `144900768685`, `07:43:28–07:45:01Z`. Its log shows Maven Central HTTP 429 while resolving `kotlin-gradle-plugins-bom:2.2.20`; this was dependency-server throttling, not a test assertion.
- Run `47291489464`, attempt 2, same PR head: terminal `success`; job `144937968489`, `09:01:49–09:07:25Z`. It checked out the PR synthetic merge tree and pinned Core `8e031313ffc8d531c5a6b4d131f721f35da04c86`. Hosted logs report `BUILD SUCCESSFUL` and `toolchain_junit_cases=114 executed=114 failures=0 errors=0 reports=8`.
- Run record: <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47291489464>

## iOS simulator integration receipt

**PR installer run:** `47291489460`, attempt 1, `pull_request`, head `21c78c29000edf019639d2b70ae4be9168cfb05b`, terminal `success`: <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47291489460>

**Exact target job:** `Studio Git iOS integration test`, job `144900884385`, `2026-12-04T07:48:00Z–08:05:51Z`, terminal `success`, GitHub-hosted macOS runner `1000014927`: <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47291489460/job/144900884385>

**Inputs confirmed in the job log:**

- App source checkout: synthetic PR merge `120b6a037e189a18f99bb3bbf01d66ec17d0ed4f`, combining exact PR head `21c78c2...` with base `5fd42d5...`.
- Shared Core: `06d9800e6f42a56c0103599e39118ef10ca881d5`.
- `qflistudio-git` fixture: `697291a27818612ae9dc53d83d4f99fa5887908e`; exact-fixture verification was part of the workflow.
- Official Flutter: 3.50.0, framework revision `ab2912035e160d9cad6306df307576da6128ebdb`.
- Active Xcode: 16.4, build 16F6. Simulator SDK: 18.5. Selected simulator: iPhone 16, runtime `com.apple.CoreSimulator.SimRuntime.iOS-18-5`, UDID `C3C16630-7AE6-482B-AEEA-A3C11730F79F`.
- The workflow ran the pinned fixture's `flutter test integration_test/flow_test.dart -d "$SIMULATOR_UDID" --verbose --reporter expanded` command with the bounded VM-service observer. No installer artifact was downloaded.

**Observed terminal path in the job log:**

- `07:54:31Z`: integration test loaded `integration_test/flow_test.dart`.
- `07:55:54Z`: Xcode build started; `07:58:39Z`: `** BUILD SUCCEEDED **`.
- `07:59:09Z`: `simctl launch` launched `com.example.qfliGitExample` on the selected simulator.
- `08:03:27Z`: Flutter printed `Waiting for VM Service port to be available...`; the job then proceeded into the test runner and fixture flow. At `08:03:36Z` the runner printed `00:00 +0: (setUpAll)`.
- `08:03:36Z`: flow setup reported `ensureInitialized start`, `ensureInitialized done`, directories created, source commit done, and bare repository init done.
- `08:03:37–08:03:38Z`: named flow `clone, branch, conflict merge, merge commit, push` ran. Logs reported clone start/done, diverged branch created, merge start/completed with conflicts, merge commit done, push start/done, and remote verified.
- `08:04:41Z`: `01:05 +1: All tests passed!`; `08:04:42Z`: test package returned exit code 0. The job completed successfully at `08:05:51Z`.

This is terminal hosted simulator evidence of the targeted iOS plugin flow. It is not a real-device run or signing result. The iOS simulator job itself is **complete and successful**, not pending.

## Main-merge source gates and outstanding installer receipt

After PR merge, two source-gate runs on the exact main merge SHA `ea1a2c2705e271e400f217f40418b8364d906721` completed successfully:

- Main `Agent conversation UI`, run `47309803135`, attempt 1, `push`, head `ea1a2c...`, terminal `success`: <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47309803135>. `Pinned iOS simulator log-start regression`, job `144961943783`, success at `09:48:43Z`; `Local conversation regressions`, job `144961944009`, success at `09:50:43Z`.
- Main `Android toolchain host tests`, run `47309803027`, attempt 1, `push`, head `ea1a2c...`, terminal `success`: <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47309803027>. Cloud guard job `144961942763` and compile/test job `144962006738` both succeeded; the latter completed at `09:53:12Z`.

**Main `App installers` run `47309803202`, attempt 1, head `ea1a2c...`, is still pending in the last API snapshot:** <https://github.com/azurekiln2333/qflistudio-next/actions/runs/47309803202>. Job `144962131377` (`Studio Git iOS integration test`) is `queued`, with no runner assigned and no conclusion. Four installer jobs remained queued in that snapshot, including this iOS integration job. Other completed package jobs in the same run were green, but that does not complete the installer gate. Do not mark main installer acceptance complete from the PR green run; root owns following this run to a terminal result and recording the exact main-source receipt.

The later main tip `411f071...` and its docs-only changes are separate from these merge-SHA run records. Do not attribute runtime validation on `ea1a2c...` to `411f071...` without a workflow run on that newer source.

## Preserved research review

Reviewed without editing these four existing files. Their conclusions are historical, not replaced or deleted; the successful PR runs above supersede their old “next run still needed” status for this iOS repair:

| Preserved file | SHA-256 before/after this receipt | Current use |
| --- | --- | --- |
| `ios-cancellation-research-handoff.md` | `FDEB97D88E1184193FC84880D35FDD88190F512035F346A741F9CFE572D6EF11` | Incomplete historical handoff; not the final diagnosis. |
| `ios-log-start-repair.md` | `AD74DA5B980B921404A4C2A83EB5E964C6E6CAEF71E26DB19E5254ED0C72B944` | Prior repair plan and focused evidence; its stated pending installer gate is superseded by PR run `47291489460` for the tested candidate only. |
| `ios-plugin-timeout.md` | `1737DD8DB85623D844B6AD8364AA53F7D58143AE4D9030C11AB32F909A0E5F65` | Earlier simulator-timeout history; the terminal timeout is historical, not the latest result. |
| `ios-stdio-latest-review.md` | `C709EB2F474F889EFBEBE5A8ECC9FF2DF2108F5BA1AA4BAB0CF818E24BEF3698` | Earlier analyzer/tool-preparation failures on an older head; superseded by the clean focused run and passing integration on PR head `21c78c2...`. |

## Scope and limits

- This document is a source receipt for the requested iOS repair, plus the exact source mapping and main gates needed to prevent PR evidence from being mistaken for final main installer acceptance.
- No local build, test, analyzer, formatter, install, or dependency resolution was run. No artifact was downloaded. No CI was dispatched or rerun. No Git write operation was performed.
- Physical-device behavior and production signing are not established by hosted simulator/unsigned-package checks.
- Root owns the still-pending main installer run, final main integration receipt, merge follow-up, and cleanup.

## Final main installer and retirement receipt

This addendum supersedes the obsolete queued snapshot above. The immutable PR
source mapping is PR head `21c78c29000edf019639d2b70ae4be9168cfb05b`, synthetic
PR merge `120b6a037e189a18f99bb3bbf01d66ec17d0ed4f`, and actual main merge
`ea1a2c2705e271e400f217f40418b8364d906721`; GitHub's commit API reports the
same tree `f64925207ebe7c83a11960f7332464076f32c268`. At the December 4, 2026
documentation snapshot, `main` was
`b3c53351fd01cc3dd6996aa910e9bbbaa302098d`, a later docs-only descendant.
That snapshot is not a claim about the current branch tip or the source
validated by these merge-SHA runs.

Each workflow receipt below is terminal with conclusion `success`:

| Workflow | Run / attempt | Result | Exact jobs |
| --- | --- | --- | --- |
| PR App installers | `47291489460` / 1 | success | iOS `144900884385` success |
| PR UI regressions | `47291489505` / 1 | success | focused UI jobs success |
| PR host checks | `47291489464` / 2 | success | host job `144937968489` success |
| Main App installers | `47309803202` / 1 | success | 19 completed jobs: 18 success, conditional publish `145012545805` skipped; exact list below |
| Main UI | `47309803135` / 1 | success | all required jobs success |
| Main host | `47309803027` / 1 | success | all required jobs success |

The main installer attempt API records event `push`, exact source
`ea1a2c2705e271e400f217f40418b8364d906721`, status `completed`, conclusion
`success`, and final update `2026-12-04T11:22:31Z`. The attempt-scoped jobs
endpoint `GET /repos/azurekiln2333/qflistudio-next/actions/runs/47309803202/attempts/1/jobs?per_page=100`
returns `total_count: 19`. Every job has status `completed`; 18 conclude
`success` and the conditional publication concludes `skipped`. The workflow's
`publish-release.if` at that exact source accepts only the named release/preview
tags, so publication is skipped for this main-branch push.

| Exact job name | Job ID | Conclusion | Completed at (UTC, December 4, 2026) |
| --- | --- | --- | --- |
| Require GitHub-hosted execution | `144961943629` | success | `09:47:34Z` |
| Verify Node companion on ubuntu-24.04 | `144962009404` | success | `09:49:31Z` |
| Verify app with OHOS Flutter | `144962009407` | success | `09:50:02Z` |
| Verify core with OHOS Flutter | `144962009412` | success | `09:55:50Z` |
| Verify Node companion on windows-2022 | `144962009428` | success | `09:49:48Z` |
| Verify pinned Java foreground receiver | `144962009430` | success | `09:47:53Z` |
| Resolve the Flutter stable version | `144962009524` | success | `09:47:47Z` |
| Studio Git iOS integration test | `144962131377` | success | `11:22:30Z` |
| Verify and package Windows assistant | `144962131428` | success | `09:52:55Z` |
| macOS x86_64 DMG | `144962131482` | success | `10:38:12Z` |
| macOS arm64 DMG | `144962131497` | success | `10:33:09Z` |
| iOS unsigned IPA | `144962131506` | success | `10:44:24Z` |
| Windows arm64 installer | `144962131508` | success | `09:56:01Z` |
| Android release APKs | `144962131540` | success | `09:54:15Z` |
| Linux x64 packages | `144962131549` | success | `09:50:52Z` |
| Windows x64 installer | `144962131586` | success | `09:53:02Z` |
| Linux arm64 packages | `144962131636` | success | `09:50:14Z` |
| OHOS unsigned HAP and APP | `144962131732` | success | `09:55:46Z` |
| Publish verified release or preview | `145012545805` | skipped | `11:22:30Z` |

The main iOS job checked out the actual merge source, used Core
`06d9800e6f42a56c0103599e39118ef10ca881d5` and plugin
`697291a27818612ae9dc53d83d4f99fa5887908e`, and reported remote verification
at `11:20:15.639002Z`, all tests passed at `11:20:24.076680Z`, exit 0 at
`11:20:24.101786Z`, and reader restoration at `11:20:32.662414Z`. The
diagnostics artifact is ID `15835437093`, SHA-256
`d88b2c029d40385b9c6a5159670caddf9df5bef1cb59f63d0d77cbbee34c3031`; the
unsigned IPA artifact is ID `15832427309`, archive SHA-256
`c219a68df231af17739c084877322f3656365664ec8ec18680617b6e80a463cf`. These
are hosted archive digests. No production signing or physical-device result
follows.

The five preserved source files retain these raw SHA-256 values:

| File | SHA-256 |
| --- | --- |
| `cloud-validation.md` | `76abc5d1f779bd9f61286da55c403b63a9a81bae8081d1e2b24ef7693b369805` |
| `lead-cloud-runs.md` | `c12746c0c81722817445a50347f27914be756506ddbea712b8adc2df750963a4` |
| `ios-cancellation-research-handoff.md` | `fdeb97d88e1184193fc84880d35fdd88190f512035f346a741f9cfe572d6ef11` |
| `ios-final-source-receipt.md` | `a6e44b3c7a71fd2787b0577d49433f2adba822f27bc100f86701dd776fcdf812` before this addendum |
| `ios-stdio-latest-review.md` | `c709eb2f474f889efbebe5a8ecc9ff2df2108f5ba1aa4bab0cf818e24bef3698` |

On December 4, 2026, main documentation commit
`a0432acb2e45c242a730c59ebbf6bdb9380d451b` passed run `47342017842`,
jobs `145072007980` and `145072008665`. The writers released the worktree.
Root detached it at `21c78c29000edf019639d2b70ae4be9168cfb05b` and used
`git worktree move` to preserve it at
`E:/MyNewProjects/Temp/ARecyclerBin/qflistudio-next-agent-conversation-ui-20261201`.
Both copies of the before/after inventory matched, including all five raw
SHA-256 values above, two tracked modifications, three untracked reports and
21 ignored paths. The six adjacent scratch files stayed in the original parent.
Root removed the merged local and remote `feat/agent-conversation-ui` refs and
verified the remote ref was absent. Deferred wave 2 remains open.
