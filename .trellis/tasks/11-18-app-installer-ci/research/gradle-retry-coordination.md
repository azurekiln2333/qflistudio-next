# Gradle 依赖下载重试：#7 / #8 协作记录

本文件只记录 PR #7、PR #8 的状态和证据。
本文件不代表 `11-18-app-installer-ci` 完成，只记录该任务下的一项 CI 缺陷修复。

## 证据来源规则

本文件只写 `gh` 读到的证据，包括 run ID、job ID、结论、日志原文和提交 SHA。
本文件不写本地运行结果。
仓库根 `AGENTS.md` 的 cloud-only 规则禁止在本机运行构建、测试、lint 和分析器。
本地 lint 结果不能作为验收证据。下面第 5 节记录本次已发生的一次违规。

## 用户强制策略（2026-12-05）

以下策略由用户在当前会话下达，适用于全部 agent 和全部 pane。

- 所有构建、任何测试，lint 和分析器、依赖安装和 restore、打包、模拟器与编译，只在 GitHub Actions 运行。用 `gh` 读结果。
- 临时文件和 worktree 只放 `E:/MyNewProjects/Temp`。
- 操作重试上限 100 次。每次重试前先检查上一次结果。
- 不改别人负责的文件。
- 不创建 agent 或 pane。
- 不创建新的 Trellis 任务。
- 不把两个 PR 的修复称为整个旧任务完成。
- 负责 #7 / #8 的 pane 不合并 PR。合并由主会话运行。
- 不新建除 PR #11 以外的文档 PR。不提前合并。

## 缺陷

`main` 提交 `972bbf2` 上，两个工作流因为同一个原因失败。

Gradle 在 settings 阶段解析插件时，Maven Central 对共享 runner 的 IP 返回 429。

```
Could not GET '.../kotlin-gradle-plugins-bom/2.2.20/kotlin-gradle-plugins-bom-2.2.20.pom'
Received status code 429 from server: Too Many Requests
```

同一 job 在前一天的 run `47411789720` 上通过。
该 run 的 head SHA 是 `6dc208f4e6dbfb3e20590514e039aae6197ef7b5`。
因此这不是代码回归，是外部限流加上流程没有重试。

| 工作流 | 失败 run | 失败 job |
|---|---|---|
| App installers | `47484700317` | Android release APKs |
| Android toolchain host tests | `47484700286` | Compile and test Android toolchain package |

## PR #7 Android 工具链宿主测试

| 项 | 值 |
|---|---|
| URL | https://github.com/azurekiln2333/qflistudio-next/pull/7 |
| 分支 | `fix/android-toolchain-gradle-retry` |
| base | `main` |
| head SHA | `c00c410b8e170f2540794214c4cd3d5503ba46d5` |
| 状态 | OPEN，MERGEABLE，head 上全部 check 通过 |
| 改动文件 | `.github/workflows/android-toolchain-host-check.yml`、`tool/ci/run_gradle_with_retry.sh` |

head `c00c410` 上的 run：

| run ID | 工作流 | 结论 | job |
|---|---|---|---|
| `47558151107` | Android toolchain host tests | success | Require GitHub-hosted execution、Compile and test Android toolchain package |
| `47558150931` | App installers | success | 18 个 job success，`Publish verified release or preview` 按设计 skipped |
| `47558150935` | Agent conversation UI | success | Local conversation regressions、Pinned iOS simulator log-start regression |

前一个 head `653b5ca` 上的 run `47557209503` 失败，exit 127：

```
bash: ../../tool/ci/run_gradle_with_retry.sh: No such file or directory
```

## PR #8 安装包工作流

| 项 | 值 |
|---|---|
| URL | https://github.com/azurekiln2333/qflistudio-next/pull/8 |
| 分支 | `fix/app-installers-gradle-retry` |
| base | `main` |
| 当前 head SHA | `3af0688e5a3980e01ca4e6b26a3e7d15c5a94809` |
| 状态 | OPEN |
| 已取消的旧 head | `e6ca507`，不计入完成 |
| 相对 `#7` 的增量 | 仅 `.github/workflows/app-installers.yml`（29 增，24 删） |
| 相对 `main` | 3 个文件（149 增，26 删）：`.github/workflows/android-toolchain-host-check.yml`、`.github/workflows/app-installers.yml`、`tool/ci/run_gradle_with_retry.sh` |

