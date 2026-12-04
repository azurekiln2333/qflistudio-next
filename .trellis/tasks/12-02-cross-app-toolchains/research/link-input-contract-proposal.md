# Link-only CRT and system-stub proposal — C++ Android toolchain

Status: **draft, unadopted; byte-profile and packaging evidence are required.** A5 `design.md:482` keeps the no-ELF-assets rule. This note proposes a *separate*
explicit link-only role for the immutable original CRT `ET_REL` objects and system stubs, installed under a private `libqfli_link_*` prefix. It does
not reuse `kind=data`, does not weaken or replace the assets rejection, and claims no adoption. If §4 fails, the model remains unadopted; nothing here
fabricates an exception. Drafting unit: worktree `E:/MyNewProjects/Temp/qflistudio-next-link-inputs-20261204`, one file. Root owns Git publication and
decides after independent review.

## 1. Exact sources

Next authority `qflistudio-next` A5 `67b384e0be946af43796852ceb920f15ee0b5c42`: `design.md` `40c81bc0e2da3c9339ecaab8c0069627d92c637a` (111876 B),
`implement.md` `cc147c9026accc8ce5632305d81b9c73c28178cc` (58139 B), `research/amendment5-review-receipt.md`
`2a0be7a9317f6caf8ad8f40047a21e12ffec86a0` (4374 B). C++ `qflistudio-cpp` `726ea5181fcd5a26489817f4f67d2b3d3882490e`: `package-android-llvm.ps1`
`a04fb27dce3be059a66a9cb61c9ff72b574548aa` (17050 B); `stage-android-extension.py` `1f9a8bbf722a4137612f41311ab640979d18e02b` (63640 B);
`android-toolchain-driver.c` `2572bed917239dfddc85c7cb43e31bd2f12b0e60` (82020 B); `package-ci-artifact.py` `3b4c8ef8b707708832ca444ccd7f6e35e00e9eb7`
(12233 B); `README.android.md` `4a1dec174be537b3b5bedabccde32e84b09ef75f` (7524 B); `test_android_toolchain_driver_process.py`
`8b2297ef67c134c2f280f149913dc4329b9ca5a5` (63005 B); `run_android_toolchain_driver_checks.sh` `0132c22e3cfb54411a212dc369717c17728d118b` (11001 B);
`android/toolchain-extension/build.gradle.kts` 63-69; `src/main/AndroidManifest.xml` 2-6; `.trellis/spec/backend/cross-app-toolchain.md`
`f809762d38bee51e540543190317926ab2fb4cb1` (6395 B); `.trellis/tasks/12-03-cross-app-toolchains/research/link-time-elf-evidence.md`
`ddd2a335e3c63af738fe6573de935e24014eb25d` (38380 B); `.trellis/tasks/12-03-cross-app-toolchains/research/android-driver-tests.md`
`b15be932f36ca62061a51c8abfc5a6a801a3b026` (17331 B). Line numbers are exact at `726ea51` and A5 `67b384e`.

## 2. Why existing mechanisms cannot carry these bytes

**`kind=data` excluded.** A5 `design.md:444-450` defines `data` as a native-directory VM image "loaded by a runtime"; no runtime loads a CRT object,
and A5 `implement.md:558` (A27) forbids executable ELF under `data`. **`Link` excluded.** A5 `design.md:467-471` binds `nativeFile` to an inventoried
native file and forbids absolute or system targets. **Assets excluded.** A5 `design.md:482-484` rejects an extracted ELF header and lists link-time
stubs as data; both cannot hold for an ELF-header stub. **Driver requires leased asset paths.** `android-toolchain-driver.c:331-373` requires ten
`assetsRoot` paths (`<triple>/21/crtbegin_so.o`, `crtend_so.o`, `libc.so`, `libc++.so`, `libatomic.a`, `libunwind.a`, the builtins archive and three
headers) via `open_regular_relative`; relocating them is an intentional driver adaptation. **Runtime copies exist.**
`package-android-llvm.ps1:172-186` installs `libc++_shared.so`, `libqfli_clang.so`, `libqfli-ld.lld-.so` and `libqfli_executor.so`, each gated on the
`Inspect-Elf` LOAD rule (`:182-184`). **Android extracts native libraries.** A5 `design.md:99-100` and CPP `build.gradle.kts:63-69` plus
`AndroidManifest.xml:6` set `useLegacyPackaging`/`extractNativeLibs`; A5 `design.md:101-107` requires real kind and 16 KiB `PT_LOAD` alignment for
"all native payloads". This and the runtime-copy point produce the block in §4.

## 3. Proposed decision (review-ready, not adopted)

Add one closed top-level manifest member, `linkInputs`, beside `nativeFiles` (A5 `design.md:426`). This is a candidate manifest change: it adds a
member and a row type, so it does **not** claim schema stability.

