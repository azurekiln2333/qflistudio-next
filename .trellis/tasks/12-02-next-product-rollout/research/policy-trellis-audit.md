# Next policy and Trellis audit — PRD 1.1, 1.2, 5.6

Date: December 2, 2026. Worker: Pi at `w6D:p8`. Model: `newapi/gpt-6.1-sol`, thinking `max`.

## Conclusion

Repo `AGENTS.md` now carries the parent PRD section 1.1 block verbatim, the section 5.6 README line verbatim, and the Pi recovery rules with the ambiguous cross-reference removed. The Trellis port carries scripts, specs, `.codex/` and `.agents/`, and no runtime state. The PRD 5.6 Chinese lint clause does not apply: this repository has no such workflow, and root confirmed that none is added.

`AGENTS.md` is frozen at 143 lines, 13177 bytes, SHA-256 `34d26ef361cb0eadf796fc79bb2faaecf6cd14940d4f9157f440813a7bd59963`. Root committed it as `248a5c824cf77acab4a29c44a75f7315fb4d8af9` during this session, and the worktree file is byte-identical to that commit. This report is the second and last file of this assignment.

## Scope and method

Read before the audit:

- Global rules `C:/Users/lichengyu/.codex/AGENTS.md`.
- Workspace rules `E:/MyNewProjects/QFLIProjects/AGENTS.md`, repo `AGENTS.md`, `.trellis/workflow.md`.
- Spec indexes `.trellis/spec/frontend/index.md`, `.trellis/spec/backend/index.md`, `.trellis/spec/guides/index.md`.
- Parent PRD `12-02-product-rollout/prd.md` sections 0, 1.1, 1.2 and 5.6, plus this task's `prd.md`, `design.md`, `implement.md`, `task.json`.
- Earlier research in this task: `package-rollout-audit.md`, `ui-copy-audit.md`, `branch-retirement.md`, `ohos-app-inspector-design.md`, `release-manifest-acceptance.md`.

Source snapshot: worktree `E:/MyNewProjects/Temp/qflistudio-next-product-rollout-20261202`, branch `feat/next-product-rollout`. HEAD was `0a544ff` when the audit started, `248a5c8` after the policy commit and `175b1ec` after the README integration. File reads used the working tree, not a Git object walk.

Performed: file reads, text and byte comparison, SHA-256 hashing, tracked-path inspection. Not performed: local build, test, analyzer, lint, formatter, dependency operation, product execution, WSL start, artifact download, cloud dispatch, Git write, branch or ref change.

## AGENTS.md findings

### Managed block and verbatim blocks

| Check | Result | Evidence |
| --- | --- | --- |
| Trellis managed block untouched | Pass | Lines 1–21 hold `TRELLIS:START` through `TRELLIS:END`, with no edit hunk inside |
| PRD 1.1 block copied 14/14 lines | Pass | Lines 78–91 match the parent PRD 25–38 code block, compared byte by byte |
| PRD 5.6 README line exact | Pass | Line 92 equals the PRD line with the wrapping backticks and indent removed |
| Concurrency counter is 3 attempts, then fallback | Pass | Line 114 states 3 redispatches before the model switch |
| Port errors keep the session | Pass | Line 113 gives wait 30 s, then `continue` in the same session, with no `/new`, no model switch and no redispatch |
| Model-switch rule scoped to concurrency only | Pass | 429, `Too Many Requests` and `concurrency limit` are the only listed triggers |

### Defects found in the draft and fixed

Line numbers below describe the uncommitted working draft read at session start, 145 lines. Root committed the corrected file, so those lines no longer exist in Git. The corrected text sits at the right-hand column lines.

| Draft | Defect | Now |
| --- | --- | --- |
| Line 114 "按上一条 `/new` 重派" | Preceding line 113 says "不发 `/new`". The reference pointed at the opposite rule | Line 114 restates the action: `/new`, redispatch, 3 attempts, then `newapi/deepseek-v4.1-flash` |
| Lines 117–125 | Section repeated the branch, worktree and recycle facts already at lines 89 and 101, and opened with a paragraph that restated the merge gate | Four bullets, only the two-position CI check and the CI-versus-acceptance boundary |
| Lines 127–143 | Long lines mixed several rules. The `docs/` relative-path rule sat far from the `git mv` rule it modifies | One rule per line, reflowed, related rules adjacent |
| Line 138 | "不丢信息" repeated the move instruction from the previous line | Merged into one line that names the excluded content |

Line count moved from 145 to 143. The two removed lines are the section preamble paragraph at draft line 119 and one merged duplicate.

