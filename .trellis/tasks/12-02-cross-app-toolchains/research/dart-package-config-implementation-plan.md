# Next Dart snapshot package-configuration implementation plan

Status: **READY for source-design handoff only**. This document proposes a
Next-owned preparation unit. It is not implemented, compiled, tested, or an
availability claim. No local validation, Git/CI action, artifact download, or
nested agent is part of this assignment. Root owns integration and hosted gates.

Ownership: Next owns Android snapshot capture and Dart package-configuration
preparation. Core owns shared interop codecs, not this validator. This research
changes no frozen request, capability, manifest, or OHOS field. Names below are
proposed internal Kotlin APIs, not existing symbols or protocol additions.
The owned file did not exist when inspected; there was no partial draft to
replace. Only this research file is delivered.

## 1. Authority and source seams

Read against the working-tree frozen `design.md`, revision 1 amendment 4:

- Section 1 assigns supervision to Next and prohibits local validation.
- Sections 5.2–5.3 require a fixed, verified SDK/assets lease, not an installed
  package identity or a `.ready` marker alone.
- Section 6.1.1 requires complete captured inputs, unsaved buffers, rewritten
  local dependencies, no original/cache fallback, the Android project ceilings,
  sealing, and lease retention through supervisor-confirmed cleanup.
- Section 6.2 requires the leased Dart SDK, raw-VM adapter, and no pub/network
  resolution. It does not add a package-config request key.
- Amendment 4 changes opaque token grammar, not snapshot/package-config shape.
  The older `next-snapshot-implementation-plan.md` cites amendment 3's receipt;
  use the current frozen heading, not that older reference, for authority.

Existing source, relative to this worktree:

| Source seam | Existing behavior | Use in this unit |
| --- | --- | --- |
| `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/ToolchainProjectSnapshot.kt:7,15` | 32 MiB, 4096 files, 64 components, 240 UTF-8 bytes; strict relative-path validator | Reuse for every final staged file; do not normalize an invalid staged path into acceptance. |
| Same file `:83,120,149` | Immutable inventories and detached file bytes; overlays replace matching files; entry must exist | Input bytes are already effective editor/disk bytes. Build a new input after config replacement and dependency relocation. No file I/O belongs in these models. |
| Same file `:206` | Generation-bound cleanup/release state, not actual process observation | Preparation does not release either lease or claim runnable readiness. |
| `ToolchainSnapshotFileSource.kt:28,38,132` in that directory | Explicit subset or complete-tree capture through injected no-follow descriptors | Subset success is not a completeness receipt. Complete-tree success still lacks exported directory/batch provenance needed below. |
| `ToolchainProjectSnapshotMaterializer.kt:84,94,235,253` | Materializes detached input, seals it, checks before launch, retains recorded tree until cleanup | Consume the prepared input only after this gate; do not put package parsing or original-root lookup into the materializer. |
| `ToolchainPackageSnapshot.kt:7` | Installed package identity only | Must not be cast to a verified SDK lease. |
| `research/next-snapshot-implementation-plan.md`, Capture and Dart dependency rules | Leaves version/URI/naming/completeness details open | This document closes those choices for the proposed source unit. |
| Dart owner's `lib/native_dart_toolchain.dart:262–295` | Reuses original config if present; self-config fallback refers to original root | Source evidence, not an API to reuse in Next. Do not call it or copy its filesystem fallback. |

## 2. Boundary: capture, pure validation, staging

The data flow is:

```text
registered session/generation + editor bytes + explicitly authorized local roots
  -> Next no-follow capture coordinator
  -> detached project/config/dependency bytes + complete-tree batch receipt
     + borrowed validated leased-SDK view
  -> pure bounded Dart preparation policy (this proposed unit)
  -> new ToolchainProjectSnapshotInput + staged config relative path + SDK binding
  -> existing no-follow materializer/seal
  -> supervisor rechecks session, deadline, SDK lease and sealed tree
  -> driver request containing the existing staged projectRoot/entry/assetsRoot
```

The pure policy has no `File`, `Path.toRealPath`, `canonicalFile`, descriptor,
Android context, PackageManager, environment, clock, process, pub/cache lookup,
network client, coroutine, or lazy byte supplier. URI operations are lexical on
injected strings/bytes. It never opens the original config again, walks a cache,
asks the SDK for another root, or reads an uncaptured dependency. A URI in JSON
is a reference to match, not permission to read it.

The policy can validate facts about detached data and receipt consistency. It
cannot observe filesystem changes, establish ownership, authenticate its caller,
or prove a lease is still live. The capture/SDK owners establish those facts;
the supervisor checks the live leases after preparation and immediately before
launch. This is cooperating-component integrity, not same-UID isolation.

## 3. Concrete proposed internal API

The signatures define the boundary, not a new frozen interface. Collections are
bounded before copying and exposed as unmodifiable copies. All content uses
`ToolchainProjectSnapshotFile` (which copies bytes and returns copies), never a
public mutable `ByteArray` or a callback that can fetch bytes later.

