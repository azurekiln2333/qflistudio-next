# Installed capability-manifest decoder proposal

Status: **READY for root API/ownership review, not source implementation**.
This unit proposes a pure Kotlin declaration decoder. It does not discover,
trust, install, activate, register, display or execute a toolchain. A decoded
manifest is not a validated capability document or an available package.

The existing `12-02-cross-app-toolchains` task is authorized and has
`status=in_progress` (`task.json:6`). This assignment owns only this new
research file. Root owns source assignment, Git, publication and hosted gates.
No local build, test, analysis, format, lint, install or validation was run.
No artifact was downloaded, no Git write or CI dispatch was made, and no nested
agent was started. Other workers' source and research remain untouched.

## 1. Immutable authority and source evidence

Worktree aliases used below:

- **Host**: `E:/MyNewProjects/Temp/qflistudio-next-toolchain-host-20261203`.
- **Contract**: `E:/MyNewProjects/Temp/qflistudio-next-toolchain-contract-20261202`.
- **Core source**: `E:/MyNewProjects/Temp/qflistudio-core-toolchains-20261203`.
- **Task**: `.trellis/tasks/12-02-cross-app-toolchains/` in Next.
- **Kotlin**: `android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/`.
- **JUnit**: `android/app/src/test/kotlin/com/azurekiln/qflistudio/toolchain/`.

| Authority / source | Immutable revision and evidence | Consequence |
| --- | --- | --- |
| Host parser | `546585cd5322d8a0c91334b25cd809505b249e7f`; `Kotlin/ToolchainStrictJson.kt` blob `05cd54147f7784f867f2ee92c3345c3abc2e6088` | Consume its internal values; do not introduce another JSON parser. |
| Frozen contract | A5 `67b384e0be946af43796852ceb920f15ee0b5c42`; `Task/design.md` blob `40c81bc0e2da3c9339ecaab8c0069627d92c637a` | Sections 3, 4, 4.1 and 4.2 define declaration shapes and ceilings. |
| A5 receipt | Contract `Task/research/amendment5-review-receipt.md:31-70`; `design.md:5-25` | A5 changes request/echoed-lease package grammar, not manifest schemas, tokens or canonical JSON. |
| Core capability codec | Core source `111b7398333bae71bf8376759acb3dd7033368c9`; `lib/interop/interop_capabilities.dart` blob `67825f688f1d397e3a4e37a4b9b5fd81dc066c43` | Semantic/canonical authority, not a Kotlin callable or a hosted acceptance receipt. |
| Core canonical writer | Same Core revision; `lib/interop/src/capability_canonical_json.dart` blob `2ae8515f1aa56edda642143bd86485f7c5c159ac` | No replacement canonicalizer belongs to this unit. |

The contract worktree advanced during reading to
`dd4d6272c40020d8623ab666c68320793885a463`. Read-only Git comparison showed no
change from exact A5 to its `design.md`, `implement.md` or A5 review receipt.
This proposal cites A5, not that moving worktree HEAD. Core's canonical `main`
checkout at `06d9800e6f42a56c0103599e39118ef10ca881d5` does not contain these
new codec files; the explicitly identified Core worktree supplies the source
reference. This is not a claim that the Core candidate is merged or green.

Additional source seams:

- `ToolchainStrictJson.kt:10-34` owns detached, unmodifiable object/array values
  and immutable string, `Long`, boolean and null values.
- `ToolchainStrictJson.kt:37-65,76-116,161-174,292-317` owns caller byte/depth/node
  limits, strict UTF-8/BOM handling, decoded-key rejection and integer syntax.
- `ToolchainPackageSnapshot.kt:8-27,120-124` owns installed identity and the
  existing 32 MiB raw-manifest ceiling. It does not establish schema validity.
- `AndroidToolchainPackageSource.kt:106-189` hashes one bounded raw manifest
  across installed APKs. It does not return the manifest bytes or parse them.
  Acquisition plumbing is a later owner unit, not an edit hidden in this plan.
- Core `interop_capabilities.dart:99-173,186-199` decodes the complete document,
  canonicalizes it, applies the 16 KiB canonical limit, checks catalog primary
  language, exposes isolated profiles, and computes canonical SHA-256.
