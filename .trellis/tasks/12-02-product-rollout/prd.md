# 全产品规则、OHOS hap/app 与中央签名推进

用户 2026-12-02 批准本计划。各主 agent 直接执行，建本仓库的 Trellis 任务时不用再问用户。

## 0. 开工顺序（每个主 agent）

1. 读 `C:\Users\lichengyu\.codex\AGENTS.md`（全局规则）。
2. 读本仓库 `AGENTS.md`。
3. 读 `.trellis/workflow.md` 和 `.trellis/spec/` 索引。
4. 确认自己是 gpt-6-astra，推理强度 ultra 或 xhigh。不是就在 pane 里报告。
5. 把同工作区的 Pi 全部切到 `newapi/gpt-6.1-sol`：对每个 Pi pane 执行 `herdr agent prompt <pane> "/model newapi/gpt-6.1-sol"`，再执行 `/thinking max`。用 `herdr pane read` 看页脚确认。
6. 在本仓库建 Trellis 任务，把本文件中和本仓库有关的部分写进它的 `prd.md`。
7. 任务拆给 Pi 并行做。Pi 断流、429、断开，或会话超过 100 轮：发 `/new`，重新完整派任务。
8. Pi 遇到并发限制（429、Too Many Requests、concurrency limit），重派 3 次仍失败：把受限的 Pi 切到 `newapi/deepseek-v4.1-flash`，再重派。之后开新任务时先切回 `newapi/gpt-6.1-sol`。

## 1. 每个仓库都做

### 1.1 规则写进仓库 AGENTS.md

在 `AGENTS.md` 末尾追加下面这一节，原样复制。提交：`docs(agents): adopt workspace collaboration rules`。

```markdown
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
```

### 1.2 补齐 Trellis

当前状态（以 GitHub main 为准）：

| 仓库 | 缺什么 |
|---|---|
| json | `.trellis/scripts/` 缺失，spec 只有 2 个文件，没有 `.codex/` 和 `.agents/` |
| cpp、dart | `.codex/`、`.agents/` 没提交（cpp 本地有未跟踪的） |
| java、web | `.codex/` 没提交（web 本地有未跟踪的） |
| 多个仓库 | `trellis update` 0.6.17 的产物没提交：`.trellis/.version`、`.template-hashes.json`、`.gitignore` 改动 |

做法：核对这些未提交文件是 Trellis 0.6.17 的产物，然后提交 `chore(trellis): ...`。json 参照 qflistudio-next 补齐 scripts、spec、`.codex/`、`.agents/`。`icon/` 是用户放的图标源文件，不要删除，也不要提交。

### 1.3 界面防御性文案

搜索 UI 代码和 l10n 资源（`.arb`、`.dart`、`.ets`、`string.json` 等）里的防御性提醒。关键词示例：可能未包含、部分数据、暂时无法、无法确认、仅供参考、或许、may not、might not include。

改成直接陈述数据范围或状态。例：

- 原文：`当前总计为部分数据，可能未包含全部用量。`
- 改后：`统计从 {date} 开始。` 或 `已统计 {count} 个会话。`

教程正文里的技术事实（例如"Go 不保证 map 遍历顺序"）不是防御性文案，保留。中英文 l10n 一起改。提交：`fix(l10n): state data coverage directly`。

### 1.4 CI 修到全绿

每次推送后用 gh 跟踪。失败就读 `gh run view <id> --log-failed`，修掉，再推。

### 1.5 分支收尾：只剩 main，CI 全绿

1. 列出全部分支、worktree 和打开的 PR：`git fetch --prune`、`git branch -a`、`git worktree list`、`gh pr list`。
2. 对每个非 main 分支检查是否已合入 main。
   - 普通合并：`git merge-base --is-ancestor <分支> origin/main`。
   - squash 或 cherry-pick 合并：`git cherry origin/main <分支>`。
