# Next UI copy audit — PRD 1.3

Date: December 2, 2026. Worker: Pi1. Status: source audit delivered to root.

## Conclusion

- One App-owned native diagnostic contains a confirmed PRD 1.3 wording issue: the OHOS sibling-app probe says it cannot confirm the target instead of reporting the failed probe and its platform code.
- Twelve Core-owned copy groups below affect Next's shared UI or user-facing diagnostics. The first eight cover cache scope, saved examples, refresh, account phone display, storage, Agent initialization, session-list loading and model-list loading.
- Three tool-result groups use defensive wording around real technical boundaries. Rewrite the wording while retaining signature-validation, certificate-validation and local-table scope facts.
- Additional source matches are classified separately as delivery uncertainty, unused resources or product-gated code. They are not counted as observed Next UI defects.
- Tutorial technical facts and existing accurate coverage/status copy stay intact. App-owned l10n resources contain no matching coverage disclaimer in the inspected native resource files.

This assignment writes this report only. App/Core source, the earlier frozen workflow, task metadata and other workers' documentation remain unchanged. Root owns implementation, commits, PRs and hosted validation.

## Authority and inspected source

Read before the audit:

- `C:/Users/lichengyu/.codex/AGENTS.md` and `E:/MyNewProjects/QFLIProjects/AGENTS.md`.
- The documentation worktree's `AGENTS.md`, `.trellis/workflow.md`, `.trellis/spec/guides/index.md` and `.trellis/spec/frontend/index.md`.
- This task's `task.json`, `prd.md`, `design.md` and `implement.md`, plus parent `12-02-product-rollout/prd.md` section 1.3.
- Canonical App/Core `AGENTS.md`, Core frontend spec index, and App frontend cache/interop contracts. Older spec examples allowing local validation are superseded by the current cloud-only policy.

Source roots and ref metadata read directly from files, without Git commands:

| Alias | Canonical source root | `.git/HEAD` | `.git/refs/heads/main` |
| --- | --- | --- | --- |
| App | `E:/MyNewProjects/QFLIProjects/qflistudio-next` | `ref: refs/heads/main` | `acd233d91ccd0238a31875f78cf0733b54c39278` |
| Core | `E:/MyNewProjects/QFLIProjects/qflistudio-core` | `ref: refs/heads/main` | `b3e5c3f35d985647e281d65bc3474e9ea4e084f7` |

Paths below are relative to the indicated source root. These SHAs identify the local main refs at inspection; root must bind any implementation to its reviewed integrated source revision. The evidence below records the actual canonical files read.

Read/search scope: App `lib`, OHOS entry sources and base/en_US/zh_CN resources, AppScope strings, Android native sources/XML, iOS/macOS native text, Core `lib` UI/localization/diagnostic sources, and selected tutorial facts. Searches included PRD terms and adjacent speculative/temporary-status phrasing. Comments were separated from rendered strings. Shared localization is implemented in Dart, not App `.arb` files: Core `lib/app.dart:216-218` registers `StudioLocalizations`, whose supported locales are zh-CN, zh-TW and en (`lib/i18n/studio_localizations.dart:10-14`).

## App-owned finding

### A1 — OHOS sibling-app probe failure

**Owner: Next/App owner.**

- Location: App `ohos/entry/src/main/ets/interop/StudioInterop.ets:469-485`.
- Current: `无法确认 ${bundleName}（${failure.code}）`.
- Trigger: `context.startAbility(want)` throws a platform error other than the two explicit missing-app codes. `bundleName` and `BusinessError.code` are already present. The diagnostic is forwarded in the probe response at `:421-428`.
- Direct replacement: CN `探测 ${bundleName} 失败（错误码 ${failure.code}）` / TW `探測 ${bundleName} 失敗（錯誤碼 ${failure.code}）` / EN `Probe failed for ${bundleName} (error ${failure.code}).` The current ArkTS diagnostic has only a Chinese literal; do not invent existing English/TW resource keys.
- Preserve the separate missing-app branch at `:472-476`. A probe error does not establish installation, permission denial, an obsolete app, or successful startup.
- Integration note for root: the same branch returns `installed: true, available: false` at `:483-484`, while Core maps `available == false` to `InteropProbe.missing` (`lib/interop/interop_transport.dart:169-174`). Copy replacement must not be presented as a repair of that separate state-model behavior. Route a state-contract change to the App and Core interop owners if needed.