```kotlin
internal interface DartSnapshotPackagePolicy {
    fun prepare(
        request: CapturedDartPreparation,
        sdk: ValidatedLeasedDartSdkView,
    ): DartPackagePreparationResult
}

internal class CapturedDartPreparation internal constructor(
    val sessionId: String,
    val generation: Long,
    val project: ToolchainProjectSnapshotInput,
    val projectOrigin: CapturedFileDirectoryUri,
    val localRoots: List<CapturedDartLocalRoot>,
    val receipt: DartCaptureBatchReceipt,
)

internal class CapturedDartLocalRoot internal constructor(
    val origin: CapturedFileDirectoryUri,
    val files: List<ToolchainProjectSnapshotFile>,
    val directories: List<String>, // "" is this root; others are canonical relative paths
    val treeReceiptId: String,
)

internal class ValidatedLeasedDartSdkView internal constructor(
    val binding: DartSdkLeaseBinding,
    val layoutRoot: CapturedFileDirectoryUri,
    val supportedLanguageVersions: DartLanguageVersionRange,
    val builtinLibraries: List<VerifiedDartLibrarySummary>,
    val packages: List<VerifiedLeasedDartPackage>,
)

internal class BoundedDartSnapshotPackagePolicy(
    private val json: BoundedPackageConfigV2Reader,
    private val pubspec: BoundedCapturedPubspecReader,
    private val sources: BoundedDartSourceInspector,
) : DartSnapshotPackagePolicy

internal sealed class DartPackagePreparationResult {
    class Prepared(
        val input: ToolchainProjectSnapshotInput,
        val packageConfigPath: String, // always .dart_tool/package_config.json
        val sdkBinding: DartSdkLeaseBinding,
    ) : DartPackagePreparationResult()
    class Rejected(val reason: DartPackageRejection) : DartPackagePreparationResult()
}
```

Supporting contracts are precise. The injected interfaces have synchronous
byte-only entry points; the policy retains responsibility for URI/root mapping,
closure traversal and independent size/count checks on their returned DTOs:

```kotlin
internal interface BoundedPackageConfigV2Reader {
    fun read(config: ToolchainProjectSnapshotFile): PackageConfigV2ReadResult
}
internal interface BoundedCapturedPubspecReader {
    fun read(pubspec: ToolchainProjectSnapshotFile): CapturedPubspecReadResult
}
internal interface BoundedDartSourceInspector {
    fun inspect(
        source: ToolchainProjectSnapshotFile,
        languageVersion: DartLanguageVersion,
    ): DartSourceInspectionResult
}
```

Each result is either `Complete` or a fixed `Rejected` reason. JSON output
contains only bounded schema fields, pubspec output contains supported names/
dependency declarations, and source output contains decoded directive kind,
URI, conditional alternatives, part association and unsupported-feature flags.
The inspector resolves no target and retrieves no other file. These are trusted
injected components with separately tested production parsers, not user-provided
callbacks or a claim that arbitrary injected code is intrinsically pure.

- `CapturedFileDirectoryUri` is a validated absolute local directory URI, with
  decoded path components retained for comparisons. It performs no filesystem
  canonicalization. Its canonical spelling uses lowercase `file`, no authority,
  one leading slash, no empty interior/dot segments, one trailing slash, and
  uppercase percent escapes over strict UTF-8. Capture binds that lexical
  location to no-follow filesystem identity; validation alone does not establish
  that binding.
- `DartCaptureBatchReceipt` is issued by the trusted Next capture coordinator,
  not deserialized from a channel or user JSON. It binds session/generation,
  project origin, selected entry, effective overlay/file digests and sizes,
  each root's complete directory membership, and each tree receipt ID. It
  records successful bounded full enumeration and final version rechecks for
  every participating root. A user-supplied `complete=true`, a list of hashes,
  or `ToolchainSnapshotCaptureResult.Success` from subset capture is not this
  receipt. Its factory belongs to the capture owner and must not accept public
  assertions as proof; Kotlin `internal` visibility alone is not authentication.
  The policy checks exact correspondence to supplied files/directories and
  rejects missing/mixed roots. Directory metadata distinguishes no-follow disk
  directories from synthetic ancestors of new overlays; synthetic ancestors
  require proved on-disk absence and cannot hide an existing node or I/O error.
- A local root has no artificial entry file. The current snapshot-input type
  requires an entry, so do not select an arbitrary dependency file merely to
  satisfy that constructor. Use the root DTO and its inventory. Empty captured
  directories are represented in the receipt, not materialized gratuitously.
- `DartSdkLeaseBinding` is an opaque borrow from the verified asset/lease owner.
  It fixes installed package snapshot, ABI, asset-inventory identity, layout
  identity, and session/generation. It has no `close()` on this policy. No guessed
  runtime version or new signed-manifest field is required.
- A `VerifiedLeasedDartPackage` supplies package name, exact approved directory
  URI, approved package namespace, inventory, and detached source bytes needed
  for inspection. Each supplied file digest must match the verified inventory.
  Built-in `dart:` libraries have pinned, verified closure/safety summaries.
  The view is constructed during SDK validation, not from a config's claim that
  a path is below `assetsRoot`. Require config package name, resolved root and
  namespace to match the approved SDK package tuple; validate all supplied
  inventories/summaries against the same binding and reject duplicate or
  ambiguous identities. SDK layout/package origins must not overlap any local
  capture. Missing source/summary data rejects preparation; the policy must not
  reopen SDK files to fill it in.
- Each injected reader/inspector is pure, bounded, and returns either a complete
  structured result or a fixed rejection. There is no nullable/partial success.
  A missing parser implementation rejects `INSPECTOR_UNAVAILABLE`; no regex or
  permissive fallback becomes the production inspector.
- Prepared metadata retains no origin URIs, source absolute-path handles,
  separate original config image, descriptors, exceptions, or unresolved list.
  Copied user files retain their bytes; do not claim that arbitrary string
  literals or pubspec text contain no path text. Such text cannot authorize
  resolution. Rejection reasons are fixed enums; diagnostics may add a package
  ordinal or staged relative path, never echo user JSON or an exception message
  containing an original path.

