# Preserved-input policy: owner decision

**READY for Next w6D:p1 and release w82:p1. No policy or adoption is recorded here.**

## Decision required

**Next w6D:p1 and release w82:p1 must choose whether the exact two Dart SDK 3.13.5 binaries below may enter a later opaque-input acquisition policy despite incomplete historical build provenance.** If yes, name the independent root/bootstrap authority that will authenticate policy selection.

| Option | Disposition |
| --- | --- |
| **B — bounded preserved acquisition (recommended)** | Review the drafted separate route for current acquisition/transformation only. No activation before real independently selected P/I/T, a later freeze and hosted evidence. |
| A — retain A5 source-build-only acceptance | Require a real current-attempt source build or authenticated separate source-build producer. New runtime bytes need explicit Dart/JSON owner review; no automatic rebuild or SDK upgrade. |
| H — hold | Keep preserved runtime-input serialization, contract candidate publication, promotion and availability closed. |

Permission to prepare an inactive PR/source/package is **work-scope permission**, not release `runtimeInput` or P/I/T adoption. This note grants no additional authorization.

Frozen Next A5 `67b384e0be946af43796852ceb920f15ee0b5c42`, `design.md:12–25`, leaves preserved acquisition and canonical adaptation unadopted. `release-gate/next-gate-records.schema.json:143–153` still requires `id,source,buildInputs,producer,outputs`. `release-gate/next-gate-contract-draft.md:248–282` requires an actual build: acquisition cannot satisfy `producer:null` or manufacture a historical `runtimeBuildReceipt`.

## Recommended bounded policy text — proposed, not approved

> Accept only the two input tuples below for explicit Dart/JSON consumers, with lower historical assurance. Authenticate current observation and complete byte-bound transformation, not original compilation or reproducibility. Preserve the source-build branch unchanged. Activate nothing before independent bootstrap, real P/I/T descriptors, a separately reviewed contract freeze and hosted acceptance.

Input repository: `azurekiln2333/qflistudio-dart`, repository ID `1393981234`, owner ID `43383580`; release ID `447373505`, tag `native-sdk-inputs-3.13.5`. The tag is a locator, not immutable approval.

| ABI | Filename | Asset ID | Bytes | SHA-256 |
| --- | --- | ---: | ---: | --- |
| `arm64-v8a` | `dart_3.13.5_aarch64.deb` | `755817233` | `96044396` | `430f2daab52d5b6b8c08f80a2f12a370f959f671a0943399d15c9f8c01709163` |
| `x86_64` | `dart_3.13.5_x86_64.deb` | `755816295` | `137226804` | `5efd7777afcc7697d093f0d4c9cc4a87c8722cebf6c30e6a44a2be5c64be1872` |

Both ABIs are mandatory. Changed bytes, asset/release/repository identity, mirror or SDK require renewed review. Asset API metadata matches these sizes/digests and reports `uploaded`; no bytes were downloaded.

- Consumers: Dart `application-build.yml` / `com.azurekiln.qfli.dart.toolchain`; JSON `app-installers.yml` / `com.azurekiln.qfli.json.toolchain`. Keep frozen selectors and separate candidate/gate/promotion chains (`design.md:1483–1489`).
- Preserve the draft's history states: resolved build closure, historical attempt and signed build receipt `missing`; reproducibility `unestablished`. A current signature or API observation does not rewrite them.
- P = input policy, I = complete implementation policy, T = independently root-authenticated external selector of **both** five-field raw-Git descriptors. Require `T -> P -> I -> caller` and `T -> I`, without caller/candidate-selected policy or future-pin cycles.
- Bind all SDK outputs and nested data/layout bytes to actual APKs. JSON needs its own same-run product binding, complete same-ABI runtime **and trusted-worker** equality and parity (`design.md:112–123`); acquisition never approves its worker.

## Actual source pins, not policy pins

Paths prefixed `N/` are under Next `.trellis/tasks/12-02-cross-app-toolchains/`. Paths prefixed `R/` are under release `.trellis/tasks/12-02-toolchain-signing/research/`. `D/` and `J/` denote `.trellis/tasks/12-02-cross-app-toolchains/research/` in Dart and JSON respectively. Line references below are at the named immutable commits, not branch tips.

