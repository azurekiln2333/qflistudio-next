# OHOS 侧能力协商合同研究（qfli-interop/1 增量）

任务：`.trellis/tasks/12-02-cross-app-toolchains/`。
范围：只读审计已有 Java 接收端、Studio 桥、core 协议。给 root 的 `design.md` 提供证据和建议。
写入范围：仅本文件。未跑 Git、构建、测试、分析、安装、下载，未派发子代理。

审计基线：canonical `E:/MyNewProjects/QFLIProjects/qflistudio-next` 当前 main，
core `E:/MyNewProjects/QFLIProjects/qflistudio-core`，
语言端样本 `E:/MyNewProjects/QFLIProjects/qflistudio-java`。
下文行号对该基线成立，root 落设计时按实际 worktree 复核。

## 1. 一句话结论

线协议字段一个都不用改。能力协商可以纯增量加一个可选字段。
但现有 OHOS 实现只支持 java 一项，且探测写死 `language='java'`、能力回传为空、取消只记不发。
所以"Android 与 OHOS 能力相同"这句话不能进合同。合同要写成"每个平台各声明真实能力集合"。

## 2. 现有出站参数与限制

请求参数（`core/lib/interop/interop_protocol.dart:329-347`）：

```text
protocol sessionId sessionToken language entry action stdin timeoutMs
callerBundle bridgeAction files filesDigest
```

`zipPath` 不进协议 map。它由 Dart 传输层单独塞进参数（`interop_transport.dart:217-222`）。

限制值（`interop_protocol.dart:76-105`）：

| 项 | 值 |
| --- | --- |
| 文件数 | 64 |
| 解码字节 | 256 KiB |
| 路径长度 | 240 |
| stdin | 4 KiB，无 NUL |
| timeoutMs | 1000–120000 |
| 事件文本（声明值） | 4 KiB |

这些数字在 ArkTS 侧各有一份字面量副本，不是共享常量：
`StudioInterop.ets:171-227` 与 `InteropReceiver.ets:39-49` 各写一遍。
改任何一个上限都要同时改三处。

动作枚举只有三个（`interop_protocol.dart:20-25`）：`compile`、`run`、`analyze`。
`analyze` 是握手动作，按约定不带 payload（`interop_protocol.dart:434-461`）。

## 3. 现有目录传输与回传

**去程**：单向 zip 加 file-URI 读授权。
`interop_zip.dart:26` 写 `<cache>/qfli_interop/out/<sessionId>.zip`。
`StudioInterop.ets:329-352` 组 Want：`action.system.qfli.interop.request`、
`uri`、`type: application/zip`、`FLAG_AUTH_READ_URI_PERMISSION`。
接收端 `InteropReceiver.ets:239-268` 把 zip 复制进自己的 cache 再解压，并重新校验路径、文件数、字节数。

**没有回程目录**。产物只以字符串名数组出现（`interop_protocol.dart:559`、`:640-643`）。
非法名字被静默丢弃。合同里写"产物"只能指"接收端会话目录里的文件名"，不能指交付文件字节。

**回传**：每个事件一次 `startAbility(InteropBridgeAbility)`（`InteropReceiver.ets:377-400`）。
事件字段 `protocol sessionId sessionToken seq event text exitCode? artifacts? code?`。
`seq` 从 1 起严格递增，终态只发一次，`done` 必带 exitCode，`error` 必带合法 code（`interop_protocol.dart:641-652`）。

**前台只发一帧**。第一次回传把前台交回 Studio，之后 `startAbility` 被拒 13313。
所以 Java 接收端把全部输出聚合成一个终帧（`InteropReceiver.ets:451`，`const seq = 1`）。
真实的 `accepted`/`stdout`/`stderr`/`progress` 流只有 background 通道有，而它目前只有 Java 且需 API 20。

**文本上限不一致**：接收端 `MAX_EVENT_TEXT = 64 * 1024`（`InteropReceiver.ets:49`），
Dart 侧 `maxEventTextBytes = 4 * 1024`（`interop_protocol.dart:87`）。
Dart 目前不读这个常量（全仓只有声明），所以没有真实截断。但合同不能写到 4 KiB 又让 Java 发 64 KiB。

## 4. 现有取消与探测