### 3.1 Role, install naming and collision rules

| Item | Role | Location | Executable or load target |
|---|---|---|---|
| driver, `clang`, `lld`, `executor` | `pie` | `nativeLibraryDir` | yes |
| `libc++_shared.so` | `shared` | `nativeLibraryDir` | loadable, approved runtime |
| CRT originals (2) | **`linkOnly` `elf-rel`** | `nativeLibraryDir/libqfli_link_<role>.so` | never |
| system stubs (3) | **`linkOnly` `elf-dyn-stub`** | `nativeLibraryDir/libqfli_link_stub_<name>.so` | never |
| `libc++.so` scripts, `libatomic.a`, `libunwind.a`, builtins, headers, licenses | `files` | leased assets | no |

Proposed basenames: `libqfli_link_crtbegin.so`, `libqfli_link_crtend.so`, `libqfli_link_stub_libc.so`, `libqfli_link_stub_libm.so`,
`libqfli_link_stub_libdl.so`, all inside A5 `design.md:439-440`.

- **Platform native-basename collisions are forbidden.** No link-only `file` may equal a platform or installed native
basename: `libc.so`, `libm.so`, `libdl.so`, `liblog.so`, `libc++_shared.so`, `libc++_static.a`, or any `libqfli_*` runtime file. This is a *file
basename* rule.
- **The stub's original `DT_SONAME` is not rewritten, and is not a collision violation.** Clang resolves `-lc`, `-lm`, `-ldl` and `-lc++` against the
`--sysroot` holding these files, so the bytes must keep the platform SONAME the linker expects. `libqfli_link_*` exists only so the *installed file
name* is not a platform basename. Nothing requires rewriting, stripping or retagging the original `DT_SONAME`.
- A link-only `file` is never a `commands` target (A5 `design.md:439-442`), never an `execve` target, and never a `dlopen` target. The `libqfli_link_`
prefix is a reservation this decision would need.

### 3.2 Inventory row, identity and pinned API/triple

Closed shape: `{path,file,abi,api,triple,format,role,size,sha256,machine,eType}`.

- `path` is the leased linker-visible destination the driver requires, e.g. `sysroot/usr/lib/aarch64-linux-android/21/crtbegin_so.o`.
- `api` and `triple` are mandatory and pinned, e.g. `21` and `aarch64-linux-android`. A row's `path` must be exactly
`sysroot/usr/lib/<triple>/<api>/<basename>` (or the triple-root form the driver requires). `abi` maps to exactly one `triple`, and `(abi,file)` is
unique across all rows, so no two rows install the same file. Duplicate `(abi,file)` or `(abi,path)` is rejected.
- `format` is `elf-rel` or `elf-dyn-stub`; `role` is `crt-start`, `crt-end` or `system-stub`, checked against `path` so a CRT row cannot carry a
`libc.so` destination or the reverse. `machine` is `183` (`EM_AARCH64`) or `62` (`EM_X86_64`), equal to `abi`; `eType` is `1` (`ET_REL`) or `3`
(`ET_DYN`), equal to `format`.

**Layout link.** A host-created link at `path` targets one immutable row, `nativeLibraryDir/<file>`. The target is fixed by `(abi,file)` and cannot be
retargeted by a later row, a later lease or a package update; a lease binds it. It is not an app-private path, absolute path, system path or second
link, so A5 `design.md:467-471` is met by explicit owner text, not by reuse.

### 3.3 Link-only bytes live on `LD_LIBRARY_PATH`: no overclaim

`nativeLibraryDir` **is** `LD_LIBRARY_PATH` for driver children (`android-toolchain-driver.c:800-801`, `1037-1038`). A link-only file therefore
resides on a directory that is on that variable. The model asserts only what that implies, and no more:

1. The file is on a `LD_LIBRARY_PATH` directory, so the model does not claim the file is never on that path.
2. Its file basename is private and distinctive (§3.1), so it cannot satisfy any platform name lookup.
3. The row keeps its original `DT_SONAME`; the model does not claim the object carries none. It instead requires that the *installed file name* never
collides (§3.1) and that no other installed file carries a `DT_SONAME` equal to a private `libqfli_link_*` name.
4. The row prohibits `DT_RPATH`/`DT_RUNPATH` entries, and any runtime search root under `sysroot/` or any leased assets path.
5. The row is never `dlopen`ed, `execve`ed, or named by a `DT_NEEDED` of an approved runtime.

