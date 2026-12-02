# Android Toolchain Contract Research

> Status: sourced research only. No Android contract is frozen here. Root owns
> `design.md` and `implement.md` and decides the final contract.
>
> Scope: Android packaging/execution constraints, existing language-runtime
> evidence, and the capability-model clarification needed by the PRD.

## Findings that constrain the design

1. Android app-private writable output is not a generic executable location.
2. A JNI shared library, a command-line executable, and a runtime data archive
   are different artifact types. Renaming one does not turn it into another.
3. The language repositories have different Android and OHOS capabilities.
   Keep common action names and meanings, but publish supported actions per
   platform. Do not fabricate parity between platform action sets.
4. Current Rust and C++ native implementations are distinct models. Rust uses a
   shared-library FFI session API. C++ already packages real Android executors
   and runs generated shared objects through a separate executor path.
5. Python's current Android runtime is JNI in-process. It has no CLI binary.
   Exposing it as a subprocess command requires a real wrapper or a separately
   designed in-process bridge; a renamed JNI `.so` is not a CLI.
6. Dart Android has source execution and Kernel compilation with SDK 3.13.5.
   The current OHOS Dart app exposes no corresponding interop receiver, and its
   portable runner is run-only.

## Official Android execution and SELinux evidence

### Android 10 / API 29 behavior

The Android behavior-change page, section **Removed execute permission for app
home directory**, states:

> "Execution of files from the writable app home directory is a W^X violation."
>
> "Apps should load only the binary code that's embedded within an app's APK
> file."
>
> "Untrusted apps that target Android 10 cannot invoke `execve()` directly on
> files within the app's home directory."

It separately describes writable-fd restrictions for in-memory modifications
of executable code loaded with `dlopen()`, including shared objects with text
relocations. The text does **not** say that every read-only shared object in an
app data directory is categorically unloadable. It does say that changing a
file mode is not a generic authorization to `execve()` generated app-private
binaries. A `chmod` call alone cannot establish an execution contract.

Source: <https://developer.android.com/about/versions/10/behavior-changes-10>

### AOSP Android 14 policy

The requested AOSP source is branch `android14-tests-dev`:

<https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/android14-tests-dev/private/app.te>

At lines 425–427, its comment says "Allow apps to read/execute installed
binaries" and grants `appdomain` `apk_data_file` read/map/execute-related
permissions:

```te
allow appdomain apk_data_file:dir { open getattr read search ioctl lock };
allow appdomain apk_data_file:file { getattr open read ioctl lock map x_file_perms };
```

At lines 495–512, it explains that selected sensitive domains must not execute
from `/data` and excludes `apk_data_file` from that `neverallow` set. This is
consistent with keeping packaged installed binaries distinct from arbitrary
app-data output. The policy is not evidence that every arbitrary file or every
cross-package native-library path is executable; filesystem labels, DAC,
linker namespace, ABI and device behavior still need target validation.

### Contract implication

- Do not use `chmod` as the solution for executing generated ELF from `filesDir`,
  `cacheDir`, or a project directory.
- Do not generalize by lowering `targetSdkVersion`.
- Do not bypass system policy with hidden linker APIs or hidden linker paths.
- A source-generated native artifact must have a language-owner-backed,
  API-29+-compatible execution design and cloud device evidence. The existing
  C++ read-only `dlopen()` route is a candidate mechanism, not proof for other
  languages or every device.
- Keep data archives (headers, sysroots, VM data, standard libraries, licenses)
  in assets and private data storage; they are not executable code merely
  because they accompany a command.

## Artifact types: do not conflate them

