# Next 遗留分支退役审计

## Root 执行回执（2026-12-02）

Root 重新读取远端 refs，确认 main 仍为 `acd233d91ccd0238a31875f78cf0733b54c39278`。
五个分支的 ancestry 检查均返回 0，open PR 列表仅有本任务的 PR #1。
随后 `git push origin --delete` 成功删除下述五个已合入的远端分支。
这些提交保留在 main 历史中。没有删除工作树或产品文件。
当前工作的 conversation、rollout、README 和工具链契约分支保留至各自完成集成。

## 范围与方法

审计远端分支：`ci/agents-tabs`、`ci/large-screen-workbench`、`ci/mobile-files`、`ci/mobile-final`、`feat/large-screen-workbench`。

采用只读 Git 和 GitHub API 检查：远端 ref、`git log`、`git merge-base`、`git cherry`、diff、GitHub PR 历史、Actions run 和当前 source 引用。未 fetch、切分支、提交、推送、删引用、移动 worktree 或打 tag。未运行构建、测试或分析。

### 审计基线

- GitHub `main` 和本地 `origin/main` 均为 `acd233d91ccd0238a31875f78cf0733b54c39278`。`gh api repos/azurekiln2333/qflistudio-next/branches/main` 与 `git ls-remote --heads origin` 返回相同值。
- GitHub API 和 `git ls-remote` 确认五个目标分支 ref 仍存在，且 SHA 与本地 tracking ref 一致。
- 五个目标分支都满足 `git merge-base --is-ancestor origin/<branch> origin/main`。反向检查都返回非祖先。每个 `git rev-list origin/main..origin/<branch>` 数量为 0，`git cherry origin/main origin/<branch>` 没有输出。
- 五个分支也都是 `origin/feat/agent-conversation-ui`（`685f1fbb3689a05e406934f5d807823474e8f675`）和 `origin/feat/next-product-rollout`（`8c571b9badf60a73bba1a5dc5fc88bd4bec34d90`）的祖先；各自相对这两个 feature 的独有提交数为 0。
- GitHub PR 历史的 all-state 列表当前只有无关的 PR #1，head 为 `feat/agent-conversation-ui`。按目标分支和目标 SHA 查询 PR 均未发现这五个分支的 PR。`gh pr list --state all --head <branch>` 返回空列表。
- 历史提交虽已合入 `main`，但不等于提交里的功能已过时。下面分别评估 branch ref 与功能价值。

## 分支审计

### `ci/agents-tabs`

- tip：`0830e392fcf5dc7bc48dec59758e3d6347351950`，提交标题 `ci(home): pin atomic tab-order restoration`。
- tip 只改 `.github/workflows/app-installers.yml` 的 `CORE_REF`，从 `e2ba82c1...` 更新到 Core `d2eca95626726961fd5461e94e5c50c1389fd088`。无产品源码改动。
- 当前 Next `main` 的 installer 工作流在 `.github/workflows/app-installers.yml:83-85` 使用 App `5.0.14` 和 Core `8e031313ffc8d531c5a6b4d131f721f35da04c86`。旧 Core pin 已被取代。
- Agents 首页功能并未过时：Core `main` 的 `lib/pages/home_page.dart` 仍构建并保留 Agents 标签；Next `test/studio_home_release_test.dart:119,182` 仍断言 Agents 标签。
- Actions：run `45216473898` 对 tip 的 push 检查为 success；run `45224073234` 是相同 SHA 的 main 工作流触发，结论 failure。运行链接：[45216473898](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45216473898)、[45224073234](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45224073234)。
- PR：未发现。
- 建议：可退役这个已合入的 CI 分支引用，不要据此移除 Agents 功能。tip 没有未合入提交，也没有独立产品改动需要额外 cherry-pick。

### `ci/large-screen-workbench`

