# 契约冻结

# Cross-app toolchain contract — revision 1, amendment 6

Status: revision 1, amendment 6 frozen on December 4, 2026 (local), following
root and independent exact-source proposal review, with JSON owner ACK, of
proposal commit `a5d582cb9934c854889e1ece2864e917d238c017`, proposal blob
`aab7a9bd7db406686f4e5562be9a090ced1ac81f`. Review and retained-surface
source receipts are in `research/amendment6-review-receipt.md`. Amendment 6
permits only the bounded Android JSON `legacy-product` applicability exception
below, retains `shared-product` byte equality, and adds normal-product and
surface-preservation implementation gates. Its predecessor is amendment 5,
`67b384e0be946af43796852ceb920f15ee0b5c42`, design blob
`40c81bc0e2da3c9339ecaab8c0069627d92c637a`. Amendments 1–5 otherwise remain
in force. No public field, object shape, schema number, protocol version, error
code, capability or named grammar changes. Amendment 5's 3..223 decoded-byte
lease package grammar and amendment 4's opaque ASCII token rule are untouched.
The signature-member classifier was accepted separately at
`3ae0f5b7648df0f3585cbdbb6fb2243b135383d2`; that acceptance remains in force.
Preview HTTP ownership proof, preserved-binary acquisition, link inputs and the
canonical ZIP/payload inventory adapter remain unadopted separate proposals.
Amendment 6 adopts none of those proposals or an OHOS transport change.
The commit containing this amendment heading is its immutable contract receipt.
JSON may implement the bounded product route and package work after receiving
that receipt. Replacement of inherited Core surfaces remains gated on the
separate explicit owner design required below; existing behavior is retained.
Core's implementation SHA follows its own passing PR and is not a contract SHA.
Any wire or capability change requires a reviewed amendment and a new freeze
receipt sent to every owner. All runtime, device and signing gates remain open
until their exact source revisions pass the hosted acceptance matrix.

## 1. Scope, owners and non-negotiable boundaries

- Next owns installed-package discovery, Android supervision, editor/terminal
  sessions, preview sessions, cancellation and installation UI.
- Core owns the shared capability/interop codecs, the eleven-product catalog,
  command registry, and the synchronized OHOS receiver framework.
- Each language owner owns a real Android PIE action driver and its runtime
  adapter, native inputs, data inventory, ordinary CLI wrappers and CI cases.
- Release owns distribution signing with one central Android key. Existing
  language application identities do not change.
- All validation runs on GitHub-hosted runners. No local build, test, analyzer,
  formatter, dependency installation, product execution or artifact download.
- Root alone performs Git, PR, push, workflow dispatch and integration.
- Android runs child processes with the **Next app's UID**, not with the
  extension's UID. It does not load extension Java/Dex or extension native
  runtimes into the Next process. Every library adapter runs in a separate
  native child process.
- There is no in-process extension-loading alternative. Go, Rust, Python and
  SQL must provide real PIE driver bridges before entering the available set.
- Capability declarations describe supported operations, not a security sandbox.
  Native processes run with Next's app privileges. Source files and projects
  are user-selected code, not trusted metadata. No service, daemon, privileged
  launcher, lowered target SDK, hidden linker API or writable-code exec bypass
  is introduced by this contract.

## 2. Identities and Android package shape

The extension package name is derived from the OHOS bundle suffix in
`12-02-product-rollout/prd.md` section 2.4, not the current Android app ID.
Core publishes one catalog used by Next, receiver generation and CI.

| Repository / primary language | Android extension ID | OHOS bundle ID |
|---|---|---|
| cpp | `com.azurekiln.qfli.cpp.toolchain` | `com.azurekiln.qfli.cpp` |
| dart | `com.azurekiln.qfli.dart.toolchain` | `com.azurekiln.qfli.dart` |
| go | `com.azurekiln.qfli.go.toolchain` | `com.azurekiln.qfli.go` |
| java | `com.azurekiln.qfli.java.toolchain` | `com.azurekiln.qfli.java` |
| json | `com.azurekiln.qfli.json.toolchain` | `com.azurekiln.qfli.json` |
| lua | `com.azurekiln.qfli.script.toolchain` | `com.azurekiln.qfli.script` |
| note | `com.azurekiln.qfli.note.toolchain` | `com.azurekiln.qfli.note` |
| python | `com.azurekiln.qfli.pyflow.toolchain` | `com.azurekiln.qfli.pyflow` |
| rust | `com.azurekiln.qfli.rust.toolchain` | `com.azurekiln.qfli.rust` |
| sql | `com.azurekiln.qfli.sql.toolchain` | `com.azurekiln.qfli.sql` |
| web | `com.azurekiln.qfli.web.toolchain` | `com.azurekiln.qfli.web` |

For example, existing SQL Android `com.azurekiln.qfli.sqlab` remains unchanged;
its extension is `.sql.toolchain` and its OHOS bundle remains `.sql`. The same
rule preserves cpp `forge`, Dart `dartwing`, Go `goshift`, Java `jvmx`, Rust
`rustcore` and Web `webforge` Android app identities.

Each extension is a pure Android application module, without Flutter, services,
receivers, providers or activities. Its merged manifest must contain no
`uses-permission`, `MAIN`, `LAUNCHER`, or launchable activity. Remove permissions
introduced by dependencies with manifest-merger removal directives. Use
`android:hasCode="false"` when the resulting module contains only native/data
payload; no Java/Dex code is required for this module.

Each installed extension contains:

```text
lib/<abi>/libqfli_toolchain.so       # real Android PIE action driver
lib/<abi>/lib<owner-tool>.so        # real PIE command, if advertised
lib/<abi>/lib<runtime>.so           # shared runtime/dependency, not a CLI
assets/qfli-toolchain/manifest.json
assets/qfli-toolchain/data/...      # data files or declared data ZIPs
assets/qfli-toolchain/capabilities.json
```

- Required ABI set: `arm64-v8a`, `x86_64`. Revision 1 publishes exactly one
  universal APK containing both ABIs. Per-ABI split APKs are not part of this
  contract and require a later revision with separate installation, signing,
  artifact-cardinality and capability rules.
- Set `packaging.jniLibs.useLegacyPackaging = true` so native code is extracted
  by the installer into `ApplicationInfo.nativeLibraryDir`.
- Validate every native executable/shared object as the correct Android ELF
  machine and its actual kind. `ET_DYN` alone cannot distinguish PIE from a
  shared library: PIE driver/CLI require a valid executable entry and Android
  interpreter/PIE properties. Check dependencies and absence of text relocations.
- Require 16 KiB-compatible ELF `PT_LOAD` alignment for all native payloads and
  owner-generated loadable output. Require final APK ZIP alignment checks
  (including `zipalign -c -P 16 4`) before and after central signing as applicable.
- Driver and language app use the same pinned runtime source/build inputs and
  same-ABI runtime artifacts. Wrappers may differ, but must not substitute an
  unrelated interpreter/compiler. CI records runtime source identity/digests.

For JSON, this equality applies to the runtime and trusted worker that perform
the advertised `validate` and `format` operations in the extension and the
Android product's `shared-product` route. Both must package and execute the same
trusted standalone worker and same-ABI runtime bytes from accepted pinned
inputs. Record runtime source/build inputs, worker, complete runtime/dependency
member inventories and per-ABI sizes/hashes. Sharing Dart source or a Dart
version label alone is insufficient. This amendment accepts no new runtime pin,
VM revision, separately rebuilt substitute or preserved-binary acquisition rule.

The only product-local equality exception is `legacy-product`: API 24–28 on an
already supported compatible installed product ABI, or API 29+ with an actual
32-bit ARMv7 product process, including an ARMv7 install on an ARM64-capable
device. API 29+ with an actual supported ARM64 or x86_64 product process uses
`shared-product`. These are internal implementation/test route identities, not
public fields, capabilities or UI strings. The exception adds no ABI, API below
24, cross-ABI emulation, non-Android route or legacy cross-app profile.

Select the route before starting each action from the platform API and actual
product process ABI/bitness, matched to its installed ABI/payload. Device
`Build.SUPPORTED_ABIS` alone is insufficient. Unknown or mismatching identity
fails explicitly; it cannot select legacy. Apply this one decision to product
Run/preview, terminal check/format, document manual validate/format and product
Tools format. Incremental editing retains its existing app-local parser under
A5. Inherited Core editor Format and the common JSON card retain their existing
behavior until their separate owner design passes the gates in §4.2 and §7.

`legacy-product` uses the existing real app-local JSON implementation and
retains its supported operations, diagnostics, cancellation and user-approved
apply behavior. For `shared-product`, missing, corrupt, incompatible or
unaccepted payload is a package/execution failure. Startup, validation, timeout,
cancellation and runtime failures stay shared results. Never retry locally,
route by document size or treat shared refusal as legacy applicability.

Retain the product's API 24+ support, ARMv7/ARM64/x86_64 split APKs, three-ABI
AAB, functions and entry points. The extension remains one universal
`arm64-v8a`/`x86_64` APK at API 29+, with unchanged inventory/cardinality, signer,
lease, Next-UID and runtime gates. Stage and verify approved shared payload in
each normal supported 64-bit product output; ARMv7 carries the explicit legacy
route, not a shared-runtime claim.

Before claiming integrated shared support, compare ordinary ARM64/x86_64 split
APKs and corresponding device-targeted installed APK sets generated from the
real AAB with the same-ABI extension and pinned stage. Bind the full trusted
worker and runtime/dependency set with exact sizes/hashes, including common
assets and the installed native directory. A selected-ABI product projection
is allowed only for this comparison; it cannot relax the extension's universal
two-ABI inventory. A universal comparison APK is additional evidence, not a
replacement for normal split/AAB and installed-route checks. JSON publishes
immutable producer, comparator, fixture and hosted-run receipts. Hosted parity
also satisfies the retained-surface requirements in §4.2 and §7 before any
availability or parity claim.

### 2.1 Mandatory foreign-native-directory execution gate

AOSP `android14-tests-dev/private/app.te:425-427` allows `appdomain` to read/map/
execute installed `apk_data_file` binaries. This is an architectural basis,
not a substitute for a two-APK test.

Before a package becomes available, a GitHub-hosted Android test must install
Next and the separately installed extension and start the extension driver from
**Next's app process**, not adb shell/run-as. Assert the driver UID equals
Next's UID, the executable path is the extension's installed native directory,
its shared dependencies load, data resources work and I/O/cancellation work.
Run API 29+ and actual 16 KiB-page x86_64 coverage. A probe in the extension's
own app, a shell-only launch, `File.canExecute()`, or a successful ELF build
cannot satisfy this gate. Failure leaves the profile unavailable with a concrete
diagnostic; do not copy the executable into private storage or weaken checks.

## 3. One canonical capability document, two platform profiles

This is the explicit interpretation of PRD section 3's "same declarations":
**both platforms carry the same complete, canonical capability document, with
separate `android` and `ohos` profiles**. They do not have to support equal
operation sets.

Each language repository versions `toolchain/capabilities.json` as the single
input. Deterministic generation writes its canonical content to the Android
asset above and the OHOS receiver's resource. CI compares decoded canonical
content byte-for-byte and records its SHA-256. No independently maintained
Android/OHOS action lists are permitted.

Canonicalization: reject duplicate object keys, floats, NUL and invalid Unicode;
encode UTF-8, recursively sort object keys by Unicode code point, omit insignificant
whitespace, retain array order and use lowercase hex digests. Schema 1 has a
closed vocabulary. The complete document is invalid if any required field has
an unknown enum, an unknown object key, a wrong type, a duplicate action/command,
invalid extension/engine/mode/delivery/presentation/command kind, or a platform
other than exactly `android` and `ohos`; reject the whole document and do not
use a partially decoded profile. Source/generator and consumers use one Core
definition. Document limit: 16 KiB canonical UTF-8. The design names are
`revision` and `platforms`; implement artifacts and the capability matrix must
use these names exactly.

Canonical string spelling applies recursively to keys and values. Escape quote
as `\"` and backslash as `\\`. Use `\b`, `\t`, `\n`, `\f` and `\r` for
U+0008, U+0009, U+000A, U+000C and U+000D respectively. Encode the remaining
permitted U+0001..U+001F controls as lowercase `\u00xx`. Reject U+0000,
invalid UTF-8 and unpaired UTF-16 surrogate escapes. Keep slash, U+007F and
all other valid Unicode scalar values literal in UTF-8, including U+2028,
U+2029 and supplementary characters. Do not normalize Unicode. Sort decoded
keys by Unicode scalar value, never UTF-16 code unit or locale order; reject
decoded duplicate keys before sorting. The hashed bytes contain no BOM or
final LF. `research/capability-canonical-vectors.json` supplies the normative
byte/digest vectors for this canonicalizer. Its primitive objects are test
inputs, not complete capability documents.

Required capability-document fields:

| Field | Type / constraints |
|---|---|
| `schema` | integer `1` |
| `protocol` | string `qfli-toolchain/1` |
| `revision` | integer 1..2147483647, increment when capability content changes |
| `language` | catalog primary language string |
| `languages` | unique sorted language strings, 1..16, includes primary language |
| `platforms` | object with exactly `android` and `ohos` |