`#8` 自 `e6ca507` 起已包含 `#7` 的内容，所以当前 head 相对 `#7` 只多 `app-installers.yml` 一处改动。
相对 `main` 则是三个文件。

当前 head `3af0688` 上的 run：

| run ID | 工作流 | 结论 |
|---|---|---|
| `47560783769` | Android toolchain host tests | success |
| `47560783457` | Agent conversation UI | success |
| `47560783455` | App installers | 记录时仍为 queued，结论未定 |

上一 head `5f09c41` 上的 run：

| run ID | 工作流 | 结论 |
|---|---|---|
| `47559849262` | Agent conversation UI | success |
| `47559849319` | App installers | 未全绿 |

`47559849319` 的失败 job：

| job ID | 名称 | 结论 |
|---|---|---|
| `145798715209` | Verify and package Windows assistant | fail，exit 127 |
| `145798656423` | Verify app with OHOS Flutter | fail，exit 127 |
| `145798656449` | Verify core with OHOS Flutter | fail，exit 127 |
| `145798715374` | Android release APKs | fail，exit 127 |

日志原文：

```
Linux:   bash: /home/runner/work/qflistudio-next/qflistudio-next/qflistudio/tool/ci/run_gradle_with_retry.sh: No such file or directory
Windows: bash: D:\a\qflistudio-next\qflistudio-next/qflistudio/tool/ci/run_gradle_with_retry.sh: No such file or directory
```

## 共同根因：helper 文件只存在于 #7

`5f09c41` 上四个失败 job 调用
`$GITHUB_WORKSPACE/qflistudio/tool/ci/run_gradle_with_retry.sh`。
该文件由 PR #7 新增，PR #8 不新增这个文件。
PR #8 只改 `app-installers.yml`，所以该 head 上不存在该路径，四个 job 启动脚本时 exit 127。

`--log-failed` 用 `error|429` 检索不到这些失败，因为这些 job 连 Gradle 都没运行。
要用 `exit code` 或 `No such file` 检索。

## 路径约定

仓库根在 `$GITHUB_WORKSPACE/qflistudio`，因为 checkout 使用 `path: qflistudio`。
`defaults.run.working-directory` 是 `qflistudio`。
步骤若再设 `working-directory: qflistudio/android`，相对路径 `../tool/ci/` 到达仓库根，
`../../tool/ci/` 越过仓库根，落到 `$GITHUB_WORKSPACE`，因此 PR #7 的旧 head 失败。

结论：helper 一律用绝对路径调用。

```
bash "$GITHUB_WORKSPACE/qflistudio/tool/ci/run_gradle_with_retry.sh" <label> <command> ...
```

绝对路径与步骤的 `working-directory` 无关。
精确约束：仓库根等于 `$GITHUB_WORKSPACE/qflistudio`，helper 位于该根下的 `tool/ci/`。
绝对路径在该约束下始终命中。
相对路径只有在 checkout `path` 与 `working-directory` 组合不变时才成立，任一项改动都会失效。
因此只用绝对路径，不再使用相对跳转。

## 已定的合并方案

用户已定方案，不再是待定项：

- `#8` 当前 head `3af0688` 全部检查通过后，按 `#7` 到 `#8` 的顺序合并。
- `#9` 已 closed，不合并。`gh pr view 9` 返回 `CLOSED`。
- canonical 实现唯一：`tool/ci/run_gradle_with_retry.sh`。
- 不保留 `tool/ci/gradle_retry.sh`，也不保留短名兼容入口。

下表仅供追溯，描述关闭前的状态：

| 文件 | 来源 | SHA256 |
|---|---|---|
| `tool/ci/run_gradle_with_retry.sh` | PR #7，canonical | `13b6aa87cc4b1d0dcb143774075e387eb165244a79d8c0a8f86dc6ce3e57a109` |
| `tool/ci/gradle_retry.sh` | PR #9，已 closed，不合并 | `c7283978c6025c294c25e4bb7bc266550f8f91ac1eb6337d1da3e7e5ab4927f7` |