- Core `interop_capabilities.dart:348-385` uses capability command objects
  `{file,kind}`. Installed manifest and metadata instead map names to basename
  strings (`design.md:404-405,424-425`); compare projections, not raw shapes.
- Core `capability_canonical_json.dart:11-71,74-130` owns recursive scalar-key
  sorting, array order and exact escaping. No generic JSON stringify is equal
  to that contract.

Read policies/specs: both Next worktree `AGENTS.md` files, Core source
`AGENTS.md`, Host `.trellis/workflow.md:363-389`, task PRD/design/implementation
and context manifests, `.trellis/spec/frontend/index.md`, `interop.md`,
`process-lifecycle.md`, and the reuse/cross-layer guides. The frontend type and
quality guides are placeholders, not an additional Kotlin contract.

## 2. Bounded unit and proposed internal API

Choose **AST-to-declaration decoding**, not bytes-to-available-package decoding.
The unit is synchronous and deterministic. It imports no Android API, file or
ZIP reader, clock, environment, process, channel, catalog, network or logger.
There is no injected executable callback, lazy byte supplier or implicit
capability verifier. Proposed names below are not existing Kotlin symbols.

```kotlin
internal object ToolchainInstalledManifestDecoder {
    fun decode(value: ToolchainStrictJsonValue): InstalledManifestDecodeResult
}

internal sealed class InstalledManifestDecodeResult {
    class Decoded internal constructor(
        val manifest: DecodedInstalledManifest,
    ) : InstalledManifestDecodeResult()

    class Rejected internal constructor(
        val reason: InstalledManifestRejection,
        val location: InstalledManifestLocation,
    ) : InstalledManifestDecodeResult()
}
```

`DecodedInstalledManifest` has no `verified`, `available`, `canonicalUtf8`,
`capabilitiesDigest`, `manifestSha256`, selected ABI, installed directory,
certificate, lease or launch method. Its type name deliberately stops at
**Decoded**. It contains declarations only; no constructor accepts a caller's
`valid=true` assertion. Optional values distinguish absent from present: absent
becomes Kotlin null, while an explicit JSON null is a wrong type.

`InstalledManifestRejection` is a closed local enum, proposed groups:
`ROOT_NOT_OBJECT`, `RESOURCE_LIMIT`, `MISSING_KEY`, `UNKNOWN_KEY`, `WRONG_TYPE`,
`UNSUPPORTED_SCHEMA`, `INVALID_VALUE`, `DUPLICATE_IDENTITY`,
`INVALID_REFERENCE`, `LAYOUT_CONFLICT`, `DECLARATION_MISMATCH`.
These are not new wire error codes. Later integration may map a rejected
manifest to existing `manifest_invalid`; it must not map `Decoded` to ready.

`InstalledManifestLocation` contains known field-path segments and array
ordinals only. Do not echo arbitrary JSON keys/values, full manifests, opaque
IDs, exception text or installed paths. Return one deterministic failure in a
fixed schema traversal order, not an unbounded error collection. No partial
model escapes after any failed nested record.

## 3. Immutable model proposal

All types below live in one new model file. Classes with collections have
private constructors and decoder-owned factories. Bound counts before copying;
copy into fresh `ArrayList`/`LinkedHashMap`, then expose
`Collections.unmodifiableList`/`unmodifiableMap`. A Kotlin `List` type or data
class `copy()` alone is not immutability. Child records contain immutable
values only. Keep array order; never sort an array to repair input. No public
mutable byte array is stored or returned.