- tip：`69656b4ab14e706e85907ef4c4205d8cd35a1338`，提交标题 `feat(workbench): bridge device family and Windows directory drops`。
- tip 是功能提交，不是单纯 CI pin。改动 9 个文件：Android、iOS、HarmonyOS 的原生设备形态桥接；Windows 文件夹拖放 native runner；以及 installer 工作流 Core pin。
- 这些功能仍有当前调用。Next `main` 的 Android、iOS、HarmonyOS 原生侧仍有 `qflistudio/form_factor` 通道；Windows `runner/flutter_window.cpp:84` 使用 `qflistudio/folder_drop`，`runner/folder_drop.cpp:60` 注册 OLE drop target。Core 当前 `lib/layout/app_form_factor.dart`、`lib/shell/large_screen_workbench.dart`、`lib/services/desktop_folder_drop.dart` 消费这些通道。
- Next `main` 当前 installer 将 `APP_VERSION` 设为 `5.0.14`，发布说明（`.github/workflows/app-installers.yml:2570`）列出平板／桌面工作台、Agents、可调整面板、桌面快捷键与 UI 缩放，并说明手机 UI 不变。Core `main` 的 `lib/app.dart:236` 仍路由到 `LargeScreenWorkbench`。
- 该 tip 的 Core pin `3ef32e6e...` 已由 Next 当前 installer 的 `8e031313...` 取代。
- Actions：run `45244494258` 在该 tip 的手动 installer workflow 失败；较新的 release tip 另见下方 `feat/large-screen-workbench` 的成功 run。链接：[45244494258](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45244494258)。
- PR：未发现。
- 建议：`ci/large-screen-workbench` 作为分支引用可退役，因为 tip 已是 `main` 祖先；必须保留 main/core 中的功能实现。不要把已合入误判为功能过时。

### `ci/mobile-files`

- tip：`ef5e222e5b5411682686d4f6c5b4cac3b3f3ce3a`，提交标题 `ci(release): verify corrected mobile file and agent tests`。
- tip 只更新 `.github/workflows/app-installers.yml` 的 Core pin，从 `f4341285...` 改为 `0bf1ffaf22b8c0af88c22efd62bfbf0e74d9d428`。
- 这个 pin 已被 `ci/mobile-final`、后续 workbench release pin 和当前 `8e031313...` 替换。当前安装器仍有独立的 Java receiver source pin `JAVA_REF=60d97c...`，但它不是本分支的旧 Core pin。
- 移动文件能力没有被替代：Next `main` 仍有 Android `ShareInboxBridge`、iOS `ShareInboxBridge`／`ExternalFolderStore`、HarmonyOS `ShareInbox`，并由 `lib/main.dart` 启动 `PlatformShareInbox`。这些调用在当前源文件中仍可见。
- Actions：run `45161937167` 在 tip 的 push workflow 结论 failure。链接：[45161937167](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45161937167)。
- PR：未发现。
- 建议：可退役已合入分支引用；保留移动端接收与文件入口实现。无需为该分支 cherry-pick。

### `ci/mobile-final`

- tip：`055dd223e4641419cc8e603405a134508508094c`，提交标题 `ci(release): pin core after mobile widget verification`。
- tip 只把 `.github/workflows/app-installers.yml` 的 Core pin 从 `0bf1ffaf...` 更新到 `d3d899571382121d3b5d69dd36b60222e5fa0b37`。
- 该 pin 已被后续 Core pin 和当前 `8e031313...` 取代。Agents 与移动文件行为由已合入源码继续实现；`test/studio_home_release_test.dart:119,182` 覆盖 Agents tab，Android／iOS／HarmonyOS 的接收端源码也仍在 `main`。
- Actions：run `45165599562` 在 tip 的 push workflow 成功；run `45167787307` 在同 SHA 的 `v5.0.11` workflow 成功。链接：[45165599562](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45165599562)、[45167787307](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45167787307)。
- PR：未发现。
- 建议：可退役已合入分支引用。保留已合入的 Agents 与移动文件功能。

### `feat/large-screen-workbench`

