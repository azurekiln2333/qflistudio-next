# Independent review: Dart snapshot package-configuration plan

Status: **READY for w6D:p1 scope decision and implementation assignment.**
The draft preserves the essential snapshot invariants, but its proposed first
unit includes a Dart/YAML inspection subsystem and new capture/SDK machinery.
Split off the existing-config, project-contained, pure rewrite slice below.
Neither that slice nor this review certifies runnable input.

## 1. Scope and evidence locations

Only this new sibling research file is owned and written by this review.
The implementation-plan draft and all source files remain untouched. No Git
operation, CI operation, local build/test/analyze/format/lint/install/validation,
artifact download, or nested agent was performed. Reading source and rereading
this report are text inspection, not execution evidence. Root owns commits,
pushes, hosted execution, and integration.

Paths used in the references below:

- `H` = `E:/MyNewProjects/Temp/qflistudio-next-toolchain-host-20261203`.
- `A5` = `E:/MyNewProjects/Temp/qflistudio-next-toolchain-contract-20261202/.trellis/tasks/12-02-cross-app-toolchains/design.md`.
- `P` = `H/.trellis/tasks/12-02-cross-app-toolchains/research/dart-package-config-implementation-plan.md`.
- `K` = `H/android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain`.
- `D` = `E:/MyNewProjects/Temp/qflistudio-dart-toolchains-20261202/lib/native_dart_toolchain.dart`.

Read the host `AGENTS.md`, `.trellis/workflow.md`, the authorized task's PRD,
design and implementation plan, the frontend/backend spec indexes, and the
process-lifecycle spec before writing. The task PRD assigns Next leadership to
w6D (`H/.trellis/tasks/12-02-cross-app-toolchains/prd.md:72-80`). The task's
implementation rules reserve Git/CI to root and forbid invented APIs or SHAs
(`H/.trellis/tasks/12-02-cross-app-toolchains/implement.md:3-15`).

**Authority discrepancy, not a Dart schema change:** P:17 names amendment 4,
and the host design still identifies itself as amendment 4 at lines 3-19.
The separate A5 source identifies amendment 5 at A5:3-25. A5 changes the decoded
Android request/echoed-lease `packageName` grammar; it retains amendments 1-4
and changes no field/object/schema/protocol shape (A5:8-14,741-745). Review the
snapshot behavior against A5:530-576,627-708. Do not apply Android package-name
grammar to Dart package-config `name`, invent package-config trust fields, or
reopen frozen wire schemas. This review reads those files, not a Git-verified
A5 commit receipt; root records the applicable immutable receipt.

## 2. What is already aligned

- Rewriting local roots, using detached effective editor bytes, refusing original
  workspace/cache fallback and avoiding pub/network resolution match
  A5:629-638 and P:44-71,213-226,426-469.
- The 32-MiB/4096-file/64-component/240-UTF-8-byte final limits reuse the actual
  snapshot model, not OHOS limits (A5:640-649;
  `K/ToolchainProjectSnapshot.kt:6-16,82-117`; P:541-569).
- Parsing belongs before materialization. The materializer explicitly leaves
  dependency/package validation to a separate gate and accepts an existing
  `ToolchainProjectSnapshotInput`
  (`K/ToolchainProjectSnapshotMaterializer.kt:79-98`).
- Holding snapshot and SDK leases through supervisor-confirmed cleanup, and
  making no hostile same-UID isolation claim, match A5:650-673. P:61-71 and
  162-195 already distinguish detached-data checks from live observations.
  Preserve that distinction rather than describing the draft as if it already
  claimed DTOs authenticate their caller.

## 3. Concrete findings

### R1 — Excessive first-slice scope, not a frozen-contract requirement

P:111-116,133-151,297-345,473-539 makes preparation depend on a production YAML
reader, grammar-aware Dart inspector, conditional/part graph traversal, language
version rules, and pinned built-in-library safety summaries. P:520-533 further
introduces a small built-in allowlist and rejects `dart:io`, isolates, FFI and
other ordinary runtime features. Those are proposed supported-profile
restrictions, not requirements stated by A5:629-649,698-705.

They can be a separately reviewed fail-closed profile; they are not a minimal
dependency of lexical package-config parsing and URI rewriting. They also do
not turn a package rewriter into a sandbox (A5:45-50,669-673). The present plan's
handoff order hides a substantial language-tooling project behind a nominally
bounded Next policy. Keep any eventual source/asset completeness gate explicit,
but do not require its implementation to land the pure transform. Do not wire
that transform into launch until the applicable completeness gate exists.

### R2 — Receipt consistency is not capture or live-lease proof

The existing source has two distinct operations: explicit subset `capture`
and complete-tree `captureWholeProject`
(`K/ToolchainSnapshotFileSource.kt:27-43`). Whole-project capture actually
inventories, reads stable bytes, re-inventories and reopens/rechecks the root
binding (`:173-215`). Its success exports only `input`, with no directory
inventory or operation-kind receipt (`:8-10,215`). This does not mean the
whole-tree operation lacks those checks; it means an arbitrary success DTO
cannot tell a later consumer which operation produced it.

