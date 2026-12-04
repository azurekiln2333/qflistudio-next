# Research: Unit2B snapshot file source review

- Query: Review bounded whole-tree capture, descriptor ownership, root-only descendant listing, frozen injected API, owner/mode checks, input limits, overlays, metadata rechecks, and cleanup failures.
- Scope: internal; read-only source and test review of the Unit2B Kotlin policy.
- Date: 2026-12-03

## Findings

**PASS for the reviewed source boundary. Zero concrete implementation blockers found.** This is source review, not a compilation, hosted-test, JNI, device, toolchain-availability, staging, or launch acceptance result.

### Reviewed files and exact content

Paths are relative to `E:/MyNewProjects/Temp/qflistudio-next-toolchain-host-20261203`.

| File | Purpose | SHA-256 |
| --- | --- | --- |
| `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainSnapshotFileSource.kt` | Detached source capture and frozen descriptor seam | `c040557a99705e6ae5ca9f882cf34cd544076d7483b5affc18e901e4c19c9277` |
| `android/app/src/test/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainSnapshotFileSourceTest.kt` | In-memory descriptor policy tests | `7beb738d820ab1887dd75a33d85aa6a083a24009a1f06caefed78e65e6482aab` |
| `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainProjectSnapshot.kt` | Path, immutable byte/inventory, and lease models | `dbe3d0147ae7869b9e82707f8be683f346736e47a5e602c30bff37cf4f6daae6` |

Additional context read: `NativeToolchainSnapshotDescriptors.kt` for the factory reference and unchanged method signatures; `.trellis/workflow.md`; task `prd.md`, `design.md`, and `implement.md`; `research/next-snapshot-implementation-plan.md`; frontend spec index, quality guidelines, project storage, and interop. Native C/C++ behavior was not reviewed in this assignment.

### Code patterns and acceptance evidence

References below use `Source` for `ToolchainSnapshotFileSource.kt`, `Test` for `ToolchainSnapshotFileSourceTest.kt`, and `Model` for `ToolchainProjectSnapshot.kt`, at the paths listed above.

| Area | Source evidence | Test-source evidence | Review |
| --- | --- | --- | --- |
| Whole-tree completeness | `Source:173` obtains an initial inventory, reads every non-overlay candidate, repeats inventory at `:208`, compares full directory/file stat maps at `:209`, then reopens the absolute root at `:212`. `walk` at `:245` enumerates all returned names, including hidden names, and rejects unsupported types instead of skipping them. | `Test:35` includes hidden and nested files; `:136` changes tree membership; `:367` changes earlier files, overlay backing metadata, directories, and root identity. | PASS |
| Listing confinement | `Source:74` freezes listing to selected root/descendants with a private directory stream. `inventory:224`, `walk:245`, and `inventoryOverlay:291` receive the retained root or a descriptor opened below it. Absolute ancestors are traversed only by `openRoot:395`, not listed. | `Test:35` checks every listed directory is the selected root or below it; `:53` accepts search-only absolute ancestors and rejects unreadable selected-root whole-tree enumeration. | PASS |
| Frozen no-follow API | `Source:50` defines caller ownership, no fd transfer on null, no consuming input fds, and cleanup of native temporaries. Methods `:58`, `:61`, `:64`, `:67`, `:70`, `:82`, `:88`, and `:91` retain explicit no-follow, bounded-read, and single-close requirements. No path-based fallback exists in the policy. | `Test:68`, `:80`, and `:93` cover symlink ancestors/finals, special nodes, foreign owners, unsafe modes, and cross-device inputs through the injected seam. | PASS for policy/seam only |
| Owner and permissions | `Source:134` injects the expected owner UID and rejects a negative UID at `:137`. `checkMetadata:381` requires exact UID, excludes setuid/setgid and group/other write, checks device, positive link count, nonnegative size, and valid nanoseconds. Files need owner read at `:372`; directories need owner search at `:378`. | `Test:93`, `:276`, and `:469` cover unsafe file/root modes, foreign expected owner, malformed link/time metadata, and no reading before rejection. | PASS |
| File, byte, depth, and path bounds | `Model:7` sets 32 MiB, 4096 files, 64 components, and 240 UTF-8 path bytes. Strict path validation is at `Model:16`. `Source:182`, `:186`, `:260`, and `:418` enforce effective file count, aggregate bytes, walked file count, and all caller paths before content allocation. `readStableFile:351` allocates only a checked size and uses at most 16 KiB per read plus a one-byte EOF probe. | `Test:308`, `:317`, and `:331` cover pre-read byte rejection, 4096/4097 files, exact/over path depth, multibyte path length, and exact/over byte totals. | PASS |
| Bounded enumeration | `Source:275` caps each listing by both per-directory and remaining whole-tree entries. `:281` reserves all sibling names before descent. Frozen native listing rejects overflow without a partial result at `:79`; Kotlin independently rejects too many returned names and duplicate decoded names at `:279` and `:285`. Constants at `:547` cap 4096 names per directory and 4096 * 64 visited entries. | `Test:144` requires listing failure on entry/name limits; `:249` rejects malformed UTF-8, forbidden names, and duplicate names. | PASS |
| Overlay completeness and conflicts | `Source:418` detaches bounded caller lists and rejects duplicate overlays. `:179` prevents replacing an existing directory. Disk candidates are replaced by overlay bytes before effective byte accounting at `:180` and `:186`. Whole-tree mode still validates backing filesystem targets. Subset mode proves absent overlay paths with complete listings at `:237` and `:291`, rather than treating failed stat as absence. `validateEffectivePaths:454` uses the model's ancestor/file conflict checks. | `Test:180` demonstrates detached replacement bytes and no original read; `:198` rejects overlay attempts to hide directories, symlinks, special nodes, ownership violations, or a file used as an ancestor; `:228` proves confined absence and rejects failed listing. | PASS |
| Stable metadata and bytes | `Source:96` retains device, inode, mode, link count, UID, GID, size, and mtime/ctime seconds plus nanoseconds. `:115` compares the full value. Before/after pathname and fd checks at `:196`, `:319`, and `:351` supplement the final inventory. `Model:129` copies bytes; `Model:140` only exposes copies. | `Test:115`, `:123`, `:367`, and `:498` cover pre-read replacement, changes/growth during read, earlier-file and overlay metadata changes, root retargeting, and every stat field. | PASS |
| Cleanup and sanitized failure | `Source:404` closes each owned descriptor in `finally`. A false or throwing close prevents success; nested finally blocks still unwind. `:164` returns a reason-only failure, including missing binding, without retaining paths or native exceptions. `Source:534` retains injected factory use and returns unavailable when no binding is supplied/loaded. | `Test:410`, `:450`, `:461`, and `:482` cover read/stat/open/list failures, missing binding, sanitized failures, and one close attempt per acquired descriptor on success/failure. | PASS |

