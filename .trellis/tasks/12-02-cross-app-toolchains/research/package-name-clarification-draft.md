# Android lease.packageName clarification — historical proposal

The proposal below is preserved from commit
`7e6dacc838b65684c2ccd0f4798c0a7558431b9f`, Git blob
`b5b1e9b17f6ff60d460edea6b973b03b731ac970`, reviewed by Core and Web.
Its draft status, handoff steps and activity statement describe that earlier
proposal unit. Amendment-5 adoption and drafting activity are recorded in
`amendment5-review-receipt.md` and `../design.md` in the containing receipt
commit. This file supplies no hosted acceptance.

Status: DRAFT for root source review, 2026-12-04 (local, UTC+08:00).
This note proposes a clarification. It does not adopt or amend a contract,
change code, establish owner agreement, or report a passing implementation.
Root reviews the source findings before circulating them to Core, Next, Web
and the other Android driver owners. This worker sends no review requests.

Frozen baseline: Next amendment 4 commit
`bd9a9e5fd29ed2fbdaef3309efb719ea43fcbfcd`.
Root verified the adopted commit and its file blobs against the GitHub
commit/tree API. This draft supplies no implementation or CI acceptance.

## 1. Proposed answer for cross-owner review

For Android `qfli-toolchain/1` request `lease.packageName` and its echoed
`accepted.lease.packageName`, require a JSON string whose **complete decoded
value** matches this grammar:

```text
[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+
```

Also require **3..223 UTF-8 bytes inclusive after JSON decoding**. Three bytes
is the grammar's minimum (`a.b`), not a separately permitted one-part name.
Allowed characters are ASCII, so decoded character and UTF-8 byte counts agree.
The upper bound is the proposed protocol ceiling, supported by the pinned
Android 14 AAPT2/package-parser sources in section 3. It is not a claim about
every historical Android release.

Require at least two nonempty segments. Each starts with an ASCII letter;
subsequent characters are ASCII letters, digits or underscore. A literal dot
separates segments. There is no lowercase-only rule, Java-keyword blacklist,
DNS-label limit, or separate per-segment length cap. The total limit still
applies. The platform special case `android` is outside this protocol grammar.

Decode JSON escapes before matching, counting and comparing. Preserve the
result exactly: no trimming, case folding, Unicode normalization, percent
or URI decoding, suffix insertion, or truncation. Do not use locale-sensitive
letter classes, Unicode `\w`, a Java-source package validator or a prefix match.
Check that a match consumes the entire decoded string. In particular, a final
LF/CR must fail even if an implementation's regex end anchor admits it.

This is the named package grammar, not amendment 4's opaque visible-ASCII token
rule. Slash, backslash, colon, quote, hyphen, plus, dollar sign, controls, spaces,
DEL and non-ASCII characters remain invalid here.

The proposed 223-byte ceiling fills a gap. It is **not already an explicit
lease-field limit in frozen amendment 4**. Adoption requires root review and
an immutable contract amendment/receipt; this draft supplies neither.

## 2. Frozen contract and actual project source

Line references below are to the named immutable revision, not a moving HEAD.
The implementation revisions are source observations, not green CI receipts.