Suggested rejection groups: `INVALID_CAPTURE_RECEIPT`, `CAPTURE_INCOMPLETE`,
`INVALID_UTF8`, `INPUT_LIMIT`, `INVALID_CONFIG`, `UNSUPPORTED_CONFIG_VERSION`,
`UNSUPPORTED_METADATA`, `INVALID_URI`, `MISSING_CAPTURED_ROOT`,
`UNSUPPORTED_DEPENDENCY`, `MISSING_DEPENDENCY_FILE`, `INVALID_SOURCE`,
`SDK_BINDING_MISMATCH`, `SDK_METADATA_MISSING`, `STAGED_PATH_CONFLICT`, and
`INSPECTOR_UNAVAILABLE`. None means a partial plan can be launched.

## 4. Capture work required before the validator can run

These are **capture/coordinator changes**, not operations hidden in `prepare`:

1. Register session/generation/deadline first. Freeze every selected-project
   editor buffer as encoded bytes before async work; overlays include dirty
   dependency tabs when they belong to an explicitly selected local root. Never
   use a stale disk copy of an open dependency tab as an implicit substitute.
2. Capture the effective root config from the project tree at exactly
   `.dart_tool/package_config.json`. If an overlay replaces it, that byte image
   is the config. There is no separately reread or path-supplied config argument.
3. A bounded pure inspection of those bytes may identify candidate local roots
   for the capture coordinator. This internal discovery is not `Prepared` and
   grants no access. The caller must explicitly authorize capture of each
   external local root, including any hosted/git package already on disk.
   Never infer authorization from a cache directory, `PUB_CACHE`, or a URI.
4. Capture complete authorized trees with the existing no-follow descriptor
   rules: all names, hidden entries, empty directories, owner/mode/type checks,
   stable bytes/metadata and failures, not just files mentioned by the config.
   No implicit build/cache exclusion list is introduced here. A selected root
   containing unsupported nodes or excessive unused files fails this profile.
5. Export bounded directory membership and tree identity via an additive
   capture/coordinator receipt. Proposed capture seam:
   `captureWholeTree(sourceRoot, overlays, sharedBudget): CapturedDartTreeResult`,
   whose success contains detached files, all relative directories and a stable
   tree receipt, without requiring an entry. Share the existing stable inventory/
   read/recheck implementation; retain `captureWholeProject` behavior and tests.
   The shared batch budget reserves nodes/files/bytes before reads, not after
   several independent 32-MiB results have been allocated. This is a coordinated
   Kotlin source addition, not a change to frozen Unit2B JNI descriptor signatures.
   Current models/source results do not export enough evidence by themselves;
   a wrapper around subset success cannot manufacture a complete receipt.
6. After capturing all roots, recheck every earlier root's membership, file
   versions and origin binding before issuing the batch receipt. Detect config
   changes after root discovery, earlier-file changes during a later root's
   capture, and overlay generation changes. Abort on any change; do not merge
   old config with newly captured dependencies or silently retry one tree.
7. Reject ambiguous overlapping capture roots. External roots must be pairwise
   disjoint and disjoint from the project and leased SDK origins. A package root
   inside the project uses the project's capture. Multiple packages may use
   different subdirectories of one authorized external capture tree.
8. Check aggregate capture budgets before allocation and during reads. Copies
   of local package roots are project input, not SDK assets. Capturing each of
   several roots under its individual 32-MiB limit is insufficient.

Rechecks concern cooperating changes, not a globally atomic filesystem
transaction. After receipt creation, the planner reads only detached bytes.
Later disk edits cannot change them. Materialization must consume that same
prepared byte set; it must not recapture files by origin. Cross-root relative
references may require capturing one bounded common ancestor; the coordinator
must not broaden selection or permissions without explicit authorization.

## 5. Version-2 parsing and the absent-config case

### Existing config

Parse the captured file once with a strict bounded UTF-8 decoder (`REPORT` on
malformed input). Do not replace malformed bytes or malformed UTF-16 produced
by JSON escapes. Reject a UTF-8 BOM, trailing non-whitespace, duplicate keys at
any object depth (including escaped-key aliases), NUL, unpaired surrogates,
NaN/infinity, and malformed JSON. The decoder/parser bounds in section 9 apply
before creating a full object graph.

Supported semantic schema:

| Field | Accepted profile |
| --- | --- |
| Top object | Required; `configVersion` and `packages` required. |
| `configVersion` | JSON integer token `2` exactly, not `2.0`, `2e0`, a string, bool, or absent. Versions 1/future versions reject; no legacy `.packages` fallback. |
| `packages` | Array, at most 256 entries; an empty array is valid. Every entry is validated, even if unreachable from the selected entry. |
| Package object | `name` and `rootUri` required strings; optional `packageUri`, `languageVersion` strings only. Unknown package keys reject this profile. |
| `name` | Supported ASCII pub-name subset `[a-z_][a-z0-9_]{0,127}`, excluding Dart reserved words and invalid identifiers, unique after JSON decoding. Reject unsupported names instead of renaming them. |
| `rootUri` | Nonempty local directory URI reference resolved by section 6. |
| `packageUri` | If absent, namespace is the package root (empty relative directory URI). If present, an empty string or canonical relative directory URI ending `/`. No scheme, authority, leading slash, query, fragment, or dot segments. `lib/` is accepted; `lib` and `../lib/` are unsupported, not silently repaired. |
| `languageVersion` | If present, canonical `major.minor` unsigned decimal components, no patch/suffix/leading-zero aliases; must be supported by this exact leased SDK. If absent, preserve SDK default semantics, not an invented version. |

