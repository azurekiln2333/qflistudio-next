# Research: JSON product support independent review

- Query: Review the exact product-applicability proposal against frozen A5 and real JSON source for contradictions in route scope, retained limits, payload equality and ordinary split/AAB evidence.
- Scope: mixed; immutable local contract/source objects and one upstream source lookup.
- Date: 2026-12-04
- Disposition: **PASS for this draft. No required edit identified. No authority adoption or runtime acceptance.**

## Findings

### 1. Exact review receipt

The reviewed proposal is research/json-product-support-amendment-proposal.md,
141 lines and 8,785 bytes. Its raw-file SHA-256 is
5fe69fc61907b99e77de227acac785b513a0b0cf0db175e6c29bcdec10a851b0.
Its Git content hash, obtained with read-only git hash-object, is
aab7a9bd7db406686f4e5562be9a090ced1ac81f. The proposal was untracked during
review. This hash is a content receipt, not a commit or freeze.

Contract authority: Next A5 commit
67b384e0be946af43796852ceb920f15ee0b5c42. Its task design.md resolves to blob
40c81bc0e2da3c9339ecaab8c0069627d92c637a, independently checked with
git rev-parse. All A5 references below use that exact Git object.

All JSON source references use commit
fe11307ddd16e5d4fac983165a2922b74b992988 in
E:/MyNewProjects/QFLIProjects/qflistudio-json. The checkout contained other
owners' uncommitted changes. Review read immutable objects with git show,
not those moving worktree versions. Next task paths below are relative to
.trellis/tasks/12-02-cross-app-toolchains/.

### 2. The proposed exception is bounded and explicit

PASS. A5 design.md:112-123 requires the same standalone worker and same-ABI
runtime for advertised JSON validate/format. Only incremental editing is
exempt. Proposal :22-24,28-38,48-58 identifies the legacy route as an amendment
to that rule, rather than reporting it as existing compliance.

The legacy conditions are API 24-28 on an existing compatible product ABI,
or API 29+ with an actual 32-bit ARMv7 product process. API 29+ ARM64/x86_64
processes remain shared. Proposal :40-46,109-114 requires an identity decision
before execution and rejects unknown/mismatching identity. A device's ARM64
capability does not establish its product process ABI.

That distinction addresses the exact source defect:
lib/json/json_shared_execution.dart:12-16 selects Android without API/process
checks. JsonWorkerHost.kt:135 requires API 29 and a 64-bit process. Its :502
chooses from device SUPPORTED_ABIS, while :842 admits only ARM64/x86_64.
The proposal requires process/payload identity instead of that device-list
shortcut. Host references here and below identify
android/app/src/main/kotlin/com/example/qflistudio/c/JsonWorkerHost.kt.

The named surfaces match the existing routes: json_runner.dart:50-71,87-90
and :261-294, json_document_page.dart:128-141,247-250, and
json_tools.dart:182-207. These files are under lib/json/. Other transformations
remain outside this routing change. Proposal :35-38 makes route names internal
and introduces no UI, wire, capability or non-Android route.

### 3. Shared failure cannot become legacy applicability

PASS. Proposal :53-58,112-114 keeps missing/corrupt/unaccepted payload, startup
errors, invalid input, cancellation, timeout and runtime failure on the selected
shared route. It prohibits local retry. This retains the source failure model
in json_shared_execution.dart:125-144, json_runner.dart:79-98,160-169 and
json_tools.dart:238-251.

JsonOperation.execute and its owned local isolate are real implementations
(json_tools.dart:66-100,220-235). Their existence supports a concrete legacy
route. It supplies neither a completed selector nor installed-device lifecycle
proof. The proposal states implementation and evidence obligations, not that
all legacy surfaces already satisfy them.

### 4. Ordinary split/AAB evidence remains mandatory

PASS. .github/workflows/app-installers.yml:213-220 builds three per-ABI APKs
and a three-ABI AAB. tool/ci/package_platform.py:260-275 requires each APK's
matching single ABI, all three AAB ABIs and debug-signing disclosure. Product
android/app/build.gradle.kts:43 uses the pinned Flutter minSdk default.
The exact upstream default is 24, as recorded below. These are source
packaging facts, not merged-manifest or installed-package results.

Shared assets/native sources are opt-in at android/app/build.gradle.kts:10-22,
57-95. The ordinary installer and .github/actions/app-setup/action.yml do not
supply the JSON stage or its opt-in properties. The separate
.github/workflows/json-toolchain-runtime.yml:366-397 opts in for a two-ABI
universal product comparison APK. It does not build the ordinary three
splits/AAB in that step.

Proposal :67-82,115-117 requires integration into the ordinary outputs and
device-targeted installed AAB APK sets. It includes common assets and the
installed native directory. It explicitly refuses universal comparison alone
as sufficient evidence. This is the needed additional gate.