3. 已合入的分支：在它的 worktree 里执行 `git switch --detach`，用 `git worktree move` 把 worktree 移到 `E:\MyNewProjects\Temp\ARecyclerBin\`。再删除远端分支（`git push origin --delete <分支>`）和本地分支。`E:\MyNewProjects\Temp` 之外的 worktree 只报告路径，不要移动。不要自行删除任何文件。
4. 未合入的分支：
   - 工作还需要：完成它，开 PR，PR 上 CI 全绿后再合入 main，然后删分支。
   - 工作已过时：打 tag `archive/<分支名>` 推到远端保留提交，再删分支。把 SHA 记进 Trellis。
5. 打开的 PR：合入或关闭。关闭时写明原因。
6. 验收：
   - `git branch -a` 只剩 `main` 和 `origin/main`。
   - `gh pr list` 为空。
   - 对 main 最新提交运行 `gh run list --branch main --commit <SHA>`，全部工作流都是 success。
7. 汇报：删除了哪些分支，打了哪些 archive tag，main 的 SHA，各工作流的 run ID。

## 2. 应用仓库额外做（next、cpp、dart、go、java、json、lua、note、python、rust、sql、web）

### 2.1 OHOS 产出一个 .hap 和一个 .app

OHOS job 产出未签名的 `.hap` 和 `.app` 两个文件，作为 artifact 上传。`.app` 用 hvigor `assembleApp` 打。`build-profile.json5` 的 `signingConfigs` 保持为空。

### 2.2 Android 产出 release APK

Android job 产出 release APK artifact（未签名或 debug 签名）。go、java、lua、sql 在现有工作流里没找到 APK 步骤，先确认，没有就补上。web 的 Android 正式签名步骤改成和其他仓库一致，不再在本仓库用正式密钥。

### 2.3 新增 `.github/release-artifacts.json`

中央签名仓按这个文件取包。格式固定：

```json
{
  "schema": 1,
  "branch": "main",
  "android": {
    "workflow": "<产出 APK 的工作流文件名>",
    "artifact": "<artifact 名>",
    "files": ["*.apk"],
    "applicationId": "<applicationId>"
  },
  "ohos": {
    "workflow": "<产出 hap/app 的工作流文件名>",
    "artifact": "<artifact 名>",
    "bundleName": "<bundleName>",
    "hap": ["*.hap"],
    "app": ["*.app"]
  }
}
```

artifact 名里有版本号或 SHA 时，写成 glob（例如 `qfli-cpp-ohos-*`）。

### 2.4 各仓库对照

| 工作区 | 仓库 | OHOS bundleName | AGC profile secret |
|---|---|---|---|
| w6D | next | com.azurekiln.qflistudio | OHOS_PROFILE_STUDIO |
| w6J | cpp | com.azurekiln.qfli.cpp | OHOS_PROFILE_FORGE |
| w6M | dart | com.azurekiln.qfli.dart | OHOS_PROFILE_DART |
| w6K | go | com.azurekiln.qfli.go | OHOS_PROFILE_GOSHIFT |
| w6P | java | com.azurekiln.qfli.java | OHOS_PROFILE_JVMX |
| w6Q | json | com.azurekiln.qfli.json | 无（用户还没在 AGC 建 profile） |
| w6R | lua | com.azurekiln.qfli.script | OHOS_PROFILE_SCRIPT |
| w6S | note | com.azurekiln.qfli.note | OHOS_PROFILE_NOTE |
| w6T | python | com.azurekiln.qfli.pyflow | OHOS_PROFILE_PYFLOW |
| w6C | rust | com.azurekiln.qfli.rust | OHOS_PROFILE_RUSTCORE |
| w6B | sql | com.azurekiln.qfli.sql | OHOS_PROFILE_SQLAB |
| w6V | web | com.azurekiln.qfli.web | OHOS_PROFILE_WEBFORGE |

bundleName 已和 profile 一致，不要改。core（w6A）是库，git（w6N）是插件示例，这两个只做第 1 节。

## 3. 中央签名仓 qflistudio-release（w82）

- 本地：`E:\MyNewProjects\QFLIProjects\qflistudio-release`，目前是空目录，还没 `git init`。
- 远端：`https://github.com/azurekiln2333/qflistudio-release.git`，私有、空仓库，默认分支 main。用户已授权初始化并推送。

### 3.1 密钥

- 原件在 `D:\Keystore`。只读文件名，不读内容，不复制，不提交。
- 文件：`suanxiwanjie.jks`（Android）、`suanxiwanjie.p12`（OHOS keystore）、`suanxiwanjie_release.cer`（OHOS 发布证书）、`Profile/<名字>Release.p7b`（AGC release profile，类型 app_gallery）。`material/` 是 DevEco 加密材料，不用。
- 写 `scripts/set-secrets.ps1`，由用户本机运行。脚本读取上面的文件，提示用户输入口令和别名，再用 `gh secret set` 写入本仓库的 Actions secrets：
  - `ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`
  - `OHOS_P12_BASE64`、`OHOS_KEYSTORE_PASSWORD`、`OHOS_KEY_ALIAS`、`OHOS_KEY_PASSWORD`、`OHOS_CERT_BASE64`
  - `OHOS_PROFILE_<名字大写>`，按 `Profile/*Release.p7b` 逐个生成
  - `RELEASE_GH_TOKEN`：fine-grained PAT，对各源仓库有 Actions read、Contents read/write
- 不要自己运行 set-secrets.ps1。

### 3.2 工作流 `sign-release.yml`

