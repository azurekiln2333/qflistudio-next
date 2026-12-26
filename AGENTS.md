<!-- TRELLIS:START -->
# Trellis Instructions

These instructions are for AI assistants working in this project.

This project is managed by Trellis. The working knowledge you need lives under `.trellis/`:

- `.trellis/workflow.md` — development phases, when to create tasks, skill routing
- `.trellis/spec/` — package- and layer-scoped coding guidelines (read before writing code in a given layer)
- `.trellis/workspace/` — per-developer journals and session traces
- `.trellis/tasks/` — active and archived tasks (PRDs, research, jsonl context)

If a Trellis command is available on your platform (e.g. `/trellis:finish-work`, `/trellis:continue`), prefer it over manual steps. Not every platform exposes every command.

If you're using Codex or another agent-capable tool, additional project-scoped helpers may live in:
- `.agents/skills/` — reusable Trellis skills
- `.codex/agents/` — optional custom subagents

Managed by Trellis. Edits outside this block are preserved; edits inside may be overwritten by a future `trellis update`.

<!-- TRELLIS:END -->

# QFLI product workspace rules

These rules apply to every agent and every repository under this directory.
The user requires all builds and tests to run on GitHub-hosted runners.

- Do not run local builds, tests, benchmarks, emulators, or native compilation.
- Do not run dependency installation, SDK installation, or dependency restore.
- Do not download build artifacts, installers, SDKs, or build caches to this workspace.
- Do not run Flutter, Dart, Gradle, CMake, Ninja, Xcode, Hvigor, or package-manager commands that generate output.
- Read and edit source locally. Inspect Git metadata and text without creating build or test outputs.
- Run validation through the repository's GitHub Actions workflows. Read results through GitHub API or log output.
- Keep artifacts on GitHub. Record immutable source revisions, run IDs, job conclusions, checksums, and signing limitations in Trellis.
- Keep durable Trellis tasks, specs, research, journals, and project instructions in version control. Keep local runtime/session state and secrets ignored.
- Use GitHub as the sole remote for migrated clones. Check both fetch and push URLs.
- Preserve another agent's work. Coordinate repository ownership and handoff through Herdr.
- Do not delete shared WSL distributions or old source workspaces without the owning coordinators' preservation decision.
- Folder names follow GitHub repository names. Shared core is `qflistudio-core`; its Dart package name remains `qfli_studio_core`.

Each repository must also commit these restrictions in its own AGENTS.md or project policy so fresh clones on another PC retain the rules. This parent file is a convenience copy, not a substitute for versioned repository policy.

Initial coordinated writer: SQL coordinator, Herdr w62:p1, 2026-11-26.

## Cloud-only execution policy

The user approved this rule on 2026-11-26 for every agent and human workflow.
It overrides older task notes, specs, skills and examples that suggest local validation.

- Do not run builds, tests, analyzers, dependency resolution or package installs on this PC.
- Do not run Flutter/Dart/Gradle/CMake/Ninja/Cargo/npm/hvigor build or test commands locally.
- Do not create native or Flutter intermediates, dependency caches, coverage, test output, simulators, containers or WSL build environments locally.
- Do not download GitHub installer artifacts into this checkout.
- Do not download or extract native build artifacts locally.
- Do not start WSL distributions for project work. `--no-pub` is not an exception to the local test ban.
- Run project validation, packaging and artifact generation only in GitHub Actions. Inspect remote jobs and logs with GitHub tools.
- Local work is limited to source editing, Git operations, text/metadata/hash inspection and herdr coordination.
- Disable IDE auto-build, auto-test and automatic dependency setup when opening this workspace.
- Keep portable Trellis tasks, research summaries, specs, journals and support scripts in Git. Exclude runtime state, raw agent transcripts, caches, generated staging copies and downloaded artifacts.
- Never commit signing keys, signing passwords, tokens or machine-specific overrides.
- Treat GitHub `main` as the integration source. Audit branch/worktree changes before merging or cleaning.
- Coordinate with other product owners through herdr. Do not delete shared WSL distributions or sibling worktrees.