| Source | Immutable revision | Finding |
| --- | --- | --- |
| Next frozen `design.md` | `bd9a9e5fd29ed2fbdaef3309efb719ea43fcbfcd` | §2 fixes eleven catalog extension IDs; §4 line 414 requires manifest package identity; §5.2 lines 525–548 fixes the installed snapshot; §6.1 line 608 requires exact lease/snapshot agreement. |
| Same `design.md`, §6.3 | Same amendment-4 revision | Lines 722–737 require packageName syntax before correlation but specify no package grammar/byte ceiling. Lines 739–774 distinguish malformed correlation fields from semantic errors. Line 810 rejects event lease mismatch. |
| Next `ToolchainPackageDiscovery.kt` | `cad90400f432ba80cec6a24f354e6b20fcd964e3` | Lines 60–66 check host exclusion, exact supplied allowlist and `Regex.matches`. Line 114 has the proposed segment grammar. No explicit name-length limit. Lines 76–85 compare returned installed package identity; lines 35–57 recheck the snapshot. |
| Next `AndroidToolchainPackageSource.kt` | Same Next source revision | Lines 25–28 reject blank names and returned-name disagreement. Lines 48–78 query PackageManager. It is not a second complete lexical package validator. |
| Core `lib/interop/toolchain_protocol.dart` | `91eae62cafbc6ef6ff26984f967bfd4abacf9dba` | Lines 12–14 define the same segment grammar; `ToolchainLease` lines 131–174 validates a closed, typed lease without catalog membership or a package byte ceiling. Lines 393–430 decode that lease before semantic validation and check compiled ABI. |
| Core `lib/interop/interop_jsonl.dart` | Same Core source revision | Lines 162–168 parse an accepted lease, then reject inequality with the expected lease. `ToolchainLease` equality at lines 184–192 compares every member exactly, including case-sensitive packageName. |
| Core OHOS receiver | Same Core source revision | `request_codec.ets:53–77` authenticates the fixed Studio caller and compares `expectedReceiverBundle` with the supplied receiver identity. `identity.ets:17–39` normalizes system identity and compares bindings. `types.ets:12–31,67–82` describes bundle/session correlation, not an Android installed-package lease. Do not add this Android grammar to Want bundle fields. |
| Frozen `release-gate/next-gate-records.schema.json` | Same amendment-4 revision | Line 21 enumerates the extension application IDs. Its separate `$defs.testApk.applicationId` at line 296 has `minLength:3`, `maxLength:200` and the segment regex. That test-record limit does not define `lease.packageName`; this proposal leaves the schema unchanged. |

Next source base:
`android/app/src/main/kotlin/com/azurekiln/qflistudio/toolchain/`.
Frozen design base:
`.trellis/tasks/12-02-cross-app-toolchains/`.

Exact inspected Git blobs:

| File | Git blob |
| --- | --- |
| Frozen `design.md` | `9ea3fe76c25afe3e007d338c06b15d4dd84892fc` |
| Next `ToolchainPackageDiscovery.kt` | `fbbb176c705a754b352a5475810f8c380ae13d75` |
| Next `AndroidToolchainPackageSource.kt` | `669830e19d820782872abfdad19a156f81e39e53` |
| Core `toolchain_protocol.dart` | `168994b4d71a21aa28c6b9562caf8655357d98bf` |
| Core `interop_jsonl.dart` | `19515652d62dd1005c841b81f34cf0f6e50b20fc` |
| Core OHOS `request_codec.ets` | `e5f484422f915eed83e0edfa4d09ad7f1f6bbdc9` |
| Core OHOS `identity.ets` | `76127d26760cc5c09ff2d502ab3bf4b1e09471b5` |

Next's existing `ToolchainPackageDiscoveryTest.kt:79–99` distinguishes unknown
and malformed selections from allowed names before reading installed facts.
Lines 135–151 exercise returned-package disagreement. Core's existing
`test/interop_jsonl_test.dart:186–216` changes the accepted package to the
syntactically valid `com.azurekiln.other` and expects lease-correlation failure.
These are inspected test definitions, not results from this research.

## 3. Primary Android evidence and bound choice

