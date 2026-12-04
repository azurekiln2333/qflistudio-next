# JSON product support audit — source decision evidence

Date: 2026-12-04.
Active task: `.trellis/tasks/12-02-cross-app-toolchains`.
Status: **READY as decision research only. No authority adoption.**

## 1. Decision finding

The inspected JSON product still targets Android minSdk 24 and distributes
ARMv7, ARM64 and x86_64 APKs plus a three-ABI AAB. Its Android manual
validation/formatting and Run routes select a shared host that requires API
29+ and a 64-bit product process. The normal installer workflow does not
stage that shared backend. These are two independent source-level gaps.

Recommend a narrow, reviewed amendment that explicitly permits the real
app-local legacy product backend on API 24–28 and on 32-bit product processes.
Keep exact standalone-worker/runtime equality mandatory for shared-supported
API 29+/64-bit execution. Select the route before starting execution. A failed
shared execution must never retry through the legacy parser.

This recommendation is not the frozen rule. A5 currently requires standalone
backend equality for the advertised operations without this legacy exception.
This audit does not amend A5, approve runtime pins, activate implementation,
change JSON routing, or establish package availability or hosted acceptance.

## 2. Immutable source receipt

### 2.1 Contract authority

- Repository: `qflistudio-next`.
- Commit: `67b384e0be946af43796852ceb920f15ee0b5c42` (A5).
- File: `.trellis/tasks/12-02-cross-app-toolchains/design.md`.
- Git blob: `40c81bc0e2da3c9339ecaab8c0069627d92c637a`.
- Source checkout: `E:/MyNewProjects/Temp/qflistudio-next-link-inputs-20261204`.
- Checkout HEAD observed during the audit:
  `5fd42d5127c22d735603470436127cfd6da31e37`.

The audit read the exact A5 Git object, not an inferred contract from the
newer checkout HEAD or an uncommitted proposal.

A5:112–123 states:

> For JSON, this equality applies to the runtime and trusted worker that perform
> the advertised `validate` and `format` operations. The JSON product and the
> extension must package and execute the same standalone worker and same-ABI
> runtime bytes for those operations. JSON may keep its Flutter editor's
> incremental parser for editing; that parser is not the advertised execution
> backend. Hosted parity tests must compare editor and shared-worker semantics,
> including errors, Unicode, limits and formatting. Record exact runtime source,
> build inputs, worker and per-ABI output hashes in both package inventories.
> Sharing Dart source or a Dart version label alone is insufficient. This scope
> clarification approves the shared-backend architecture, not an unreviewed VM
> revision or a separately rebuilt substitute. The JSON owner fixes immutable
> runtime pins and integrates the backend into both products before availability.

Other controlling A5 passages:

- A5:94–97 requires exactly one universal extension APK with `arm64-v8a` and
  `x86_64`. Extension splits require a later revision. This does not itself
  prohibit the existing product's per-ABI APKs or AAB.
- A5:108–110 requires the same pinned runtime inputs and same-ABI artifacts.
- A5:125–140 requires actual foreign-native-directory execution from Next's
  app process under Next's UID, API 29+ and actual 16 KiB-page x86_64 coverage.
- A5:907–913 requires complete format artifacts, separate user-approved apply,
  and JSON parity for duplicates, Unicode/surrogates, numbers, pointers,
  diagnostics/positions, depth/node limits and bounded output before advertising.

### 2.2 JSON snapshot and concurrent-owner changes

Canonical source checkout:
`E:/MyNewProjects/QFLIProjects/qflistudio-json`.
Branch observed: `feat/cross-app-toolchains`.

HEAD advanced while the source audit ran:

| Revision | Observed meaning |
|---|---|
| `1895bea2ddae6f5039196043a17f44fd496e82a3` | Initial observed HEAD, `fix(toolchain): parse real APK ZIP and manifest records` |
| `13136e0b316df5b5c1217009b67d4d64d71ca528` | Owner updated accepted Core pins, `build(core): pin accepted toolchain implementation` |
| `fe11307ddd16e5d4fac983165a2922b74b992988` | Final inspected source snapshot, `docs(toolchain): record Core acceptance and integration gates` |

