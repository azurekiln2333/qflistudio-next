# Release manifest acceptance

## Scope and result

- Date: 2026-12-02. Owner: Pi2, `newapi/gpt-6.1-sol`, thinking `max`.
- Checkout: `E:/MyNewProjects/Temp/qflistudio-next-product-rollout-20261202`.
- Authorized files: `.github/release-artifacts.json` and this record only.
- Contract: `.trellis/tasks/12-02-product-rollout/prd.md:96-120`, schema 1, branch `main`.
- Source-ready: Android's three ABI selectors and OHOS's combined HAP/APP selectors match the saved workflow stage and upload rules read back below.
- Root approved the exact OHOS package/artifact names. Pi3 acknowledged and saved them. The manifest remains frozen at SHA-256 `CDC78BBE600D08FA6A29049776EFD217F9729BF6F80DEA25C919449EC5464AE9`.
- Root owns commits, push, PR review, hosted validation and final acceptance.

Read the global and repository `AGENTS.md`, task PRD/design/implementation plan, `.trellis/workflow.md`, frontend spec index, repository-layout contract and shared guides index before writing these files. No workflow, test, identity or signing configuration was changed by Pi2.

## Fixed schema

The manifest contains only the parent PRD's keys:

- Root: `schema`, `branch`, `android`, `ohos`.
- Android: `workflow`, `artifact`, `files`, `applicationId`.
- OHOS: `workflow`, `artifact`, `bundleName`, `hap`, `app`.

Both workflow fields use the filename `app-installers.yml`, not its display name, a repository path or a job name. Both identities are `com.azurekiln.qflistudio`. No `androidToolchain`, credentials, signing profile, SDK setting, extra directory field or template expression is added.

## Identity and staging sources

Line references in this section are relative to this checkout.

| Fact | Source |
| --- | --- |
| Installer workflow display name is `App installers` | `.github/workflows/app-installers.yml:1` |
| Current version is `5.0.14` | `.github/workflows/app-installers.yml:83` |
| Workflow Android and OHOS expected identities are both `com.azurekiln.qflistudio` | `.github/workflows/app-installers.yml:94-95` |
| Android namespace and application ID are `com.azurekiln.qflistudio` | `android/app/build.gradle.kts:44,63` |
| OHOS application bundle is `com.azurekiln.qflistudio` | `ohos/AppScope/app.json5:3` |
| OHOS signing configurations remain empty | `ohos/build-profile.json5:3` |
| Android requires three ABI outputs and checks each APK's package ID | `.github/workflows/app-installers.yml:1997-2035,2058-2068` |
| Stage helper uses one directory per artifact target and copies each supplied package to its root | `tool/ci/stage_artifact.sh:24-26,57-66` |

A glob selects a filename, not a package identity. Keep the workflow's package/bundle checks, then verify the produced package identities again in the central signing consumer. Never substitute a language app's `com.azurekiln.qfli.*` identity or the Windows remote assistant's artifact.

## Android: all three split APKs

Manifest artifact selector: `qflistudio-*-android-*`.

The current workflow uploads exactly these three Android artifacts from separate stage directories. The version wildcard permits the workflow's versioned names without fixing the manifest to `5.0.14`.

| ABI | Artifact at version 5.0.14 | Staged package at artifact root | Manifest file glob | Source |
| --- | --- | --- | --- | --- |
| x86_64 | `qflistudio-5.0.14-android-x86_64` | `QFLIStudioN-5.0.14-android-x86_64.apk` | `QFLIStudioN-*-android-x86_64.apk` | `.github/workflows/app-installers.yml:2147-2162,2165-2172` |
| armeabi-v7a | `qflistudio-5.0.14-android-armeabi-v7a` | `QFLIStudioN-5.0.14-android-armeabi-v7a.apk` | `QFLIStudioN-*-android-armeabi-v7a.apk` | `.github/workflows/app-installers.yml:2147-2162,2174-2181` |
| arm64-v8a | `qflistudio-5.0.14-android-arm64-v8a` | `QFLIStudioN-5.0.14-android-arm64-v8a.apk` | `QFLIStudioN-*-android-arm64-v8a.apk` | `.github/workflows/app-installers.yml:2147-2162,2183-2190` |

The stage loop renames the raw Flutter APK to `QFLIStudioN-$version-android-$abi.apk` and passes it to `stage_artifact.sh` with target `qflistudio-$version-android-$abi`. Evidence: `.github/workflows/app-installers.yml:2147-2162`.

The three explicit file globs preserve every current ABI and exclude unrelated APK names. The artifact selector excludes Windows, Linux, macOS, iOS, OHOS and `qfli-remote-assistant-*` artifacts in this workflow. Current Android job signing remains a temporary hosted Android Debug key, as recorded in `.github/workflows/app-installers.yml:1885-1886,1936-1958,2135-2138`.

Consumer requirements:

1. Select one successful `app-installers.yml` run on `main` in `azurekiln2333/qflistudio-next`.
2. Enumerate all three Android artifact matches from that same run. Do not stop after the first match.
3. Extract each artifact into a separate directory. The metadata filenames overlap across ABI artifacts.
4. Treat the file patterns as a union across the selected artifacts. Require exactly one matching APK for each ABI and no missing ABI.
5. Check the selected artifact version, `BUILD_INFO.txt`, `SHA256SUMS` and embedded application ID. Do not combine artifacts from different runs or products.

