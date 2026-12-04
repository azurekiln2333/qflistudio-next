# Next gate provenance contract — amendment 1

Status: **ADOPTED CONTRACT SHAPES, IMPLEMENTATION ACCEPTANCE PENDING.**
Originally reviewed in release commit `21805d9fdb77d5c4eabfe4e928a6cbb41c768399`.
Next adopts these shapes under revision 1 amendment 1. The filename is retained
for source provenance and links. Use the immutable amendment commit as the
contract pin. This adoption authorizes implementation, not release eligibility.

Base contract: Next `8be1e97651bd7a3ebd64e1ef2018bd5328b8ee5c`,
`.trellis/tasks/12-02-cross-app-toolchains/design.md` §§2.1, 3, 5.1, 13.1–13.3;
`implement.md` S7 and A28/A33/A34/A36. This amendment closes the record shape and
candidate/gate/promotion cycle; it does not claim that a driver, reusable
workflow, test, artifact or attestation already exists.

## 1. Review files and compatibility

- `next-gate-records.schema.json`: adopted closed JSON Schema 2020-12;
  select `$defs/provenance`, `$defs/gateReceipt` or `$defs/promotionReceipt`.
  `$defs/runtimeBuildReceipt` additionally fixes separately produced runtime
  provenance; it is not another extension-release selector.
- `next-gate-provenance.example.json`: synthetic candidate producer record.
- `next-gate-receipt.example.json`: synthetic Next gate record.
- `next-gate-promotion.example.json`: synthetic post-upload promotion record.

All IDs, source revisions including `contractSha`, sizes, runtime inputs, job
results, certificate fingerprints and digests in the examples are illustrative,
not observed evidence. The repeated `a` contract SHA is a placeholder and must
be replaced by this amendment's immutable commit. The examples are pretty-printed views, not
canonical wire bytes. No example establishes release eligibility. No local
build, test, analysis, restore, emulator, artifact download or validation was run.

Preserve root manifest `schema:1`, `branch:"main"` and every existing entry.
`androidToolchain` still has **exactly** `workflow`, `artifact`, `files`,
`applicationId`. Resolve all four values and the repository/toolchain mapping
from the frozen catalog and `.github/release-artifacts.json` at `producer_sha`.
Do not add receipt URLs, run IDs, refs, pins or gate flags to that entry.
The `recordType` and receipt shapes are adopted by amendment 1;
`schema:1` does not retroactively add keys to records pinned to the old freeze.

## 2. Acyclic records and artifact names

For suffix `cpp`, version `1.2.3`, run R and attempt A:

| Output | Exact name / members | Writer |
|---|---|---|
| Candidate artifact | `qfli-toolchain-cpp-android-candidate-R-A` | producer `toolchain_candidate` |
| Candidate members | `packages/qfli-toolchain-cpp-1.2.3-android-arm64-x64.apk`, `toolchain-provenance.json`, `SHA256SUMS` | producer |
| Package evidence artifact | `qfli-toolchain-cpp-android-package-R-A` | Next `package_checks` |
| Probe report artifacts | `qfli-toolchain-cpp-android-probe-api29-R-A`, `qfli-toolchain-cpp-android-probe-x86_64-16k-R-A` | corresponding Next probe job |
| Gate evidence artifact | `qfli-toolchain-cpp-android-gate-R-A` | Next reusable workflow `receipt` job |
| Gate members | `next-gate-receipt.json`, inventoried evidence, `next-gate-receipt.sigstore.json`, `SHA256SUMS` | Next |
| Final artifact | **`qfli-toolchain-cpp-android`**, original frozen exact name | producer `toolchain_promote` |
| Final members | Exactly the three candidate members, each byte-for-byte unchanged | producer |
| Promotion artifact | `qfli-toolchain-cpp-android-promotion-R-A` | producer `toolchain_promote` |
| Promotion members | `toolchain-promotion.json`, `toolchain-promotion.sigstore.json`, `SHA256SUMS` | producer |

Use the catalog suffix, not necessarily the language: Lua → `script`, Python
→ `pyflow`. `toolchain_id` is the catalog primary language ID (`lua`, `python`,
etc.), not an arbitrary package or caller-supplied suffix.

The candidate record describes original APK bytes and build inputs. It contains
**no candidate/final artifact ID, gate receipt, gate success, or final digest**.
Those identities do not exist when the candidate is hashed. The gate receipt
references the uploaded candidate artifact; it does not reference its own
artifact ID/digest. After uploading evidence, the reusable workflow returns
its API artifact ID/digest. The final upload happens next; only then can the
separate promotion record reference both final and gate artifacts. The promotion
record never references its own containing artifact ID/digest. Each detached
attestation signs a JSON file, not the ZIP that contains that attestation.