Each platform profile contains mandatory `actions` (array of ActionDescriptor,
0..7), `commands` (object, 0..128 public command mappings), `delivery`
(`jsonl`, `final`, or `none`), `presentation` (`caller` or `receiver`), and
`nestedPath` (boolean). Android delivery is `jsonl`; OHOS foreground delivery
is `final`. An unimplemented profile has empty actions/commands, delivery
`none`, and `nestedPath=false`. Do not add self-asserted `verified:true` as a
substitute for CI/device evidence.

An ActionDescriptor has mandatory `action`, `languages` (nonempty subset of
root languages), `engine` (ASCII token 1..64), `mode` (one of the values below),
`inputs` (unique array of type tokens, 1..16), and `outputs` (unique array of type
tokens, 0..16). Optional `analysisLevel` is `syntax` or `semantic`, mandatory
for `analyze`; `queryModes` is mandatory for `query` and forbidden for all other
actions. It is a nonempty unique array containing only `statement` and/or
`script`, preserving declared array order. Missing, empty, duplicate, unknown
or wrong-type modes invalidate the entire capability document. Request
`options.mode` must be advertised in that descriptor. Optional `stdinPolicy`, `acceptedExtensions` and
`commands` are action-specific. `stdinPolicy` is one of `request-only`,
`request-preferred-project-input-file-fallback`, `project-input-file`, or
`none`. `acceptedExtensions` is a unique list of canonical lowercase suffixes;
`commands` is a unique list of public command names whose driver parser owns the
same grammar as the terminal delegate. Duplicate action names per profile are
rejected. Type tokens match `[a-z][a-z0-9-]{0,47}`. The closed schema enum set
is `action={compile,run,analyze,validate,format,query,preview}`,
`mode={artifact,source-interpreter,vm,native-shared-object,diagnostics,document,project-engine,document-preview}`;
`delivery={jsonl,final,none}` and `presentation={caller,receiver}`. Any
unknown enum invalidates the complete schema-1 document.

**Opaque ASCII token rule (amendment 4).** `ActionDescriptor.engine`,
`Archive.id` in section 4.1, and artifact descriptor `id` in section 7 each
require a JSON string whose complete decoded value matches
`[\x21-\x7e]{1,64}`. Decode JSON escapes before checking the range and length.
Each decoded character is U+0021 through U+007E inclusive; decoded character
and UTF-8 byte counts therefore agree. Require 1..64 characters, not 1..64
characters of JSON escape spelling. Do not trim, case-fold, normalize, or
impose an alphanumeric-leading rule. Empty values, spaces, controls, DEL,
non-ASCII characters and decoded NUL are invalid tokens.

