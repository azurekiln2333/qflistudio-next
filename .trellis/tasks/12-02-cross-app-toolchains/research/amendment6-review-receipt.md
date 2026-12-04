# Amendment 6 source review — 2026-12-04

Predecessor: revision 1, amendment 5, commit
`67b384e0be946af43796852ceb920f15ee0b5c42`, design blob
`40c81bc0e2da3c9339ecaab8c0069627d92c637a`. Review and freeze date:
2026-12-04 (local).

The commit containing this record and the amended design is the immutable
amendment-6 publication receipt. It fixes the adopted document bytes. This
record does not invent its own containing commit SHA. Until root publishes
that receipt, the existing A5 freeze remains the distributed authority.

## Exact proposal and review receipts

Task paths below are relative to `.trellis/tasks/12-02-cross-app-toolchains/`.

| Record | Immutable source |
| --- | --- |
| Reviewed proposal | Commit `a5d582cb9934c854889e1ece2864e917d238c017`, `research/json-product-support-amendment-proposal.md`, Git blob `aab7a9bd7db406686f4e5562be9a090ced1ac81f` |
| Independent source review | Same commit, `research/json-product-support-independent-review.md`, Git blob `5e3c4ba22ec0896712be1103076ab5db35e7e76d`; disposition **PASS for that exact draft** |
| JSON source audited by proposal/review | `fe11307ddd16e5d4fac983165a2922b74b992988`; file/blob receipt and source findings in `research/json-product-support-audit.md` |
| Accepted Core baseline for retained inherited surfaces | `97cad7ed134f6f9f3f1dae00a1a4a51586b4a524`; this amendment does not change that pin |

The proposal's Git blob is a content hash, separate from its commit. Its
independent review originally read that exact content while it was untracked.
The later proposal commit binds the same bytes. The historical draft status
and review conclusions remain in their original research files; this receipt
does not rewrite them or turn source review into runtime acceptance.

Root supplied the JSON owner ACK for that exact proposal commit and blob.
The ACK covers actual process/installed-ABI identity, `legacy-product` only on
API 24–28 or API 29+ actual 32-bit ARMv7, `shared-product` on API 29+ actual
ARM64/x86_64, no shared-failure fallback, normal split APK/AAB/installed
selected-ABI evidence and the retained surface-limit obligation. The supplied
ACK is a source/contract decision, not a completed implementation or hosted run.

## Retained-surface source correction and owner gate

The proposal and independent review describe Workbench/product limits. Those
limits do not describe every inherited JSON formatting surface. Root required
the following exact-source distinction in the final A6 documentation:

| Existing surface | Exact immutable source and behavior |
| --- | --- |
| Workbench/incremental parsing and local product Tools text | JSON `fe11307ddd16e5d4fac983165a2922b74b992988`, `lib/json/json_workbench.dart:34,123–128` and `lib/json/json_tools.dart:66–69`: 2 Mi UTF-16 code-unit admission |
| File Run/check | Same JSON source, `lib/json/json_runner.dart:43–48,258–265`: 2 MiB file-byte admission |
| Bounded Workbench/product formatted output | Same JSON source, `lib/json/json_workbench.dart:37,48–54` and `lib/json/json_tools.dart:243–245`: 4 Mi UTF-16 code units |
| Inherited Core editor Format | Core `97cad7ed134f6f9f3f1dae00a1a4a51586b4a524`, `lib/services/code_formatter.dart:37–45`, blob `bdc5785a7144f99932a0e8042685abc13cd526e5`: `CodeFormatter._formatJson` uses `JsonEncoder.withIndent`, appends LF and has no explicit 2 Mi UTF-16 input or 4 Mi UTF-16 output cap |
| Inherited common JSON card | Same Core source, `lib/services/structured_content_service.dart:20–31`, blob `bc310a1a7a600829c0e7fe2b94fa03a7c8799837`: `JsonDocumentService.analyze` uses `JsonEncoder.withIndent` without those explicit caps |
| JSON editor hook selection | JSON `fe11307ddd16e5d4fac983165a2922b74b992988`, `lib/main.dart:26–44`, blob `e84eaeb766de4bb1a8299ed7e2e6630b9b0df31d`: profile `codeFormatter` is unset |
| JSON product Tools grid | Same JSON source, `lib/json/json_tools.dart:335–359`, blob `acd1f0dd154a4a07292b40f45975d30c64ee8f94`: the `ToolsGrid` call supplies no `commonToolOverrides` |

These are source-level service/admission facts, not a claim of infinite
resources or runtime success. The independent PASS binds the historical
proposal; it does not supply a replacement design or acceptance for these
inherited Core surfaces.

Amendment 6 retains the stated Workbench/product limits only at their actual
enforcing surfaces. It does not silently impose them on inherited editor Format
or the common JSON card. JSON and the relevant Core surface owner must record
a separate explicit design for each proposed replacement, its existing
semantics/admission/complete output, execution policy and preservation tests.
Retain the existing behavior and entry points until that decision and its
reviewed implementation/hosted evidence are recorded. No cap reduction, local
fallback, automatic source mutation or common-card/function removal is
authorized. No universal Workbench/shared-worker parity claim follows.

The current standalone adapter's 2 MiB UTF-8 admission is also narrower than
the Workbench/product text surfaces' 2 Mi UTF-16 admission. Preserve each
existing surface's accepted domain and resolve this gap through separately
reviewed implementation before parity claims. A common-domain corpus does not
replace boundary/refusal evidence. A6 chooses no new worker envelope and
permits neither size-based legacy selection nor a local retry after refusal.