Recognize only these optional top-level provenance strings: `generator`,
`generatorVersion`, `generated`, `pubCache`, `flutterRoot`, `flutterVersion`.
Bound/decode them, do not interpret them as resolution authority, and drop them
from staged output. This accepts common generated v2 files without leaking a
cache/workspace path or timestamp. Unknown top-level metadata rejects this
initial profile. A `flutterRoot` string does not supply Flutter SDK packages;
those require actual approved leased-SDK entries or fail.

For this profile, the captured project pubspec's dependency and dev-dependency
names must exist in the validated config table. For each captured package with
a pubspec, its production dependency names must also exist; a dependency's own
unused dev dependencies do not become project requirements. Supported path
specifications must resolve from that pubspec's directory to the same captured
package root named by the config. SDK specifications must match approved SDK
packages. The existing config supplies the resolved package table: there is no
version solving, cache selection, lockfile regeneration, or claim that this
unit establishes registry provenance/semver reproducibility. Unsupported
workspace, plugin/native-asset, or dependency-spec semantics fail closed.
Actual reachable source closure is checked separately in section 8.

The proposed pubspec reader supports scalar name/version/description and bounded
informational fields (`publish_to`, `homepage`, `repository`, `issue_tracker`,
`documentation`, `topics`, `funding`), scalar `environment.sdk`, and dependency
maps. Dependency specs may be a bounded version-constraint string, a `hosted`
name/URL/version record, a `git` URL/ref/path record, a relative local `path`
record, or an SDK name. These identify requirements to match against the already
resolved config; hosted/git URLs are never fetched. Require unambiguous forms,
canonical relative path specs, matching declared pubspec/package names and
supported SDK names. An empty `dependency_overrides` map is allowed; any
nonempty override map rejects this initial profile, even with a config.
Unknown keys/spec forms, environment overrides other than the supported SDK
scalar, Flutter/workspace/resolution/hooks/assets/native-plugin declarations,
YAML nulls in place of dependency maps, tags, aliases and merges reject. No
SDK/package version solver is implied by accepting a constraint string.

### No config

The absence must be proved by the project's complete-tree receipt, not by an
I/O failure or an omitted subset entry. Read only captured `pubspec.yaml`
bytes through a bounded proper YAML reader with a documented supported subset;
do not use substring matching. Reject aliases/tags/merge keys, duplicate keys,
workspace/resolution features, unsupported dependency forms, and ambiguous YAML.

- Absent pubspec, or a supported pubspec with no `dependencies`,
  `dev_dependencies`, or `dependency_overrides` entries: generate v2 config with
  either no packages or one valid self package from its declared name.
- Absent/empty mappings are supported; nonempty dependency/override mappings
  reject `UNSUPPORTED_DEPENDENCY` without an existing usable config. Do not
  treat an unrecognized YAML value as an empty map.
- The self package uses staged `rootUri: "../"`, `packageUri: "lib/"`. No name
  is invented when a pubspec lacks one. A missing `lib/` is harmless only when
  no reachable package reference needs a file below it; concrete references
  must resolve to captured regular files.
- A present malformed/unsupported config is rejected. It must never enter
  this fallback, even if the pubspec appears dependency-free.

Always emit a staged config, including the empty-table case, so the driver has
one explicit configuration and no reason to discover another.

## 6. Exact URI resolution and root matching

### Original config location and local directory roots

Let `P` be the captured project's absolute directory URI, ending `/`. Let
`C = P.resolve(".dart_tool/package_config.json")`; `C` is a **file** URI.
For each package:

1. Strictly parse `rootUri` as an RFC-3986 URI reference. Reject query or
   fragment delimiters, userinfo, nonempty authorities, ports, network-path
   references (`//...`), opaque URIs and non-file schemes. Absolute forms must
   be local `file:///...`; reject aliases such as `file://localhost/...`.
   Relative paths and absolute-path references are supported. Reject repeated
   separators/empty interior segments; only the initial absolute slash and a
   directory's final slash may be empty separators. Raw URI spelling is ASCII;
   non-ASCII path text must use percent-encoded strict UTF-8.
2. Validate every percent escape. Decode each path segment **once**, with strict
   UTF-8. Reject encoded `/`, backslash, colon, NUL/control/DEL, or a decoded
   segment equal to `.` or `..` when those dots were percent-encoded. A literal
   percent produced by `%25` is a filename character, not another decode pass.
3. Resolve a relative reference against `C`, not against `P` or process cwd.
   Apply RFC-3986 literal dot-segment resolution on the URI path. Reject an
   attempt to ascend above filesystem `/` rather than relying on clamping.
   Re-encode resolved decoded components into the canonical absolute-directory
   spelling above. Decoding may not introduce separators or traversal after
   that operation. Do not use form `URLDecoder`, whose `+` handling is wrong
   here; JDK URI normalization alone is not the validation.
4. Interpret the resolved `rootUri` as a directory. Append `/` when absent,
   **after resolving**. Thus a common absolute cache root with no trailing `/`
   still denotes that directory, not its parent. Root existence/type comes
   from captured directory membership or approved SDK metadata, not this URI
   syntax operation. Preserve decoded Unicode scalars, case and normalization.
5. Compare complete decoded path components, not string `startsWith`. Select
   exactly one of: a directory inside the project capture; a directory inside
   one explicit local-root capture; an exact approved SDK package root. Require
   the directory to exist in that inventory. `/p-extra/` is not inside `/p/`.
   Missing, ambiguous, overlapping or unleased roots reject. No lookup occurs.