| Proposed type | Exact declaration members |
| --- | --- |
| `DecodedInstalledManifest` | `schema: Int`, `platform: Android`, `packageName: String`, `languages: List<String>`, `toolchainVersion: String`, `capabilities: DecodedCapabilityDeclaration`, `actions: List<DeclaredAction>`, `commands: Map<String,String>`, `driver: DeclaredDriver`, `nativeFiles: List<DeclaredNativeFile>`, `assets: DeclaredAssets`, `limits: DeclaredToolchainLimits` |
| `DecodedCapabilityDeclaration` | `schema: Int`, `protocol: String`, `revision: Int`, `language: String`, `languages: List<String>`, `android: DeclaredPlatformProfile`, `ohos: DeclaredPlatformProfile`, and the original immutable capability `ObjectValue` as `document` |
| `DeclaredPlatformProfile` | ordered `actions: List<DeclaredActionDescriptor>`, `commands: Map<String,DeclaredCommand>`, `delivery`, `presentation`, `nestedPath: Boolean` |
| `DeclaredActionDescriptor` | `action`, `languages`, opaque `engine`, `mode`, `inputs`, `outputs`; absent-or-present `analysisLevel`, `queryModes`, `stdinPolicy`, `acceptedExtensions`, `commands` |
| `DeclaredCommand` | `file: String`, `kind: Pie` |
| `DeclaredDriver` | `file: String`, `kind: Pie` |
| `DeclaredNativeFile` | `file: String`, `abi: AndroidAbi`, `kind: NativeKind`, `size: Long`, `sha256: String` |
| `DeclaredAssets` | `version: String`, `archives: List<DeclaredAssetArchive>`, `files: List<DeclaredAssetFile>`, `links: List<DeclaredLayoutLink>` |
| `DeclaredAssetArchive` | opaque `id: String`, `assetPath: String`, `abi: AssetAbi`, `size: Long`, `sha256: String` |
| `DeclaredAssetFile` | `path: String`, `size: Long`, `sha256: String`, `abi: AssetAbi`, `source: DeclaredAssetSource` |
| `DeclaredAssetSource.Direct` | `assetPath: String` only |
| `DeclaredAssetSource.ArchiveEntry` | opaque `archive: String`, `entry: String` only |
| `DeclaredLayoutLink` | `path: String`, `nativeFile: String`, `abi: AssetAbi`, subject to the common-link review decision below |
| `DeclaredToolchainLimits` | ten named `Long` fields from section 5 below; no absent/defaulted limit |

`AndroidAbi={ARM64_V8A,X86_64}` maps exactly to `arm64-v8a`/`x86_64`.
`AssetAbi` adds `COMMON` for `common`. `NativeKind={PIE,SHARED,DATA}`.
`DeclaredAction`, mode, delivery, presentation, analysis level, query mode and
stdin policy use closed internal enums with exact wire spellings from §3.
No case-insensitive enum conversion, fallback enum or `UNKNOWN` value is used.
Counts can be exposed as `Int` only after bounds checks. All sizes and limit
arithmetic stay `Long`, including the inclusive 2147483648 endpoint.

The retained `document` is a semantic source tree, not original JSON spelling,
canonical bytes, or proof of duplicate-free acquisition. Keeping it avoids
rebuilding a capability document from an Android-only projection and losing
OHOS or absent-vs-empty fields. There is no serialization method in this unit.

## 4. Syntax ingress, exact keys and duplicates

### 4.1 Reuse the parser; do not recreate lost evidence

A later byte-ingress owner must pass the **same complete acquired byte image**
through `ToolchainStrictJson.parse`. Proposed fixed ingress settings are:

```kotlin
ToolchainStrictJsonLimits(
    maxBytes = 33_554_432,
    maxDepth = 64,
    maxNodes = 1_048_576,
    rejectNul = true,
)
```

Reuse `TOOLCHAIN_MANIFEST_MAX_BYTES` as the byte authority rather than adding a
second competing constant. The node ceiling is a proposed in-process resource
budget, not a new signed-manifest field or a changed contract count. A valid
100000-row archived-file inventory needs 800000 value nodes; the 4096 native
and 4096 link rows add 24576 and 16384. The remaining root/archive/profile
structure fits within this budget under the capability's 16 KiB canonical cap.
Root must approve that resource policy and require hosted boundary fixtures.

`decode(value)` also checks a bounded iterative traversal (64 value levels,
1048576 value nodes, valid scalar strings, no decoded NUL), so manually
constructed internal values cannot bypass these declaration resource rules.
This traversal does not recreate JSON spelling, the raw-byte ceiling or erased
duplicate keys. Those facts belong to the parser/acquisition stage. Strings
must not be encoded with a replacement-character UTF-8 fallback.

Only parser success from the bounded original bytes may enter the future
production path. Do not first call `JSONObject`, `jsonDecode`, stringify a map,
coerce numbers or collapse member lists. `ObjectValue` copies a map; it cannot
recover duplicate keys that an earlier map conversion already discarded.
`ToolchainStrictJson` already rejects decoded duplicates at every depth,
including `"a"` versus `"\u0061"`. The decoder must not claim it detects those
original duplicates a second time. Float/exponent/overflow/BOM/malformed UTF-8
rejection also stays with that syntax boundary.