- 只用 `workflow_dispatch` 触发。输入：`version`、`repos`（`all` 或逗号列表）、`branch`（默认 main）、`publish`（none/draft/release）。
- 读 `apps.json` 生成矩阵。每个仓库一个 job：
  1. 读源仓库 `.github/release-artifacts.json`。
  2. 找该分支最新一次成功的 run，在 runner 上下载 artifact。
  3. Android：`zipalign -P 16 -f 4`，再 `apksigner sign`，再 `apksigner verify --print-certs`。
  4. OHOS：从 `ErBWs/ohos-sdk` release `26.0.0.821` 取 Linux 包，按 sha256 校验后只解出 `hap-sign-tool.jar` 和 `app_packing_tool.jar`，并用 actions/cache 缓存。
     - 签 .hap：`sign-app -mode localSign -signAlg SHA256withECDSA`。
     - 签 .app：解包，逐个签里面的 hap/hsp，用 `app_packing_tool --mode app` 重新打包，再用 `-signCode 0` 签整个 .app。
     - 签完执行 `verify-app`，并核对 bundleName 和 profile 一致。
  5. 生成 `SHA256SUMS`，上传 artifact。
- 密钥写进 `$RUNNER_TEMP`，设 `umask 077`，在 `always()` 步骤里删除。
- json 没有 OHOS profile：只签 Android，OHOS 步骤输出 notice 后跳过。
- 发布：
  - Android 签名 APK 上传到源仓库已有的对应版本 release（`gh release upload --clobber`）。
  - 不在源仓库创建 `v*` tag，因为 next 等仓库的工作流会被 `v*` tag 触发。
  - OHOS 签名 .hap/.app 只放在本仓库的 artifact 或 draft release 里，供用户上传 AppGallery。release profile 签出的包不能侧载。
- action 一律用 SHA 固定版本，和源仓库一致。

### 3.3 其他文件

- `apps.json`：仓库到 bundleName、profile secret 名的映射（见 2.4）。
- `ohos-sdk.json`：SDK 分卷 asset id、大小、sha256。
- `check.yml`：在云端跑 shellcheck 和 actionlint。
- `README.md`（中文）：secrets 清单、set-secrets.ps1 用法、PAT 怎么建、怎么运行、json 缺 profile。
- `AGENTS.md`：工作区规则 + 1.1 的规则节。
- `.gitignore`：忽略 `*.jks *.keystore *.p12 *.cer *.p7b *.pem key.properties`。

### 3.4 验收

- check.yml 全绿。
- 用户写入 secrets 后，sign-release 对至少一个仓库跑通 Android 和 OHOS 签名，并输出 verify 结果。
- secrets 写入之前：工作流语法检查通过，取包步骤用一个仓库实际跑通。

## 4. 汇报

完成后在自己的 pane 输出：结论、提交 SHA、run ID 和 job 结论。同时写进本仓库 Trellis 任务。

## 5. README 重写（用户 2026-12-02 追加）

范围：14 个仓库，每个仓库 3 份，共 42 份。仓库：next、core、cpp、dart、git、go、java、json、lua、note、python、rust、sql、web。

### 5.1 文件和语言

| 文件 | 语言 |
|---|---|
| `README.md` | 英文（默认） |
| `docs/README.zh-CN.md` | 简体中文 |
| `docs/README.zh-TW.md` | 繁体中文（台湾用语） |

- 三份的章节和事实完全相同。先写英文，再写简体，最后写繁体。
- 繁体不是逐字转码。用台湾用语，例如 程式、檔案、設定、軟體。
- 标题下一行放语言切换：
  - `README.md`：`English | [简体中文](docs/README.zh-CN.md) | [繁體中文](docs/README.zh-TW.md)`
  - `docs/README.zh-CN.md`：`[English](../README.md) | 简体中文 | [繁體中文](README.zh-TW.md)`
  - `docs/README.zh-TW.md`：`[English](../README.md) | [简体中文](README.zh-CN.md) | 繁體中文`
- `docs/` 下的文件引用图片和其他文件时，用 `../` 相对路径。
- 根目录的旧中文 README（`README.zh-TW.md`、`README.zh-Hant.md`、`README.zh-CN.md` 等）用 `git mv` 移进 `docs/`，再改写。
- 全仓库搜索旧路径（工作流、脚本、其他文档），改成新路径。

### 5.2 标题

- 标题用应用界面显示的名字。来源：OHOS `AppScope/app.json5` 的 label、Android `android:label`、应用的 `title`。三处不一致时用 OHOS label，并在 pane 里报告。
- core 的标题是 `QFLIStudio Core`。git 的标题是 `QFLIStudio Git`。
- 不用包名做标题，例如 `qfli_git`、`qfli_studio_core`。
- 三种语言用同一个标题。产品名不翻译。