`packageUri` then resolves against that **directory** root, never against `C`.
An absent value behaves as `""`; `lib/` selects `<root>/lib/`. Validate its
segments with the same one-pass UTF-8 rules and its stricter relative-directory
syntax above. It must stay inside the package root. An existing namespace
location must be a captured/verified directory, not a regular file. A proved
absent namespace is allowed only if no reachable reference requires it.

URI input paths are distinct from final snapshot paths: original relative
`rootUri` may legitimately contain literal `../`. Final staged file paths must
pass `ToolchainProjectSnapshotPath.validate` without dot segments. There is
no URL-decoding of an already decoded snapshot-file path.

### Concrete resolution examples

For `P = file:///work/app/` and `C = file:///work/app/.dart_tool/package_config.json`:

| `rootUri`; `packageUri` | Effective original root / namespace | Outcome if captured |
| --- | --- | --- |
| `../`; `lib/` | `/work/app/`; `/work/app/lib/` | Project package; staged root `../`. |
| `../packages/util/`; absent | `/work/app/packages/util/`; same | Project subpackage; staged root `../packages/util/`. |
| `../../shared/util`; `lib/` | `/work/shared/util/`; `/work/shared/util/lib/` | Explicit external root, not `/work/app/shared/util/`; relocate. |
| `file:///cache/hosted/pub.dev/args-1.0.0`; `lib/` | Exact cache directory plus `lib/` | Only an explicitly captured complete local tree; no cache read by the policy. |
| `file:///lease/sdk/pkg/tool/`; `lib/` | Exact approved SDK package root | Only matching verified lease and inventory. |
| `../../shared/caf%C3%A9/`; `lib/` | Directory with decoded `café` segment | Accept only matching captured Unicode path; UTF-8 limits apply. |
| `../%252e%252e/`; absent | Literal `%2e%2e` directory under project | Never a second decode; only matching captured literal directory. |

Reject malformed `%`, `%C0%AF`, `%ED%A0%80`, `%2F`, `%5C`, encoded dot traversal,
raw backslashes/drive paths, `https:`, `content:`, `jar:`, `package:` roots,
`file://host/`, a namespace `../`, or a valid URI whose target is not captured.

## 7. Deterministic staged layout and config output

Reserve `.qfli-dart-packages/` for the private relocated trees. Reject any
project file **or captured directory** at that name or below it, including an
empty directory, and any file/directory ancestor conflict. Do not silently
rename, overwrite user content, or use random names inside the deterministic
input layout. The outer materialized per-run root remains fresh and random.

1. Project files retain their original canonical relative paths.
2. Sort disjoint external capture roots by canonical URI UTF-8 bytes, unsigned
   lexicographic order, independent of input order/locale. Number from one:
   `.qfli-dart-packages/r0001/` through `r0256/`. Copy each tree once; packages
   sharing that tree retain their own root-relative suffixes. Root names do
   not include or hash an original filesystem path into the emitted config.
3. A package inside the project maps to its project-relative directory. A
   package inside an external tree maps to `rNNNN/<root-relative suffix>/`.
   Approved SDK package roots remain references only to that exact leased SDK.
4. Build the staged config at `.dart_tool/package_config.json`. For each local
   package, its new `rootUri` is a canonical URI relative to this staged config:
   `../`, `../packages/util/`, or
   `../.qfli-dart-packages/r0001/<suffix>/`. Encode UTF-8 per segment with upper
   case percent hex; never use form encoding (`+` is not space). Preserve the
   validated `packageUri` meaning and `languageVersion`/absence. Sort packages
   by ASCII name. Write only `configVersion` then `packages`; package field
   order is `name`, `rootUri`, optional `packageUri`, optional `languageVersion`.
   Preserve optional-field absence, use compact JSON plus one LF, and emit no
   provenance/source URI leaks.
5. Replace the captured root config before final inventory accounting. This
   is a new detached file, not mutation of the input object or editor buffer.
   Reject legacy `.packages` or any second/nested
   `.dart_tool/package_config.json` in project/local captures in this initial
   profile; do not copy hidden alternate resolvers containing original URIs.
   Every configured local package root must have a regular staged descendant,
   so its root directory is materialized by the existing file-only model.
   An empty-only package root rejects. Empty/absent namespace directories need
   no materialization only when no reachable package reference consumes them.
6. Validate every **final** path, including relocation prefixes, with the
   existing path validator. A valid original 240-byte path can become too long
   when prefixed; reject rather than shorten it. Check total files, bytes,
   file/directory conflicts and digest inventory again on the final effective
   set, including generated config and every copied local dependency. Sort
   final file entries by canonical relative-path UTF-8 bytes for stable output.
7. Serialize and reparse the output with the same bounded schema. Resolve
   local output roots against an injected synthetic staged root, and assert
   they map only to the planned staged members. Absolute output references
   must equal approved SDK roots. Neither original workspace/cache roots nor
   another session may remain as a resolution target.

The driver receives **no new wire key**. Its Next-specific source-run contract
uses the fixed staged `.dart_tool/package_config.json`, with an explicit raw-VM
`--packages=<staged path>`, while `projectRoot`/cwd already name the staged
root. It must not probe an original `.dart_tool`, omit `--packages` and let VM
search, or run pub when parsing fails. Dart owner/root must coordinate that
existing-request behavior; this research does not edit the language driver.

## 8. Captured dependency completeness is more than rewriting rootUri

All config entries must map to full captured/verified trees, not merely the
entry or the `lib/` directory. Preserve files outside `lib/` because legal
relative imports/parts can use them. A hosted-cache package is ordinary local
input once explicitly captured; its presence in a cache is no trust or
completeness proof. Never use a package's own config to fill missing entries.

