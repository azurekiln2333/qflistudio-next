# Package rollout audit

## Decision

Add unsigned APP generation to the existing OHOS job. Upload the APP and HAP in the existing `qflistudio-<version>-ohos-arm64` artifact. Retain all three Android release APK artifacts and their current checks. Add the fixed-schema `.github/release-artifacts.json` described below.

The narrow production change is the installer workflow plus the new manifest. The existing staging helper already accepts multiple package files. Do not change application identities, production signing, the installer target set, or the repaired iOS integration gate.

## Scope and source receipt

- Date: 2026-12-02. Owner: Pi3. Delivery: this research file only.
- Authorized task: `.trellis/tasks/12-02-next-product-rollout/`.
- Report checkout: `E:/MyNewProjects/Temp/qflistudio-next-readme-20261202`.
- Report checkout revision observed: `4bbedc44f30bec60b955380fbce172246ffd76f4`. `docs/development.md` remains frozen at that commit.
- Feature source inspected: `E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-next`.
- Feature revision observed: `d665ec35259d536bbb0b3a299f007e3f9577db19`. Its workflow pins Core `cc67ceafc97cf20df07b4868946a5ff875815e8d`.
- Read `C:/Users/lichengyu/.codex/AGENTS.md`, workspace rules, both repository policies, task artifacts, frontend index and repository-layout contracts before this recommendation.
- No local build, test, analyzer, lint, formatter, dependency operation, product execution, WSL, artifact download, cloud dispatch or Git write was performed.
- Root owns integration, commits, PRs, hosted checks and final evidence. Implementation starts from root's integrated App/Core pair, not from the older README worktree's workflow pin.

References marked `F:` use the feature source above. References marked `R:` use the report checkout. Line numbers describe the inspected source snapshots.

## Existing package and workflow facts

| Fact | Source |
| --- | --- |
| Workflow filename is `app-installers.yml`; PRs targeting `main` already trigger it | F: `.github/workflows/app-installers.yml:1-60` |
| Workflow checks out the App under `qflistudio/`; run steps default to that directory | F: `.github/workflows/app-installers.yml:67-73` |
| Workflow version is `5.0.14`; `APP_ID` and `OHOS_BUNDLE_NAME` are both `com.azurekiln.qflistudio` | F: `.github/workflows/app-installers.yml:83-95` |
| Android namespace and application ID are both `com.azurekiln.qflistudio` | F: `android/app/build.gradle.kts:44,63` |
| OHOS bundle is `com.azurekiln.qflistudio`, version name `5.0.14`, version code `5000014` | F: `ohos/AppScope/app.json5:3-6` |
| OHOS signing configuration is already `[]`; the default product has no `signingConfig` reference | F: `ohos/build-profile.json5:3-10` |
| Project has product `default`, release build mode and module `entry` | F: `ohos/build-profile.json5:4-34` |
| Release native-library filtering excludes `**/x86_64/**`; keep it | F: `ohos/entry/build-profile.json5:6-20` |
| Entry module is installed with the application | F: `ohos/entry/src/main/module.json5:11-12` |
| Root Hvigor exposes `appTasks`; entry Hvigor exposes `hapTasks` | F: `ohos/hvigorfile.ts:1-9`, `ohos/entry/hvigorfile.ts:1-7` |

Keep the version owners, SDK pins, native provenance and public GitHub client ID define together under the existing [repository contract](../../../spec/frontend/repository-layout.md). This report does not propose a version bump or a Core pin change.

## Android: preserve the existing guarantee

The feature workflow already runs `flutter build apk --release --split-per-abi` for `android-arm,android-arm64,android-x64`. It supplies the public GitHub client ID define and bounds retries to recognized dependency-download failures. Evidence: F: `.github/workflows/app-installers.yml:1934-1983`.

The job creates a temporary Android Debug key on the hosted runner and passes all four required `ANDROID_*` variables. The Gradle release configuration still rejects a release without explicit credentials. Do not add a source-level debug fallback or source-repository production secrets. Evidence: F: `android/app/build.gradle.kts:13-41,72-108`; workflow `:1934-1958`.

Retain these gates before staging:

1. Exactly three non-empty APKs, one per ABI.
2. `apksigner verify` succeeds and the signer is the generated Android Debug certificate.
3. `aapt2` reports `com.azurekiln.qflistudio`.
4. Each APK contains only its declared `lib/<abi>/`, including `libflutter.so` and `libapp.so`.
5. Each `libapp.so` has the matching ELF machine.
6. The pinned qfli_git payload passes native API, export, CA and provenance checks.

Evidence: F: `.github/workflows/app-installers.yml:1985-2129`.