Likewise, snapshot entries are declared metadata; files are detached bytes;
input explicitly does not assert a no-follow private snapshot
(`K/ToolchainProjectSnapshot.kt:67-83,119-149`). Cleanup booleans are expressly
supervisor-supplied assertions, not process/fd observations (`:179-204`).

P:162-195 proposes additional capture receipts and SDK bindings and correctly
says `internal` visibility is not authentication. Those types are new proposed
coordinator contracts, not existing APIs or prerequisites for testing a pure
DTO transform. A pure policy can check path/digest/mapping consistency; no
`complete=true`, `verified=true`, digest list, receipt ID or Kotlin constructor
can establish that capture occurred or that a lease remains live. Do not add
such fields as substitutes for real owner control flow. Capture provenance
belongs to the capture owner; SDK verification/retention and post-preparation
rechecks belong to the SDK/supervisor owners (A5:537-550).

### R3 — Real external-root dependencies need separate ownership and a smaller claim

P:229-259 requires every authorized tree, hidden/empty directory membership,
a no-entry `captureWholeTree`, shared preallocation budgets and cross-root
final rechecks. Only per-tree capture with a required entry exists today
(`K/ToolchainSnapshotFileSource.kt:30-42,173-215`;
`K/ToolchainProjectSnapshot.kt:149-175`). Exporting directory evidence and
coordinating multiple roots are actual additional work. Wrapping multiple
32-MiB results after allocation does not enforce one shared capture budget.
Do not manufacture dependency entries just to satisfy the current constructor.

A5 requires the **complete required input**, not every unused file in every
possible ancestor tree (A5:629-649). P:229-233's whole-tree/no-exclusion policy is
a conservative restriction that can reject unused build/cache content; it is
not a contract mandate. Cross-root batch consistency is also a new coordinator
promise, not a property a later byte-only validator can discover. Keep that
promise separate from per-root stable detached capture. The current materializer
needs only regular-file ancestors and must remain file-only
(`K/ToolchainProjectSnapshotMaterializer.kt:214-230`). No empty-directory
materialization or frozen Unit2B JNI change is needed for the first slice.

### R4 — Reuse the existing strict JSON seam, but do not overclaim its bounds

P:133-135,267-281,556-557 proposes a new strict reader and per-key/string and
all-token allocation limits. `K/ToolchainStrictJson.kt:37-43,75-118` already
provides `parse(bytes, ToolchainStrictJsonLimits)` with byte/depth/value-node
limits, strict UTF-8, BOM rejection and configurable NUL rejection. It rejects
decoded duplicate keys, invalid surrogates, floats and exponent tokens
(`:161-175,210-274,292-315`). Use a package-schema adapter rather than duplicate
that syntax parser or silently change another owner's shared implementation.

There is a concrete limits mismatch: existing nodes count values, not object
keys (`:37,135-138`), and strings are constructed without P's independent
128/4096-byte streaming caps (`:210-249`). Post-parse length checks cannot be
called preallocation enforcement. A first slice can explicitly use P's proposed
1-MiB input cap with the existing depth/value-node bounds and semantic checks.
Retaining stricter streaming caps requires separately assigned parser work.
Similarly P:137-143 has no shared work-budget argument for the total YAML/source
budgets promised at P:559-567; result-size checks alone do not establish parser
work performed before a result. Resolve that when assigning those adapters,
not by claiming fake inspectors prove production parser limits.

### R5 — Missing minimal driver agreement covers compile as well as run

P:464-469 specifies a Next-specific **source-run** convention for the fixed
staged config. A5:698-705 covers both source run and Kernel compile; the existing
Dart app already accepts `packageConfig` in both argument builders
(D:64-100). The future driver agreement must explicitly use the same staged
`.dart_tool/package_config.json` for both source routes, with no VM discovery,
original-config reopening or pub fallback. A run-only fixture does not cover
compile. This needs Dart-owner/root agreement, not a new request key or edits
to Core codecs. `.dill` validation remains a separately owned route as the
draft already states at P:535-539.

### R6 — One ordering contradiction is editorial, not an API cycle to implement

P:39 says to consume prepared input only **after** the materializer/seal gate.
P:49-58 and 710-714 give the workable order: pure transform, materialization,
then supervisor launch checks. The actual signature is
`materialize(input, sessionId, generation)`
(`K/ToolchainProjectSnapshotMaterializer.kt:94-98`), followed by
`verifyBeforeLaunch` (`:234-247`). The draft owner should correct the table
wording; this reviewer did not edit it.

## 4. Next independently implementable slice

**Assign a Next Kotlin writer two new files only:**

1. `K/ToolchainDartPackageConfig.kt`.
2. `H/android/app/src/test/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainDartPackageConfigTest.kt`.

