# Amendment 3 codec proposal — December 3, 2026

Status: source review draft. Current authority remains
`9e74ae678acf87573700161c38bc83e4aa09334f`. This draft is not a new freeze.
Core proposed the first two rules at
`dd5b62c60427d42f3314f73f8fc22ef5e17cec1c`, in its
`12-03-cross-app-toolchains/research/contract-questions.md`.

## Canonical capability strings

Apply the following spelling recursively to object keys and string values:

- Escape quote as `\"` and backslash as `\\`.
- Encode U+0008, U+0009, U+000A, U+000C and U+000D using `\b`, `\t`, `\n`,
  `\f` and `\r` respectively.
- Encode other permitted U+0001..U+001F controls as lowercase `\u00xx`.
- Reject U+0000, invalid UTF-8 and unpaired UTF-16 surrogate escapes.
- Keep slash, U+007F and all other valid Unicode scalar values literal in UTF-8,
  including U+2028/U+2029 and supplementary characters. Do not normalize Unicode.
- Sort decoded object keys by Unicode scalar value, not UTF-16 code unit or
  locale order. Reject duplicate decoded keys before sorting. Preserve array order.
- The hashed canonical bytes contain no BOM, insignificant whitespace or final LF.

`capability-canonical-vectors.json` contains explicit input JSON spellings,
expected canonical strings, byte lengths, UTF-8 hex and SHA-256 values.
The small objects exercise the canonicalizer; they are not complete schema-1
capability documents. The hex is the exact expected byte sequence. Hashes were
calculated from those authored expected strings as text/hash inspection, without
running a product codec, test or analyzer. Core must execute the vectors in CI.

## queryModes

For `action=query`, `queryModes` is required and is a nonempty unique array of
`statement` and/or `script`. Retain declared array order. Other actions must omit
`queryModes`. Missing, empty, duplicate, unknown or wrong-type modes, or the field
on a different action, invalidate the entire capability document. Request
`options.mode` must be one of the descriptor's declared modes.

## Android correlation clarifications

The lease ABI must equal the running driver's compiled ABI. A globally supported
other ABI is not a valid lease for this driver and fails before `accepted` using
the existing no-stdout, fixed bounded stderr, exit-2 tuple. This is the existing
compiled-driver comparison; it adds no external lease source or wire key.

A valid JSON escaped U+0000 in a semantic string such as `entry` or `argv` survives
syntax parsing. The relevant path/argument validation then returns correlated
`bad_request` after `accepted`. Invalid protocol/session/lease strings remain
preaccept failures. Canonical capability strings retain their separate NUL ban.

## Unchanged and separate work

Receiver Ability names require per-product source provenance. An identity-only
catalog may be implemented first; it must not synthesize execution routes.
Preview HTTP conventions, signature-member classification, link-time ELF assets,
and preserved-binary acquisition remain separate reviews. No implementation SHA,
Next-UID evidence or release eligibility is supplied by this draft.