### 4.2 Closed object key sets

Require all listed keys and reject every other key at these objects:

| Object | Exact keys |
| --- | --- |
| Installed manifest | `schema,platform,packageName,languages,toolchainVersion,capabilities,actions,commands,driver,nativeFiles,assets,limits` |
| Driver | `file,kind` |
| Native row | `file,abi,kind,size,sha256` |
| Assets | `version,archives,files,links` |
| Archive row | `id,assetPath,abi,size,sha256` |
| File row | `path,size,sha256,abi,source` |
| Link row | `path,nativeFile,abi` |
| Direct source | `assetPath` |
| Archived source | `archive,entry` |
| Limits | exactly the ten names in section 5 |
| Capability root | `schema,protocol,revision,language,languages,platforms` |
| Capability platforms | `android,ohos` |
| Each platform profile | `actions,commands,delivery,presentation,nestedPath` |
| Capability command value | `file,kind` |

Action objects require `action,languages,engine,mode,inputs,outputs`; their only
optional keys are `analysisLevel,queryModes,stdinPolicy,acceptedExtensions,commands`.
No `extensions`, `capabilitiesVersion`, `platformProfiles`, `verified` or new
alias is accepted. An object containing both source alternatives is invalid.
The two command maps are dynamic-name maps, not fixed-key records; each decoded
name must satisfy the public-command grammar before its value is read.

### 4.3 Semantic identities are separate from JSON keys

Use decoded, case-sensitive equality with no trimming, Unicode normalization,
case folding, percent decoding or suffix insertion. Reject duplicates before
building any indexed projection:

- root/action languages, root actions, profile action names, inputs/outputs,
  optional extensions, action command names and query modes;
- native `(abi,file)`, archive `id`, and archive source identities;
- destination `(abi,path)` across files **and** links; then check each complete
  common-plus-ABI layout for equal paths and file/directory prefix conflicts.

Different ABI-only destinations may coincide. A common destination must not
collide with either ABI. Detect prefixes by path components, not naive text
prefixes (`a` conflicts with `a/b`, not with `ab`). Reject ambiguity rather than
keeping first/last rows. Exact opaque archive IDs are lookup keys only; an ID
such as `../x`, `A:B`, `/`, backslash or quote does not become a path.

## 5. Ranges, lexical rules and declaration-level checks

The frozen tables are `design.md:413-450,452-484,486-508` at A5.
Check every `IntegerValue.value` before conversion, addition, allocation or
indexing. There are no numeric strings, booleans-as-integers, rounded doubles,
implicit defaults, clamp-to-host repairs or truncation.

| Mandatory limit | Inclusive accepted range |
| --- | --- |
| `assetBytes` | 0..2147483648 |
| `assetFiles` | 0..100000 |
| `stdinBytes` | 0..1048576 |
| `argvCount` | 0..64 |
| `argvBytes` | 0..16384 |
| `timeoutMs` | 1000..120000 |
| `eventLineBytes` | 1024..65536 |
| `retainedOutputBytes` | 1024..131072 |
| `artifactBytes` | 0..33554432 |
| `artifactFiles` | 0..64 |

These DTOs store the smaller declaration unchanged. A package value above the
host ceiling is invalid, not silently reduced. Runtime effective budgets remain
`min(package,host)` outside this unit. The per-argument 4096 UTF-8-byte/no-NUL
rule applies to actual request arguments, not an invented eleventh limit.

Other declaration checks:

1. `schema=1`, `platform="android"`, driver exactly
   `{file:"libqfli_toolchain.so",kind:"pie"}`. `toolchainVersion` uses printable
   ASCII U+0020..U+007E, 1..128 decoded bytes. Asset version uses fullmatch
   `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`. Metadata equality is deferred.
2. Root actions: 0..7 unique known action names in declared order. Root commands:
   0..128 public names mapping to native-basename **strings**. Names fullmatch
   `[a-z][a-z0-9+._-]{0,47}`; basenames fullmatch
   `lib[A-Za-z0-9][A-Za-z0-9+._-]{0,119}\.so`. Use whole decoded-string matches,
   never a search or a permissive end-anchor match accepting a trailing LF.