`13136e0` changed Core references, not the product support or routing logic.
`fe11307` changed the task record and added integration research only. The
implementation/workflow blobs below are the exact reviewed objects at the
final snapshot. No later branch state is represented by this receipt.

All JSON line references below use `fe11307`, unless marked historical.
Paths are relative to the JSON repository root.

| File | Git blob |
|---|---|
| `android/app/build.gradle.kts` | `475e53422ae6fb874a3f998ae1daf5849d42eb94` |
| `android/toolchain/extension/build.gradle.kts` | `f3e257bb89adc6318c5406f0d7cf250ac02e0135` |
| `.github/workflows/app-installers.yml` | `ca9aff0a02c15de966557c2f697a2a05883eed0d` |
| `.github/workflows/json-toolchain-runtime.yml` | `40039f3fc3a9b473b888930cb93bd8fd21a42b24` |
| `android/app/src/main/kotlin/com/example/qflistudio/c/JsonWorkerHost.kt` | `25dfc000d7e5dea619e301bfce1db7b73f5902a9` |
| `android/app/src/main/kotlin/com/example/qflistudio/c/MainActivity.kt` | `5539d518fc4f4443d8f433a6a0b50c6a0d251480` |
| `lib/main.dart` | `e84eaeb766de4bb1a8299ed7e2e6630b9b0df31d` |
| `lib/json/json_shared_execution.dart` | `ffc4b0b7cda5d6ad740ce4b0d852672a69eed667` |
| `lib/json/json_runner.dart` | `aff6d1c0130fac580c1666b94e2d7751a6ff2fe7` |
| `lib/json/json_document_page.dart` | `5577c93197d6b32ae2c80629cdfad3b51a6b8b33` |
| `lib/json/json_tools.dart` | `acd1f0dd154a4a07292b40f45975d30c64ee8f94` |
| `lib/json/json_workbench.dart` | `f20eb5787b00942066929b40c455605f961800a6` |
| `lib/json/json_toolchain_adapter.dart` | `d921cf4caf6b832a6c6c1653eda7e0fb6b6a0abe` |
| `lib/json/json_analyzer.dart` | `0d8dc67d2f1cc00080dcf0c3ea5a0f61554c69f9` |
| `toolchain/json_worker.dart` | `e4f91e49d0c4736dd383179cf37acaa8ffa80e70` |
| `toolchain/capabilities.json` | `83b5d2dc313ec9557d3c1a603ad04fb5dd1149c3` |
| `toolchain/android-runtime/runtime.lock.json` | `982a85c2c1c19454a04845ea4b289ce444df7496` |
| `tool/ci/package_platform.py` | `f8377b9787b0d474a61dc64c5339823d6de249e4` |
| `tool/ci/compare_json_toolchain_payloads.py` | `2565ffd0c4faf14d9d2b2b1a8bd1021ff13c218a` |
| `test/json_toolchain_adapter_test.dart` | `47d98882337d04ca7d5263be53add22d2deec103` |

The JSON worktree listing showed only the canonical active checkout and these
historical detached JSON worktrees:

- `E:/MyNewProjects/Temp/ARecyclerBin/qflistudio-json-claude-rules-20261202`
  at `2261a494c271cb20df4c118c8b492cd8d73d06a5`.
- `E:/MyNewProjects/Temp/ARecyclerBin/qflistudio-json-readme-20261202`
  at `a58e1b22641961a0cde524b68627c9059a5156f4`.

No active JSON Temp implementation worktree was registered. The similarly
named `qflistudio-json-nextcontract-20261202` directory contained contract
research copies, not a Git worktree. Neither those copies nor recycled
worktrees supplied the current product facts.

### 2.3 Supporting upstream identities

The JSON installer pins official Flutter 3.50.0 at
`ab2912035e160d9cad6306df307576da6128ebdb`
(`.github/workflows/app-installers.yml:24–25`). At that exact revision:

- `packages/flutter_tools/gradle/src/main/kotlin/FlutterExtension.kt:25–26`
  defines `val minSdkVersion: Int = 24`.
- File Git blob: `dfce6d1deb8ff53f0fa5e12292fd2735bea6a54d`.
- The audit read this source text and metadata through the GitHub source API.
  It did not acquire or execute a Flutter SDK.

The accepted Core pin in the reviewed workflow is
`97cad7ed134f6f9f3f1dae00a1a4a51586b4a524`
(`app-installers.yml:23`, `json-toolchain-runtime.yml:292`). Core's exact
`pubspec.yaml` blob is `ad088eb5dcaac2e5b0fdb77afdd5bdaa02f385f2`.
It retains Git plugin `697291a27818612ae9dc53d83d4f99fa5887908e`.
That plugin's `android/build.gradle`, blob
`c6beca4a2e149d9c4997b912aa5a047fa970b728`, declares `minSdk = 24`
at line 37. This is supporting source evidence, not an installed merged-
manifest inspection.

## 3. Current support and packaging facts

### 3.1 minSdk 24 and three product ABIs

`android/app/build.gradle.kts:43` uses `flutter.minSdkVersion`; it does not
contain a literal product `minSdk = 24`. The pinned Flutter definition above
resolves that source default to 24. The product still uses its Flutter target
SDK at line 44. No lowered target SDK is proposed.

`.github/workflows/app-installers.yml:213–220` builds:

- per-ABI APKs with `--split-per-abi` and target platforms
  `android-arm,android-arm64,android-x64`;
- an AAB with the same three target platforms.

`tool/ci/package_platform.py:260–274` requires each product APK's native ABI
inventory to equal its filename ABI, and requires all three ABIs in the AAB:

| Product output | Required native ABI inventory |
|---|---|
| `qflistudio-json-android-armeabi-v7a-debug-signed.apk` | `armeabi-v7a` only |
| `qflistudio-json-android-arm64-v8a-debug-signed.apk` | `arm64-v8a` only |
| `qflistudio-json-android-x86_64-debug-signed.apk` | `x86_64` only |
| `qflistudio-json-android-universal-debug-signed.aab` | All three ABIs |

The AAB's `universal` filename is not an install-tested universal APK. Actual
AAB delivery and the resulting installed native directory need separate tests.
The packages use the project debug key, not production signing
(`android/app/build.gradle.kts:49–54`, `package_platform.py:275`).

### 3.2 Narrow shared-host support

`JsonWorkerHost.kt:135` requires both `SDK_INT >= 29` and
`android.os.Process.is64Bit()`. It then uses the product's own
`nativeLibraryDir` and reads its packaged manifest/capabilities (`:136–144`).
`MainActivity.kt:11–20` registers this host unconditionally when configuring
the Flutter engine; the Gradle payload opt-in is not a Dart dispatch policy.

`JsonWorkerHost.kt:502` selects the first device `SUPPORTED_ABIS` entry in its
supported set. That set is exactly `arm64-v8a` and `x86_64` (`:842`). Its
manifest validation requires both ABI declarations, while it checks installed
native bytes for the selected ABI (`:499–532`). Device-supported ABI is not
proof of the product process ABI or of the installed split's native payload.

The extension declares `minSdk = 29`
(`android/toolchain/extension/build.gradle.kts:144`) and exactly two ABIs
(`:64`). The hosted driver build uses `ANDROID_PLATFORM=android-29`
(`json-toolchain-runtime.yml:197–204`). The driver CMake configuration rejects
other Android ABIs (`toolchain/android-runtime/CMakeLists.txt:54–60`).

These are implemented support/build boundaries. They do not prove that every
locked VM binary inherently requires API 29, nor establish API 24–28 standalone
compatibility by removing a guard.

### 3.3 Dispatch covers the actual product actions

`JsonSharedExecution.isSupportedPlatform` tests only `Platform.isAndroid`
(`lib/json/json_shared_execution.dart:16`). It does not test API, process
bitness, installed native ABI, or packaged backend availability.