`跨应用通道尚未就绪` at `StudioInterop.ets:465,538` and `界面尚未就绪` at App `lib/main.dart:154` describe actual null-context/channel state. They are not speculative coverage disclaimers. The former can use `跨应用通道未初始化` if the owner standardizes terms, without changing channel behavior.

## Core-owned findings affecting Next

All entries in this section are **Core owner** changes. Next should consume the resulting reviewed Core revision; it should not shadow shared strings in App.

### C1 — Last-complete cache, not an unqualified freshness disclaimer

- Copy: Core `lib/i18n/studio_localizations.dart:194-198` (`cacheSnapshotHint`). CN `显示上次完整缓存，不代表云端最新状态`; TW `顯示上次完整快取，不代表雲端最新狀態`; EN `Last complete cache, not a guarantee of current remote contents`.
- UI: `lib/widgets/project_card.dart:491-555`, especially tooltip use at `:523`.
- Existing fields: `CloudCacheStatus.phase`, `fileCount`, `bytes`, `cachedAt`, `completedFiles`, `totalFiles`, `downloadedBytes`, `error` (`lib/models/cloud_project.dart:96-116`). The card already formats count, bytes and local cache time at `project_card.dart:506-518`.
- Smallest replacement when a complete snapshot exists: CN `显示上次完整缓存` / TW `顯示上次完整快取` / EN `Showing the last complete cache.` Keep the existing time/count/bytes details next to it.
- Field-backed richer option: CN `缓存快照：{time}，{count} 个文件` / TW `快取快照：{time}，{count} 個檔案` / EN `Cached snapshot: {time}, {count} files.` Bind `{time}` to `cachedAt`, not the current clock.
- Branch requirement: the tooltip is currently built for every phase. Gate the complete-snapshot sentence on `cachedAt != null`; otherwise use the existing not-cached/caching/failed status. Progress uses `completedFiles/totalFiles`, while completed-snapshot count uses `fileCount`. A missing time is not a zero-file completed snapshot.

### C2 — Saved examples read failure

- Copy: `lib/i18n/studio_localizations.dart:399,522,645-646` (`savedExamplesUnavailable`). CN `已保存的示例暂时无法读取，正在显示内置示例。`; TW `已儲存的範例暫時無法讀取，正在顯示內建範例。`; EN `Saved examples are unavailable. Showing bundled examples.`
- UI/trigger: `lib/pages/local_content_pages.dart:198-205,446-458,864-924`. `savedUnavailable` is set when `store.load(defaults: bundled)` throws `FileSystemException`.
- Existing fields: `_ExampleCatalog.savedUnavailable`, `items`, `bundled`, `store.items`. Safe replacement: CN `已保存的示例读取失败。显示已载入的示例。` / TW `已儲存的範例讀取失敗。顯示已載入的範例。` / EN `Saved examples could not be loaded. Showing loaded examples.`
- Do not strengthen the scope to “bundled examples only”: `ExampleCodeStore.items` merges defaults and custom records (`lib/services/example_code_store.dart:32-39`); defaults are seeded before I/O (`:47-50`), and custom records are applied before migration persistence (`:82-84`). The catch alone does not prove every visible item is bundled. The current static getter receives no count.

### C3 — Project-list refresh failure

- Copy: `lib/i18n/studio_localizations.dart:468,591,724` (`refreshProjectsFailed`). CN `暂时无法刷新项目列表，请重试`; TW `暫時無法更新專案清單，請重試`; EN `Unable to refresh projects. Please try again.`
- UI/trigger: `lib/pages/home_page.dart:1455-1478`. The catch selects this string for non-`ApiException` failures; API failures already display `cloudRefreshFailed(error.message)`.
- Direct replacement: CN `项目列表刷新失败，请重试` / TW `專案清單更新失敗，請重試` / EN `Project refresh failed. Try again.`
- Available fact is the failed refresh operation. No refresh timestamp or complete cloud-project total is supplied to this getter. Do not claim “up to date”, “all projects loaded” or “network failure” from this catch.

### C4 — Huawei account phone label