### Facts retained without change

Lead model `gpt-6-astra` at ultra or xhigh. Pi model `newapi/gpt-6.1-sol` at `max`, with `/model` then `/thinking max`. Footer check through `herdr pane read`. `/new` for a plain stream break, `ECONNRESET`, a dropped connection, or a session past 100 turns. Fallback model `newapi/deepseek-v4.1-flash`, with a switch back before the next task. Conventional Commits, no AI signature. Recycle-bin move through `git worktree move`, no deletion. No signing key in the repository.

## Trellis portability audit — PRD 1.2

| Item | State | Evidence |
| --- | --- | --- |
| `.trellis/scripts/` | Present and tracked, 28 files including `common/` and `hooks/` | Tracked path list under `.trellis/scripts` |
| Specs | Tracked, 42 files across `backend/`, `frontend/`, `guides/` | `.trellis/spec/**` tracked count |
| `.codex/` | Tracked, 8 files: config, hooks, three agent profiles | `.codex/**` tracked list |
| `.agents/` | Tracked, 46 files, 12 Trellis skills | `.agents/skills/*/SKILL.md` |
| `.trellis/.version` | Tracked, `0.6.17` | `.trellis/.version` content |
| `.trellis/.gitignore` | Tracked, ignores `.developer`, `.runtime/`, `.current-task`, `.ralph-state.json`, caches | `.trellis/.gitignore` |
| Task context manifests | 120 tracked JSONL files | Tracked `*.jsonl` count |
| Runtime state | None tracked | Tracked-path search for `.runtime`, `.developer`, `.current-task`, `.plan-log`, `.ralph-state.json`, `__pycache__` returned no match |
| `.trellis/.template-hashes.json` | Absent, and ignored on purpose | Root `.gitignore:89` lists the path |

The template-hash file needs no action. It is absent from this checkout, and the root ignore rule keeps it out. Recording it as missing would create a false gap for every clone.

`icon/` is untracked in the canonical checkout and is not ignored. Keep it out of any commit, per parent PRD 1.2. It is absent from this worktree.

## Hooks and workflow consistency

| Check | Result | Evidence |
| --- | --- | --- |
| `app-installers.yml` runs on pull requests | Pass | `.github/workflows/app-installers.yml:31` |
| `agent-conversation-ui.yml` runs on pull requests | Pass | `.github/workflows/agent-conversation-ui.yml:6` |
| `.trellis/workflow.md` matches `main` | Pass | No diff against `main` for the file |
| Chinese lint job | Not applicable | No `ste-lint` or `zh-CN`/`zh-TW` reference in `.github/workflows/*.yml` |

PRD 5.6 makes the Chinese lint change conditional on a repository that already has such a job. This repository has none, so the clause has no target. `scripts/ste-lint-zh.py` exists, but no workflow calls it. Root closed the question on December 2: the clause does not apply, and this rollout adds no workflow. No workflow file changes for the lint rule.

## Documentation state observed after integration

Root merged the README set into this branch as `175b1ec`. The paths below are present and tracked in this worktree, read after that commit.

| Path | Lines | PRD 5.6 role |
| --- | --- | --- |
| `README.md` | 76 | English user guide |
| `docs/README.zh-CN.md` | 76 | Simplified Chinese user guide |
| `docs/README.zh-TW.md` | 78 | Taiwan Traditional Chinese user guide |
| `docs/development.md` | 160 | Developer, CI, build, signing and acceptance notes |

Each README title is `# QFLIStudioN`, matching the OHOS label. The language-switch line sits on line 3 in all three and matches the AGENTS rule link for link. Each README ends with the fixed developer-documentation line in its own language. All three bodies sit inside the 40 to 100 line range.

## Remaining items

- `.github/release-artifacts.json` is tracked at 21 lines and holds `com.azurekiln.qflistudio` for both `applicationId` and `bundleName`.
- OHOS products keep `"signingConfigs": []` at `ohos/build-profile.json5:3`.
- No policy change remains from this assignment. The AGENTS source is frozen and committed.

## Files written by this assignment

| File | State |
| --- | --- |
| `AGENTS.md` | Frozen, 143 lines, 13177 bytes, SHA-256 `34d26ef361cb0eadf796fc79bb2faaecf6cd14940d4f9157f440813a7bd59963`, committed by root as `248a5c8` |
| `.trellis/tasks/12-02-next-product-rollout/research/policy-trellis-audit.md` | This report |

No other path was modified. Root commits this report together with the branch-retirement audit.