The existing tool/ci/compare_json_toolchain_payloads.py requires the full
two-ABI stage and exact controlled member-set equality (:203-240,417-434).
Its header :4-7 limits its result to internal byte comparison. Proposal :71-77
permits a selected-ABI product projection without weakening the extension
inventory. That needs reviewed comparator/fixture work. The current comparator
cannot establish it unchanged. A5 design.md:95-110 and proposal :60-63 retain
the extension's one universal two-ABI APK.

### 5. Resource units and full output are preserved

PASS. A5 design.md:505-508 already distinguishes the JSON product's 2 MiB
file cap, 2 Mi UTF-16 input and 4 Mi UTF-16 output from cross-app caps.
Request metadata is bounded at :593. Snapshot/artifact budgets are separate
at :640-648,864-871. Multi-MiB formatting uses a verified artifact, not text
frames (:907-913).

The JSON source confirms the proposal's unit distinction:

| Boundary | Exact JSON source |
| --- | --- |
| 2 Mi UTF-16 text input | json_workbench.dart:34,123-128; json_tools.dart:66-69,187-190 |
| 2 MiB file bytes | json_runner.dart:43-48,258-265 |
| 2 MiB shared input bytes | json_toolchain_adapter.dart:68-90; json_shared_execution.dart:84-87; toolchain/json_worker.dart:46-69; host :87,829 |
| 4 Mi UTF-16 formatted output | json_workbench.dart:37,48-54; json_tools.dart:243-245 |
| Complete bytes separate from semantic metadata | toolchain/json_worker.dart:90-104; host MAX_FORMAT at :836; json_shared_execution.dart:288-305 |

Proposal :86-103,118-119 preserves each surface's admission domain, identifies
the narrower adapter as an unresolved parity gap and forbids size-based legacy
routing and fallback. A common-domain corpus alone cannot satisfy its additional
retained-boundary obligation. The separate reviewed implementation must account
for all product input guards, the shared worker and its equality obligations.
This review selects no new envelope and grants no cross-app limit change.

### 6. Unchanged gates and adoption boundary

PASS. Proposal :120-141 retains A5 signer, lease, Next-UID, API 29 and actual
16 KiB-page gates. It requires exact-source review plus JSON owner ACK before
freeze. Source fixtures and compilation cannot replace runtime evidence
(:122-125). This agrees with A5 design.md:125-139,1724-1745.

The current JSON toolchain/android-runtime/runtime.lock.json classifies its
inputs as acquired preserved binaries and sets releaseQualified=false
(:134-150). Proposal :53-55,136-141 accepts no such pins, substitute VM/rebuild,
preserved-acquisition policy or release eligibility. A47 does not collide with
the frozen acceptance table, which ends at A46 (implement.md:576-577).
A later freeze must update corresponding design and implementation text
together, as the proposal assigns to Next root.

## Files Found and Related Specs

- Next task prd.md, design.md, implement.md and research/json-product-support-audit.md: product preservation, frozen equality and acceptance requirements.
- Next .trellis/workflow.md:363-390: persistent research workflow.
- Next .trellis/spec/frontend/index.md and process-lifecycle.md: scoped contracts and lifecycle ownership.
- JSON .trellis/spec/json-offline.md:20-25: UTF-16 input/output, file-byte limit, worker cancellation and stale-edit obligations.
- JSON .trellis/spec/frontend/json-workspace.md:13-36: local product identity, source preservation and shared-Core ownership.
- JSON product/host/parser/worker/workflow/comparator paths cited above: actual selection and package evidence seams.
- Independently checked JSON blobs: workbench f20eb5787b00942066929b40c455605f961800a6; normal installer ca9aff0a02c15de966557c2f697a2a05883eed0d; runtime workflow 40039f3fc3a9b473b888930cb93bd8fd21a42b24; comparator 2565ffd0c4faf14d9d2b2b1a8bd1021ff13c218a.

## External References

Read-only GitHub source API lookup: flutter/flutter, revision
ab2912035e160d9cad6306df307576da6128ebdb, file
packages/flutter_tools/gradle/src/main/kotlin/FlutterExtension.kt, blob
dfce6d1deb8ff53f0fa5e12292fd2735bea6a54d. Lines 25-26 declare
val minSdkVersion: Int = 24. JSON pins that revision with Flutter 3.50.0
at app-installers.yml:24-25. No SDK was acquired or executed.

## Caveats / Not Found

- No required draft edit was found within the assigned scope. PASS binds only the exact proposal content receipt above.
- The legacy exception intentionally changes A5 and remains a draft. A5 is the authority until an owner-reviewed freeze.
- Product selection, normal payload integration, selected-ABI comparisons, retained-limit parity and installed-device evidence remain implementation/acceptance gates. No result here satisfies them.
- Review performed source/text/hash inspection and read-only Git metadata/API calls. It ran no build, test, analyzer, formatter, product, emulator, CI dispatch or artifact download.
- This agent wrote only this research file. It changed no source, contract, task status, other owner's file or Git state.