- Copy/UI: `lib/pages/auth/login_page.dart:280-286`: `设备展示号码（仅供参考）`.
- Data: `_anonymousPhone`, `_loadingPhone`, `_phoneError` at `:47-50`; channel load at `:61-85`; masking at `:89-101`; displayed value/fallback at `:257`.
- Native source is `quickLoginAnonymousPhone`, not a typed user entry: App `ohos/entry/src/main/ets/entryability/EntryAbility.ets:365-385`.
- Direct label: CN `华为账号手机号` / TW `華為帳號手機號碼` / EN `Huawei account phone number`. Preserve the existing masked-value display, missing-number text and explicit load error.
- `_maskPhone` can return a status sentence instead of digits. The label must not claim a verified local SIM, successful account binding, or full-number disclosure. This page currently hard-codes Chinese; the owner must add the EN/TW counterparts through the shared localization mechanism.

### C5 — Backup directory path resolution

- Copy/UI: `lib/pages/settings_page.dart:437-447`: `暂时无法读取目录` when the future is done without data.
- Data: `_backupDirectory` at `:50` calls `_backupPath()` at `:830-832`; that returns a joined path when `AppPaths.storageDirectory()` supplies a base, otherwise null. Storage candidates are resolved at `lib/services/app_paths.dart:70-106`.
- Direct replacement: CN `未取得备份目录路径` / TW `未取得備份目錄路徑` / EN `Backup directory path unavailable.` Keep `正在读取…` for the pending branch and the actual path for success.
- The data establishes no resolved path, not a deleted backup directory, missing backups, or a temporary filesystem failure. Do not substitute those claims. EN/TW keys do not currently exist for this hard-coded label.

### C6 — Agent runtime initialization error

- Copy/UI: `lib/editor/agent/agent_dock.dart:295-315`: `Agent 暂时不可用，请检查网络后重试。`.
- Actual branch: `runtime == null && error != null`. Fields include the initialization `error` and optional `onRetry` (`:250-273`). There is no network-failure classification in this widget.
- Direct replacement: CN `Agent 加载失败` / TW `Agent 載入失敗` / EN `Agent loading failed.` Preserve the existing retry button when `onRetry != null`.
- Keep diagnosis separate from the short label. A general runtime initialization failure does not establish a network fault. Do not expose an arbitrary error object's contents in the new title.

### C7 — External host session-list loading

- Copy/UI: `lib/harness/ui/hub_session_list.dart:378,410-418`: `会话列表暂时取不到，稍后刷新。`.
- Data: `hub.sessionErrorOf(host.id)`, `host.id`, `host.label`, and `hub.groupsOf(host.id)` are already available (`:368-378`).
- Direct replacement: CN `会话列表读取失败，请刷新` / TW `工作階段清單讀取失敗，請重新整理` / EN `Session list loading failed. Refresh the list.`
- Adjacent unsupported state at `:444-447` currently says `这台电脑暂不可用，检查是否已安装对应程序。`. Use CN `当前主机的会话管理不可用` / TW `目前主機的工作階段管理無法使用` / EN `Session management is unavailable for this host.` `stateOf()` also defaults to `HarnessHostState.unsupported` when no state is recorded (`lib/harness/hub/harness_hub.dart:364-365`), so this branch does not establish an uninstalled provider or permanent lack of support.
- No last-success time is present in this view. Group lengths describe displayed sessions, not every session on disk or on the paired computer.

### C8 — Model-list loading is separate from selected model

- Copy: `lib/chat/composer_card.dart:716-720`, `lib/shell/workbench_agent_pane.dart:246,254`. Current strings say the list is loading/unavailable and the default model is being used temporarily.
- Existing fields: `modelsLoading`, `modelsError`, `models`, and `ComposerState.modelId` (`composer_card.dart:48-58,663-671` and `lib/chat/composer_state.dart:72-79`). Sending passes `composer.modelId` at `workbench_agent_pane.dart:481`.
- Direct list states: CN `模型列表加载中` / `模型列表为空` / `模型列表读取失败，请重试`; TW `模型清單載入中` / `模型清單為空` / `模型清單讀取失敗，請重試`; EN `Loading models.` / `The model list is empty.` / `Model list loading failed. Try again.`
- If displaying selection, use CN `当前模型：{modelId}` / TW `目前模型：{modelId}` / EN `Current model: {modelId}` when `modelId != null`. When null, the existing state contract defines the settings default, so CN `使用设置中的默认模型` / TW `使用設定中的預設模型` / EN `Using the model from settings.` is supported.
- An empty fetched list does not itself replace a persisted non-null model ID. Do not infer or implement a model switch as a copy change. Apply the same wording to both the producer `_modelsError` and composer fallback branches.

