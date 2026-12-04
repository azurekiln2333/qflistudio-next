# JSON diagnostic artifact mapping — A5 source review

## Verdict

**ACK for the proposed mapping through the existing generic artifact contract.**
No contradiction with revision 1 amendment 5 was found in the bounded proposal:
consume the complete private worker reply, validate it, then publish an owned
0600 file with `id=json-diagnostics`, `type=diagnostics`, `abi=none` and
`runMode=none`. Publish a `formatted-document` only after successful format.
This needs no new public event, terminal field, artifact type or Next renderer.

This is a contract/source ACK, not an implementation or availability receipt.
The pinned worker does not create `json-diagnostics`; that is the proposed
native consumer's responsibility. Its immutable implementation and hosted
mapping tests remain required. No JSON-specific Next rendering is specified
or claimed here.

## 1. Scope and immutable sources

Only this new research file is owned by this review. The existing cross-app
task, design, implementation plan, specs, product code, workflows and other
agents' changes remain untouched. This is research within the existing task,
not a new task or an implementation activation.

All line references below use these exact Git objects:

| Label | Repository / immutable revision | Path / identity |
|---|---|---|
| A5 | `qflistudio-next@67b384e0be946af43796852ceb920f15ee0b5c42` | `.trellis/tasks/12-02-cross-app-toolchains/design.md`, blob `40c81bc0e2da3c9339ecaab8c0069627d92c637a` |
| W | `qflistudio-json@2c84379bada3415c0c2bc82e82e37c977ef34cdb` | `toolchain/json_worker.dart`, blob `e4f91e49d0c4736dd383179cf37acaa8ffa80e70` |
| J | Same JSON revision | `lib/json/json_toolchain_adapter.dart`, blob `d921cf4caf6b832a6c6c1653eda7e0fb6b6a0abe` |
| P | Same JSON revision | `lib/json/json_workbench.dart` |
| T | Same JSON revision | `test/json_worker_test.dart` |

The most recent commit touching either W or J at the requested source revision
is `981c45b3766ab1bb8195da7e88d54c109452f0b9`. Both pinned blobs are identical
to those at that commit.
Sibling Git objects resolve the full revisions. GitHub commit API reads confirm
all three source commits, including the A5 freeze. Review uses immutable source,
not the JSON owner's later dirty native/packaging files or a moving branch tip.

Immutable source links:

- [A5 design](https://github.com/azurekiln2333/qflistudio-next/blob/67b384e0be946af43796852ceb920f15ee0b5c42/.trellis/tasks/12-02-cross-app-toolchains/design.md)
- [Private worker](https://github.com/azurekiln2333/qflistudio-json/blob/2c84379bada3415c0c2bc82e82e37c977ef34cdb/toolchain/json_worker.dart)
- [Product adapter](https://github.com/azurekiln2333/qflistudio-json/blob/2c84379bada3415c0c2bc82e82e37c977ef34cdb/lib/json/json_toolchain_adapter.dart)
- [Worker tests](https://github.com/azurekiln2333/qflistudio-json/blob/2c84379bada3415c0c2bc82e82e37c977ef34cdb/test/json_worker_test.dart)

## 2. Comparison with existing A5 rules

| Proposed behavior | Finding and exact evidence |
|---|---|
| One complete UTF-8 JSON object, no LF, at most 65536 bytes | W:7-10 explicitly calls this a private protocol. W:24-31 writes one reply without LF. W:75-96 bounds the complete encoded object before formatted output. W:150-167 emits exactly `valid`, `failure`, `message`, `problems`, including the bounded internal-failure reply. T:121-159 checks full-stream decoding, no literal CR/LF, closed keys and exit correspondence. This is not the public JSONL grammar. |
| Preserve parser positions | J:16-34 defines zero-based, half-open UTF-16 offsets and one-based line/UTF-16 column. J:94-113 projects the product parser's positions. P:133-139 counts CRLF as one line break. T:416-432 covers CRLF, an earlier supplementary character and EOF. A5:909-913 requires JSON parity including source positions; there is no competing A5 byte-offset convention. |
| Native consumer validates the full reply, then creates the diagnostic artifact | Compatible with A5:864-879: `diagnostics` already exists and must be delivered as a verified regular file. W does not implement this publication. It creates only `formatted-document.json` on successful format (W:98-104,117-147). Native validation/publication remains a consumer gate, not a delivered source claim. |
| `id=json-diagnostics`, `type=diagnostics`, ABI/runMode `none` | The ID satisfies A5:218-236's decoded opaque ASCII grammar. A5:864-879 admits the type and `none` values, subject to the selected action profile and actual bytes. The runtime's device ABI does not turn a JSON document into executable output. ID is not a path and must not generate one. |
| Complete formatted document only after format success | W:98-104 and J:55-61,115-133 match A5:907-913. Validate produces no formatted file. Invalid input or failed formatting produces no complete document. Import cannot overwrite source; apply remains a separate user-approved action. |
| Generic Next artifact route only | A5:823-832 admits `artifact`, not a new `diagnostics` or `result` event. A5:864-879 requires descriptor/file verification, not JSON-specific rendering. The artifact body is owner-specific data; A5 does not define these four keys as a universal diagnostics schema. |
| Keep operation result separate from document validity | A5:849-860 defines public terminal/exit rules and known error codes. J:50-61,127-132 explicitly permits `valid=true` with `failure=outputTooLarge`; J:74-91 permits `valid=null`. Artifact presence or `valid=true` alone therefore cannot establish successful format. |

A5 action semantics stay unchanged: `validate` and `format` use `mode=document`
(A5:322-323). A diagnostics output does not turn either into `analyze`, and
neither diagnostic nor formatted-document output satisfies `compile`
(A5:871-879). The delivered platform profile must declare every emitted output
type for its action (A5:198-214,877-878). Adding actual capability content follows
its existing revision/freeze rules; this ACK does not advertise an empty or
unimplemented profile.

## 3. Required native consumer validation

These are requirements for the owner consuming W's stdout, not a request for
Next UI code.

### 3.1 Complete private response and semantic consistency

1. Own the worker process, finite input and both output drains under the original
   session deadline. Collect at most 65536 response bytes. Reject overflow rather
   than retaining a parseable prefix. Await EOF, process exit and output cleanup;
   a closing brace alone is not completion.
2. Strictly decode UTF-8 and parse exactly one complete object. Reject BOM/framing
   bytes inconsistent with W's reply, literal CR/LF, a second object, trailing
   non-object data, partial JSON, duplicate decoded keys at any depth, unknown
   keys and missing keys. JSON escaping counts toward the raw byte budget.
   Escaped newlines in a message are not literal protocol line delimiters.
3. Require exactly `{valid,failure,message,problems}`. `valid` is boolean or null.
   `failure` and `message` are string or null. `problems` is an array. Require each
   problem to have exactly `{message,startOffset,endOffset,line,column}` with a
   string message and checked integer coordinates, without float rounding or
   string/boolean coercion. Validate the whole object before publishing anything.
4. Check the action, failure classification, private child exit and artifact
   eligibility together. W:105-114,164-167 and J:74-133 establish this table:

| Private `failure` | `valid` | Private exit | Problems / message | Formatted-document eligibility |
|---|---|---|---|---|
| null | true | 0 | Empty problems, null message | Required only for successful `format`; absent for `validate` |
| `invalidJson` | false | 1 | Nonempty parser problems and nonempty message; this pin returns one problem | None |
| `invalidUtf8` | null | 2 | Empty problems, nonempty message | None |
| `inputTooLarge` | null | 3 | Empty problems, nonempty message | None |
| `outputTooLarge` | true | 4 | Empty problems, nonempty message; `format` only | None |
| `internal` | null | 70 | Empty problems, nonempty fixed internal message | None |

Reject unknown or inconsistent combinations. Do not infer invalid JSON from
`valid=null`, or format success from `valid=true`. Malformed UTF-8 has no decoded
JSON position (J:84-91); invent no problem range for it. Product node/depth/number
refusals retain the product classification instead of being reinterpreted by a
second parser (P:567-632).

Offsets refer to the captured input as decoded by the worker, not UTF-8 byte
indices or Unicode-scalar counts. Check `0 <= startOffset <= endOffset <=`
that decoded source's UTF-16 length. This worker reports one code unit after a
non-EOF start and an empty range at EOF (J:104-107). Line and column start at 1;
retain the parser's CRLF handling and BOM-decoding behavior. Do not normalize
line endings or shift offsets for supplementary characters. Messages are
source-derived semantic strings, not paths or opaque identity tokens. Do not
apply capability-document NUL/token restrictions or normalize their contents;
for example a duplicate key is interpolated into a message (P:588-589).

### 3.2 Owned publication, terminal mapping and formatting

- After complete validation and confirmed worker exit/output cleanup, including
  consistent nonzero semantic outcomes, create the diagnostic file exclusively
  inside the owned session output tree, with the expected UID and mode 0600.
  Use no-follow regular-file checks and compute size
  and SHA-256 over the same complete bytes that will be imported. Preserve the
  accepted worker reply, not a truncated text rendering. The canonical relative
  descriptor `path` is separate from `id=json-diagnostics`; this review assigns
  no new filename. Preserve session/generation fencing before publication.
- Deliver the complete A5 descriptor: `id`, `path`, `type`, `size`, `sha256`,
  `abi`, `runMode`. Include diagnostics in each action's declared outputs if it
  can emit this artifact. Neither this descriptor nor its ID grants filesystem
  access. 0600 is owned-file hygiene, not isolation from hostile same-UID code
  (A5:669-673).
- Never forward the private reply verbatim to driver stdout. Public stdout
  remains LF-terminated `qfli-toolchain/1` events with correlation and sequence.
  A 65536-byte artifact body is not a 65536-byte JSONL text frame: wrapping and
  escaping can exceed that frame ceiling (A5:833-847). Only its descriptor needs
  to travel in the public `artifact` event.
- Keep private classifications inside the owner payload. `invalidJson`,
  `invalidUtf8`, `inputTooLarge` and `outputTooLarge` are not new public
  `error.code` values. The owner must document its terminal mapping using the
  existing public grammar and known codes (A5:849-860). The private worker's exit
  2 for invalid UTF-8 is not the public driver's pre-accept rejection rule.
  Document processing follows public `accepted`; any admitted run still has one
  real terminal and a matching driver exit. A file never substitutes for that
  terminal, and a nonzero operation must not be silently reported as exit 0.
- Validate/reopen `formatted-document.json` only for a consistent successful
  format. Check ownership, regular/no-follow status, complete UTF-8 bytes, size,
  hash and effective product/artifact limits. Reject unexpected files or missing
  required output. A partial/leftover file, worker crash, pipe failure, exit
  mismatch, cancellation or timeout cannot promote formatting output. In
  particular, W:29-31 can fail the reply pipe after file creation; file existence
  alone proves nothing. Source apply remains explicit and separate.

## 4. Required Next consumption — generic artifact boundary only

The frozen route must authenticate the session/lease, enforce the existing
closed JSONL event grammar, sequence and terminal/driver-exit agreement, and
verify all descriptor fields against the selected platform/action. Reopen the
canonical relative output path without following links. Check regular-file
confinement, actual size, SHA-256 and the effective 64-file / 32 MiB aggregate
limits before import (A5:864-879). Import only the verified owned bytes. Do not
trust a path string, ID or descriptor hash without opening the file.

Treat both documents as non-runnable data with ABI/runMode `none`. A failed
operation can have useful diagnostics without a successful formatted document.
A5:842-847's bounded text retention does not permit truncating an artifact and
calling it complete. No new `valid`, `failure` or `problems` keys go on public
`done`/`error`. No markers, Problems-panel integration, JSON-specific Dart model,
editor range navigation or automatic apply is requested by this review. The
ACK does not assert that Next's generic importer is already delivered or green.

If a later consumer interprets the body, it must use the owner-agreed complete
schema and the UTF-16 input snapshot described above after artifact verification.
That is not an authorization to implement such a consumer in this task.

For OHOS reuse, the body does not replace `resultJson`: A5:1390-1404 defines
that terminal object as lifecycle/exit/cleanup data. Typed output retains the
section 7 descriptor and authenticated bounded read-grant import rules, not a
large Want text parameter (A5:1429-1451). The 15-minute grant TTL and independent
runtime cleanup remain unchanged. JSON input remains capped at 256 KiB/64 files
on OHOS, even though W accepts up to 2 MiB privately (A5:1456-1460).

## 5. Existing hosted evidence and remaining gate

Read-only GitHub evidence for the requested source:

- Run [47199967928](https://github.com/azurekiln2333/qflistudio-json/actions/runs/47199967928),
  attempt 1, `pull_request`, head
  `2c84379bada3415c0c2bc82e82e37c977ef34cdb`: `completed/success`.
- Verification job
  [144588572226](https://github.com/azurekiln2333/qflistudio-json/actions/runs/47199967928/job/144588572226),
  “Enforced dependency lock, analyzer and product tests”: `success`.
  The pinned workflow runs its tests at `.github/workflows/app-installers.yml:62-69`.
  Hosted log entries include UTF-16/CRLF/EOF at `2026-12-03T20:52:34.4701181Z`,
  format-limit validity at `20:52:41.5682202Z`, complete diagnostic byte boundary
  at `20:52:42.4281222Z`, and UTF-8 diagnostic overflow at
  `20:52:43.2026332Z`. Test sources are T:416-453,560-632.

Those checks exercise the committed private worker/product sources. They do
not prove the proposed native diagnostic artifact publication, an integrated
Next importer, same-ABI product/extension runtime equality, Next-UID two-APK
execution, 16 KiB runtime behavior, OHOS grant delivery or official signing.

**Remaining gate for root/owner:** supply the immutable native consumer and
capability-output mapping, then record green hosted producer/consumer tests
covering the requirements in sections 3–4. Include 65535/65536/65537-byte replies,
multibyte/escaped diagnostics, duplicate/unknown/missing keys, invalid types,
second/trailing/partial objects, exit/semantic mismatch, null validity,
format-limit `valid=true`, CRLF/supplementary/EOF ranges, unexpected/link/changed
files, digest/size failures and cancellation before promotion. Capture exact
source SHA, run/attempt, job conclusions and artifact hashes on GitHub. Existing
A5 availability, runtime-parity, device and signing gates remain separate.
Root owns review acceptance, commit/push and hosted execution.

## 6. Activity boundary

Read existing `AGENTS.md`, task artifacts and applicable Trellis specs before
writing. Inspected source/Git metadata, GitHub commit/run/job API responses and
remote log output only. Wrote only this research file. No local build, test,
analyze, format, lint, install or validation command ran. No artifact was
downloaded. No Git write, CI dispatch, task mutation or nested agent ran.
