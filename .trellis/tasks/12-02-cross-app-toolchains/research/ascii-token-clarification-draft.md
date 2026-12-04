# ASCII token clarification draft

Status: reviewed draft adopted by revision 1, amendment 4 in `design.md`,
frozen on 2026-12-04 (local). The filename preserves its draft origin.
Core and SQL reviewed proposal
`d948a8817e60e88333490fd681c6a4eac94cbb69` without blockers on 2026-12-03.
Root approved the exact Core/SQL visible-ASCII rule and publishes the amendment's
immutable receipt. This research note is not an implementation or CI acceptance
record.

## Adopted uniform rule

For the three opaque identifier fields below, accept exactly the full match:

```text
[\x21-\x7e]{1,64}
```

The rule applies to:

- capability `ActionDescriptor.engine`;
- installed asset `Archive.id`;
- delivered artifact descriptor `id`.

The range is ASCII U+0021 through U+007E inclusive. Length is 1 through 64
characters after JSON parsing. JSON escapes are decoded before both range and
length checks. Matching is exact: do not trim, normalize, case-fold, or apply a
second identifier grammar. Values are opaque identity tokens.

Visible punctuation is therefore valid in these three fields, including `/`,
`\`, `:`, and `"`. Exact identity lookup is allowed, including archive-record
lookup and action-specific membership checks that require the engine to be
advertised. Never interpret these identifiers as filesystem paths, URI syntax
or components, or shell syntax. Never derive a filesystem path, URI, or command
from their contents. Duplicate IDs remain rejected wherever the surrounding
schema requires uniqueness.

This clarification does not change any named path or executable grammar. Asset
paths, artifact `path`, project `entry`, archive `entry`, native basenames,
public command names, package IDs, versions, session IDs, digests, and other
fields retain their existing contract-specific validation. Acceptance of an
opaque ID does not relax any independently named path grammar.

## Implementation coordination

In source candidate `009fbc3c23860780f9383a4c994fa95b3334b6b8`, both engine
validators already accept visible ASCII: Dart
`lib/interop/interop_capabilities.dart:423` and OHOS
`interop/ohos/receiver/v1/capability_codec.ets:68`. The earlier statement that
OHOS engine validation was narrower was incorrect. Adoption deltas are the
artifact-ID validators at Dart `lib/interop/toolchain_protocol.dart:15,252` and
OHOS `interop/ohos/receiver/v1/payload_grants.ets:108`. Coordinate those checks
and their hosted vectors. The reviewed Core source has no Archive.id parser.
The candidate is source only, not green. Amendment 4 changes no fields, object
shapes, named path/command/version grammars or SQL advertised-engine membership.

## Rejection vectors

Reject each vector for all three fields:

- empty string;
- ASCII space (`U+0020`) or any control (`U+0000..U+001F`);
- DEL (`U+007F`);
- any non-ASCII character, such as `é`;
- NUL (`U+0000`), including decoded `\u0000`;
- a 65-character visible-ASCII string.

Boundary acceptance vectors: one character (`!`), one character (`~`), a
64-character visible-ASCII string, and escaped JSON values that decode to the
same accepted strings. A JSON escape spelling does not bypass the character
rule or increase the permitted length.
