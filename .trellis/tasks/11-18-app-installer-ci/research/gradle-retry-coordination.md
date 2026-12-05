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

同一 job 在前一天的 PR head `47411789720` 上通过。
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
| 改动文件 | `.github/workflows/app-installers.yml` |
| 已取消的旧 head | `e6ca507`，不计入完成 |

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

绝对路径与步骤的 `working-directory` 无关，两种写法都不会再错。

## 两套重试实现尚未统一

| 文件 | 来源 | SHA256 |
|---|---|---|
| `tool/ci/run_gradle_with_retry.sh` | PR #7 | `13b6aa87cc4b1d0dcb143774075e387eb165244a79d8c0a8f86dc6ce3e57a109` |
| `tool/ci/gradle_retry.sh` | PR #9 | `c7283978c6025c294c25e4bb7bc266550f8f91ac1eb6337d1da3e7e5ab4927f7` |

PR #9（`feat/gradle-retry-helper`，head `f615dd8da98ae74870943c3408602c3c0e373110`）新增
`tool/ci/gradle_retry.sh` 和 `docs/development-gradle-retry.md`。
该文档把 `tool/ci/run_gradle_with_retry.sh` 描述成两个工作流共用的文件，
但这个合并尚未发生，两个文件内容不同。

PR #9 的匹配模式覆盖 `Could not find <group>:<artifact>` 和
`There are N more failures with identical causes`。
PR #7 的模式只覆盖状态码和传输错误。
Gradle 在首次 429 之后打印前两种形态，因此 PR #7 的模式对 `47484700317` 那种形态不够。

合并顺序需要主会话决定：
先合 #9，则把两个调用点统一指向 `tool/ci/gradle_retry.sh`，并删除 `run_gradle_with_retry.sh`。
先合 #7，则 #9 负责删除兼容入口。

## 5. 已记录的违规：本地运行中文 lint

2026-12-05，负责本文件的 pane 在本机运行了两次 lint 命令：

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

## 待补

主会话通知 #7 到 #8 合并完成后，在本文件补：

- 合并后的 `main` SHA。
- `main` 上各工作流的 run ID 和结论。

在此之前不写合并结果，不改共享 checkout，不推送 `main`。
