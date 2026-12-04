# Next product rollout

The user approved this repository's scope on December 2, 2026.
Parent requirements: `../12-02-product-rollout/prd.md`, sections 0, 1, 2 and 5.

## Required outcome

- Preserve the current local conversation/iOS task and finish its iOS repair first.
- Apply the current global and repository policies, including PR checks, hosted-only execution, Pi model/recovery and recycle-bin preservation.
- Audit portable Trellis files and retain verified template updates without user assets or runtime state.
- Replace defensive UI copy with factual coverage/status, preserving translations and technical facts.
- Produce Android release APKs and unsigned OHOS HAP and APP artifacts. Keep OHOS signingConfigs empty.
- Publish `.github/release-artifacts.json` with the existing application/bundle IDs and actual artifact names.
- Finish required branches through green PRs; archive obsolete unique branches before deleting refs. Move completed Temp worktrees to ARecyclerBin without deleting files.
- End with main-only branch refs, no open PRs and successful workflows on final main.
- Rewrite user documentation in English `README.md`, Simplified Chinese `docs/README.zh-CN.md`, and Taiwan Traditional Chinese `docs/README.zh-TW.md`.
- Keep identical facts/sections across the three READMEs, 40–100 lines each, using the actual UI product name and main features only.
- Move developer, CI, build, signing and acceptance material to `docs/development.md` without losing information. Follow the requested STE Chinese-friendly writing mode.

## Acceptance

Record source revisions, PRs, run IDs, job conclusions and artifact metadata in this task. Each README file has its own commit. Build artifacts remain on GitHub. Production signing belongs to the separate release repository.

No local build, test, analysis, lint, formatting, package installation, product execution, WSL startup or artifact download is allowed.
