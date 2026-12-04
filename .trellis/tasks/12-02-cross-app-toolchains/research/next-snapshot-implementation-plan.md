# Next Android project-snapshot implementation plan

Status: **READY for root implementation planning**. This is a source map and
bounded implementation plan, not implementation or a contract amendment.
Scope is Next's Android run snapshot only. Contract authority is frozen
`2ceb001`; amendment 3 retains amendment 2's snapshot clauses. Do not reopen
Core protocol review. No local validation is authorized or reported here.

## Existing source seams (verified text)

| Concern | Existing source and exact seam | Consequence |
|---|---|---|
| Run routing | Core `lib/editor/editor_page.dart:2867-2882` chooses active file/project and calls `_runInSiblingApp()` before the local save/run path. `_runInSiblingApp()` is at `:3333-3388`. | Replace only the interop branch's dirty-buffer refusal; don't silently change local-run save behavior. |
| Unsaved buffer bytes | Core `lib/editor/editor_page.dart:3343-3378` selects project and currently refuses dirty tabs at `:3355-3361`. Each `OpenFile` in `_editor.files` exposes `projectRootPath`, `path`, `encoding`, `dirty`, and `controller.text` (`lib/editor/open_file.dart:8-66`). `TextCodec.byName(open.encoding).encode(open.controller.text)` is already used at `editor_page.dart:1381,2393`. | Supply relative-path byte overlays for every open tab belonging to the selected project, not just the current tab. Include a dirty new/unsaved entry as an overlay if it is selected as entry. |
| Current disk collector | Core `lib/interop/interop_runner.dart:103-136` validates entry then calls `InteropProjectPayload.collect(projectRoot)`; transport starts at `:175`. `lib/interop/interop_payload.dart:41-126` walks disk with `followLinks:false`, skips links and configured directories, and uses legacy OHOS `InteropLimits`. | Do not reuse this collector as Android's 32-MiB snapshot implementation: it has OHOS-sized defaults and omits dirty buffers. Keep OHOS limits/behavior unchanged. |
| Interop handoff and lifecycle | Core `lib/interop/interop_run_dialog.dart:40-76,123-164` starts `InteropRunner.run`; dialog `dispose` at `:117-120` cancels stream subscriptions only. `InteropRun` is in `lib/interop/interop_runner.dart:22-64,153-260`; it exposes output streams, exit future and cancel. `InteropLaunch` / `InteropTransport` are in `lib/interop/interop_transport.dart:76-134`. | Native Android supervisor, not dialog disposal or a Dart future cancellation, owns the snapshot until process-tree exit and both output streams are drained/closed and cleanup is confirmed. Preserve the existing OHOS transport. |
| Next wiring | Next `lib/main.dart:33-46,87` constructs the Studio profile and `InteropRunner`. `android/app/src/main/kotlin/com/azurekiln/qflistudio/MainActivity.kt:15-27` registers current channels; `:105-108` tears down share bridge. | Add a distinct Android toolchain channel/bridge and Next Android transport wiring. Do not repurpose the OHOS interop channel. |
| Package discovery already present | Next `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainPackageDiscovery.kt:6-35` captures and rechecks; `ToolchainPackageSnapshot.kt:7-50` is the installed package snapshot model. | Consume the existing discovery result/lease boundary. Do not edit discovery/signer files owned by p6. |
| Dart package-config behavior | Dart `lib/native_dart_toolchain.dart:262-295` trusts existing `<project>/.dart_tool/package_config.json`; otherwise it parses `pubspec.yaml`, rejects nonempty dependencies, and creates a temporary self-package config pointing at the original root. `:64-97,102-118` builds VM arguments with optional `--packages`. | Next snapshot must not forward the original package config or its original-root URIs. No pub resolution or network access. SDK package roots use the separately verified Dart SDK/assets lease. |

Source paths under `lib/` above that are prefixed “Core” belong to the sibling
`qflistudio-core` checkout, not this Next worktree. API additions there require
Core ownership approval; this plan does not edit that checkout.

## Minimal implementation boundary (proposed; names below are not existing APIs)

1. **Core editor call site/API seam** — extend the existing interop invocation
   with a snapshot input carrying canonical project root, selected relative
   entry, and an immutable map of relative path to encoded bytes for open editor
   buffers. Build overlay bytes with `TextCodec.byName(encoding).encode(text)`.
   Add the call argument at `editor_page.dart:3372`; remove only the blanket
   dirty-buffer rejection. Freeze each overlay before the first asynchronous
   handoff. Keep project/entry selection and orphan checks. The ordinary
   `InteropRequest`/OHOS wire shape, OHOS size limits, and its file protocol do
   not change.
2. **Next Dart Android adapter** — add one Android-specific transport adapter
   under Next `lib/` and wire it from `lib/main.dart`. It sends the root, entry,
   and byte overlays over a new private Android `MethodChannel`; it does not
   serialize them into the OHOS request or expose the original root to the
   extension driver. Keep all native method names/argument encoding internal
   until implementation chooses them; they are not frozen protocol keys.
3. **Next Kotlin snapshot/session owner** — add a snapshot lease/materializer
   in `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/` and a
   channel bridge registered by `MainActivity`. Reuse p6 discovery results but
   leave its files untouched. Materialize to a new random app-private per-run
   root; expose only that root and its relative entry as the child cwd/input.
   Keep SDK/assets on their existing separately inventoried lease.
4. **Lease completion** — register session/generation before async capture.
   Recheck it after each await and before spawn/output promotion. The session
   owns the snapshot and SDK lease through confirmed process-tree stop (natural
   exit or cancellation), stdout/stderr EOF, stream closure and fd cleanup.
   Delete only its recorded snapshot after confirmation. A failed/unconfirmed
   stop retains the lease and reports unconfirmed cleanup. Detach, an early
   terminal event or a cancelled UI future is not cleanup confirmation.