| Kind | ELF/API nature | Appropriate use | Not equivalent to |
|---|---|---|---|
| Packaged CLI | Real Android PIE executable, stored under APK `jniLibs/<abi>/lib<name>.so` and installed in the owning app's `nativeLibraryDir` | `ProcessBuilder` / `execve` candidate, subject to package-path access, dependencies, ABI and device evidence | JNI shared library |
| JNI/FFI shared library | Loadable shared object exporting native functions; normally loaded into a process with JNI/FFI | In-process API such as Python `nativeRun` or Rust `qfli_miri_run` | CLI merely by prefixing its name with `lib` or adding `.so` |
| Executable wrapper | Separately compiled real Android executable that translates argv/stdin and output into a library API, or links to a runtime API | A deliberate CLI facade for a library-only runtime | The underlying library itself |
| Runtime/data archive | Non-executable data: SDK modules, sysroot, headers, bytecode VM data, certificates/licences | Read-only bundled assets, then integrity-checked extraction into app-private data | A command or a W^X exception |
| Generated program | User-produced ELF, shared object, bytecode, Kernel, or source | Run/load only through a language-specific supported mechanism | A packaged trusted executable |

Renaming a JNI `.so` to `lib<command>.so` changes only the filename. It does
not change the ELF type, provide `main`/argv semantics, add a command protocol,
or create an executable wrapper. Every package command entry should identify
its artifact kind and invocation strategy; do not infer these from a filename.

## Source-backed language evidence

### Rust — w6C / `qflistudio-rust`

- `native/miri_adapter/Cargo.toml:9` declares `crate-type = ["cdylib"]`.
- `native/miri_adapter/qfli_miri.h:74` declares
  `qfli_miri_run(QfliSession *)`; lines 114–125 expose a separate analysis
  session API.
- `native/miri_adapter/README.md:43–55` describes the shared-library session
  ABI: run on a worker, copy output through ABI calls, cancel through a session
  handle, and retain the library for process lifetime. It explicitly says the
  adapter has no CLI subprocess, process exit, or process-wide fd redirection.
- `native/miri_adapter/qfli_miri.h:90–95` says analysis compiles with pinned
  rustc and stops before Miri evaluation. It never runs user code, Cargo, build
  scripts, or proc macros, and writes no files.
- `lib/rust_runner.dart:45–70` selects embedded Miri on Android/OHOS/iOS;
  desktop uses the Cargo/rustc subprocess route. `rust_terminal_commands.dart:235–245,350–354`
  explicitly returns status 127 for `rustc`/`cargo` CLI commands on mobile.
- `lib/main.dart:37–43` configures `NativeMiriAnalysisTransport` on Android,
  iOS and OHOS. The adapter's analysis ABI type-checks/compiles for diagnostics,
  stops before interpretation, and writes no compiler output artifact.
- `lib/native_miri_runner.dart:13–20` identifies the runner as FFI to the
  packaged rustc/Miri engine. The adapter interprets/executes source through
  Miri; it is not a native Rust executable compiler output.

**Research recommendation:** model Android's existing Rust `run` action as
source execution through the Miri shared-library session API, and `analyze` as
a separate diagnostic-only action when the packaged library exports the
analysis ABI. `analyze` compiles/checks the source internally but writes no
object or executable artifact. Do not advertise `rustc` or `cargo` CLI
commands; existing mobile terminal routes return 127 for them. If the Android
extension must expose a terminal command, it needs a real Android executable
wrapper implementing a documented command protocol and translating the request
into the Miri session API. The wrapper is new work, not a renamed `cdylib`.
Keep external Cargo crates unsupported unless the owner adds and proves a
dependency-resolution/build design. Do not advertise a separate artifact
`compile` action on the basis of the analysis ABI.

### C++ — w6J / `qflistudio-cpp`

- `native/toolchain/README.android.md:3` pins Android LLVM 15.0.7 and NDK
  27.0.12077973.
- `README.android.md:47–59` packages three Android-ABI native files plus
  toolchain/resource assets. Lines 61–64 say the three `libqfli*.so` files are
  **PIE executables with APK native-library names**, installed and started from
  the read-only native-library directory. Their executable ELF type, not their
  `.so` suffix, is what makes them CLI processes.