`SHA256SUMS` uses lowercase hex, two spaces, canonical relative path, LF, sorted
by path, and exactly one line for every other regular member; never a checksum
of itself. No duplicate paths, omitted members, extras, links, absolute paths or
traversal. Candidate/final each have exactly two checksum lines: **214 bytes**
for the declared cpp example paths (two 64-hex hashes, two-space separators and
LF terminators). The final Actions ZIP is a new archive: **its API archive digest
need not equal the candidate archive digest**. Equality is required for every original member,
including APK, provenance and SHA256SUMS. Gate/promotion archives include their
detached bundle in their checksums, without a hash cycle.

## 3. Same caller run graph and reusable workflow interface

Caller job keys are `toolchain_candidate` → `toolchain_gate` →
`toolchain_promote`. The middle job is a job-level reusable workflow call:

```text
uses: azurekiln2333/qflistudio-next/.github/workflows/android-toolchain-gate.yml@<full40>
```

The full commit must equal `next_sha`; no tag, branch, shortened SHA, dispatch,
`workflow_run` handoff, caller checkout default, or cross-run receipt reuse.
The Next-owned workflow checks out Next code at that exact commit and Core at
`core_sha`. It obtains these pins and `contract_sha` from the reviewed trust
policy, not by trusting an arbitrary caller's purported expected identity.
Caller run workflow SHA and called workflow SHA are different identities.

Required workflow inputs (all strings; no executable/script/path overrides).
These are checked transport values, **not caller-selectable expectations**:

| Input | Interpretation / only permitted source |
|---|---|
| `producer_repository` | catalog producer; must equal active `github.repository` |
| `producer_sha` | full source SHA; must equal active `github.sha` |
| `producer_run_id` | active `github.run_id`, positive decimal |
| `producer_run_attempt` | active `github.run_attempt`, positive decimal |
| `candidate_artifact_id` | `needs.toolchain_candidate.outputs.candidate_artifact_id` |
| `candidate_artifact_sha256` | `needs.toolchain_candidate.outputs.candidate_artifact_sha256` |
| `candidate_apk_sha256` | `needs.toolchain_candidate.outputs.candidate_apk_sha256` |
| `candidate_job_id` | `needs.toolchain_candidate.outputs.candidate_job_id` |
| `candidate_run_attempt` | `needs.toolchain_candidate.outputs.candidate_run_attempt` |
| `contract_sha` | reviewed trust-policy contract commit |
| `core_sha` | reviewed trust-policy Core commit |
| `next_sha` | reviewed trust-policy Next checkout AND reusable workflow commit |
| `toolchain_id` | frozen catalog primary language ID for the active repository |

The caller's immutable YAML must have `toolchain_gate.needs: [toolchain_candidate]`
and each artifact/subject/job/attempt `with` value must be **exactly** its
corresponding `needs.toolchain_candidate.outputs.*` expression above, not an
expression with a fallback. The reviewed `toolchain_candidate` job maps these
job outputs directly to its `upload_candidate` step outputs, respectively
`artifact-id`, `artifact-digest`, `subject-sha256`, `job-id`, `run-attempt`.
`upload_candidate` denotes the required reviewed upload wrapper: it freezes
read-only staging, hashes the exact APK, invokes the pinned artifact uploader,
and emits the uploader's actual ID/digest plus that subject hash and the
attempt-scoped API identity of its executing job. The underlying uploader's
archive outputs are never fabricated by the wrapper. Plain lowercase hex
upload digests must match the REST `sha256:<hex>` suffix. The wrapper and exact
action pins are implementation-receipt inputs required before eligibility,
not an already implemented action or a prerequisite for writing its source.

No artifact ID/hash/job output may come from `workflow_dispatch`, an environment
variable, another input, a repository variable, a literal, a caller override,
a name/latest search or an earlier job/attempt. Reviewed source must exclude
post-upload output rewriting and writes to staging after hashing. An uploader
failure emits no usable job outputs. Require candidate output attempt = active
attempt and candidate API job ID in this attempt; a partial rerun's inherited
`needs` values fail even when GitHub reports the dependency as successful.

The same rule applies **inside** Next, not only at the caller boundary:

| Consumer binding | Required reviewed source chain |
|---|---|
| both probe jobs' prepared artifact ID/digest, package report subject hash, producing job ID/attempt | `needs.package_checks.outputs.*` -> `steps.upload_package_checks.outputs.*` |
| receipt package artifact ID/digest, report subject hash, producing job ID/attempt | `needs.package_checks.outputs.*` -> same upload step |
| receipt API29 report artifact ID/digest, report subject hash, producing job ID/attempt | `needs.probe_api29.outputs.*` -> `steps.upload_probe_report.outputs.*` in `probe_api29` |
| receipt 16 KiB report artifact ID/digest, report subject hash, producing job ID/attempt | `needs.probe_16k.outputs.*` -> `steps.upload_probe_report.outputs.*` in `probe_16k` |
| caller promotion candidate identities | `needs.toolchain_candidate.outputs.*` -> `upload_candidate` |
| caller promotion gate artifact ID/digest, receipt subject hash, writer job ID/attempt | `needs.toolchain_gate.outputs.*` -> reusable workflow outputs -> `jobs.receipt.outputs.*` -> `steps.upload_gate_evidence.outputs.*` |
| promotion final artifact ID/digest | its own `steps.upload_final.outputs.*`, after exact original-member upload |

Use five explicit output fields on each package/probe upload job:
`report_artifact_id`, `report_artifact_sha256`, `report_subject_sha256`,
`report_job_id`, `report_run_attempt`; map them respectively to the reviewed
upload step's five outputs in the order defined for `upload_candidate`.
`receipt.needs` must include `package_checks`, `probe_api29`, `probe_16k`;
probes must directly need `package_checks`; `toolchain_promote.needs` must
include both `toolchain_candidate` and `toolchain_gate`. The inherited original
candidate inputs remain bound to the reviewed caller `needs` chain in every
reusable job. There are no independent `with` parameters to replace reports.

Required reusable outputs, assigned only after evidence upload:
`receipt_artifact_id`, `receipt_artifact_sha256`, `receipt_subject_sha256`,
`receipt_writer_job_id`, `receipt_run_attempt`, mapped directly to the
`upload_gate_evidence` step's five outputs through the receipt job and workflow
outputs. Failure produces no usable receipt outputs. No `passed=true`,
`eligible=true` or historical output satisfies the gate.

**Writer verifies both ends.** Gate writer and promotion/release verifier inspect
the exact reviewed caller/reusable YAML at their declared commits for these
unconditional direct output/`needs` mappings, conditions, step identities and
permissions. Execution writers separately compare their actual received output
values with attempt-scoped job API records, exact artifact metadata, downloaded
ZIP digests and exact report/receipt subject bytes. Release checks the resulting
authenticated receipt bindings against those immutable source mappings and
independent API/archive/member truth; it does not claim to retrieve `needs`
values from REST. The jobs/artifacts REST APIs expose neither `needs` output
values nor an authenticated uploading-job field; never claim that an API query
alone proves those mappings. A producer source/workflow
not approved by the trust policy cannot self-approve its own output bindings.
The signed gate record binds candidate ID/archive hash/APK hash/build job and
each package/probe's exact archive ID/digest, subject `{path,size,sha256}`,
`uploadStepId` and completed job. Report headers must agree on producer
repository/SHA/run/attempt, producing job ID/key, candidate archive ID/hash and
original APK hash, pins, generated plan digest and profile. Download the exact
reported subject from the exact output artifact; compare its hash with both
the `needs` subject output and receipt `report.subject`, not just the archive.
Reject a correct archive paired with a replaced report or a correct report
paired with another job/attempt. All these equality checks are mandatory.

Normalize boundary IDs to JSON integers 1..9007199254740991, rejecting sign,
whitespace, leading zero, exponent, fractions, overflow and boolean values.
Keep `longVersionCode` a canonical decimal string 1..9223372036854775807.
`sourceSha`, `coreSha`, `nextSha`, `contractSha` are exactly 40 lowercase hex.
At the artifact API boundary accept only `sha256:<64 lowercase hex>` and store
its suffix as `sha256`; missing/unsupported API digests fail, without guessing.

Before any untrusted package probe, gate code queries caller run, exact attempt
and candidate artifact APIs; verifies repository numeric identity/full name,
workflow path/ID, source SHA, `head_branch`, allowed event, current attempt,
candidate ID/name/run/head SHA/expiry/API digest; hashes archive and all members;
then checks SHA256SUMS, normalized provenance, package identity and catalog.
The active caller is still running, so do **not** require overall run success
inside the gate. Require completed successful candidate/package prerequisites
from this attempt. Release later requires a completed successful whole run.

## 4. Closed normalized JSON and hash domains