5. Keep generated output, HOME and TMPDIR separate and writable. Do not make
   the project snapshot writable for output. Do not claim same-UID hostile-code
   isolation; lease/seal guarantees concern cooperating Next components.

### Capture and Dart dependency rules

- Walk the selected local project without following symlinks. Only regular
  files become entries. Reject links/nonregular entries required by the build;
  do not skip a required file and then run an incomplete snapshot. Validate each
  canonical relative path before opening it; count UTF-8 bytes, not UTF-16 code
  units. Use no-follow traversal/final-file checks and support search-only
  ancestors without requiring ancestor listing permission. Never follow an
  entry outside its source root.
- Apply buffer overlays to the same relative path before reserving/counting the
  snapshot file. An overlay replaces disk bytes; a new editor buffer adds one
  regular snapshot file. Re-read/revalidate source metadata or bytes during
  capture and fail on change; never truncate to fit. No absolute source path is
  placed in driver request, package config or emitted diagnostic.
- Enforce Android host caps: **33554432 decoded project bytes**, **4096 regular
  files**, **64 path components including filename**, **240 UTF-8 bytes per
  relative file path**. Check arithmetic/count/path limits before allocation
  and during streaming. SDK/toolchain assets are separately inventoried and
  do not consume these project caps. Do not change OHOS limits.
- For Dart, include the already-resolved package configuration only after
  parsing and validating every package entry. Rewrite its `rootUri` values for
  the snapshot: project-contained packages resolve inside the snapshot;
  explicitly local package roots are copied under a per-run private package
  subtree and rewritten to that subtree; verified SDK roots remain references
  only within the separately leased SDK. Preserve `packageUri` and other
  validated package metadata so relative imports continue to work. Reject
  unresolved roots, escapes, unsupported URI schemes, symlinks and any entry
  that would still resolve to an original workspace/cache path. The Dart
  command uses its staged package config (`--packages`) rather than reopening
  the original `.dart_tool` path. If a dependency-bearing `pubspec.yaml` has no
  usable existing package config, fail before launch; never run `pub get`,
  resolve, or download. For a self-package with no external dependencies, a
  generated config may point only at the staged project root.
- **Unresolved for implementation review:** exact package-config schema versions
  and URI edge cases to support; the deterministic private subtree naming and
  collision policy for copied package roots; the explicit harmless build/cache
  directory exclusion set. Choose fail-closed behavior for unsupported cases;
  do not invent package APIs, runtime pins or new frozen wire fields.

## Minimal owned file list

| Owner | Bounded files |
|---|---|
| Core (approval needed) | `lib/editor/editor_page.dart`; `lib/interop/interop_run_dialog.dart`; `lib/interop/interop_runner.dart`; new snapshot-input definition under `lib/interop/`; focused `test/interop_runner_test.dart` updates and a snapshot-input test. Existing OHOS codec/transport tests remain regression gates. |
| Next Android | `lib/main.dart`; one new Android snapshot transport in `lib/`; `android/app/src/main/kotlin/com/azurekiln/qflistudio/MainActivity.kt`; one new snapshot lease/materializer and one bridge in `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/`; new hosted Kotlin unit tests under `android/app/src/test/kotlin/com/azurekiln/qflistudio/toolchain/`. |
| Explicitly out of scope | p6-owned discovery/signer/package files; Core frozen protocol/codecs; OHOS implementation/limits; producer package discovery and signers; CI/workflow edits owned by other workers; language package drivers and SDK pins. Root assigns final ownership/PR boundaries. |

## Hosted negative/acceptance cases (not run here)

- Exact caps accepted; one byte/file/component/path-byte above each cap refused
  before launch. Count multibyte path by UTF-8. Verify zero/empty snapshot,
  replacement overlays, new unsaved entry, and 4096/4097 regular-file edges.
- Reject traversal/absolute/drive/control/overlong paths, `..`, repeated
  separators, symlink file/ancestor/dangling link, nonregular required input,
  permission/open/read failures, changed-during-capture source, overflow, and
  incomplete capture. Exercise readable final files below execute/search-only
  ancestors without requiring ancestor listing.
- Dirty editor buffer bytes win over disk; every dirty tab in the chosen project
  is included; buffers from another project are excluded. Editing/saving,
  cache refresh, a later run and cancellation cannot mutate or retarget an
  active snapshot. Confirm the original workspace path is absent from child
  request/config/cwd and no uncaptured source is read after launch.
- Dart relative/self-package imports work from the staged tree. Reject absent,
  malformed, escaping, symlinked, unsupported-scheme and uncaptured package
  roots; reject dependency-bearing pubspec with no resolved config. Accept only
  validated leased-SDK references. Assert no pub/network resolution and no
  original workspace or cache URI remains in rewritten package config.
- Hold lease through child exit, descendant reap, stdout/stderr drain/EOF and
  cleanup acknowledgement. Cancel, detach, early terminal, stream failure,
  stale generation, process-start race and unconfirmed stop must not cause early
  deletion or a false confirmed result. Clean only the matching session tree.
- Run Core Dart tests and Next Kotlin/Android tests only on GitHub-hosted CI;
  add hosted instrumentation where needed to prove real process/stream cleanup.
  Record source SHA, workflow run/attempt and job conclusions in Trellis after
  CI. No local build/test/analyzer/formatter/install/download is part of this
  plan.

**Ready handoff:** root can use this source map to choose Core-vs-Next API
ownership and the hosted validation PR sequence. No code or implementation
boundary has been changed by this research file.
