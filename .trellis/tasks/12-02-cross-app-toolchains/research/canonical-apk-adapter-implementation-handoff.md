# Canonical APK adapter: implementation and adoption handoff

Date: 2026-12-04. Status: **source proposal only; adapter unadopted**.

## 1. Conclusion and immediate owner gate

Public classifier transport is ready. The next input is the **existing Python-owned real unsigned AGP universal diagnostic receipt**, not another producer. Root confirmed that diagnostic-only work is already authorized and requested the exact receipt from `w6T:p1`. Await root's forwarded receipt. This worker does not contact Python or other owners.

The pending decision is **not permission to start that diagnostic**. After its raw observations arrive, Next root must select the exact ZIP admission/row-loss policy and numeric verifier limits, with central review of the same source. In particular, root has **not** adopted either normative directory equality or a rule making raw `compare-inventory` optional/non-gating. Preserve all raw directory observations and every command result unchanged. Sections 4–5 enumerate the cases needed for that decision.

No adapter implementation, schema adoption, producer duplication, task activation or hosted dispatch follows from this file. Root owns Git, PRs, publication, hosted execution and downstream notifications.

## 2. Exact authority and evidence

Paths below use `T = .trellis/tasks/12-02-cross-app-toolchains/` in Next and `R = .trellis/tasks/12-02-toolchain-signing/research/` in central release.

| Input | Immutable identity and source evidence | What it establishes |
| --- | --- | --- |
| Current frozen contract | Next `67b384e0be946af43796852ceb920f15ee0b5c42` (A5); `T/design.md` blob `40c81bc0e2da3c9339ecaab8c0069627d92c637a`, lines 3–24; `T/research/amendment5-review-receipt.md:57–72` | A5 retains amendments 1–4 and explicitly leaves the canonical ZIP adapter unadopted. |
| Exact adapter proposal read | Next `610bb3a282fc2e1d5c23238952e9a16a490eca62`; `T/research/apk-payload-inventory-adapter-draft.md` blob `b31068877ce993e8f962ed8a11675c906e243895`, lines 105–183 | Proposed independent ZIP scan and full-APK-bound raw-row join; not frozen implementation policy. |
| Central bounded review read | Release `ddc8f3941921f8f45d4c0d84f5d2c987a551ca3c`; `R/classifier-canonical-adapter-proposal.md` blob `92e9d9dbd48ff40a3e169dfd1e43db9fe4c3b720`, lines 3–7, 27–68, 82–113 | No source-level join blocker; real AGP compatibility and implemented immutable-APK bijection remain adoption gates. It is not adoption or Stage C acceptance. |
| Frozen target | At A5, `T/release-gate/next-gate-contract-draft.md:206–245,284–306`; `T/release-gate/next-gate-records.schema.json:30–36,85–94,314–326` | Canonical `apk-entry-inventory/1` array of `{path,size,sha256}` for every non-signature regular member. Existing record keys/signing profiles remain unchanged. |
| Accepted public transport | Public `azurekiln2333/qflistudio-signing-tools`, repository ID `1482418527`, owner ID `43383580`, commit `a41ff44c81426da2fd8f0ace5d152984e6bbad8c`; Next receipt commit `f7e41b09b0816bfc15ac87f89d82c7b9b87cc369` | Both public source files are unchanged from accepted central classifier `3ae0f5b7648df0f3585cbdbb6fb2243b135383d2`. Transport does not supply canonical serialization. |

Next's durable transport record is `T/research/public-classifier-transport-receipt.md:8–31,55–65`, blob `f4f1b0716dace7641661a80c7ff999cef11aa3b0` at that Next receipt commit. Its recorded central durable receipt is `e0c0a6df8ae179d497943aab9cf7881677101232`, `R/public-classifier-transport-receipt.md`, blob `5626e8ea883d83751b6d6d7ad2935fdeae66bfe7`.

Public source pins, all at the full public commit above:

| Path | Git blob | Bytes | Raw SHA-256 |
| --- | --- | ---: | --- |
| `scripts/android_signing.py` | `e67af3ffe94ace80e3a53cfe587f4355929f9ec0` | 32241 | `0676d17520a6b9bb292baaf865cc42d60fea7dacdf5f37dd46ff6903d88de595` |
| `scripts/VerifiedJarMetadata.java` | `9303eae8579e2c4beab91a93c64c49a9612d5e15` | 7273 | `dfcac1891adde25a6fadcbe26e27863fa3f9429cba325132d7aaf790336ec037` |

The public commit status `central/public-classifier` is `success`, linked to central run `47188227945`/attempt 1, PR head `9aa4bf5755a84293d8cc6d6923b6404bf226f0ea`. Central main run `47213773775`/attempt 1 at `faa8f501992469467b38a23f7a8d6203f7db71a2` is also success. These are classifier/transport results, not adapter or Next gates.

**Historical gap correction:** proposal `610bb3a` predates central's genuine ignored-pair same-name mutation coverage. At central `faa8f501992469467b38a23f7a8d6203f7db71a2`, `scripts/check-android-metadata.sh` blob `b8453ddfc7c61ec16d8c8a0880761a9430795d16`, lines 501–592, changes both ignored SF/block byte strings under unchanged names and genuinely re-signs/verifies the detached SF. Run `47213773775`/attempt 1, job `144637922126`, logs `ignored-uppercase-mutated` at `2026-12-03T22:13:49.1334895Z` and the substantive-payload mismatch success marker at `22:13:50.8964478Z`. Keep that classifier evidence; it does not prove Next's scan/join/admission. No private test script is copied into public Next by this handoff.

## 3. Supported public API and proposed Next boundary

The actual public API is CLI-only (`a41ff44c…/README.md:14–50`; Python `:148–205,299–324,520–542,625–643,693–703`). Future hosted invocations are:

```text
python3 <verified-public-root>/scripts/android_signing.py inventory --apk <owned-candidate.apk> --output <new-candidate.raw.json>
python3 <verified-public-root>/scripts/android_signing.py inventory --apk <owned-test.apk> --output <new-test.raw.json>
python3 <verified-public-root>/scripts/android_signing.py compare-inventory --before <candidate.raw.json> --after <owned-test.apk> --output <new-comparison.raw.json>
```

- `--after` takes an APK, not JSON. `inventory` returns raw `{name,size,sha256}` rows, including explicit directories, sorted by `(name,size,sha256)`. The pretty JSON/final LF is not the canonical hash domain.
- Success is exit 0 and a newly written output. Failure is nonzero, including SigningError 1 or argparse 2. Never read a pre-existing output after failure. Raw mismatch diagnostic is `Android signing verification failed: APK substantive payload inventory changed during alignment or signing`.
- Keep both verified sources adjacent. Select JDK 17 and trusted build-tools `35.0.0` executables on PATH; SDK environment roots must resolve identically. The Java helper requires the regular, non-aliased `build-tools/35.0.0/lib/apksigner.jar`. Record exact runner/Python/JDK/tool versions and hashes later. No private-repo credential or source fallback is needed.
- Python imports, Java helper output, other subcommands and `--aligned-intermediate` are not supported producer interfaces. Do not import `payload_inventory` or add unsupported flags to public calls.
- With no signature-looking candidates, Python `:155–165` performs no signature verification and retains all members, including a lone JAR manifest. With candidates, normal whole-APK verification plus API-23 v1/helper authentication must succeed. Inventory exit 0 never establishes the unsigned/signed profile or expected signer by itself.

Proposed Next data flow, still awaiting policy selection:

```text
API/provenance-bound immutable APK → independent raw-header/type/byte scan Z
                                  → actual pinned CLI invocation → private raw R
Z + R + same full-APK identity → checked join → proposed regular projection
                                            → frozen canonical bytes/digest
```

Run in one trusted verifier context with no concurrent mutator. Bind source APK byte count/SHA-256 before and after scan/CLI/serialization and preserve original vs test-copy identity. Retain the owned handle/identity where possible. Repeated hashes are not a hostile same-UID sandbox.