3. Native inventory: 1..4096 total rows, only two Android ABIs, three known kinds,
   size 1..2147483648, SHA-256 fullmatch `[0-9a-f]{64}`. Require both ABI driver
   records to be `pie`. Every advertised root command must resolve to `pie` in
   **both** inventories, not just a selected device ABI. Equal SHA or a `.so`
   basename is a declaration, not ELF/kind proof. Do not reuse the existing
   `isSha256()` helper: `ToolchainPackageSnapshot.kt:105-106,120` accepts uppercase
   digest spelling, while this schema requires lowercase without normalization.
4. Assets: present arrays, archives 0..32, files 0..100000, links 0..4096.
   File sizes are nonnegative `Long`; sum decoded regular-file sizes separately
   for `common+arm64-v8a` and `common+x86_64` and compare against declared
   `assetBytes`, using `next <= limit - total` before addition. Compare regular
   file counts against `assetFiles`; links have their separate 4096 ceiling.
   Native bytes are not private decoded asset bytes. Do not sum mutually
   exclusive ABI layouts into one selected-layout budget.
5. Every path, ZIP entry and APK source path is lexical, 1..240 strict UTF-8
   bytes, relative with `/`, no leading slash/drive, NUL, C0/DEL controls,
   backslash, empty component, `.` or `..`. APK asset paths must be children of
   `qfli-toolchain/`. Do not normalize bad paths into good ones or resolve them
   against the PC filesystem. Do not reuse `ToolchainProjectSnapshotPath` as-is:
   its project-only 64-component and blanket-colon bans are not stated for
   §4.1 asset paths. No new asset component cap is proposed.
6. Archive IDs require decoded fullmatch `[\x21-\x7e]{1,64}`, including allowed
   slash, backslash, colon and quote as opaque characters. Archived sources
   reference an exact declared ID and a valid entry; no unknown ID, fallback
   archive or ID-derived filename is allowed. Check declaration ABI
   compatibility: an ABI-specific archive cannot supply a common/other-ABI row;
   a common archive can supply an applicable declared layout. A link references
   an inventoried native basename in each layout in which it materializes.
   It never references another layout link or a private/absolute target path.
7. Capability root languages must be 1..16 unique strings including primary
   language. Manifest languages equal that list **in order**. Manifest action
   names equal Android descriptor names **in order**; manifest command map
   equals Android profile `name -> command.file`, with every command kind `pie`.
   Never require Android and OHOS action/profile equality or merge them.

### Capability declaration projection, not a second canonical codec

Decode the entire dual profile before exposing any projection. Apply the closed
key/type/enum rules above and Core's current declaration rules as a reviewable
Kotlin read projection: `schema=1`, `protocol="qfli-toolchain/1"`, revision
1..2147483647; profile actions 0..7, commands 0..128; unique action-language
subset; opaque engine fullmatch `[\x21-\x7e]{1,64}` after escape decoding;
unique type-token inputs
1..16 and outputs 0..16, matching `[a-z][a-z0-9-]{0,47}`. No unknown OHOS field
is ignored simply because Android is the consumer.

Follow `interop_capabilities.dart:388-539` for action/mode compatibility:
compile/artifact; run/source-interpreter, vm or native-shared-object;
analyze/diagnostics; validate or format/document; query/project-engine;
preview/document-preview. `analyze` requires syntax/semantic `analysisLevel`.
A known `analysisLevel` on another action is not newly forbidden by this unit.
Only query accepts required, nonempty, unique `queryModes` from
`statement,script`, preserving order. Optional stdin policy is exactly one of
`request-only`, `request-preferred-project-input-file-fallback`,
`project-input-file`, or `none`; absence is not defaulted. Optional extension
suffixes match `\.[a-z0-9][a-z0-9+_-]*`; optional command names must reference that profile's
commands. Present-empty optional arrays stay distinct from absent arrays.
Use Core's existing optional-array upper budget 16384 for those two fields
(`interop_capabilities.dart:494-526`), not an invented 16-item extension cap.

An empty action/command profile requires `delivery=none,nestedPath=false`.
Otherwise Android delivery is `jsonl`, OHOS delivery is `final`; presentation
is caller/receiver. No language-based action inference belongs here.