PR #9 的 head 是 `f615dd8da98ae74870943c3408602c3c0e373110`，新增
`tool/ci/gradle_retry.sh` 和 `docs/development-gradle-retry.md`。
该文档把 `tool/ci/run_gradle_with_retry.sh` 描述成两个工作流共用的文件。
`#9` 不合并，所以这段描述不会进入 `main`。

PR #9 的匹配模式覆盖 `Could not find <group>:<artifact>` 和
`There are N more failures with identical causes`。
PR #7 的模式只覆盖状态码和传输错误。
Gradle 在首次 429 之后打印前两种形态，因此 PR #7 的模式对 `47484700317` 那种形态不够。
这是 `#9` 关闭后遗留的已知缺口，由后续任务处理，不在本次文档记录范围内修复。

## 5. 已记录的违规：本地运行中文 lint

2026-12-05，负责本文件的 pane 在本机对同一文件运行了三次 lint 命令。
次数由 session 文件 `$PI_SESSION_FILE` 检索「python .*ste-lint」确认。
三次调用所在的 session 记录行号分别为 207、211、217，对应命令逐次为：

```
python E:/MyNewProjects/QFLIProjects/qflistudio-next/scripts/ste-lint-zh.py \
  ".trellis/tasks/11-18-app-installer-ci/research/gradle-retry-coordination.md"
```

这违反仓库根 `AGENTS.md` 的 cloud-only 规则和用户本次指令。
该结果是本地结果，没有对应 GitHub run ID，不构成云端验证证据。
早期报告曾据此写下「0 hard violations」，该说法已撤回，不作为本记录的验收依据。

处理方式：本文件不再声明 lint 通过。
`ste-lint-zh.py` 的检查若需要保留，只能在 GitHub Actions 运行并给出 run ID。
本次文档 PR #11 未配置 lint 工作流，因此该文件的 lint 状态为未验证。

## 合并结果

`#7` 到 `#8` 已按顺序合并。以下 SHA 和 run ID 全部用 `gh` 读取完整值。

| PR | merge SHA | head SHA | mergedAt |
|---|---|---|---|
| `#7` | `f84cb7c34430c44cdc036d93949eea2f338d4854` | `c00c410b8e170f2540794214c4cd3d5503ba46d5` | 2026-12-06T08:29:14Z |
| `#8` | `0623b38ca344cd07c1da693b9f8b92d3679b401d` | `3af0688e5a3980e01ca4e6b26a3e7d15c5a94809` | 2026-12-06T08:30:02Z |

`main` head 为 `0623b38ca344cd07c1da693b9f8b92d3679b401d`，与 `#8` 的 merge SHA 相同。

### `main` head `0623b38` 的 run

| run ID | 工作流 | 结论 | job |
|---|---|---|---|
| `47628193610` | App installers | success | 18 个 job success，`Publish verified release or preview` 按设计 skipped |
| `47628193556` | Agent conversation UI | success | Local conversation regressions、Pinned iOS simulator log-start regression |

`main` head 上两条工作流全绿，没有失败工作流。

### 中间提交 `f84cb7c` 的 run

`#7` 合并后、`#8` 合并前存在一次 `main` 提交 `f84cb7c`。该提交上的三条 run：

| run ID | 工作流 | 结论 |
|---|---|---|
| `47628129889` | Android toolchain host tests | success |
| `47628129831` | App installers | cancelled |
| `47628129839` | Agent conversation UI | cancelled |

后两条由工作流 `concurrency` 的 `cancel-in-progress` 取消，不是失败。
最终验证点是后续 `main` head `0623b38`，该提交上两条全绿。

### 合并前门禁

`#7`：head `c00c410`，`mergeStateStatus` 为 `CLEAN`，check 结果为 22 SUCCESS 加 1 SKIPPED，无 fail，无 pending。

`#8`：base 变为新 `main` 后 `mergeStateStatus` 一度为 `UNKNOWN`，轮询后转 `MERGEABLE` 与 `CLEAN`，head 与 check 结果未变，才执行合并。