**取消只能声明，不能证实**。
Dart 只发 `{sessionId}`（`interop_transport.dart:289-292`）。
ArkTS 收到后只 `cancelledSessions.add(sessionId)`（`StudioInterop.ets:261`）。
全文件没有任何一处读取这个集合（grep 命中只有 `:65` 声明、`:261` 写入、`:267` 删除）。
接收端 `parseRequest` 没有 cancel 动作，`waitForProcess` 只在超时时 `cancelJava(pid)`（`InteropReceiver.ets:421`）。
Dart 侧 cancel 直接 `finish(130)`（`interop_runner.dart:246-253`），不等回执。
前台 runner 也没有总 deadline 计时器，`timeoutMs` 只靠接收端自觉执行。

**探测是空壳**。
`probeByStart` 用 `action:'analyze'` 判断能否 start（`StudioInterop.ets:442-490`），
但参数里 `language` 写死 `'java'`（`:446`），
应答里 `languages` 永远是空数组（`:430`）。
Studio 一次只 start 一个 `InteropAbility`（`:42`），没有按语言分派。

**目标表只有 3 项**：`java / cpp(c,cpp) / python`（`interop_targets.dart:71`）。
源码扩展名表也只认 `java / c / cpp / python`（`interop_payload.dart:151-155`）。
`interopLabel` 只覆盖这三项（`interop_runner.dart:384-398`）。

**10 个语言仓库都没有接收端**。逐个核对 `ohos/entry/src/main/ets/interop/InteropReceiver.ets` 与
`InteropAbility.ets` 与 `module.json5` 的 `InteropAbility` 条目：只有 java 命中。
bundleName 抽查 10 个仓库的 `ohos/AppScope/app.json5`，与 product-rollout 2.4 表一致。

## 5. 平台能力差异（不改写、不美化）

| 仓库 | Android 真实能力 | OHOS 真实能力 | 证据状态 |
| --- | --- | --- | --- |
| java | compile + run | compile + run | 已实现，见本文件 |
| cpp | compile + run | 待各仓声明 | 有 `ohos/entry/src/main/cpp`，能力未经真机验证 |
| dart | compile + run | 仅 run | 用户 2026-12-02 补充；无接收端 |
| go | compile + run | 待声明 | 无接收端 |
| rust | analyze + 源码运行（Miri） | 待声明，不含 rustc/cargo 原生编译 | 用户补充；无接收端 |
| python | JNI 方式，无 CLI | 无 Want 接收端 | 用户补充；两端都无 CLI 路线 |
| lua | run | 待声明 | 有 `cpp` 目录，能力未验证 |
| sql | 执行查询 | 待声明 | 有 `cpp` 目录，能力未验证 |
| json | 校验 + 格式化 | 待声明 | 无接收端 |
| web | 仅 html/css/js 预览 | 仅预览，需要 Dart WebDevServer 桥 | 用户补充；无接收端 |
| note | 按仓库现有能力 | 待声明 | 无接收端 |

结论：`compile` 在 OHOS 上不是通用能力。`rust` 的 analyze 与 Miri 源码运行不是 `compile`。
`python` 在两端都没有 CLI 路线。`web` 的预览需要本地服务器，不是编译器。
合同必须允许"某平台没有某动作"，并允许"同名动作语义不同"，但不能让同名动作假装相同。

## 6. 建议的最小增量

### 6.1 增加一个可选能力文档，不改既有字段

字段名交给 `design.md` 定，下文用 `capabilities` 占位。形状建议：

```json
[
  {"action": "compile", "extensions": [".java"], "toolchain": "jdk"},
  {"action": "run", "extensions": [".java"]},
  {"action": "analyze", "extensions": [".java"]}
]
```

规则：

- 出站用 JSON 字符串。沿用 `files` 的既有惯例（一个字符串，便于校验与摘要）。
- 字段可选。缺省等于"未知"，客户端按现有三动作处理，不退化为报错。
- 旧接收端收到未知键时忽略。`parseRequest` 只读已知键（`InteropReceiver.ets:135-210`），天然兼容。
- 能力文档不参与安全判定。接收端仍按自己的集合校验 `action`，客户端只用它做 UI 与路由选择。
- 能力文档不能放宽路径语法、文件数、字节数、stdin、timeout。

### 6.2 动作语义分层，不新增枚举值

`compile / run / analyze` 保持字面不变，它们是既有线上契约。
平台差异用能力文档表达，例如 `{"action":"run","mode":"source"}` 表示 Rust 的 Miri 源码运行。
不要新增 `miri`、`cargo`、`preview` 这类动作值。加值会破坏旧解码器，
`InteropEvent.fromLaunchParameters` 与 `InteropRequest.fromLaunchParameters` 都是严格枚举匹配
（`interop_protocol.dart:360-368`、`:641-652`）。