The official [application-ID documentation](https://developer.android.com/build/configure-app-module#set-application-id)
requires multiple dot-separated segments, letter-leading parts and ASCII
alphanumeric/underscore characters. It distinguishes the installed application
ID from the source namespace. This live page is context, inspected 2026-12-04;
the immutable implementation pins below support the detailed recommendation.

All Android source links are in the AOSP GitHub mirror
`aosp-mirror/platform_frameworks_base`.

| Primary source | Pin and source location | Evidence |
| --- | --- | --- |
| Android 14 AAPT2 | `android-14.0.0_r1` resolves to `299fe6f5d6fc6f1af7c3411dcf4e5efdf7217368`; [Util.cpp lines 41–44](https://github.com/aosp-mirror/platform_frameworks_base/blob/299fe6f5d6fc6f1af7c3411dcf4e5efdf7217368/tools/aapt2/util/Util.cpp#L41-L44), [lines 151–179](https://github.com/aosp-mirror/platform_frameworks_base/blob/299fe6f5d6fc6f1af7c3411dcf4e5efdf7217368/tools/aapt2/util/Util.cpp#L151-L179); blob `be877660ef72fc998b2c37eb1b7c4fc062894924` | `kMaxPackageNameSize=223`; `IsAndroidPackageName` checks `StringPiece.size()` and more than one valid segment, with a separate `android` exception. Segment checking rejects empty parts, requires a letter first, and permits alphanumeric/underscore thereafter. |
| Android 14 manifest tooling | Same commit; [ManifestFixer.cpp lines 279–300](https://github.com/aosp-mirror/platform_frameworks_base/blob/299fe6f5d6fc6f1af7c3411dcf4e5efdf7217368/tools/aapt2/link/ManifestFixer.cpp#L279-L300); blob `c4f6e70c0cc901487756839aeabcf2b94d72ab09` | Manifest package verification calls `IsAndroidPackageName`. This is the relevant Android-name check, rather than the distinct Java-package helper. |
| Android 14 framework parser | Same commit; [FrameworkParsingPackageUtils.java lines 54–103](https://github.com/aosp-mirror/platform_frameworks_base/blob/299fe6f5d6fc6f1af7c3411dcf4e5efdf7217368/core/java/android/content/pm/parsing/FrameworkParsingPackageUtils.java#L54-L103); blob `3e1c5bb3d7ec170a47f61f222851d0aa2e773541` | The filename-required path has `MAX_FILE_NAME_SIZE=223` and a `String.length()` check. Its letter/digit/underscore loop tracks dot separators but does not itself reject every empty segment. Do not copy that permissiveness into the protocol. |
| Android 14 parser call site | Same commit; [ApkLiteParseUtils.java lines 669–676](https://github.com/aosp-mirror/platform_frameworks_base/blob/299fe6f5d6fc6f1af7c3411dcf4e5efdf7217368/core/java/android/content/pm/parsing/ApkLiteParseUtils.java#L669-L676); blob `4f6bcb6f0be5b10fb4bbf4aacd0bcf66d4cd9919` | Manifest package parsing calls `validateName(input,packageName,true,true)` except for the system `android` package. |
| Android 15 framework corroboration | `android-15.0.0_r1` resolves to `4e43ad12e1b211f15152e9c5b16b0fe88e6b93f3`; [FrameworkParsingPackageUtils.java lines 54–103](https://github.com/aosp-mirror/platform_frameworks_base/blob/4e43ad12e1b211f15152e9c5b16b0fe88e6b93f3/core/java/android/content/pm/parsing/FrameworkParsingPackageUtils.java#L54-L103); blob `153dd9a934901236c8ba757b16ff741da87bd57e` | The same 223 constant and length check remain in this pinned utility. |
| Android 10 / API 29 boundary | `android-10.0.0_r1` resolves to `57bb140be9e48cf08acba131f7463e461777bb8e`; [PackageParser.java lines 1636–1663](https://github.com/aosp-mirror/platform_frameworks_base/blob/57bb140be9e48cf08acba131f7463e461777bb8e/core/java/android/content/pm/PackageParser.java#L1636-L1663), [lines 1684–1691](https://github.com/aosp-mirror/platform_frameworks_base/blob/57bb140be9e48cf08acba131f7463e461777bb8e/core/java/android/content/pm/PackageParser.java#L1684-L1691); blob `b3776787cc2bd8d34ee0d5ca471c0c07e9d8e46a` | This older validator has the character loop and filename check but no explicit 223 constant/check in that method. Do not call 223 a universal API-29 platform rule. |

Recommendation: retain Next/Core's strict ASCII segment grammar and choose
223 decoded bytes as an explicit Android-lease protocol ceiling. This agrees
with the pinned modern packaging ceiling. The integer counts coincide for the
proposed ASCII alphabet. Do not infer 255 from a general filesystem filename
limit, or 200 from the separately scoped release test-APK record.

## 4. Syntax, identity and failure stages

Package lexical validity and lease identity are separate checks. A valid name
is not proof of installation, catalog membership, signer identity or a matching
snapshot. The proposal adds no mandatory driver-local hardcoded package check.
It introduces no extra lease file, PackageManager query inside a native driver,
self-embedded manifest digest, environment input, or wire field.

| Stage / condition | Proposed or preserved outcome |
| --- | --- |
| Driver request packageName is missing, wrong type, malformed or over 223 decoded bytes | Proposed explicit syntax/bound check runs before `accepted`. Follow frozen §6.3: stdout/JSONL empty, one fixed raw-stderr diagnostic at most 4096 bytes including LF, exit 2, no action side effect. Never include the invalid value in that diagnostic. |
| Generic driver/Core envelope receives a syntactically valid different name, e.g. SQL instead of Web | It passes the package lexical stage. The portable envelope has no independent expected installed identity. With other correlation fields valid, it is correlatable and the driver echoes that exact request lease in `accepted`. This does not authorize work or bypass Next's binding checks. Do not classify it as malformed package syntax. |
| Next selection is syntactically valid but absent from the catalog allowlist, or is the host app | Preserve Next's prelaunch rejection. Current source reasons are `PACKAGE_NOT_ALLOWED` and `HOST_PACKAGE_FORBIDDEN`. No driver starts, so the raw-stderr/exit-2 driver rule does not apply. |
| Next's selected ID differs from returned installed facts, or the installed snapshot changes | Preserve identity/snapshot rejection before launching or retargeting. Raw or injected mismatched facts reaching discovery return `INVALID_PACKAGE_FACTS`. The Android fact reader first converts a returned-package mismatch to null, so capture through that reader returns `PACKAGE_NOT_INSTALLED`. Recheck reports `PACKAGE_CHANGED` in both paths. Frozen `package_changed` applies to the changed launch lease. This is not a lexical error and must not silently select another package. |
| A driver advertises a syntactically valid package different from the registered expected lease in its first `accepted` frame | Preserve host/Core event-correlation failure (`protocol_error`), tree cleanup and no import/success. The mismatching frame does not establish an accepted run at the host. Do not rewrite it to the expected value or call it driver preaccept syntax failure. |
| A correlatable request later fails an independently specified action/owner semantic constraint | Preserve `accepted` followed by the applicable correlated structured error, before action side effects. This proposal creates no new error code or new owner-package constraint. |

For example, `com.azurekiln.qfli.sql.toolchain` is a valid package spelling in a
Web parser-only fixture. It still cannot satisfy a Next run bound to
`com.azurekiln.qfli.web.toolchain`. A valid `a.b` is likewise a lexical acceptance
vector, not a request to admit that package into the eleven-product catalog.
The compiled-ABI preaccept comparison remains the separate adopted rule.

## 5. Proposed hosted acceptance vectors — not executed

These are review vectors for otherwise valid JSON envelopes and leases.
`repeat(x,n)` below means concatenate n copies when authoring hosted fixtures;
it is notation, not a literal package name or a command to run locally.

| Vector / operation | Expected result |
| --- | --- |
| `a.b` | Lexically accept: minimum 3 bytes. |
| `A.B0_`, `com.Example_tool.V2`, `a.class` | Lexically accept; preserve case; no keyword/DNS rule. |
| Each of the eleven frozen extension IDs | Lexically accept; retain exact catalog binding. |
| `a.` + `repeat(a,220)` | Lexically accept: exactly 222 decoded ASCII bytes. |
| `a.` + `repeat(a,221)` | Lexically accept: exactly 223 decoded ASCII bytes. |
| `a.` + `repeat(a,222)` | Preaccept reject: 224 decoded bytes. |
| `a.` + `repeat(a,254)` | Preaccept reject: 256 bytes; no silent truncation. |
| JSON `"a.b"` and `"\u0061\u002eb"` | Both decode to the same accepted 3-byte identity. |
| 223-byte valid name with every character represented by a JSON Unicode escape | Lexically accept; escape-spelling length is not the field limit. The complete request still obeys 64 KiB. |
| 224-byte valid-shaped name with JSON Unicode escapes | Preaccept reject after decoding, even though the character alphabet is valid. |
| Empty string, `a`, `ab`, `android` | Preaccept reject: not two nonempty letter-leading segments. |
| `.a`, `a.`, `a..b`, `a...b`, `.` or `..` | Preaccept reject empty segments. |
| `1a.b`, `_a.b`, `a.1b`, `a._b`, `a.$b` | Preaccept reject invalid segment start. |
| `a.b-c`, `a.b+c`, `a/b`, `a\b`, `a:b`, `a."b` | Preaccept reject punctuation outside the package grammar. |
| Leading, trailing or embedded space; tab, CR, LF, CRLF, NUL or DEL anywhere | Preaccept reject the complete decoded value, including `a.b` followed by LF. |
| JSON escapes decoding to NUL, space, tab, CR/LF, slash or backslash in a package | Preaccept reject; escaped spelling cannot bypass validation. |
| `é.b`, `a.中`, full-width letters/dot, U+2028/U+2029 or supplementary Unicode | Preaccept reject non-ASCII, regardless of UTF-8 length. |
| Null, number, boolean, array or object; missing packageName | Preaccept reject; no coercion/default. |
| Duplicate lease `packageName` keys, including escape-equivalent key spelling | Preserve strict JSON preaccept rejection. |
| `a.B` versus `a.b`; JSON literal versus equivalent escape spelling | Case variants remain distinct identities; decoded escape equivalents are identical. |
| Lexically valid name absent from Next's allowlist | Grammar passes; Next rejects selection before package lookup/launch. |
| Valid different installed package or changed pinned snapshot | Grammar passes; identity/recheck fails; no process launch or automatic retarget. |
| Valid request package echoed exactly in driver `accepted` | Pass the name/equality dimension only; all other protocol checks remain required. |
| First event's valid package differs from expected lease only in name/case | Core/host rejects lease correlation, reports failure and performs cleanup. |
| 201..223-byte name considered in lease tests versus release `testApk.applicationId` | Proposed lease lexical stage accepts valid spelling; the existing 200-character test-record schema still rejects that record. Neither scope silently changes the other. |

Tests must isolate stages. Use package parser/envelope fixtures for lexical
acceptance, injected catalog/PackageManager facts for Next binding checks and
registered-lease JSONL fixtures for event mismatch. Do not install arbitrary
boundary-name APKs merely to test the portable grammar. No existing A-row is
renumbered or marked passed by this draft.

## 6. Review handoff and scope limits

Root first reviews the proposed grammar, 223-byte ceiling and failure-stage
wording against the cited sources. After root source review, circulate the exact
draft revision to Core, Next, Web and other Android driver owners. Owners should
check parser parity, complete-match behavior, decoded length handling and exact
lease comparison. Root decides whether to publish a later reviewed amendment.
This draft is not advance authorization to implement it.

The future implementation delta, if adopted, is the explicit byte limit and
shared acceptance vectors at the existing Android package boundaries. Keep the
catalog, fixed application IDs, closed lease shape, schema/protocol numbers,
request limits, version/ABI/digest rules and all named non-package grammars.
Do not widen amendment 4's scope or change OHOS identity authentication, release
record schemas, HTTP proof, preserved acquisition or ZIP adapters.

This worker only inspected source text and Git metadata and read primary source
through GitHub API/web responses. No artifact/source archive was saved locally.
No local validation, build, test, analyzer, formatter, dependency installation,
artifact download, Git write, CI operation or nested agent ran. Only this draft
is written for the unit. Other files and existing scratch files are preserved.
Root owns subsequent source review, circulation, Git publication and any hosted
implementation validation.