| Product surface | Exact dispatch evidence |
|---|---|
| Run / JSON preview | `json_runner.dart:50–60,87–90`: Android selects shared `format`; the local parse path at `:62–71` is otherwise used |
| Terminal `json check` and `json format` | `json_runner.dart:261–294`: Android selects shared validate/format |
| Document manual validation | `json_document_page.dart:59–61,128–141`: Android selects the shared validation task |
| Document formatting | `json_document_page.dart:247–250` creates `JsonOperationTask`; shared selection is in `json_tools.dart:182–207` |
| Tools formatting | `json_tools.dart:182–207`: `JsonOperation.format` selects shared on Android |
| Incremental editor diagnostics / structure | `json_document_page.dart:92–110` and `json_analyzer.dart:32–45` use local `JsonWorkbench.inspect` |
| Other existing terminal / Tools transformations | `json_runner.dart:296–315`, `json_tools.dart:66–100` retain local operations |

`lib/main.dart:26–40` wires the real profile to this runner, analyzer,
document page, Tools tab and terminal delegate. The profile's
`runtimeStatus: 'available'` at line 34 is not shared-runtime acceptance proof.

Current native failures are reported, not silently retried through the parser
(`json_shared_execution.dart:12–14,125–144`, `json_runner.dart:79–98,160–169`,
`json_tools.dart:238–251`). The defect is unsupported applicability and missing
payload integration, not an existing silent fallback.

### 3.4 Normal installer versus universal comparison gap

Shared payload packaging is opt-in:

- `android/app/build.gradle.kts:10–22` enables it only when the property
  `jsonSharedWorker` equals `true`, requiring an absolute runtime root.
- `:57–69` adds runtime `jniLibs`/assets and legacy native extraction only
  in that case.
- `:72–95` checks both 64-bit runtime inputs and the three worker source paths.

The normal installer workflow and its app-setup action do not stage the JSON
runtime or set `jsonSharedWorker`/`runtimeRoot`. Their native prepare work is
not JSON shared-runtime staging. Thus a successful normal source build would
not, by these definitions, acquire the required shared payload. On API 29+
64-bit, the host proceeds to open assets absent from this packaging path;
missing assets lead to reported failure (`JsonWorkerHost.kt:137–144,204–206`).

The separate runtime workflow does stage a runtime, enables both properties,
and builds a two-ABI universal product APK
(`json-toolchain-runtime.yml:366–373`). It compares that APK with the universal
extension and common stage (`:381–397`). It does not cover the three normal
product APKs, their AAB, or device-targeted AAB installation.

The comparator explicitly calls itself internal byte-comparison evidence,
not an availability gate (`compare_json_toolchain_payloads.py:3–7`). It
requires the complete two-ABI stage (`:203–240`) and the identical controlled
member set in each APK (`:417–434`). It cannot be pointed unchanged at a
one-ABI product APK or AAB. A selected-ABI product projection needs explicit
coverage, not relaxation of the extension's universal-package requirements.

## 4. Full platform / process ABI applicability matrix

This is source behavior and a proposed policy, not device-test results.
"Staged" means the separate workflow's shared payload is present. It does not
mean the runtime, signer or Next-UID gates have passed.

### 4.1 Android product matrix

