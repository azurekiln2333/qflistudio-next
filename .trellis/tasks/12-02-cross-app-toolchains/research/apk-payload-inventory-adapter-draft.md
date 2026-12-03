# Research: APK payload inventory CLI adapter draft

- Query: Adapt the accepted release-owned signature classifier to frozen `apk-entry-inventory/1` without inventing a private Python API, losing regular members, or treating ZIP directories and links as payload files.
- Scope: mixed; exact release source/CI, frozen Next record contract, ZIP format/API references, and explicit proposed adapter policy.
- Date: 2026-12-03
- Status: READY for owner review. The classifier receipt is accepted as a reviewed implementation input. This adapter and its ZIP policy are unadopted proposals; no frozen schema or runtime eligibility changes here.
- Frozen authority: Next `2ceb001003b4185b01544242116bb7fb0d07e1e4`.

## Findings

### 1. Accepted classifier receipt and evidence boundary

Read-only GitHub API observations on December 3:

| Evidence | Exact identity / conclusion |
| --- | --- |
| Repository | `azurekiln2333/qflistudio-release`, numeric ID `1479726844`, private visibility, default branch `main` |
| PR #3 | Merged at `2026-12-03T05:40:02Z`; head `cb00cf1d1fb2e5e3b5f0d34662ba454d369d6fad`; merge/current-main `3ae0f5b7648df0f3585cbdbb6fb2243b135383d2` |
| PR Check | Run `47042094440`, attempt 1, exact PR head above, completed/success |
| Merged-main Check | Run `47044240514`, attempt 1, push, exact merge SHA above, completed/success |
| Main jobs | `lint-and-tests` ID `144039941202`, `acquisition-smoke` ID `144039941231`, `sdk-tools` ID `144039941351`; all success |
| Python source | `scripts/android_signing.py`, Git blob `e67af3ffe94ace80e3a53cfe587f4355929f9ec0`, 32241 bytes |
| Java source | `scripts/VerifiedJarMetadata.java`, Git blob `9303eae8579e2c4beab91a93c64c49a9612d5e15`, 7273 bytes |

The acquisition-smoke job log reports OpenJDK `17.0.21.1`. It reports success
for `valid-v1`, `lower-mixed`, `lowercase`, `ignored-uppercase`, and `combined`.
At `2026-12-03T05:55:03Z` it reports the metadata regression passed using real
build-tools `35.0.0`, SDK-23 v1 verification and ephemeral runner-owned keys.
This is classifier execution evidence, not an Android device or Next adapter gate.

Source-backed file map at release `3ae0f5b7648df0f3585cbdbb6fb2243b135383d2`:

| File:line | Relevant behavior |
| --- | --- |
| `scripts/VerifiedJarMetadata.java:40` | ApkVerifier verifies exactly API 23 and requires verified/error-free v1 results. |
| `scripts/VerifiedJarMetadata.java:49` | Uses `getV1SchemeSigners()` separately from `getV1SchemeIgnoredSigners()`. |
| `scripts/VerifiedJarMetadata.java:73` | Used records carry exact SF/block member names and SHA-256 of the used signer's DER certificate. Ignored records carry names only and stay payload. |
| `scripts/android_signing.py:88` | Validates closed helper records, exact member membership, no used/ignored overlap and no duplicate names. |
| `scripts/android_signing.py:132` | Used certificate digests must be unique and exactly equal the same APK's independently obtained API-23 apksigner current signer set. Filename shape alone does not authorize exclusion. |
| `scripts/android_signing.py:148` | Inventory iterates all `ZipInfo` members, including explicit directory entries. It emits `{name,size,sha256}` for every non-excluded entry and sorts by `(name,size,sha256)`. |
| `scripts/android_signing.py:299` | Java source launcher uses the sibling Java file and fixed SDK `build-tools/35.0.0/lib/apksigner.jar`; inconsistent SDK roots and a missing/aliased JAR fail. |
| `scripts/android_signing.py:520`, `:536`, `:625` | Supported public integration boundary is CLI `inventory` / `compare-inventory`. No Python import/private helper ABI is promised. |
| `scripts/check-android-metadata.sh:430` | Real same-name changed-byte negatives run for lowercase and mixed-case signature-looking pairs, requiring payload mismatch rather than signature failure. |
| `scripts/check-android-metadata.sh:475` | Creates a genuine detached PKCS#7 block for an SF without Signature-Version; real verifier reports that exact pair ignored. Added/removed and combined cases are exercised. |
| `tests/test_android_signing.py:614` | Mocked-verifier tests also mutate same-name ignored SF bytes. A real re-signed ignored-pair same-name mutation is not established by the current smoke. |
| `.github/workflows/check.yml:107`, `:112` | Runs the metadata smoke. Retained evidence contains signing/provenance/fixture JSON; individual metadata fixture files are cleaned by the smoke trap. Do not claim archived per-case helper outputs. |