- `README.android.md:104–119` defines a distinct executor with `--exec` and
  `--run` modes. `native/toolchain/android-executor.c:18–24` creates a process
  group and parent-death handling. Lines 40–58 load a generated shared object
  with `dlopen()` and call its exported `main`.
- `android/app/src/main/kotlin/com/example/qflistudio/c/NativeCompilerBridge.kt:222–225`
  compiles a generated PIC shared object, calls `setReadOnly()`, and passes it
  to executor `--run`. This is the existing shared-object strategy. It does
  not directly `execve()` a generated app-private ELF.
- `README.android.md:124–126` specifies 16 KB linker page-size options and
  read-only output before loading. Lines 151–157 explicitly leave SELinux,
  actual page-size behavior, app execution and device behavior to app/device
  validation.
- `native/toolchain/README.ci.md:36–42` distinguishes Android LLVM 15.0.7 / NDK
  27 from OHOS LLVM 22.1.0 / WASI SDK 33. The OHOS/WASI toolchain must not be
  substituted for the Android native target.

**Research recommendation:** represent the compiler, linker, executor and
resource data as separate artifacts and commands. Preserve the explicit
`generated-shared-object -> read-only -> executor dlopen/run` strategy as a
C++-specific candidate. Do not assume its Android device proof transfers to
other packages, generated ELF forms, ABIs or 16 KB devices. The `.so`-named
packaged PIEs are executable wrappers/tools; `program.so` is a generated
loadable output; sysroot and headers are data.

### Python — w6T / `qflistudio-python`

- `native/README.md:7–12` identifies MicroPython 1.24.1 and the chain
  `Dart -> MethodChannel -> Kotlin/JNI or ArkTS/NAPI -> libqfli_py.so ->
  MicroPython`.
- `native/src/qfli_py_bridge.h:4` describes the shared object as the in-process
  execution path. Lines 67–87 distinguish compile-only bytecode from execution
  through `qfli_py_execute`.
- `android/app/src/main/kotlin/com/azurekiln/qfli/pyflow/QfliPyNative.kt:31`
  loads `qfli_py` with `System.loadLibrary`. Lines 45–59 declare JNI native
  functions; lines 136–157 handle run/check/compile calls on an executor.
- `ohos/entry/src/main/ets/entryability/EntryAbility.ets:45–48` registers its
  current NAPI Python channel. The rest of the current ability has platform,
  picker, share and login handlers, but no QFLI interop compile/run receiver.
  Its `Want` use around lines 86–90 opens a URL; it is not a toolchain interop
  receiver.
- `ohos/entry/src/main/ets/plugins/QfliPyNative.ets` is the app-local NAPI
  bridge. It is not a cross-app Want receiver.

**Research recommendation:** Python's actual run/check/bytecode-compile
capabilities are library calls. A future extension CLI needs a real PIE wrapper
that invokes the Python C ABI and defines its file, stdin, stdout, stderr,
cancellation and artifact semantics. Alternatively, the Android interop may
use a separately designed library bridge; the existing JNI library cannot be
passed to `ProcessBuilder` as if it were a command. OHOS Python interop receiver
is absent in the inspected source and would be new work.

### Dart — w6M / `qflistudio-dart`

- `native/dart-sdk/android/README.md:3–5` identifies Android Dart 3.13.5:
  upstream C++ VM, source execution and reusable Kernel compilation.
- `README.md:110–121` documents a prepared `dartvm` executable, SDK data
  extracted from assets, source or `.dill` execution, Kernel compile and
  process cancellation. These are Android-specific SDK capabilities.
- `lib/dart_runner.dart:19–27` maps Android run/compile commands to the native
  SDK, but routes OHOS/iOS/web to the portable interpreter for run.
- `lib/dart_runner.dart:169–173` refuses Kernel compilation when the native
  SDK is unsupported, stating the portable runtime is run-only.
- `ohos/entry/src/main/ets/entryability/EntryAbility.ets` exposes picker,
  sharing and platform handlers. The inspected ability has no Dart toolchain
  interop receiver.

