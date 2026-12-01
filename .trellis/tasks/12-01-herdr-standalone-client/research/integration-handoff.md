# Integration handoff — 2026-12-01

## Superseding lead checkpoint, 2026-12-02

Run `46679263746` is terminal **failure**, not queued. Seventeen required jobs
passed, including both macOS DMGs. Only iOS integration `142756103630` failed,
waiting for a VM-service URI after successful build and simulator launch.
The matching SDK/runtime repair in App `de9fba4` was insufficient.

The lead pushed `cf75283b56945d5c9636cf41db05dc08f14c33ef` with a narrowly
pinned simulator log-start correction and an exact-process diagnostic watcher.
Core remains `cc67ceafc97cf20df07b4868946a5ff875815e8d`. Focused run
`46716763517` is pending here. No new package acceptance or PR integration is
claimed. Earlier queued/running observations below remain historical only.

The user now explicitly directs the lead to inspect/poll GitHub, repair,
commit, push and rerun until all required jobs pass, then perform paired PR
integration. Relay failures are not a reason to wait for a worker handoff.
Canonical roots, stashes, linked worktrees, backups and WSL remain preserved.

## Scope and preservation

Pi 1 owns this handoff and the paired-PR section in `implement.md` only. This
review inspected the two temporary branch worktrees, GitHub branch/PR/run APIs,
workflow source, and saved research. It did not change production source, run
local validation, mutate Git, dispatch cloud work, download artifacts, or alter
the canonical roots.

The canonical App and Core roots remain dirty and were not touched. In the
paired App root, unrelated lead/worker evidence files were present:
`research/lead-cloud-runs.md` was modified and
`research/local-cloud-receipt.json` was untracked. I preserved them. At the
last paired-root status read, the App candidate branch had only those evidence
paths dirty. Core `cc67ceafc97cf20df07b4868946a5ff875815e8d` had a clean tracked
worktree.

## Exact source pair and GitHub base

- Core: `cc67ceafc97cf20df07b4868946a5ff875815e8d`
  - tree `67526efa13a899ff24a73aa45faf78b1c6c7ed37`
  - parent `cb392295025c67aafb686b3145a78f4c5d9ea75b`
- App: `2c1275c421450fc154d58acea3f146624a2c9810`
  - parent `ff1b84babe22b46b3b3220b64b5c2bb816acc643`
  - commit message records the exact local correctness gates.
- Both commits are on `feat/agent-conversation-ui` and match
  `origin/feat/agent-conversation-ui` in their paired temporary roots.
- GitHub API branch comparison, not just local remote-tracking refs, showed:
  - Core `main`: `bdf86f922eb259f191f4313508ed7156493b0cf1`.
  - App `main`: `62b9a629898a8c5c0ec1127475894e98da4051d8`.
  - Each candidate is 8 commits ahead and 0 behind its GitHub main at that
    observation.
- The App candidate uses `CORE_REF=cc67ceafc97cf20df07b4868946a5ff875815e8d`
  in `app-installers.yml` and `agent-conversation-ui.yml`. Focused workflow
  `CORE_BASE=bdf86f922eb259f191f4313508ed7156493b0cf1` is the Core candidate's
  actual GitHub-main base. Core workflow pin observations match the Core SHA.
- Repaired App workflow-source candidate: `de9fba430f529b4e06f74375b5c033a597027a64`.
  Focused hosted run `46676719395` succeeded, including syntax checks, with
  Core unchanged at `cc67ceafc97cf20df07b4868946a5ff875815e8d`. This is hosted
  source/correctness proof for the repaired workflow, not package acceptance.
- At the initial GitHub PR API inspection on 2026-12-01, no PR for either
  candidate head was found. Pi 4's external Core/App PR body drafts are now
  saved at `E:/MyNewProjects/Temp/agent-conversation-ui-20261201/core-pr-body.md`
  and `E:/MyNewProjects/Temp/agent-conversation-ui-20261201/app-pr-body.md`.
  The lead has reviewed both drafts. The lead owns PR creation and all Git
  integration actions.

After Core merges, the lead must compare the actual GitHub main SHA with the
Core candidate SHA. A merge commit different from `cc67ceaf...` requires the
App Core pin to be updated and all affected cloud gates rerun on the new pair.
Likewise, rebase or newly changed GitHub main invalidates the old `CORE_BASE`
assumption until recomputed from ancestry. The local Core canonical checkout is
not a valid main source: it is 22 commits ahead of its local `origin/main`,
which is stale relative to the current task branch; do not use it as the GitHub
base. Canonical working trees remain unmodified.