### C9 — Missing session/agent causes are speculative

- Locations: `lib/harness/herdr/herdr_cli.dart:533-537`; `lib/harness/herdr/herdr_host.dart:213-220`; `lib/harness/remote/remote_harness_host.dart:287-291,314-317`; `lib/remote_control/pages/session_screen.dart:875-895`.
- Current variants: `找不到该 agent，可能已退出或改名（${error.message}）`; `找不到该 Herdr 面板，可能已关闭。`; `找不到该会话，可能已在电脑上关闭`; `可能已被结束，或者 agent 重启过。可以从历史会话里继续。`.
- Fields establish a not-found envelope or an absent exact session/pane after lookup. `_GoneNotice` is selected by `_v.gone` at `session_screen.dart:453-454`; `markGone()` only sets that flag (`lib/remote_control/state/session_view.dart:125-127`). No field identifies “renamed”, “closed” or “agent restarted” as the cause.
- Direct replacements by noun: CN `未找到该 Agent，请刷新列表` / `未找到该 Herdr 面板，请刷新列表` / `当前电脑的会话列表中没有此会话`.
- TW `找不到此 Agent，請重新整理清單` / `找不到此 Herdr 面板，請重新整理清單` / `目前電腦的工作階段清單沒有此工作階段`.
- EN `Agent not found. Refresh the list.` / `Herdr pane not found. Refresh the list.` / `This session is absent from the current computer's session list.` Preserve server error details where they already exist. Do not promise history-resume support without the corresponding session capability.

### C10 — System-shell startup failure

- Location: `lib/terminal/shell/local_shell_io.dart:270-275`.
- Current follow-up: `该平台可能不允许应用执行系统命令，可以改用「沙盒终端」。`.
- Observed data: a caught `ProcessException`, the attempted `$shell`, and `error.message`. The preceding line already displays the exact startup failure.
- Direct follow-up: CN `可改用「沙盒终端」。` / TW `可改用「沙盒終端機」。` / EN `Use the sandbox terminal instead.` Keep the exact executable/start-error line. Do not replace it with an unproven platform-permission diagnosis.

### C11 — Connection diagnostic advice

- Location: `lib/vibe_coding/vibe_agent_facade.dart:617-619`.
- Current: `连不上服务器的端口，可能被网络拦截，换一个网络试试`.
- Existing fields: `AgentErrorPhase.connect`, `host`, `method`, `path`, `osMessage`, `elapsedMs` and optional `requestId`, composed by `_errorDetail()` at `:536-583`.
- Direct replacement: CN `TCP 连接失败，请检查服务器地址、端口和网络` / TW `TCP 連線失敗，請檢查伺服器位址、連接埠和網路` / EN `TCP connection failed. Check the server address, port and network.`
- Preserve the measured failure stage and existing safe details. A connect-phase error does not establish interception or a model rate limit. Keep the separate certificate-expiry/not-yet-valid branch, which is selected from actual system messages.

### C12 — GitHub server-error status

- Location: `lib/github/github_api.dart:320-326`.
- Current for `status >= 500`: `GitHub 服务暂时不可用，请稍后重试。`.
- Existing field: actual HTTP `status` supplied to `_statusException(int status)`.
- Direct replacement: CN `GitHub 返回服务器错误（HTTP {status}），请重试` / TW `GitHub 回傳伺服器錯誤（HTTP {status}），請重試` / EN `GitHub returned HTTP {status}. Try again.`
- This states the response received, rather than predicting how long the service outage lasts. Preserve the separate 401/403/404/429 mappings.

## Tool results: rewrite rhetoric, preserve technical boundaries

These are **Core owner** entries. All three are currently Chinese literals rather than localized result summaries. EN/TW below are proposed equivalents, not existing keys.

### T1 — JWT decoding

- `lib/tools/ported/netrix_registry.dart:1091-1103`: `仅解码，不代表签名有效。` when `result.hasSignature` is true. Next exposes this tool through `lib/tools/ported/batch1.dart:17-27`.
- `decodeJwt` returns parsed `header`, `payload`, and `hasSignature`; the flag is only `parts[2].isNotEmpty` (`lib/tools/ported/services/text_service.dart:82-115`). It performs no signature verification.
- Replacement: CN `已解码 Header 和 Payload。签名未校验。` / TW `已解碼 Header 和 Payload。簽章未驗證。` / EN `Header and payload decoded. Signature not verified.`
- Keep the no-signature-segment branch. Do not display “signature valid” from a nonempty signature field.