- tip：`7104c64ef545ca006533140794729c2f2f40795f`，提交标题 `ci: pin cloud-verified core workbench release`。
- tip 自身只改 `.github/workflows/app-installers.yml` 的 Core pin，从 `beb68c78...` 更新到 `ee83f1c0d72708547d0692e6cd05498d3539ce02`。
- 该分支包含前述 `69656b4...` 工作台功能；`7104c64...` 不是功能实现的唯一载体。Next `main` 的提交图保留两者，当前 `5.0.14` release 也继续说明工作台功能。
- **仍有直接的 SHA 引用价值**：Core `main` 的 `.github/workflows/core-check.yml:20,40-41,303` 和 `.github/workflows/core-consumer-check.yml:41-42` 固定检出 Next SHA `69656b4ab14e706e85907ef4c4205d8cd35a1338` 作为 Core 测试 consumer fixture。该 SHA 是本分支历史中的祖先，也是 Next `main` 的祖先。引用目标是 commit SHA，不是 `feat/large-screen-workbench` 分支名。
- 当前 Next installer 的 `CORE_REF` 为 `8e031313...`；`ee83f1c0...` 已不再是 release pin。旧 pin 被替换不表示 Core CI fixture 的 App SHA 应更新。更新该 fixture 属于 Core CI 决策，不在本审计授权范围。
- Actions：run `45379444606` 在 tip 的手动 installer workflow 成功；run `45381733320` 在同 SHA 的 main push workflow 结论 cancelled；run `45381816968` 在同 SHA 的 `v5.0.13` workflow 成功。链接：[45379444606](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45379444606)、[45381733320](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45381733320)、[45381816968](https://github.com/azurekiln2333/qflistudio-next/actions/runs/45381816968)。
- PR：未发现。
- 建议：可退役已合入的分支引用；必须保留 `69656b4...` 这个 commit 可由 Next main 取得，因 Core CI 仍按 SHA 固定使用它。该 SHA 已属于 main 历史，当前证据不需要另建 branch archive tag。不要修改 Core fixture pin。

## 汇总结论

| 分支 | tip 中的改动 | 当前 main／feature 状态 | 当前活跃调用或 pin | 建议 |
|---|---|---|---|---|
| `ci/agents-tabs` | installer 的旧 Core pin | 已合入 main；main 与 rollout feature 皆含该提交 | Agents UI／回归断言仍在；旧 pin 已更新 | 退役分支引用，保留功能 |
| `ci/large-screen-workbench` | 原生 form-factor bridge、Windows folder-drop 与旧 Core pin | 功能提交已合入 main，后续 feature 继续包含 | main 的 Android/iOS/OHOS/Windows 与 Core large-screen shell 当前仍调用 | 退役分支引用，保留功能 |
| `ci/mobile-files` | installer 的旧 Core pin | 已合入 main；main 与 rollout feature 皆含该提交 | Android/iOS/OHOS 分享收件箱仍在 main | 退役分支引用，保留功能 |
| `ci/mobile-final` | installer 的旧 Core pin | 已合入 main；main 与 rollout feature 皆含该提交 | Agents 与移动文件实现仍在 main；pin 已更新 | 退役分支引用，保留功能 |
| `feat/large-screen-workbench` | installer 的旧 Core pin；祖先含工作台功能提交 | 已合入 main；main 与 rollout feature 皆含该提交 | Core CI 仍按 SHA 使用 Next `69656b4...` fixture | 退役分支引用；保留 main 内的 fixture commit 与功能 |

以上分支均没有仅存在于分支 tip 的待合入提交。逐 SHA 的 PR 查询未发现对应 PR，未发现待处理 PR。建议针对的是已合入分支引用，不是删除或替换代码、release evidence、Core workflow fixture，也不是清理相关 worktree。本次没有执行任何分支收尾动作。

审计快照基于 `origin/main` `acd233d91ccd0238a31875f78cf0733b54c39278`、Core `origin/main` `acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`、Next `origin/feat/agent-conversation-ui` `685f1fbb3689a05e406934f5d807823474e8f675`、Next `origin/feat/next-product-rollout` `8c571b9badf60a73bba1a5dc5fc88bd4bec34d90`。
