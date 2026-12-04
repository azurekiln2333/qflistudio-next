# Latest iOS simulator CI review — 2026-12-02

## Conclusion

**Latest iOS CI evidence is blocked at two separate gates.** Focused run `46879974567` stopped at Dart analysis before running its simulator regressions. Installer run `46879974692` failed while compiling the temporary patched Flutter tool; the actual plugin simulator integration test was skipped. Neither run is evidence of a VM-service hang or a failing Git plugin flow.

This is a read-only review of the requested runs and existing source. The only file this review creates is this report. It does not edit the CI helper/template, run local validation, or dispatch CI.

## Exact source and run identities

| Evidence | Exact revision / run / job | Result |
| --- | --- | --- |
| App head in both requested workflows | `2265aba9b2e4cd4a4cc94b926ca1463be1de8175` | Run head SHA in GitHub API |
| Focused `Agent conversation UI` run | `46879974567` | `completed/failure`, attempt 1 |
| Focused iOS job | `143456117416` | `completed/failure`; analysis step failed |
| Installer `App installers` run | `46879974692` | `completed/failure`, attempt 1 |
| Installer iOS integration job | `143456338367` | `completed/failure`; Flutter tool preparation failed; integration step skipped |
| Earlier analyzer run | `46872091040`, job `143428624465`, head `75f7f7f710e40c41c74a59c090c95a3a3d0e7fe4` | Analysis failed with 14 issues; tests did not run |
| Earlier `fakeAsync` run | `46852096050`, job `143359146435`, head `40fa8620cb4f1dc06c608745e40db36dc7d7917c` | Tests ran and failed 6 cases; exit 1 |
| Root's subsequent source repair | commit `3883c12ca5dd15ac3094cddbd8d781a6aa0159c7` | Changes only `tool/ci/prepare_ios_log_reader.py` and `tool/ci/flutter_ios_log_start_test.dart.template`; not part of either requested run |

The two latest workflow runs do **not** validate commit `3883c12ca5dd15ac3094cddbd8d781a6aa0159c7`. They ran on the earlier head above. Root owns subsequent CI.

## Focused run `46879974567` / job `143456117416`

The `Local conversation regressions` job in the same run succeeded. The failing iOS job checked out App head `2265aba9b2e4cd4a4cc94b926ca1463be1de8175` and pinned Flutter source revision `ab2912035e160d9cad6306df307576da6128ebdb`. Its shell runs `dart analyze` before `dart run test` (`.github/workflows/agent-conversation-ui.yml`, lines 53–64). Analysis emitted **12 issues** and exited `3` at `2026-12-02T12:20:51Z`; `set -euo pipefail` stopped the step, so the simulator regressions and source-restoration/negative-control steps were skipped.

Exact diagnostics from job `143456117416`:

- **Error**, generated `lib/src/ios/simulators.dart:590:36`: `The method 'cancel' can't be unconditionally invoked because the receiver can be 'null'.` Rule `unchecked_use_of_nullable_value`.
- **Warning**, generated `lib/src/ios/simulators.dart:591:26`: `The receiver can't be null, so the null-aware operator '?.' is unnecessary.` Rule `invalid_null_aware_operator`.
- **10 info diagnostics** in the injected test at generated lines 157, 159, 196, 198, 236, 238, 266, 268, 329 and 331: `omit_obvious_local_variable_types` or `specify_nonobvious_local_variable_types`.
- Terminal log: `12 issues found.` then `Process completed with exit code 3.`

### Source-line recommendation for root

The nullable cleanup diagnostics correspond to the fixture-guard cleanup inserted by `patched_source` in `tool/ci/prepare_ios_log_reader.py`: old lines 105–106 called `vmServiceDiscovery.cancel()` unconditionally and used `qfliStdioReader?.dispose()` after the fixture reader had been established. Keep cleanup type-safe on the nullable discovery and avoid redundant null-aware access on the non-null fixture reader. Root's later commit `3883c12` changes those expressions to `await vmServiceDiscovery?.cancel();` and `qfliStdioReader.dispose();` respectively.

The injected test template generated the 10 infos from its local declarations around old lines 157, 159, 196, 198, 236, 238, 266, 268, 329 and 331. Root's same later commit removes obvious inferred types and adds the two non-obvious local types. This is the relevant bounded source scope; it does not imply a test pass.

## Installer run `46879974692` / job `143456338367`