The existing staging and upload contract is:

| ABI | Raw path, relative to App root | Actions artifact | Root-level package filename at version 5.0.14 |
| --- | --- | --- | --- |
| x86_64 | `build/app/outputs/flutter-apk/app-x86_64-release.apk` | `qflistudio-5.0.14-android-x86_64` | `QFLIStudioN-5.0.14-android-x86_64.apk` |
| armeabi-v7a | `build/app/outputs/flutter-apk/app-armeabi-v7a-release.apk` | `qflistudio-5.0.14-android-armeabi-v7a` | `QFLIStudioN-5.0.14-android-armeabi-v7a.apk` |
| arm64-v8a | `build/app/outputs/flutter-apk/app-arm64-v8a-release.apk` | `qflistudio-5.0.14-android-arm64-v8a` | `QFLIStudioN-5.0.14-android-arm64-v8a.apk` |

Each upload uses `qflistudio/build/ci-artifacts/<artifact-name>/`, with the APK, `BUILD_INFO.txt`, `SHA256SUMS` and `LICENSE` at its root. Uploads fail on missing files and retain artifacts for 14 days. Evidence: F: workflow `:2130-2188`.

No additional Android build, AAB or aggregate APK artifact is required for this rollout.

## OHOS: current boundary and narrow change

### Preserve the hosted toolchain and HAP checks

The OHOS job uses Ubuntu 22.04, the pinned OHOS Flutter fork, command-line tools, Node 24 and the existing setup actions. It checks the SDK layout and requires tools API 26 to cover the project's target API 24. Keep the current SDK and release ABI filtering. Evidence: F: workflow `:2215-2432` and `ohos/entry/build-profile.json5:11-20`.

Current HAP build:

```text
flutter build hap --release --target-platform ohos-arm64 --no-codesign
  --dart-define="QFLI_GITHUB_CLIENT_ID=$QFLI_GITHUB_CLIENT_ID"
```

The workflow finds the unsigned HAP in `build/ohos/hap/entry-default-unsigned.hap`, the native module's `ohos/entry/build/default/outputs/default/entry-default-unsigned.hap`, or a bounded unsigned-HAP fallback search. It rejects signed HAP outputs. It then checks ZIP integrity, bundle ID, an ARM64-only ABI set, AArch64 Flutter/App libraries, and qfli_git provenance/exports/CA. Evidence: F: workflow `:2440-2556`.

Do not replace these checks with a filename or a successful `assembleApp` exit status.

### Keep signingConfigs empty, including on the runner

The tracked profile already has `"signingConfigs": []`. The current workflow comment about a tracked developer keystore is stale. Its helper calls `app.pop("signingConfigs")`, so even the empty field disappears on the runner. Evidence: F: workflow `:2433-2438`; R: `tool/ci/strip_ohos_signing.py:97-128`.

Recommended workflow-only change: replace that call with a fail-closed assertion that `app.signingConfigs` is exactly `[]` and no product has a `signingConfig` reference. Leave the tracked profile untouched. Keep the helper unchanged for historical callers rather than broadening this patch.

Do not add certificates, profiles, `releaseKey`, passwords, signing secrets or automatic DevEco signing. Production signing belongs to private `qflistudio-release`; Studio maps to profile secret `OHOS_PROFILE_STUDIO` there.

### Add assembleApp after Flutter prepares the release payload

Use the installed hosted `hvigorw`, in the App's `ohos/` directory. The following is a proposed hosted step, not an executed command:

```yaml
- name: Assemble the unsigned release APP
  run: |
    set -euo pipefail
    (
      cd ohos
      bash ../tool/ci/run_logged.sh "hvigor assembleApp" \
        hvigorw --mode project -p product=default -p buildMode=release \
        assembleApp --no-daemon
    )
```

Keep this in the same job and generated Flutter/Hvigor project as the preceding release HAP build. Preserve the ARM64 target and public GitHub client ID build context. If `assembleApp` schedules another Flutter compilation, forward the same literal Flutter build properties recorded by the pinned fork's hosted invocation.

The exact raw APP basename and any forwarded Flutter compile-property spelling are not established by the checked-in App source; root must record them from the pinned hosted Hvigor invocation and output listing before accepting the implementation.

Bound APP discovery to the native project's `ohos/build/outputs/default/*.app` and a compatibility root `build/ohos/app/*.app` only when that root is actually emitted. Do not search the whole workspace or the artifact staging tree. Require one canonical non-empty APP, reject signed outputs and ambiguous candidates, and export its actual path as `APP_PATH`.

