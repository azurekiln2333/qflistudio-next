# QFLI 项目工作台：从说需求到上线

> 状态：规划中。第一期的底层代码已写好，core 部分已合并，server #3 没合并，其余都没动手。所有者 2026-12-26 叫停了写代码，现在只改方案。
> 别的 agent 从这里开始读，再读自己要做的子任务。

## 目标

QFLI 现在的首页、云项目、远程电脑、agent 会话各在一处，很割裂。
改成一个项目工作台：手机和电脑打开都是所有项目，每个项目写着 AI 在做什么、构建过没过、有没有事等人。

一整圈是：说需求、AI 改、构建、试用、合并、上线、盯着。坏了就开一张新卡，回到 AI。
手机应用和小工具不用上线，到合并就算完。

## 所有者已定

这些来自所有者 2026-12-26 的原话。改动前必须先问所有者。

1. 打开就是所有项目，不是聊天框。手机和电脑都一样。
2. 一个项目对应一个 GitHub 仓库。GitHub Actions 只做构建和测试，不当云机和后端。
3. 项目跟账号走，不分云项目和本地项目。列表写明是否已完整下载、大小、分支、复刻来源。一行放不下的放进详情对话框。
4. 要高效。
5. 登录了账号、开了项目同步，项目基本信息和仓库绑定必须存进 QFLI 自己的服务器。
6. AI 能在手机上跑，能接外部服务，能用自己的电脑和 VPS，也能用 QFLI 服务器。都要能用，由用户选。
7. 多平台备份：GitHub、GitLab、CNB、Gitee、GitCode。要有通用接口，以后加平台不用大改。
8. 多台手机和电脑登录同一个账号，都能同步和备份。优先走托管平台，少用服务器。
9. 换机器不用手动重新绑远端，也不用逐个平台重新登录。平台登录加密存储。支持 OAuth、令牌、HTTPS 和 SSH。
10. 用 Herdr 带队：1 个主 agent、4 个子 agent、1 个看门狗。每个的模型和状态随意设。Codex、Claude Code、Pi 等工具都要兼容。
11. 每个 agent 一个 worktree，界面要显示。任务进度卡在右上角，做完一步打一个勾。
12. 跟自己的服务器运维连起来。
13. 登录后所有设备互联。手机能远程控制电脑上的 agent、Herdr 和 PowerShell。考虑 Cloudflare Tunnel，并结合 LocalMCP（ssesweb/local-mcp，「本地智控」）。
14. UI 分电脑和手机两套。具体决定见 `12-26-workbench-ui`。
15. 几个项目能合成一个工作区，首页要看得到。

## 我们先定的默认，能改

- 六期的顺序，见下表。
- AI 在哪跑默认「自动」：手机先跑，锁屏交给在线的电脑或 VPS。
- 合并由人点，不弹确认，6 秒内能撤销。
- 上线、重启、回滚由人点。
- 一个主仓库，其他平台单向备份。默认备份到 Gitee 和 CNB。
- 设备互联的选路：同一网络、Cloudflare Tunnel、自己的中继。
- LocalMCP 先借鉴做法，再当可选工具认出和打开，不搬代码。
- 部署先支持 Komodo。
- 工作区第一期能看、建、开，一张卡改几个仓库放第三期。

- 鸿蒙存令牌：第一期之后马上补，补好鸿蒙再加入。
- 手机通知：先做 iPhone 和鸿蒙，安卓先接 FCM，国内各家等上架后再接。推送里只有固定的一句话。
- 其他语言的构建模板：和第二期同时做，一种语言一个 PR。

## 还没定

见 `research/open-questions-and-evidence.md`。会改变做法的有三件：

- 2 核 2 GB 的机器跑不带界面的 AI 占多少内存。第二期第一件事就是量它。
- 国内手机走 Cloudflare Tunnel 快不快。第二期动手前测。
- 从 App 里替用户开 Codespaces，GitHub 条款没写明。第六期前问 GitHub。

## 分期和子任务