**Observed resolution, not asserted.** The model requires a probe that observes actual resolution, rather than a paper claim: every platform library
(`libc.so`, `libm.so`, `libdl.so`, `liblog.so`) resolves from the platform (`/system/lib64` or `/apex/**`), and `libc++_shared.so` resolves from the
approved installed runtime. CPP already treats the platform names as skippable at `stage-android-extension.py:62-63` and `:1094-1100`, and
`package-android-llvm.ps1:90-95` allows only `libc.so`, `libm.so`, `libdl.so`, `liblog.so` and `libc++_shared.so` as `DT_NEEDED`.

### 3.4 Validation, with facts the C++ owner still must supply

`link-time-elf-evidence.md` §8.3–§8.4 records only size, SHA-256, class, endianness, machine and `ET_DYN` for the stubs; it records no `DT_NEEDED`,
`DT_SONAME`, interpreter, entry, section or symbol facts. This note therefore claims no stub type, entry, interpreter or dependency profile beyond
what those rows prove. Size/hash, class, endianness, machine and type bind the observed original bytes. Additional rules below are proposed
validation requirements, not observed facts. For CRT `elf-rel`, require `e_entry == 0` and no program headers, hence no `PT_LOAD`, `PT_INTERP` or
`PT_DYNAMIC`. If an original CRT does not match, report its actual profile for review; never rewrite it to pass. A stub's program headers, entry,
executable sections and dynamic flags require the owner profile below; this draft does not invent a no-LOAD rule for an `ET_DYN` stub.

Require complete headers, checked table counts/entry sizes and overflow-safe file-backed table/section extents. `SHT_NOBITS` has a declared memory
extent, not file-backed `sh_size` bytes; validate its structural references without requiring those bytes in the file. Validate symbol and
relocation records against the recorded ELF kind: ET_REL relocation offsets refer to target sections, while dynamic relocations use their own
address mapping. The actual supported relocation/section profile must be pinned before implementation. Collect `PT_GNU_STACK`, `DT_RPATH` and
`DT_RUNPATH` too; no undocumented exception list is granted.

Checks that are **blocked until the C++ owner supplies the pin**: each stub's full program-header/section profile, entry, `PT_INTERP`, `PT_DYNAMIC`, `DF_1_PIE` and textrel
state, its exact `DT_NEEDED` set and `DT_SONAME`, and its symbol versions. Those become the closed accepted `elf-dyn-stub` profile; until then no stub
row can be fully validated. The stager `pie`/`shared` gate `stage-android-extension.py:567-590` is unchanged; this adds a separate validator and
relaxes nothing.
### 3.5 Driver adaptation and static archives

`android-toolchain-driver.c:331-373` opens ten required paths under `assetsRoot`. Three are ELF link inputs: two CRT objects and `libc.so`.
The other seven are the libc++ linker script, three original archives and three headers. The complete sysroot additionally includes libm/libdl
stubs; CPP must confirm the complete linker-consumed set, not derive it solely from that ten-path preflight.
The proposed adaptation resolves each declared installed target with `O_NOFOLLOW`, `O_CLOEXEC`, `S_ISREG`, size/hash and exact lease binding.
Clang must consume the same inventoried target through the host-created layout link; changing only preflight does not establish linker parity.

The three required original archives retain their leased paths pending policy review. `ar` magic is not evidence of safety. Define a separate
typed archive/member inventory before adoption: exact byte hash, member ordinal/name/size/hash and role per ABI/API, explicit symbol/name tables,
and validated ELF member profiles. Regular archive name-table references are not external file references. Reject thin archives, external member
references, nested archives and undeclared members. Determine repeated member-name handling from the actual original archives; never silently
collapse them into a map or repack/delete required inputs. Wrapping CRT or stubs in an archive to bypass ELF rejection remains forbidden.

### 3.6 Resource bounds

No new limit field. `assetBytes` (0..2147483648) and `assetFiles` (0..100000) cover the linker-visible bytes. For `linkInputs` alone: at most 8 rows
per materialized layout, at most 4194304 link-only bytes per ABI in the native directory, and at most 65536 bytes per incremental read buffer. Hash
the complete file and validate all declared table entries under checked finite record counts; 65536 is not a prefix-only validation allowance. These
native-directory bytes are new and are not in `assetBytes` today. Before adoption, Next and release must define an explicit APK/native-byte budget
and its accounting. The separate installation preflight of `design.md:555-558` also applies; `design.md:105-107` defines alignment, not a size ceiling.

## 4. Two separate gates: diagnostic proof, then the reusable Next-UID gate

These are deliberately **not** one gate, so the diagnostic does not wait circularly on a gate that does not exist yet.

