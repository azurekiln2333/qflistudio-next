# Bounded local transcript reader: acceptance handoff

## Scope and source pair

Source-only reconciliation of the saved candidate; no local execution, production edits, Git mutation, artifact download, or extra agent was used.

- App: `2c1275c421450fc154d58acea3f146624a2c9810`
- Core: `cc67ceafc97cf20df07b4868946a5ff875815e8d`
- Core tree: `67526efa13a899ff24a73aa45faf78b1c6c7ed37`
- Shared cursor engine: `qflistudio-core/lib/harness/local/transcript_cursor_engine.dart`
- Provider parsers: `qflistudio-core/lib/harness/local/{pi_log_reader,codex_log_reader,claude_code_log_reader}.dart`
- Exact resolver and lease: `qflistudio-core/lib/harness/local/{exact_source_resolver,exact_local_transcript}.dart`
- Hosted reader regressions: `qflistudio-core/test/agent_ui/local_harness_regression_test.dart`
- Hosted parser regressions: `qflistudio-core/test/agent_ui/local_provider_parser_regression_test.dart`

## Observable read bounds and behavior

- `readPage` clamps its byte window to 512 KiB, its event limit to 1–200, and its reverse scan to 200 records per call. Older-page cursors advance across empty metadata windows and retain a within-record continuation for multi-event rows. Fixed identity samples and boundary reads are additional small I/O, not counted in `bytesRead`.
- `readDelta` clamps each append read to 128 KiB, records and emitted events to at most 200 per call. It retains partial JSON/UTF-8, pending input and pending events, so a stopped producer's buffered burst can drain on later calls. A valid final JSON record without LF is emitted once; the later LF is not replayed.
- A record beyond 256 KiB becomes an explicit unavailable marker; the reader continues to later records and keeps older history reachable. Supported-source file/read errors propagate rather than appearing as empty success; failed operations leave the caller's cursor usable for retry.
- Pi history paging starts from the newest linked record and follows parent ancestry, excluding abandoned siblings. A live child of the selected leaf continues; a sibling append resets the old lease.
- Supported exact tuples are Pi `path / herdr:pi` and Codex `id / herdr:codex`. Codex resolution requires an exact UUID filename and matching initial `session_meta.payload.id`. Existing explicit local-file forms remain supported. The original tuple scopes the independent, read-only lease/cursors; the resolved path is used for I/O. Unknown tuples return unsupported rather than guessing from title, cwd, recency, or a decoy file.
- Each exact lease owns its page/live cursor. Hidden views stop later polling; an in-flight result is still delivered. Detaching one lease does not dispose another. Source errors remain surfaced/retryable; detected source-generation changes invalidate the lease and require reopening.

## Generation detection contract and limit

The cursor engine compares size, modification/change timestamps, and fixed 64-byte head/tail samples. It checks the fence before the unchanged-stamp shortcut and after parsing. Truncation, same-size timestamp changes, or changed samples invalidate a live cursor; history cursors use the same snapshot fence. Append growth with a matching prior fence is treated as append-only input.

This detects ordinary rotation/replacement and observed rewrites, but **cannot guarantee detection of an arbitrary same-size rewrite** that preserves both timestamps and every sampled byte. That case is observationally indistinguishable under this bounded portable-stat/sample contract. The documented contract is append-only logs plus best-effort bounded generation detection, not whole-file immutability or arbitrary rewrite detection. The regressions deliberately change middle bytes while preserving the 64-byte samples and assert detection via stat changes. They do not prove detection if all inspected stats are also preserved. Whole-history polling is not used to claim stronger guarantees.

## Regression evidence

App focused run [46656458358](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656458358), attempt 1: **success** on the App SHA above. Its `Local conversation regressions` job passed formatting, import-boundary check, Core analysis, and local Agent regression suites; hosted log reports `74` Dart files formatted with zero changes and `+691: All tests passed!`. The log includes passing cases for same-size middle rewrites (live and history cursors), bounded recent pages, partial UTF-8/JSON, burst draining, explicit oversized markers, read failures/retry, independent hidden leases, Pi ancestry/branch reset and exact Pi/Codex tuples.

Core check [46654460206](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460206), attempt 1: **success**, all seven jobs including main, legacy, canonical, relocated, screenshots, and negative fixture-root contracts. Core consumers [46654460207](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460207), attempt 1: official and OHOS jobs **success**. These are cloud correctness/build evidence for the stated immutable revisions; they are not local timings or device measurements.

Relevant retained GitHub artifacts (metadata only; none downloaded): App focused artifact `15491844889`, SHA-256 `98a57c688a00bc77e033c52c9fcb37aa9b94a3f5e71f3a656e7c72d40591f8f1`; Core main artifact `15490807913`, SHA-256 `1bd69c74b8d37e758228eb05235a7c9907f86f817fe367a033efa83c6d3aeeef`; Core official consumer `15492142149`, SHA-256 `a9d5fb0425b41d56bcf06d440b9a2adf1aa64f8419806416cfe8581df8eea713`; Core OHOS consumer `15491202444`, SHA-256 `5b299c4dcef2275428e31e61f734798a9480785dab2b6659890584e253785935`.

## Remaining gate and unmeasured performance

Installer workflow [46656500538](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538) targets the same App/Core pair. Attempt 1 is now a historical snapshot: 15 required jobs succeeded, while the iOS plugin test and both macOS runner acquisitions did not complete. Attempt 2 terminated **failure** at `2026-12-01 14:30:17Z`. The iOS job `142692130489` failed at `14:30:16Z`; macOS jobs `142692130026` and `142692130340` were cancelled before hosted-runner acquisition. The 15 previously successful required jobs were reused successfully. Do not claim packaging acceptance from this run. Pi6's workflow repair was reviewed, but hosted proof for its new candidate remains pending.

No product-open latency, memory use, frame timing, rendering cost, physical-device result, or benchmark was measured. The 512 KiB / 128 KiB / record-count bounds and hosted test pass establish bounded reader behavior and correctness only, not an elapsed-time performance improvement. Physical-device latency and production signing remain unverified.