**Deferred to Core, even after this projection succeeds:** catalog primary
language validity, Unicode-scalar sorted root language order, canonical JSON
bytes, canonical 16 KiB size and canonical SHA-256. Do not introduce a Kotlin
UTF-16 sort or serialize/reparse workaround to claim these checks. A full valid
capability result requires the real Core codec on the complete document. Any
Core rejection invalidates the entire manifest; Kotlin declaration success
never authorizes partial Android use.

## 6. Canonical and installed-identity gates stay outside this unit

The inspected sources provide Dart/ArkTS codecs, not a callable Kotlin codec.
No production bridge for invoking Core on this Kotlin AST has been assigned.
That is an explicit integration gate, not permission to invent one here.

Proposed later flow:

```text
fixed installed byte image + installed snapshot
  -> existing strict JSON syntax parser
  -> proposed declaration decoder (this bounded unit)
  -> root-assigned Core capability validation/canonical identity handoff
  -> installed metadata/catalog/snapshot agreement
  -> actual two-ABI/native/asset verification and asset lease
  -> separate availability and activation owners
```

Root/Core must select a byte-preserving handoff for the **same embedded complete
capability value** before integration. This proposal adds no AST serializer,
canonical writer, capability byte-slice parser, channel or pretend verifier
callback. An independently supplied capabilities asset/digest or projection is
not evidence of equality with the embedded value. Core's actual
`ToolchainCapabilities.decode` accepts UTF-8 bytes and returns canonical bytes
and digest; use that fact when designing the later handoff, rather than calling
an invented Kotlin API. The decoder remains disconnected until the binding is
specified and hosted parity/equality cases pass.

Keep raw and canonical identities distinct:

- Installed snapshot hash is SHA-256 of exact **raw installed manifest bytes**
  (`design.md:530-538`). Do not hash a reserialized AST for it.
- Capability identity is SHA-256 of Core's exact canonical complete capability
  bytes (`design.md:154-176`). Raw capability spelling or an Android-only profile
  is not that identity.
- A5's 3..223-byte decoded request/accepted-lease package grammar is not a
  substitute for §4's exact catalog/installed package equality. This unit keeps
  the nonempty decoded package string without retargeting or claiming identity;
  the identity owner must compare it to its selected trusted installed package.
- The seven required metadata strings, their 16 KiB each/32 KiB aggregate bounds,
  metadata canonical actions/commands, version/assets-version and manifest-path
  equality are a later metadata reader's work. No PackageManager is introduced.

## 7. Text interpretations requiring root disposition

The proposal makes these concrete implementation choices, but they are **review
gates**, not claims that A5 supplies additional numeric bounds or an amended
schema. Root resolves them before source assignment; obtain contract-owner
clarification instead of silently tightening a producer's accepted document.

1. `Archive.size` has no explicit positive lower bound or separate compressed
   byte ceiling in §4.1. Proposed decoder accepts 0..Long.MAX_VALUE declaration
   values and checks arithmetic before use; it does not invent a 2 GiB ZIP cap.
   Actual empty/non-ZIP members fail the later archive verifier. File size is
   nonnegative and selected-layout sums are bounded as above.
2. Proposed common layout links are legal only when their `nativeFile` resolves
   in both native inventories, one target per materialized layout. §4.1 describes
   common-plus-ABI collision checks but does not separately enumerate Link.abi.
   Root confirms this interpretation or requests an explicit contract decision;
   do not quietly reject all common links or permit a dangling common target.
3. Archive IDs and archive APK paths are unique. Reusing one direct APK source
   or `(archive ID,entry)` for multiple destinations is proposed to be allowed
   only with identical declared byte size/hash and compatible ABI scope; a path
   cannot ambiguously be an archive and a direct regular source. This treats
   “unambiguous identity” as consistency, not a blanket no-reuse rule absent
   from §4.1. Root confirms that policy before implementation.
4. The value/depth/node budgets and control/drive checks above are host resource
   and lexical policy proposals. They must not be used to claim physical source
   regularity, ELF absence, ownership or ZIP safety. No asset component cap,
   compressed-size cap or extra manifest field is added by implication.

## 8. Proposed file ownership and non-owned work