**Research recommendation:** Android may declare `run` and `compile` (Kernel)
when the extension package actually provides the SDK executable and assets.
OHOS currently supports portable `run` only; Kernel compile is unsupported
there. Do not copy Android's action list onto OHOS, and do not describe Kernel
output as a native Android ELF.

### Other repositories

The sources read above do not establish complete Android command/action
contracts for Go, Java, Lua, SQL, JSON, Note or Web. Query each owner's actual
runtime and packaging before freezing names. The PRD's initial common action
table is a proposal, not evidence that all platform implementations have that
capability.

## Capability contract clarification for root

The current PRD section 3 says the Android metadata and OHOS capability
response declare the same content. Read literally, that requires equal action
sets even where source proves platform differences:

- Rust Android/OHOS have embedded Miri `run` through a shared-library session
  API. `analyze` is separately supported when the library contains the analysis
  ABI; it is compiler-backed diagnostics, not artifact-producing `compile`.
  The `rustc`/`cargo` terminal commands still report 127 on mobile.
- Dart Android 3.13.5 has source run and Kernel compile. OHOS portable runtime
  has run only.
- Python Android has JNI run/check/bytecode behavior, but no subprocess CLI.
  The inspected OHOS source has no interop receiver.

**Necessary clarification for the PRD:** define shared action names with shared
semantics, then declare a per-platform supported-action set and implementation
kind. The Android and OHOS capability documents should use the same schema and
action vocabulary, but need not list identical actions. Do not advertise an
unsupported action or synthesize an implementation to achieve parity. Root
owns the wording and final choice; this research does not modify the PRD.

Suggested shape for discussion (not a frozen schema):

```json
{
  "actions": ["run", "analyze"],
  "implementation": {
    "run": {"kind": "shared-library-session", "artifact": "libqfli_miri.so"},
    "analyze": {"kind": "shared-library-session", "artifact": "libqfli_miri.so"}
  },
  "commands": {}
}
```

For CLI-backed tools, `commands` should map a visible command to an artifact
kind and a verified executable filename. Keep action capability separate from
command availability; a tool can support app-level `run` without exposing
`python`/`rustc` CLI in the terminal.

## Android metadata, package discovery and assets

These are recommendations for root's later design review, not frozen fields.

- Derive the 11 extension application IDs from `12-02-product-rollout/prd.md`
  section 2.4 OHOS bundle-name suffixes. Existing Android application IDs
  differ (for example cpp `forge`, dart `dartwing`, java `jvmx`, Go `goshift`,
  Python `pyflow`, Rust `rustcore`). The package naming rule must explicitly
  choose the PRD bundle suffix instead of silently copying Android IDs.
- For Android 11+, list those exact package IDs in `<queries>`; the official
  package-visibility guide supports `<package>` entries for known integrated
  apps. Avoid `QUERY_ALL_PACKAGES`.
  Source: <https://developer.android.com/training/package-visibility/declaring>
- Check application IDs against source. Package IDs derived from section 2.4:

  | Language | Candidate extension package |
  |---|---|
  | cpp | `com.azurekiln.qfli.cpp.toolchain` |
  | dart | `com.azurekiln.qfli.dart.toolchain` |
  | go | `com.azurekiln.qfli.go.toolchain` |
  | java | `com.azurekiln.qfli.java.toolchain` |
  | json | `com.azurekiln.qfli.json.toolchain` |
  | lua | `com.azurekiln.qfli.script.toolchain` |
  | note | `com.azurekiln.qfli.note.toolchain` |
  | python | `com.azurekiln.qfli.pyflow.toolchain` |
  | rust | `com.azurekiln.qfli.rust.toolchain` |
  | sql | `com.azurekiln.qfli.sql.toolchain` |
  | web | `com.azurekiln.qfli.web.toolchain` |