### Related specs and frozen task contract

- Task `design.md:593` requires complete required input and unsaved editor contents; `:598` reserves dependency resolution and original-root rejection for preparation.
- `design.md:604` fixes Android input limits and allows a smaller host budget. `:608` requires checking sums/counts before content allocation, and rejects incomplete or changed captures.
- `design.md:614` requires private staging/sealing and retained leases through cleanup; those are downstream of this source component.
- `design.md:623` requires confined no-follow operations, while `:628` requires search-only absolute ancestor support.
- `design.md:633` limits the guarantee to cooperating components, explicitly excluding hostile same-UID isolation.
- `.trellis/spec/frontend/interop.md` separates source/build evidence from device acceptance and preserves the OHOS route. Unit2B does not alter OHOS limits or wire fields.
- Repository cloud-only policy overrides older spec examples that mention local analysis/tests.

### External references and versions

No external material or mutable version claims were required for this source review. The injected descriptor behavior is assessed against the frozen local interface above. The separately owned JNI implementation and its platform gates must demonstrate that contract on hosted runners.

## Caveats / Not Found

- Tests were inspected as source only. No local build, test, analyzer, installation, CI dispatch, download, or Git operation was run. Root owns hosted validation and commit/run evidence.
- Whole-tree mode captures the selected filesystem tree. Explicit `capture` intentionally captures a supplied subset (`Source:29`); its caller must establish dependency completeness. Neither API parses package/import references or rewrites embedded absolute paths (`Source:128`).
- Success contains detached input bytes; it does not establish a private staged tree, sealing, a live lease, execution readiness, availability, or Android/device acceptance (`Source:8`, `Model:144`).
- The in-memory descriptor backend establishes policy-test cases only (`Test:10`), not actual O_PATH/openat/fdopendir behavior. Native fd ownership, partial-list rejection, syscall failures, and device permission behavior remain the separately owned native/hosted gate.
- Full metadata rechecks detect observed cooperating changes. The source does not claim a globally atomic filesystem transaction or hostile same-UID protection (`Source:128`).
- Reviewed file hashes were unchanged between the two metadata inspections in this review.
