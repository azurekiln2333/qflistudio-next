# OHOS HAP and APP implementation boundary

## Authorized files

- `.github/workflows/app-installers.yml`: only the App CI helper-test step and the existing OHOS job.
- `tool/ci/check_ohos_app.py`: new read-only package inspector.
- `tool/ci/test_check_ohos_app.py`: new Python regression sources, executed only by GitHub Actions.
- This task research file: boundary, interface and source receipts.

Pi2 owns `.github/release-artifacts.json` and its acceptance record. Do not change that manifest, iOS, other installer jobs, package IDs, versions, SDK/Core pins, signing profiles or frozen documentation. Root owns every Git write, PR and cloud dispatch.

## Required output

Keep artifact `qflistudio-<version>-ohos-arm64`. Its root contains both `QFLIStudioN-<version>-ohos-arm64-unsigned.hap` and `QFLIStudioN-<version>-ohos-arm64-unsigned.app`, plus the existing build facts, checksums and license. Call `stage_artifact.sh` once with both package paths because that helper clears its output directory.

## Build boundary

The pinned fork is `adaf911c35c9136a7d18fc424d714c9ec7724e60`. Its `hvigor.dart:168-194,710-742` forwards the same parsed build information to `assembleApp` and `assembleHap`. Explicit Hvigor property is `TARGET_PLATFORM=ohos-arm64`, not an ABI directory name and not `target-platform`. `DART_DEFINES` is a comma-separated list of individually UTF-8/Base64-encoded defines (`build_info.dart:342-360,1244-1259`). Retain `FLUTTER_TARGET=lib/main.dart`, release mode, default product and all Flutter environment properties.

The Flutter Hvigor plugin defaults to ARM64 plus x64 when `TARGET_PLATFORM` is omitted (`hvigor/src/plugin/flutter-hvigor-plugin.ts:12-35,58,251-253`). Web owner w6V:p1 confirms its failing run invoked bare `hvigorw assembleApp` after an ARM64 Flutter HAP build. Never rely on `buildMode` alone for ABI selection.

## Inspector interface

`check_ohos_app.py --profile <build-profile.json5> --check-profile-only` verifies that signingConfigs is exactly `[]` and no product references a signing identity, without rewriting the file.

The full interface takes `--hap`, `--app`, `--profile`, `--app-config`, `--bundle-name`, `--version-name`, the existing qfli_git `--contract`, `--lock`, `--plugin-root`, `--cacert-sha256`, `--nm`, and optional `--report`. It verifies exact source bundle/version, one entry HAP, no HSP, safe unique ZIP members, ARM64-only libraries, and equal decoded-member payload digests. It reuses `check_git_payload` for native contract/export/CA checks on both packages.

APP packing can add or replace nested `pack.info`. Validate that metadata against the outer App Pack and expected bundle/version/module, then compare every other member name and decoded SHA-256. Do not compare compressed ZIP bytes or ignore application code/resources. Reject arbitrary member exclusions.

## Evidence and validation boundary

Read successful run `46730667931`, OHOS job `142951512319`, without downloading artifacts. Its log records Hvigor `6.26.4`, Node `24.14.1`, `assembleHap`, output `build/ohos/hap/entry-default-unsigned.hap` (54,896,950 bytes), bundle `com.azurekiln.qflistudio`, ARM64 and 47 HAP entries. At `2026-12-01T20:09:44.0112625Z`, the package SHA-256 is `26d715536f727b174d4f735ea7f59ceb672aa8109da8e01c80d05b34009ff41f`. That run does not execute assembleApp or establish an APP output path.

Official OpenHarmony docs commit `f41b9345badd47c7ab0c263344cd7f4b5a549afb`, `en/application-dev/quick-start/application-package-structure-stage.md:34-56`, defines App Pack as module packages plus pack.info and places merged app/module identity in HAP module.json. Official packing-tool commit `b2aa3f6abcdb0f2d3a63f5220019465e412fe22a`, `packing_tool/frameworks/src/app_packager.cpp:700-779`, writes HAP basenames and pack.info at APP root. `README_zh.md:80-110` documents pack.info replacement and release recompression. Its `src/json/pack_info.cpp:112-187,268-285,450-488` defines summary.app.version and summary.modules.

All source tests and real package acceptance run only on GitHub. This worker reads and edits source only. Root records the new exact App/Core run, APP path, package digests, both-package artifact and native inspection results after review.