| Platform / installed product | Actual product process | Current shared selection and host result | Proposed bounded applicability |
|---|---|---|---|
| Android below API 24 | Any | Outside the product's reviewed minSdk source boundary | No new support claim |
| API 24–28, ARMv7 product on a compatible 32-bit ARM device | 32-bit ARM | Android selects shared; host rejects API/bitness | Select app-local legacy before shared execution |
| API 24–28, ARMv7 product on an ARM64 device that supports 32-bit apps | 32-bit ARM | Still selects shared; device ARM64 support does not change the process; host rejects | Select app-local legacy |
| API 24–28, ARM64 product | 64-bit ARM | Selects shared; host rejects API <29 | Select app-local legacy |
| API 24–28, x86_64 product | 64-bit x86_64 | Selects shared; host rejects API <29 | Select app-local legacy |
| API 29+, ARMv7 product on a compatible 32-bit ARM device | 32-bit ARM | Selects shared; host rejects 32-bit process | Select app-local legacy |
| API 29+, ARMv7 product on an ARM64 device that supports 32-bit apps | 32-bit ARM | Selects shared; host rejects despite a device-supported 64-bit ABI | Select app-local legacy |
| API 29+, normal ARM64 product without staged shared payload | 64-bit ARM | Passes API/bitness, then lacks required packaged backend | Product claiming shared support must fail its package gate; no parser retry after shared selection |
| API 29+, staged ARM64 product | 64-bit ARM | Passes platform precondition; inventory/runtime/protocol checks still apply | Select shared after explicit applicability decision; retain all shared gates |
| API 29+, normal x86_64 product without staged shared payload | 64-bit x86_64 | Passes API/bitness, then lacks required packaged backend | Same package failure rule; no parser retry |
| API 29+, staged x86_64 product | 64-bit x86_64 | Passes platform precondition; further checks still apply | Select shared; require hosted runtime and actual 16 KiB-page evidence |
| Product split with ABI incompatible with the device, or ARMv7 on a 64-bit-only device | No compatible installed process | Installation/execution is outside this source matrix | Do not claim emulation or translation support |
| 32-bit x86 or another ABI not present in the product matrix | Unprovided product ABI | No matching product/runtime output in the reviewed matrix | No new support claim |
| AAB delivery | ABI of the actual installed APK set and process | Inherits the corresponding row above; AAB filename does not select the backend | Test real generated APK sets and process ABI, not only bundle contents |
| Universal two-ABI comparison product APK | Actual installed ARM64 or x86_64 process | Same API gate as above; byte comparison alone is not execution | Use only as an additional comparison fixture, not replacement split/AAB evidence |

A product on a device capable of multiple ABIs must select by its actual
installed process ABI and native payload. Do not derive a shared route from
`Build.SUPPORTED_ABIS` alone. Do not run a 64-bit worker as an ad hoc bypass
for a 32-bit product route; that would be separate reviewed support work.

### 4.2 Other product platforms and extension applicability

The normal product workflow lists Windows x64, Linux x64, macOS universal,
iOS arm64 and Android multiabi (`app-installers.yml:93–116`), plus its separate
OHOS job (`:281` onward). The JSON native contract retains OHOS arm64-v8a.
This is packaging scope, not runtime acceptance for these platforms.

| Platform / package scope | Current product execution selector | Proposed amendment effect |
|---|---|---|
| Windows x64 | Non-Android local product backend | None |
| Linux x64 | Non-Android local product backend | None |
| macOS ARM64 / x86_64 universal product | Non-Android local product backend | None |
| iOS arm64 | Non-Android local product backend | None |
| OHOS arm64 product | Non-Android local product backend; capability document's OHOS profile has empty actions/commands and `delivery=none` | None; no OHOS interop support is adopted here |
| Web / other platforms | Not established by this six-platform installer audit | No new portability claim |
| Android extension on API <29 | Extension minSdk excludes installation | No legacy extension variant is proposed |
| Android extension on API 29+, supported 64-bit ABI | Universal extension remains subject to A5's package, signer, Next-UID and runtime gates | Preserve all existing gates |
| Android extension for a 32-bit caller route | Current JSON shared product host rejects 32-bit product processes; no ARMv7 extension runtime is provided | Do not advertise a legacy cross-app execution profile |

## 5. The actual legacy product backend

The app-local path is a complete existing product implementation, not merely
syntax highlighting or a generic substitute JSON decoder:

- `JsonWorkbench.inspect` parses JSON, produces nodes and diagnostics, and
  maps positions using UTF-16 source offsets and CRLF-aware line handling
  (`json_workbench.dart:123–142`).
- `_JsonParser` enforces duplicate-key, node/depth, pointer-aggregate and
  numeric rules (`:535–665`). Integers use `int.tryParse`; unsupported values
  fail rather than silently becoming imprecise doubles (`:619–634`).
