# Amendment 3 source review — 2026-12-03

Predecessor: `9e74ae678acf87573700161c38bc83e4aa09334f`.
The commit containing this record and the amended design is the immutable receipt.

Reviewed draft: `862a2323f2a27b413744545d5d94bb309caf1f67`, including
`amendment3-codec-draft.md` and `capability-canonical-vectors.json`.
Core's source questions are pinned at
`dd5b62c60427d42f3314f73f8fc22ef5e17cec1c`.

Core, Dart and SQL owners independently read the exact draft objects and
reported no blocking conflict. Core also independently inspected the four
authored expected strings as UTF-8 text: 35, 27, 48 and 41 bytes, with matching
hex and SHA-256. This was text/hash inspection, not execution of a codec.

Adopted scope:

- Recursive canonical JSON string escaping, scalar-value key ordering and
  exact byte/digest vectors; no Unicode normalization, BOM or final LF.
- Required nonempty unique statement/script queryModes for query, forbidden
  for other actions; request mode must be advertised.
- Compiled-driver ABI equality during preaccept lease validation.
- Valid escaped NUL in semantic request strings is rejected after accepted;
  capability strings and correlation fields retain their separate validation.
- Hosted acceptance rows A42–A44.

Snapshot budgets and all other amendment-2 semantics remain in force.
Preview HTTP ownership proof, receiver Ability-name provenance, C++ link-time
ELF assets, prior-artifact mappings, signature-member classification and
preserved-binary acquisition remain separate review work. Existing main-only
producer provenance and closed candidate/gate/promotion records are unchanged.

This receipt is a contract freeze. It supplies no green Core implementation,
Next harness, device, signing or release evidence. No local build, test,
analyzer, formatter, dependency operation or artifact download ran.