| Owner / unit | Exact proposed scope | Gate |
| --- | --- | --- |
| This assignment | `Task/research/installed-manifest-decoder-plan.md` only | Research file handoff; no source permission. |
| Future Next pure-decoder worker, only after root assignment | New `Kotlin/ToolchainInstalledManifest.kt` and `Kotlin/ToolchainInstalledManifestDecoder.kt` | API/model/key/interpretation review above. No existing source edit. |
| Same future worker | New `JUnit/ToolchainInstalledManifestDecoderTest.kt` | Hosted-only fixtures; no local execution. |
| Existing parser owner | Existing `Kotlin/ToolchainStrictJson.kt` and `JUnit/ToolchainStrictJsonTest.kt` | Reuse unchanged. Any missing source-byte/canonical handoff support is a separately assigned unit. |
| Core owner | Shared codec/catalog/canonical writer and their actual API/export decisions | No Core edit, ported canonicalizer or hand-maintained catalog in this unit. |
| Separate Next acquisition/integration owners | PackageManager metadata, installed-byte acquisition and snapshot binding, Core handoff, catalog agreement | No edits to discovery, signer, snapshot or Android package-source files here. |
| Separate native/assets owners | APK/ELF/hash/type proofs, ZIP members, no-follow extraction, layout links, staging, promotion, leases | A declaration's size/hash/kind does not satisfy these gates. |
| Root | Task records/manifests, Git/PR/push, workflow changes and hosted execution | This worker neither stages nor commits the new research file. |

No edits to `MainActivity.kt`, Android manifest/queries, `lib/`, `ohos/`, C++,
Gradle, workflows, catalog, command registry/PATH, preview, PM discovery, UI or
activation. Existing snapshot and Dart package-config work remains independent.
No adoption of the unapproved canonical ZIP adapter, HTTP proof or preserved
acquisition proposals is implied.

## 9. Hosted review/acceptance proposal and remaining gate

These are future test requirements, **not executed results**:

- Complete valid empty-profile and populated universal declarations decode with
  detached immutable lists/maps and preserved array/optional-field order.
  Mutating parser constructor inputs or casting model collections cannot mutate
  returned state. Explicit JSON null never becomes optional absence.
- Missing/unknown/wrong-type keys fail at every record and both profile depths;
  capability `{file,kind}` and installed string command-map shapes are not
  interchanged. Test all action/mode/query/stdin/profile rules, including a bad
  OHOS profile invalidating the complete manifest.
- Parser-to-decoder fixtures reject nested escaped-equivalent object keys before
  map conversion. Decoder fixtures reject duplicate semantic identities and all
  unknown/duplicate array values without first/last-wins behavior.
- All ten limit endpoints and one above/below pass or reject correctly; retain
  2147483648 without Int overflow. Cover exact raw 32 MiB and one byte above at
  ingress, UTF-8/depth/node edges, lowercase digests and trailing-LF grammar
  failures. Test 100000 files, both ABI layouts and the proposed node budget.
- Missing second driver/command PIE, shared/data command targets, duplicate
  `(abi,file)`, unknown archive references and ABI-incompatible references fail.
  Common-versus-ABI conflicts and file/link prefixes fail; equal destinations
  in disjoint ABI layouts pass. Opaque punctuation IDs remain exact identities
  and never affect a path. Test each root-approved section 7 interpretation.
- A Core canonical-boundary follow-up must cover the frozen normative vectors,
  Unicode scalar versus UTF-16 order, exact canonical bytes/digest, full dual
  profile preservation and 16384/16385 canonical bytes. Primitive canonical
  vectors are not complete capability documents. No test stub is production
  capability approval, and no canonical test is claimed by this decoder unit.
- Integration follow-up must prove same-acquired-image raw hash binding,
  metadata/profile/manifest agreement, trusted identity and actual payload
  verification separately. No decoder test proves activation, foreign native
  execution, cancellation, device behavior, release signing or availability.

Root may later use the existing hosted workflow
`.github/workflows/android-toolchain-host-check.yml:21-37,145-197` for its
`pull_request` trigger and toolchain-package JUnit execution/nonzero-case gate.
This document changes no workflow and dispatches no run. Future evidence must
record exact implementation/Core revisions, PR head, run ID/attempt and job
conclusions; no run ID is invented here.

**Remaining gate:** w6D:p1 approves this pure declaration/model boundary,
resolves section 7, assigns source ownership, and coordinates a real Core
same-document canonical-validation handoff. Only then may a new source unit
start. Root owns commit/push and GitHub-hosted execution. This proposal is ready
for that review, not ready for activation.