### 5.3 章节

章节参照 Standard Readme（github.com/RichardLitt/standard-readme）和 GitHub 的 README 指南。读者读完要知道：它是什么，能做什么，在哪个平台用，怎么开始用。

应用仓库按这个顺序写：

1. 标题、语言切换、一句话简介。简介说明它是什么、给谁用。例：`QFLIDartWing is an offline Dart editor and course app for Android and HarmonyOS.`
2. 截图。仓库里已有截图才放，不新建图片。
3. Features（功能）：5 到 8 条。每条写用户能做什么，不写实现方式。
4. Platforms（支持平台）：平台列表。仓库有 release 时，加 GitHub Releases 链接。
5. Getting started（快速上手）：3 到 5 步，写用户在应用里的操作。
6. Privacy（隐私与权限）：一两句话，写联网情况和申请的权限。
7. Not supported（不支持）：最多 5 条，直接陈述，例如 `No breakpoint debugging.`。没有就省略本节。
8. Related projects（相关项目）：链接其他 QFLIStudio 应用和 QFLIStudio Core。
9. License（许可证）：许可证名称和 LICENSE 链接。第三方组件许可证写一句话加链接。
10. 最后一行：`Developer documentation: [docs/development.md](docs/development.md)`。中文版翻译这一行。

core 和 git 不是应用。第 3 节写它提供的能力。第 4 到 6 节改成两节："Used by"（哪些应用在用）和 "How to use"（一句话加一个依赖片段）。

### 5.4 README 里不写的内容

- 构建、测试、分析、lint 命令，例如 flutter、dart run、node、python、`.ps1` 脚本。
- CI、GitHub Actions、Trellis、spec、AGENTS.md、工作流文件路径。
- 验收和证据记录：主机验证、模拟器、真机、"证据边界"、门槛、审计包。
- 签名、密钥、profile、hap-sign-tool。
- 环境变量、报告路径、内部脚本路径、内部代号。
- 未发布的功能，包括"开发中"和"待集成"的内容。
- 内部版本号和 vendor 细节。许可证说明除外。
- 防御性句式：不代表、不等于、只证明、尚未、可能未包含。

把这些内容移到 `docs/development.md`。这份文档面向开发者，保留原语言，不用翻译。`.trellis/spec/` 里已有的内容只放链接，不重复。不要丢掉信息。

### 5.5 写法

- 先读 `E:\MyNewProjects\Skill\asd-ste100-skill-zh\SKILL.md` 和 `references/writing-rules.md`。
- 中文用该技能的"中文-顺"档，不用 Strict 档。执行结构规则：主动语态、不用分号连接动作、去虚动词、去套话和营销形容词、一段不超过 6 句。
- 不要把一句话拆成一串短句。相关事实合成一句通顺的话。说明句不超过 40 字。
  - 反例：`应用离线工作。 它不打开外部网页。 Android 主清单不申请联网权限。`
  - 正例：`应用完全离线运行，不申请联网权限。`
- 中文句号后不加空格。中文和英文、数字之间加一个空格。
- 英文按 ASD-STE100 写：主动语态，一般现在时，说明句不超过 25 个词，一个词只表示一个意思。
- 读者是第一次看到项目的普通用户。用日常说法，少用术语。必须用的术语第一次出现时用半句话解释。
- 每份 README 正文 40 到 100 行。
- 先读应用代码和现有文档，确认功能。只写 main 上已有的功能。

### 5.6 提交与校验

- 只改文档可以直接推 main。改了工作流（例如 lint 的文件路径）就走 PR，PR 上 CI 全绿后合入。
- 仓库有中文 lint 工作流时，让它检查 `docs/README.zh-CN.md` 和 `docs/README.zh-TW.md`，不再检查 `README.md`。lint 只在 GitHub Actions 跑。
- 每份文件单独提交：
  - `docs(readme): rewrite README for users`
  - `docs(readme): add Simplified Chinese README`
  - `docs(readme): add Traditional Chinese README`
  - `docs: move developer notes to docs/development.md`
- 在仓库 AGENTS.md 的"协作规则"节末尾追加一行：
  `- README 只写给用户：英文 README.md，简繁中文放 docs/。构建、测试、CI、签名和验收记录写进 docs/development.md。`
- 本节可以派给同工作区的 Pi。Pi 在 `E:\MyNewProjects\Temp\<仓库>-readme-<YYYYMMDD>` 建 worktree。主 agent 审核后合入 main，删除分支，再把 worktree 移到 `E:\MyNewProjects\Temp\ARecyclerBin\`。
- 不要打断进行中的工作。
- 汇报：3 份文档的路径、提交 SHA、main 上的 CI 结论。
