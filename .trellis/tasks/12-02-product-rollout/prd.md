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