## Correctness evidence accepted for this exact pair

All conclusions below are from GitHub-hosted jobs. They establish the local
correctness and consumer gates, not package acceptance or release readiness.

| Repository / workflow | Run | Source | Result |
| --- | --- | --- | --- |
| Core `core-check` | [46654460206](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460206) | Core `cc67ceaf...` | Success; all 7 jobs passed, including main, legacy, canonical, relocated, screenshots, missing-App-root and invalid-Java-root. |
| Core `core-consumer-check` | [46654460207](https://github.com/azurekiln2333/qflistudio-core/actions/runs/46654460207) | Core `cc67ceaf...` | Success; official and OHOS consumer jobs passed. |
| App focused `Agent conversation UI` | [46656458358](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656458358) | App `2c1275c...`, Core `cc67ceaf...`, Java `60d97c783f29da767fafe503980812101f6aa61f` | Success; formatting (74 Dart files, 0 changes), import boundary, analysis, and 691 regression tests passed. |

These results supersede earlier cancelled/failed checkpoints only for this exact
source pair and these listed gates. They do not validate a future merge commit,
updated Core pin, or later App head. Artifact metadata and digests are recorded
in `research/cloud-validation.md` and `research/local-cloud-receipt.json`; no
artifact archives were downloaded.

## Standard package gate: terminal failure; repaired candidate blocked

Installer workflow run [46656500538](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538)
was dispatched for old App `2c1275c421450fc154d58acea3f146624a2c9810` and Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`. That old package attempt remains
failed and historical. It is not proof for repaired App
`de9fba430f529b4e06f74375b5c033a597027a64`.

The repaired workflow source passed focused hosted run `46676719395`, including
syntax checks, with the same Core SHA. New package proof must target the exact
repaired App SHA `de9fba430f529b4e06f74375b5c033a597027a64` and Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

Installer run [46679263746](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46679263746)
was dispatched once for that exact repaired App/Core pair after the focused run
succeeded. Its API status was queued at this handoff, so it provides no package
proof yet.

### Historical package attempt 1

Attempt 1 concluded failure. Fifteen required verification/package jobs
succeeded. Specific incomplete jobs:

- macOS arm64 DMG job `142674492300` and x86_64 DMG job `142674492388` ended
  cancelled without a runner name. GitHub reported runner acquisition/capacity
  trouble. These are unavailable-runner outcomes, not package failures proven
  against source and not passes.
- iOS plugin integration job `142674492215` was cancelled before reaching the
  named integration assertions. Pi 6 observed Xcode build success at
  `13:38:36Z`, `simctl` process launch at `13:39:20Z`, then “Waiting for VM
  Service port” from `13:39:21Z` until timeout/cancellation at `13:51:28Z`;
  progress remained loading `+0`. No integration assertion result was produced.
  The cause is unproven. Pi 6 owns the diagnosis.

The earlier failure and its limitations remain historical evidence. Do not issue
another rerun or dispatch for the old pair.

### Historical attempt 2 — terminal failure at 2026-12-01 14:30:17Z

Historical observation at `14:10Z`: both macOS jobs had been cancelled again
without runner assignments while iOS was still running. The later terminal API
state supersedes that queue snapshot:

- Run `46656500538` attempt 2 completed with **failure** at `14:30:17Z`.
- Both macOS acquisition jobs were cancelled again without runners.
- The iOS integration job repeated the successful-build, simulator-launch and
  VM-service wait until its 20-minute timeout. Pi 6's repair source was
  reviewed by Pi 1; hosted proof for the repaired workflow is recorded
  separately, while package proof remains pending.

The earlier `13:55Z` queued snapshot and `14:10Z` in-progress snapshot remain
historical evidence. Do not present either as current. Package acceptance is
blocked until a later hosted result passes all required jobs on this exact
App/Core pair. Do not count acquisition cancellations as product failures, but
do not count them as passes.

Unsigned IPA/HAP and ad-hoc, non-notarized macOS output have their own signing
limitations even if the package workflow passes. Device installation,
production signing/notarization and physical-device latency remain unverified.

## Paired-PR and integration handoff

1. Review Pi 4's saved external Core/App PR-body drafts at
   `E:/MyNewProjects/Temp/agent-conversation-ui-20261201/core-pr-body.md` and
   `E:/MyNewProjects/Temp/agent-conversation-ui-20261201/app-pr-body.md`. The
   lead has reviewed both drafts. Confirm both PR heads still equal their
   immutable candidate SHAs.
2. The lead opens the Core PR first with exact head
   `cc67ceafc97cf20df07b4868946a5ff875815e8d` targeting `main`. Include the
   successful Core check and consumer run IDs and retained artifact digests.
3. After the repaired workflow commit, the lead opens the App PR with exact
   head `de9fba430f529b4e06f74375b5c033a597027a64` targeting `main`. The App PR
   must not use historical App `2c1275c421450fc154d58acea3f146624a2c9810` or
   its failed package run as proof. State that it depends on the Core PR and
   requires Core to integrate first. Include focused run `46676719395`, exact
   `CORE_REF=cc67ceafc97cf20df07b4868946a5ff875815e8d`, and installer run
   `46679263746` for the new package gate.
4. Keep the App PR merge blocked until the standard installer workflow is
   accepted for the exact candidate pair, unless the owner explicitly revises
   acceptance criteria. The current state does not satisfy this gate.
5. Merge Core before App. Use the actual merged Core SHA in the App pin. If it
   differs from `cc67ceaf...`, update all App Core pins, dispatch new hosted
   correctness/consumer/package checks and replace the previous pair's evidence.
6. Before merge, query GitHub `main` again for both repos. Reconcile any new
   commits since the last API observation. Local `origin/main` may be stale and
   must not decide merge-base, fast-forward eligibility or clean-up.
7. After both integrations, record exact merge commit/tree SHAs, PR URLs, hosted
   run/job conclusions, package artifact IDs/digests and signing limitations.
   No release tag, publication, canonical cleanup or task archive is implied by
   this handoff.

## Existing worker outputs and checkpoints

No extra agents were created. The eight existing pane assignments remain
independent. Production files are frozen, but this freeze does not suspend
worker-owned research or handoff tasks.

| Owner | Exclusive file | Next checkpoint / current status |
| --- | --- | --- |
| Lead `w6D:p1` | PR creation, merge, GitHub package gate | Keep Git/integration ownership; use the reviewed external PR drafts and record the terminal package failure plus hosted-proof follow-up. |
| Pi 1 `w6D:p2` | `implement.md`, `research/integration-handoff.md` | Both docs updated; final consistency repair reported to lead. |
| Pi 2 `w6D:p9` | `research/local-ui-acceptance.md` | DONE; handoff saved. |
| Pi 3 `w6D:p4` | `research/reader-acceptance.md` | DONE; handoff saved. |
| Pi 4 `w6D:p8` | External `E:/MyNewProjects/Temp/agent-conversation-ui-20261201/core-pr-body.md`, `app-pr-body.md` | SAVED; lead reviewed both drafts. |
| Pi 5 `w6D:p3` | `research/local-cloud-receipt.json` | DONE; exact local-gate pair and artifact metadata recorded. |
| Pi 6 `w6D:p7` | `research/ios-plugin-timeout.md` plus conditional workflow repair | ACTIVE; source repair reviewed, hosted proof pending. |
| Pi 7 `w6D:p6` | `research/macos-package-retry.md` | SAVED; fresh macOS acquisition evidence recorded. |
| Pi 8 `w6D:pA` | `research/cloud-validation.md`, `research/lead-cloud-runs.md` | ACTIVE; maintain terminal run conclusions and artifact digests. |

If an existing worker reports a relay/session limit, record the owner, affected
file, last saved checkpoint and exact block. Restore or resume that same session
through the lead; do not silently absorb the work into another Pi.

## Explicit non-acceptance

- At the initial 2026-12-01 PR API query, no Core/App PR was present. Pi 4's
  external PR-body drafts are saved and lead-reviewed; the lead must check
  current PR creation status.
- No Core or App merge to `main` is recorded here.
- Installer run `46656500538` attempt 2 for old App
  `2c1275c421450fc154d58acea3f146624a2c9810` completed with failure at
  `14:30:17Z`: both macOS jobs were cancelled during runner acquisition, and
  iOS repeated the VM-service stall. This historical failure is not proof for
  repaired App `de9fba430f529b4e06f74375b5c033a597027a64`.
- Repaired App `de9fba430f529b4e06f74375b5c033a597027a64` passed focused hosted
  run `46676719395` with unchanged Core. Installer run `46679263746` targets
  that exact pair and was queued at this handoff; package proof remains pending.
- No remote integration wave, physical-device latency acceptance, production
  signing/notarization, release publication, canonical cleanup or task archive
  has been approved or established.