Every object is closed (`additionalProperties:false`) and every listed field
is required unless the schema explicitly says otherwise. Wrong type, unknown
key/enum, duplicate key, invalid UTF-8/Unicode, NUL, floating/exponent numeric
lexeme, noncanonical number, array duplicate or noncanonical path rejects the
**whole** record. JSON Schema alone cannot detect duplicate input keys, lexical
integer spellings, equality across records or API truth; the hosted validator
must enforce the semantic rules below in addition to schema validation.

Wire canonicalization matches the frozen capability rule: strict UTF-8 without
BOM; recursively sort object keys by Unicode code point, no insignificant
whitespace, array order retained, literal valid non-ASCII, only required JSON
string escapes (quote/backslash/control; lowercase hex for other controls),
integers in shortest decimal spelling, no Unicode normalization, no final LF.
A parsed record must re-encode to its original wire bytes. Arrays representing
sets are unique and sorted as specified below; observations retain schema order.
Producer and verifier must freeze shared canonicalization vectors in hosted CI.

| Digest/key | Exact bytes / meaning |
|---|---|
| artifact `sha256` | downloaded Actions archive bytes, equal API `digest` suffix |
| file `sha256`, APK `sha256` | exact uncompressed member/file bytes, never a reserialization |
| `manifestSha256` | raw `assets/qfli-toolchain/manifest.json` APK member |
| `capabilitiesSha256` | frozen canonical complete dual-profile capability document |
| runtime `source.sha256` | pinned acquired source archive/snapshot bytes |
| runtime `buildInputs.sha256` | raw Git blob bytes at `buildInputs.repository`, `buildInputs.sourceSha`, `buildInputs.path`, fixing versions/options/patches |
| runtime `outputs` | final same-ABI runtime member bytes after strip; both ABIs |
| `payloadSha256` / `*PayloadSha256` | canonical `apk-entry-inventory/1` JSON array described below |
| `testPlanSha256` | canonical generated per-candidate execution-plan bytes at `testPlan.executionPlan.path`; NOT a fixed Next source-file hash |
| `testPlan.generator.sha256`, `testPlan.testCatalog.sha256` | raw Next Git blob bytes at their explicit repository/sourceSha/path |
| certificate arrays | sorted unique SHA-256 of DER **current** signer certificates |

Canonical relative paths use `/`, at most 240 UTF-8 bytes, no empty/`.`/`..`
component, slash prefix, drive colon, backslash, controls, links or prefix
collision. UTF-8 length/control checks are semantic constraints beyond schema
code-point length. All file sizes are nonnegative integers bounded by schema;
APKs, artifacts, source inputs and evidence files are nonempty. Runtime inputs
are unique/sorted by `id`; output files by `(abi,path)` and cover both ABIs;
file inventories by `path`. `revision` is a full commit for `kind=git`, an exact
version for `archive`; URI is credential-free HTTPS.

`runtimeInputs[].buildInputs` is a repository-file descriptor, not a path
relative to an unspecified checkout/artifact. Read the raw file through the
Git tree/content API or exact-SHA checkout at **its declared repository and
full `sourceSha`**; verify byte count and SHA-256 before parsing. Never read a
same-named file from Next, the caller's default working directory or branch
HEAD. For `producer:null`, its repository/SHA must equal the enclosing APK
producer's repository/sourceSha: that runtime is built inside this attempt.
For a separate producer, they must equal `producer.identity.repository` and
`producer.identity.sourceSha`. Paths are data only; the gate writer never
executes the build-input file. All referenced recipe/patch/lock/source files
must be individually immutable and hash-inventoried by that file; reject
unresolved branch URLs, floating dependencies and omitted transformation data.

A separately built runtime additionally requires `producer.identity`, exact
`artifact` ID/archive digest, signed `provenance` subject, detached `attestation`,
expected authenticated writer, `buildJob`, `writerJob` and reviewed
`uploadStepId`. On the hosted verifier, independently resolve that repository's
numeric identities, exact source/workflow/run/current attempt and successful
build/writer jobs; inspect its pinned reviewed upload graph; download only that
artifact ID, check API/archive/member digests and safe inventory, then verify
the detached signature over canonical `$defs/runtimeBuildReceipt` bytes.
Check the certificate caller/signer/source and exact-attempt invocation policy
from §6 against that separate producer, not against the enclosing APK run.
Its signed runtime ID, source archive revision/hash, buildInputs repository/SHA/
path/size/hash, build job and every `(abi,path,size,sha256)` output must equal
this runtime entry and the downloaded files. Re-read buildInputs at the
separate source SHA independently even if it is also in the artifact. Both ABI
outputs must equal the actual candidate APK's declared runtime members after
strip. This contract requires the separate producer to provide those final bytes;
no unrecorded post-acquisition strip/rebuild/patch is accepted. A different
transformation chain needs an explicit reviewed provenance amendment.
Missing signature/source identity/output, stale attempt or an unapproved
runtime workflow fails; never resolve a latest native artifact. Same-run
runtimes still require source/input verification and actual APK output hashes;
`producer:null` never means missing provenance.