Validate a closed source graph from the selected Dart source entry:

- A grammar-aware bounded inspector parses captured strict-UTF-8 source under
  the effective package/default language version and a validated `// @dart=`
  override. A source shared by multiple configured packages uses the supplied
  SDK's package-root/language-version rules; an ambiguous or unsupported
  assignment rejects, rather than adopting caller order or a guessed version.
  Comments/string contents are not directive matches. Invalid syntax,
  unsupported grammar, or unsupported language features reject this profile.
  Do not advertise regex extraction as dependency completeness.
- Follow `import`, `export`, `part`, and URI-valued `part of` links; validate
  named `part of` associations. Include **all** conditional URI branches, not
  just the current platform branch. Resolve every concrete target to a
  captured regular file or an approved SDK library/source entry.
- `package:name/path.dart` resolves through the one validated package table:
  root directory -> effective `packageUri` -> decoded canonical relative file
  suffix. Require a known name, a nonempty file suffix, no authority/query/
  fragment, no encoded separators/dots, and no namespace escape. Resolve
  relative source URIs against the importing file URI, not the package root.
  Allow literal `../` only while the result remains in its captured tree.
- For every relative edge, compare both resolutions: map its original target,
  and resolve the unchanged directive from its planned staged importer. They
  must identify the same staged target. If separate `rNNNN` relocation would
  break a sibling/root-crossing relative import, reject even when both files
  were supplied. Capture a common authorized ancestor or add a separately
  reviewed rewrite design; never guess a replacement directive here.
- Absolute/file/network/data imports are unsupported by this source unit,
  including absolute original paths whose files happened to be captured. No
  Dart source rewriting is proposed. Symlink, special, omitted, changed, or
  unleased targets cannot satisfy an edge. Cycles use a bounded visited set;
  they do not justify skipping unresolved edges.
- `dart:` targets, including each library's implicit `dart:core` dependency,
  must exist in this exact SDK's approved library summaries. SDK-backed package
  imports require the provided inventoried source/closure data; an assets-root
  prefix is insufficient. SDK-package transitive `package:` edges must close
  through this same table too.

**Initial supported closure profile:** static Dart source modules and closed
packages. A source scan cannot establish completeness for arbitrary computed
filesystem access, runtime module loading, processes or FFI/native assets.
Therefore the inspector must return `UNSUPPORTED_DEPENDENCY` for those cases,
not a successful graph with missing edges. The initial SDK allowlist is limited
to verified safe summaries for ordinary `dart:core`, `dart:async`,
`dart:collection`, `dart:convert`, `dart:math`, and `dart:typed_data`. Any other
built-in library, including `dart:io`, `dart:isolate`, `dart:ffi`,
`dart:mirrors`, browser/platform libraries, or an unsummarized transitive
library, is unsupported in this unit. A verified built-in summary covers its
pinned implementation-internal closure; those internal SDK libraries are not
an extra user-import allowlist and do not require parsing core native hooks as
user code. Reject deferred loading, external/native hooks in local/SDK-package
source, plugin/native-asset declarations, and unsupported code-generation or
workspace constructs. Scan reachable dependency sources too; aliases, exports,
parts and conditional branches cannot bypass the profile.

This conservative profile accepts a source entry using `package:util/util.dart`
and a captured util package using relative imports/parts and `print`. It does
not promise general Dart filesystem/asset execution. Runtime asset-loading
support needs a separately specified inspector plus enumerated captured asset
requirements before widening this gate. A `.dill` entry is not source and
requires its separately owned validation route; this unit must not certify it.
No capability declaration is broadened by this plan.

## 9. Explicit bounds and arithmetic

These are smaller host preparation budgets, not new wire fields. Apply limits
before allocation/copy, during streaming/tokenization, and to final output.
Use subtraction checks on nonnegative `Long` totals; never trust `Int` sums or
claimed lengths. No truncation, partial list, or partial parser result is valid.

| Resource | Proposed preparation bound |
| --- | --- |
| Aggregate captured local effective bytes / regular files, including original config | 33554432 / 4096 before allocation; overlays replace disk bytes before accounting. SDK inventory is separate. |
| Final staged bytes / regular files | 33554432 / 4096, including rewritten/generated config and all local roots. |
| Final relative paths | Existing 64 components / 240 strict UTF-8 bytes, including prefixes; no Unicode normalization/case folding. |
| External capture roots / config packages | 256 each; bound caller list size before defensive copies. |
| Captured project plus local-root directory/file nodes | At most 262144 combined; directories/empty nodes count. Also retain source's 4096 names per directory. |
| Config input / generated output | 1048576 bytes each; generated output is also project input. |
| Config JSON nesting / tokens-nodes | 16 containers deep / 32768 nodes, counting every key, value and container, including discarded provenance. |
| Decoded JSON key / string | 128 / 4096 UTF-8 bytes; validate escape expansion and surrogates before allocation. URI spelling must also fit 4096 bytes. |
| Decoded absolute origin/SDK directory path | 4096 UTF-8 bytes; validated segment-wise, not measured in UTF-16 units. |
| Pubspec input / YAML nodes / depth | 262144 bytes per file, 32768 total inspected nodes, depth 32. No aliases/tags/merge expansion. |
| Reachable local source | Already in the aggregate 32-MiB/4096-file input bound; strict UTF-8, no replacement decoding. Non-source file bytes remain opaque. |
| SDK package sources inspected | At most 2048 files and 16777216 bytes supplied in the leased view; no live fetch. At most 256 SDK packages/summaries each. Borrow the existing immutable asset inventory rather than copying it per package; its own 100000-file/2-GiB ceiling still applies. |
| Source graph / directed references | 8192 nodes / 32768 edges including conditional/SDK edges. |
| Source syntax work | 131072 total syntax nodes, maximum syntactic nesting 128; iterative/bounded traversal, not unbounded recursion. |

