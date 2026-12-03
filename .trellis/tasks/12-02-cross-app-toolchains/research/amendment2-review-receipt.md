# Amendment 2 source review — 2026-12-03

Predecessor: `a22773e89f6a04bfcb3006342c10da84fd1217cb`.
The commit containing this record and the amended design is the immutable receipt.

Reviewed scope:

- Canonical positive decimal-string lease version bounded to signed 64-bit maximum, matching the adopted release schema.
- Canonical relative entry paths measured in UTF-8 bytes, with explicit forbidden characters and segments.
- Untrusted syntax/envelope/lease rejection versus accepted, correlated semantic errors. Valid fractional/exponent tokens cannot become integer values by coercion.
- A complete Next-owned private per-run project snapshot, including unsaved content and relative dependencies, retained until actual process and stream cleanup.
- Android snapshot ceilings: 33554432 decoded bytes, 4096 regular files, 64 path components including filename, 240 UTF-8 path bytes. SDK/assets remain separately inventoried. OHOS limits remain unchanged.
- Search-only ancestor traversal, final file checks and descriptor-bound output. The snapshot lease governs cooperating components and does not claim hostile same-UID isolation.
- Hosted acceptance rows A37–A41.

Go owner reviewed both the parser/snapshot draft and the precise budget addition without blockers. Dart owner reviewed the final budget, package-config confinement, relative imports, separately leased SDK assets and numeric-token semantics without blockers. Next p9 independently reviewed the same parser boundaries and identified the formerly undefined Android budget; this revision replaces that wording explicitly.

This receipt does not amend OHOS negotiation, capability string-escaping fixtures, queryModes descriptor structure, receiver Ability-name provenance, C++ link-time ELF assets, prior-artifact input mapping, APK signature-member classification or preserved-binary acquisition. Those owner questions remain separate review work. Existing main-only producer provenance and candidate/gate/promotion records stay in force.

This is a reviewed contract revision. It is not a Core implementation pin, a Next harness pin, device validation, signing evidence or release eligibility. No local build, test, analyzer, formatter, dependency operation or artifact download ran for this review.