Slash (`/`), backslash (`\`), colon (`:`) and quote (`"`) are valid opaque
identifier characters. Exact identity lookup is allowed, including archive
record references and advertised-engine membership. Never interpret token
contents as filesystem paths, URI syntax/components or shell syntax, or derive
paths, URIs or shell commands from them. Use the separate validated `path`,
`assetPath` and `entry` fields for filesystem and archive-entry operations.
Duplicate identities remain rejected wherever the enclosing contract requires
uniqueness. SQL's action-specific advertised-engine checks in section 7 remain
unchanged; lexical token validity alone does not authorize a query engine.

This rule applies only to those three fields and exact archive-ID references.
All named path, command, native-basename, type-token, version, `assetsVersion`,
package, session and digest grammars retain their existing constraints, with the
one package-grammar addition in §6.3. Closed object schemas and canonical JSON
escaping remain unchanged.

A complete canonical Dart capability input is representative of the required
shape and is generated identically into Android and OHOS resources:

```json
{
  "schema": 1,
  "protocol": "qfli-toolchain/1",
  "revision": 1,
  "language": "dart",
  "languages": ["dart"],
  "platforms": {
    "android": {
      "actions": [
        {
          "action": "compile",
          "languages": ["dart"],
          "engine": "dart-3.13.5",
          "mode": "artifact",
          "inputs": ["source"],
          "outputs": ["dart-kernel"],
          "acceptedExtensions": [".dart"],
          "stdinPolicy": "none",
          "commands": ["dart"]
        },
        {
          "action": "run",
          "languages": ["dart"],
          "engine": "dart-3.13.5",
          "mode": "vm",
          "inputs": ["source", "dart-kernel"],
          "outputs": [],
          "acceptedExtensions": [".dart", ".dill"],
          "stdinPolicy": "request-only",
          "commands": ["dart"]
        }
      ],
      "commands": {
        "dart": {"file": "libqfli_dart_command.so", "kind": "pie"}
      },
      "delivery": "jsonl",
      "presentation": "caller",
      "nestedPath": false
    },
    "ohos": {
      "actions": [
        {
          "action": "run",
          "languages": ["dart"],
          "engine": "portable-dart",
          "mode": "source-interpreter",
          "inputs": ["source"],
          "outputs": [],
          "acceptedExtensions": [".dart"],
          "stdinPolicy": "request-only",
          "commands": []
        }
      ],
      "commands": {},
      "delivery": "final",
      "presentation": "receiver",
      "nestedPath": false
    }
  }
}
```

This example is a contract-shape example, not proof that the named Dart driver
already exists. The package remains unavailable until its real PIE driver and
same-run gates pass. A producer must not add fields to schema 1 without a schema
revision; an unknown enum or field rejects this complete document.

### 3.1 Shared action semantics

| Action | Fixed meaning | Mode / required output |
|---|---|---|
| `compile` | Produce reusable typed program output without executing user code | `artifact`; at least one typed program artifact on success |
| `run` | Execute source or a compatible prior program artifact | `source-interpreter`, `vm`, or `native-shared-object` |
| `analyze` | Nonexecuting diagnostics for source; distinguish syntax/semantic scope | `diagnostics`; no program artifact implied |
| `validate` | Validate a document/schema, return actual validity | `document`; no user-code evaluation |
| `format` | Transform a document and return full bounded output as artifact | `document`; `formatted-document` artifact |
| `query` | Execute SQL through a selected project-scoped engine | `project-engine`; single-statement or script mode explicitly declared |
| `preview` | Present a document/site using owned preview resources | `document-preview`; presentation and URL availability explicit |

A compiler check is not `compile`; Miri analysis is not executable output.
`run` implementations may differ while retaining execution semantics. A web
preview is not general JavaScript execution. Unknown/unimplemented operations
are absent, not inferred from a language name, installed package or file suffix.

Only the **currently installed, trusted, negotiated current-platform profile**
is used for menus and execution. Installation of the Android extension does not
prove an OHOS receiver exists. Presence of a library in a language app does not
make an extension action available before its driver adapter and CI gate exist.

### 3.2 Source-constrained implementation matrix

This table is an implementation boundary, not a claim that new drivers already
exist. Every new Android action remains unavailable until its real driver and
two-APK acceptance pass. OHOS is unavailable without a negotiated receiver.

| Product | Android contract candidates | OHOS contract candidates | Forbidden inference |
|---|---|---|---|
| cpp | LLVM 15.0.7 / NDK 27: typed compile; shared-object run through packaged executor | LLVM 22/WASI compile and interpreter run, owner adapter | Native Android output strategy does not transfer to OHOS |
| dart | SDK 3.13.5: source/`.dill` run, Kernel compile | portable source run only | No OHOS Kernel compile; no raw `dartvm run/compile` CLI |
| go | Yaegi interpreted source run via c-shared wrapper | Yaegi interpreted source run | No compile, no Go SDK CLI inferred |
| rust | Miri source run; actual compiler-backed analyze via session ABI | same runtime operations if receiver/ABI supplied | No `rustc`/`cargo` CLI or artifact compile |
| python | MicroPython source run/check/bytecode only after a real PIE driver proves each action | same runtime plus new receiver | Existing JNI/FFI library is not a CLI; no action is advertised before its driver |
| java | actual JDK compile/run adapters | preserve legacy compile/run; new negotiated adapter as delivered | Legacy `analyze` is probe, not source analysis |
| json | validate/format through parity-proven native driver adapter | validate/format receiver adapter | Existing pure Dart parser is not a native CLI |
| lua | Lua source run, and `.luac` run only when owner proves bytecode/version handling through a real driver; `compile` may produce `.luac` | same operations after receiver proof | Existing FFI is not a CLI; do not infer Shell, JS, MJS or TS |
| sql | project-engine query/script bridge | engine receiver bridge | SQLite FFI and mysqld/launcher are not query CLIs |
| web | preview only; Next/Core bridge and extension Nginx | receiver-owned preview UI | No general JS, daemon or persistent background URL |
| note | preview after owner proves renderer adapter | receiver-owned preview after proof | Native parser/renderer does not exist merely by declaration |

Lua owner evidence at revision `5c16307810b1e9aaecaab2418e3be305e8978e3f`
shows the current Android graph builds a shared FFI bridge and excludes upstream
`lua.c`/`luac.c` entry points. Lua/luac enters `commands` only after an owner
builds and proves a true NDK PIE driver. The standalone product's Dart command
hook is not an Android executable. V1 is Lua-only: it excludes JS, MJS, TS and
Shell even though the Script application supports those files. `run` accepts
`.lua` and `.luac` only when the driver validates the Lua 5.4 bytecode header and
runtime compatibility. The owner may advertise `compile` only through a real
PIE adapter that calls the existing no-execution `lua_dump` path
(`native/src/qfli_lua.c:746-787`) and emits a typed `lua-bytecode` artifact; the
compile action must not execute the source. Existing FFI `qfli_lua_compile` is
source evidence, not an extension command.

Lua declares `stdinPolicy=request-preferred-project-input-file-fallback`.
The request carries an explicit `stdinPresent` boolean. Input length never infers
this flag. The selected action follows its declared `stdinPolicy`; this contract
assigns no default when a policy is absent. For Lua, true forwards finite request
bytes exactly, including an explicitly empty sequence. False requires zero
request bytes and reads only receiver-owned project-root `input.txt`; a missing
file means immediate EOF. Lua never reads inherited/global stdin. It forwards
raw stdout/stderr bytes through bounded UTF-8-safe events without trimming,
line-splitting, CR/LF normalization or dropping final newlines. A deadline is a
structured `timeout` outcome with exit code 124; a user cancel is `cancelled`
with 130; an ordinary program exit code 1 is never reclassified as timeout.
Cooperative Lua hooks cannot stop blocking native calls, so confirmed stop still
requires the supervisor's process-tree acknowledgement.

Python owner evidence shows Android `libqfli_py.so` loaded by Kotlin/JNI and
OHOS NAPI, with no Android CLI `main`. The existing bridge supports MicroPython
source execution, syntax checking and optional bytecode output, but no argv-based
executable. The Python profile advertises no Android commands or compile/run
profile until a JNI-free PIE driver wraps the same runtime, defines finite
stdin/argv/output, and passes the driver/foreign-directory gates. Renaming the
JNI `.so` is forbidden. The new wrapper may reuse MicroPython sources and bridge
semantics, but its `stdinPolicy` and bytecode artifact must be explicitly
advertised. Interactive stdin and CPython command compatibility are not implied.

## 4. Android metadata and installed manifest

Read metadata using `PackageManager` without loading extension application code.
All metadata keys use the prefix `com.azurekiln.qfli.toolchain.`.

| Suffix | Required Android metadata string value |
|---|---|
| `protocol` | `qfli-toolchain/1` |
| `language` | catalog primary language |
| `version` | toolchain version, ASCII printable 1..128 bytes |
| `actions` | canonical JSON array of unique current Android action names |
| `commands` | canonical JSON object `publicName -> lib*.so basename` |
| `assetsVersion` | ASCII token `[A-Za-z0-9][A-Za-z0-9._-]{0,127}` |
| `manifest` | `qfli-toolchain/manifest.json` |

Store JSON as `android:value` strings, escaped for XML. Each metadata string is
at most 16 KiB UTF-8; aggregate toolchain metadata at most 32 KiB. Empty actions
or commands use `[]` / `{}`, not missing or malformed values.

The installed asset manifest is bounded to 32 MiB UTF-8. Mandatory fields:

| Field | Type / rules |
|---|---|
| `schema` | integer `1` |
| `platform` | string `android` |
| `packageName` | exact catalog extension ID, matches installed package |
| `languages` | same list as canonical capability document |
| `toolchainVersion` | exact metadata `version` |
| `capabilities` | complete canonical capability document from section 3 |
| `actions` | unique Android action-name array, same order as profile descriptors |
| `commands` | exact Android public-name -> native-basename mapping |
| `driver` | object `{file:"libqfli_toolchain.so",kind:"pie"}` |
| `nativeFiles` | array of NativeFile records, 1..4096 |
| `assets` | object defined below, including `version`, `archives`, `files`, `links` |
| `limits` | object with every field in section 4.2 |

A universal revision-1 APK must contain both ABI driver records and both ABI
native inventories. A manifest that describes only one ABI is invalid even if
that APK happens to contain a second ABI directory. `commands` must resolve to
actual two-ABI `pie` files, or the command is not advertised.

All metadata/profile/manifest representations must agree. Installed identity,
current certificates, installed version and native directory take priority over
self-declared metadata; disagreement fails with `manifest_invalid`.

Public command grammar: `[a-z][a-z0-9+._-]{0,47}`. Native basename grammar:
`lib[A-Za-z0-9][A-Za-z0-9+._-]{0,119}\.so`. Neither permits a slash, backslash,
NUL, empty component or path. Require each command target to be a `pie`
NativeFile for the selected ABI; `shared`/`data` are never command targets.

NativeFile: mandatory `file` (basename), `abi` (`arm64-v8a` or `x86_64`), `kind`
(`pie`, `shared`, or `data`), `size` (integer 1..2147483648), `sha256` (64 lowercase
hex). Reject duplicate `(abi,file)`. Hash the final APK member bytes, after any
strip step. `data` covers native-directory code-bearing VM images that are
loaded by a runtime but are not PIE commands; do not place such ELF images in
the private data ZIP. Do not count an ELF's filename or `ET_DYN` alone as kind
proof. The mandatory driver has `kind=pie` in every delivered ABI.

### 4.1 Assets and layout

`assets` has mandatory `version`, `archives` (0..32), `files` (0..100000),
`links` (0..4096). Empty inventories remain present.

- Archive: `{id,assetPath,abi,size,sha256}`. `id` follows the decoded opaque ASCII
  token rule in section 3. `assetPath` is a canonical relative APK asset path
  under `qfli-toolchain/`; `abi` is one of the two Android ABIs or `common`;
  size/hash describe ZIP bytes.
- File: `{path,size,sha256,abi,source}`. `path` is the canonical destination
  path under the leased assets root, size is a nonnegative integer; `source`
  is either `{assetPath}` for a direct APK asset or `{archive,entry}` for a
  regular file in a declared ZIP. `archive` references a declared `Archive.id`
  by exact decoded identity, not path interpretation. `abi` selects an ABI or
  `common`.
- Link: `{path,nativeFile,abi}`. These are **host-created layout links**, never
  ZIP links. `path` is inside the leased layout; `nativeFile` references an
  inventoried selected-ABI native file. No link targets another app-private
  path, arbitrary absolute path or another link. This retains JDK/Dart SDK
  layouts while preventing untrusted extraction of links.
- Paths are 1..240 UTF-8 bytes with `/` separators, no leading slash/drive,
  NUL, controls, backslash, empty/`.`/`..` component, duplicate destination or
  file/directory prefix conflict. Reject symlink and nonregular sources.
  Destination collision checks apply independently to each materialized layout:
  `common` plus `arm64-v8a`, and `common` plus `x86_64`. Mutually exclusive ABI
  rows may use the same destination (for example `dart-sdk/lib/...`); a common
  row must never collide with either ABI row. Check file/link destinations
  together and reject duplicate `(abi,path)` entries and prefix conflicts.
  Validate both inventories before selecting a device ABI; install only its
  selected layout. Archive IDs and APK source paths retain unambiguous identity.
- Reject an extracted ELF header even when the extension calls the entry data.
  Native code belongs to the installed native directory. Bytecode, Kernel,
  MIR/sysroot metadata, headers, link-time stubs and licenses remain data.

### 4.2 Hard limits

Package limits may be smaller, never larger than these host ceilings. Integers
are checked before arithmetic, allocation and extraction. Effective limits are
`min(package,host)`; a smaller declaration is not silently increased.

| Mandatory limit | Host ceiling / valid range |
|---|---|
| `assetBytes` | 0..2147483648 (2 GiB decoded selected-ABI/common data) |
| `assetFiles` | 0..100000 |
| `stdinBytes` | 0..1048576; finite, raw bytes on Android |
| `argvCount` | 0..64 |
| `argvBytes` | 0..16384, with each string at most 4096 UTF-8 bytes and no NUL |
| `timeoutMs` | 1000..120000 |
| `eventLineBytes` | 1024..65536 including trailing LF |
| `retainedOutputBytes` | 1024..131072 across both program streams and diagnostics |
| `artifactBytes` | 0..33554432 across delivered files |
| `artifactFiles` | 0..64 |

These Android driver limits do not enlarge OHOS transport limits. OHOS still
has 256 KiB/64 input files, 4 KiB stdin and 1..120 seconds. JSON product limits
are surface-specific: retain the 2 Mi UTF-16 text admission, 2 MiB file-byte
admission and 4 Mi UTF-16 formatted-output limit only at the Workbench/product
surfaces that already enforce each one. They are neither universal product
limits nor cross-app caps. Reject inputs above the applicable declared limit;
never truncate a document before validate/format or return partial format output.

At accepted Core `97cad7ed134f6f9f3f1dae00a1a4a51586b4a524`, inherited editor
Format (`CodeFormatter._formatJson`) uses `JsonEncoder.withIndent` and appends
LF, without explicit 2 Mi UTF-16 input or 4 Mi UTF-16 output caps. The common
JSON card's `JsonDocumentService.analyze` also uses `JsonEncoder.withIndent`
without those explicit caps. The JSON profile leaves `codeFormatter` unset;
the product Tools grid supplies no `commonToolOverrides`. Do not impose
Workbench caps or claim Workbench parity for these inherited surfaces.

Before replacing either inherited surface, require an explicit owner design
that inventories its existing accepted inputs, complete output and semantics,
and resolves admission and execution for that surface. Retain existing behavior
until that decision and its reviewed implementation/hosted evidence are
recorded. Amendment 6 authorizes no cap reduction, fallback, automatic source
mutation or common-card/entry-point removal. The current standalone adapter's
2 MiB UTF-8 admission is not equivalent to 2 Mi UTF-16 text admission. Resolve
that narrower worker admission through separately reviewed implementation
before claiming parity; this amendment chooses no new worker envelope.

## 5. Trust, version leases and asset installation

### 5.1 Certificates

Use `GET_SIGNING_CERTIFICATES` and the exact **current** signing-certificate set
(`SigningInfo.apkContentsSigners`). Compare sorted SHA-256 digest sets with
Next's current set. The sets must be equal, including cardinality. Reject
missing/empty signing information and duplicates. Do not accept an old signer
because it appears in `signingCertificateHistory` or because
`hasSigningCertificate()` finds a historical lineage member. Certificate
rotation requires rebuilding/signing both app and extension with matching
current signer sets.

Release only accepts its own release signer set. Debug also accepts only its
own current debug signer set. There is no insecure bypass toggle. Hosted tests
use a common ephemeral debug signing key to sign Next and tested extensions;
keys remain on the runner. Do not assume unrelated CI jobs' default debug keys
match. API levels below 28, if retained by Next, require exact equality of the
legacy current signature set; inability to establish identity fails closed.

### 5.2 Installed snapshot and launch lease

A discovery snapshot records package ID, `longVersionCode`, `lastUpdateTime`,
current signer digest set, `sourceDir`/split APK paths, selected ABI, canonical
native directory, and the SHA-256 of raw installed manifest bytes. Cache key:
`packageName + longVersionCode + ABI + manifestSha256`.

Every action and ordinary command launch rechecks PackageManager version,
certificate set, installed native directory and manifest identity before
acquiring a run lease. Package change/removal notifications invalidate discovery
and command aliases immediately; they are not the sole check.

A lease fixes all executable paths, native dependencies, assets and layout to
one snapshot. Recheck after preparation and immediately before launch. Changed
package => `package_changed`, no tool start; invalidate and rediscover for the
next explicit request. Never retry a state-changing action automatically.
Running leases do not retarget to a new native directory or new resources.
If update removes an old path needed by a running lease, fail/terminate that
run instead of resolving its dependencies from the new version. New requests
must rediscover. No assets or executable from one lease can satisfy another
snapshot. The lease is released after tree/stream cleanup, not after a cancelled
Future or an early UI callback.

### 5.3 Installation transaction

1. Validate trusted snapshot, manifest/schema, selected ABI and inventory.
2. Preflight free space: selected decoded bytes + downloaded-in-APK archive
   scratch if copied + `max(64 MiB,10% decoded bytes)` headroom. Existing leases'
   bytes are not reclaimable. Insufficient space returns `insufficient_space`.
3. Deduplicate preparation by cache key. A shared preparation job owns its own
   random staging directory; session cancellation releases a waiter, not the
   shared job or another session's staging. A last-waiter cancellation may stop
   that job and removes only its recorded owned staging.
4. Read resources from the fixed signed APK(s), without executing/loading its
   Java code. Hash archive bytes and each decoded file. Validate ZIP central
   records and local-entry agreement, encryption/type flags, duplicate names,
   links, expanded counts and actual byte counts. Reject extras/missing files.
   Read/write with no-follow semantics in a newly created mode-0700 staging.
5. Check limits during streaming; do not trust ZIP claimed sizes. Ensure every
   parent remains owned and inside staging. Do not chmod extracted files for
   execution. Create only the validated layout links from section 4.1 after
   regular data verification.
6. Write the complete verified marker (snapshot, ABI, manifest hash and file
   digest inventory), sync and atomically rename staging to the content-keyed
   final directory on the same filesystem. A `.ready` marker alone is not proof.
7. If cancellation/version invalidation wins before promotion, do not promote.
   Do not remove another lease or another job's staging. Keep old content until
   its last lease releases; only then schedule owned cache retirement.

Application cache reclamation is separate from the workspace policy: this
algorithm governs on-device app-owned data. Repository worktrees/files are
never deleted by this worker; root recycles merged worktrees.

## 6. Android action-driver request and events

### 6.1 Launch and finite input

The supervised target argv is exactly:

```text
<extension nativeLibraryDir>/libqfli_toolchain.so --qfli-request <Next-private request.json>
```

The main request is one UTF-8 JSON object, at most 64 KiB, mode 0600 inside its
random session directory. The driver opens it once without following links and
requires the expected caller UID/ownership; no fileURI grants or extension UID
are involved. The host owns the directory, request, session output and stdin.
Cwd is canonical project root. JSON fields, except optional `options`, are
mandatory:

| Field | Type / validation |
|---|---|
| `protocol` | `qfli-toolchain/1` |
| `sessionId` | exactly 32 lowercase hex characters matching `^[0-9a-f]{32}$`, encoded from exactly 16 CSPRNG bytes; fresh per run |
| `action` | one of section 3.1, advertised by selected Android profile |
| `language` | member of selected ActionDescriptor languages |
| `projectRoot` | absolute canonical readable local directory, no NUL, at most 4096 UTF-8 bytes |
| `entry` | canonical relative regular project file, max 240 UTF-8 bytes; reject absolute/drive-prefixed paths, colon, backslash, U+0000..U+001F/U+007F, empty/`.`/`..` segments and links |
| `outputDir` | canonical Next-owned mode-0700 session directory, not user-specified |
| `assetsRoot` | exact verified leased layout root |
| `timeoutMs` | integer within effective 1000..120000 budget |
| `stdinPresent` | required JSON boolean; never infer from stdin length |
| `argv` | finite string array within section 4.2; program args only, not arbitrary driver switches |
| `lease` | `{packageName,longVersionCode,abi,manifestSha256}` exactly matches pinned snapshot |
| `options` | absent or validated action-specific object; no arbitrary env/executable paths |

`stdinPresent=true` forwards finite raw bytes exactly, including zero bytes;
`false` requires zero request bytes. The host closes the pipe in both cases. No
terminal control message shares program stdin. The adapter follows the selected
action's declared `stdinPolicy`; no default is inferred when one is absent. An
empty supplied pipe means immediate EOF. Revision 1 has no interactive REPL/TTY
contract.
Project paths from SAF/content URIs must first be materialized into a local
project-owned directory under the existing external-folder policy; they are
not cast to filesystem paths. Action input sources and output files must be
regular, no-follow and confined to their stated roots.

#### 6.1.1 Private project snapshot lease

Before driver launch, Next materializes the complete required project input in
a fresh private per-run directory. `projectRoot` and cwd name that staged root,
not the mutable editor workspace or an original document-provider path. Capture
the current unsaved editor contents and every required relative local dependency,
asset and package-configuration entry, preserving their relative layout. Resolve
local package references into the inventoried snapshot or reject preparation;
never let a package config, import or asset path silently read an original
workspace, another session or an uninventoried external directory. References to
the separately verified and leased SDK/assets remain governed by their existing
inventory. No package resolution or network download occurs.

The Android project snapshot has host-only ceilings of 33554432 decoded bytes
(32 MiB) across at most 4096 regular input files. Each relative file path has at
most 64 components including its filename and at most 240 UTF-8 bytes, with the
same canonical path restrictions as `entry`. Materialize only the directories
needed for those files. Check sums and counts before allocation/copy; a smaller
host budget is allowed. Reject oversized, incomplete or changed captures instead
of truncating or running partial input. These limits add no request or capability
keys and do not count the separately inventoried SDK/assets. The OHOS request
ceilings remain 256 KiB decoded input and 64 files under section 12.

Next owns the snapshot lease. After validation and before spawn it seals the
input tree against application-managed edits: editor saves, file watchers, cache
refreshes, later runs and cleanup cannot write, replace or retarget its members.
Keep generated outputs, HOME and TMPDIR in separate writable session locations.
Any supported action that edits source writes a distinct result for explicit
import after completion. Keep the snapshot and verified SDK/assets leases alive
until the supervisor confirms all owned execution and output-stream cleanup.
Cancellation alone, view detach and an early terminal frame do not release them.

A runtime such as Dart may reopen the staged entry by path to preserve relative
import semantics. It must retain the validated path and snapshot lease, and use
no-follow confined validation for all adapter-managed input/output operations.
Descriptor-bound compile output is allowed where supported; hash and report the
same reserved regular file descriptor before promotion. Directory traversal must
work with search-only ancestors such as Android `/data` and `/data/user`; do not
require read/list permission on those ancestors. Linux adapters can use
`O_PATH|O_DIRECTORY|O_NOFOLLOW|O_CLOEXEC` for directory traversal while retaining
the final file's ownership, mode, confinement and read/write checks.

This lease prevents races among cooperating Next components. Processes running
under the same Android UID are not isolated from malicious same-UID writes by
mode bits or this contract. Do not claim a hostile-code sandbox or kernel-enforced
immutability. Snapshot preparation and runtime gates must test cooperating
editor/update/cleanup races; a detected integrity change fails the session.

The overall session deadline starts before asset preparation, not after spawn.
Prepare, waiting, compile, run and cleanup all retain the same session/generation
identity. A cancellation/busy check must occur after each await and before any
native launch or output promotion. Per-project mutating actions and each owner
runtime instance have one active session; concurrent requests fail `busy`, not
replace or accidentally cancel the previous session.

### 6.2 Environment and adapters

Next constructs an allowlisted child environment, not an arbitrary metadata
map or inherited compiler/package-manager settings. Required base values:
`HOME=<session home>`, `TMPDIR=<session tmp>`, `PATH=<leased alias bin>`,
`LD_LIBRARY_PATH=<pinned extension native dir>`, and UTF-8 locale. Preserve only
Android platform bootstrap variables actually required by the native runtime;
no inherited `LD_PRELOAD`, arbitrary linker search roots or shell profile.
The owner adapter adds only documented language variables from pinned assets.

Python's ordinary CLI adapter receives `QFLI_PYFLOW_ASSETS_ROOT` equal to the
verified leased `assetsRoot`. Its inventoried `stdlib` subdirectory is appended
to `sys.path` after the project entries. The action driver uses request
`assetsRoot` directly. Both routes use the same inventoried lease; neither
inherits an external assets-root override or invents another request field.

Dart requires `DART_SDK` and `QFLI_DART_SDK` equal the leased versioned SDK
layout root; `TMPDIR` is per-session writable tmp, and `LD_LIBRARY_PATH` uses
only inventoried installed native dependencies. Reuse its ARM64/x64 ELF/dataZIP/
layout and 16 KiB packaging identity. Do not inherit unrelated SDK overrides.
A real Dart CLI adapter translates `dart run file.dart` / `.dill` into raw VM
`--disable-dart-dev [--packages=...] <entry>`, and `dart compile kernel` into
`--snapshot-kind=kernel --snapshot=<output>`. Raw `dartvm` does not accept those
subcommands. No package install/resolve/download is performed by this contract.

Every library-only owner implements a native driver executable that calls its
library C ABI in that child, owns output/input conversion and cancellation, and
returns its real result. It cannot use a JNI registrar/Flutter engine inside
Next. Existing Rust/Python/Go/SQL library adapters are source reuse inputs,
not already implemented PIE drivers.

### 6.3 JSONL event grammar

Driver stdout is **protocol-only**, UTF-8 JSON Lines with LF terminators. It
never contains raw compiler/program output. Raw process stderr is reserved for
driver diagnostics and is independently drained/bounded by Next. Driver captures
true program stdout/stderr and puts them in the `text` field of events.

Every line requires protocol, canonical sessionId, seq and event fields. The
first event is `accepted` with the complete matching lease. Example values:

```json
{"protocol":"qfli-toolchain/1","sessionId":"0123456789abcdef0123456789abcdef","seq":1,"event":"accepted","lease":{"packageName":"com.azurekiln.qfli.go.toolchain","longVersionCode":"1","abi":"arm64-v8a","manifestSha256":"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"}}
```

The driver validates the Next-owned mode-0600 request, its closed envelope and
closed lease object before correlation. Next compares the lease with the installed
package snapshot before launch. The driver needs no extra lease environment/file,
no self-embedded manifest hash, and no separate source for that snapshot. It
echoes the exact validated lease in `accepted`. Validate packageName syntax,
canonical positive decimal-string longVersionCode, an ABI equal to the running
driver's compiled ABI and
64 lowercase hex manifestSha256. The exact longVersionCode grammar is
`^[1-9][0-9]{0,18}$` with numerical value at most `9223372036854775807`, identical
to the adopted release-record definition. Keep it a string. Zero, leading zero,
sign, whitespace, decimal point, exponent and overflow are invalid lease values.
This is the toolchain protocol's restriction; it makes no claim about all Android
packages' possible version values.

The amendment-5 request and echoed lease `packageName` grammar is
exactly `[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+` over the complete
decoded value, with 3..223 UTF-8 bytes inclusive after JSON decoding. Decode JSON
escapes before matching and counting; the ASCII alphabet makes decoded character
and UTF-8 byte counts identical. Require at least two nonempty segments, each
starting with an ASCII letter and continuing with ASCII letters, digits or underscore. No
lowercase-only rule, keyword blacklist, DNS-label limit or separate per-segment
limit applies. The platform special case `android` is outside this grammar.
Preserve the decoded value exactly. Apply no trimming, case folding,
normalization, percent or URI decoding, suffix insertion or truncation. Use no
locale-sensitive class, Unicode `\w`, Java-source validator or prefix match;
fullmatch the complete decoded string, so a final LF/CR fails. 223 is this
protocol's ceiling, matching the pinned Android 14 AAPT2 and framework-parser
bound. It is not a universal rule for every Android release, and it is distinct
from the 200-character release `testApk.applicationId` record limit, whose
schema stays unchanged. This is the named package grammar, not amendment 4's
opaque visible-ASCII rule; slash, backslash, colon, quote, hyphen, plus, dollar,
controls, spaces, DEL and non-ASCII remain invalid here.

Request package syntax is checked before `accepted`. A missing, wrong-type,
malformed or over-223-byte request packageName fails closed-lease validation:
no stdout or JSONL, one fixed raw-stderr diagnostic at most 4096 bytes including
LF, exit 2 and no action side effect. A syntactically valid request name that
differs from what Next selected passes this stage, because the portable envelope
carries no independent expected
installed identity; with the other correlation fields valid, the driver echoes
that exact request lease in `accepted`. Catalog allowlist and host-app exclusion
stay Next prelaunch rejections before any driver start. Installed discovery,
returned-package and snapshot disagreements stay Next identity rejections before
launch or retarget. A first `accepted` lease that differs from the host's
registered expected lease stays a host/Core correlation failure
(`protocol_error`) with cleanup and no success. Later action or owner semantic
failures stay correlated structured errors after `accepted`. Identity,
correlation and semantic failures do not become lexical errors. No error code
is added.

An otherwise supported ABI that differs from the compiled driver ABI is an
invalid lease and uses the preaccept rejection below. This comparison adds no
external lease source or wire key.

The parser accepts JSON syntax independently of capability-document
canonicalization. Reject duplicate decoded object keys at any depth, unknown
top-level envelope keys and unknown lease keys before correlation. Missing or
wrong-type protocol/sessionId/lease fields also reject before correlation.
The allowed top-level key set is exactly the field table in §6.1. Once that
structural envelope and closed lease validate, a missing/wrong-type semantic
field such as action, entry, timeoutMs, stdinPresent or argv is correlated below.
Unknown action-specific options are semantic errors, not unknown envelope keys.

Valid JSON fractional or exponent number tokens in semantic fields must survive
syntax parsing without rounding, truncation or string coercion. An integer-only
field requires an integer lexical token and its declared range: `1000.5`,
`1000.0` and `1e3` are semantic `bad_request`, after `accepted`. Unknown nested
options/types follow their closed action schema. Invalid JSON syntax (including
NaN/Infinity or malformed numbers), invalid Unicode and duplicate keys remain
pre-accept failures. The capability document's independent no-floats rule is
unchanged; do not apply that document parser as a request-envelope grammar.
Valid JSON escaped U+0000 in a semantic string such as entry or argv survives
syntax parsing. Path/argument validation rejects it as correlated `bad_request`
after `accepted`. Invalid protocol/session/lease strings remain preaccept
failures. The independent capability-document NUL ban remains unchanged.

An unreadable or unsafe request file, unparseable envelope, wrong protocol,
noncanonical sessionId or malformed/missing lease cannot establish trusted
protocol/session/lease correlation. Emit no stdout or JSONL, write one fixed UTF-8
diagnostic to raw stderr (at most 4096 bytes including LF), exit 2, and cause no
action side effect. The diagnostic contains no caller-controlled values. Next maps
this rejection through the launcher/session-generation handle registered before
dispatch.

Once the owned request envelope and closed lease are trusted, emit `accepted`
before operation side effects. Semantic validation of action, language, paths,
options and other request fields follows correlation. Any failure, including
`bad_request`, `unsupported_action` or `unsupported_language`, uses a correlated
structured `error`; do not execute until full validation completes. `accepted`
confirms correlation; it does not authorize work or prove every field valid.
Admitted JSONL runs require exactly one terminal. Uncorrelatable pre-accept
rejection is the explicit no-JSONL exception; invent no event or sessionId.

`seq` starts at 1 and increases by exactly one; no gap, duplicate, reuse or
post-terminal event is accepted. Event kinds:

| `event` | Additional fields / meaning |
|---|---|
| `accepted` | required `lease` matching request; first event only |
| `stdout`, `stderr` | mandatory `text` string; actual program chunk |
| `artifact` | mandatory `artifact` descriptor from section 7 |
| `preview-ready` | mandatory `preview` descriptor from section 10; at most one |
| `done` | mandatory `exitCode` integer 0..255, `outputTruncated` boolean |
| `error` | mandatory `code` known token, `text`, `exitCode` nonzero 1..255, `outputTruncated` boolean |

No other event kind is allowed in revision 1. Unknown JSON fields are rejected.
UTF-8 frame decoding is strict; program invalid UTF-8 bytes use incremental
replacement decoding, and stream chunks preserve pending multibyte characters.
Do not use `readLine` to accumulate an unbounded program line. Split text into
chunks of at most 4096 UTF-8 bytes before JSON escaping and ensure the entire
serialized JSONL line, including LF, stays within 64 KiB/effective frame limit.
A program newline appears in `text`, never as an unescaped frame delimiter.
Serialize seq allocation and writes through one event writer for both streams;
there is per-stream byte order, not an invented global OS output order.

Keep at most 128 KiB/effective decoded text across stdout/stderr/diagnostics.
On excess, retain a Unicode-boundary prefix, set `outputTruncated=true` and
continue draining while dropping further text. Do not drop artifact/final
frames or replay full logs in a terminal result. Bound transport to 1 MiB
serialized driver JSONL and 8192 events; excess, malformed data or a frame above
the limit cancels the tree and reports `protocol_error`/`output_limit`.

Normal completion: driver drains all child outputs, writes artifact descriptors,
then one `done` or `error`, flushes and exits with the same exitCode. User program
nonzero may use `done` with that code. Driver failure uses `error`.
EOF without terminal, exit/terminal mismatch, unexpected signal, lease mismatch
or trailing frames is a failure. Do not synthesize successful completion.
Host-enforced stop/timeout can lack driver terminal after SIGKILL; only the
supervisor's confirmed tree exit permits a local terminal with code 130/124.
Known codes: `bad_request`, `unsupported_action`, `unsupported_language`,
`manifest_invalid`, `signature_mismatch`, `package_changed`, `abi_unsupported`,
`toolchain_unavailable`, `busy`, `payload_too_large`, `payload_integrity`,
`insufficient_space`, `compile_failed`, `run_failed`, `output_limit`,
`protocol_error`, `timeout`, `cancelled`, `internal`.

## 7. Typed output artifacts and SQL operation semantics

A delivered artifact descriptor has required `id` (decoded opaque ASCII token
as defined in section 3), `path` (canonical relative regular file under outputDir),
`type` (type token), `size`
(nonnegative integer), `sha256` (lowercase SHA-256), `abi` (Android ABI or
`none`), and `runMode` (`none`, `vm`, `source-interpreter`,
`native-shared-object`). Host reopens without following links and verifies
bytes/hash before import. Do not trust a descriptor as a filesystem grant.
Limits: 64 files, 32 MiB decoded aggregate. Compile must produce at least one
program type; `diagnostics`, `query-result` or `formatted-document` cannot
satisfy compile. An emitted artifact after failed compile is not runnable.

Types include `java-class`, `dart-kernel`, `micropython-bytecode`,
`native-shared-object`, `wasm-wasi`, `formatted-document`, `query-result` and
`diagnostics`. The descriptor's type/ABI/runMode must match the platform action
profile and actual bytes. No arbitrary generated native-executable exec mode
exists. An old artifact is never run after a fresh compile failure.

SQL `query` has required options `{engine,mode}`:

- `engine` is one of the currently advertised local engine IDs, initially
  `sqlite` or `mysql` only when the owner driver actually delivers that engine.
- `mode` is `statement` or `script`, declared in the descriptor's queryModes.
- Entry names the `.sql` file containing the statement/script. Optional
  `parameters` is 0..256 null/string values, each <=4096 UTF-8 bytes, aggregate
  bounded by the request size; permitted only in statement mode.
- Database context is project-scoped, not a caller-chosen arbitrary absolute
  DB path. SQLite uses the project's `.qfli/data.sqlite`; MySQL uses a validated
  project schema mapping. First use may create that project database only.
- `statement` rejects a second SQL statement. `script` calls the engine's real
  multi-statement API, not the grid-query API. No claim of automatic rollback
  or stop-transaction rollback beyond the engine's actual semantics.
- Results preserve NULL, column identity, affected rows, error status and
  explicit truncation. Bounded textual rows may be stdout; complete structured
  results use a bounded `query-result` artifact. Never silently present an
  incomplete result as complete.
- `libqfli_sqlite.so` is FFI. `mysqld`/launcher are internal lifecycle components,
  not public `mysql`/`sqlite3` commands. The action driver owns any internal
  server, socket, locks and cleanup within the supervised session. No remote
  connection or silent cloud engine fallback.
- SQL's app-local API presently lacks a confirmed cancellation interface;
  standalone-library behavior does not satisfy extension cancellation. A real
  independent PIE driver and owned internal process tree are required.

`format` writes the transformed document under outputDir. It does not stream
multi-MiB content into text frames or overwrite the source. User-approved apply
occurs separately after verified artifact import. JSON validate/format through
a native wrapper must pass a surface-specific parity corpus against the
existing implementation: duplicates, Unicode/surrogates, numeric range/lexemes,
pointers, exact errors, UTF-16 source positions, depth/node limits, formatting,
complete output, cancellation and stale-result rejection. Compare outcomes
over each declared common admission domain and also test every retained
surface boundary and explicit refusal. A common-domain pass alone does not
prove retained product support. Multibyte text admitted by an existing surface
but refused by the current 2 MiB UTF-8 adapter remains a parity gap.

Do not describe inherited Core editor Format or common JSON-card behavior as
Workbench behavior. Their separate explicit owner design, admission decision
and reviewed hosted implementation receipt are required before replacement or
parity claims; §4.2 preserves their current behavior in the meantime. No new
cap, fallback, partial output or function removal is authorized. Until the real
driver and applicable parity/runtime gates pass, the Android extension
action/command is not advertised. Product applicability alone does not satisfy
those cross-app gates.

## 8. Android command registry and actual PATH aliases

Core's sandbox shell retains built-ins as first priority. Parse only its
explicit simple-command grammar into argv, never `sh -c` or string concatenation.
Pipes, substitutions, globs, chaining and redirects remain rejected unless a
separate Core implementation supports them. Unknown names receive a concrete
unsupported-command result, not online fallback.

Register only trusted current installed snapshots and `pie` command entries.
Duplicate public names from different packages produce a conflict and neither
external entry resolves. No last-installed/first-found precedence. Registry
maps a public name to absolute installed executable plus lease/env adapter.
The ordinary command follows its owner's finite documented CLI grammar, not
the action request/JSONL interface. Do not call Miri `rustc` or a SQL engine
`mysql`. Empty commands mapping is valid while app actions are implemented.

Each advertised native CLI adapter must be real PIE and have cloud parser-parity
cases for its app delegate semantics. For Dart, `dart` maps to a true adapter,
not `libqfli_dartvm.so`. Native basename need not equal the public command name.
For aliases that share one executable, that executable must handle invoked
argv0 correctly and owner CI must prove both delegated and execvp paths.

PATH integration is an additional gate, not a synonym for explicit delegation:

1. Next creates a private content/lease-keyed `bin` directory containing only
   symbolic links named with command grammar and targeting the validated
   installed `pie` files. Never copy code or generate shell scripts there.
2. PATH for owned subprocesses prepends that bin. Do not assume nativeLibraryDir
   itself exposes `python`, `javac` or `dart` names from `lib*.so` filenames.
3. Prove an actual Next-spawned child can invoke `execvp("publicName",argv)` on
   API 29+ and reach the expected installed executable/runtime while preserving
   args/env/output. Also test update invalidation and missing alias.
4. Only a passing package/platform advertises `nestedPath=true`. If this gate
   fails, nested PATH capability is unavailable and explicit registry delegation
   remains. Do not solve failure with copied writable executables or scripts.

## 9. Android native supervisor and honest stop

Next packages its own fixed `libqfli_supervisor.so` PIE in its native directory.
Its Kotlin bridge owns a ProcessBuilder handle and launches that supervisor,
never an arbitrary metadata path. The supervisor launches the fixed leased
extension driver/command with argv and cwd. Extension runtime libraries are
loaded only inside the wrapper child.

Supervisor implementation contract:

- Register session/generation before any async prepare/start. On startup use
  a child `setsid()`/process group and parent-death handling; hold a private
  control channel/parent liveness pipe separate from program stdin and stdout.
- Return actual child PID/PGID only through an authenticated private control
  channel, never parse it from program output. Keep the parent supervisor alive
  to reap the group and acknowledge cleanup; do not rely on an untrusted PIDfile
  alone or signal a stale/reused PID.
- Children inherit the session group; adapters must not daemonize, call setsid
  to escape, or leave a server outside supervision. Reuse C++ executor loading
  logic but do not let its old setpgid setup detach from the outer supervisor.
- Cancel closes input, latches generation, sends SIGTERM to the owned group,
  waits up to 2 seconds, then SIGKILLs remaining members. Reap children, drain
  stdout/stderr, close fds and emit confirmed cleanup. Allow at most another
  3 seconds for final acknowledgement; no acknowledgement means stop-unconfirmed,
  not a success/clean-stop claim. UI/editor disposal uses the same idempotent path.
- Cancellation during prepare prevents later spawn. A late ProcessBuilder
  completion for an invalid generation must be registered then immediately
  terminated/drained; it cannot attach to a newer UI session.
- Native library wrappers may first request cooperative runtime cancellation,
  but the independent process/group kill remains the final stop mechanism.
  Never kill a Dart isolate/Future and claim native execution stopped.
- On natural driver completion, reap/drain descendants before completing the
  run. Driver done is provisional until supervisor cleanup. Preview terminal
  teardown also closes Next's listeners/watchers and releases leases.

Android stop returns `{exitCode,confirmedStop,reason}` only after cleanup:
user cancellation 130, timeout 124; an unconfirmed stop is a failure with
`confirmedStop=false`. Run results and cancellation confirmations are separate
from driver/library session return values.

Android 10's writable-home execution restriction remains in force. C++ can use
its language-specific read-only PIC shared output + packaged executor `dlopen`
strategy after foreign-directory/device proof; no direct private ELF exec.
Dart Kernel, Java bytecode, Miri source and interpreted Go/Python remain inputs
to packaged VMs/interpreters. `chmod`, target-SDK downgrade and hidden system
linker workarounds are forbidden.

## 10. Preview session ownership

### Android

Next/Core owns the Dart WebDevServer bridge, source-root policy, browser route,
logs, URL token, listener/watchers and teardown. Web extension supplies a real
PIE driver and inventoried Nginx runtime. Advertise `preview`, not general JS.
No Flutter/Dart app package is loaded from the extension.

Next/Core preview options are a closed object (`schema:1`, no extra keys):

```json
{
  "schema": 1,
  "bridgeHost": "127.0.0.1",
  "bridgePort": 38127,
  "bridgeHealthPath": "/__qfli/health",
  "bridgeToken": "<32-byte-bridge-token-hex>",
  "bridgeBasePath": "/<bridge-token>/",
  "frontMode": "nginx",
  "frontConfigPath": "<Next-session>/preview/nginx.conf",
  "frontHost": "127.0.0.1",
  "frontPort": 38128,
  "frontHealthPath": "/__qfli/health",
  "frontToken": "<32-byte-front-token-hex>",
  "startupTimeoutMs": 10000
}
```

`bridgePort` is the actual OS-assigned port held by Next's Dart WebDevServer.
`bridgeToken` protects the bridge route. `frontMode` is `none` or `nginx`; for
`none`, `frontConfigPath`, `frontHost`, `frontPort`, `frontHealthPath` and
`frontToken` are null and preview uses the bridge directly. For `nginx`, Next
creates a mode-0600 `frontConfigPath` within the session output root, owns its
bytes, and retains it until teardown. The config binds only `frontHost=127.0.0.1`
and `frontPort`, and proxies only to the supplied `bridgeHost:bridgePort`; no
project nginx config or alternate upstream is accepted. The driver gets
read-only access to this config and owns starting/stopping the Nginx process
tree, not editing configuration or choosing ports.

Next selects a front-port candidate by asking the OS for an ephemeral port,
records the candidate, then releases the probe socket; this is not considered a
reservation. The driver launches Nginx, verifies the actual bind and probes
`http://127.0.0.1:<frontPort>/__qfli/health` with the exact `frontToken`. On bind
failure the supervisor stops that tree, asks Next for a new candidate, rewrites
the session config, and retries at most three times. Only a successful real
bind plus token-matched health check makes the front ready. After three failures
the action fails and cleans the bridge/config/driver.

`preview-ready.preview` is a closed result object containing
`presentation:"caller"`, `frontMode`, actual `bridgeHost`, `bridgePort`,
`bridgeHealthPath`, `bridgeBasePath`, actual `frontHost`, actual `frontPort`
(equal to `bridgePort` in direct mode), `frontHealthPath`, `healthOk:true`,
`startURL` and `startupTimeoutMs`. It contains no bridge/front secret. Next
accepts `startURL` only when it matches the session-selected loopback host,
actual port, active URL token and base path. The driver never provides an
arbitrary public URL. The Nginx front token is delivered through its protected
config, not through events or logs. The session stays active after preview-ready
until explicit close/timeout/cancel/failure. On terminal cleanup Next closes
its bridge, listeners, watchers, WebSockets and HTTP clients; supervisor stops
the Nginx tree; Next revokes both tokens and releases leases. A stale URL fails.

#### Note Markdown preview

The catalog key and capability root `language` are `note`. The sorted root
`languages` is `["markdown","note"]`. Each supported platform has one `preview`
descriptor with `languages:["markdown"]`, `mode:"document-preview"`,
`inputs:["source"]`, `acceptedExtensions:[".md",".markdown"]`, `stdinPolicy:"none"`
and `commands:[]`. The request `language` is `markdown`. The Android descriptor
has `outputs:["html-document"]`. The OHOS descriptor has `outputs:[]` because
the receiver shows the document on its own screen. Each platform advertises
the descriptor only after its actual renderer passes its platform gate.

Next captures the current editor text once, including unsaved and empty text,
as UTF-8 at the validated project-relative `entry` in a fresh session staging
tree. For a saved file with no open buffer it copies the selected file. A new
untitled document needs a valid logical `.md` or `.markdown` entry before
dispatch. Preserve its relative directory layout. For each relative resource
the document references, resolve against the entry's parent and copy only
user-authorized regular files inside the selected project. In-memory buffers
take precedence for selected open text resources. Reject escapes and symlinks
before reading. An unavailable image gets the renderer's missing-image
placeholder. The OHOS ZIP carries the same staged bytes, paths and digest
inventory within §12 bounds. A transfer over the limit fails before launch.
The renderer's document base is `dirname(stagedRoot/entry)`. The extension
runtime's `assetsRoot` still identifies its separately verified runtime data.

Use the exporter's title rule: a nonblank frontmatter title wins, otherwise use
the final entry basename without its extension. Revision 1 uses `dark=false`.
These are derived rendering inputs. Source references must not grant access
to any original path, absolute `file:` URI, network share or remote origin.
Keep safe fragment links and bounded raster data images. Map admitted raster
resources to the session's token-protected route by canonical staged path.
Show a placeholder for disallowed or missing targets. Generated HTML must
preserve Note's offline sanitizer, heading/anchor behavior and resource policy.
Before display, Next also enforces a script-free document and session-only
resource loading. Source evidence is Note `lib/markdown/md_export.dart:73` and
`lib/markdown/md_resource_policy.dart:223`. Its existing exporter can produce
`file:` image URLs. The adapter must translate admitted references or emit
safe relative references before the document reaches the caller.

Android uses exactly the §10 options above with `frontMode:"none"`. Next owns
the tokenized loopback bridge and starts its health route before launching the
driver. The Note driver emits exactly one §7 `artifact` before `preview-ready`:
`id:"document"`, `type:"html-document"`, `path:"preview/index.html"`, `abi:"none"`,
`runMode:"none"`, actual `size` and `sha256`. Next verifies and imports these
bytes into session-owned storage. It serves the imported document at
`bridgeBasePath + "index.html"`, and admitted resources only under
`bridgeBasePath + "assets/"` with individually encoded canonical path segments.
The renderer emits asset URLs relative to `index.html` as `assets/<segments>`.
The caller opens the document only after artifact verification and a valid
`preview-ready` for that exact path. The ready object uses the preceding closed
result schema: direct-mode `frontHost` and `frontPort` equal `bridgeHost` and
`bridgePort`, `frontHealthPath` equals `bridgeHealthPath`, and `startURL` names
the exact tokenized `index.html`. Keep the token-bearing URL out of diagnostic
logs. The driver remains attached until close, timeout, cancellation or error.
Close tears down the route, document and resource leases. The hosted test
must open unsaved Markdown with a nested relative image, verify the rendered
title and image bytes, reject an out-of-root reference and prove URL expiry.

### OHOS

The language receiver copies the bounded project and owns preview UI/resources.
Declare `presentation="receiver"`, `delivery="final"`. Its `optionsJson` is
closed and contains only:

```json
{
  "schema": 1,
  "presentation": "receiver",
  "sourceMode": "copied-project",
  "bridgeMode": "receiver-owned",
  "upstreamHost": "127.0.0.1",
  "upstreamPort": 0,
  "healthPath": "/__qfli/health",
  "healthToken": "<receiver-session-secret>",
  "startupTimeoutMs": 10000,
  "closePolicy": "final-on-close-timeout-cancel-error"
}
```

For Web, port 0 requests an OS-assigned receiver port. The Web receiver owns the
WebDevServer/Nginx bridge, validates the health path/token, and presents its own
preview UI. It does not return the main app's private path or a listener URL to
Studio. `preview-ready` is internal and never a final Want callback. The
receiver keeps the session alive across focus loss/switch-away and switch-back;
pause or `opened` does not finish the operation. Send exactly one final callback
only after explicit close, timeout, confirmed cancel or receiver failure. If the
OS kills the receiver first, Studio reports `transport_failed` with
`confirmedStop=false` and never invents opened success. Validate caller identity
before replacing a cold/warm pending session or touching ZIP grants/busy/stop
state.

For Note the closed `optionsJson` is instead exactly
`{"schema":1,"presentation":"receiver","sourceMode":"copied-project","closePolicy":"final-on-close-timeout-cancel-error"}`.
The receiver uses the staged entry and admitted resources directly in its
Markdown view. Its session has the same foreground close/timeout/cancel/error
lifetime. There is no URL or HTML artifact in the final Want. The existing
user document-open queue remains distinct from authenticated interop sessions.

## 11. OHOS qfli-interop/1 additive negotiation

Keep `qfli-interop/1`, existing channel names and all existing legacy field types.
Core owns all eleven targets (section 2), their labels/extensions, receiver
allowlists and deterministic generated ArkTS catalog. Java old foreground and
experimental background transports remain distinct. Do not rewrite legacy
Java compatibility tests or reinterpret its analyze handshake as source work.

New optional string fields are `extensionRevision="1"`, `purpose`
(`capabilities`, `execute`, or `cancel`), and `capabilitiesJson` (the complete
canonical section-3 document). Existing `languages` remains `string[]`; never
replace it with descriptor objects. New control fields are `generation` and
`expectedReceiverBundle`; revision 1 also requires native Want boolean
`stdinPresent`. Session-scoped payload uses `argvJson`/`optionsJson`.
A new result may also include `receiverVersion`, `receiverBundle`, `capabilitiesDigest`,
`receiverUid`, `receiverToken`, `resultJson`, `artifactDescriptorsJson` and
`artifactGrantJson` as specified in 11.1/11.3. Legacy `artifacts` remains an
informational string array, not bytes or main-app paths.

Negotiation sequence:

1. Send the existing payload-free `action=analyze` handshake with the same
   legacy fields, no execute-purpose and no new action enum. A new receiver
   responds additively with revision 1 and full capabilitiesJson. Old Java's
   handshake remains valid and is only a probe.
2. Once revision 1 and a valid canonical document are observed for the installed
   receiver version, an explicit probe uses `action=analyze`,
   `purpose=capabilities`, empty payload, revision 1. It performs no source work.
3. New source analysis uses `action=analyze`, `purpose=execute` and actual payload,
   **only** after negotiation. New `validate/format/query/preview` enums are sent
   only to receivers that negotiated revision 1 and advertise them.
4. Omitted/invalid capability document means unknown, not compile/run inferred.
   Legacy Java compatibility is probe-only in the new capability routing; do
   not advertise execution analysis from its handshake. Existing separate Java
   legacy execution code/tests remain intact but cannot populate the new menu
   from package-name heuristics.
5. Cache by target bundle, installed version, canonical capability digest and
   protocol revision. Version changes clear negotiation and require a fresh
   handshake. Probe installed/missing/unknown remain separate states.

In a new receiver, `analyze` without purpose is the legacy payload-free probe.
`purpose=execute` on an unnegotiated/unsupported request is rejected. New receivers reject an unknown object key, missing required field, wrong type,
unknown enum or noncanonical capability document as one whole invalid document.
Legacy Java keeps its historical decoder and receives no revision-1-only fields
in a legacy probe/action.

Shared receiver framework lives in Core `interop/ohos/` as source resources:
receiver codec/lifecycle, catalog and adapter interfaces plus a deterministic
sync script. Each language repository contains its local compiled ArkTS copy
and a provenance SHA file generated from exact Core input bytes. A cloud check
compares bytes/hashes; do not rely on a comment saying copies are equal.
Language adapters own native/runtime mappings; common code owns path/count/
digest checks, seq/final delivery, busy/cancel state and callbacks.

### 11.1 Caller/session identity and busy behavior

The trusted caller source is OpenHarmony's system-populated Want data, not a
caller-supplied claim. The official Want reference says the system overwrites
`ohos.aafwk.param.callerBundleName`, `ohos.aafwk.param.callerToken` and
`ohos.aafwk.param.callerUid` during transfer. Source:
<https://raw.githubusercontent.com/openharmony/docs/master/en/application-dev/reference/apis-ability-kit/js-apis-app-ability-want.md>
(the `parameters` table). The fixed Ability Runtime source proves the same
operation at SHA `7ac9d0eba2f0ae1b933c7f1b6b1075f2e3373582`:
<https://raw.githubusercontent.com/openharmony/ability_ability_runtime/7ac9d0eba2f0ae1b933c7f1b6b1075f2e3373582/services/abilitymgr/src/utils/update_caller_info_util.cpp>
lines 53-69 remove supplied caller fields and write IPC token/UID/PID; lines
74-101 obtain the actual AbilityRecord bundle name. The fallback path at lines
285-308 also writes the system-resolved bundle name. Minimum Want API 9 covers
this mechanism; Next and the existing Java app's minimum API 18 are sufficient.

The receiver accepts `callerBundleName` only when it exactly equals
`com.azurekiln.qflistudio`. It accepts `callerUid` and `callerToken` as either
an ArkTS number or a strict unsigned decimal string, parses both to signed
32-bit integers, rejects overflow/negative/non-decimal/empty values, requires
`callerToken > 0` and requires a valid nonnegative UID. This normalization
matches the fixed source's `int32_t` token/UID writes and the public docs'
string representation. `callerToken` is an OS access-token value. It is not the
root-generated protocol `sessionToken`; the two values must never be copied or
compared as the same token.

Do not use lifecycle `IPCSkeleton.getCallingUid()` as the caller identity: an
ordinary lifecycle callback is not the original IPC call and can report the
receiver's own context. Do not use privileged UID-to-bundle APIs, do not use
`startAbilityAsCaller`, and do not trust `callerBundle`/UID/token values that
are not the system-injected Want fields. The transport remains ordinary
`startAbility` plus the system-populated fields.

Authentication runs symmetrically in `onCreate` and `onNewWant`, before pending-
Want replacement, URI grant copy, busy-state mutation, stop/cancel or callback.
Missing, invalid or untrusted OS caller identity is silently rejected with no
callback. Never callback to a caller-provided destination. The sequence is:

1. Read and normalize the system-injected bundle, UID and access token. Require
   the exact allowlisted Studio bundle and valid OS identity.
2. Validate the fixed Studio callback target/action, protocol, sessionId,
   sessionToken and generation. Establish their binding to the authenticated
   request. If no trusted correlation exists, reject silently with no callback.
3. Only then inspect busy/generation state. A correlated invalid warm request
   returns `bad_request` and leaves the legitimate pending Want, URI grants,
   busy state and stop handle untouched. Cancel must match the active binding.
4. Bind `(Studio bundle, Studio UID, Studio caller token, sessionId, generation)`.
   Queue at most one authenticated pending request per receiver instance until
   readiness. Queue wait consumes the original session deadline. A full queue
   or active runtime returns the correlated busy result without replacing work.
5. Once ready, recheck generation and deadline, then copy/validate the URI and
   dispatch exactly once. Expired or cancelled queued work never starts.

The Studio side pins `expectedReceiverBundle` from the selected target into
that session before `startAbility`. It checks the system-injected receiver
bundle on every callback, not merely against the global whitelist. The first
valid callback binds `(receiverBundle, receiverUid, receiverToken,
receiverVersion)` to the session. Later callbacks and control responses must
match that binding. The current implementation's any-whitelist callback
acceptance is a known implementation delta, not a contract allowance.

`sessionToken` is generated by Studio from a CSPRNG as exactly 32 bytes,
encoded as 64 lowercase hexadecimal characters. It is echoed unchanged by
receiver callbacks and cancel acknowledgements. Revision-1 `sessionId` is a
separate root-generated identifier encoded from exactly 16 CSPRNG bytes as 32
lowercase hex characters matching `^[0-9a-f]{32}$`. Legacy sessionId grammar
remains unchanged. Bind active work to
`(expectedReceiverBundle, receiverBundle, receiverUid, receiverToken,
sessionId, sessionToken, receiverVersion, generation)`. A second run cannot
replace active work; return a correlated `toolchain_unavailable` with
`reason=busy`. No callback from an old generation completes a newer run.

### 11.2 Foreground delivery, deadline and cancellation

Foreground has `delivery=final`: aggregate true output and send exactly one
existing `done` or `error` terminal callback (`seq=1`) on the bridge. It does not
promise accepted/progress/stdout streaming. Keep text at 4 KiB UTF-8, preserve
Unicode boundaries and include explicit truncation status in the negotiated
result. Format/compile/result documents are artifacts, not oversized text.
128 KiB UI retention does not enlarge the single foreground callback.

Before asynchronous dispatch, Studio registers session, generation and client
deadline. The deadline begins before URI copy and includes the bounded requested
timeout plus a 3-second callback grace. Readiness and callback-listener waits
consume this deadline. A bounded per-session callback mailbox retains a final
received before the Dart listener is ready and delivers it exactly once within
the original deadline; it never builds an unbounded backlog. On expiry, report
`timeout`, request cancellation, and retain the package lease until actual
cleanup. No receiver terminal means no process-stop confirmation. Late terminals
may settle cleanup/leases but cannot complete a newer UI session.

Cancel is a control request, not a new operation/action enum. A negotiated
receiver accepts `purpose=cancel` with `extensionRevision`, `sessionId`,
`sessionToken`, `generation` and the bound expected receiver identity. It
signals only the matching session. It may assert `confirmedStop=true` in its
correlated final only after the runtime, input ZIP grant and execution resources
stop. Independent output artifact retention does not delay confirmed stop. If no
receiver terminal arrives, result is
`confirmedStop=false` / `cancelRequested`, not `stopped`. Old foreground has no
streaming or confirmedStop. Keep experimental Java background separate and
advertise it only after its actual receiver/service implementation and target
platform capability exist; no automatic foreground-to-background substitution.

For preview, a switch away from the receiver UI is not a close operation. The
receiver keeps the session and resources alive through a warm/switch-back
lifecycle; it sends no final result on `opened`, `ready`, pause or switch-back.
It sends exactly one final `done`/`error` only after explicit user close,
requested timeout, confirmed cancellation, or receiver failure. If the process
is killed before a final callback, Studio reports an unconfirmed transport
failure and never invents `opened` success.

### 11.3 Revision-1 OHOS wire tables

The following fields are additive to `qfli-interop/1`; existing legacy fields
remain unchanged. New fields are sent only after revision-1 negotiation, except
that the payload-free legacy `action=analyze` probe remains unchanged. Compound
JSON documents in Want parameters use strings containing canonical JSON. Native
scalar Want values, including booleans, retain their native types. Unknown fields
are ignored by legacy Java only when they are not required to parse its legacy
request; new receivers reject an invalid schema/document rather than partially
decoding it.

Revision-1 scalar types are fixed: `generation` is a native Want number and a
finite safe integer from 1 through 9007199254740991; every correlated response
echoes it unchanged. `receiverVersion` is a string containing the installed
receiver's `BundleInfo.versionCode` as canonical nonnegative decimal matching
`^(0|[1-9][0-9]*)$`. `capabilitiesDigest` is a 64-character lowercase
hexadecimal string containing SHA-256 of the UTF-8 bytes of canonical
`capabilitiesJson`. `receiverBundle` is a string. Normalized `receiverUid` and
`receiverToken` are native Want integers.

#### Request purpose profiles and field presence

Every request retains the legacy request fields `protocol`, `sessionId`,
`sessionToken`, `language`, `entry`, `action`, `stdin`, `timeoutMs`,
`callerBundle`, `bridgeAction`, `files` and `filesDigest`. `sessionToken` is
64 lowercase hex characters from 32 root-generated CSPRNG bytes. Revision-1
requests additionally require native Want boolean `stdinPresent`, `generation`
and `expectedReceiverBundle`. Reject missing or nonboolean `stdinPresent`,
including strings `"true"` and `"false"`. Legacy probe omits this field. Legacy
Java decoders and execution paths remain unchanged.
`payloadUri` is the OS Want `uri` carrying the Studio-created ZIP read grant;
it is not a free-form JSON path. Studio appends the separate `zipPath` only to
the local method-channel transport while launching the Want. `zipPath` is not a
Want key, and a Want URI grant is not equivalent to that caller-local path.

| Request purpose | Required/forbidden fields | Behavior |
|---|---|---|
| Legacy probe | existing fields only; `action=analyze`; `entry=""`, `stdin=""`, `files="[]"` and matching `filesDigest`; no source ZIP; omit `purpose`, revision-1 fields and new actions | Old Java or new receiver returns capability result only; never treat it as source analysis |
| `capabilities` | `purpose=capabilities`, `extensionRevision=1`, `action=analyze`; require `expectedReceiverBundle` and native boolean `stdinPresent=false`; `entry=""`, `stdin=""`, `files="[]"` and matching `filesDigest`; no payloadUri/argvJson/optionsJson | Return canonical full dual-platform `capabilitiesJson`, installed receiver version and authenticated identity; no source work |
| `execute` | `purpose=execute`, `extensionRevision=1`; required native boolean `stdinPresent`, `language`, advertised `action`, action-valid entry, timeout; `expectedReceiverBundle`; `argvJson` and `optionsJson` present as canonical JSON strings or canonical empty values; `files`, digest and Want `payloadUri` if input files are required | False requires `stdin=""`; true permits an empty or finite UTF-8 payload within 4 KiB without NUL. Follow the action's declared `stdinPolicy`; no default is inferred when absent. Validate negotiated profile, OS caller and session, then copy/validate ZIP and dispatch |
| `cancel` | `purpose=cancel`, `extensionRevision=1`; all legacy fields remain present, including `language`, `action`, `bridgeAction` and `timeoutMs`; require native boolean `stdinPresent=false`, `generation` and `expectedReceiverBundle`; `entry=""`, `stdin=""`, `files="[]"` and matching `filesDigest`; no payloadUri/argvJson/optionsJson | Authenticate caller/session first; cancel only the exact bound active session; never replace pending work |

All request purposes require the unchanged legacy fields `protocol`, `sessionId`,
`sessionToken`, `language`, `entry`, `action`, `stdin`, `timeoutMs`, `callerBundle`,
`bridgeAction`, `files` and `filesDigest`. For probe/cancel, `entry` and `stdin`
are present empty strings, `files` is the canonical JSON string `[]`, and
`filesDigest` is the lowercase SHA-256 of UTF-8 `[]`, not an empty string.
No-payload purposes omit `payloadUri`, `argvJson` and `optionsJson`. Execute
uses a validated relative entry for actions requiring a file. Cancel timeout is
a bounded acknowledgement grace, not permission to alter the run deadline.
Revision-1 capabilities/cancel use native `stdinPresent=false`; legacy probe
omits it. Execute always supplies the boolean, independently of input length.
Missing or contradictory per-purpose fields reject before lifecycle-state
mutation. These additions do not change legacy Java decoding or execution.

`purpose` schema enum is exactly `{capabilities,execute,cancel}`. Request
`action` values accepted by a negotiated receiver are the common action enum
from section 3; probe uses legacy `analyze` exactly as before. A legacy Java
probe is never reinterpreted as an execution/analyze action.

#### Response/result field presence

All responses require `protocol`, exact `sessionId`, `seq`, `event`, and `text`;
revision-1 responses additionally require exact `sessionToken`, `generation`,
`receiverVersion`, system-derived `receiverBundle`, normalized `receiverUid`,
and normalized access-token `receiverToken`. Capability response requires
`event=done`, `seq=1`, `exitCode=0`, `capabilitiesJson`, and
`capabilitiesDigest`. Execute response uses legacy-compatible `stdout`, `stderr`,
`artifact`, `done`, or `error` event values and exactly one terminal. Each
terminal also carries canonical `resultJson`:

```json
{"status":"completed","exitCode":0,"confirmedStop":true,"reason":"completed","outputTruncated":false}
```

`status` is one of `completed`, `failed`, `timed_out`, `cancelled`, or
`transport_failed`; `exitCode` is integer 0..255 and agrees with the legacy
`exitCode` parameter. `confirmedStop` is boolean and can be true only after the
receiver confirms runtime and input/execution-resource cleanup. Independent
output artifact retention does not delay it. `reason` is one of the
machine-readable terminal reasons `completed`, `program_exit`, `timeout`,
`cancelled`, `close`, `receiver_error`, `stop_unconfirmed`, `transport_lost`, or
`busy`. `outputTruncated` is boolean. Preview uses `preview-ready` as
an internal event only; its final Want callback occurs on close/timeout/cancel/
error and includes the actual terminal result. No opened/ready status is a final.


## 12. OHOS forward ZIP, output grants and finite inputs

`InteropProjectPayload.collect` produces the canonical serialized `files` and
`filesDigest`. The platform transport writes those bytes to one ZIP owned by the
session/generation; concurrent sessions and probes never share or overwrite its
path. For an OHOS Want, it places that ZIP's content URI in the Want's actual
`uri` field with `FLAG_AUTH_READ_URI_PERMISSION` (plus MIME `type`). `zipPath`
may remain an internal MethodChannel implementation detail but is never sent as
a Want parameter and is never accepted by a receiver as a filesystem path.
The receiver reads the granted URI, copies the ZIP into its own random session
cache and validates it before extraction or any write outside its fresh staging
root.

Unchanged request ceilings: 256 KiB decoded regular files, 64 files, 240-character
relative paths under existing InteropPath validation, 4 KiB UTF-8 stdin with no
NUL, timeout 1000..120000 ms. Reject oversize, never truncate. Preserve the
existing files/filesDigest serialization checks alongside ZIP inventory.
Nested argv support, if the owner adapter exposes it in revision 1, is finite:
64 strings, 16 KiB aggregate, no NUL, each <=4096 bytes; no shell string.

Compile/format/query bytes use an independent read-granted URI, never Want
text frames. `artifactGrantJson` contains `{schema:1,uri,size,sha256,files}`;
`files` contains the typed descriptors of section 7 with receiver-relative
paths. Grant only Studio read access. Max 32 MiB decoded output, 64 regular
files, all canonical paths, individual SHA-256 and aggregate checks. Before
import Studio copies/validates to its owned staging. The URI must be one from
the authenticated receiver/session, not an arbitrary file path. Each grant has a
fixed 900000 ms (15 minute) TTL beginning at grant creation, measured on a
monotonic clock. Revision 1 has no renew or release request. Studio copies and
verifies the artifact before expiry; incomplete or expired import is unavailable
and cannot be reported as successful delivery. The receiver owns grant metadata
and backing files. At expiry it revokes the grant and deletes only grant-owned
session data. Persist enough internal metadata to recover the original deadline
across process restart in the same monotonic-clock epoch. Never reset or extend
TTL on restart. If the original deadline cannot be recovered safely, expire the
grant. Sweep expired grants before serving or reissuing after restart, and use
bounded timer/sweep cleanup during normal operation. Cleanup is idempotent.
Artifact retention never holds a runtime/package lease or extends preview,
receiver UI or session lifetime. It does not delay runtime stop confirmation.

Metadata path names alone are informational. Old `artifacts:["name"]` does not
promise byte delivery. A caller that cannot import a bounded granted artifact
reports delivery unavailable; it does not claim successful compile delivery.
Persistent project SQL state is not silently transferred from another app's
private database. Receiver query uses its copied project context; any returned
DB/result requires an explicit typed granted artifact and user-controlled import.

JSON standalone can read larger inputs than this transport. V1 OHOS JSON
therefore refuses input above 256 KiB/64-files before dispatch and receiver
checks again. A formatted document may exceed text-frame/UI limits but must fit
the 32 MiB artifact budget; otherwise fail output limit. Do not expand the old
transport to its 2 MiB input / 4 Mi UTF-16 output simply to fit the JSON engine.

## 13. Build/release and required validation

### 13.1 Unique producer, artifact and APK names

Every language adds `androidToolchain` to `.github/release-artifacts.json` with
exactly four keys: `workflow`, `artifact`, `files`, `applicationId`. Preserve
root `schema:1`, `branch:"main"`, and the existing Android/OHOS entries and
application identities. The extension is a separate installable package.

Revision 1 selects **one universal arm64-v8a + x86_64 APK per extension per
producer run**. The one exact Actions artifact name is
`qfli-toolchain-<OHOS-suffix>-android`. It contains exactly one APK at
`packages/qfli-toolchain-<OHOS-suffix>-<version>-android-arm64-x64.apk`.
`<version>` is the producer's declared release version matching
`[0-9][A-Za-z0-9._-]{0,63}`. `files` contains the single narrow glob below;
resolving zero or multiple APKs is a failure. No generic `*.apk`, product APK,
AAB, source SDK/native-library artifact, log artifact, checksum-only artifact,
PR artifact or cross-run fallback can satisfy it. Artifact names contain no
wildcard and no run/SHA suffix; immutable identity comes from the API artifact
ID, run ID/attempt and head SHA, not from a mutable artifact name.

| Repository | Producer workflow file | Exact `artifact` | Single `files` glob | Extension suffix |
|---|---|---|---|---|
| qflistudio-cpp | `app-installers.yml` | `qfli-toolchain-cpp-android` | `packages/qfli-toolchain-cpp-*-android-arm64-x64.apk` | cpp |
| qflistudio-dart | `application-build.yml` | `qfli-toolchain-dart-android` | `packages/qfli-toolchain-dart-*-android-arm64-x64.apk` | dart |
| qflistudio-go | `app-packages.yml` | `qfli-toolchain-go-android` | `packages/qfli-toolchain-go-*-android-arm64-x64.apk` | go |
| qflistudio-java | `app-package.yml` | `qfli-toolchain-java-android` | `packages/qfli-toolchain-java-*-android-arm64-x64.apk` | java |
| qflistudio-json | `app-installers.yml` | `qfli-toolchain-json-android` | `packages/qfli-toolchain-json-*-android-arm64-x64.apk` | json |
| qflistudio-lua | `apps.yml` | `qfli-toolchain-script-android` | `packages/qfli-toolchain-script-*-android-arm64-x64.apk` | script |
| qflistudio-note | `app-installers.yml` | `qfli-toolchain-note-android` | `packages/qfli-toolchain-note-*-android-arm64-x64.apk` | note |
| qflistudio-python | `app-android.yml` | `qfli-toolchain-pyflow-android` | `packages/qfli-toolchain-pyflow-*-android-arm64-x64.apk` | pyflow |
| qflistudio-rust | `app-installers.yml` | `qfli-toolchain-rust-android` | `packages/qfli-toolchain-rust-*-android-arm64-x64.apk` | rust |
| qflistudio-sql | `app-build.yml` | `qfli-toolchain-sql-android` | `packages/qfli-toolchain-sql-*-android-arm64-x64.apk` | sql |
| qflistudio-web | `app-packages.yml` | `qfli-toolchain-web-android` | `packages/qfli-toolchain-web-*-android-arm64-x64.apk` | web |

`applicationId` is exactly `com.azurekiln.qfli.<suffix>.toolchain` for each
row. No `forge`, `dartwing`, `goshift`, `jvmx`, `rustcore`, `sqlab` or
`webforge` app ID replaces that suffix. The table selects an existing Android
application producer, **not** the native-only workflow. Owners add an extension
job/gate to that producer. A reusable native build may be a dependency but is
not the release entry's workflow. Canonical `qflistudio-cpp` main currently has
no `.github/release-artifacts.json`; the already-saved
`E:/MyNewProjects/Temp/qflistudio-cpp-product-rollout-20261202` rollout source
contains the new manifest entry at `.github/release-artifacts.json:5` and names
`app-installers.yml`. Root must publish that reviewed manifest entry to the
canonical cpp integration source before a central release coordinator can
consume it. The artifact naming and producer mapping in this section apply to
the reviewed rollout entry; they do not claim it is already on canonical main.
Workflow renames require an atomic reviewed manifest/catalog update; do not
search other workflow files when the selected producer has no extension artifact.

Lua example, preserving its separate app artifact `app-android-universal`:

```json
"androidToolchain": {
  "workflow": "apps.yml",
  "artifact": "qfli-toolchain-script-android",
  "files": ["packages/qfli-toolchain-script-*-android-arm64-x64.apk"],
  "applicationId": "com.azurekiln.qfli.script.toolchain"
}
```

Python example, preserving its separate `app-android` artifact:

```json
"androidToolchain": {
  "workflow": "app-android.yml",
  "artifact": "qfli-toolchain-pyflow-android",
  "files": ["packages/qfli-toolchain-pyflow-*-android-arm64-x64.apk"],
  "applicationId": "com.azurekiln.qfli.pyflow.toolchain"
}
```

For release version `1.2.3`, those payloads are respectively
`packages/qfli-toolchain-script-1.2.3-android-arm64-x64.apk` and
`packages/qfli-toolchain-pyflow-1.2.3-android-arm64-x64.apk`. These are new
extension outputs, not a rename of either product APK or shared runtime library.
Per-ABI split APK publication is not selected for revision 1: introducing it
requires an explicit later contract for variant cardinality, names, installation
and central-signing selection; do not publish a split under the universal name.

### 13.2 Same-run provenance and central signing

The producer artifact also contains `toolchain-provenance.json` and
`SHA256SUMS`. They are evidence, not additional `files` matches. Required
provenance fields are `schema:1`, repository full name, workflow file/path,
`sourceSha` (40 lowercase hex), branch, numeric `runId`, numeric `runAttempt`,
release `version`, `applicationId`, `longVersionCode` (decimal string),
`abis:["arm64-v8a","x86_64"]`, APK relative path/size/SHA-256, manifest SHA-256,
capability canonical SHA-256, runtime input revision/digests and signing state
(`unsigned` or `debug`). SHA256SUMS includes the APK and provenance. Upload the
artifact once, after both ABI/package gates and advertised-action tests pass;
multiple jobs cannot append/overwrite that exact artifact name.

The release coordinator must:

1. Resolve one immutable source SHA on the requested integration branch and
   read `.github/release-artifacts.json` **at that SHA**. Select a completed
   successful run of the table's exact workflow whose `head_sha` equals that
   SHA. Reject PR/merge-ref runs as release sources. Do not combine a manifest
   from branch tip with an artifact from a different successful commit.
2. List artifacts only from that run ID. Require exactly one nonexpired exact
   name, record its artifact ID/API digest and verify API repository/workflow/
   run/head-branch/head-SHA. Producer `runId`, `runAttempt`, sourceSha and
   repository in provenance must agree with the selected completed attempt.
   A rerun with a stale artifact from a different attempt fails; do not silently
   reuse it or infer its attempt from artifact display name.
3. Fetch only on the hosted release runner. Apply safe archive/member checks,
   the one-file glob/cardinality rule, SHA256SUMS/provenance checks, actual APK
   applicationId/version/ABI/driver/metadata/capability identity, and all
   package gates. The ordinary app's Android artifact, if used in that release
   batch, must come from the **same workflow run/head SHA** when its entry names
   that workflow. A separate platform workflow may have its own run ID, but
   must match the same source SHA; record each association explicitly.
4. For native inputs produced separately, verify their pinned digest and source
   identity in this producer's provenance; never take a latest native artifact
   or product APK from another run to repair an incomplete extension.
5. Zip-align before signing with Next's current central key. Verify signatures,
   signer-set equality, alignment, final APK identity and payload inventory.
   Regenerate final APK checksums after signing, retain the filename and record
   the input/output hashes plus source producer and signing run IDs. Signing
   changes APK bytes, so an unsigned checksum is never a signed checksum.
6. Publish only the validated extension APK and final checksums with the source
   revision and signing evidence. Do not replace/delete source artifacts or
   claim official signing from producer debug output. All artifacts remain on
   GitHub. Missing adapter/action evidence blocks availability even if the
   package artifact exists.

Lua/Python owner inputs constrain these jobs: Lua's current native graph is FFI
and excludes `lua.c`/`luac.c` CLI targets; its NDK PIE action/CLI adapter is new
work. Python currently compiles JNI `qfli_py` with `native/android/CMakeLists.txt`
and has no Android CLI `main`; build a JNI-free executable wrapper from the same
MicroPython runtime/port/bridge inputs. Do not rename `libqfli_py.so` or the Lua
shared bridge into the required driver. Source evidence:
`qflistudio-lua/.trellis/tasks/12-02-product-rollout/research/cross-app-android-preflight.md:18-30`
and `qflistudio-python/.trellis/tasks/12-02-product-rollout/research/cross-app-toolchain-recon.md:7-16`.

### 13.2.1 Adopted Next gate and promotion handoff

Amendment 1 adopts the record shapes and handoff below. This section supplies
the exact keys for §13.2 and splits its upload into candidate, gate and final
promotion. §13.1's final selector and four manifest fields remain unchanged.
Source implementation may proceed against this receipt. Runtime availability
and publication still require the actual hosted gates and reviewed green pins.

The closed record schema and candidate/gate/promotion flow are imported as a
release research snapshot from `azurekiln2333/qflistudio-release` commit
`21805d9fdb77d5c4eabfe4e928a6cbb41c768399`, source directory
`.trellis/tasks/12-02-central-signing/research/`. The exact filed source files are
[the draft](release-gate/next-gate-contract-draft.md),
[the schema](release-gate/next-gate-records.schema.json),
[the provenance example](release-gate/next-gate-provenance.example.json),
[the gate receipt example](release-gate/next-gate-receipt.example.json),
and [the promotion example](release-gate/next-gate-promotion.example.json).
They were imported from that source commit. Their original Git blob IDs are
listed below as upstream provenance. Amendment 1 changes adoption metadata and
uses synthetic contract pins in examples; current bytes need not match this table.

| Filed file, identical name under the source directory | Source blob at release commit |
|---|---|
| `next-gate-contract-draft.md` | `1163ad90a5761b2102f650e11599e7a71e63144d` |
| `next-gate-records.schema.json` | `24c165dc06bd852c0f925e07e9c3a0641baa0ec4` |
| `next-gate-provenance.example.json` | `3da5313301fdd26df6e8bf991b8588db5580f956` |
| `next-gate-receipt.example.json` | `64c4d9cae107120f090871c9de3aabd784ad0158` |
| `next-gate-promotion.example.json` | `283e1dcf87ca7eeadc659dafc655c775674e8f4b` |

The schema's closed
`provenance`, `gateReceipt`, `promotionReceipt`, and separate-runtime
`runtimeBuildReceipt` definitions are the normative record shapes. All example
pins and values are synthetic and do not establish eligibility or successful
gates. Producers use this amendment's immutable commit as `contractSha`, never
the example placeholder or the original freeze. Implementation receipts later
fix actual source/workflow/action/verifier pins with hosted evidence; those
receipts do not silently change this schema.

The flow has three producer jobs in one workflow run and attempt:
`toolchain_candidate` uploads the candidate; `toolchain_gate` calls the
Next reusable workflow at a full commit equal to the reviewed `nextSha`;
`toolchain_promote` uploads the original candidate members under the frozen
final artifact selector and then writes the separate promotion receipt. The
candidate artifact, gate evidence, and promotion evidence use run-and-attempt
qualified names, with exact roles and naming templates:

Candidate and promoted final archive both contain exactly these original
members: `packages/qfli-toolchain-<OHOS-suffix>-<version>-android-arm64-x64.apk`,
`toolchain-provenance.json`, and `SHA256SUMS`. Every member's bytes match
across candidate and final; the separately uploaded Actions archive digests may
differ. The manifest selector applies only to the final artifact, while its
single `files` glob must match the one APK member. The candidate record is
formed before upload and contains no future candidate artifact ID, gate result,
final ID, or final digest. Gate and promotion records bind those later values
after the relevant upload steps complete.

| Artifact | Name |
|---|---|
| Candidate | `qfli-toolchain-<OHOS-suffix>-android-candidate-<runId>-<runAttempt>` |
| Package report | `qfli-toolchain-<OHOS-suffix>-android-package-<runId>-<runAttempt>` |
| API 29 probe report | `qfli-toolchain-<OHOS-suffix>-android-probe-api29-<runId>-<runAttempt>` |
| x86_64 16 KiB probe report | `qfli-toolchain-<OHOS-suffix>-android-probe-x86_64-16k-<runId>-<runAttempt>` |
| Gate evidence | `qfli-toolchain-<OHOS-suffix>-android-gate-<runId>-<runAttempt>` |
| Final selector | `qfli-toolchain-<OHOS-suffix>-android` (frozen §13.1 name) |
| Promotion evidence | `qfli-toolchain-<OHOS-suffix>-android-promotion-<runId>-<runAttempt>` |

Gate evidence contains `next-gate-receipt.json`, inventoried evidence,
`next-gate-receipt.sigstore.json`, and `SHA256SUMS`. Promotion evidence
contains `toolchain-promotion.json`, `toolchain-promotion.sigstore.json`,
and `SHA256SUMS`. `runId` and `runAttempt` are the active caller
run's positive numeric ID and attempt. The final
artifact is a promoted, gate-qualified **pre-central-signing** package; it is
not itself proof of official signing. Central release signing remains a later
verification and signing step under §13.2.

The caller's `toolchain_gate.needs` is exactly `[toolchain_candidate]`.
Every candidate `with` identity maps directly, without fallback, from
`needs.toolchain_candidate.outputs.*`; those job outputs map directly to the
`upload_candidate` step's actual artifact ID, archive digest, APK subject
hash, writer job ID, and run attempt. Within the reusable workflow,
`package_checks`, `probe_api29`, and `probe_16k` each expose
`report_artifact_id`, `report_artifact_sha256`,
`report_subject_sha256`, `report_job_id`, and `report_run_attempt`,
mapped directly from their upload step. Both probes directly need
`package_checks`; `receipt.needs` includes package and both probes. Receipt
workflow outputs map directly from the `receipt` job and
`upload_gate_evidence` step. `toolchain_promote.needs` includes both
`toolchain_candidate` and `toolchain_gate`. All candidate IDs, hashes,
subject hashes, job IDs, and attempts flow through these direct outputs without
fallbacks. The receipt writer must bind the same active producer run and attempt,
the exact candidate, Next/Core/contract pins, package report, both required
probe reports, test plan, and authenticated writer identity. The promotion job
must directly need both candidate and gate outputs; its final artifact ID and
archive digest come only from its own reviewed `upload_final` step. No
workflow-dispatch parameter, name/latest lookup, old attempt, or cross-run
receipt may replace those bindings. A partial rerun must rebuild a fresh
candidate and repeat the gate; an existing immutable final name blocks that
attempt and requires a new workflow run.

The gate test-signs copies of Next, instrumentation, and the candidate APK with
one ephemeral common debug key. It compares the candidate and test APK payload
inventories, verifies runtime behavior in both mandated profiles, and retains
the original candidate bytes and signing state. Promotion uploads those
original candidate members unchanged; it never promotes the test-signed copy.
Debug/test signing is not central-release signing. The gate must not claim the
active whole workflow run has already succeeded; the release verifier later
requires the completed successful run and matching exact attempt before central
signing.

The artifact API does not authenticate the uploader job or expose its run
attempt. Hosted verification therefore combines the signed records, immutable
reviewed workflow output mappings, attempt-scoped job API results, exact
artifact IDs/digests, and downloaded member/subject hashes. It must not infer
an uploader or attempt from an artifact name or timestamp. Before eligibility,
hosted evidence must prove the pinned
attestation verifier preserves the authenticated caller, reusable signer, and
exact run-attempt invocation claims. Generated-plan/test-source paths, verifier
pins, and required tamper vectors remain implementation-receipt inputs. They
must be fixed and verified before accepting any extension. This schema freeze
does not assert that the harness or verifier implementation has passed.

### 13.3 Cloud acceptance gates

Cloud acceptance must include:

- Pure-module merged manifest: no permissions, activities/launcher or Flutter.
- Both ABI inventories, actual PIE-vs-shared classification, dependencies,
  ELF 16 KiB alignment and final APK ZIP checks; ARM64 packaging is not ARM64 run.
- Common temporary debug key setup; matching cert acceptance, mismatch/current
  signer set rejection, including historical-lineage and multi-signer negatives.
- Two-APK **Next-UID** foreign native-directory execution, not shell-only probes.
- Every advertised action on real hosted x86_64 emulator; API 29+ policy and
  actual 16 KiB-page runtime evidence. Bytecode/Kernel source-free rerun where
  claimed; generated shared C++ output only under its proved strategy.
- Native command parser parity corpus; exact argv/UTF-8/stdin/EOF/error behavior;
  symlink PATH execvp test before nestedPath is advertised.
- Assets versions/digests/ZIP traversal/links/duplicates/quota/space/full marker/
  cancellation/atomicity/concurrent leases/update and removal failures.
- Protocol malformed UTF-8, frame limit, output retention/truncation, seq gaps,
  final uniqueness, absent terminal, real exit mismatch and stderr diagnostics.
- Stop during prepare/launch/compile/run; child+grandchild cleanup, late-start
  fencing, session busy, stale cancel, repeated cancel and page/app disposal.
- Canonical dual-profile document identity across Android/OHOS; no unsupported
  action from install/legacy probe; old Java compatibility suite unchanged.
- OHOS bounded ZIP/input, caller identity, grants, artifact import, final-only
  delivery, total deadline, honest unconfirmed cancellation; device-only gaps
  recorded rather than inferred from host unit tests.
- Preview loopback token health, actual port binding/race, log and lifetime,
  stale URL rejection and cleanup; receiver-owned OHOS UI semantics.

Web OHOS packaging is an independent blocker: historical hosted run
`46787344986` produced partial x64 Flutter runtime during bare `assembleApp`.
Do not weaken ABI/member checks. Current owner source records the correction at
`84fb4a1` using pinned Flutter `244a0e8abb3085e8675589b13e219af8c41cb7aa`:
`flutter build app ... --target-platform ohos-arm64 --no-codesign` forwards
`TARGET_PLATFORM=ohos-arm64` and build environment to assembleApp. This is source
configuration evidence, not a successful corrected run. Preserve exact target
properties and verify HAP plus nested APP runtime set; never append a bare
assembleApp dropping Flutter target/configuration.

## 14. Evidence, staged rollout and rollback

Sources: `research/android-toolchain-contract.md`,
`research/ohos-toolchain-contract.md`, `research/capability-matrix.md`, existing
Core qfli-interop codecs, and language owner source files referenced there.
Android official policy:
<https://developer.android.com/about/versions/10/behavior-changes-10>.
Installed-binary policy:
<https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/android14-tests-dev/private/app.te#425>.
Signing/package visibility/ABI/16 KiB references are in Android research.

Rollout order: root-reviewed/frozen contract -> Core codecs/catalog/receiver
resources -> Next discovery/supervisor -> owner drivers/receivers -> central
signing -> hosted action matrix. Owners can prepare runtime research before
freeze but must not implement a guessed cross-app contract.

Unproved profiles/commands stay unavailable; users get exact missing-package,
unsupported-action or incompatible-version status and a Releases link. No
silent online fallback. Rollback disables discovery of an incompatible profile
and restores the previous source/pinned Core revision without mutating user
projects or deleting another session/cache lease. Protocol/schema mismatch
fails closed; no blind downgrade from new actions to old Java semantics.

Remaining acceptance risks are explicit gates: foreign native-directory exec
on actual app domain; every library owner's missing real PIE adapter; JSON/
Note native parser/renderer parity; process-group containment/liveness;
caller identity on supported OHOS APIs; granted-artifact lifetime; Web corrected
APP build evidence. None is solved by a filename, chmod, a self-reported
capability flag or this draft's existence.