Count path bytes after URI decoding and again after staging-prefix addition.
Two strings with the same UTF-16 length need not have the same UTF-8 cost.
`ToolchainProjectSnapshotFile` protects content ownership; inventories alone do
not prove capture completeness. Bound scratch allocations as well as result
sizes; output-config overflow rejects without constructing an oversized string.

## 10. Hosted positive and negative vectors (not executed)

Add proposed Kotlin policy tests under
`android/app/src/test/kotlin/com/azurekiln/qflistudio/toolchain/` in Next. Pure
fakes provide detached files, receipts, and a verified-SDK view; they expose no
filesystem lookup capability. A fake source inspector tests orchestration,
not the real parser: the production readers/inspector need their own hosted
adversarial grammar fixtures. Assertions must check complete staged bytes,
resolved targets and rejected launches, not only a boolean return.

### One fully specified minimal positive fixture

Use `P = file:///work/app/`, one explicit local root
`file:///work/shared/util/`, and a matching lease whose default source dialect
supports this code. The receipt covers the regular files and directory nodes;
there are no extra resolvers or dependencies. Captured bytes are UTF-8 with LF:

```text
project/bin/main.dart:
  import 'package:util/util.dart';
  void main() => print(message());
project/.dart_tool/package_config.json:
  {"configVersion":2,"packages":[{"name":"util","rootUri":"../../shared/util","packageUri":"lib/"}]}
util/pubspec.yaml:
  name: util
util/lib/util.dart:
  import '../shared.dart';
  part 'src/value.dart';
  String message() => '$label:${value()}';
util/shared.dart:
  const label = 'captured';
util/lib/src/value.dart:
  part of '../util.dart';
  int value() => 42;
```

The `project/` and `util/` prefixes above label capture trees, not staged path
components; two-space indentation is presentation, not source content. The
prepared entry stays `bin/main.dart`. All util files move under
`.qfli-dart-packages/r0001/`, including **`shared.dart` outside `lib/`**.
The exact staged config is the following single line plus one LF:

```json
{"configVersion":2,"packages":[{"name":"util","rootUri":"../.qfli-dart-packages/r0001/","packageUri":"lib/"}]}
```

Assert all prepared file digests/bytes, no origin-root resolution targets,
`--packages` pointing at that staged file, and hosted runtime stdout exactly
`captured:42\n`. Delete `shared.dart` only from a new fixture's captured inventory
and require refusal; placing a correct `shared.dart` at an uncaptured original
path cannot rescue it. Actual workspace mutation is not part of this research.

### Positive vectors

1. **Real package import, not an empty config:** extend the fixture with a
   supported `languageVersion` from the injected lease. Assert all bytes copied
   once, exact rewritten root, preserved namespace/version, and every graph
   edge resolving to the staged file. Hosted Dart-owner/Next integration must
   run it with only staged roots accessible and assert its actual printed
   value; pure fake-parser success is not that gate.
2. **Captured hosted-cache dependency:** config references an absolute
   `file:///cache/hosted/pub.dev/util-1.0.0` without a trailing slash. Supply its
   complete captured root plus its transitive `package:helper/...` root.
   Assert both root rewrites, both captured byte images and actual transitive
   output. Make the original/cache inaccessible after capture; the run still
   uses captured bytes. No pub/network path is involved.
3. **Project subpackage/default namespace:** `../packages/util/` with absent
   packageUri resolves inside the project, not under `.dart_tool`; a package
   import targets a file at that package root. Assert omission/default behavior
   survives staged output and relative exports still resolve.
4. **Lease-only SDK package:** an exact SDK-approved package root and matching
   source/inventory binding succeed; output retains only that leased absolute
   root. Its verified built-in imports are accepted; SDK bytes do not consume
   project byte/file budgets.
5. **Current editor content:** unsaved config points to one captured package;
   dirty entry and dirty dependency file replace different disk bytes. Assert
   the effective digests, graph and hosted runtime output reflect all three
   buffers. Later edits to caller arrays/lists cannot mutate input or plan.
6. **Unicode/encoding:** percent-encoded `café` directory plus a supplementary
   scalar filename resolves exactly once; a literal `%2e%2e` filename is not
   traversal. Assert emitted URI escaping, UTF-8 byte lengths and byte-exact
   staged content. Raw source bytes are not normalized.
7. **Self-only/empty table:** absent config plus dependency-free captured
   pubspec supports a self-package import; no-pubspec relative-only entry emits
   an empty config. A bin-only self package with no `lib/` succeeds only without
   a reachable missing self-package file.
8. **Determinism and shared roots:** reverse package/root/file input order and
   metadata timestamps. Output config bytes/digests and staged paths remain
   identical. Two packages under one captured external tree share one rNNNN
   copy; all conditional branches and cyclic-but-closed module graphs resolve.

### Negative vectors