- `JsonWorkbench.pretty` guards supported values and bounded output, then
  uses `JsonEncoder.withIndent('  ')` (`:34–97`).
- Tools operations execute this parser/formatter (`json_tools.dart:66–100`).
  The local task owns a stoppable isolate (`:220–235`).

Historical Run receipt before its shared-route change:

- Commit: `0a62bf97feb551dab35ce5c083a0b7a627e5063f`.
- File: `lib/json/json_runner.dart`.
- Blob: `c8b5527782b02c8a1a9ee0a5f12556918f05e70a`.
- Lines 27–39 check file bytes, decode UTF-8, call
  `compute(JsonWorkbench.inspect, source)`, and return real formatted output
  or diagnostic failure.
- Lines 110–133 implement local terminal check/format and other transformations.

The relevant later routing commits are:

| Change | Exact commit |
|---|---|
| Android Tools formatting through shared worker | `0a62bf97feb551dab35ce5c083a0b7a627e5063f` |
| Android Run and terminal through shared worker | `77bbbe9ae5ad2e2cb50417f2b0c671f14b140826` |
| Document actions through shared worker | `ab6f4d89c0fc2e03f1d87c41f96dc2b4b4b052fd` |
| Original workbench implementation | `a5d77169d8d84ec4867a4ccfe8ca3a8e41c52990` |

The standalone worker itself calls `JsonToolchainAdapter.execute`
(`json_worker.dart:71–74`). The adapter strictly decodes UTF-8 and calls the
same `JsonWorkbench.inspect` (`json_toolchain_adapter.dart:82–113`), with
validation and complete formatting at `:115–133`. Its initial implementation
commit is `c925e05c17fca9a0f0673ef4e0bcfb1c25e7fe9b`; the worker's is
`981c45b3766ab1bb8195da7e88d54c109452f0b9`.

This makes a bounded legacy product route technically concrete. It does not
make in-process Flutter execution byte-identical to the standalone VM. Under
unchanged A5 it cannot be called shared-backend compliance.

## 6. Resource-limit discrepancy: UTF-16 versus UTF-8

This distinction must remain an explicit decision item, not disappear inside
a platform-support amendment.

| Boundary | Exact source and unit |
|---|---|
| Editor/parser text admission | `JsonWorkbench.maximumLength = 2 * 1024 * 1024` at `json_workbench.dart:34`; `source.length` check at `:123–128` counts UTF-16 code units |
| Local Tools text admission | `json_tools.dart:66–69` compares both input strings' `.length` with that value: 2 Mi UTF-16 code units |
| Existing Run/file terminal admission | File-byte checks at `json_runner.dart:43–48,258–265`: 2 MiB bytes |
| Shared adapter admission | `json_toolchain_adapter.dart:68–90` checks 2 MiB UTF-8 bytes before strict decoding |
| Shared task admission | `json_shared_execution.dart:84–87` applies the same byte cap before the MethodChannel execution request |
| Shared worker stdin | `json_worker.dart:46–69` consumes through EOF and retains at most that byte budget; overflow wins before parsing |
| Formatted output | `json_workbench.dart:37,48–54`: 4 Mi UTF-16 code-unit budget, not a 4 MiB byte cap |

For example, a JSON string containing 700,000 `界` characters is 700,002
UTF-16 code units, but 2,100,002 UTF-8 bytes. It satisfies the local text
admission bound while exceeding 2,097,152 bytes. Resource shape and output
limits still apply independently.

File-based legacy Run already has the byte cap. The mismatch specifically
matters when comparing in-memory editor/Tools admission with shared execution.
Do not report those outcomes as equivalent. Do not silently reduce an existing
text surface's support by applying a new byte limit under a compatibility fix.

A reviewed decision must either preserve and document surface-specific limits,
or separately authorize a deliberate limit change. Parity cases must identify
the intended admission domain and refusals. Shared execution failures must not
retry locally to hide the difference.

## 7. Proposed bounded amendment scope — not adopted

Amend A5's JSON paragraph at 112–123, with matching acceptance clarification
at 907–913. This is a proposal for the contract owner to review.