Assemble first, then inspect the final HAP and APP together. Do not inspect an earlier Flutter HAP copy and assume later Hvigor packaging preserves it. Preserve the existing failure-log step after both build commands.

### APP inspection contract

Before staging, require:

1. APP is a readable ZIP with valid CRCs and non-empty application metadata.
2. APP contains the expected single `entry` HAP for this one-module project. Reject unexplained extra HAP/HSP modules.
3. Nested HAP declares bundle `com.azurekiln.qflistudio`, version name `5.0.14` and version code `5000014` for the current source snapshot.
4. Nested HAP passes the same ARM64, library, API, export and CA checks as the standalone HAP.
5. Nested and standalone entry HAP payloads match. Compare member names and decoded member digests when ZIP container metadata differs. A recompiled or stale payload mismatch fails the job.
6. Signing configuration remains empty, no product references a signing identity, and the hosted packaging log contains no successful signing task. File suffixes alone are not signing evidence.

The existing `check_git_payload.py` expects `libs/arm64-v8a/libqfli_git.so` at HAP root. It is not an APP-container reader. On the hosted runner, pass the inspected nested HAP to the existing checker rather than invoking `--platform ohos` directly on the outer APP. Read ZIP members without an unrestricted `extractall`. Evidence: F: `tool/ci/check_git_payload.py:42-49,149-206`.

Record APP bundle, version, nested-module count and payload inspection facts beside the existing HAP facts. The validator belongs to this packaging boundary, not the Flutter runtime or unrelated native build scripts.

### Stage HAP and APP once, into the same existing artifact

Use these exported package names:

```text
QFLIStudioN-$APP_VERSION-ohos-arm64-unsigned.hap
QFLIStudioN-$APP_VERSION-ohos-arm64-unsigned.app
```

Copy both validated files into the job's package staging area. Call `stage_artifact.sh` once with both file arguments:

```text
QFLI_SIGNING=unsigned
QFLI_BUILD_INFO_EXTRA=<combined toolchain, HAP and APP inspection report>
bash tool/ci/stage_artifact.sh "qflistudio-$APP_VERSION-ohos-arm64" \
  <staged HAP> <staged APP>
```

Retain the current descriptive unsigned signing state in the real workflow. The short value above only illustrates the helper's input.

Do not call the helper once per file: it clears the target output directory at startup. One call retains both packages and puts both digests in the same `SHA256SUMS`. Evidence: F: `tool/ci/stage_artifact.sh:56-67,102-118`.

At version 5.0.14, the uploaded tree must be:

```text
qflistudio/build/ci-artifacts/qflistudio-5.0.14-ohos-arm64/
  QFLIStudioN-5.0.14-ohos-arm64-unsigned.hap
  QFLIStudioN-5.0.14-ohos-arm64-unsigned.app
  BUILD_INFO.txt
  SHA256SUMS
  LICENSE
```

Keep the upload artifact name `qflistudio-${{ env.APP_VERSION }}-ohos-arm64`, the existing directory path, `if-no-files-found: error`, and 14-day retention. Update the OHOS job/step names and summary to state HAP and APP output. Remove the old statement that the artifact is not an APP package. Evidence for current staging/upload: F: workflow `:2557-2596`.

## Exact release-artifacts.json recommendation

Add `.github/release-artifacts.json` with exactly the schema-1 keys specified by the parent task:

```json
{
  "schema": 1,
  "branch": "main",
  "android": {
    "workflow": "app-installers.yml",
    "artifact": "qflistudio-*-android-*",
    "files": ["QFLIStudioN-*-android-*.apk"],
    "applicationId": "com.azurekiln.qflistudio"
  },
  "ohos": {
    "workflow": "app-installers.yml",
    "artifact": "qflistudio-*-ohos-arm64",
    "bundleName": "com.azurekiln.qflistudio",
    "hap": ["QFLIStudioN-*-ohos-arm64-unsigned.hap"],
    "app": ["QFLIStudioN-*-ohos-arm64-unsigned.app"]
  }
}
```

Interpretation and directory boundary:

- `workflow` is the workflow filename, not the display name `App installers`, not a repository-relative path, and not a branch name.
- `artifact` matches Actions artifact names from one selected successful `main` run. The `*` replaces the embedded version, not a source revision selector.
- Android's pattern matches all three existing split-ABI artifacts. The central consumer must enumerate all matches from that same run, not select the first or latest artifact across runs.
- File globs are relative to each extracted artifact's root. They are not relative to the repository root, raw build output or `release-assets/`.
- Keep each Android artifact in a separate extraction directory. Flattening three artifacts collides on `BUILD_INFO.txt`, `SHA256SUMS` and `LICENSE`.
- OHOS matches one artifact containing both package types. Require one HAP and one APP matching its two file globs.
- Do not add template expressions, credentials, SDK directories, profile secrets or a signing key to this manifest.
- The fixed schema has no directory field. Keep upload-directory details in the workflow and this report, not as an extra manifest key.