能力集合要以三元组建模：`(bundleName, platform, capability-set)`。
`InteropTarget` 现有字段只有 `language / bundleName / abilityName / productName / languages`
（`interop_targets.dart:14-32`）。建议增加 `platform` 与 `capabilities`，
不要继续用 `languages` 集合硬塞平台差异。

### 6.3 探测回填真实能力，键名不变

现有断言依赖 `installed / available / languages / protocol` 四个键
（`core/test/interop_arkts_contract_test.dart` 的 "the bridge answers installed and available separately" 用例）。
所以只改实现，不改键：

1. `language` 从通道参数读，不写死 `'java'`（改 `StudioInterop.ets:446`）。
2. `ALLOWED_RECEIVERS` 补齐到 11 项（`StudioInterop.ets:52-56`），与 core `InteropTargets.all` 同源。
3. `languages` 从空数组改成真实能力数组（`:430`）。

回传通道二选一，建议 A：

- **A（推荐）**：能力文档只在 ArkTS 侧缓存，按 `bundleName + versionName` 作键。
  Dart 侧零改动。缺点是 Flutter UI 看不到细粒度能力，只能看到"某语言可用/不可用"。
- **B**：给 `InteropEvent` 加可选字段 `capabilities`，让 Dart 拿到完整文档。
  改动面更大：core 解码、runner、UI 三处都要动。

如果近期只有"能不能跑"这个判断，选 A。

### 6.4 取消只做诚实降级

前台路线不改语义：

- 客户端 `cancel` 仍是请求。退出码 130。不宣称进程树已清理。
- 要么补上 `cancelledSessions` 的读取点，要么在合同里明确"仅记录、不投递"。
  现在代码与文档不一致，必须选一个。
- 真正的进程终止只在 background 通道成立（Java、API 20）。本任务不要把前台路线写成已确认取消。

### 6.5 回传顺序纪律复用一份实现

`seq` 从 1 递增、终态唯一、终帧不得越过在途输出，这三条在 11 个语言应用各写一遍必然漂移。
现状是 Java 一个仓库一份 `InteropReceiver.ets`。
建议把接收端骨架放 core 的共享资源，各语言只提供"能力声明 + 执行函数"。
这与 prd 第 2 节"共享接收端放在 core"一致，但要注意 core 目前是纯 Dart 包，
没有 ArkTS 侧共享目录（`core/` 顶层只有 `android / assets / lib / scripts / test / tool / vendor`）。
落地方式要么新建 core 的 ArkTS 资源目录，要么在 next 里放模板再由各仓同步。这一点需要 root 定。

## 7. 兼容路径

| 组合 | 行为 |
| --- | --- |
| 新客户端 + 旧接收端 | 请求不带能力字段。接收端忽略未知键。按现状三动作执行。 |
| 新客户端 + 新接收端 | 能力文档参与 UI 与路由。动作仍由接收端二次校验。 |
| 旧客户端 + 新接收端 | 请求无能力字段。接收端按缺省语义执行，不拒绝。 |
| 探测失败 | 维持三态 `installed / missing / unknown`（`interop_transport.dart:20-60`），不要压成布尔。 |

不允许的行为：

- 不允许"能力缺失就静默换成在线终端"。
- 不允许"接收端说支持 compile，客户端就跳过本地校验"。
- 不允许为对齐 PRD 一句"两端相同"，在没有工具链的平台上声明 compile。

## 8. 冻结前需要 root 决定的六件事

1. 能力文档字段名，以及它是只走探测应答，还是同时进请求参数。
2. 事件文本上限取 4 KiB 还是 64 KiB（`interop_protocol.dart:87` 对 `InteropReceiver.ets:49`）。
3. 是否给 Dart 前台 runner 补总 deadline（现在没有计时器）。
4. `cancelledSessions` 是接线还是删除（`StudioInterop.ets:65/261/267`）。
5. ArkTS 共享接收端放 core 还是放 next 模板。
6. `InteropTarget` 增字段的迁移顺序：core 先发还是 next 先发。

## 9. 证据边界

- 未在真机运行任何接收端。13313 前台限制来自 Java 接收端的注释与既有设备证据，本轮未复验。
- 未构建、未测试、未分析。CI 结论由 root 在 GitHub Actions 取得。
- 10 个语言仓库的"真实能力"一列，除 Java 外均为待声明状态。
  其中 dart/rust/python/web 的四条差异来自用户 2026-12-02 的口头补充，尚未写进各仓文档。
- bundleName 抽查来自各仓 `ohos/AppScope/app.json5`，与 product-rollout 2.4 表一致。
