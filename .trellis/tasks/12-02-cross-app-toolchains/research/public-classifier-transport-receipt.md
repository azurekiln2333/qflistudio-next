# Public classifier transport receipt

Date: 2026-12-04  
Scope: read-only GitHub metadata/source verification; this receipt records transport and classifier evidence only. It does not adopt the ZIP adapter or establish a Next release gate.

## Public source pin and repository inventory

GitHub API observations:

- Repository: `azurekiln2333/qflistudio-signing-tools`, repository ID `1482418527`, owner `azurekiln2333` / ID `43383580`, public, default branch `main`.
- `main` points to `a41ff44c81426da2fd8f0ace5d152984e6bbad8c`.
- The exact recursive tree at that commit is not truncated and contains only `README.md`, `scripts/`, `scripts/android_signing.py`, and `scripts/VerifiedJarMetadata.java`. The `scripts/` tree contains those two source files only.
- The commit is the merged distribution commit for PR #1 (`feat(classifier): publish the reviewed APK payload tools`).

The source file paths and content identities at public commit `a41ff44c81426da2fd8f0ace5d152984e6bbad8c` are:

| Public path | Git blob | Bytes | SHA-256 | Verification |
| --- | --- | ---: | --- | --- |
| `scripts/android_signing.py` | `e67af3ffe94ace80e3a53cfe587f4355929f9ec0` | 32241 | `0676d17520a6b9bb292baaf865cc42d60fea7dacdf5f37dd46ff6903d88de595` | GitHub Contents API base64 bytes decoded in memory; byte count and SHA-256 match the pin. |
| `scripts/VerifiedJarMetadata.java` | `9303eae8579e2c4beab91a93c64c49a9612d5e15` | 7273 | `dfcac1891adde25a6fadcbe26e27863fa3f9429cba325132d7aaf790336ec037` | GitHub Contents API base64 bytes decoded in memory; byte count and SHA-256 match the pin. |

These Git blobs and raw-byte hashes match the reviewed source pair at private central classifier source commit `3ae0f5b7648df0f3585cbdbb6fb2243b135383d2`. The source files are transported unchanged; the public repository adds a README describing the public command boundary and limitations.

## Public interface and source review

The public README and exact pinned source were inspected as text through GitHub API responses:

- Supported calls are the `inventory` and `compare-inventory` CLI commands in `scripts/android_signing.py`; Python imports and internal Java output are not supported producer interfaces.
- Python imports are standard-library modules. The companion Java helper imports `com.android.apksig.ApkVerifier` and standard Java packages. No private Python/Java module import is needed by the public CLI.
- `inventory` emits raw `{name,size,sha256}` ZIP-member records. It includes explicit directory entries, and its representation is not Next's canonical `apk-entry-inventory/1` digest. Do not use the raw inventory JSON hash as the canonical contract digest.
- Signature exclusions are determined by the verifier-backed CLI, not filename shape alone. The README also states that inventory comparison does not establish signing identity, whole-APK equality, path safety, runtime compatibility, or release eligibility.

## Central hosted verification status

GitHub commit status for public source commit `a41ff44c81426da2fd8f0ace5d152984e6bbad8c` reports:

- Context: `central/public-classifier`
- State: `success`
- Description: merged source passed central hosted verification and real APK smoke
- Target: `https://github.com/azurekiln2333/qflistudio-release/actions/runs/47188227945`

The linked central run is run `47188227945`, attempt 1, workflow `Check`, event `pull_request`, conclusion `success`, head `9aa4bf5755a84293d8cc6d6923b6404bf226f0ea`, for PR #5. Its `acquisition-smoke`, `sdk-tools`, and `lint-and-tests` jobs all concluded `success`. The acquisition-smoke step provisions the pinned public classifier and byte-compares both source files before using the public CLI. This status is transport/classifier verification, not Next release acceptance.

## Boundaries and non-claims

- Public transport is now pinned to the immutable public commit above. Do not grant public producer workflows access to the private source repository or credentials.
- Adapter revision `610bb3a` remains unadopted. The ZIP/payload adapter proposal and its compatibility policy remain separate from classifier transport; the frozen contract records that neither is adopted.
- No Next UID/process ownership proof, APK/device gate, canonical payload-inventory acceptance, signed release, or release eligibility is established here.
- No artifacts were downloaded, no local validation was run, no repository files were modified other than this receipt, and no Git write or CI dispatch was performed.

## Verification method

Used GitHub repository/branch/commit/tree/contents/status and Actions run/job APIs plus source text returned by the Contents API. Raw source bytes were base64-decoded in memory solely to check the requested size and SHA-256 values; no artifact or source file was written locally. No nested agents were used.

## Owner handoff — central durable receipt

Verified through GitHub APIs on 2026-12-04:

- Central durable receipt commit: `e0c0a6df8ae179d497943aab9cf7881677101232`, message `docs(classifier): publish the accepted source transport receipt`. It contains `.trellis/tasks/12-02-toolchain-signing/research/public-classifier-transport-receipt.md` at blob `5626e8ea883d83751b6d6d7ad2935fdeae66bfe7` (5136 bytes).
- Central hosted check: run `47213773775`, attempt 1, event `push`, branch `main`, head `faa8f501992469467b38a23f7a8d6203f7db71a2`, completed with conclusion `success`.
- All three jobs succeeded: `lint-and-tests` (`144637921793`), `sdk-tools` (`144637921409`), and `acquisition-smoke` (`144637922126`).
- At verification time the central `main` branch had advanced to `c63ac7868a13b7a3ce10d3ee3b8492dec6408710`; the recorded run remains bound to its immutable head `faa8f501992469467b38a23f7a8d6203f7db71a2`.
- Public source remains unchanged: `qflistudio-signing-tools/main` points to `a41ff44c81426da2fd8f0ace5d152984e6bbad8c`, with the previously verified Python and Java blobs and raw hashes.

This handoff records central transport verification only. Adapter revision `610bb3a` remains unadopted; it establishes no Next UID/process ownership proof or release acceptance.