## Temporary worktree location

- Create temporary Git worktrees only under `E:/MyNewProjects/Temp/`.
- Apply the cloud-only execution policy to every temporary worktree and delegated agent.

Canonical migrated checkout: `E:/MyNewProjects/QFLIProjects/qflistudio-next`.
Canonical core sibling: `../qflistudio-core`; Dart package name remains `qfli_studio_core`.
Migration evidence: `.trellis/tasks/11-26-github-main-migration/`.
The Chinese lint command below must also run only in GitHub Actions.

改写中文技术文本时套用受控中文规则：一句一动作、主动语态、一词一义（同一概念全篇同一个词）、不用分号连接动作、句长（指令 ≤ 25 字、说明 ≤ 40 字）、去掉虚动词（进行 / 加以 + 名词）、套话（需要注意的是、在一定程度上）、营销形容词（无缝、强大、赋能、闭环）与含糊词（若干、一些、相关）； 不得改动情态（可能 / 也许）：置信度是内容。机械首查用 python <repo>/scripts/ste-lint-zh.py <文件>。

## 协作规则（用户 2026-12-02 批准）

- 回答先给结论，再给证据（file:line、命令输出、SHA、run ID）。不写防御性、含糊的话。真不知道的事只说一句，并写明用什么检查解决。
- 界面文案直接陈述事实和数据范围，例如"统计从 {date} 开始"。不写"可能未包含……"这类提醒。
- 每完成一处改动就提交。提交信息用 Conventional Commits，英文祈使句。不加 AI 署名。
- 临时 worktree、仓库副本和临时文件只建在 `E:\MyNewProjects\Temp\<仓库>-<用途>-<YYYYMMDD>`。
- 校验通过并合入 main 后，把它们移到 `E:\MyNewProjects\Temp\ARecyclerBin\`。worktree 用 `git worktree move` 移动。不要自行删除任何文件，回收目录由用户清空。
- 不在仓库和工作区目录放临时文件。不提交缓存、日志、下载产物和密钥。
- 本机不跑构建、测试、分析和依赖安装。全部在 GitHub Actions 跑。gh 已登录，直接读 run 状态和日志。
- 每次推送后修到 CI 全绿再汇报。
- 仓库不放签名密钥。正式签名由私有仓 `qflistudio-release` 统一完成。仓库 CI 只产出未签名或 debug 签名的包。
- 改代码或工作流：先推到分支并开 PR。PR 上的 CI 全部 success 后才能合入 main。只改文档和 Trellis 记录可以直接推 main。
- 构建和测试工作流必须有 `pull_request` 触发，保证 PR 上能跑 CI。
- 只保留 `main` 一个分支。分支合入 main 后，删除本地分支和远端分支，把对应的 worktree 移到 `E:\MyNewProjects\Temp\ARecyclerBin\`。
- CI 状态用 gh 读：`gh run list --branch main`。main 最新提交的全部工作流都要是 success。
- 在 Git Bash 里用 herdr 发 `/new`、`/model`、`/thinking` 这类斜杠命令时，先设 `MSYS_NO_PATHCONV=1`，或改用 PowerShell。否则 Git Bash 会把 `/new` 改写成 `D:/ProgramFiles/Git/new`。
- README 只写给用户：英文 README.md，简繁中文放 docs/。构建、测试、CI、签名和验收记录写进 docs/development.md。

## 提交与分支收尾细则

- 提交信息用 Conventional Commits：`type(scope): subject`，英文祈使句，首行不超过 72 个字符。
- 提交信息和 PR 描述不加 AI 署名。不写 `Co-Authored-By`、`Generated with` 这类行。
- 提交前看 `git status`。只提交本次改动的文件，保留其他 agent 的未提交改动。
- 提交后推送到 GitHub。
- Git、云端派发和 PR 操作遵守主 agent 的分工。指定只写文件的 Pi 先交付改动，由主 agent 提交和推送。
- 已合入 main 的临时 worktree 先执行 `git switch --detach`，再用 `git worktree move` 移到 `E:\MyNewProjects\Temp\ARecyclerBin\`，然后删除本地和远端分支引用。
- `E:\MyNewProjects\Temp` 之外的 worktree 只报告路径，不要移动。不要用 `git worktree remove` 或文件删除操作代替移动。
- 未合入的分支：工作还需要，就完成后开 PR，CI 全绿再合入。已过时，就打 `archive/<分支名>` tag 推到远端保留提交，再删除分支。把 SHA 记进 Trellis。
- 打开的 PR 要合入或关闭。关闭时写明原因。
- 收尾时核对：`git branch -a` 只剩 `main` 和 `origin/main`，`gh pr list` 为空。用 `gh run list --branch main --commit <SHA>` 核对 main 最新提交的全部工作流都是 success。

## Herdr 主 agent 与 Pi 恢复规则

- 主 agent 用 gpt-6-astra，推理强度 ultra 或 xhigh。
- 同工作区的 Pi 子 agent 用 `newapi/gpt-6.1-sol`、thinking `max`。切换命令：`/model newapi/gpt-6.1-sol`，再发 `/thinking max`。
- 用 `herdr pane read` 看页脚确认 Pi 的模型和推理强度。
- Pi 出现普通断流、`ECONNRESET`、断开连接，或会话超过 100 轮：发 `/new` 开新会话，再把任务完整重新派一次。
- `EADDRINUSE`、`ENOBUFS`、`ECONNREFUSED` 是端口和网络缓冲问题，不是模型问题。等 30 秒再发 `continue` 恢复同一会话。不发 `/new`，不换模型，不重派任务。
- 只有服务端返回 429、`Too Many Requests` 或 `concurrency limit` 才算并发限制。遇到并发限制先发 `/new` 开新会话并重派。重派 3 次仍失败，才把受限的 Pi 切到 `newapi/deepseek-v4.1-flash` 并重派。下一项任务开始前切回 `newapi/gpt-6.1-sol`。
- 给 Pi 派任务时写清仓库、目标、验收条件和上面这些规则。

## 分支、PR 与 CI 的对应关系

- PR 的 CI 用 `gh pr checks <编号>` 或 `gh run list --branch <分支名>` 读，看的是该 PR head SHA 的结论。
- `main` 的 CI 用 `gh run list --branch main --commit <SHA>` 读，看的是合入后新提交的结论。
- 两处都要看，只看一处不算核对完。旧提交的结果不能当新提交的验证。
- CI 全绿是合并门槛，不是真机验收结论。设备运行、签名和产物验收单独记录。

## README 规则（用户 2026-12-02 批准，父 PRD 第 5 节）

- 每个仓库三份：`README.md` 英文，`docs/README.zh-CN.md` 简体中文，`docs/README.zh-TW.md` 繁体中文。
- 繁体用台湾用语：程式、檔案、設定、軟體。不要逐字转码。
- 先写英文，再写简体，最后写繁体。三份的章节和事实相同。
- 标题取界面显示的名字，三种语言相同，产品名不翻译。来源按顺序取 OHOS `AppScope/app.json5` 的 label、Android `android:label`、应用 `title`。三处不一致时用 OHOS label，并在 pane 里报告。core 标题是 `QFLIStudio Core`，git 标题是 `QFLIStudio Git`。
- 语言切换行固定在标题下一行：
  - `README.md`：`English | [简体中文](docs/README.zh-CN.md) | [繁體中文](docs/README.zh-TW.md)`
  - `docs/README.zh-CN.md`：`[English](../README.md) | 简体中文 | [繁體中文](README.zh-TW.md)`
  - `docs/README.zh-TW.md`：`[English](../README.md) | [简体中文](README.zh-CN.md) | 繁體中文`
- 章节顺序：标题与语言切换、一句话简介、截图（仓库已有才放，不新建图片）、Features 5 到 8 条、Platforms、Getting started 3 到 5 步、Privacy、Not supported（最多 5 条，没有就省略）、Related projects、License。
- 每节写用户能做什么，不写实现方式。只写 `main` 上已有的功能。
- 最后一行固定为 `Developer documentation: [docs/development.md](docs/development.md)`，中文版翻译这一行。
- README 不写构建、测试、lint 命令，不写 CI、GitHub Actions、Trellis、spec、AGENTS.md 和工作流路径，不写签名、密钥、profile、环境变量、内部脚本路径、内部版本号和未发布功能。
- 上面排除的内容搬进 `docs/development.md`，不丢信息。`.trellis/spec/` 已有的内容只放链接。
- `docs/` 下的文件引用仓库根的图片和其他文件时用 `../`。根目录旧中文 README 用 `git mv` 移进 `docs/` 再改写，并全仓库改旧路径。
- 每份正文 40 到 100 行。英文按 ASD-STE100：主动语态，一般现在时，说明句不超过 25 个词。中文用受控中文「中文-顺」档。
- 每份文件单独提交：`docs(readme): rewrite README for users`、`docs(readme): add Simplified Chinese README`、`docs(readme): add Traditional Chinese README`、`docs: move developer notes to docs/development.md`。
- 仓库有中文 lint 工作流时，改为检查 `docs/README.zh-CN.md` 和 `docs/README.zh-TW.md`，不再检查 `README.md`。lint 只在 GitHub Actions 跑。改了工作流走 PR。


## 合规底线（用户 2026-12-27 要求写入）

这些规则适用于全部 QFLI 仓库。要放宽其中任何一条，先停下问用户。
口径来自 `docs/compliance/2026-11-整改任务书.md` 第 1 节。

- AI 回复始终显示「内容由AI生成」。不删除、不隐藏、不做成可关闭的选项。
- AI 写的文件始终带「本文件由 AI 生成」标识。没有注释语法的类型用 `.ai-generated` 说明文件。新增任何写文件的途径，都走 core 的 `lib/services/ai_file_header.dart`。
- 服务端返回的 `aiGenerated: true` 不能去掉。
- AI、在线终端、云项目、SQL 沙箱和社区，只给已登录并且验证过手机号的账号用。不加绕过的开关、测试账号和白名单。新增联网服务时，同时加进 server 的实名门槛。
- 官方 AI 只经本公司服务器转发到 DeepSeek 官方接口。客户端里不放任何服务端密钥。鸿蒙正式版不显示自定义 AI 接口。
- 界面如实写模型名和备案号。不使用 DeepSeek 的图标，不写「官方合作」这类话。
- 不新增没有披露的第三方服务、SDK、统计和境外接口。需要新增时，先由用户更新隐私政策。
- 登录日志、操作日志和举报记录留存 365 天，以 server 的 `src/audit-retention.js` 为准。不缩短，不提前清理。
- 审核记录里只放假名，不放用户原始 ID。
- 日志不写密钥、令牌、提问内容、AI 回复和用户代码。
- 审核服务不可用或没有配置时，拒绝发布。任何情况下都不改成放行。
- 额度、权限和限流只由服务端判断。客户端只显示结果。
- 不关闭 TLS 证书校验。
- 保留注销账号、撤回同意、用户协议、隐私政策和举报的入口。

## 对外文字（用户 2026-12-26 要求）

- 提交、分支名、PR、issue、评论、任务文件和 CI 输出都是公开的。
- 只写这次改了什么、用户能看到什么变化。
- 不写产品的经营计划、内部服务的名字和地址、没公开的功能和日期。
- 任务来自内部文件时，只写技术上的改动，不引用、不链接、不转述那份文件。
- 不写没修好的安全问题。直接告诉用户。
- 拿不准能不能写，先不写，问用户。