`apk-entry-inventory/1`: a canonical array of `{path,size,sha256}`, sorted by APK
member path, covering **every** non-signature regular APK member, including
AndroidManifest.xml, resources, all native/data files, capability/asset manifest
and unrelated META-INF resources. Reject duplicate/ambiguous ZIP members.
Only apksigner-verified JAR signature metadata at exact signature paths and the
APK signing block are signing envelope, not payload; do not exclude all of
META-INF or arbitrary caller-declared files. Freeze an exact signature-member
classifier and negative vectors before implementation. ZIP container offsets,
alignment padding and recompression can change; uncompressed payload member
names/sizes/hashes cannot. Manifest/capability digests must also match explicitly.

## 5. Next probe and receipt semantics

Next may build Next and instrumentation from `next_sha` plus fixed `core_sha`;
**never rebuild the extension as a substitute for the candidate APK**. Retrieve
exact candidate by ID/digest, preserve original three members read-only, copy
APK to runner scratch, align/sign only that test copy with a new ephemeral
common debug key, and sign Next/instrumentation with the same key. Record both
original `candidateApk.sha256` and different `testSigning.extensionApk.apk.sha256`.
Verify candidate/test payload inventories equal, current signer sets equal,
APK identity/version/ABI unchanged, real signatures and ZIP/ELF alignment.
The producer may be unsigned or debug; `signing.currentSignerSha256` is empty
iff unsigned. Its old signer need not equal the new ephemeral test signer.
No debug or test signature is evidence of central release signing.

Next reusable jobs: `package_checks`, `probe_api29`, `probe_16k`, `receipt`.
Deterministic public job names are in the example. Receipt writer queries
completed probe/package jobs in the exact attempt; it does not claim its own
future success in its JSON. Caller promotion and release independently require
the receipt writer's terminal success. No continue-on-error, skipped/cancelled/
neutral/unrun/unknown gate, always-success aggregation or empty matrix passes.

Required probes, in this order:

1. `api29`: x86_64 API **29**, observed 4096-byte pages (API29+ policy baseline).
2. `x86_64-16k`: x86_64 API >=35, actual **16384-byte** pages.

Record exact image package/revision/download SHA-256, Next/extension installed
UIDs, driver UID/path, extension nativeLibraryDir, all executed action and
command names, job ID and hashed report. The Next app process must start the
extension driver; driver UID equals Next UID and differs from extension UID;
real executable path is inside extension installed nativeLibraryDir. Observe
page size from that app/child process; an emulator property or ELF alignment
alone does not prove 16 KiB runtime. adb can install/collect evidence but cannot
replace Next-origin launch with shell/run-as. No executable copied to writable
storage, target-SDK lowering, extension-Java loading or launcher bypass.

The test plan is **generated per candidate**, not checked in as a fixed plan.
`testPlan.kind` is `generated-per-candidate`; `testPlan.generator` and
`testPlan.testCatalog` are explicit repository-file descriptors whose repository
is Next and `sourceSha` is `pins.nextSha`. Read and verify their raw Git blob
size/hash at that exact commit. The reviewed test catalog inventories case IDs,
source/fixture paths and raw hashes at that same Next commit; verify the entire
transitive test-source closure. Example implementation paths are illustrative;
actual paths and hashes must be fixed in the reviewed implementation receipt
before any gate result is accepted. The record schema is fixed by this amendment.

Before either probe, pinned `package_checks` code deterministically generates
`testPlan.executionPlan` (example: `evidence/execution-plan.json`) from those
sources, the frozen catalog/pins, producer identity, exact candidate artifact
ID/archive hash/APK hash, raw manifest digest and full canonical dual-profile
capability document. It contains these inputs, both required profiles, every
expected action/command and the ordered required positive/negative case IDs
with source/fixture digests. It contains no later receipt/artifact identity,
observed UID/result, ephemeral signing key or nondeterministic clock value.
Wire bytes use §4 canonical JSON without BOM/final LF. `testPlanSha256` is
SHA-256 of **that generated file's exact canonical bytes**, and equals
`testPlan.executionPlan.sha256` and the listed evidence member hash. Generator
and test-catalog source-file hashes are separate domains; neither equals or
substitutes for the generated-plan digest by definition. Receipt writer and
release verifier regenerate the expected plan from those pinned inputs, compare
bytes/hash, and compare both reports' actual case IDs/results to the plan.
No caller-supplied plan file or fixed-plan hash replacement is accepted.

