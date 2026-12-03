# ASCII token clarification draft

Status: research draft only. The grammar below is a proposal, not frozen. This
note does not amend `design.md` or any frozen schema. Root must obtain Core and
SQL review before issuing an immutable clarification.

## Proposed uniform rule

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
`\\`, `:`, and `"`. Exact identity lookup is allowed, including archive-record
lookup and action-specific membership checks that require the engine to be
advertised. Never interpret these identifiers as filesystem paths, URI syntax
or components, or shell syntax. Never derive a filesystem path, URI, or command
from their contents. Duplicate IDs remain rejected wherever the surrounding
schema requires uniqueness.

This clarification does not change any named path or executable grammar. Asset
paths, artifact `path`, project `entry`, archive `entry`, native basenames,
public command names, package IDs, versions, session IDs, digests, and other
fields retain their existing contract-specific validation. In particular, a
slash or backslash accepted in an opaque ID does not become valid in a path.

## Implementation coordination

The current OHOS capability parser uses a narrower engine pattern and the
OHOS artifact-grant validator uses a narrower artifact-ID pattern. Those
implementations must be coordinated with Core and updated to this exact rule
when the clarification is adopted. No implementation should silently narrow
or reinterpret the frozen opaque-token meaning.

## Rejection vectors

Reject each vector for all three fields:

- empty string;
- ASCII space (`U+0020`) or any other control character;
- DEL (`U+007F`);
- any non-ASCII character, such as `é`;
- NUL (`U+0000`), including decoded `\u0000`;
- a 65-character visible-ASCII string.

Boundary acceptance vectors: one character (`!`), one character (`~`), a
64-character visible-ASCII string, and escaped JSON values that decode to the
same accepted strings. A JSON escape spelling does not bypass the character
rule or increase the permitted length.
