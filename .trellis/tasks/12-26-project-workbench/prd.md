# QFLI 项目工作台：从说需求到上线

> 状态：规划中。第一期的底层部分已开工，其余都没动手。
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
| 随第 1 期 | `12-26-workbench-ui` | 电脑一套（Linux、macOS、Windows），手机一套（iOS、Android、HarmonyOS）。两套共用颜色、图标、状态和文字。 | 无 |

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
| `research/open-questions-and-evidence.md` | 没确认的事和代码位置 |
