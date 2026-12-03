# macOS installer retry status and capacity follow-up

Observed directly through the GitHub Actions API on **2026-12-01 14:17:00 UTC**.
No workflow was dispatched, cancelled, or modified. No artifact was downloaded.

## Immutable candidate

- App `azurekiln2333/qflistudio-next`: `2c1275c421450fc154d58acea3f146624a2c9810`
- Core `azurekiln2333/qflistudio-core`: `cc67ceafc97cf20df07b4868946a5ff875815e8d`
- Installer workflow run: [46656500538](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46656500538)

## Attempt 2 snapshot — historical, 2026-12-01 14:17 UTC

At this snapshot, attempt 2 endpoint reported `in_progress`, no run conclusion,
and last updated `2026-12-01T14:10:36Z`. Run head SHA matches the App candidate
above. The later terminal status below supersedes this snapshot.

| Job ID | Job | API status / conclusion | Runner | Started / completed (UTC) |
| --- | --- | --- | --- | --- |
| `142692130026` | macOS arm64 DMG | `completed` / `cancelled` | none assigned | `13:55:20` / `14:10:35` |
| `142692130340` | macOS x86_64 DMG | `completed` / `cancelled` | none assigned | `13:55:20` / `14:10:35` |
| `142692130489` | Studio Git iOS integration test | `in_progress` / no conclusion | `GitHub Actions 1000005279` | started `14:05:26`; not complete |

For both macOS jobs, the check-run annotations state:

- Failure: “The job was not acquired by Runner of type hosted even after multiple attempts”
- Notice: “Due to capacity constraints, jobs targeting macOS arm64 runners may experience longer queue times.”

Neither job had an assigned runner. Each job had zero execution steps. These
terminal cancellations are runner-acquisition/capacity failures, **not source,
build, signing, or packaging failures**. The x86_64 job received the same
capacity notice, whose wording mentions arm64; its own missing runner and
acquisition annotation support the capacity classification without inferring a
specific architecture capacity cause.

At this historical snapshot, attempt 2 was nonterminal because the iOS
integration job was still running. The terminal update below supersedes that
status.

## Attempt 1 capacity evidence

A direct API inspection of attempt 1 showed run `46656500538` terminal with
conclusion `failure` and the same App head SHA.

- macOS arm64 job `142674492300`: `completed/cancelled`, no runner. Annotation:
  job not acquired by a hosted runner after multiple attempts, with a macOS
  arm64 capacity-constraints notice.
- macOS x86_64 job `142674492388`: `completed/cancelled`, no runner. It has the
  same runner-acquisition failure and capacity notice.

These are attempt-1 infrastructure cancellations, not product failures. The
attempt-1 iOS integration job `142674492215` is separately reported in the
existing cloud-validation record as timing out at the 20-minute integration
step, then concluding cancelled. It is not a test pass.

## Next permitted action

Pi6's repair has been peer-reviewed. The lead will prepare a new exact candidate
and submit its installer workflow after the hosted syntax pass. Inspect that
new run's two macOS jobs and annotations once status is available. Do not retry
run `46656500538`, dispatch another run, change runner labels, weaken required
checks, substitute a platform, or count a cancellation as a pass. Keep package
acceptance pending until the required iOS and both macOS jobs pass on the same
immutable candidate pair.

## Remaining limitations and preservation

- macOS DMGs have not been built or validated on either attempt.
- Production signing is not accepted. Physical-device latency is unmeasured.
- Existing workspace preservation record remains: canonical roots unchanged;
  stashes and linked worktrees retained; old root and private backups retained;
  WSL registrations and VHDs retained. This status inspection made no changes.
- No attempt-2 artifact conclusions are recorded here. No artifacts were
  downloaded.

## Terminal follow-up — 2026-12-01, 14:30 UTC

Later status supplied by the task owner reports run `46656500538` attempt 2
failed at `14:30:17Z`. macOS jobs `142692130026` and `142692130340` again
ended cancelled without runner acquisition. The iOS integration job
`142692130489` failed at `14:30:16Z`. This supersedes the 14:17 UTC
nonterminal snapshot; no iOS failure cause is inferred here. Keep package
gate pending for the current candidate. The next permitted installer inspection
is the new exact candidate's run, after the hosted syntax pass.

## Evidence source

Direct authenticated REST API snapshot at `2026-12-01T14:17:00Z`: run attempt
and attempt-jobs endpoints for `46656500538`, attempts 1 and 2; check-run and
annotation endpoints for `142674492300`, `142674492388`, `142692130026`, and
`142692130340`. The terminal 14:30 UTC update is task-owner-supplied; this
session did not independently query the terminal transition.

## New candidate macOS package evidence — 2026-12-01

Bounded GitHub Actions API snapshot at **15:38:21 UTC** for installer run
[46679263746](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46679263746), attempt 1. Its App head is
`de9fba430f529b4e06f74375b5c033a597027a64`; Core is pinned to
`cc67ceafc97cf20df07b4868946a5ff875815e8d`.

| Job ID | Job | Conclusion | Runner | Started / completed UTC |
| --- | --- | --- | --- | --- |
| `142756103644` | macOS x86_64 DMG | **success** | `1000005300` | `15:28:16` / `15:33:03` |
| `142756103703` | macOS arm64 DMG | **success** | `1000005307` | `15:32:56` / `15:37:54` |

For both jobs, the hosted log-derived job metadata reports successful setup,
checkout, Flutter/core setup, Apple cache restoration, architecture-specific
macOS release app build, app thinning/inspection, DMG packaging/staging, DMG
upload and summary steps. The macOS builds and packaging **ran and succeeded**;
these are not runner-acquisition cancellations. Both check-run annotations also
contain a capacity notice about longer macOS arm64 queues and a warning that
`flutter pub get` changed `pubspec.lock` on the runner. Neither annotation
changes the successful job conclusion. The runner-local lockfile warning is
recorded as emitted and is not treated as a repository mutation.

GitHub artifact API metadata, read without downloading:

| Artifact ID | Name | Size | Digest | Expires |
| --- | --- | ---: | --- | --- |
| `15504712865` | `qflistudio-5.0.14-macos-x86_64` | 22,989,501 bytes | `sha256:2f00e95ff62a8fcba78510f8724ff4906d26ee1578cedbc688f8558fea7dbaea` | `2026-12-15T15:32:17Z` |
| `15505128954` | `qflistudio-5.0.14-macos-arm64` | 21,812,708 bytes | `sha256:f914316f42a3081da2a6a0b5efcfcf3fb9b07794b9f6736a64eb26804c9d9fbf` | `2026-12-15T15:37:17Z` |

This new-candidate evidence supersedes the preceding limitation that DMGs had
not been built on the earlier attempts. The earlier run `46656500538` failures
remain historical and unchanged. This snapshot establishes both macOS jobs
passed for the new candidate, but does not assert the full installer run's
overall terminal conclusion or the iOS integration result. No artifact was
downloaded. Production signing and physical-device latency remain unverified.

Next permitted step: retain these successful macOS job conclusions and wait
for the integration owner to provide the full-run/package-gate decision. Do not
retry or redispatch this candidate. Continue this Pi7 assignment only for
bounded macOS inspection of a later explicitly supplied installer run.