- The extension APK should package actual executables and JNI libraries under
  ABI-specific `jniLibs` paths. Android NDK documentation describes APK
  `lib/<abi>/lib<name>.so` installation to the package's native library
  directory. `useLegacyPackaging = true` controls extraction; it does not turn
  a shared library into a CLI or prove generated-output execution.
  Source: <https://developer.android.com/ndk/guides/abis>
- Keep non-code assets separate from ELF commands. For assets, use a manifest
  with ABI, version, byte size and SHA-256; validate the signed-APK manifest
  digest before extraction; reject absolute paths, traversal, duplicate files,
  links and special entries; bound file count and expanded bytes; stage then
  atomically promote. Cache key must include package version, ABI and digest.
- `nativeLibraryDir` comes from the installed package's `ApplicationInfo`.
  Validate its package owner, ABI, files and metadata before process launch.
  Do not trust a metadata-supplied arbitrary executable path.
- Use PackageManager signing information, not package name alone. Official APIs
  include `GET_SIGNING_CERTIFICATES`, `SigningInfo` and
  `hasSigningCertificate()` (API 28+); document release trust, debug certificate
  policy and rotation behavior. The API docs note multi-signer rotation limits.
  Sources:
  - <https://developer.android.com/reference/android/content/pm/PackageManager>
  - <https://developer.android.com/reference/android/content/pm/SigningInfo>
- Keep only an explicit arm64-v8a/x86_64 ABI set if that remains the product
  target. Verify ELF machine, every `PT_LOAD` alignment at 16 KB, dependent
  shared libraries, final APK ZIP alignment and runtime behavior on the hosted
  x86_64 16 KB emulator. `useLegacyPackaging` is not an ELF alignment check.
  Source: <https://developer.android.com/guide/practices/page-sizes>

## Terminal command and process implications

- Core's `lib/terminal/shell/local_shell_io.dart:22–50` uses a sandbox backend
  and an optional host command delegate; lines 60–88 mark mobile shells as
  unavailable. `sandbox_shell_backend.dart:10–24, 220–240` routes explicit
  supported commands through a delegate and reports unsupported commands.
- Therefore, "put every command on PATH" is not sufficient for this app's
  Android terminal. Current Core does not launch a general Android shell.
  Route supported commands through an explicit command registry and the
  delegate. Preserve built-ins. Treat pipelines/redirection/globbing as
  unsupported unless Core implements them; do not send a user command string to
  a hidden/system linker or assume `/system/bin/sh` is executable.
- For a CLI wrapper, pass an argv list directly; do not interpolate into shell
  text. Keep cwd project-scoped and validate paths. Connect stdin/stdout/stderr,
  close stdin at EOF, bound output, preserve exit status, and define cancellation
  for in-process FFI separately from process-tree cancellation.
- C++ demonstrates an executor-owned process group. Rust Miri and Python JNI
  use cooperative session/token cancellation instead. A single cancellation
  rule cannot be inferred from the extension package name; record cancellation
  behavior by implementation kind.

## Questions left for root / language owners

1. Does Android interop permit an in-process extension-library bridge, or must
   every extension expose a CLI process? This decides how Rust/Python fit.
2. If CLI commands are required, which owners will build and support true PIE
   wrappers for Rust Miri and Python MicroPython? Define command syntax and
   artifact semantics without claiming `rustc`/`python` compatibility.
3. Will the action vocabulary distinguish `analyze`, `compile`, `run`, and
   `format`? Rust's analyzer is not artifact compilation; Dart Kernel compile
   produces `.dill`, not native machine code.
4. How should capability documents express per-platform action subsets and
   implementation kinds while preserving common action semantics?
5. What Android evidence is required before accepting a language-specific
   generated-code execution route on API 29+ and 16 KB page devices?
6. Confirm the extension package IDs from the product-rollout bundle suffixes;
   do not conflate these with existing Android app IDs.

## Final status

This file records evidence and candidate constraints only. It does not select
how Android loads cross-app libraries, does not approve `chmod` as a workaround,
does not lower target SDK, does not use hidden linker APIs, and does not freeze
the extension manifest or capability contract. Root owns all design decisions.