Under the proposal, each raw row must join exactly one validated ZIP entry by unchanged decoded name, actual decoded size and actual lowercase SHA-256. Every explicit directory must be in raw output. An absent ordinary regular row or directory fails. Only exact envelope-shaped **regular** members omitted by that fresh successful trusted CLI invocation may be absent; filename shape alone never authorizes omission. There is no public authenticated omission-list API. Do not accept external/cached raw JSON as input authority.

The proposed projection removes only independently proven structural empty directories. It retains all regular rows, including size 0, and maps `path = name` without rewriting. Canonical key order is `path,sha256,size`; rows sort by Unicode-scalar path, UTF-8 without BOM/final LF or normalization. This describes the existing proposal, **not a newly selected directory comparison policy**.

## 4. Exact loss cases for root's decision

“Projection” below means the unadopted `610bb3a` projection. Raw observations and command exit codes remain evidence, never rewritten into a favorable result. `L1–L10` and `Z1–Z10` are local research labels, not new frozen acceptance IDs.

| Case | Raw CLI observation / source consequence | Projection/adoption issue to decide or prove |
| --- | --- | --- |
| L1: no explicit parent vs `assets/` plus identical `assets/a` | Raw adds `{name:"assets/",size:0,sha256:SHA256(empty)}`. Raw comparator returns mismatch if that is the only delta. | Projection would be equal only after independent directory validation. Decide whether this structural loss is permitted at the pair boundary; no policy selected. |
| L2: added/removed isolated empty `unused/` | Raw has/removes a real row even with no descendants. | Same proposed structural loss as L1; retain the row and exact raw comparison outcome in diagnostics. |
| L3: zero-byte regular `assets/empty` added/removed | Raw size is 0 with the empty-byte hash. | Must remain a payload entry; projection differs. `$defs/file.size>=1` describes evidence files, not permission to drop APK regular files. Root's implementation receipt must explicitly confirm this distinction. |
| L4: regular `a` becomes directory `a/`, or the reverse | Names/entry identity change, even when both decode to zero bytes. | Never strip `/` or merge identities. Projection loses/gains a regular file and differs; type/suffix conflicts fail admission first. |
| L5: permissions/timestamps or legitimate recompression/alignment change, regular contents unchanged | Raw name/size/hash may stay identical; it does not describe modes, extras or offsets. | Projection cannot attest those metadata. Both APKs must independently pass the chosen admission profile and separate alignment gates. |
| L6: unsigned APK contains lone `META-INF/MANIFEST.MF`; signing later uses/rewrites it as the verified JAR envelope | Source CLI retains the lone manifest. If the signed invocation classifies it as used, the later raw row is absent. | This can remove previously substantive regular content. Report exact names/hashes/classification outcomes; fail the proposed payload equality, not a name-based exception. Observe whether the real AGP diagnostic exhibits it; do not assume it does. |
| L7: unsigned APK contains any signature-looking SF/block candidate | Default CLI attempts verification; unauthenticated candidate material fails, even if provenance calls the APK unsigned. | Do not retry with aligned mode, delete/rename members or synthesize a baseline. Need an owner-selected admissible source profile or separately reviewed change if this occurs. |
| L8: verifier-used envelope vs ignored/unpaired/lowercase/mixed-case/unrelated META-INF | Only actually used exact envelope members are excluded. Ignored/unproved members remain or verification fails. | Keep retained regular rows. Same-name mutation/removal/addition must fail equality; central classifier coverage is not adapter coverage. |
| L9: caller-supplied raw JSON omits an ordinary member or directory, adds one, or forges size/hash | Such JSON is not accepted API output authority. Independent join also detects unmatched ordinary/directory rows or bytes. | Reject. Envelope-shaped absence is valid only from the isolated actual pinned invocation, not from a caller list or regex. |
| L10: APK changes or original candidate is replaced with re-signed test copy | Raw array carries no full-APK digest and cannot authenticate the subject. | Reject identity mismatch before eligible canonical output; bind original and test separately. No rebuild/copy substitution can repair a missing source. |