### 2. CLI-only caller contract

Provision both source files from the same exact release revision. Keep them
adjacent. Set `ANDROID_HOME` and `ANDROID_SDK_ROOT` to the same resolved SDK
root. Require the regular, non-symlink JAR at the exact build-tools `35.0.0`
path, and prepend that build-tools directory to PATH so the CLI's `apksigner`
command resolves to the same tool distribution. Pin the hosted JDK/Python
environment in the eventual Next implementation receipt.

The owner-accepted public calls are:

```text
python3 <release>/scripts/android_signing.py inventory --apk <candidate.apk> --output <candidate.raw.json>
python3 <release>/scripts/android_signing.py inventory --apk <test.apk> --output <test.raw.json>
python3 <release>/scripts/android_signing.py compare-inventory --before <candidate.raw.json> --after <test.apk> --output <comparison.raw.json>
```

Use argument arrays, run-private new output paths, a bounded subprocess and
checked exit status. `inventory` / `compare-inventory` return 0 on success and
1 on SigningError; argument parsing errors are also failure. Do not consume a
stale output after failure. The source does not promise to remove a preexisting
destination on every failure. There is no `--path`, `--regular-only`,
`--exclude`, or `apk-entry-inventory/1` output option. Do not import
`payload_inventory` or call private Python/Java methods as a shared API.

The two `inventory` calls are the required inputs to the proposed adapter.
`compare-inventory` compares the raw representation, including directories;
it is an optional stricter release check, not a replacement for canonical
regular-file comparison. If only valid empty structural directory rows differ,
the adapted payload arrays can be equal while this raw comparator fails.
An adapter caller must choose and record that stricter directory-preservation
policy explicitly; it cannot reinterpret CLI failure as success.

Do not use `--aligned-intermediate` for the candidate or final re-signed APK.
That switch is limited to the existing post-zipalign/pre-resign check, where an
old v2/v3 signing block can be invalidated but the original v1 envelope is still
authenticated. The actual candidate/final signed APK requires ordinary whole
verification in addition to the classifier's API-23 proof. An unsigned candidate
is accepted only under the frozen explicit unsigned profile, with no asserted
signer identity; that is not a signature-verification success.

### 3. Frozen target representation

Next's frozen `design.md:1525` imports the release-gate contract/schema.
`release-gate/next-gate-contract-draft.md:284` defines a canonical array of
`{path,size,sha256}` covering every non-signature regular APK member. Lines
216-220 specify strict UTF-8 canonical JSON, recursive key sorting, no Unicode
normalization, shortest decimal integers and no final LF. Lines 239-245 require
canonical relative paths and path-sorted inventories.

`release-gate/next-gate-records.schema.json:314` keeps algorithm
`apk-entry-inventory/1` and its existing digest/evidence fields. This draft adds
no record keys and changes no APK/native binary inventory schema. Zero-byte
regular files remain entries with size 0; explicit directories are not regular
files. The `$defs/file` nonempty minimum applies to the serialized evidence
file descriptor, not a rule to silently remove empty APK files.

### 4. Proposed independent ZIP scan policy

The following is an explicit admission profile for the new Next adapter. It
has not passed a real-APK compatibility gate. ZIP format facts explain the
chosen checks; the numeric allowlists are proposed policy, not claims that the
frozen contract or release CLI already enforces them.

The scanner reads the actual immutable APK, including raw central-directory
and local-header names. A high-level `ZipInfo.filename` alone is insufficient:
library filename decoding/truncation must not erase an invalid raw name before
validation. The scanner never extracts members to the host filesystem.