| Vector | Required observable refusal |
| --- | --- |
| Absent/v1/future/string/floating configVersion; malformed/duplicate escaped keys; unknown semantic fields; invalid languageVersion | Fixed parse/version/metadata rejection; no fallback/self-config, no prepared input. |
| Invalid UTF-8, overlong sequences, unpaired JSON surrogates, BOM, NUL, encoded separator/dot, double-decoding attempt | Reject malformed/forbidden forms; `%252e` stays literal, never a traversed dot. |
| Relative root resolved against project root instead of config location | Fixture has different marker files at both locations; only the correct root may succeed. Missing correct capture rejects, even if the wrong file exists. |
| `file://host`, scheme/authority/query/fragment, root-prefix lookalike, escaping packageUri or unapproved SDK subdirectory | URI/root rejection; zero original/cache/SDK lookup attempts. |
| Hosted/cache root or transitive helper omitted; receipt from subset capture or mixed generations | `MISSING_CAPTURED_ROOT`/`CAPTURE_INCOMPLETE`; no implicit capture, search, pub, or partial plan. |
| Import/part target missing while package config/root itself exists | `MISSING_DEPENDENCY_FILE`; copying entry plus config is not success. |
| Hidden/empty directory or file membership omitted, symlink/special node, I/O failure, earlier root/config/overlay changes during capture | Capture refuses to issue a complete batch receipt. A validator must not be credited with detecting live mutations it cannot observe. |
| Two relative roots resolve to same ambiguous capture; overlapping external roots or SDK impersonation | Capture/binding rejection, not longest-prefix guessing or a merged tree. |
| External sibling relative import breaks after rNNNN relocation, despite both files being captured | Reject relocation mismatch; never launch broken unchanged source. |
| Missing unselected conditional URI target; transitive unknown package; absolute file import; forbidden runtime loading/native hooks hidden in an export/part | Fail closed after real grammar inspection; do not accept only the active branch or top file. |
| Dependency-bearing pubspec without config, malformed present config, path dependency/config mismatch, unsupported workspace/native assets | Refuse before staging/spawn; never call pub or create an original-root self config. |
| SDK view is package identity only, wrong ABI/generation/inventory/source digest, missing SDK closure data, or approved path retargeted later | Pure binding/data rejection, or separately observed live-lease prelaunch refusal; never substitute a newer SDK. |
| User namespace conflict, nested/legacy resolver config, file/directory collision or final-prefix path overflow | Deterministic staged-path rejection; no overwrite, shortening or raw resolver copy. |
| Exact budget / one unit above for config bytes, aggregate bytes/files, path UTF-8/components, directory nodes, packages/roots, JSON/YAML/source nodes/depth/edges | Exact supported boundary accepted with closed fixtures; one-over rejected before oversized allocation. Use multibyte and overflow-sized declared values. |
| Cancellation/deadline/stale generation between capture, validation, materialization and launch | Supervisor prevents launch/promotion. Pure plan success is not authorization and cannot release the snapshot or SDK. |

For no-reopening evidence, hosted instrumentation should deny original/cache
access after capture and record attempted opens, while allowing only the sealed
staged tree and matching SDK. Replacing original files with distinct sentinels
alone is weaker evidence: the test must also detect attempted original opens.
Inspect explicit `--packages`, cwd, request and config targets. A successful
compile alone does not establish these properties or process/lease cleanup.

## 11. Bounded implementation and handoff order

Proposed implementation files below are future Next work, not additional files
edited by this assignment. Keep all paths under the existing
`android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/` package:

| Proposed file/seam | Boundary |
| --- | --- |
| `ToolchainDartPackageConfig.kt` | Captured-input/result DTOs, strict config reader, URI matching, layout writer and pure policy; no Android/filesystem access. |
| `ToolchainDartDependencyClosure.kt` | Bounded pubspec/source inspector contracts and production parser adapters, graph closure and unsupported-feature rejection. Missing adapter fails closed. |
| Separately assigned capture coordinator/source addition | Full-tree/no-entry result, shared budgets and batch receipt. Do not change the frozen descriptor API or assume the current file owner approves unrelated edits. |
| Separately assigned SDK view adapter | Borrow validated leased assets and provide verified package/source summaries. Do not edit discovery/signing or treat their identity model as an assets lease. |
| `ToolchainDartPackageConfigTest.kt`, `ToolchainDartDependencyClosureTest.kt` in the matching test package | Deterministic byte fixtures, URI/schema/boundary negatives, real-parser closure fixtures and fake-only orchestration tests labeled separately. |

1. Root assigns the Next capture receipt/coordinator addition separately from
   this pure policy. Preserve the frozen descriptor API and other owners' files.
2. Implement immutable DTOs, strict v2/URI readers, deterministic layout writer,
   and the pure policy in new Next-owned Kotlin files. Reuse snapshot path/file/
   inventory types; keep SDK trust/lease acquisition out of the parser.
3. Implement/review the injected bounded pubspec and real source inspector.
   Until either is available, unsupported input rejects; there is no claim of
   dependency completeness from an orchestration fake or a regex parser.
4. Feed only `Prepared.input` to the materializer. Bind the exact SDK lease and
   explicit staged config through the driver convention above. No Core edit or
   request/capability key is required. Root coordinates the Dart driver owner.
5. Root runs focused hosted unit/parser tests, then actual staged package-import
   and no-original-access integration cases, then the existing Android/OHOS
   regressions and supervisor/SDK cleanup gates. Changes remain unavailable for
   a request when any required binding/parser/closure gate is absent.
6. Root records immutable source revision, workflow run/attempt and per-job
   conclusions in Trellis. Device, signing, installed-extension execution and
   cleanup acceptance stay separate. This document supplies no run ID or green
   result because no validation was run in this assignment.

**Handoff: READY.** The source design is concrete enough to implement the
Next-owned pure boundary. Capture receipts, production parsing/inspection, live
SDK lease wiring, materialization/driver integration and hosted evidence remain
implementation gates, not completed work. Unsupported or unclosed inputs have
one outcome: refuse preparation without reopening anything or launching a child.