L1/L2 are the unresolved lossy projection cases, not instructions to ignore raw mismatch. L3/L4/L6/L8 are regular-payload changes that must not be hidden. L5 requires independent admissibility rather than inventing mode/extra fields in the frozen inventory.

## 5. Exact proposed admissibility cases

These are `610bb3a` policy requirements (`:119–154`), not claims that the public CLI checks them. Inspect **every** entry before signature exclusions. The diagnostic must show the actual source/align/sign observations; generated supplemental vectors cover forms absent from that real APK.

| Case set | Proposed admission / rejection |
| --- | --- |
| Z1: real files and names | Admit STORED/DEFLATED, ASCII without UTF-8 flag, strict UTF-8 when flagged, and absent/permission-only/regular type bits. Preserve valid distinct case, NFC/NFD and supplementary Unicode names; no normalization or case-fold collision rule. Retain empty regular files. |
| Z2: structural directories | Admit exactly one trailing `/`, valid nonempty stem and whole name <=240 UTF-8 bytes, decoded size/CRC 0, no decoded data, empty-byte SHA-256, consistent DOS/mode/suffix. An empty DEFLATE stream can have nonzero compressed size. `a/` plus `a/b` is valid. |
| Z3: false directories and links | Reject slash-terminated entries with data, repeated slash/invalid stem, S_IFREG plus directory marker, directory type without slash, symlink/FIFO/socket/device types, setuid/setgid/sticky bits, or conflicting DOS attributes. No signature-name exemption. |
| Z4: tree/identity ambiguity | Reject exact raw/decoded duplicates, duplicate directory stems, regular `a` plus `a/` or `a/b`, shared local-header offsets and overlapping indexed spans. Never extract to a host filesystem to resolve aliases. |
| Z5: raw decoding | Reject local/central raw-name mismatch, NUL/truncation, invalid UTF-8/scalars, non-ASCII with UTF-8 bit clear, alternate Unicode-path spelling. Reject `/a`, `../a`, `a//b`, `a/./b`, colon/backslash/control and over-240-byte names. Literal percent is not decoded. |
| Z6: ZIP structure and decoding | Single disk/non-ZIP64; count below the ZIP64 sentinel. Only methods 0/8. Flags mask `0x080e`, bits 1/2 only for DEFLATED. Matching local/central flags/method; valid bounded 12/16-byte descriptor when bit 3 is set. Check actual size/CRC, complete stream and no trailing compressed garbage. Reject encryption/reserved flags, unsupported methods, malformed/truncated/out-of-bounds records, contradictory sizes and ambiguous descriptors. |
| Z7: creator/attributes | Initial creators 0/3 only; DOS low-word mask `0x37`; POSIX type absent/regular/directory only, without `07000`. Observe actual producer values before selecting compatibility policy. Do not require S_IFREG on ordinary AGP files. |
| Z8: extras/alignment | Exact payload checks for `0x5455`, `0x7875`, `0x000a`, zero-length `0xcafe`, spelling-consistent `0x7075`, bounded STORED-only `0xd935` (power-of-two 2..32768, zero padding and actual data alignment). Admit valid local all-zero padding, including short 1–3-byte remainder; local and central extras need not equal. Reject duplicate/conflicting or unknown nonzero extras, ZIP64/link/type/encryption extensions and malformed nonzero tails. |
| Z9: signing block | Validate the bounded APK signing block immediately before CD separately; it is not a ZIP member or a blanket exclusion. Cryptographic/expected-signer checks remain independent. |
| Z10: limits/process/output | APK max remains 2147483648 bytes; name max 240 UTF-8 bytes. The proposal does not fix all decoded/resource limits. Before implementation, root must fix exact member-count, per-entry/total decoded-byte, raw-JSON/report-byte, memory, subprocess wall-time and captured-output budgets and termination rules. Observe actual universal fixture usage, then test each boundary and +1. Do not borrow project-snapshot/asset limits or invent numeric policy here. |