| Property | Proposed exact admission rule |
| --- | --- |
| Container | Single-disk ordinary ZIP only; reject ZIP64 records/sentinels, split disks, offsets outside the APK, malformed/truncated EOCD/CD/local headers, shared local-header offsets, overlapping compressed-member spans, and conflicting local/central records. Bound count below the ZIP64 sentinel and all reads/decompression by reviewed host limits. Existing APK schema maximum remains 2147483648 bytes; any additional decoded-size/resource cap belongs in the reviewed implementation profile. |
| Compression | Only method 0 (STORED) or 8 (DEFLATED), including empty directory streams. Require a complete stream, actual decoded byte count equal central size, and CRC equality. STORED compressed size equals decoded size. Reject trailing compressed garbage or a stream extending outside the indexed entry. |
| General-purpose flags | Only bits 1, 2, 3 and 11 may be set: mask `0x080e`. Bits 1/2 are allowed only for DEFLATED. Bit 3 permits a valid data descriptor; bit 11 means UTF-8 names. Reject encryption/strong-encryption, patched data, masking and every other/reserved bit. Local and central flags/method must agree. |
| Data descriptor | If bit 3 is clear, local CRC/sizes equal central values. If set, local CRC/sizes are zero or equal the eventual central values; require exactly one matching non-ZIP64 12-byte descriptor, or 16-byte descriptor with the standard signature, in bounds after compressed data. Reject ambiguous parsing. |
| Raw name / decoding | Local and central raw name bytes must be identical. Bit 11 set: decode strict UTF-8 without replacement, reject surrogate/non-scalar encodings. Bit 11 clear: admit ASCII bytes only so Python's legacy decoding and Java's UTF-8 interpretation cannot disagree. Do not repair names or select a fallback codec. |
| Canonical regular name | Nonempty, at most 240 UTF-8 bytes, no NUL, U+0000..U+001F/U+007F, slash prefix, colon, backslash, empty/dot/dot-dot segment, or trailing slash. No URI decoding, slash collapse, trimming, case folding or Unicode normalization. Literal percent and valid non-ASCII under UTF-8 remain unchanged. |
| Creator / external mode | Admit creator-system IDs 0 (DOS) and 3 (Unix) only for this initial profile. For either, inspect any high-word POSIX-style mode conservatively: only absent type (`mode & 0170000 == 0`), regular (`0100000`) or directory (`0040000`) is admitted. Permission-only modes are allowed. Reject other types and setuid/setgid/sticky bits `07000`. Do not treat mode zero as proof of a link or require every regular entry to carry S_IFREG. |
| DOS attributes | In the low word, allow only `0x01`, `0x02`, `0x04`, `0x10`, `0x20`; reject volume-label and unknown bits. A set directory bit must agree with a trailing slash. If POSIX type is regular, a slash or DOS directory marker is a conflict. POSIX directory type requires a trailing slash. Permission-only/zero modes may use the suffix to distinguish ordinary files from explicit directories. |
| Explicit directory | Its name has exactly one final `/`; validate its nonempty stem by the same canonical-name rule and require the complete slash-terminated name also fit 240 UTF-8 bytes. Require decoded size 0, CRC 0, no decoded data and SHA-256 of empty bytes. Directory mode/DOS/suffix evidence cannot conflict. Empty DEFLATED streams can have nonzero compressed size; compressed size alone is not the emptiness test. |
| Path tree | Reject exact raw/decoded duplicate names; a regular file `a` conflicting with explicit `a/` or any descendant `a/b`; duplicate directory stems; and any file used as a parent. Explicit `a/` plus `a/b` is valid. Implicit parents are structural. Case-sensitive distinct names stay distinct; no filesystem extraction or Unicode/case alias merging occurs. |
| Extra fields | Bound every field by its header and entry interval. Initial recognized IDs: timestamp `0x5455`, Unix UID/GID `0x7875`, NTFS timestamps `0x000a`, zero-length JAR marker `0xcafe`, Android alignment `0xd935`, and Unicode path `0x7075` under the exact rules below. Duplicates or conflicts fail. Reject ZIP64, link/type-bearing Unix extensions, encryption extensions, and unknown nonzero IDs in this initial profile. |
| Alignment compatibility | Local extras need not equal central extras. Permit an all-zero local-extra padding remainder, including a 1-3-byte remainder that is not a complete TLV, as used by zipalign. For `0xd935`, require its bounded alignment record, positive power-of-two alignment and zero padding; it grants no filename/type authority. Never reject legitimate alignment merely because the local-extra byte sequence differs after signing. |
| APK signing block | Recognize the bounded block immediately before CD independently from ZIP entries. It is not a member to rename/hash as payload and is not an excuse to ignore an entry. Validate its structure and leave cryptographic authentication to the ordinary APK verifier. Other unexplained overlapping/aliased structures fail. |