### T2 — TLS certificate inspection

- `lib/tools/ported/netrix_registry.dart:1240-1254` and duplicate `lib/tools/netrix/batch2/batch2_network_tools.dart:526-539`: `此工具为读取证书而接受无效证书，不代表证书可信。`.
- The network layer sets `onBadCertificate: (_) => true` (`lib/tools/ported/services/network_service.dart:498-519`). `TlsInfo` exposes host, port, subject, issuer, validity dates and DER size, with no trusted/untrusted result field.
- Replacement: CN `证书读取模式：接受校验失败的证书。` / TW `憑證讀取模式：接受驗證失敗的憑證。` / EN `Inspection mode accepts certificates that fail validation.` Keep the returned certificate fields.
- This is an actual inspection behavior and must remain visible. Validity dates alone do not establish chain trust. Do not remove the boundary as “defensive copy”.

### T3 — Local port reference

- `lib/tools/ported/netrix_registry.dart:1275-1285`: `常见服务参考，不代表目标实际运行该服务。`.
- Data: integer `port` and nullable `service = _commonPorts[port]`. There is no target-host input or network probe in this function. Next exposes the tool through `lib/tools/ported/batch3.dart:15-46`.
- Replacement for a match: CN `本地端口表：{port} → {service}` / TW `本機連接埠表：{port} → {service}` / EN `Local port table: {port} → {service}`.
- Keep `本地参考表没有收录此端口` for the null result. Do not relabel a table lookup as an observed running service.

## Matches excluded from the active Next defect count

| Item | Evidence | Decision and field-supported alternative |
| --- | --- | --- |
| Herdr status hint | `lib/remote_control/widgets/herdr_status.dart:24-35`: `Herdr 无法确认该 agent 的状态，不代表已完成`. Repository search found the function definition only. | **Core owner, inactive helper.** Current chips use `herdrStatusLabel`, which already returns `未知`. If this hint is retained/reused, CN `Agent 状态：未知` / TW `Agent 狀態：未知` / EN `Agent status: unknown.` is supported by the enum. The parser also maps unrecognized wire values to `unknown` (`lib/remote_control/models/herdr.dart:19-23`), so do not claim the server omitted the field. |
| Netrix local-address localization | `lib/tools/ported/netrix_localizations.dart:113,249,356,456,556,656`: `暂时无法读取本机地址` / `暫時無法讀取本機位址` / `Unable to read local addresses`. | **Core owner, unused resource.** Search found the getter/catalog entries only. The active registry path calls `localInterfaces()` and throws `ToolException('error_local_interfaces')` (`services/network_service.dart:530-545`). Optional resource replacement: CN `本机地址读取失败` / TW `本機位址讀取失敗` / EN `Local address lookup failed.` Preserve ja/ko entries when touching the shared catalog. |
| Local analysis exception | `lib/editor/editor_analysis_controller.dart:235-240`: `本地检查暂时不可用：$error`. | **Core owner, product-gated.** Next's profile supplies no `codeAnalyzer` (`App lib/main.dart:33-78`), and `lib/editor/editor_problems_bar.dart:27-31` hides the bar for this product with no analyzer. A future Core change can use `本地检查失败：{error}` / `本機檢查失敗：{error}` / `Local analysis failed: {error}` while preserving timeout, unavailable and bounded-snapshot states. |
| Disconnected Herdr input | `lib/remote_control/widgets/herdr_terminal.dart:563-573`; `lib/harness/herdr/herdr_cli.dart:557-568`. | **Core owner, preserve delivery uncertainty.** The widget knows `controller.isOnline`, queued writes dropped by `_input.clear()`, and `_input.sending`; it has no delivery receipt for an in-flight write. A truthful direct version is `电脑连接已断开。待发送输入已清除。发送结果未知，输入不会自动重发。` / `電腦連線已中斷。待傳送輸入已清除。傳送結果未知，輸入不會自動重送。` / `Computer disconnected. Queued input cleared. In-flight delivery is unknown; input is not resent.` Do not turn this into “input was not delivered” or auto-resend. `clear()` counts queued writes, not characters (`herdr_terminal.dart:102-109,145-160`). |
| Stalled prompt delivery | `lib/harness/herdr/herdr_cli.dart:551-556`: `提示已发送但未观察到 agent 开始工作...不要重复发送` selected by `agent_prompt_stalled`. | **Core owner, factual protocol status.** Keep the distinction between submitted input and observed agent activity. It prevents duplicate tasks and is not a completeness disclaimer. |
| Backup private-root checks | `lib/services/app_private_roots.dart:29-38`; `lib/services/app_backup_service.dart:304-306,619-623`. | **Core owner, safety precondition.** These reject unrecognized private roots or an interrupted restore whose roots cannot be resolved. They are not statistics disclaimers. Preserve the refusal and recovery state; a wording-only pass must not claim directory absence or continue an unsafe restore. |
| Explicit limited background language | App `ohos/entry/src/main/ets/interop/StudioBackgroundInterop.ets:420-424`: `后台运行暂时只支持 Java`. | **App owner, technical capability.** The Java-only condition is real. Optional direct wording is `后台运行支持 Java` / `背景執行支援 Java` / `Background execution supports Java.` Retain the language/platform gate. |