### 7.1 Explicit legacy applicability

Permit an app-local legacy product implementation only for these Android
product environments:

1. API 24–28, for retained compatible product ABIs.
2. API 29+, where the installed product process is 32-bit, including an ARMv7
   installation on a 64-bit-capable device.

Keep non-Android product behavior outside the new exception. Do not create
legacy extension actions or broaden the cross-app available set.

Before any operation starts, select an explicit route using reviewed product
policy/build metadata, Android API, actual process ABI/bitness and the
installed package's intended backend. Record or expose the selected backend
and reason. Use the same decision across Run, terminal check/format, document
manual validation/formatting and Tools formatting.

API 29+ supported 64-bit product execution remains the shared route, with the
same worker and per-ABI runtime bytes as the extension. A product package that
claims this route must include and verify its payload. Missing/corrupt assets,
wrong ABI, protocol failure, worker failure, timeout or cancellation remain
failures. They must not be reclassified as legacy applicability.

A deliberately legacy-only build on a shared-supported platform would require
an additional explicit policy decision. This audit does not propose treating
the existing unstaged normal installer as such a decision.

### 7.2 Package equality and unchanged boundaries

- Retain minSdk 24, ARMv7 and the existing product functions.
- Preserve standalone byte equality for each supported shared product ABI.
- Feed a verified stage into normal product packaging, not only the special
  universal comparison APK.
- Define selected-ABI comparisons for product splits and AAB-derived installed
  packages against the unchanged universal extension's matching ABI.
- Keep the extension's exact two-ABI universal cardinality. Do not turn a
  product support clarification into extension split adoption.
- Preserve complete common worker/data inventories, selected-ABI SDK/native
  inventory, version, signer, source/build identity and output hashes.
- Keep wire schema, field names, error vocabulary, catalog IDs, OHOS behavior,
  signing, Next-UID execution and 16 KiB-page gates unchanged.
- Do not approve a runtime revision, substitute rebuild or preserved-binary
  provenance exception through this support amendment.

After contract review, implementation belongs to the JSON owner. Expected
scope is product-local applicability selection, normal installer integration,
product package projections and hosted parity/lifecycle coverage. No JSON
routing implementation is made or authorized by this research record.

## 8. Standalone-only alternative and support cost

Keeping literal standalone equality for every supported Android product
installation is a larger runtime-support project:

1. Supply and pin an ARMv7 standalone VM, driver and dependency inventory.
2. Qualify API 24–28 linker/API behavior, worker execution and lifecycle cleanup.
3. Review the existing API-29 build configuration, the host guard and the
   CMake two-ABI restriction. Removing guards is not qualification.
4. Package and verify that backend across all product outputs. If extending
   the extension's ABI set or package shape, obtain a separate contract review.
5. Establish architecture-matched semantic, process-lifecycle and installed-
   package evidence on GitHub-hosted runners.

The current runtime lock has only ARM64 and x86_64 package inputs
(`runtime.lock.json:55–69`). It names Dart 3.13.5, upstream source
`04bcd1036cdc799ac6564988f159ee454d42c822` (`:17–25`) and Termux recipe
`d0f94da1e578a0c9550a84d408bc8ed0003882ec` (`:27–32`). Its acquired packages
are pinned to these SHA-256 values:

| ABI | Package SHA-256 |
|---|---|
| arm64-v8a | `430f2daab52d5b6b8c08f80a2f12a370f959f671a0943399d15c9f8c01709163` |
| x86_64 | `5efd7777afcc7697d093f0d4c9cc4a87c8722cebf6c30e6a44a2be5c64be1872` |

The lock itself classifies these as acquired preserved binaries and explicitly
sets `releaseQualified=false` (`:134–150`). Pin presence is not adoption or a
same-attempt producer/build receipt. This audit downloaded none of these inputs.

A different portable standalone JSON engine is another technical option. It
must reproduce the actual product's duplicate-key behavior, numbers,
diagnostic text/ranges, Unicode behavior and limits. A generic JSON parser
smoke test does not establish parity. Building a custom Flutter engine or
relabeling `libapp.so`/`libflutter.so` as an independent executable is not
proposed.

