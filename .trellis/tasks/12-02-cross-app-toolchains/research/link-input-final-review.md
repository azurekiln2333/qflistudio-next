# Research: Link-input diagnostic proposal final review

- Query: Review the corrected draft for concrete remaining contradictions or unsupported claims.
- Scope: internal; diagnostic decision only, not schema adoption.
- Date: 2026-12-04

## Findings

Required edit: `link-input-contract-proposal.md:134` attributes an APK size ceiling to A5 `design.md:105-107`. Those lines require ELF `PT_LOAD` alignment and final APK ZIP alignment; they define no APK size ceiling. Replace the claimed ceiling reference with an explicit owner decision on APK/native-byte budgeting. The separate installation preflight reference at `design.md:555-558` is accurate.

No additional concrete contradiction was found in the corrected diagnostic scope. The draft retains the frozen extracted-ELF rejection, distinguishes diagnostic Gate D from Next-UID Gate N, requires original stub SONAME preservation, records the actual native-directory `LD_LIBRARY_PATH`, leaves unknown stub profiles for owner evidence, handles `SHT_NOBITS` without file-backed byte assumptions, and limits ARM64 evidence to build/static packaging.

### Files found

- `research/link-input-contract-proposal.md` — proposed link-only inventory and diagnostic gates; reviewed lines 1-193.
- `design.md` — frozen Next A5 native, assets, lease and acceptance requirements.
- C++ `native/toolchain/android-toolchain-driver.c` — ten required leased paths and child library search environment.
- C++ `native/toolchain/package-android-llvm.ps1` — runtime copies and native LOAD/dependency inspection.
- C++ `native/toolchain/stage-android-extension.py` — native-kind and dependency checks.
- C++ `.trellis/tasks/12-03-cross-app-toolchains/research/link-time-elf-evidence.md` — historical per-ABI CRT/stub/script/runtime inventory.
- C++ `.trellis/tasks/12-03-cross-app-toolchains/research/android-driver-tests.md` — separate hosted Android acceptance profiles.

### Code patterns and contract evidence

- `android-toolchain-driver.c:331-373`: seven generated paths plus three fixed headers; three generated paths are the two CRT objects and libc stub.
- `android-toolchain-driver.c:800-801` and `:1037-1038`: children receive `LD_LIBRARY_PATH` pointing to the installed native directory.
- `package-android-llvm.ps1:83-95`: native runtime inspection requires LOAD segments, 16 KiB alignment and the enumerated dependency allowlist.
- `stage-android-extension.py:567-590`: existing native gate requires `ET_DYN` and LOAD segments; the draft does not alter it.
- Next `design.md:467-482`: existing typed layout links and extracted-ELF rejection remain frozen.
- Next `design.md:542-549`: leases remain tied to one installed snapshot and never retarget across package updates.
- Next `design.md:1724-1732`: ARM64 packaging evidence is distinct from runtime coverage; the runtime gate requires Next UID and real hosted x86_64 execution.

### External references and versions

No external reference was needed for the source-to-source contradiction. Review used the worktree sources supplied by the parent: Next A5 authority `67b384e0be946af43796852ceb920f15ee0b5c42` and C++ source pin `726ea5181fcd5a26489817f4f67d2b3d3882490e` recorded in the proposal. Git operations were excluded, so this review did not independently verify checkout revisions.

### Related specs

- `.trellis/workflow.md`: preserve research findings in task files.
- C++ `.trellis/spec/backend/cross-app-toolchain.md:55-57`: historical ELF inventory never waives the current extracted-ELF rejection.
- `.trellis/spec/frontend/interop.md`: distinguish source/build observations from device acceptance evidence.

## Caveats / Not Found

This receipt reviews a draft diagnostic disposition. It does not accept a manifest schema, certify packaging/installation behavior, or satisfy either hosted gate. No builds, tests, analyzers, dependency operations, Git operations, CI dispatch, artifact downloads or nested agents were used. Only this receipt was written; the proposal remains root-owned.

## Resolution — 2026-12-04

PASS for the draft diagnostic disposition. Read-back of `link-input-contract-proposal.md:134-135` confirms that Next and release must define the APK/native-byte budget before adoption, that installation preflight remains a separate requirement, and that A5 `design.md:105-107` is correctly described as alignment requirements rather than a size ceiling. This resolves the only required edit above. No remaining required edit was identified within the reviewed scope. This PASS does not adopt the proposed schema or satisfy Gate D or Gate N.