## 6. Existing unsigned AGP diagnostic prerequisite

Root has already authorized Python's diagnostic-only producer/profile. The exact receipt has not yet been forwarded here; root's requested `w6T:p1` receipt resolves that evidence gap. Do not dispatch, rebuild or independently request another producer.

Required contents to inspect in that receipt and its hosted API/log evidence:

1. Exact repository/owner IDs, producer source commit, AGP/Gradle/JDK/SDK/NDK pins, workflow path/ID, run/attempt, job IDs/conclusions, and **actual checkout commit**. Keep a PR event head separate from its synthetic merge checkout. Record exact artifact ID/API digest, member name/size/SHA-256 and package applicationId/version/ABI inventory.
2. A real AGP-built **unsigned universal** APK, containing both required native ABI payloads. Preserve the untouched output's hash and raw scan. Prove the unsigned state from source/configuration and observed signing structures, not merely a failing signature command; corrupt signing is not unsigned. Record expected verifier failure as failure, not signature success.
3. Per-entry raw local/central name bytes, flags, methods, creator, attributes/mode, sizes/CRC, offsets, descriptors and exact extra fields, plus decoded name/type observations. Preserve explicit directories, empty regular files, all META-INF members and actual alignment padding unchanged. Lack of a form in the real APK is not coverage of that form.
4. Public pair pinned above; both source byte/hash checks, exact Python/JDK/build-tools context and ordinary CLI calls/exits/output identities. No `--aligned-intermediate`, no private imports or producer-selected exclusions. Inventory success for the original unsigned APK is not authentication.
5. If the existing diagnostic also aligns/signs, preserve distinct runner copies and hashes for original unsigned, aligned and ephemeral-signed outputs. Inspect actual `zipalign -c -P 16 4` and whole signed-APK verification evidence; keep signer observations separate. Do not change the original, remove directories or lower production manifest SDK values to force a passing fixture.
6. Explicit L1–L10 observations, including “not present” rather than invented rows. Retain both raw arrays and exact raw compare result; any proposed regular projection/report must be separately labelled diagnostic and must not be emitted as an accepted gate receipt.

A real AGP diagnostic characterizes compatibility. It is not a Next-UID/action/device test, canonical-adapter acceptance, central production signature, Stage C acceptance or final producer eligibility. Missing content above is an exact follow-up question for root to route to the existing owner, not authorization for this worker to contact others or replace the APK.

## 7. Minimal later implementation slice — held, not assigned

These paths are **proposed new files**, not APIs present in Next. Source inspection found no Next `apk-entry-inventory/1` scanner/adapter. Existing `tool/ci/check_git_payload.py:155–188` checks selected Git native payloads, not all-entry APK admission or signature classification. Reuse the `tool/ci/` Python/test placement, not that checker as proof of this contract.

| Proposed file | Single responsibility / boundary |
| --- | --- |
| `tool/ci/apk_entry_inventory.py` | Next-owned raw ZIP parser, bounded streaming validation, actual public CLI subprocess, checked bijection and canonical serializer. Keep the full public pin/size/hash constants here or in already-reviewed runner setup, not a new release wire schema. No public-source imports. |
| `tool/ci/test_apk_entry_inventory.py` | Standard-library unit fixtures for Z1–Z10, L1–L10, immutable-identity checks, raw parsing and canonical bytes. Mocks prove parser/control flow only, never real crypto or AGP compatibility. No committed APK/key/generated outputs. |
| `tool/ci/check_apk_entry_inventory.sh` | Hosted-only integration harness consuming the **existing exact Python diagnostic subject** and verified public pair. Bind original/copies, record scan/CLI evidence and run real compatibility/crypto checks under root-approved policy. It does not build another producer or publish/promote an extension. |
| `.github/workflows/apk-entry-inventory-check.yml` | Later PR-triggered hosted units and approved compatibility job, SHA-pinned actions/source/tool closure, read-only minimum permissions and bounded evidence uploads. Root owns PR/CI dispatch; no release promotion or schema edits. |

