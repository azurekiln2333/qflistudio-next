# Amendment 4 source review — 2026-12-03

Predecessor: revision 1, amendment 3,
`2ceb001003b4185b01544242116bb7fb0d07e1e4`.
Reviewed proposal: `d948a8817e60e88333490fd681c6a4eac94cbb69`,
`research/ascii-token-clarification-draft.md`, Git blob
`a47914bbe8667bcc937112b57cbf9ac3a8895fe1`.
Review date: 2026-12-03. Freeze date: 2026-12-04 (local).
The commit containing this record and the amended design is the immutable
amendment-4 receipt. This record does not invent that commit's own SHA.

## External review supplied by root

On 2026-12-03, root reported Core and SQL owner reviews of that exact proposal
and blob with no blockers. Root approved the exact Core/SQL visible-ASCII rule.
Core supplied the factual correction below. These are external source-review
conclusions, not test or runtime results. This review worker dispatched no new
review agents for this documentation unit.

## Adopted scope

- Require fullmatch `[\x21-\x7e]{1,64}` for decoded JSON strings in
  `ActionDescriptor.engine`, asset `Archive.id` and artifact descriptor `id`.
- Decode JSON escapes before character/range counting. Do not trim, case-fold,
  normalize or impose an alphanumeric-leading rule.
- Permit slash, backslash, colon and quote only as opaque identifier characters.
  Exact identity lookup, including archive references, remains allowed. Never
  interpret the ID as filesystem, URI or shell syntax, or derive such syntax
  from its contents.
- Preserve action-specific advertised-engine membership, including SQL query
  selection. Lexical token validity does not authorize an unadvertised engine.
- Preserve uniqueness checks, named path/command/version/type/session grammars,
  canonical escaping and closed object schemas. Add no fields, schema shapes,
  schema numbers, protocol versions or enum values.
- Add hosted acceptance row A45 and execution vectors in `implement.md`
  section 9. These are acceptance requirements, not executed results.

## Core factual correction and implementation boundary

Core source candidate `009fbc3c23860780f9383a4c994fa95b3334b6b8` is not
green implementation evidence. The engine validators already accept visible
ASCII in both languages:

- Dart `lib/interop/interop_capabilities.dart:423`;
- OHOS `interop/ohos/receiver/v1/capability_codec.ets:68`.

The proposal's claim that the OHOS engine parser was narrower was incorrect.
The coordinated adoption deltas are the narrower artifact-ID validators:

- Dart `lib/interop/toolchain_protocol.dart:15,252`;
- OHOS `interop/ohos/receiver/v1/payload_grants.ets:108`.

The reviewed Core source has no Archive.id parser. Next must apply the adopted
rule at its asset-manifest boundary; this receipt does not assert that parser
or asset installation exists. Future source locations may move; owners record
actual implementation revisions and hosted results separately.

## Excluded scope and evidence limits

The signature-member classifier was accepted separately at
`3ae0f5b7648df0f3585cbdbb6fb2243b135383d2`; that acceptance remains in force.
HTTP preview ownership proof, preserved-binary acquisition and the canonical
ZIP/payload inventory adapter remain unadopted separate proposals.
Amendment 4 adopts none of those proposals or their schemas.
Existing amendments 1–3, release provenance, runtime/device gates and central
signing requirements remain in force. ELF marker interpretation is not changed
by this token clarification.

This is a source-wording documentation unit. It supplies no green Core/Next
implementation, harness, device, signing or release evidence. For this unit,
this review worker ran no local build, test, analyzer, formatter, installation,
dependency operation, artifact download, Git write, CI dispatch or nested agent.
That worker restriction does not constrain root publication. Root reviews,
commits and publishes the four authorized documentation files and sends the
immutable receipt.