## OHOS: one artifact, two unsigned packages

Manifest selectors:

- Artifact: `qflistudio-*-ohos-arm64`.
- HAP: `QFLIStudioN-*-ohos-arm64-unsigned.hap`.
- APP: `QFLIStudioN-*-ohos-arm64-unsigned.app`.

The artifact selector is specific to Studio's ARM64 OHOS target. Each file selector fixes the product, platform, architecture, unsigned state and extension. The wildcard is the version slot used by staging.

Final saved workflow receipt:

| Boundary | Saved rule | Source |
| --- | --- | --- |
| Raw HAP | `ohos/entry/build/default/outputs/default/entry-default-unsigned.hap` | `.github/workflows/app-installers.yml:2226` |
| Raw APP | `ohos/build/outputs/default/ohos-default-unsigned.app` | `.github/workflows/app-installers.yml:2227` |
| Hosted build | Both Flutter wrappers receive the same release/ARM64 build arguments | `.github/workflows/app-installers.yml:2441-2459` |
| Package identity | Standalone HAP bundle check plus paired inspector using source config, expected bundle and version | `.github/workflows/app-installers.yml:2540-2543,2573-2581` |
| HAP filename | `QFLIStudioN-$APP_VERSION-ohos-arm64-unsigned.hap` | `.github/workflows/app-installers.yml:2585,2588` |
| APP filename | `QFLIStudioN-$APP_VERSION-ohos-arm64-unsigned.app` | `.github/workflows/app-installers.yml:2586,2589` |
| Combined stage | One `stage_artifact.sh` call with target `qflistudio-$APP_VERSION-ohos-arm64` and both file arguments | `.github/workflows/app-installers.yml:2601-2604` |
| Single upload | `qflistudio-${{ env.APP_VERSION }}-ohos-arm64` from the matching `qflistudio/build/ci-artifacts/` directory | `.github/workflows/app-installers.yml:2610-2619` |

At source version `5.0.14`, the two selectors match `QFLIStudioN-5.0.14-ohos-arm64-unsigned.hap` and `QFLIStudioN-5.0.14-ohos-arm64-unsigned.app` inside `qflistudio-5.0.14-ohos-arm64`. Neither matches another product, platform or package extension in the current stage rules.

Pi3 coordination: root approved these exact names. Pi3 directly acknowledged them in `w6D:p4` and recorded the combined-stage contract in `research/ohos-app-inspector-design.md:12-14`. Pi2 then read back the actual saved workflow, including both filename assignments, both copies, the single combined helper call and the single upload. The frozen manifest agrees with that source. An earlier TLS connection failure (`ECONNRESET`) was a network error, not an HTTP 429. Work continued without a model change.

The stage helper clears the target directory before copying package arguments (`tool/ci/stage_artifact.sh:57-66`). The saved combined call retains both package files. The consumer must require exactly one matching HAP and one matching APP in that artifact, carrying the same version and bundle identity. The source adds no separate OHOS installer artifact and preserves Android's three ABI artifacts.

## Source fingerprints

SHA-256 fingerprints identify the saved source read back after Pi3's workflow write. These are source-file fingerprints, not package or Actions artifact digests. Line references above describe this workflow snapshot.

| File | SHA-256 |
| --- | --- |
| `.github/workflows/app-installers.yml` | `AE18315A28E4EE6F09463FDA6F0072DCD9ADA53A9503136C05D91B863B21879D` |
| `android/app/build.gradle.kts` | `0583EAEF88784C0B0C1FE6340956895A56F63D38119BF03CAD842457F456F5CF` |
| `ohos/AppScope/app.json5` | `56AC42BC2086529A851F212CD6A46C1DDECB71B3588E876A8D9FED54A176F160` |
| `ohos/build-profile.json5` | `08EA33C24ED29237FE6CFFC167B5289583B0B9683084BC61AFEB6B09156AD0FB` |
| `tool/ci/stage_artifact.sh` | `2E096446699E866B8AC9F5376CAD454C72E98023607BFD171DE2A2DF4E1CA743` |

## Source-ready handoff and outstanding hosted acceptance

Source-ready status is complete for the manifest: fixed keys, identities, all three ABI package globs, both OHOS package globs and artifact boundaries agree with the saved producer source. The manifest stayed unchanged after root froze it. This record does not accept the producer inspector's implementation or a generated package.

Pi2 performed source reading, the two authorized file writes and read-back only. No local build, test, analyzer, formatter, lint, dependency installation, product execution or artifact download was run. Pi2 did not submit a cloud job or perform a Git write.

Root's PR CI must establish the following before acceptance:

- The manifest parses and uses exactly schema 1's fixed keys.
- Its selectors match three APK artifacts and one combined OHOS artifact from the same successful run.
- The saved OHOS job successfully builds, inspects and stages the APP with the HAP under Pi3's final names on the pinned hosted runner.
- All three APKs retain the expected ABI, package ID, native payload and debug-signing checks.
- HAP and APP carry the expected bundle, version, native payload, empty signing configuration and checksums.
- Record final source revisions, run ID, job conclusions, artifact IDs and package checksums in this task. No hosted run or produced APP is accepted by this source-only receipt.