Apply name/type/path checks to every entry BEFORE signature exclusions, including
entries the trusted classifier later excludes. A symlink-shaped SF file is not
admitted merely because its bytes participate in a signature. A path with an
explicit directory cannot hide nonempty bytes. Ignoring directory rows is safe
only after these checks; using `is_dir()` or `name.endswith('/')` alone is not.

The mode policy intentionally accepts absent file-type bits and permissions-only
attributes because ZIP producers need not write S_IFREG. The profile retains
ordinary STORED/DEFLATED payload, data descriptors, ASCII without UTF-8 flag,
UTF-8 names, and Android alignment. Admission of another creator/extra-field
profile requires review and a hosted corpus case, not silent reinterpretation.

Proposed exact extra-field payload checks (length excludes the four-byte TLV
header; these constraints deliberately narrow the general ZIP extension formats):

- `0x5455`: first byte is a flags value containing only bits 0-2. In the local header, require exactly one four-byte timestamp for each set flag, in modification/access/creation order. In the central header, require only the modification timestamp when bit 0 is set: payload length is 1 or 5. Timestamp values do not change member identity/type.
- `0x7875`: version byte exactly 1; a one-byte UID size in 1..8 followed by that many UID bytes, then a one-byte GID size in 1..8 and exactly those GID bytes. No remaining payload. UID/GID values are informational and confer no execution or filesystem permission.
- `0x000a`: exactly 32 payload bytes: four zero reserved bytes, one little-endian tag `0x0001`, size 24, and three eight-byte timestamp values. No additional tags or bytes.
- `0xcafe`: zero-length payload only.
- `0x7075`: version exactly 1, CRC32 exactly matching the raw filename bytes, and remaining bytes strict UTF-8 exactly equal to the already accepted name. Reject any alternate spelling, even when a reader would prefer this extra field.
- `0xd935`: at least two payload bytes; first two encode a little-endian power-of-two alignment in 2..32768, remaining bytes are all zero. Admit on STORED entries only and require actual member data offset to satisfy the asserted alignment. This field does not override the filename, type or size.
- An all-zero local-extra remainder is padding, including complete zero-ID/zero-size groups and a final short zero remainder. It has no semantic fields. Do not apply this exception to arbitrary nonzero malformed tails or to inconsistent central structures.

### 5. Lossless mapping and consistency algorithm

Use a private run-owned staging file whose source APK SHA-256 and byte count
are already bound to the candidate/test identity. No other workflow component
may mutate or replace it during scan, CLI verification or hashing. Hash/check
identity before and after the sequence, retain the owned file handle where
available, and fail on mutation. Repeated hashes do not create a hostile same-UID
sandbox; execute this verification in the isolated trusted verifier context.

1. Independently scan every actual ZIP entry under section 4. Produce internal map `Z[name] = {kind,size,sha256,rawName,headerIdentity}`. Stream and hash actual decoded bytes for regular entries and explicit directories. Do not infer regularity or actual size from CLI output.
2. Run the exact pinned CLI `inventory` on that same APK into a fresh raw JSON file. Require exit 0. Parse bounded strict UTF-8 JSON; reject duplicate keys, unknown keys, non-array root, noncanonical integer tokens, bool-as-size, negative size, malformed digest, duplicate names and invalid string scalars. Each row has exactly `name`, `size`, `sha256`; require the CLI's `(name,size,sha256)` ordering. Raw pretty-print whitespace is allowed because this is not the frozen canonical wire representation.
3. For every raw row `R[name]`, require exactly one matching validated `Z[name]` with identical unchanged decoded name, actual size and lowercase SHA-256. Reject extra names, mismatched bytes, forged sizes and any name that required normalization. Every independently validated explicit directory must appear as an empty raw row; no classifier exclusion can swallow one.
4. The only ZIP entries absent from `R` are exclusions produced by this actual successful pinned CLI invocation. Check that each absent entry is validated regular data at an exact JAR-envelope-shaped path (`META-INF/MANIFEST.MF`, exact uppercase `.SF` or `.RSA/.DSA/.EC` direct child). This shape check is necessary only; it never authorizes an omission by itself. Authoritative used-signer classification remains entirely in the CLI's verification. No caller-supplied list, copied raw JSON, cached helper result, or adapter heuristic can create an exclusion.
5. Remove only raw rows proven by `Z` to be valid empty explicit directories. For every remaining row, emit exactly `{path: row.name, size: row.size, sha256: row.sha256}`. This is a bijection between CLI-retained regular entries and frozen payload entries. `path` equals `name` code point for code point and UTF-8 byte for byte. Do not remove a trailing slash from a purported regular member or synthesize a file from a directory.
6. Sort by unchanged path and serialize with the frozen canonical JSON rules. Object key order is `path`, `sha256`, `size`; there is no final LF. Compute payload SHA-256 from those exact bytes. Keep raw evidence separate from canonical inventory evidence. Compare candidate and re-signed test canonical bytes and digests exactly, plus explicit manifest/capability digests required by the frozen contract.