This preserves the three APKs without adding an aggregate artifact. If the central consumer only supports one artifact match, root must repair that consumer's glob enumeration before the handoff rather than silently dropping two ABIs.

## Publication compatibility

The release job downloads `qflistudio-${APP_VERSION}-*` and requires exactly eleven installer artifact directories, including one `ohos-arm64` directory. Preserve that set. Adding APP inside the existing OHOS artifact requires no new release target, no altered `needs`, and no twelfth installer artifact. Evidence: F: workflow `:2598-2655`.

Extend the existing OHOS release checks to require both exact versioned package filenames and their checksums. The current per-directory `SHA256SUMS` verification and ZIP packaging then cover both automatically. Do not weaken exact App/Core/SDK/plugin provenance or the repaired `git-ios-integration` dependency. Evidence: F: workflow `:2656-2724`.

## Existing hosted evidence and new acceptance

Root reports iOS/package gate [46730667931](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46730667931) successful. The feature task's portable `research/cloud-validation.md:19-79` records the exact source receipt: App head `4ad8dd480461607ff6a1c9b2d5ec6395b1441d40`, tested PR merge `18b9c301ac6573149545ef62545773514331fd7d`, Core `cc67ceafc97cf20df07b4868946a5ff875815e8d`, 18 required jobs successful and conditional publication skipped.

That record already lists these APK/HAP artifacts, with GitHub archive digests:

| Artifact ID | Name | SHA-256 |
| --- | --- | --- |
| 15536836802 | `qflistudio-5.0.14-android-x86_64` | `1e5956ed0d96b5f9e333e45301ef7bcbbd0c51b14075b0fa0db07bc2a2689a33` |
| 15537021600 | `qflistudio-5.0.14-android-armeabi-v7a` | `0c96d5b0e879447ea23cda2dd5831a6ddf3a2144dcfa91ea8415cffbed6eb597` |
| 15536299601 | `qflistudio-5.0.14-android-arm64-v8a` | `9f93402eea5203ca0229afaa9961aae118ef365ac061694c5176c5f645bf0b32` |
| 15535790791 | `qflistudio-5.0.14-ohos-arm64` | `cdd2da1d9a95782d3c09838e31fd8c85c392a0eea08c7a284eb533f2d6c647ff` |

Source: feature task `research/cloud-validation.md:110-141`. These are recorded Actions archive digests, not the individual package digests from `SHA256SUMS`. This audit reads that record without refreshing GitHub metadata or downloading archives. The successful HAP-only run does not establish new APP generation.

After integration and the packaging change, root's fresh PR run must establish:

1. The manifest parses with the exact fixed keys and matches artifacts produced by that same workflow/run.
2. Empty OHOS signing configuration, unchanged package identities and the existing three-ABI APK checks pass.
3. `assembleApp` succeeds on the pinned hosted toolchain and reports the actual source output path.
4. Final HAP and nested APP entry payloads pass the existing native checks and match each other.
5. One OHOS artifact contains both non-empty packages, both package digests and unchanged provenance/unsigned state.
6. The exact eleven-artifact release layout remains compatible. Publication stays tag-conditional.
7. Root records final App/Core SHAs, run ID, job conclusions, artifact IDs, archive digests and package checksums in Trellis. Production signing and device acceptance remain separate evidence.

## Implementation handoff

Primary production files:

1. `.github/workflows/app-installers.yml`: empty-signing assertion, APP build/discovery/inspection, one combined staging call, summaries and both-package release checks.
2. `.github/release-artifacts.json`: the exact manifest above.

If inspection grows beyond a short workflow block, root may assign one focused hosted package inspector under `tool/ci/` with its cloud regressions. Do not duplicate or relax the existing native payload checker.

`tool/build_hap.sh` only runs `assembleHap` through a developer-specific DevEco environment. `tool/build_studio_hap.sh` expects a signed HAP and its comments mention a `releaseKey`. These are historical paths, not the hosted packaging authority. Do not route CI through them or restore their signing assumptions. Evidence: R: `tool/build_hap.sh:5-15,27-38`; `tool/build_studio_hap.sh:3-19,68-94`; `tool/lib/hvigor_env.sh:1-34`.

Keep `docs/development.md`, the repaired iOS helper/workflow blocks, Android package IDs, OHOS profiles and all other workers' files frozen during this implementation. Root performs the Git and hosted validation handoff.