## 9. Required hosted acceptance after a decision

The following are proposed gates. None was run in this audit.

### 9.1 Package and route matrix

- Inspect and install each real normal product APK: ARMv7, ARM64 and x86_64.
- Generate device-targeted APK sets from the actual AAB and install them.
  Checking `base/lib` alone does not prove installed payload/extraction.
- Cover API 24 and 28 legacy boundary cases, API 29 shared boundary cases,
  a current API, and actual 16 KiB-page x86_64 shared execution.
- Assert actual product process ABI/bitness and route, including the ARMv7
  product on a compatible ARM64 device. Assert no shared execute request is
  started for explicitly legacy-applicable rows.
- Compare each supported 64-bit product split and AAB-derived installed set
  with its universal product fixture and the universal extension's matching
  ABI. Check worker, selected runtime/data, manifests and per-file hashes.
- Fail shared-claiming package production if required payload is absent.
- Preserve A5's independent two-APK Next-process/Next-UID execution gate,
  dependency loading, I/O, cancellation, signer and native alignment checks.
  Shell launches, source mocks and byte comparisons do not replace it.
- Record exact source SHA, runtime/build pins, package and member hashes,
  workflow run/attempt and job conclusions, and debug/central signing limits.

### 9.2 Product semantic parity

Use the same corpus across Run, terminal check/format, document actions and
Tools, while distinguishing intentional surface-specific input limits:

- Scalars and containers, duplicates and escaped duplicate keys.
- Unicode, BOM, controls/NUL, surrogate cases and normalization preservation.
- Integer boundaries, precision beyond 2^53, numeric lexemes and finite-number
  refusals. Do not coerce a refused integer into an imprecise double.
- CRLF, earlier supplementary characters, same-line UTF-16 columns, exact
  diagnostic ranges and EOF's empty half-open range.
- Exact 2 MiB byte boundary and overflow, malformed UTF-8, 2 Mi UTF-16 text
  boundary, and multibyte cases that satisfy only one admission domain.
- Depth 128/129, 50,000-node boundary, aggregate pointer budget and format
  expansion. Preserve `valid=true` with an output-limit formatting failure.
- Exact formatted UTF-8 bytes, two-space indentation, no added newline,
  unchanged source and no partial document on failure.
- Explicit Save/apply, captured unsaved snapshots, stale-generation rejection,
  cancellation, timeout and confirmed cleanup.
- Missing/corrupt worker, unsupported ABI, protocol error and execution failure
  on a shared-selected route: assert zero legacy retry and no success output.

Existing tests are useful corpus sources, not substitutes for installed
product coverage. `test/json_toolchain_adapter_test.dart:37–380` includes
semantic, coordinate and resource-boundary cases. `test/json_worker_test.dart`
contains private worker subprocess cases. `test/json_runner_test.dart:229–265`
checks no parser fallback through injected tasks. The Android host unit test
uses Robolectric SDK 29 (`android/app/src/test/kotlin/com/azurekiln/qfli/json/JsonWorkerHostTest.kt:32`).
None of those source facts proves API 24–28, ARMv7, split or AAB device parity.

## 10. Inspection and persistence boundary

The original audit inspected local source text, immutable Git objects,
read-only Git/worktree metadata and GitHub source text/metadata. It did not
run a build, test, analyzer, formatter, lint, emulator or product operation.
It did not install dependencies/SDKs, download binaries/artifacts, dispatch
CI, change Git state, alter JSON routing, delete files or spawn nested agents.

The user subsequently authorized persistence into this file only:
`.trellis/tasks/12-02-cross-app-toolchains/research/json-product-support-audit.md`
in `E:/MyNewProjects/Temp/qflistudio-next-link-inputs-20261204`.
No contract/design, PRD, implementation, workflow, JSON source, task status,
other agent's file or Git state is changed by that persistence. No local
validation or CI is run for this document. Source findings and proposed gates
remain evidence, not contract adoption or acceptance results.