## Supplemental retained-surface audit

The JSON owner supplied a later exact-source audit from
`azurekiln2333/qflistudio-json` commit
`189ba494d166dfd24d66a97c08fe1069c7b082d6`,
`.trellis/tasks/12-02-cross-app-toolchains/research/product-admission-review.md`,
blob `7967fc8df8e6c52d5b727231128ecb44dbfb20f9`. It confirms the A6 gate's
surface distinction and adds source-level facts that remain implementation
work: inherited Core editor Format appends a final LF and uses Dart's duplicate
and numeric behavior, the common JSON card has different formatting behavior,
and the five shared byte guards do not prove UTF-16 text parity. The audit also
records an unresolved raw isolated-UTF-16-surrogate carrier boundary. These
facts do not amend A6's route names, limits, public schema or fallback rule.
Before any replacement or parity claim, the owner must add hosted coverage for
the inherited final-LF, duplicate/numeric differences and raw-surrogate carrier
decision while retaining the explicit owner-design gate above.

## Independent final review

The independent reviewer exact-read the final design blob
`8d87159148ffc43ff8a2d9e93023e868bcd394f1`, implementation-plan blob
`88575bbfaa3d04c2020fc71dec1141a6c0ca446d`, and pre-publication receipt blob
`369f978edf40a8c47fefd561b84209ca2dafcc29`. Disposition: **PASS, no blockers**.
The reviewer separately verified the immutable Core/JSON service and hook
sources above. Design lines 549–573 and 984–991, implementation lines 773–796
and 830–835, and the retained-surface receipt preserve existing behavior and
require separate owner design and hosted implementation evidence before
replacement or parity claims. This paragraph records that review after it
completed; its containing commit binds the final receipt bytes. Root reviewed
the same boundary and accepts this documentation amendment only.

## Adopted scope and implementation ownership

- Retain Android API 24+, ARMv7/ARM64/x86_64 product split APKs, the three-ABI
  AAB, existing functions and entry points. Introduce only the bounded
  product-local equality exception named above. Route names stay internal;
  they add no UI string, capability or protocol field. Non-Android behavior and
  incremental app-local editing remain unchanged.
- JSON selects before action startup using actual API, process ABI/bitness and
  installed product ABI/payload. Device-supported ABIs alone are insufficient.
  Unknown/mismatched identity fails explicitly. Apply one decision across
  product Run/preview, terminal check/format, document manual validate/format
  and product Tools format; inherited Core replacements remain owner-gated.
- `legacy-product` uses the existing real app-local implementation only for
  the approved API/process rows. It retains diagnostics, cancellation and
  user-approved apply behavior. It is not a legacy extension/cross-app profile.
- `shared-product` and the Android extension retain the exact trusted worker
  and same-ABI runtime/dependency bytes from accepted inputs. Missing, corrupt,
  incompatible or unaccepted payload is a failed package/execution gate.
  Startup, validation, timeout, cancellation and runtime failures remain shared
  results, with one execution and zero local retries.
- JSON stages/verifies approved shared payload in ordinary supported 64-bit
  outputs. It supplies selected-ABI comparisons for normal ARM64/x86_64 splits
  and device-targeted installed APK sets generated from the real AAB. Exact
  member sizes/hashes cover the complete worker/runtime/dependency set, common
  assets and installed native directory. The universal comparison APK alone
  cannot satisfy normal-product evidence. JSON publishes immutable producer,
  comparator, fixture and hosted-run receipts.
- The extension remains one universal arm64-v8a/x86_64 APK at API 29+ with its
  complete two-ABI inventory. No ARMv7 extension, split publication, new ABI or
  API-below-24 route is approved. Existing signer, lease, Next-UID and actual
  16 KiB-page runtime gates remain mandatory.
- Add acceptance row A47 and section 11 execution/vectors in `implement.md`.
  Source selector/comparator fixtures and successful compilation are not
  installed runtime evidence. Runtime records bind actual API, process ABI,
  installed output set and page size. ARM64/ARMv7 execution is not inferred
  from x86_64 execution.

## Preserved authority and evidence limits

Amendments 1–5 remain in force outside this explicit JSON product exception.
A5 package grammar, A4 opaque tokens, canonical JSON, schema numbers/shapes,
public fields/events/errors/capabilities, request/artifact limits and OHOS
behavior are unchanged. The signature-member classifier acceptance at
`3ae0f5b7648df0f3585cbdbb6fb2243b135383d2` remains in force. Link inputs,
HTTP preview ownership proof, preserved-binary acquisition and the canonical
ZIP/payload adapter remain separate unadopted proposals. This amendment
approves no Core dependency upgrade, runtime pin/rebuild, provenance exception,
release record, harness/uploader/verifier receipt, signing eligibility or
runtime availability.

This documentation unit changes only `design.md`, `implement.md` and this new
receipt. It supplies acceptance requirements, not green implementation,
package, device or release evidence. The drafting worker inspected source
text, immutable Git objects and hashes, and made documentation edits only. It
ran no local build, test, analyzer, formatter/lint, dependency installation,
product/emulator execution, artifact download, Git write or CI dispatch. Root
owns independent final review, Git publication, hosted validation and owner
notifications for the immutable receipt.