Require every advertised Android action/command in both profiles, plus relevant
S7/§13.3 positive/negative cases (signers including
history/multisigner rejection, assets/leases, protocol, I/O/EOF, cancellation and
child/grandchild cleanup, command parity and nested PATH when declared). Parse
real reports/exit codes; require no skipped/missing cases. `executedActions`
contains actual executed names, not caller assertions. An empty supported-action
set cannot establish an available extension. Raw reports, package inventory,
plan, signer/zipalign output, UID/path/page observations and bounded stdout/stderr
are hashed evidence members. ARM64 is packaging/static evidence only here, not
ARM64 execution. OHOS device gaps and full multi-extension integration remain
separate frozen acceptance gates; this receipt does not erase them.

`packageChecks` and each probe's `report` use the closed job-evidence shape:
`artifact`, `subject`, `uploadStepId`, `job`. Require distinct exact artifact IDs
and deterministic role/profile/run/attempt names from §2. Package/probe uploads
also have SHA256SUMS inventories. Verify these checksum-control files in their
original archives, do not copy/merge them into the gate, and generate the
gate's own SHA256SUMS. Every other member (subjects and auxiliary evidence)
must be copied byte-for-byte into the gate archive and listed in `evidenceFiles`;
reject conflicts, omissions or extra uninventoried files. The package artifact
contains the prepared test APKs,
payload inventories, generated execution plan, package report and raw static
verification evidence; probes consume only this exact artifact via `needs`.
Probe artifacts contain their exact canonical report subject and any bounded
raw evidence, never a caller-selected substitute.

`evidenceFiles` lists every aggregated evidence member exactly once. Receipt,
detached bundle and SHA256SUMS are outside that list to avoid recursion; each
report subject, test APK and payload inventory reference must resolve to a
listed member with identical size/hash. The generated plan follows the hash
rule above; it is **not** required to be byte-identical to a checked-in Next
source file. No raw OIDC token, private key, keystore, password or credential is
an artifact/log member. Secrets use runner temporary storage and always cleanup.

## 6. OIDC-authenticated writer, not self-attested JSON

Hash equality, artifact name, run success, job display name and an OIDC token
printed into JSON **do not authenticate who wrote a receipt**. Required profile:
`github-oidc-sigstore-v1`, detached signed provenance for the exact canonical
receipt file, with GitHub OIDC issuer `https://token.actions.githubusercontent.com`
and public-good Sigstore verification for public producer repositories.
Never upload the raw bearer token. Gate receipt signer is the **Next reusable
workflow**, not just any workflow in the caller repository. Promotion signer
is the producer workflow's reviewed `toolchain_promote` job.

Require independently verified certificate identity/claims (or verifier's
cryptographically authenticated equivalent), not predicate strings alone:

| Verified identity | Gate receipt expectation | Promotion expectation |
|---|---|---|
| caller/source repository and stable repository/owner IDs | catalog producer | same producer |
| source revision/ref | `producer_sha`, `refs/heads/main` | same |
| caller workflow config path/revision | catalog producer workflow at producer SHA | same |
| signer workflow path/revision (`job_workflow_ref` / `job_workflow_sha`) | `azurekiln2333/qflistudio-next/.github/workflows/android-toolchain-gate.yml@next_sha` | producer workflow at producer SHA |
| authenticated invocation | exact producer run ID **and attempt** | same |
| runner environment | GitHub-hosted | GitHub-hosted |
| attested subject | receipt file SHA-256 | promotion file SHA-256 |

Use a pinned official verifier/trust root and check signer workflow **and full
signer digest**, source digest/ref and invocation URI. In verified certificate
terms, compare `BuildConfigURI` / `BuildConfigDigest` to the **caller** workflow
and producer SHA, and `BuildSignerURI` / `BuildSignerDigest` to the **signing**
workflow. For the gate, signer is the pinned Next reusable workflow while caller
is the producer workflow; promotion is non-reusable here, so both identities
refer to the producer workflow at producer SHA. Apply URI/ref spelling from the
reviewed policy and compare the full digest separately; do not confuse the
caller's SHA with `nextSha` or accept a branch URI without its signer digest.

