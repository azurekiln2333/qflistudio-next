# Research: request-only OHOS revision-2 transport review

- Query: Do the exact revised proposal's negotiation and response rules close the prior source-review blockers without silently changing revision 1?
- Scope: internal, bounded exact-source review; no implementation or platform acceptance.
- Date: 2026-12-04

## Findings

**ACK for the bounded source design. The prior negotiation and reply-mapping blockers are closed in this revision. No remaining source contradiction was found in the reviewed scope.** Adoption remains a separate owner decision. The selected SDK/route serialization and real OS delivery evidence remain mandatory acceptance gates expressly required by the proposal.

### Exact reviewed files

| File | Immutable source | Purpose |
| --- | --- | --- |
| Core `.trellis/tasks/12-03-cross-app-toolchains/research/ohos-want-transport-proposal.md` | Commit `ca5d14c0add1a6ba34cf464cd185216f13ead5e4`, blob `85d970677835493c40d286f6ae69fbf724b80dc3` | Revised request-only revision-2 proposal, lines 1–431. |
| Next `.trellis/tasks/12-02-cross-app-toolchains/design.md` | Amendment 5 `67b384e0be946af43796852ceb920f15ee0b5c42` | Current authority. Its Android package-name change leaves the OHOS sections unchanged from amendment 4. |
| Core `interop/ohos/receiver/v1/receiver_host.ets` | Same Core commit | Existing authenticated request admission, completed negotiation recording, and correlated rejection. |
| Core `interop/ohos/receiver/v1/event_writer.ets` | Same Core commit | Existing revision-1 reply fields, canonical result JSON and full artifact metadata. |

The proposal still describes amendment 4 as current in its historical status text. This is a status-reference update for a future freeze, not an OHOS design conflict with amendment 5.

### Closed blockers and exact source evidence

| Concern | Evidence and conclusion |
| --- | --- |
| Unnegotiated new fields on the legacy probe | Proposal lines 54–58 expressly prohibit `supportedExtensionRevisionsJson` and all revision-2 advertisement fields in the legacy probe and revision-1 replies. Lines 60–68 permit only an explicit empty capabilities request after a validated revision-1 capabilities exchange. Lines 106–108 exclude old Java from that opt-in. The earlier bootstrap contradiction is closed. |
| Undefined opt-in identity, language and response correlation | Lines 70–97 fix every opt-in field/type, select `language` from the validated revision-1 language list, and fix the complete success reply. Lines 99–104 bind success to caller/receiver identities, version, capability digest and revision, with send/deadline checks. Lines 139–148 explicitly correlate a revision-1 rejection to the caller's outstanding revision-2 capabilities request and distinguish timeout from lack of support. These constraints are written in the proposal, not inferred. |
| Unspecified reply to an unsupported revision | Proposal lines 112–137 give an exact revision-1 `bad_request` terminal. This matches existing Core `receiver_host.ets:98–100,348–352` and `event_writer.ets:35–46,63–74`: authenticated correlated decode failure produces `failed`, exit 1, `confirmedStop=false`, `receiver_error`, empty text and canonical result JSON. No capability/artifact fields are added. |
| Incomplete request URI-envelope fields and digest domains | Proposal lines 164–177 fix the relocation, exact envelope keys/types and actual URI grant. Lines 199–233 fix reserved ZIP members, closed bound metadata, exact original `files` byte domain, envelope ZIP digest and independent quotas. Lines 237–265 require authentication, negotiation, busy/deadline checks, bounded copy/hash, exact metadata binding and independent project-file comparison before runtime. The old digest is retained; a ZIP hash cannot replace it. |
| Guessing native parcel size from JSON length | Lines 269–282 require the pinned SDK's native serialization for both Want and WantParams, count names/URI/MIME/flags/scalars, and require an actual route receipt for the 16384-byte overhead reserve. The proposal explicitly says unavailable measurement or bound leaves revision 2 unavailable. This is a concrete evidence gate, not a claimed platform proof. |
| Incomplete or lossy oversized replies | Lines 291–325 give the exact capabilities-overflow terminal. Lines 327–356 distinguish confirmed cleanup, settled unconfirmed cleanup, and unsettled cleanup; specify code/result/truncation fields; retain the lane/resources when unresolved; and bound the compact error itself. No descriptor-drop success or second callback is permitted. This closes the earlier reply-mapping blocker. |
| Accidental output-URI profile or legacy schema expansion | Lines 291–294 separate legacy Java's own response shape from extension replies. Lines 358–369 retain both full artifact descriptor documents and explicitly exclude a revision-2 output envelope. Lines 375–380 preserve separate legacy encoder/decoder paths. The proposal is request-only. |

### Relationship to the frozen contract

Next design sections 11.2, 11.3 and 12 remain the baseline: authenticated binding, original deadlines, one terminal callback, exact `files` serialization/digest, 256 KiB decoded project and 64 project files, input grant ownership, full output descriptors and independent output-grant expiry. The proposal explicitly identifies the revision-2 opt-in, execute-field relocation, ZIP metadata schemas and Want budgets as new amendment decisions (`proposal:382–403`). They are not existing production allowances.

The receiver's existing source already records a revision-1 negotiation only after the reply completes within its deadline (`receiver_host.ets:112–118`), and keys it by caller UID/token, receiver identity/version and capability digest (`:365–366`). The proposed revision dimension and separate envelope/hydration stage are future changes; this review does not claim they exist.

### Required evidence retained as gates

- Selected SDK/route native serialization must measure both Want and WantParams, prove the system/transfer overhead bound and enforce the full 81920-byte ceiling. The fixed reserve alone is not evidence (`proposal:269–282`).
- The selected ZIP writer must represent the admitted legacy input domain within the added metadata/wire quotas, including worst-case escaped metadata (`:217–228,413–419`).
- Hosted production behavior must exercise explicit opt-in rejection/confirmation, request-history correlation, stale identity/digest/generation, preparation cancellation and every oversized-reply cleanup branch (`:405–425`).
- Real OS delivery, grant visibility/revocation and system metadata overhead require pinned runtime/SDK evidence; host fakes do not establish them (`:424–425`).
- The separate OS metadata representation proposal is not selected or adopted by this review. A concrete route/profile binding remains required before its implementation acceptance.

## External references and related specs

- The proposal cites OpenHarmony docs commit `f41b9345badd47c7ab0c263344cd7f4b5a549afb` for the English 100 KB and Chinese API-23 200 KB wording. This review assessed the proposal's explicit evidence gate and did not re-audit external OS limits or SDK serialization APIs.
- Read Next `.trellis/workflow.md` and `.trellis/spec/frontend/interop.md`. The interop spec separates device acceptance from source/build evidence and preserves the legacy foreground and experimental background routes.
- Read exact source through GitHub Contents APIs and decoded text in memory. The proposal blob matched the supplied immutable blob. No product/build artifact was downloaded.

## Caveats / Not Found

- No adopted transport amendment, implementation acceptance, merged-green Core S3 pin, Next UID gate or runtime/device proof is supplied here.
- No code edits, Git operations, local build/test/analyzer/formatter/install, CI dispatch or artifact downloads were performed. Only this research receipt was written in the corrected existing Next task directory.
- This bounded result does not assert an independently proved SDK parcel-size implementation. That absence is already an explicit availability gate in the reviewed proposal rather than an omitted design rule.