This reviewer does not claim those files. Leave capture, JNI, materializer,
discovery, assets, Core, Dart driver and workflow files with their current
owners. Suggested exact internal API for this deliberately smaller assignment:

```kotlin
internal object ToolchainDartPackageConfigRewriter {
    fun rewrite(
        project: ToolchainProjectSnapshotInput,
        projectOriginDirectoryUri: String,
    ): ToolchainDartPackageConfigRewriteResult
}

internal sealed class ToolchainDartPackageConfigRewriteResult {
    class Rewritten(val input: ToolchainProjectSnapshotInput) :
        ToolchainDartPackageConfigRewriteResult()
    class Rejected(val reason: ToolchainDartPackageConfigRejection) :
        ToolchainDartPackageConfigRewriteResult()
}
```

These are proposed new symbols, not an assertion that an API already exists.
Use fixed rejection reasons for missing config, invalid/unsupported schema,
invalid URI, unsupported external root, staged conflict and input limits.
`Rewritten` means **DTO-consistent transformation only**, never `Ready`, capture
proof, lease proof, supported-language-version proof, or permission to spawn.

Bound this slice as follows:

- Require an existing effective `.dart_tool/package_config.json` from
  `project.files`. Check its declared byte count before `copyBytes()`, then use
  the existing strict parser and a supported v2 semantic adapter. Missing config
  rejects for now: no YAML reader or asserted absence is needed.
- Treat `projectOriginDirectoryUri` as caller-supplied lexical context, not a
  filesystem identity. Resolve original roots against that project's config
  **file URI**, not cwd. Support only roots mapping inside this one project.
  Reject external/cache/SDK roots in this first supported subset.
- Check configured directories against ancestors of supplied regular-file
  paths. Reject empty-only/unknown directories in this narrow subset. Such a
  check is inventory consistency, not proof of filesystem existence. Preserve
  validated namespace/version metadata; SDK dialect compatibility is a later
  gate, not a fact established by this API.
- Emit deterministic staged-relative roots and config bytes. Rebuild
  `ToolchainProjectSnapshotInput` with the same entry and byte-identical
  non-config files, letting the existing path/inventory model enforce final
  limits. Do not alter the caller's bytes or editor buffers.
- Add source fixtures for self/project-subpackage rewriting, config-file-base
  resolution, default namespace, duplicate keys, malformed UTF-8/URI escapes,
  external-root refusal, exact final-budget edges, determinism and unchanged
  non-config bytes. This assignment does not execute them locally.
- Do not wire this API into launch. Its unit fixtures prove only the transform;
  they cannot prove source closure, actual no-follow capture, SDK liveness,
  materialized integrity or process cleanup.

This slice has no dependency on new receipt classes, a fake SDK lease, YAML,
a Dart grammar parser, external-tree capture or production transport wiring.
It leaves unsupported cases rejected rather than adding a permissive fallback.

## 5. Ownership and remaining gate for w6D:p1

| Owner | Exact seam / responsibility after the pure slice |
| --- | --- |
| Next capture owner | Existing `ToolchainSnapshotFileSource.captureWholeProject(...)`; separately agree an entryless multi-root result/shared-budget API before supporting external packages. Keep the frozen descriptor signatures at `K/ToolchainSnapshotFileSource.kt:46-93` unchanged. |
| Next SDK/assets owner | Actual verified fixed assets/layout lease, inventories and package mappings, with rechecks at A5:537-550. `ToolchainPackageSnapshot` is identity only (`K/ToolchainPackageSnapshot.kt:7-20`), not an assets lease. No new self-asserted wire trust field. |
| Next materializer owner | Existing `materialize(input, sessionId, generation)`, `verifyBeforeLaunch(sessionId, generation)` and `confirmAndRelease(sessionId, cleanup)` at `K/ToolchainProjectSnapshotMaterializer.kt:94-98,234-257`. No package parsing or original-root lookup added here. |
| Next supervisor owner | Register session/deadline before preparation, prevent stale launch, retain both real leases, observe process/stream/fd cleanup and then submit cleanup facts; a DTO's booleans are not the observation. |
| Dart runtime owner + root | Fixed staged-config selection for both raw-VM source-run and Kernel-compile paths; no new request key. Keep original/cache lookup and pub disabled. |
| Root w6D:p1 | Confirm A5 receipt/ownership, assign the two-file pure slice, and own any subsequent commit/push/PR/hosted execution. |

**Remaining gate:** root first accepts the reduced assignment and records the
applicable A5 receipt. Hosted pure-schema/URI tests are then required on the
implementation revision. Runnable package support remains gated separately on
actual capture/completeness policy, verified live SDK binding, both driver
routes, no-original/cache-open evidence, materialized prelaunch verification,
and supervisor-confirmed cleanup. Fake DTO/inspector fixtures are not those
integration proofs. This review supplies no CI conclusion or availability claim.