| 期 | 子任务 | 做完能试什么 | 先要有 |
| --- | --- | --- | --- |
| 1 | `12-26-workbench-p1-loop` | 打开就是合好的项目清单。对一个网页或 Flutter 安卓项目说一句话，AI 改、GitHub 构建、失败自己修、所有者试用后合并。 | 无 |
| 2 | `12-26-workbench-p2-devices` | 登录同一个账号，手机看到并控制电脑上的 Herdr、终端和各家 agent。锁屏后 AI 在电脑或 VPS 上接着改。 | 第 1 期 |
| 3 | `12-26-workbench-p3-agent-team` | 一张卡交给一支队伍：1 个队长、4 个子 agent、1 个看门狗。每个 agent 一个 worktree。 | 第 2 期 |
| 4 | `12-26-workbench-p4-deploy` | 项目绑一个部署位置。合并后点一下上线，盯 5 分钟，坏了能回滚，再开新卡交给 AI。 | 第 1 期 |
| 5 | `12-26-workbench-p5-multi-host` | 一个主仓库，其他平台单向备份。新设备扫码后各平台不用再登录，一次恢复全部仓库和远端。 | 第 2 期 |
| 6 | `12-26-workbench-p6-runners` | 没有电脑也能用自己的 Codespaces，或排队用 QFLI 服务器。手机断网时用语言 App 跑。 | 第 2 期 |
| 1 之后马上 | `12-26-workbench-ohos-storage` | 鸿蒙手机登录 GitHub，关掉应用再打开还是登录的，能走完第一期的一圈。 | 第 1 期 |
| 和第 2 期同时 | `12-26-workbench-build-templates` | 拿一个 Java、Python、Go、Rust、C++ 或 Lua 项目说一句话，GitHub 能构建、跑测试、给出结果。 | 第 1 期 |
| 随第 1 期 | `12-26-workbench-ui` | 电脑一套（Linux、macOS、Windows），手机一套（iOS、Android、HarmonyOS）。两套共用颜色、图标、状态和文字。 | 无 |

## 第一期底层已经写好，别重写

