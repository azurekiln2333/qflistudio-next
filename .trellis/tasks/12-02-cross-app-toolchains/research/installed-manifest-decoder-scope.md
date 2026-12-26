# Installed manifest: first implementation boundary

Status: source implementation assigned by Next root on 2026-12-04.
This records implementation scope within the existing in-progress task.
It is not a contract amendment or capability, runtime, or release acceptance.

## Authority and gap

Frozen A5 is `67b384e0be946af43796852ceb920f15ee0b5c42`, design blob
`40c81bc0e2da3c9339ecaab8c0069627d92c637a`. Implementation starts from Next
`5fd42d5127c22d735603470436127cfd6da31e37`. The strict syntax parser already
exists, but no installed-manifest declaration decoder exists.

This unit decodes the outer Android manifest and its native/assets/limits
records into immutable declarations. Its result is named `Decoded`, never
verified, available, canonical, installed, or executable.

## Capability boundary

Keep the mandatory `capabilities` field as the complete immutable
`ToolchainStrictJsonValue.ObjectValue`. Require an object; retain every member,
both platform profiles, array order, and absent versus present fields.
Do not introduce capability/profile/action-descriptor DTOs or reproduce Core
semantic and canonical validation. A structurally decoded outer declaration
may therefore contain a capability object that Core will subsequently reject.

Core source acceptance is `97cad7ed134f6f9f3f1dae00a1a4a51586b4a524`.
Its exported `ToolchainCapabilities.decode(List<int>)` entry is in
`lib/interop/interop_capabilities.dart:99`, exported by
`lib/interop/interop_toolchain.dart:8`. There is no public embedded-manifest
AST decoder. `canonicalUtf8`, `sha256` and `profile` come from the validated
Core result, never from this Kotlin declaration.

The follow-up owner must deliver the complete capability value from the same
acquired manifest image to that real API, then compare languages, Android
action order and command-file mappings. Preserve original acquired manifest
bytes/hash separately; an AST is not original-byte evidence.

This explicitly narrows `installed-manifest-decoder-plan.md` sections 3, 5
and 9: capability DTOs, capability semantic checks, cross-profile rejection
and outer-to-capability equality tests move to the later Core binding unit.
No public protocol or acceptance rule is relaxed by an intermediate decoder.

## Disposition of plan section 7

1. Archive declared size accepts nonnegative `Long` values. A5 supplies no
   separate compressed ZIP ceiling. Actual archive structure, size/hash and
   resource admission remain verifier responsibilities. Never allocate from
   this declared size.
2. A common layout link must resolve to the named inventoried native file in
   both ABI layouts. An ABI-specific link resolves in that ABI. Common plus
   each ABI must be collision-free independently. Links remain declarations.
3. Reuse of a direct source or exact archive-entry source is permitted with
   identical size/hash and compatible ABI scope. Archive IDs and archive APK
   paths are unique. A source cannot be both a declared archive and a direct
   regular source. No unmentioned one-source/one-destination rule is added.
4. Declaration resource admission uses 64 value levels and 1,048,576 value
   nodes, counting the full capability subtree too. This is an internal host
   memory bound, not a new manifest field. Check limits before copying; a
   manually constructed AST must not bypass bounded scalar/NUL checks.
   Test the full permitted 100,000-file inventory. Preserve inclusive 2 GiB
   limits with checked `Long` arithmetic. Never allocate based on byte totals.

The decoder has no byte-ingress method in this unit. The existing syntax
parser owns strict UTF-8, duplicate decoded keys and raw byte limits. Future
ingress must enforce the existing 32 MiB manifest ceiling on the same image.
Do not apply A5's request/lease-only new package ceiling as an invented manifest
identity rule; catalog and installed package equality remain later gates.

## File ownership and validation

The implementation worker owns only these new files under the existing
`com.azurekiln.qflistudio.toolchain` production/test packages:

- `ToolchainInstalledManifest.kt`: immutable declaration models and result.
- `ToolchainInstalledManifestDecoder.kt`: deterministic AST-to-declaration
  decoding, outer closed keys, declared ranges/references/layout checks.
- `ToolchainInstalledManifestDecoderTest.kt`: meaningful positive, malformed,
  limit, mutation, reference, layout and preserved-capability fixtures.

Root owns this record, Git/PR operations and hosted evidence. No existing
parser, package acquisition/discovery, snapshot, catalog, C++/JNI, Android
manifest, Flutter/UI, workflow or dependency pin changes belong to this unit.
Other workers' changes must be preserved.

Use the existing `android-toolchain-host-check.yml` pull-request trigger for
fresh JUnit execution. Full PR checks must succeed before merge, followed by
applicable exact-main checks. No local build/test/format/analyze/install or
artifact download is allowed. Hosted tests prove this declaration boundary;
Core binding, actual payload verification, Next UID execution and release
gates remain separate and open.
