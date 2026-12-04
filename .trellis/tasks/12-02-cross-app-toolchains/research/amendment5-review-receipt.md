# Amendment 5 source review — 2026-12-04

Predecessor: revision 1, amendment 4,
`bd9a9e5fd29ed2fbdaef3309efb719ea43fcbfcd`.

Reviewed proposal: `7e6dacc838b65684c2ccd0f4798c0a7558431b9f`,
`research/package-name-clarification-draft.md`, Git blob
`b5b1e9b17f6ff60d460edea6b973b03b731ac970`. Review date and freeze date:
2026-12-04 (local).

The commit containing this record and the amended design is the immutable
amendment-5 receipt. This record does not invent that commit's own SHA.
The containing commit fixes the adopted document bytes. This record identifies
the historical reviewed proposal above without embedding its own blob hash.

## Review evidence for the exact reviewed proposal

Root reviewed the exact committed source of
`7e6dacc838b65684c2ccd0f4798c0a7558431b9f` with an independent exact-source
pass over the same commit and blob `b5b1e9b17f6ff60d460edea6b973b03b731ac970`.
Neither pass reported a blocking conflict.

Owner ACK scopes, recorded by root:

- Web root ACK: the exact commit and blob above.
- Core root ACK: the same exact commit and blob.

Both scopes cover the proposed decoded package grammar, the 3..223 decoded byte
range, escape decoding before matching and counting, and the separated syntax,
identity and correlation stages. No ACK covers any text outside that commit and
blob. These are source-review conclusions, not test, device or runtime results.

## Adopted scope

- Request `lease.packageName` and echoed `accepted.lease.packageName` require a
  complete decoded fullmatch of
  `[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+`, 3..223 UTF-8 bytes
  inclusive after JSON decoding. ASCII input makes decoded character and UTF-8
  byte counts equal.
- Decode JSON escapes before matching and counting. No trimming, case folding,
  normalization, percent/URI decoding, suffix insertion or truncation. The
  complete decoded string must match, so a trailing LF/CR fails.
- At least two nonempty segments; each starts with an ASCII letter and continues
  with ASCII letters, digits or underscore. No lowercase-only rule, keyword
  blacklist, DNS-label limit or per-segment cap. The platform `android` special
  case stays outside the protocol grammar.
- Stages stay separate. A missing, wrong-type, malformed or over-limit request
  packageName uses preaccept rejection: no stdout/JSONL, one fixed raw-stderr
  diagnostic at most 4096 bytes including LF, exit 2, no action side effect.
  A lexically valid request different from the Next selection is correlatable
  when the other correlation fields are valid and is echoed exactly in
  `accepted`. Next catalog, host-app, installed-identity and snapshot checks stay
  Next rejections before launch or retarget. A mismatching first `accepted`
  lease stays a host/Core correlation failure. Later semantic failures stay
  correlated errors.
- Add hosted acceptance row A46 and the section 10 vectors in `implement.md`.
  These are acceptance requirements, not executed results.

## Preserved boundaries

Amendment 4's opaque visible-ASCII token rule for engines, archive IDs and
artifact IDs is unchanged, as are canonical JSON vectors, named path, command,
native-basename, type-token, version, session and digest grammars. Closed
schemas, schema numbers, protocol version, request limits, event grammar, error
codes, release-record schemas and the 200-character `testApk.applicationId`
record limit are unchanged. HTTP preview ownership proof, canonical ZIP/payload
inventory adapter, preserved-binary acquisition and OHOS identity authentication
remain unadopted or unchanged separate work. The OHOS Want bundle fields do not
take this Android grammar. The signature-member classifier acceptance at
`3ae0f5b7648df0f3585cbdbb6fb2243b135383d2` remains in force. Amendments 1–4
remain in force.

## Evidence limits

This documentation amendment supplies no hosted acceptance for Core or Next
implementation, harness, device, signing or release gates. During A5 drafting,
the drafting worker reported one local invocation of `ste-lint-zh.py`. That
invocation violated the cloud-only policy and is not hosted acceptance. The
final review inspected and edited source text only. The historical proposal's
activity statement applies to its earlier proposal unit, not this A5 drafting
unit. Root owns Git publication, push, hosted validation and owner notifications
for this receipt.