历史记录（2026-12-26）：所有者暂停了 UI 写码。当天所有者点头，core 的三个 PR 已合并进 core `main`（`31aefb8`），12 项检查全绿，[run 51950844326](https://github.com/azurekiln2333/qflistudio-core/actions/runs/51950844326)。server #3 没合并。

最新决定（2026-12-27）：所有者批准直接实现正式 UI。真机预览不再是开工门槛。新版替换旧界面入口，旧功能按 UI 子任务保留。构建、测试和分析只在 GitHub Actions 运行。

| PR | 内容 | 状态 |
| --- | --- | --- |
| [core #13](https://github.com/azurekiln2333/qflistudio-core/pull/13) | GitHub 登录续期，用已登录的账号推送 | 已合并，`66a1ae7` |
| [core #14](https://github.com/azurekiln2333/qflistudio-core/pull/14) | `lib/host` 接口和 GitHub 适配器 | 已合并，`ba73e90` |
| [core #15](https://github.com/azurekiln2333/qflistudio-core/pull/15) | 账号项目清单：模型、合并、本机状态、同步 | 已合并，`31aefb8` |
| [server #3](https://github.com/azurekiln2333/azurekiln-qfli-server/pull/3) | 项目清单表和接口 | 没合并，`ba1e84c` 全绿 |

- server #3 只有项目清单。工作区表和卡片归属表还没做，要另开 PR 补。
- 交接记录：core `main` 的 [`.trellis/tasks/12-26-phase1-foundation/implement.md`](https://github.com/azurekiln2333/qflistudio-core/blob/main/.trellis/tasks/12-26-phase1-foundation/implement.md)。先读它再动手。它写在合并之前，合并状态以上面的表为准。
- 合 server #3 前先备份数据库，再等所有者点头。
- next 还锁着旧的 `CORE_REF`，现在的 App 不受影响。换新版要所有者点头。

## 旧任务听谁的

这些任务还开着。跟新方案冲突的地方，以这份方案为准。没冲突的要求照旧。
旧任务的状态由所有者改，别的 agent 不要关、不要删。

| 旧任务 | 新方案换掉的 | 还算数的 |
| --- | --- | --- |
| `11-12-agents-workbench` | 首页和项目页的结构（R1、R2、R4 到 R6）。对话改成卡片里的一栏 | 输入卡片的工具行、各平台同一套 agent、登录后才能用。`research/F-rework-audit.md` 的退回原因 |
| `11-16-home-tutorial-tools-ui`、`11-16-home-fab-tabs-search` | 首页的标签和排序。云端项目不再单独一个标签 | 搜索收成图标，点了才展开。教程和工具页的要求 |
| `10-23-studio-release-ux-workspaces` | 第 6 条，首页隐藏云端项目。现在云端项目进同一张清单 | 工作区的保存、打开和缺成员处理。教程、示例、工具、积分的要求 |
| `11-23-mobile-files-agents`、`11-23-home-agents-tab` | 首页单独的 Agents 标签。会话归到项目的卡片里，另留「全部会话」入口 | 点会话直达对话。分享、外部文件夹、文件互通的要求 |
| `11-24-large-screen-workbench`（已完成） | 大屏的外观和首页布局，照 `12-26-workbench-ui` | 手机和大屏的判断方法、只有一个编辑器、文件树和编辑器的归属 |
| `11-25-workbench-ui-cleanup` | 大屏的外观和入口位置 | 现有功能清单、快捷键、同一动作不放多个入口 |
| `11-15-agent-chat-usability`、`12-01-herdr-standalone-client` | 会话列表放在哪 | 对话流的展示、加载速度、不编造拿不到的信息 |
| `11-21-remote-account-binding`、`11-20-cloudterminal-import` | 配对方式改成登录后扫码允许，并加端到端加密 | 账号绑定、撤销、令牌分开保存。旧配对方式留到新方式验收完 |
| `11-22-harness-hub`、`12-02-agent-cli-adapters` | 无 | 全部。第三期在它们上面做 |
| `11-23-device-sync` | 没做完的改动改走 `qfli-sync` 私有仓库 | 没有 GitHub 时用设备互传，Git 项目从主仓库拉 |
| `12-02-cross-app-toolchains` | 无 | 全部。第六期用它在断网时跑 |

## 约束

- 现有功能一个不少。可以换位置，不能去掉或藏起来。
- 不加第二个编辑器。同一页里切换内容，不连跳三层页面。
- 旧项目不用用户动手迁移。
- 第一期只证明一圈能走通，不往里加东西。
- 安全规则在 `security.md`。标了期数的规则没做完，那一期不能发布。
- 构建和测试只在 GitHub Actions 跑。代码走 PR，CI 全绿后由所有者决定合并。

## 总验收

- 一台新手机从登录走到合并，中间不用离开 QFLI。
- 一台新电脑登录、扫码后，项目、远端和平台登录都在。
- 电脑带队做完一张卡，手机全程能看、能停、能改模型。
- 故意上线一个坏版本，能回滚，新卡带着日志回到 AI。
- 每条路径断网、锁屏、关机各试一次，不丢改动，不重复做。

## 文件

| 文件 | 内容 |
| --- | --- |
| `design.md` | 整体设计：项目、卡片、带队、上线、托管接口、备份、互联、在哪跑 |
| `implement.md` | 动手顺序、每期的检查和回退 |
| `security.md` | 安全规则：风险、规则、哪期做、怎么验 |
| `research/screens-and-states.md` | 每一步的界面和状态，给 UI 用 |
| `research/loop-walkthrough.md` | 各种情况查漏、第一期每一步、两张小表 |
| `research/agents-and-deploy.md` | 各工具的能力，上线和回滚 |
| `research/connection-and-localmcp.md` | Cloudflare Tunnel 和 LocalMCP |
| `research/signin-and-encryption.md` | 各平台登录方式和加密 |
| `research/status-hosts-and-backup.md` | 项目状态来源、备份边角、GitHub 权限、平台额度 |
| `research/notifications.md` | 手机通知走什么通道、别人能看到什么、没通道时怎么办 |
| `research/open-questions-and-evidence.md` | 没确认的事和代码位置 |
