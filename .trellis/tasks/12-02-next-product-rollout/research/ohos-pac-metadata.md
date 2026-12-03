# OpenHarmony App Pack `pac.json` metadata contract

## Finding

The root `pac.json` is an optional App Pack metadata member. The pinned OpenHarmony packing-tool source documents its exact filename and how App Pack includes it. It does **not** define a privacy-manifest schema. The inspector accepts only the exact root member name, bounds its decoded size and container depth, and requires syntactically valid UTF-8 JSON. It does not assign meaning to the JSON fields.

## Official source receipts

Repository: [`openharmony/developtools_packing_tool`](https://github.com/openharmony/developtools_packing_tool)

Immutable source commit: [`b2aa3f6abcdb0f2d3a63f5220019465e412fe22a`](https://github.com/openharmony/developtools_packing_tool/commit/b2aa3f6abcdb0f2d3a63f5220019465e412fe22a)

- `README_zh.md:80-99` documents `--pac-json-path` as an optional App Pack argument and requires the input filename to be `pac.json`.
- `README_zh.md:117-131` documents the same optional argument for `multiApp`. It states that the final APP contains this file only when supplied through `--pac-json-path`; a `pac.json` inside an input APP is not copied into the final APP.
- `packing_tool/frameworks/include/constants.h:109-124` defines the parameter key `pac-json-path` and archive member name `pac.json`.
- `packing_tool/frameworks/src/app_packager.cpp:508-519` validates the input filename against `pac.json`.
- `packing_tool/frameworks/src/app_packager.cpp:748-778` adds the supplied file to the APP archive under the root member name `pac.json`.
- `packing_tool/frameworks/src/app_packager.cpp:700-728` adds HAP members by basename at APP root.

The [official OpenHarmony package-structure documentation](https://github.com/openharmony/docs/blob/f41b9345badd47c7ab0c263344cd7f4b5a549afb/en/application-dev/quick-start/application-package-structure-stage.md#L47-L56), at immutable docs commit [`f41b9345badd47c7ab0c263344cd7f4b5a549afb`](https://github.com/openharmony/docs/commit/f41b9345badd47c7ab0c263344cd7f4b5a549afb), describes an App Pack as the `.app` release package, with `pack.info` describing HAP/HSP members and application/module identity. It does not specify a `pac.json` payload schema.

## Bounded acceptance

`tool/ci/check_ohos_app.py` permits exactly one optional `pac.json` at APP root, alongside the existing root `pack.info`, optional `pack.res`, and sole entry HAP. It rejects a renamed, case-changed or nested `pac.json`, duplicate names, unsafe/non-regular ZIP members, every other unexplained root payload, and all signing records/bytes.

For `pac.json`, the inspector requires a nonempty file no larger than 1 MiB both by archive metadata and streamed decoded bytes. It requires UTF-8 JSON and rejects duplicate object keys and non-standard numeric constants. `MAX_APP_METADATA_DEPTH = 64` limits nested arrays and objects, counting the outermost container as depth 1. An iterative scan enforces this limit before JSON decoding and ignores delimiters inside quoted strings, including escaped quotes and backslashes. The JSON decoder still rejects malformed syntax. This resource bound is inspector policy, not an upstream content schema or a Python parser limit.

The root metadata is outside the entry HAP. A `pac.json` inside either HAP remains part of the standalone-HAP versus packaged-HAP member comparison. The native API 3, ARM64, export, CA, bundle/version, unsigned ZIP-layout and exact HAP payload checks remain active.

Hosted-only regression sources cover absent and present metadata, generic object and array JSON (no invented schema), malformed/duplicate JSON, encoding errors, size limits, exact root name, duplicate/case-colliding names, symlinks, unrelated/signing members, HAP payload equality, and ABI/signing checks remaining active. The depth repair adds explicit boundary, escape and decoder-order cases described below.

## Failure evidence motivating the repair

GitHub run [`46826755775`](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46826755775), OHOS job `143283870891`, built both unsigned packages and passed the earlier HAP/native checks. The inspector then rejected the official App Pack output solely because root `pac.json` was not in its member allowlist: `APP contains unexplained or signing members outside entry HAP and metadata: 'pac.json'`. The optional-root metadata support repairs that packaging failure.

## Narrow helper failure: run 46877253316

Status: **READY for the lead's scoped commit and hosted validation.** The depth guard and regression sources are saved. This is a source handoff, not a new CI result.

### Immutable failure receipts

Read through GitHub API job metadata and streamed log text. No log or artifact was saved locally.

| Fact | Observed value |
| --- | --- |
| Repository | `azurekiln2333/qflistudio-next` |
| Run | [`46877253316`](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46877253316), completed / failure |
| PR head | `2e408e75ca37730726fb3bbc6385a354fa89b2a0` |
| Checked-out PR merge revision | `a7072e4d651ef532153b2cd03923382fafcb3991` |
| PR base revision shown by checkout | `a22773e89f6a04bfcb3006342c10da84fd1217cb` |
| Job | [`143447989049`](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46877253316/job/143447989049), `Verify app with OHOS Flutter`, completed / failure |
| Passed steps | Complete package analysis and complete package test suite |
| Failed step | Step 10, `Test the CI helper scripts` |
| Interpreter | `Python 3.13.18`, logged at `2026-12-02T12:08:28.2243440Z` |
| Helper results | Plugin provenance: 18 passed. Git payload: 19 passed. OHOS inspector: 52 run, 1 failure. |

The sole failing case is `OhosAppTests.test_optional_root_pac_json_must_be_valid_unique_json`, for `b"[" * 1100 + b"]" * 1100`. At the reviewed revision, the case expects `JSON nesting exceeds parser limit`. The traceback names test line 216 and `assert_invalid` line 120, then reports:

```text
2026-12-02T12:08:30.1150618Z AssertionError: (<class 'check_ohos_app.InspectionError'>, <class 'check_git_payload.PayloadError'>, <class 'zipfile.BadZipFile'>) not raised
2026-12-02T12:08:30.1151334Z Ran 52 tests in 0.254s
2026-12-02T12:08:30.1151523Z FAILED (failures=1)
```

### Root cause and source repair

The previous test treats Python's JSON decoder recursion limit as the metadata depth contract. The hosted Python 3.13.18 decoder accepts the valid 1,100-level array, so `RecursionError` never reaches `parse_json`'s exception handler. A parser exception handler alone does not impose a deterministic nesting limit.

`tool/ci/check_ohos_app.py` now defines the explicit 64-container policy in `MAX_APP_METADATA_DEPTH`. `check_optional_app_metadata` decodes the bounded UTF-8 bytes, calls `check_metadata_json_depth`, and only then calls `parse_json`. The scan uses constant auxiliary state rather than recursive traversal. Depth 65 fails as `InspectionError` with `<app>/pac.json: JSON nesting exceeds 64 containers`. The existing labeled parser-recursion handler remains a fallback. No interpreter version, process recursion setting, package identity, signing profile or workflow changes are needed.

`tool/ci/test_check_ohos_app.py` removes the parser-limit assumption from the generic invalid-JSON table and adds:

- Arrays, objects and mixed containers at depths 63, 64 and 65. The first two pass with identical HAP payload digests and both native inspections. Depth 65 fails before native checks.
- The exact 1,100-array hosted failure fixture. A mocked decoder must never be called, proving the guard rejects excessive depth before decoding.
- Depth-64 metadata with brackets/braces in keys and values, escaped quotes, backslashes before quotes, and a trailing backslash. These strings do not increase container depth.
- A simulated decoder `RecursionError`, which must retain the member label and existing fallback error text, without depending on a runtime-specific parser limit.
- Mismatched delimiters and an unterminated string, which must still fail JSON syntax validation after the pre-scan.

Lesson for future maintenance: define resource-depth policy explicitly and test its own boundary. Do not use a chosen payload depth to predict an interpreter's recursion failure. This owned research note records the contract; repository-spec edits remain outside this worker's three-file scope.

### Handoff and validation boundary

Owned paths are only `tool/ci/check_ohos_app.py`, `tool/ci/test_check_ohos_app.py`, and this research note. Existing edits in these files are preserved, and no other paths are edited. The lead owns every Git operation, commit, push, PR, CI dispatch and integration.

The existing `Test the CI helper scripts` workflow step already runs the following command **on GitHub only**:

```sh
python3 -m unittest discover -s tool/ci -t tool/ci -p 'test_check_ohos_app.py' -v
```

No local validation, build, test, formatting, installation, product execution, download, Git operation or CI dispatch was performed for this continuation. The new source has no hosted result yet. The lead must record the new exact head, run ID and helper-job conclusion after committing and pushing. Package checksums and signing evidence remain with the separate hosted packaging/signing acceptance; this helper failure produces none.