The exact App head was again `2265aba9b2e4cd4a4cc94b926ca1463be1de8175`. Seventeen required jobs succeeded; the sole failed required job was the iOS integration job. The conditional publish job was skipped. In the iOS job, simulator boot and the initial pinned-reader preparation succeeded, but the preparation step then invoked `flutter --version`, which built the patched Flutter tool and failed compilation. The log reports:

```text
../../_temp/flutter/packages/flutter_tools/lib/src/ios/simulators.dart:590:36: Error: Method 'cancel' cannot be called on 'ProtocolDiscovery?' because it is potentially null.
Try calling using ?. instead.
          await vmServiceDiscovery.cancel();
                                   ^^^^^^
Process completed with exit code 254.
```

Job `143456338367` step `Prepare the pinned simulator log reader` concluded failure. Step `Run the plugin integration test on the simulator` was skipped. Restore, Runner diagnostics, and evidence upload ran afterward; these cleanup steps do not make the integration test pass. Consequently this installer result is a **compile-time failure in the injected Flutter-tool patch**, not another VM-service wait timeout, plugin test failure, or observed app failure. The installer run does not reach the target integration assertion.

### Source-line recommendation for root

Keep the temporary patch's cleanup operations compatible with the pinned Flutter SDK's nullable types. Re-run the focused analyzer on the corrected head before treating a new installer dispatch as useful; then the installer must reach and pass `Run the plugin integration test on the simulator`. Do not treat simulator boot or a successful SDK patch-application command as integration acceptance.

## Prior failure comparison

### Analyzer blocker: `46872091040` / `143428624465`

On head `75f7f7f710e40c41c74a59c090c95a3a3d0e7fe4`, analysis reported **14 issues** and exit `2`: one `invalid_null_aware_operator` warning at generated `simulators.dart:591:26`, two info diagnostics in `simulators.dart` (public API type annotation and obvious local type), and 11 test-template type-annotation infos. The job did not reach `dart run test`. This is the same general kind of stop-at-analysis blocker as the latest focused run, but the exact issue count and nullable mismatch changed; do not merge the two diagnostic sets.

### `fakeAsync` regression: `46852096050` / `143359146435`

On head `40fa8620cb4f1dc06c608745e40db36dc7d7917c`, analysis passed with no errors, and the test command ran. The run reached `+56` passing tests and ended at `+56 -6`, exit `1`. The six failures were the two stdout/stderr early-URI cases, fresh-file/stale-URI handling, bounded next-tick read, oversized-line rejection, and mismatched-bundle rejection. The logged failure pattern was `Expected: true` / `Expected: false`, `Actual: <null>` in cases awaiting the asynchronous launch result while the fake clock advanced.

Source line recommendation: inspect the `fakeAsync` cases and settling helper in `tool/ci/flutter_ios_log_start_test.dart.template` around lines 152–184, 189–285, 325–345 and 378–383. In particular, preserve an explicit settle of the `ProtocolDiscovery` zero-delay throttle timer and subsequent microtasks after advancing the periodic file-poll timer. The current template calls `_settle(async)` around its `async.elapse(...)` sites; that later source is not proof the old head passed, and only a new hosted run can verify it. These earlier test failures are distinct from the latest run, which never entered the tests.

## Root-owned next verification

1. Run the focused workflow on the repaired App commit `3883c12ca5dd15ac3094cddbd8d781a6aa0159c7` (or its later root-owned head). Confirm analysis is clean and the requested simulator regressions execute, source restoration completes, and the negative control rejects original source.
2. Run the installer matrix on the resulting exact App/Core pair. Confirm iOS tool preparation compiles, the actual plugin simulator test runs and passes, and every required installer job is green on that same App SHA.
3. Preserve the distinction between a successful focused source regression and package-level installer acceptance. No device, production-signing, or release claim follows from these logs.

## Evidence links

- [Focused run 46879974567](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46879974567) · [job 143456117416](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46879974567/job/143456117416)
- [Installer run 46879974692](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46879974692) · [iOS job 143456338367](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46879974692/job/143456338367)
- [Earlier analyzer run 46872091040](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46872091040) · [job 143428624465](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46872091040/job/143428624465)
- [Earlier fakeAsync run 46852096050](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46852096050) · [job 143359146435](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46852096050/job/143359146435)
- Root repair commit `3883c12ca5dd15ac3094cddbd8d781a6aa0159c7` — two source files only.