Run pinned cryptographic verification first, select the result that verifies
the exact expected subject hash and identity, and obtain authenticated
certificate `RunInvocationURI` from **that same verification result and its
verified leaf certificate**. Require exact equality with
`https://github.com/{producer.repository}/actions/runs/{runId}/attempts/{runAttempt}`
and `writer.authentication.invocationUri`. Never read the invocation only from
predicate `invocationId`, a raw/unverified bundle/JWT, a different certificate,
another verification result or the JSON's expected identity. With multiple
attestations, every accepted binding must belong to one coherent verified
subject/signer/certificate result; never union claims across results. If the
chosen verifier does not expose an authenticated required certificate claim,
fail and close the hosted verifier-profile blocker, not downgrade the check.

Never accept only an owner, a branch SAN, a signature by the ephemeral Android
key, an unverified JWT decode, or caller-filled `writer.authentication`. The
normalized JSON records state expected bindings; the detached attestation must
independently prove them. No missing attempt, historical invocation or run-only
matching is accepted.

OIDC proves workflow identity, not YAML job key. Map writer/probe job IDs using
the reviewed immutable workflow graph plus unique deterministic job names and
attempt-scoped API records. Restrict attestation permission and signing logic to
the reviewed writer job. Receipt signing runs on a fresh hosted job, never in
the process that executes candidate native code; do not execute downloaded
scripts or deserialize executable state in the signer job. Re-parse bounded
untrusted reports and verify all prerequisites/subject bytes independently.
The candidate-testing jobs get no reusable signing credential, no central key,
no write token beyond minimum artifact upload scope, and no receipt-signing
OIDC permission. No `secrets: inherit` or token forwarding to candidate code.

**Eligibility blocker to close on hosted CI:** prove that the chosen pinned GitHub
attestation action/verifier preserves authenticated reusable signer commit,
caller config/source and run-attempt invocation identity, including a rerun
negative. If a required claim is absent, eligibility fails; do not substitute
self-reported predicate values. Next/release root must pin the implementation
pins, verifier policy and tamper vectors with that evidence. Public producer
attestations are sufficient inputs to the private release verifier; no private
release-repository attestation entitlement is assumed by this contract.

## 7. Promotion and independently checked public API truth

Promotion requires `needs.toolchain_gate.result == 'success'` plus successful
Next package/probe/receipt jobs from **this** attempt, using all five direct
receipt output bindings in §3 and comparing both original candidate `needs`
outputs and the gate record's candidate bindings. Download receipt by output
ID, verify API ZIP digest/SHA256SUMS, exact receipt subject output, detached
attestation, all record equalities, job conclusions and current caller head/
attempt again. Download original candidate by exact ID/hash, verify three
members anew, upload those unchanged members once under original final selector;
never upload the re-signed test APK. The reviewed `upload_final` step must be
the only source of final artifact ID/digest in the promotion record. After API
final ID/digest is known, create/sign/upload the promotion receipt. Missing or
failed post-upload promotion leaves the final artifact **ineligible**.

Release resolves immutable source SHA first and reads manifest/catalog at pinned
revisions. It uses public REST metadata and hosted-only downloads:

```text
GET /repos/{owner}/{repo}/actions/runs/{R}
GET /repos/{owner}/{repo}/actions/runs/{R}/attempts/{A}
GET /repos/{owner}/{repo}/actions/runs/{R}/attempts/{A}/jobs?per_page=100  [paginate]
GET /repos/{owner}/{repo}/actions/runs/{R}/artifacts?per_page=100        [paginate]
GET /repos/{owner}/{repo}/actions/artifacts/{id}
GET /repos/{owner}/{repo}/contents/.github/workflows/{workflow}?ref={sourceSha}
```

Check overall/current/exact-attempt `status=completed`, `conclusion=success`,
`run_attempt=A`, `head_sha=sourceSha`, branch main, expected repo and workflow
path/ID, non-PR event (`push` or reviewed main `workflow_dispatch` only), no
merge-ref. Check `referenced_workflows` includes expected Next path/ref and SHA;
also inspect pinned caller YAML `uses`, `needs`, conditions and permissions.
Do not treat run-level referenced_workflows alone as a job/attempt binding.
Match API jobs' numeric IDs, `run_id`, `run_attempt`, head SHA, exact names and
terminal success to candidate/probes/receipt/promote graph. JSON `jobKey` is a
policy mapping; the jobs API does not itself expose a YAML job key or workflow
file for each job. Runner metadata plus attested runner identity must agree.

**Artifact metadata has no authenticated run-attempt or uploading-job field.**
Do not invent `workflow_run.run_attempt`, infer attempt from artifact name, or
use timestamps as sole proof. Bind archive/member IDs+hashes to authenticated
gate/promotion records, exact-attempt successful jobs and reviewed writer graph.
Check exact API artifact IDs/names/digests/size/expiry and workflow_run repo/run/
head SHA. A single exact final name, attempt-specific candidate/gate/promotion
names and distinct artifact IDs are required. Creation times should fit the
recorded job windows but are only consistency checks.