| Owner/source | Immutable pin and relevant evidence |
| --- | --- |
| Dart owner provenance | `0ebec5fd7f0d93b9ba6fc1d4a8a2a32343c20baa`, `D/preserved-sdk-provenance.md:63–87`, blob `e40ae533fbc00a0e1c20761c2528b3ded009fd6c`, 4461 raw bytes, SHA-256 `2e66f2fa8b88c2d467db153c9c042879aa38849d482e71ceed1f0197aac40720`. Records missing build provenance and closed candidate publication. |
| Dart input lock | `59799506469c856a1ca135509f0555a303331cd1`, `native/dart-sdk/android/packages.lock.json`, blob `e11be5cc9e7a3dd5373f72afe74bb591fce07f3f`, 1175 raw bytes, SHA-256 `966a15febf9e302204557d4953ad230847f7bc2a879054bb3a554d1ba4b1a81e`. Evidence, **not P or I**. |
| JSON committed boundary | `a4df5f356c2b1a1bd1922ac2fddcd5d94f3a3b30`, `J/amendment-5-and-diagnostics.md:61–67`, blob `5c9f356610b2cd522f580bd3a5f78303cb5e4923`, keeps provenance open. `3b9110599bda48e3780ebac1a5435181183b83f3`, `J/amendments-2-4.md:49–62`, rejects acquisition as `producer:null`. Neither supplies an approved runtime pin. |

**JSON immutable runtime/transform source is missing.** At inspected JSON HEAD `77bbbe9ae5ad2e2cb50417f2b0c671f14b140826`, `git status --short` reports `??` for `toolchain/android-runtime/runtime.lock.json`, `tool/ci/prepare_json_runtime.py`, `J/android-runtime-provenance.md` and `J/runtime-preparation-log.md`. `git ls-files` has no entries and `git log --all -- <path>` returns no commits for these paths. JSON's root must commit/review those actual bytes and supply full source/raw-file descriptors. Do not label the working-copy files with HEAD's SHA.

Pinned review inputs supporting option B:

| Review input | Exact source and scope |
| --- | --- |
| Closed preserved draft | Release `4cae11d82149d614887f8d5b762ebf5a2876ef65`, `R/preserved-binary-amendment-draft.md:102–139,151–170,329–350,386–456`, blob `01fb9eaf88d48e6db5fce1c3dd79228845a9cd10`: exact allowlist, lower assurance, output binding and separate JSON obligations. |
| P/I/T implementation proposal | Release `685fcbb3047243c1f5a9b29926815e9b213f9c92`, `R/preserved-implementation-policy-proposal.md:17–24,90–110`, blob `ad890f69a8bc007ea2a16a97a295491d06f70e75`: independent root, acyclic selection and missing real implementation pins. |
| Grounded identities | Release `2d6724836f6162928097a37e0cf6d2743f250fbb`, `R/preserved-policy-identities.md:19–55,93–114`, blob `46970aefb86adcd7b3f37fc95a000dca06c8a98f`: actual Dart descriptors/asset identities, explicitly not independently approved P/I/T. |
| Next architecture review | Next `71735857d4143fe07749acd6f84b10c2a0f4e2d9`, `N/research/preserved-acquisition-next-review.md:9–17,35–36`, blob `a93d6609abf442e6289ea1939f91b563f1819c7e`: no architecture blocker in that draft; no implementation/policy/adoption acceptance. |

Those research files' older authority labels do not supersede frozen A5.

## Remaining gates, in decision order

1. **Owner decision:** Next + release record B, A or H. For B, name the independent adopted root and authenticated external-selector mechanism/owner. No such bootstrap pin is supplied by the inspected records; bootstrap needs separate review before a valid P can exist.
2. **Real P/I/T:** obtain JSON's missing immutable source, complete caller/writer/upload/job/attempt and transformation/tool/action/runner closure, official verifier/trust-root pins and hosted acceptance. Publish I, then P, then independently selected external T in the pinned acyclic order. Synthetic examples and product workflow IDs are not implementation pins.
3. **Acceptance:** later contract/parser freeze, actual two-ABI acquisition receipts/inventories and each consumer's own Core/Next-UID, API29/16-KiB, signer/action/promotion evidence, including JSON product/worker equality. Root owns all hosted execution.

**Classifier transport is accepted, not a blocker:** `azurekiln2333/qflistudio-signing-tools@a41ff44c81426da2fd8f0ace5d152984e6bbad8c`; central receipt `e0c0a6df8ae179d497943aab9cf7881677101232`, `R/public-classifier-transport-receipt.md:3–6,30–40,65–84`, records credential-free transport and successful PR/main checks `47188227945` / `47189070271`. No private credential is required; this is not P/I/T bootstrap or runtime acceptance.

**Canonical adapter remains unadopted:** Next `610bb3a282fc2e1d5c23238952e9a16a490eca62`; release review `ddc8f3941921f8f45d4c0d84f5d2c987a551ca3c`, `R/classifier-canonical-adapter-proposal.md:82–89`, still requires real-APK ZIP/AGP compatibility and an implemented full-APK-bound bijective join. Raw `{name,size,sha256}` is not canonical `{path,size,sha256}` evidence. Choosing B closes neither this gate nor Stage C.

Scope of this handoff: this research file only. No schema/code/adoption, Git write, CI dispatch, local validation, artifact download or nested agent.