Proposed single-APK Next CLI, **not an accepted interface**:

```text
python3 tool/ci/apk_entry_inventory.py inventory --apk <owned.apk> --expected-size <bound-size> --expected-sha256 <bound-hash> --classifier-root <verified-public-root> --output <new-canonical.json> --evidence-dir <new-private-evidence-dir>
```

No caller-supplied raw inventory, exclusion list or normalization flag. Caller separately enforces the frozen signing profile and expected signer. On success write a new canonical array and separately retained raw/scan/identity/command evidence. On scan/CLI/binding/limit failure, nonzero exit with no newly eligible canonical output. Pair-comparison behavior and promotion integration remain held until root selects the loss policy. No code here changes `payloadInvariant`, adds inventory keys, widens schema 1 or changes A5 package/token grammars.

Required hosted tests before a later adoption decision:

- Exact canonical bytes/digest: path and key scalar sorting, supplementary Unicode, quote/backslash escaping, literal non-ASCII/percent, zero integer, no BOM/LF; retain size-0 regular row. Keep evidence-file size distinct from member size.
- Raw join failures: ordinary/directory row omitted, extra/duplicate row/name/key, wrong size/hash/type/digest, noncanonical numeric lexeme, invalid scalar, stale output after nonzero exit, missing/mismatched public pair/JAR/tool roots, input replaced/mutated at each boundary.
- Z1–Z10 positives/negatives, including empty DEFLATE directory, metadata-only deltas, all proposed extras and real zipalign padding, ambiguous offset/descriptor/path cases and exact resource-limit boundaries. Apply checks to signature-looking entries too.
- L1/L2 raw mismatch retained with any diagnostic projection equality reported separately; L3/L4/L6/L8 substantive loss never hidden. Tests must not choose the unresolved raw-versus-projection gating policy implicitly.
- Real signed APKs retain ignored/unproved members and reject genuine same-name SF/block mutation through payload mismatch after successful verification. Use reviewed permitted fixtures/recipe; central private tests/logs are reference evidence, not a public helper API or adapter run.
- The original unsigned AGP universal subject and aligned/signed copies satisfy the selected admission profile with immutable identities. Record exact source/run/attempt/job/evidence hashes; mocks and a hand-built aapt2/ZIP fixture alone cannot replace the real AGP prerequisite.

## 8. Owner handoff and stop point

| Gate | State / exact next action |
| --- | --- |
| Public classifier/source transport | Accepted at `a41ff44c…`; no private transport work remains for this pair. |
| Real unsigned AGP diagnostic permission | Already authorized; Python owner is the existing producer. Await root-forwarded immutable receipt and inspect section 6 evidence. |
| Loss/admissibility policy | **Pending Next root decision** on L1/L2 directory-row loss vs raw equality/compare handling, confirmation of L3 empty-regular retention and L6/L7 unsigned-META-INF behavior, exact Z1–Z10 admission profile and numeric limits. No policy selected in this file. |
| Adapter work | No implementation or hosted adapter acceptance. Root must review the exact resulting plan, assign the minimal files, and authorize the existing task's execution step before code. |
| Adoption | Requires root's explicit exact-source policy/implementation review, hosted real-APK scan/join/canonical evidence, and central review of the same selected boundary. A doc/source review or diagnostic success is not the receipt. |
| Unchanged independent gates | Original candidate/run/attempt/artifact binding, signed APK current-signer trust, manifest/capability equality, ELF/ZIP alignment, actual Next-UID API29/16KiB execution, attestation writer trust, production signing, OHOS and preserved-acquisition approval remain separate. |

This worker writes only `T/research/canonical-apk-adapter-implementation-handoff.md`. Source/spec/task text, Git objects/metadata and GitHub API/log output were inspected. No local build/test/analyze/format/lint/install/validation, artifact download, Git write, CI dispatch or nested agent was run. Other workers' files and scratch files remain untouched. Root alone receives questions/findings and performs commit/push/hosted execution.