After all downloads and immediately before central signing, re-read current
run/attempt and exact artifacts: a concurrent rerun or identity drift fails.
Central signing retains original filename, source records and all identity
associations, verifies actual APK/package/runtime/payload gates independently,
uses Next's current central signer set, then records new output hash and release
signing run. Producer/test hashes never stand in for a signed output hash.

## 8. Reruns and failure table

Every new attempt must **rebuild/reupload a fresh candidate**, rerun the full
Next gate and upload a fresh receipt/promotion; inherited `needs` outputs or an
old successful job from GitHub's partial rerun are insufficient. Downstream-only
reruns fail attempt equality even if GitHub shows the prior dependency success.
Do not copy an earlier candidate into a new artifact and call it fresh evidence.

If any previous attempt already uploaded the immutable frozen final name, the
current rerun fails closed: start a **new workflow run** for another eligible
final. Do not delete/overwrite an old artifact, use upload `overwrite:true`,
change the frozen selector, or accept duplicate exact names. This preserves
§13.1 identity and avoids relying on undocumented artifact namespace behavior.

| Condition | Required outcome |
|---|---|
| candidate exists, gate absent/unrun/failed | candidate only; no final eligibility |
| fabricated job name or self-written successful receipt | reject writer authentication / graph |
| caller replaces `needs` artifact/subject output, or report archive/subject/job disagrees | reject reviewed output chain and exact-attempt evidence |
| fixed Next source hash substituted for generated execution-plan hash | reject plan source/domain/bytes |
| buildInputs read from wrong repository/SHA or separate runtime source/output unverified | reject runtime provenance |
| invocation taken from predicate or a different verification result | reject writer authentication |
| API digest, APK digest or original member changes | reject integrity |
| substituted rebuilt extension or test-signed APK promoted | reject original hash/payload bindings |
| 4 KiB emulator labelled 16 KiB, shell UID or missing action | reject execution evidence |
| old attempt receipt, prior `needs` output, same SHA different run | reject attempt/run identity |
| final upload exists but promotion/signature missing | final ineligible |
| unknown field, signer lineage-only match, missing claim/report | reject whole record/gate |
| old frozen final name blocks a later attempt | new run required; no overwrite |

## 9. Source evidence and pending implementation validation

Read-only API observations on 2026-12-02 (not toolchain acceptance):

- Next historical run `46075414029`: run API returns `run_attempt:1`, exact
  workflow path, head SHA/branch and `referenced_workflows`; attempt jobs API
  returns job `id`, `run_id`, `run_attempt`, `head_sha`, labels, runner metadata,
  conclusion and steps. It does not return YAML `jobKey`.
- Next artifact `15584075769` metadata returns archive `digest:sha256:...`, size,
  name, expiry and workflow_run ID/repository/head SHA; no attempt/uploader job.
  This unrelated artifact is not a candidate or gate receipt.
- `gh attestation verify --help` documents reusable signer workflow/digest,
  source digest/ref, `--deny-self-hosted-runners`, and warns that predicate
  contents can be workflow-controlled; certificate/timestamp identities require
  separate policy verification.
- GitHub attestation docs: <https://cli.github.com/manual/gh_attestation_verify>,
  <https://github.com/actions/attest-build-provenance>,
  <https://docs.github.com/en/actions/security-for-github-actions/security-hardening-your-deployments/about-security-hardening-with-openid-connect>.

Before any eligibility claim: record exact workflow/upload-wrapper/attestation/
verifier pins, generated-plan/test-catalog paths and all test-source hashes in
a reviewed immutable implementation receipt;
run hosted schema/canonicalization fixtures, direct-output/source-substitution
negatives, separate-runtime verification, all API/rerun/tamper negatives,
actual API29/16KiB probes and writer-authentication vectors (including wrong
same-run attempt and mixed verification-result certificate claims); record
SHA/run IDs and conclusions in Trellis. Until then these contract files permit
implementation but establish no green harness, valid receipt or eligible APK.

### Research handoff review

The three extension examples were manually read against their selected schema
branches and the cross-record rules: shared producer/pins/APK/member identities,
package/probe archive+subject+job bindings, generated-plan descriptor/hash domain,
Next reusable signer versus producer promotion signer, and distinct final versus
candidate ZIP digests. Repeated digit digests and all sizes/IDs remain synthetic,
not hashes computed from these pretty-printed examples. This was text review
only; no local parser/schema validator, test, build, analysis or download was
run. Root retains the index, commits, pushes and hosted validation.
