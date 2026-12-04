# JSON Android product applicability — amendment proposal

Status: **draft for exact-source review, not frozen or adopted**.
Next root proposes this bounded change to amendment 5. The separate link-input,
preserved-runtime, HTTP and OHOS proposals are outside this change.

## Authority and concrete problem

Predecessor: Next amendment 5, commit
`67b384e0be946af43796852ceb920f15ee0b5c42`, design blob
`40c81bc0e2da3c9339ecaab8c0069627d92c637a`.
The exact JSON source audit is `research/json-product-support-audit.md`.
It binds JSON `fe11307ddd16e5d4fac983165a2922b74b992988` and its source blobs.

The product retains Android API 24+, ARMv7/ARM64/x86_64 split APKs and its
three-ABI AAB. Its existing Android action selection reaches a shared host
which requires API 29+ and a 64-bit process. Normal product packaging does
not stage that backend, while the separate comparison workflow stages only
a two-ABI universal comparison APK. Platform applicability and package
payload integration are distinct failures; one correction cannot hide the other.

A5 design lines 112-123 require the standalone worker/runtime for advertised
JSON execution and explicitly exempt only incremental editor parsing. An
additional legacy product execution route therefore needs an amendment.

## Proposed normative decision

Retain the existing Android product support and approve one explicitly named
app-local route, `legacy-product`, for these product environments only:

1. API 24-28 on the product's already supported compatible installed ABI.
2. API 29+ with an actual 32-bit ARMv7 product process, including an ARMv7
   installation on a device that also supports ARM64.

Use `shared-product` for API 29+ with an actual supported ARM64 or x86_64
product process. These names are internal route identities for implementation
and test records, not new protocol fields, public capabilities or UI strings.
No new ABI, API below 24, cross-ABI emulation or non-Android route is introduced.

The JSON owner selects the route before starting the action, using the
platform API and actual product process ABI/bitness. Match that process to the
installed product ABI/payload; `Build.SUPPORTED_ABIS` alone is insufficient.
Failure to establish this identity is an explicit failure, never permission to
select legacy. Use the same selection for Run/preview, terminal check/format,
document manual validate/format and Tools format. Incremental editing retains
its existing app-local parser under A5.

`legacy-product` executes the existing real app-local JSON implementation and
retains its supported functions, diagnostics, cancellation and user-approved
apply behavior. It is a compatibility exception to standalone runtime equality,
not an extension profile or an advertised cross-app execution backend.

`shared-product` and the Android extension must package and execute the same
trusted standalone worker and same-ABI runtime bytes from the accepted pinned
inputs. Missing, corrupt, incompatible or unaccepted shared payload is a failed
package/execution gate. It never selects legacy. Once a shared action starts,
any startup, validation, timeout, cancellation or runtime failure remains a
shared result; no retry through the local parser is permitted.

No existing product output, ABI, minSdk support, operation or entry point may
be removed to satisfy this decision. The extension remains one universal
arm64-v8a/x86_64 APK at its existing API 29+ boundary. Its inventory/cardinality,
signer, lease, Next-UID and runtime gates remain unchanged.

## Normal package evidence

The ordinary product installer must stage and verify the approved shared
payload in each supported 64-bit product output. The ARMv7 output uses the
explicit legacy route; it is not given a substitute shared-runtime claim.

Compare the ordinary ARM64 and x86_64 split APKs, plus the corresponding
device-targeted installed APK sets generated from the real AAB, against the
same-ABI extension and pinned stage. Bind the complete trusted worker and
runtime/dependency member set with exact byte sizes/hashes. A selected-ABI
product projection is permitted for this comparison; it must not relax the
extension's two-ABI universal inventory. Account for common assets and the
installed native directory, not only `base/lib` or the AAB filename.

The existing universal comparison APK can provide additional evidence. It
cannot replace the normal split/AAB package and installed-route checks.
The JSON owner must publish immutable producer, comparator, fixture and run
receipts before claiming integrated shared support.

## Preserve resource behavior explicitly

This amendment changes platform applicability only. It approves no reduction
of an existing product surface's accepted inputs or complete formatted output.
The source audit records different existing units: editor/Tools admission uses
2 Mi UTF-16 code units, file Run/check uses 2 MiB bytes, and formatted output
uses 4 Mi UTF-16 code units. The present standalone adapter admits only 2 MiB
UTF-8 bytes. These domains are not equivalent.

The JSON owner must preserve the existing surface-specific limits and document
the execution admission used at each surface. Resolve the supported-product
worker's narrower admission through a separate reviewed implementation before
claiming parity. This text neither chooses a new worker envelope nor changes
cross-app request/artifact limits. Do not route by document size, retry legacy
after shared refusal, or label the multibyte-input mismatch as parity success.

Hosted parity compares outcomes over the declared common admission domain and
also tests each surface's retained boundary and explicit refusals. The semantic
corpus remains A5's duplicates, numbers, Unicode/surrogates, UTF-16 positions,
depth/nodes, formatting, full output, cancellation and stale-result rejection.

## Proposed acceptance row A47

| Vector | Required result |
| --- | --- |
| API 24 and API 28, each compatible product ABI | Select legacy before execution; retain manual validate/format, Run, terminal and Tools behavior |
| API 29+, ARMv7 product on a compatible ARM64 device | Actual 32-bit process selects legacy; device ARM64 support cannot select shared |
| API 29+, actual ARM64/x86_64 product process | Select shared; require matching installed payload and same-ABI worker/runtime equality |
| Unknown/mismatching process versus installed ABI | Explicit failure; no legacy selection based on missing identity |
| Supported 64-bit product missing/corrupt shared payload | Package/integration failure; no local retry |
| Shared startup error, invalid input, timeout, cancel or runtime failure | Preserve shared outcome, one action execution, zero legacy retries |
| Normal ARMv7, ARM64 and x86_64 APKs plus real AAB | Preserve all outputs and intended route; selected-ABI byte comparison covers each supported shared output |
| Device-targeted AAB APK set | Verify actual installed ABI/native directory/common assets and route, not just bundle inventory |
| Universal comparison APK alone | Insufficient normal-product evidence |
| Multibyte input accepted by prior text surface but over 2 MiB UTF-8 | Preserve that surface's admission; current adapter refusal is a parity gap, not an accepted new limit |
| Input/output boundaries, exact diagnostics and user apply | Preserve declared surface limits and A5 semantics; no partial format output or automatic source mutation |
| Extension availability/runtime proof | Unchanged A5 Next-UID/API29/actual-16KiB gates; no legacy cross-app profile |

Source-level selector and comparator fixtures can run before device coverage.
They do not establish runtime success. Runtime records identify the actual
API, process ABI, installed package/outputs and page size. ARM64 or ARMv7
execution is not inferred from x86_64 execution or successful compilation.

## Freeze and ownership

Next root owns the exact review, amendment design/implementation text and
immutable freeze receipt. JSON owns product selection, worker integration,
normal package staging/comparison and hosted product evidence. The shared
Core catalog/protocol, Next runtime and release owners retain their existing
boundaries. Before freeze, require independent source review and JSON owner
ACK of this exact proposal, especially the retained surface-limit obligation.

A later freeze would change only JSON product applicability/parity text and
add A47. No schema number, public field/event/error, capability, A5 package
grammar, runtime provenance rule or release record changes. It supplies no
Core dependency upgrade, preserved-runtime decision, signing eligibility or
accepted NextUID/harness/uploader/verifier receipt. Until that freeze, A5 is
the authority and JSON must not implement this proposal as an adopted rule.