The raw CLI is the authenticated classifier boundary, not untrusted producer
metadata. The independent scan prevents it from silently changing the meaning
of ZIP names/types; the trusted CLI decides which signature entries were used.
The adapter does not reimplement `_signature_metadata_members`, parse private
Java output as a public interface, or exclude every META-INF file. Ignored,
unpaired, lowercase/mixed-case and unrelated META-INF entries remain substantive.

Changing only a valid empty directory row or legitimate container alignment/
compression has no regular-payload effect. Changing a regular file's name, size
or hash, adding/removing it, changing it into a directory, or making any archive
entry ambiguous fails. Format timestamps/permissions are not added to the frozen
payload schema; they are checked only by the admission profile and full package
validation. The two are distinct checks.

### 6. Proposed hosted vectors and gates

Run all implementation validation in GitHub Actions after review; no local
fixtures were executed for this draft. Persist the exact adapter source,
release source pair, SDK/JDK/Python versions and source APK revisions.

| Vector | Required result |
| --- | --- |
| Real AGP APK before/after build-tools 35.0.0 zipalign/apksigner, with 16 KiB native alignment | Independent scan and CLI succeed; canonical regular payload is equal. Record actual creator/mode/flags/extra IDs so compatibility is measured. |
| STORED/DEFLATED files, data descriptors, absent/permission-only/S_IFREG type, UTF-8 Unicode names, zero-byte regular file | Admit supported spellings; keep zero-byte files; unchanged bijective `name -> path`. |
| Absent/explicit empty `assets/` parent plus `assets/a`, or an isolated empty `unused/` | Directory rows are structural only; adapted regular arrays agree. Optional raw compare retains its stricter result and is not misreported. |
| Slash-terminated directory with bytes, nonzero decoded size, bad CRC/hash, repeated slash, invalid stem, S_IFREG/DOS contradiction | Reject before filtering directory rows. |
| Symlink/FIFO/socket/device type, setuid/sticky bits, unknown creator, link-bearing extra or directory-mode file without slash | Reject even when the name looks like authenticated signature metadata. |
| Local/central raw names differ, NUL-truncated name, invalid UTF-8, non-ASCII with UTF-8 bit clear, conflicting Unicode-path extra | Reject; no fallback decode or normalization. |
| `../a`, `/a`, `a//b`, `a/./b`, drive/colon/backslash/control, over-240-byte name | Reject. Percent characters and valid distinct case/Unicode spellings are not decoded or folded. |
| Duplicate names, duplicate directory stems, `a` plus `a/` or `a/b`, shared header offset, overlapping streams | Reject whole APK. Explicit `a/` plus `a/b` remains valid. |
| Encryption/reserved flags, method 12/14/93, inconsistent descriptor/size/CRC, malformed stream, ZIP64/split disk | Reject unsupported/ambiguous representation. |
| zipalign all-zero local padding, `0xd935`, local extras changed while central extras remain valid | Admit bounded recognized alignment; canonical regular hash unchanged. Unknown nonzero extra/type overrides fail. |
| Forged raw output with extra/missing regular row, extra key, duplicate name/key, changed digest/size or stale output after CLI failure | Reject; only an invocation-owned successful output can authorize signature omissions. |
| Valid used signer with lowercase/mixed-case/unrelated META-INF and crypto-ignored pair | Only verifier-used exact envelope omitted; every extra remains regular payload. |
| Same-name content change or removal of each unproved/ignored member | Canonical inventory mismatch. Extend hosted smoke with a genuinely re-signed ignored SF/block pair under unchanged names so cryptographic validity remains intact; mock-only coverage is not this new gate. |
| Missing source/JAR, unequal SDK roots, wrong tool pair pin, PATH tool mismatch, classifier stdout/stderr/protocol failure | Fail without producing eligible canonical evidence. |
| Candidate changes between scan/CLI/final hash, or test copy substituted for original candidate | Reject source/subject binding. |
| Canonicalization | Exact bytes/digest vectors cover key order, path sort, literal non-ASCII, quote escaping, integer 0 and no final LF; schema stays `apk-entry-inventory/1`. |