## Accurate wording and technical facts to retain

- `githubRepositoryScope` already states credential-granted repository scope and pagination (`Core lib/i18n/studio_localizations.dart:87-91`). Keep it.
- `agentsRefreshFailed` already reports the failed refresh and previous displayed list (`Core lib/i18n/studio_localizations.dart:215-219`; consumers `lib/harness/ui/home_agents_tab.dart:398,516`). Keep it.
- The context indicator distinguishes `estimatedInputTokens`, `lastReportedInputTokens` and `historyLoaded`. It says `分项按已装载内容估算，不含输入草稿和未读取附件。` (`Core lib/chat/agent_context_indicator.dart:163-170,267-319`; model `lib/vibe_coding/agent_context_usage.dart:16-41`). This is explicit scope, not hypothetical omission. Keep the estimate marker and provider-reported distinction.
- Local statistics already label estimated added/removed lines and on-device storage (`Core lib/pages/local_stats_audit_pages.dart:156-157,237`). Do not replace them with exact billed-token counts or an invented collection-start date.
- Deletion, cache-clearing and share-handoff text carries real operation boundaries (`Core lib/i18n/studio_localizations.dart:114-118,146-160,173-177`). Preserve permanent-deletion and unsent-edit guards; do not call OS share handoff confirmed receiver delivery.
- Git/SQL/HTTP truncation indicators are selected from actual truncation flags (`Core lib/pages/git/git_dialogs.dart:349-352`; `lib/services/cloud_sql.dart:57`; `lib/tools/ported/netrix_registry.dart:997-998`). Keep the bounded-output fact rather than hiding it.
- Course facts stay outside the replacement sweep. Examples: `unordered_map 遍历顺序不确定，不要依赖它。` (`Core assets/content/tutorials.json:7819`); Go map ordering discussion (`:33357,33925`); `sort.Slice 不保证稳定` (`:33831`); `HashMap 不保证遍历顺序，要稳定顺序用 TreeMap 或先排序。` (`:73412`). These describe language behavior, not application-data completeness.
- Next loads its composed course assets through `StudioContentRepository` (`App lib/content/studio_content_repository.dart:8-26,56-64`). Its minified `assets/content/tutorials.json:1` contains course prose; keyword matches there are not blanket UI-copy edits. Preserve lesson IDs, examples, outputs, exercises and source/license metadata.
- Source comments such as `Core lib/splash_screen.dart:73` mentioning partial recovery data are implementation reasoning, not rendered copy.

## Handoff to root

1. Assign A1 to the App owner and C1-C12/T1-T3 to the Core owner. Coordinate the separate interop state-contract issue rather than hiding it behind a copy change.
2. For existing shared localization keys, update CN, TW and EN together. For hard-coded strings, introduce translated equivalents in the existing shared mechanism; do not fabricate pre-existing resource keys.
3. Keep replacements within fields available at the listed call sites. Time comes from `cachedAt`, selection comes from `modelId`, probe failure comes from its platform code, and queued/in-flight input remain distinct.
4. Root binds the resulting changes to exact App/Core revisions and runs the required PR checks on GitHub-hosted runners. This report contains no implementation or validation result.

Audit execution: source reads, file metadata reads and text searches only. No local build, test, analyzer, lint, formatter, product execution, dependency installation, Git command, cloud dispatch or artifact download was run. Only `research/ui-copy-audit.md` was written for this assignment. The earlier workflow remains frozen.