**Gate D — diagnostic packaging and installation byte proof.** Owner: C++ producer, in its own hosted workflow, with typed receipts (source SHA, run
ID, attempt, job ID, ABI, per-file size and SHA-256). It proves only that the link-only rows survive packaging and installation byte-for-byte and that
they are not load targets, on two separate x86_64 profiles per CPP `android-driver-tests.md:122-126`: **D1** on API 29 at 4096-byte pages, and **D2** on API
>= 35, x86_64, at actual 16384-byte pages. D2 is x86_64 only, because the actual 16 KiB-page runtime here is x86_64 (`design.md:136`, `1730`). ARM64
is **build and static packaging only** per A5 `design.md:1726` ("ARM64 packaging is not ARM64 run"); no ARM emulator run is invented here.

Gate D compares APK member bytes with the producer's declared hash for both ABIs. On the x86_64 runtime profiles it also compares the installed
`nativeLibraryDir/libqfli_link_*` bytes. ARM64 evidence stops at build/static packaging and makes no installed-byte claim. The runtime diagnostic also
records that no `libqfli_link_*` file appears in any `dlopen` list, `execve` argv or `DT_NEEDED` of an approved runtime, and that platform names
resolve from the platform and `libc++_shared.so` from the approved installed runtime. Gate D **does not** accept, substitute for, or imply a Next-UID
result.

**Gate N — reusable Next-UID gate.** Owner: Next plus release. Two-APK launch from Next's UID, API 29 / 4 KiB and API >= 35 / x86_64 / 16 KiB, on a
real hosted x86_64 emulator, with the foreign native directory and UID checks of A5 `design.md:125-139` and CPP `android-driver-tests.md:122-127`.
This gate does not exist yet. Gate D may pass while Gate N stays unsatisfied, and Gate D passing grants no eligibility, candidate, promotion, signing
or release status.

**Root disposition for the next step.** Next requests a diagnostic-only CPP fixture for the original pinned bytes and the observations above.
Its pass criteria are byte preservation and observed linker/runtime behavior, not A5 eligibility. It may use an isolated diagnostic APK and hosted
workflow without publishing an extension candidate. This research permission changes no production package, legacy input, frozen manifest or
acceptance rule. A5 `design.md:101-107` still requires valid native kind and 16 KiB `PT_LOAD` alignment. A later immutable amendment must explicitly
define the separate non-loadable CRT role, stub profile, archive policy and resource ceilings before production adoption. Diagnostic failure retains
current rejection; diagnostic success only supplies evidence for that amendment.

## 5. Rejected options

ELF members in the data ZIP (A5 `design.md:482` stays in force). `kind=data` reuse (`data` is a runtime-loaded VM image; A27 forbids it). `Link` reuse
without owner text (`design.md:467-471` binds `nativeFile`, forbids system targets). Platform basenames such as `libc.so` in the native directory
(violates §3.1). Rewriting or stripping the stub's original `DT_SONAME` (breaks the linker's expected platform name; the model forbids it). CRT
wrapper, `ar` rewrap or rename-as-fix (changes linked bytes or only the name; needs link-parity proof, and no wrapper workaround is adopted). Deleting
stubs or archives from the shared ZIP (breaks the legacy link path; `package-ci-artifact.py:56-61`). `chmod`, target-SDK downgrade or hidden linker
use (A5 `design.md:993-996`). `ar` magic accepted without a member policy (magic is not a member validation result, §3.5). Asserting that `libc`
resolves from the native directory, or that a link-only file is never on `LD_LIBRARY_PATH` (§3.3). Claiming an ARM emulator run (§4). Treating Gate D
as a Next-UID result (§4).

## 6. Owner gates

G1, Next contract owner: accept or reject the `linkInputs` member, the `linkOnly` role, the `libqfli_link_*` reservation, the `design.md:101-107`
carve-out, and the immutable-target layout-link text. G2, C++ owner: the §3.4 fact pin (interpreter, dynamic, `DT_NEEDED`, `DT_SONAME`, symbols), the
§3.5 driver adaptation and archive policy, and Gate D ownership. G3, Next runtime owner: the Gate N profile. G4, Core owner: state whether the
manifest member needs a codec change; this note does not assume none. G5, release owner: state whether the new member affects release-record schemas;
this note does not claim it does not.

Until G1 concludes, current rules hold: A5 `design.md:482` rejects ELF data, `stage-android-extension.py:779-780,835-836` rejects ELF data payloads,
and CPP `.trellis/spec/backend/cross-app-toolchain.md:55-57` keeps that gate.

## 7. Evidence limits

Source reading only: no build, test, lint, package, link, install, device or emulator step, and no dispatched agent. No hosted run ID, job ID or
digest exists for this model. Historical sizes and hashes cite `link-time-elf-evidence.md` §8.3–§8.4 (producer run `46815303681` attempt 1, inspection
run `47194519137` attempt 1), which predates `726ea51` and binds no current head. This note does not claim the historical composition, the legacy link
path or the stager is correct. It proves only which bytes the current code requires, where, and which facts remain unsupplied. An independent reviewer
checks it; root decides after corrections.