Full APK signature verification, exact current signer trust/equality for the
appropriate profile, original source/attempt/artifact binding, manifest/package
identity and ABI/ELF/ZIP alignment checks remain mandatory separate gates.
Inventory success alone neither authenticates an unsigned APK nor makes a Next
candidate eligible. The original producer signer need not equal the test key;
the frozen signing-profile rules still determine which comparisons apply.

### 7. Private transport and ownership boundary

The central source is private repository ID `1479726844`. The reviewed owner
receipt states that producer transport is not yet provisioned. An authenticated
coordinator's ability to read it does not grant public producer workflows access.
Release/Next owners must supply a reviewed, immutable authorized transport for
the exact classifier pair and provenance before public-producer integration.

Do not copy private Python/Java source into a public repository, forward the
coordinator token, or invent an unauthenticated public mirror. This file records
the call contract and source/evidence identities only. Transport provisioning is
separate from classifier acceptance, adapter semantics and frozen binary schema.
Until it is delivered, a public producer cannot claim it has run this classifier.

### 8. Related specs and external references

- `.trellis/workflow.md:161`: research remains separate from design/implementation adoption.
- `.trellis/spec/frontend/repository-layout.md:21`: source pins and hosted-only validation must be explicit.
- `.trellis/spec/guides/cross-layer-thinking-guide.md:35`: each boundary specifies its exact shape and validation owner.
- Frozen Next `release-gate/next-gate-contract-draft.md:206`, `:239`, `:284`: canonical records, path semantics, regular-member inventory and exact signature-only exclusions.
- Frozen Next `release-gate/next-gate-records.schema.json:22`, `:314`: relative path and unchanged payloadInvariant record shape.
- PKWARE APPNOTE 6.3.10, revised 2022-11-01, sections 4.4.2/4.4.4/4.4.15/4.4.17: creator systems, flags, attributes and raw names. Reference: `https://pkware.cachefly.net/webdocs/casestudies/APPNOTE.TXT`. The restrictive adapter allowlists above are proposals, not copied ZIP requirements.
- Python zipfile documentation: `https://docs.python.org/3/library/zipfile.html`; `ZipInfo.is_dir` uses a trailing slash and metadata exposes creator/external attributes. This is not sufficient independent file-type validation. Hosted implementation must pin its actual Python version.
- Android zipalign documentation: `https://developer.android.com/tools/zipalign`; alignment changes local-header extra bytes and must precede apksigner. AOSP `platform/build`, `tools/zipalign/ZipEntry.cpp`, `addPadding`, explicitly appends zero bytes; source text inspected on 2026-12-03 at `https://android.googlesource.com/platform/build/+/refs/heads/main/tools/zipalign/ZipEntry.cpp`.
- AOSP apksig `ApkSigner.java` defines Android alignment extra ID `0xd935` and minimum field size 6. Source text inspected on 2026-12-03 at `https://android.googlesource.com/platform/tools/apksig/+/refs/heads/main/src/main/java/com/android/apksig/ApkSigner.java`. These moving-source observations explain the draft; they are not immutable runtime pins and do not replace build-tools compatibility gates.
- AOSP APK v2 signing documentation: `https://source.android.com/docs/security/features/apksigning/v2`; the signing block is outside ZIP members immediately before CD. Its authentication is separate from regular-member hashes.

## Caveats / Not Found

- No Next adapter implementation or hosted adapter acceptance exists in this review. The creator/mode/flag/extra-field policy is a concrete proposed profile requiring real AGP/zipalign/apksigner compatibility vectors before adoption.
- The source CLI includes directory rows and is not the frozen canonical inventory serializer. Direct raw JSON hashing or a blind `name` rename fails the target contract.
- Real crypto-ignored add/remove evidence exists; real same-name changed-byte evidence currently covers lowercase/mixed-case extras. Crypto-ignored same-name mutation remains an adapter acceptance vector.
- Private producer provisioning remains an owner dependency. No private implementation source was copied into this task.
- Only this research file was written. No Git mutation, CI dispatch, local build/test/analyzer/formatter/install, artifact download or product execution was performed.
