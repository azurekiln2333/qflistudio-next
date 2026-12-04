# 实施计划：跨应用工具链联动

状态：修订 4。`design.md` 定义契约语义。本文件只写执行顺序、文件边界、验收与回滚。
写入者：Pi6 w6D:p6。独占写本文件与 `research/capability-matrix.md`。
`design.md` 由设计位维护。root 独占 Git、PR、冻结通知、提交与 CI 调度。
本轮未跑 Git、构建、测试、分析、安装、下载，未派发子代理。

## 0. 硬约束

1. 只声明真实能力。事实底稿是 `research/capability-matrix.md` 第 1–2 节。`unknown` 与 `absent` 都不进支持集合。
2. 不留隐式 fallback。缺包、缺驱动、签名不符、协议不符都返回具体诊断。不换在线终端，不伪造成功，不按语言名推断动作。
3. 不虚构 API 与 SHA。Core 提交 SHA、Dart 符号名、驱动参数形状由各 owner 在 PR 全绿后写进自己的 receipt。本文件不写占位符，也不预先承诺形状。
4. 字段名只有一份来源。`schema`、`protocol`、`revision`、`language`、`languages`、`platforms{android,ohos}` 与 profile 子键以 `design.md` 第 3 节为准。本文件不改名、不加字段。
5. 单写者。root 写冻结记录与提交。本文件不改 `lib/`、`ohos/`、`android/`、`.github/`。
6. 全部验收在 GitHub-hosted runner 执行。本机只做文本阅读与编辑。

## 1. 已选定的四个决策

四个未决项已定。下表是执行口径，语义正文在 `design.md`。

| 决策 | 取值 | 依据 | 执行位置 |
| --- | --- | --- | --- |
| D1 事件文本上限 | Android 文本上限 64 KiB：驱动把文本切为 ≤4096 UTF-8 字节的块，整条序列化 JSONL 帧含 LF ≤64 KiB，stdout 加 stderr 加诊断合计保留 ≤128 KiB。OHOS 文本上限 4 KiB（单次 final 回调）。 | §4.2 `eventLineBytes` 1024..65536、§6.3、§11.2 | Android 驱动事件写入器与 Next 排空器。OHOS 共享接收端最终回调。 |
| D2 取消会话状态 | 接线，不删除。唯一权威状态是 Core 共享接收端的 generation/busy 表。 | §9、§11.1、§11.2 | Core `interop/ohos/` 接收端框架。Next supervisor。 |
| D3 预览终帧 | OHOS 只在用户关闭、请求超时、确认取消或接收端失败后发一次 `done`/`error`。`opened`、`ready`、pause、切回后台都不发终帧。 | §10 OHOS、§11.2 | 各语言仓 OHOS 预览适配器。Core 终帧规则。 |
| D4 产物命名 | 每个扩展每次产出一个 universal `arm64-v8a` 加 `x86_64` APK。artifact 名与 APK 名固定。`files` 只放一条窄 glob。 | §13.1 | 各语言仓 producer 工作流。release 选取。 |

D1 的四个数不同义，不得互换：

- Android 文本上限是 64 KiB，指一条序列化 JSONL 帧含结尾 LF。
- 4096 UTF-8 字节只是 Android 单块序列化粒度，不是文本上限。
- OHOS 文本上限是 4 KiB，指一次终帧回调的 `text`。
- OHOS 另有一个 4 KiB `stdin` 上限，那是输入，不是输出文本，两者不合并。
- 128 KiB 是 Android 保留上限，跨 stdout、stderr、诊断三者。

## 2. 阶段顺序与依赖

```text
S0 root 复核证据与契约
 └─ S1 设计位定稿 design.md，root 提交
     └─ S2 root 记冻结并通知 11 个语言 owner、Core owner、release owner
         ├─ S3 Core：codec、十一项目录、接收端框架、Dart 调用层
         └─ S4 Next：发现、supervisor、assets、注册表与 PATH、预览、OHOS 路由
              └─ S5 汇合：各语言仓驱动、universal APK、接收端接入
                  └─ S6 release：中央签名
                      └─ S7 云端验收矩阵
                          └─ S8 集成收尾
```

S3 与 S4 可并行。S5 必须等 S3 合并后的固定 Core 提交。
S6 必须等 S5 至少一个真实扩展包。S7 等主应用与覆盖 action 的扩展包齐备。
S8 等全部 PR 全绿并合入 `main`。

## 3. 逐阶段执行

### S0 root 复核证据与契约

- **Owner**：root。
- **输入**：`design.md`、本文件、`research/android-toolchain-contract.md`、
  `research/ohos-toolchain-contract.md`、`research/capability-matrix.md`、PRD 第 1–3 节。
- **动作**：逐条核对引用的源码位置与结论。把被推翻的结论标成 `absent` 或 `unknown`。
- **验收**：每条 `proven` 结论都有可复读的源码位置。`declared` 与 `unknown` 不进能力集合。
- **回滚**：不通过则退回研究位改证据文件，不动源码。

### S1 草案提交

- **Owner**：设计位（Pi6 w6D:p6）写，**root 提交**。
- **文件边界**：`design.md`、本文件、`research/*`。不改 `lib/`、`ohos/`、`android/`、`.github/`。
- **输入**：S0 复核结论。
- **动作**：把 `design.md`、本文件与 `research/*` 的定稿内容提交到 `main`。
  **这一步提交草案**。`design.md` 顶部仍写草案状态，不含冻结标注。
- **验收**：草案提交 SHA 存在，`design.md` 顶部没有冻结措辞。
- **回滚**：单文件 revert。

### S2 冻结提交与通知

- **Owner**：root。
- **输入**：S1 的草案提交 SHA 与 `design.md`。
- **动作**：通知 11 个语言 owner、Core owner、release owner。回执必须抄送 cpp owner（w6J:p8），它在 2026-12-02 明确要求接收冻结回执。
- **产出**：通知记录。内容含冻结 SHA、每位 owner 的回执、cpp 的单独确认。
- **验收**：13 个 owner 收到同一份 SHA。未收到回执的仓不开工。
- **回滚**：发现设计缺陷就改 `design.md`，顶部记「再冻结 v2」，重新通知。禁止口头变更。

### S3 Core：codec、目录、接收端框架、Dart 调用层

- **Owner**：Core owner（w6A）。设计由 Core owner 回读评审，研究位只给建议。
- **文件边界**：`qflistudio-core/lib/interop/`、`qflistudio-core/test/interop_*`、
  `qflistudio-core/interop/ohos/`（新建）。
- **输入**：冻结后的 `design.md` 第 3、11、12 节。旧协议常量与现有测试。

产出：

1. **能力 codec**。唯一输入是各语言仓的 `toolchain/capabilities.json`。
   确定性生成两份资源：Android `assets/qfli-toolchain/capabilities.json`，OHOS 接收端资源。
   CI 逐字节比对两份规范化内容并记录 SHA-256。
2. **规范化与整份拒收**。拒重复键、浮点、NUL、非法 Unicode。
   输出 UTF-8。对象键按 Unicode 码点递归排序。去无意义空白。数组保序。摘要用小写十六进制。
   文档上限 16 KiB 规范化 UTF-8。
   字符串转义按设计第 3 节。CI 执行 `research/capability-canonical-vectors.json`。
   逐字节检查 UTF-8、长度、十六进制和 SHA-256。按 Unicode 标量排序，不做文本归一化。
   `query` 必填非空唯一的 `queryModes`，只接收 `statement`、`script`。其他动作禁止此字段。
3. **封闭词表**。`schema=1`。`protocol=qfli-toolchain/1`。
   `revision` 取 1..2147483647。`platforms` 只含 `android` 与 `ohos` 两个键。
   profile 必填 `actions`、`commands`、`delivery`、`presentation`、`nestedPath`。
   ActionDescriptor 必填 `action`、`languages`、`engine`、`mode`、`inputs`、`outputs`。
   枚举取值：`action={compile,run,analyze,validate,format,query,preview}`、
   `mode={artifact,source-interpreter,vm,native-shared-object,diagnostics,document,project-engine,document-preview}`、
   `delivery={jsonl,final,none}`、`presentation={caller,receiver}`、
   `analysisLevel={syntax,semantic}`、`stdinPolicy` 四值。
   任一未知字段或未知枚举都拒收整份文档，不降级取已知子集。
4. **十一项目录**。bundle ID 与语言取 `design.md` §2 表。生成 ArkTS 目录、接收端白名单与 Next 的 `<queries>` 名单。不再手写三项白名单。
5. **接收端框架**。放 `qflistudio-core/interop/ohos/`。
   负责 `seq` 分配、终态唯一、终帧不越过在途输出、路径/数量/摘要校验、
   generation 与 busy 表、取消状态、回调封装。各语言仓引入同一份源码，生成 provenance SHA 文件。
   冷启动与暖启动都先认证。
   认证后再进入就绪队列。
   每个接收端实例最多排队一项。
   队列只接收已认证请求。
   队列等待计入原 deadline。
   不另开计时。
   队列满或运行时忙时返回关联的 busy 结果。
   就绪后重查 generation 与 deadline。
   只取出仍有效的请求。
   排队期间取消或超时后，禁止启动运行时。
6. **Wire 增量**。保持 `qfli-interop/1`、现有通道名与旧字段类型。
   新增可选字段 `extensionRevision="1"`、`purpose=capabilities|execute|cancel`、
   `capabilitiesJson`、`capabilitiesDigest`、`artifactDescriptorsJson`、`artifactGrantJson`。
   `generation` 类型为 Want 安全整数，范围 1..9007199254740991。
   `receiverVersion` 是 versionCode 的十进制字符串。
   `capabilitiesDigest` 是规范 `capabilitiesJson` 的 SHA-256。
   `reason` 词表含 `busy`。
   `languages` 仍是 `string[]`。终态加 `resultJson`（规范 JSON 字符串），`exitCode` 参数保留给旧解码器，两者必须一致。
   revision 1 必填原生 Want 布尔值 `stdinPresent`。
   缺失、错误类型及字符串布尔值都拒绝。
   capabilities/cancel 的 flag 设为 false。
   旧 `stdin` 保持空串。
   execute 必须显式提供布尔值。
   输入长度不决定该值。
   false 要求空串。
   true 允许显式空输入。
   按动作声明的 stdin 策略选输入。
   未声明策略时不设默认值。
   legacy probe 不加该字段。
   旧 Java 路径保持原义。
   字段表以 `design.md` §11.3 为准，本文件不复制枚举。
7. **认证**。调用方身份只取系统注入的 Want 字段 `ohos.aafwk.param.callerBundleName`、
   `ohos.aafwk.param.callerToken`、`ohos.aafwk.param.callerUid`，规则见 `design.md` §11.1。
   wire 字段 `callerBundle` 是调用方自述值，只用于与系统注入值比对，自身不构成证明。
   接收端只接受 `com.azurekiln.qflistudio`。
   `callerUid` 与 `callerToken` 接受 ArkTS number 或严格无符号十进制字符串，规范化为 int32。
   拒溢出、负数、非十进制、空值。要求 `callerToken>0`，UID 非负。
   不用 `IPCSkeleton.getCallingUid()` 当调用方身份，不用特权 UID 反查，不用 `startAbilityAsCaller`。
   `sessionToken` 由 Studio 用 CSPRNG 生成，恰好 32 字节，编码为 64 个小写十六进制字符。
   它来自 Studio，不是 Want 的 `callerToken`，两者不得互相复制或比对。
   revision 1 的 `sessionId` 来自恰好 16 字节 CSPRNG。
   编码为 32 个小写十六进制字符，匹配 `^[0-9a-f]{32}$`。
   legacy sessionId 语法不变。
   `onCreate` 与 `onNewWant` 都先认证，再改会话状态。
   系统调用方身份缺失或不可信时静默拒绝，不发回调。
   回调只发给固定 Studio 目标和 action。
   身份与会话绑定可信后，才回传关联错误。
   无效暖启动不替换合法 Want。
   无效暖启动不改授权或 stop handle。
8. **协商顺序**。先 legacy payload-free `analyze`。
   再 `action=analyze`、`purpose=capabilities`、空 payload、revision 1。
   再 `purpose=execute`。未协商收到新 action 枚举即拒。
9. **OHOS 截止与取消**。前台 deadline 从 URI 复制前开始，等于请求 timeout 加 3 秒回调宽限，见 §11.2。
   超时后发送取消。
   清理确认前保留租约。
   结果报告 `timeout`。
   取消是控制请求，不新增 action 枚举。字段见 `design.md` §11.3。
   先清理运行时、输入 ZIP 授权和执行资源。
   完成清理后确认停止。
   `confirmedStop=true` 只在真实清理完成后出现。
   排队取消时阻止后续启动。
   再清理本会话资源。
   迟到终帧只结清原会话。
   不完成新 UI 会话。
   产物授权独立到期，不延迟停止确认。
   无接收端终帧时结论是 `cancelRequested` 与 `confirmedStop=false`，不是 `stopped`。
10. **D2 落地**。generation/busy 表是取消会话状态的唯一权威来源。
    现有 `cancelledSessions` 集合（`StudioInterop.ets:65`，读写位于 `:261`、`:267`）并入该表，
    不保留第二份取消集合，也不删除取消语义。
11. **Dart 调用层**。接受完整规范化文档，只投影 `platforms.<当前平台>`。
    未知 wire 动作显示时忽略，执行时拒绝。
    异步派发前登记 session、generation 和 deadline。
    等待 Dart 监听器前先登记会话。
    此举保留同步回调。
    每会话只暂存一份已认证终态。
    监听器就绪后只投递一次。
    信箱等待计入原 deadline。
    不积累无界回调。
    超时后的终帧只结清原资源。
    终帧不完成新 UI 会话。
    Android 侧会话 deadline 从资源准备前开始，精确口径见 §6.1，与 OHOS 前台 deadline 分开计时。
    超时发取消、有限等待，报 124。
12. **OHOS 传输与产物授权**。按 `design.md` §12 执行。
    请求上限不变：256 KiB 解码普通文件、64 个文件、240 字符相对路径、4 KiB UTF-8 `stdin`、
    timeout 1000..120000 ms。超限拒绝，不截断。
    保留 `files`/`filesDigest` 序列化校验，并加上 ZIP 清单校验。
    每个 session/generation 独占一个 ZIP 路径。
    并发会话与 probe 不共享或覆盖 ZIP。
    `zipPath` 只留本地通道。Want 用实际 URI 与读授权。
    复制、授权与执行所有权结清后，清理本会话 ZIP。
    编译、格式化、查询的字节走独立只读 URI 授权，不进 Want 文本帧。
    `artifactGrantJson` 字段为 `{schema:1,uri,size,sha256,files}`，`files` 用 §7 的类型描述符。
    上限 32 MiB 解码输出、64 个普通文件，逐文件 SHA-256 与总量都校验。
    Studio 先复制到自有 staging 再校验。
    授权从创建起固定保留 900000 ms，即 15 分钟。
    接收端用单调时钟计时。
    不增加 renew/release 请求。
    Studio 在到期前完成复制与校验。
    导入未完成或授权已到期时，返回交付不可用。
    到期时撤销授权。
    只清理该授权持有的数据。
    持久化原期限。进程重启不得重置或延长期限。
    同一单调时钟周期可恢复原 deadline。
    原期限无法安全恢复时，按已到期处理。
    重启后先清扫过期授权。
    清扫后才提供或重发授权。
    正常运行时有界定时清扫。
    清理操作保持幂等。
    产物保留不占执行/包租约，不延长预览或会话。
    旧 `artifacts:["name"]` 不承诺字节交付。取不到授权产物就报交付不可用，不报编译成功。

验收：

- `interop_protocol_test.dart`、`interop_runner_test.dart`、`interop_zip_test.dart`、
  `interop_arkts_contract_test.dart` 在 CI 全绿。
- 旧请求（无能力字段）解码结果与今天逐字段一致。
- 未知能力值、未知字段、未知枚举、重复键、浮点、NUL、非法 Unicode、超 16 KiB：整份文档拒收，按能力未知处理（A22）。
- 覆盖 A7、A8、A9、A10、A11、A13、A14、A17、A18、A19、A20、A21、A22、A24、A30、A31。

回滚：Core 单 PR revert。S5 不得在 S3 回滚后继续。

### S4 Next：发现、supervisor、assets、注册表与 PATH、预览、OHOS 路由

- **Owner**：next（w6D，root 指派）。
- **文件边界**：`android/app/src/main/kotlin/**`（新建 discovery 与 supervisor 桥）、
  `android/app/src/main/cpp/**`（新建，supervisor PIE 源）、
  `android/app/src/main/AndroidManifest.xml`（`<queries>`）、
  `ohos/entry/src/main/ets/interop/StudioInterop.ets`、`lib/` 下的注册表接入。
- **输入**：冻结契约、`research/android-toolchain-contract.md`、`design.md` §4–§10。

产出：

1. **发现**。`<queries>` 由 Core 目录生成，列 11 个 `com.azurekiln.qfli.<suffix>.toolchain`。
   现有清单的 `<queries>` 只有 `PROCESS_TEXT` 一条 intent（`android/app/src/main/AndroidManifest.xml:63-68`），
   新增 `<package android:name=...>` 项，保留原有 intent 条目。
   `PackageManager` 读 `nativeLibraryDir` 与前缀为 `com.azurekiln.qfli.toolchain.` 的 meta-data。
   meta-data 键与值格式见 `design.md` §4：`protocol`、`language`、`version`、`actions`、
   `commands`、`assetsVersion`、`manifest`。
2. **信任**。`GET_SIGNING_CERTIFICATES` 取当前 signer 集合，与主应用当前 signer 集合做精确集合相等比较，含基数。
   不用 `hasSigningCertificate()`，不放行 `signingCertificateHistory`。
   集合不等即拒，日志写包名与原因，并提供官方包指引。
   release 只认自己的 release 集合，debug 只认自己的 debug 集合，没有跳过开关。
3. **快照与租约**。快照含包名、`longVersionCode`、`lastUpdateTime`、当前 signer 摘要集合、
   `sourceDir` 与 split 路径、所选 ABI、规范化 native 目录、已安装 manifest 原始字节的 SHA-256。
   缓存键 `packageName + longVersionCode + ABI + manifestSha256`。
   每次启动前重查版本、证书、native 目录与 manifest。
   包变更或卸载立即失效快照与命令别名。运行中的租约不切到新目录，不自动重试状态变更动作。
4. **安装事务**。按 `design.md` §5.3 七步执行。
   预检空间含 `max(64 MiB,10% 解码字节)` 余量。
   在新建议的 mode-0700 staging 内 no-follow 读写。
   流式校验真实字节数，不信 ZIP 声明大小。
   先写完整 verified marker，再同文件系统原子 rename。
   取消或版本失效在提升前生效则不提升，不删别的租约或别的任务 staging。
5. **supervisor**。Next 自带固定 `libqfli_supervisor.so` PIE。
   Kotlin 桥只启动这个文件，不启任意 meta-data 路径。
   supervisor 用子 `setsid()` 建进程组，持独立于程序 stdin/stdout 的私有控制通道与父进程存活管道。
   PID/PGID 只经该通道返回，不从程序输出解析。
   取消先关输入、latch generation、对自有进程组发 SIGTERM，等最多 2 秒，再 SIGKILL 剩余成员。
   收尸、排空 stdout/stderr、关 fd，发出确认清理，最多再等 3 秒。
   无确认即 `confirmedStop=false`，不报干净停止。
   取消发生在准备阶段则禁止后续 spawn。迟到的 ProcessBuilder 结果必须先登记再立即终止并排空，不得挂到新会话。
   派发前登记 session、generation 和 deadline。
   登记后再开始异步准备。
   准备完成后再等待引擎回调。
   超时或取消只在进程树退出、输出排空、输入关闭和 fd 清理后确认。
   自然结束也要先 reap 后代再完成。返回 `{exitCode,confirmedStop,reason}`。
   用户取消 130，超时 124。
6. **请求与事件**。目标 argv 固定为
   `<nativeLibraryDir>/libqfli_toolchain.so --qfli-request <Next 私有 request.json>`。
   请求是单个 UTF-8 JSON 对象，≤64 KiB，mode 0600，位于随机会话目录。
   字段名与约束见 `design.md` §6.1：`protocol`、`sessionId`、`action`、`language`、
   `projectRoot`、`entry`、`outputDir`、`assetsRoot`、`timeoutMs`、`argv`、`lease`、`options`。
   revision 1 还要求 `stdinPresent` JSON boolean。sessionId 恰为 32 位小写十六进制。
   布尔值不按输入长度推断。
   true 可表示空输入。
   false 要求零请求字节。
   按已声明的动作策略选输入。
   未声明时不推断缺省策略。
   关联可信后先发完整 lease 的 `accepted`。
   再处理语义错误。
   请求文件、信封或租约无法解析时，不发 JSONL。
   关联失败时 stderr 只写固定诊断。
   进程退出码为 2。
   stdin 是有限原始字节，写完关闭管道。v1 没有交互式 REPL 或 TTY 契约。
   事件是 UTF-8 JSON Lines。`seq` 从 1 起严格 +1。唯一终态。
   事件种类与字段见 `design.md` §6.3。未知事件种类拒绝。
   块 ≤4096 UTF-8 字节，帧含 LF ≤64 KiB，保留 ≤128 KiB，传输 ≤1 MiB 与 8192 事件。
   超限保留 Unicode 边界前缀，置 `outputTruncated=true`，继续排空并丢弃后续文本。
7. **注册表与 PATH**。只登记可信已安装快照与 `kind=pie` 条目。
   同名冲突时不解析任何一方。空 `commands` 合法。
   宿主建租约键控的私有 `bin`，只放符号链接，指向已校验的 `pie` 文件。不复制代码，不生成脚本。
   子进程 PATH 前置该 `bin`。
   真实 `execvp("publicName",argv)` 通过后才置 `nestedPath=true`。
   失败时显式委派仍可用，不改用可写副本或脚本。
8. **预览（Android）**。Next/Core 拥有 Dart WebDevServer 桥、源根策略、浏览器路由、日志、
   URL token、监听器与 watcher、teardown。扩展只提供真实 PIE 驱动与 Nginx 运行时。
   监听 `127.0.0.1` 端口 0，记录实际绑定端口。每会话生成 32 字节随机 token。
   只服务 token 前缀路由，不把 token 写日志。
   公开 startURL 是 `http://127.0.0.1:<实际端口>/<token>/...`。
   `preview-ready.preview` 按 design §10 校验实际端口、会话 URL 和健康检查结果。
   Note 驱动先交付 `html-document`。Next 校验后用直连桥展示。
   云端用未保存的 Markdown 和嵌套图片验证转换、资源访问和关闭后的 URL 失效。
   端口竞争最多重试 3 次，失败即失败。不报保留但未绑定的端口。
   取消、终态、驱动死亡、页面或应用销毁时关监听器、watcher、WebSocket、HTTP 客户端，
   停 Nginx 树，撤销 token，释放租约。会话结束后旧 URL 必须失败。
9. **OHOS 路由**。`ALLOWED_RECEIVERS`（现为 `StudioInterop.ets:52-56` 三项硬编码）从 Core 目录派生，删掉硬编码项。
   `probeByStart` 的 `language` 从通道参数读（现为 `:446` 写死 `'java'`）。
   `languages` 回填真实协商结果（现为 `:430` 写空数组）。回调先校验系统注入的接收端 bundle、UID、token，
   再校验会话、generation、`sessionToken`、`receiverVersion` 与 `seq`。
   首次有效回调绑定接收端身份，后续不匹配即丢弃。
    系统身份或 session 未绑定时静默拒绝。
    只向固定 Studio 目标/action 回调。
    异步启动前登记 session、generation 与原 deadline。
    readiness 队列只收已认证请求。
    每个接收端最多排队一项。
    队列等待计入原 deadline。
    队列满时返回关联 busy。
    不替换待处理项。
    ready 后重查 generation 与 deadline。
    有效请求只派发一次。
    取消或超时项不得启动。
    Dart listener 未 ready 时暂存终态。
    每会话最多暂存一份。
    listener ready 后投递一次。
    信箱等待计入原 deadline。
    不积累无界回调。
   前台 deadline 从 URI 复制前开始，等于请求 timeout 加 3 秒。
   超时报 `timeout` 并请求取消。终帧只在 `design.md` §11.2 规定的情形出现。
10. **D4 落地**。主应用只按 `design.md` §13.1 的固定 artifact 名与单 APK 路径选取扩展。
    多 APK、零 APK、跨 run 复用都算失败。

验收：

- 未安装扩展包时运行按钮显示安装提示与 Releases 链接，不启动进程。
- 证书不符被拒绝，日志含包名与原因。
- `unknown` 能力不显示为可用，OHOS 未知能力回退为不可用。
- 覆盖 A1、A2、A3、A4、A5、A6、A12、A29、A32、A33。
- 清单与 `nestedPath` 只在门禁通过后声明。

回滚：supervisor、发现、注册表、预览各自独立 commit，可分别 revert。

### S5 各语言仓：真实驱动、universal APK、接收端接入

- **Owner**：11 个语言 owner，各自仓库。拿到冻结 SHA 回执后开工。
- **文件边界**：各仓 `android/toolchain/` 模块、`toolchain/capabilities.json`、
  `ohos/entry/src/main/ets/interop/` 本地副本、`.github/release-artifacts.json`、producer 工作流。
- **输入**：S3 合并后的固定 Core 提交、冻结契约、本仓真实能力。

每个仓的共通产出：

1. **能力文档**。`toolchain/capabilities.json` 是本仓唯一输入。字段与取值照 `design.md` §3。
   两平台 profile 都写，空 profile 用空 `actions` 与空 `commands`，`delivery=none`，`nestedPath=false`。
   生成 Android 资源 `assets/qfli-toolchain/capabilities.json` 与 OHOS 接收端资源，内容逐字节相同。
2. **清单 meta-data**。七个键齐全，值格式见 `design.md` §4。空动作写 `[]`，空命令写 `{}`。
3. **installed manifest**。`assets/qfli-toolchain/manifest.json` 按 §4 表填写。
   `nativeFiles` 覆盖两个 ABI。`driver` 固定 `{file:"libqfli_toolchain.so",kind:"pie"}`。
   `limits` 每个字段都写，不得超过 §4.2 宿主上限。
4. **纯 Android 模块**。无 Flutter、无 service、无 receiver、无 provider、无 activity。
   依赖带入的权限在合并清单用删除指令去掉。合并清单不得出现 `uses-permission`、`MAIN`、`LAUNCHER`。
   只有 native 与数据时用 `android:hasCode="false"`。
5. **打包**。`packaging.jniLibs.useLegacyPackaging = true`。
   `arm64-v8a` 与 `x86_64` 都产出。revision 1 只出一个 universal APK。
   每个 native 文件核对实际 ELF 机器与真实种类。`ET_DYN` 不足以区分 PIE 与共享库。
   核对依赖与实际入口，无 text relocation。
   所有 native 载荷与 owner 生成的输出按 16 KiB `PT_LOAD` 对齐。
6. **分类产物**。按 `design.md` §7 报 `artifact`。描述符必填 `id`、`path`、`type`、`size`、`sha256`、`abi`、`runMode`。
   `compile` 必须至少产出一个程序类型；`diagnostics`、`query-result`、`formatted-document` 不能充当 compile 产物。
   上限 64 个文件、32 MiB 解码总量。宿主 no-follow 重开并校验字节与哈希后才导入。
   描述符不是文件系统授权。
7. **命令映射**。`commands` 只登记真实 PIE 文件。JNI 库、FFI 桥、共享库不得当命令。
   公共名语法 `[a-z][a-z0-9+._-]{0,47}`，文件名语法 `lib[A-Za-z0-9][A-Za-z0-9+._-]{0,119}\.so`。
   同名不同包冲突时双方都不解析。
8. **OHOS 接收端**。引入 Core 共享源码，生成 provenance SHA 文件。
   路径、数量、摘要、终帧、busy、取消状态由共享代码负责，语言包只写运行时映射。
   认证与协商按 S3 第 7–8 条。
9. **D4 落地**。`.github/release-artifacts.json` 增 `androidToolchain`，恰好四个键
   `workflow`、`artifact`、`files`、`applicationId`。取值照 `design.md` §13.1 表。
   `files` 只放一条窄 glob。APK 名固定为
   `packages/qfli-toolchain-<suffix>-<version>-android-arm64-x64.apk`。
10. **provenance**。artifact 内含 `toolchain-provenance.json` 与 `SHA256SUMS`。
   字段见 `design.md` §13.2。上传只发生一次，在双 ABI 门禁与已声明动作测试通过之后。

逐仓口径（不得越界）：

| 仓库 | Android 可声明 | OHOS 可声明 | 必须排除的推断 |
| --- | --- | --- | --- |
| cpp | compile(clang)、run，需真实 PIE 驱动 | compile、run，owner 适配器 | 不把本机 clang 执行当成 OHOS 可用 |
| dart | run(source 与 `.dill`)、compile(Kernel)，需 CLI adapter | 仅 portable source run | 无 OHOS Kernel 编译，不把子命令直接交给 `dartvm` |
| go | run(解释执行)，需 c-shared 外层驱动 | run(解释执行) | 无 compile，不推断 Go SDK 命令 |
| rust | run(Miri)，analyze 需真实会话 ABI 驱动 | 同运行时，需接收端与 ABI | 无 `rustc`、`cargo`、无产物 compile |
| python | MicroPython source run/check/bytecode，逐动作经真实 PIE 驱动证明 | 同运行时加新接收端 | 现有 JNI/FFI 库不是 CLI，未证明动作不上线 |
| java | JDK compile/run 适配器 | 保留 legacy compile/run，新增协商适配器；旧前台与实验后台两条传输保持分开 | legacy `analyze` 只是 probe，不是源码分析 |
| json | validate/format，需与现有 Dart 解析器等价的 native 适配器 | validate/format 接收端适配器 | 现有纯 Dart 解析器不是 native CLI |
| lua | run(`.lua` 与 `.luac`)、compile 出 `.luac`，需真实驱动 | 证明后同动作 | 现有 FFI 不是命令，不推断 JS/MJS/TS/Shell |
| sql | project-engine query/script 桥 | engine 接收端桥 | SQLite FFI 与 mysqld/launcher 不是查询 CLI |
| web | 仅 preview，需 Next/Core 桥与扩展 Nginx | 接收端自有预览 UI | 无通用 JS，无常驻后台 URL |
| note | 证明渲染器适配器后 preview | 证明后接收端自有预览 | 声明不产生 native 渲染器 |

Lua 与 Python 的现有构建需要新工作，不靠改名：

- Lua 当前 Android 依赖图产共享 FFI 桥，不含上游 `lua.c` / `luac.c` 入口。
  PIE 驱动是新写。`compile` 只经真实 PIE 适配器调用无执行的 `lua_dump` 路径，
  产出 `lua-bytecode`，不执行源码。`run` 只接 `.lua` 与 `.luac`，并校验 Lua 5.4 头与运行时版本。
  v1 排除 `.js`、`.mjs`、`.ts`、`.sh`。
- Lua 的 `stdinPolicy` 是 `request-preferred-project-input-file-fallback`。
  请求带显式 `stdinPresent`。为真时有限原始字节优先，包括显式空序列。
  为假只读项目根 `input.txt`，缺失即刻 EOF。不读继承的全局 stdin。
  Android request.json 用 JSON boolean；OHOS Want 用原生 boolean。
  输入长度不推断 flag。
  false 要求零请求字节。
  true 可显式传空序列。
  未声明 `stdinPolicy` 的动作不套用 Lua 默认策略。
  原始 stdout/stderr 按字节走有界 Unicode 安全事件，不裁剪、不按行切、不归一化 CR/LF、不丢末尾换行。
- Python 当前 Android 是 Kotlin/JNI 加载 `libqfli_py.so`，OHOS 是 NAPI，没有 CLI `main`。
  新驱动必须是与 JNI 无关的执行文件，复用同一 MicroPython 源码与桥语义，
  并把 `stdinPolicy` 与 bytecode 产物显式声明。禁止把 JNI `.so` 改名充数。
  不承诺交互 stdin，不承诺 CPython 命令兼容。
- Dart 必须提供 CLI adapter：`dart run file.dart` 与 `.dill` 翻成 raw VM 参数，
  `dart compile kernel` 翻成 `--snapshot-kind=kernel --snapshot=<out>`。
  raw `dartvm` 不接受这两个子命令，证据见 `research/capability-matrix.md` 第 7 节。
  本契约不做任何包安装、解析或下载。

验收：

- 合并清单无 `launchable-activity`、无 `uses-permission`（CI 用 `aapt2 dump badging` 断言）。
- meta-data、installed manifest、能力文档三处取值一致，且等于本仓真实能力。
- OHOS 接收端字节与 Core 输入一致，provenance SHA 校验通过。
- 覆盖 A15、A16（Dart）、A23、A25、A26、A27、A28、A35。

回滚：单仓 revert，不影响其他仓，冻结契约不变。

### S6 release：中央签名

- **Owner**：release owner（w82）。工作顺序按 `design.md` §13.2.1。
- **文件边界**：`qflistudio-release/apps.json`、producer 工作流、Next reusable gate、签名工作流。
- **输入**：S5 universal APK、`androidToolchain` 条目、candidate provenance、Next gate receipt 与 promotion receipt。

Release handoff source is immutable research from
`azurekiln2333/qflistudio-release` commit
`21805d9fdb77d5c4eabfe4e928a6cbb41c768399`, adopted by amendment 1 in
[the draft](release-gate/next-gate-contract-draft.md),
[the schema](release-gate/next-gate-records.schema.json),
[the provenance example](release-gate/next-gate-provenance.example.json),
[the gate receipt example](release-gate/next-gate-receipt.example.json),
and [the promotion example](release-gate/next-gate-promotion.example.json).
The JSON Schema defines the adopted closed record types; all example pins,
IDs, hashes, signatures, jobs and results are synthetic. Implement against the
amendment commit. Before eligibility, fix the actual upload/verifier/generator/
test-catalog pins in reviewed implementation receipts and prove authenticated
attestation claims plus the complete hosted gate. Schema adoption is not runtime
acceptance.

执行步骤：

1. Producer 同一 workflow run/attempt 内由 `toolchain_candidate` 构建并上传 run/attempt 唯一 candidate，直接输出真实 artifact ID/API digest、APK SHA、上传 job ID 与 attempt。
2. `toolchain_gate` 作为 job-level reusable workflow，固定完整 Next commit；所有 candidate identity 只取 `needs.toolchain_candidate.outputs.*`，不允许 fallback、dispatch 覆写或旧 attempt。Next 通过 `package_checks`、API 29 x86_64/4 KiB 与 API 35+ x86_64/16 KiB probes，生成并上传有签名的 gate receipt 与证据。
3. Gate 仅给测试副本使用临时共同 debug key：Next、instrumentation 与 candidate APK 使用同一 key；比较 candidate/test payload inventory。保留原始 candidate APK 和 provenance/checksum 字节。该签名只供测试，不作为中央 release 签名证据。
4. `toolchain_promote` 直接依赖 candidate 与 gate，在当前 attempt 重新核验 job、receipt、attestation、artifact 与 API/member 哈希。只将 candidate 的三个原始成员原样上传到 §13.1 冻结的无后缀 artifact 名，并由本 job 的 `upload_final` 输出 final artifact ID/digest；禁止上传 test-signed APK。
5. Final artifact 后单独生成并上传 promotion receipt。新 attempt 必须重建 candidate 并完整重跑 gate；已有不可变 final 名冲突时启动新 workflow run，不覆盖、不删除、不跨 attempt 复用。
6. Release coordinator 只在 hosted runner 按 producer source SHA 读取 catalog/manifest，要求完整 workflow run 及同一 attempt 全部 success，再下载 final artifact 并复核其与 candidate 三个成员逐字节一致、包身份/ABI/签名状态/所有 gate 证据。复核后才 zipalign、用当前中央密钥签名、验证 signer 集合/对齐/载荷并记录官方 signed hash。
7. 全流程只追加发布证据，不替换来源 artifact。Producer 或临时 test key 的签名都不代表官方签名。

必须按同一个 run ID 与 attempt 绑定 candidate、Next gate、promotion 和 release 验证。Artifact API 不提供认证后的 uploader job/attempt；必须结合签名记录、固定 YAML 的直接 output/needs 映射、attempt-scoped jobs API、实际 artifact ID/digest 与下载成员校验，不得从名字或时间戳推断。Gate 在 caller run 尚未结束时不得宣称 whole run success；release verifier 才要求完整 run 已完成且成功。

验收：`apksigner verify` 通过，`apksigner` 输出的主体证书集合与主应用当前 signer 集合精确相等，
applicationId 与 `apps.json` 一致。不用 OHOS 的 `verify-app` 验收 APK。覆盖 A28、A34、A36；另需验证闭合 schema/canonical bytes、direct output 来源、同 attempt 约束、promotion 原始成员不变、attestation claims 与 rerun/tamper negatives。所有 hosted 结果记录 immutable SHA、run ID、attempt、job conclusions 与 digest；research snapshot 本身不宣称 gate 已通过。

回滚：release 仓 revert。已发布产物按版本号作废，不覆盖。

### S7 云端验收矩阵

- **Owner**：next CI，各语言 owner 提供用例。
- **文件边界**：`.github/workflows/`（新增模拟器 job），各仓测试目录。
- **输入**：主应用、覆盖已声明动作的扩展包、模拟器镜像、临时 debug 签名密钥。

执行：

1. 每个仓的每个已声明 action 各一个真实用例。
2. x86_64 模拟器装主应用与全部扩展包。
3. 每个 action 实际执行一次，核验 stdout、退出码与产物。
4. 双 ABI 清单、PIE 分类、依赖、16 KiB 对齐与 ZIP 检查分别断言，不混在一个 job。
5. required gate 不可关闭。未覆盖的 action 必须从能力声明删除。

验收：每个声明动作都有真实 x86_64 运行且通过。ARM64 只做打包检查，不声称运行。

回滚：job 独立。关闭 job 即视为覆盖缺失，对应 action 不得上线。

### S8 集成收尾

- **Owner**：root。
- **动作**：exact pins 写在 workflow 输入与 receipt 文件，`release-artifacts.json` 不增 `ref`/`SHA` 字段。
  全部 PR 全绿后合入 `main`，删除本地与远端分支，worktree 移到 `Temp/ARecyclerBin/`，确认只剩 `main`。
- **验收**：`gh run list --branch main` 全部 success，`git worktree list` 无临时项。
- **回滚**：`main` 只前进。失败项单独 PR 修。

## 4. 文件所有权表

| 阶段 | 独占写者 | 只读方 |
| --- | --- | --- |
| S0 | root | 全体 |
| S1 | 设计位，root 提交 | 全体 |
| S2 | root | 全体 |
| S3 | Core owner | next、语言 owner |
| S4 | next（root 指派） | Core owner |
| S5 | 各语言 owner | root |
| S6 | release owner | root |
| S7 | next CI | 语言 owner 提供用例 |
| S8 | root | 全体 |
| 证据文件 | Pi6 写 `research/android-toolchain-contract.md`，Pi7 写本文件与 `research/capability-matrix.md` | — |

## 5. 验收矩阵 → hosted 测试拆分

每条都能在 GitHub Actions 上跑，失败可定位到具体断言。A1–A26 保留原有编号，
按最新设计重写断言；A27–A36 是新增的门禁。

| # | 验收点 | 测试位置 | 断言 |
| --- | --- | --- | --- |
| A1 | 共享库当命令被拒 | next Android 单测 | 命令目标不是 `kind=pie` 时 `ProcessBuilder` 不启动，判 `manifest_invalid`；`shared` 与 `data` 永不作为命令目标 |
| A2 | 证书集合不等被拒 | next Android 单测（mock `PackageManager`）+ S7 模拟器 | 当前 signer 集合精确不等即拒，含基数；历史血缘与多签负例也拒 |
| A3 | assets 路径完整性 | next 单元测试 | 绝对路径、`..`、重复项、链接、特殊条目全部拒绝 |
| A4 | assets 版本与摘要 | next 单元测试 | 版本或 SHA-256 不匹配时不解压，判 `payload_integrity`；改一个字节即失败；不用 ZIP 声明大小 |
| A5 | 取消结束全部后代 | S7 模拟器 | 启动孙进程，取消后 `ps` 无残留 |
| A6 | 迟启动请求被拒 | next 单元测试 | 取消后再 start 不产生进程；迟到 ProcessBuilder 结果被登记并立即终止 |
| A7 | UTF-8 边界 | Core + next 单元测试 | 多字节字符不被切成半个 rune |
| A8 | 事件顺序 | Core 单测 + S7 模拟器 | Android JSONL `seq` 跳号、重复、乱序、终帧后再发都判 `protocol_error`；OHOS 回调 `seq` 不严格递增即丢弃 |
| A9 | 输出上限 | Core 单元测试 | 超限保留 Unicode 边界前缀，`outputTruncated=true`；`done` 不重放已发输出 |
| A10 | OHOS URI 传输 | Core 测试 + Java 仓 `test/interop_receiver_test.cjs` | 无授权 URI 被拒；授权后复制、解压、复校验 |
| A11 | OHOS 未知能力 | Core 单元测试 | 未声明能力 → 不可用，不猜、不回退在线 |
| A12 | 预览资源全部关闭 | Web 仓 hosted 测试 | 停止后无监听端口、无残留进程、临时目录清空 |
| A13 | 前台取消诚实降级 | Core 单元测试 | 无终帧时 `cancelRequested` 且 `confirmedStop=false` |
| A14 | 旧请求兼容 | Core 单元测试 | 无能力字段的请求解码结果与今天逐字段相同 |
| A15 | raw `dartvm` 不接子命令 | Dart 仓 hosted 测试 + next 注册表单测 | `dartvm run x.dart` 不被当作支持；注册表只登记经 CLI adapter 翻译的命令 |
| A16 | Dart OHOS 无 `.dill` 运行 | Core + Dart 仓单测 | OHOS 声明不含 `.dill` 运行；传 `.dill` 报不可用 |
| A17 | 未知 wire 动作 | Core + next 单测 | 显示层忽略不报错；执行层判 `unsupported_action`，不猜不回退 |
| A18 | Java legacy `analyze` 定性 | Core 单测 | `analyze` 只当 payload-free probe，不进用户可见动作列表 |
| A19 | OHOS 总 deadline | Core 单测 | 从 URI 复制前计时；超时发取消、有限等待、报 124 |
| A20 | 两平台能力文档逐字节相同 | Core 单测 + 两仓产物比对 | 规范化内容与 `revision` 完全一致，SHA-256 相同 |
| A21 | 只投影当前平台 profile | Core + next 单测 | Android 只读 `platforms.android`，OHOS 只读 `platforms.ohos`，不取并集 |
| A22 | schema 1 整份拒收 | Core 单测 | 未知字段、未知枚举、重复键、浮点、NUL、非法 Unicode、超 16 KiB → 整份拒收 |
| A23 | 无 PIE 驱动的动作被拒 | next + 语言仓单测 | Go/Rust/Python/SQL 的 Android 跨应用列为空时，执行层拒绝 |
| A24 | canonical 序列化 | Core 单测 | 对象键按码点排序、无多余空白、数组保序、小写十六进制；两次生成字节相同 |
| A25 | Lua compile 不执行源码 | Lua 仓 hosted 测试 | `.lua` → `.luac` 通过，源码未被执行；`.luac` 可直接 run |
| A26 | Lua v1 只接 Lua | Core + Lua 仓单测 | `.js`、`.mjs`、`.ts`、`.sh` 在 v1 动作中被拒；头部与运行时版本不符也拒 |
| A27 | PIE 与共享库分类 | 包门禁测试 | 按实际入口与 Android PIE 属性分类，`ET_DYN` 不算证据；`kind=data` 不得出现可执行 ELF |
| A28 | 16 KiB 与对齐 | 包门禁测试 | 每个 `PT_LOAD` 16 KiB 对齐；`zipalign -c -P 16 4` 在签名前后都通过 |
| A29 | PATH 别名真实可达 | S7 模拟器 | 主应用子进程 `execvp(公共名, argv)` 到达已安装文件；同名冲突不解析；缺别名报具体错误 |
| A30 | 调用方身份规范化 | Core 单测 | `callerUid`/`callerToken` 的 number 与十进制字符串等价；溢出、负数、空值、非十进制都拒；`sessionToken` 与 `callerToken` 不互相复制 |
| A31 | 能力协商 | Core 单测 | 无文档或文档非法 → 未知；legacy Java probe 不填充执行菜单；新枚举只发给已协商 revision 1 的接收端 |
| A32 | 预览 token 与端口 | next 单测 + S7 模拟器 | 端口 0 绑定后记录实际端口；非 token 前缀路由拒绝；竞争最多重试 3 次；会话结束后旧 URL 失败 |
| A33 | 双 APK Next-UID 执行门禁 | S7 模拟器 | 由主应用进程启动扩展驱动；驱动 UID 等于主应用 UID；路径在扩展已安装 native 目录；依赖加载、资源读取、I/O、取消都通过 |
| A34 | 同一 run 的产物与来源 | release CI | artifact 名精确唯一；provenance 的 runId/attempt/sourceSha 与选中 run 一致；跨 run 或跨 attempt 复用失败 |
| A35 | 同源接收端字节 | Core + 各仓 CI | 各仓接收端源码与 Core 输入逐字节一致，provenance SHA 匹配 |
| A36 | 签名后身份 | release CI | 签名后重算校验和；signer 集合与主应用相等；applicationId 与 `apps.json` 一致 |
| A37 | Android 接受前拒绝 | Core、Next、语言仓 hosted 测试 | 文件不安全、JSON 非法、重复键、未知顶层键、关联字段或 lease 非法：stdout 为空，固定 stderr 含 LF 不超过 4096 字节，退出 2，无动作副作用 |
| A38 | Android 语义错误 | Core、Next、语言仓 hosted 测试 | 关联可信后，缺失或错误类型的语义字段先 accepted，再 bad_request；浮点及指数 token 不取整、不转字符串 |
| A39 | lease 与 entry 一致性 | Core、Next、语言仓 hosted 测试 | 版本只接收规范正十进制字符串且不超过有符号 64 位上限；entry 拒控制字符、冒号、反斜杠、绝对路径及空、点、双点路径段，按 UTF-8 字节计长 |
| A40 | 项目快照租约 | Next hosted 单测与 A33 | Android 输入最多 32 MiB、4096 个普通文件、64 层路径及 240 UTF-8 路径字节，SDK 资源独立计量，OHOS 限额不变；捕获未保存编辑和相对依赖，禁止原工作区路径泄漏；编辑、刷新、取消及清理不能改动活动快照；实际进程与流清理后释放 |
| A41 | 只可搜索祖先目录 | 语言仓 hosted 测试与 A33 | 非 root 身份经过 0111 祖先目录读取合法最终文件；路径越界、符号链接及最终所有权错误仍拒绝 |
| A42 | canonical 字符串字节 | Core hosted 单测 | 执行四个规范向量，核对字节、长度、十六进制和摘要；补非法 UTF-8、孤立代理项、NUL 与解码后重复键拒收 |
| A43 | queryModes 动作约束 | Core hosted 单测 | query 必填非空唯一 statement/script 列表；其他动作禁止该字段；请求 mode 必须已声明 |
| A44 | 编译 ABI 与语义 NUL | Core、Next、语言仓 hosted 测试 | lease ABI 与驱动编译 ABI 不同则接受前拒绝；语义 entry/argv 中转义 NUL 先 accepted 再 bad_request |
| A45 | Opaque ASCII token parity | Core, Next and owner hosted tests | Apply section 9 vectors to decoded engine, Archive.id and artifact.id; require exact fullmatch, identity lookup and unchanged SQL membership/path/schema rules |
| A46 | Lease packageName syntax and stages | Core, Next and owner hosted tests | Apply section 10 vectors. Require decoded fullmatch and 3..223 UTF-8 bytes. Assert request syntax, catalog/identity checks, event correlation and semantic failures separately |
| A47 | JSON product applicability and retained surfaces | JSON owner hosted selector, package, parity and installed-runtime tests | Apply section 11 vectors. Bind actual API/process/installed ABI to legacy/shared selection, preserve normal split/AAB outputs and same-ABI shared bytes, forbid fallback, and retain each surface's behavior; inherited Core surface replacement requires a separate explicit owner design and implementation receipt |

测试不得依赖本机执行，全部在 workflow 内跑。

## 6. 能力取值表

两列只写现有本机能力，证据在 `research/capability-matrix.md` 第 2 节。
Android 跨应用列另立，没有真实 PIE 驱动时一律为空。

| 仓库 | Android 本机 | OHOS 本机 | Android 跨应用 | 不得声明 |
| --- | --- | --- | --- | --- |
| java | compile(javac)、run | compile、run | 空。legacy `analyze` 仅 probe | 用户可见的 analyze |
| cpp | compile(clang)、run | compile(clang)、run | 空 | analyze（未找到实现） |
| dart | compile(kernel)、run(source 与 `.dill`)、analyze、format | run(portable source)、analyze、format | 空 | OHOS compile、OHOS `.dill` run、raw `dartvm` 接子命令 |
| go | run(interpreter)、analyze、format | run(interpreter)、analyze、format | 空 | compile（两平台） |
| rust | run(miri)、analyze | run(miri)、analyze | 空 | compile、`rustc`、`cargo` |
| python | run(micropython)、analyze | run(micropython)、analyze | 空 | CLI（除非新写 PIE 驱动并通过门禁） |
| sql | query、script | query、script | 空 | CLI |
| json | format、validate | format、validate | 空 | run |
| note | preview | preview | 空 | compile |
| web | preview(server) | preview(server) | 空 | compile |
| lua | compile(`lua_dump`)→`.luac`、run(source 与 bytecode) | 同 Android | 空 | 从 `.luac` 推断出的额外能力；v1 接 JS/MJS/TS/sh |

`engine` 填真实值（clang / javac / kernel / interpreter / miri / micropython / nginx / lua-vm），
不允许只写 `compile`。

Android 跨应用动作上线需要三件事同时成立：真实 PIE 驱动、S7 的真实运行、对应门禁通过。
`research/android-toolchain-contract.md` 里的可行性研判（C++ `dlopen` 只读执行、Rust/Python 包装候选）是预研，不是支持。

### 6.1 Java legacy `analyze`

`compileAndRun` 里 `action === 'analyze'` 直接回一条 `done`（文本「能力探测完成」，退出码 0）返回，
不读源码、不编译、不分析。它只证明接收端存在，不进用户可见动作列表，也不作为分析能力声明。

### 6.2 两平台同一份文档

字段名只来自 `design.md` 第 3 节。本文件只约束行为：

- 两份产物写完全相同的规范化内容，同一个 `revision`，逐字节相同。
- 客户端只投影 `platforms.<当前平台>`，不合并、不取并集。
- 文档任一处非法即整份拒收，不降级取已知子集（A22）。
- 拒收后按能力未知处理：不推断 compile/run，不回退在线（A17）。

## 7. 本轮同步记录

改动只落在 `implement.md` 与 `research/capability-matrix.md`。

- 四个未决项按第 1 节 D1–D4 落定，旧版未决清单正文已删除。
- 新增 D1–D4 决策表，写清取值、依据章节与执行位置。
- 写明 D3 终帧规则、D2 单一权威状态、D4 单 APK 命名，均指向 `design.md` 对应章节。
- 补齐 `design.md` 已有而旧版漏掉的机制：信任与租约、安装事务、请求 schema、
  JSONL 事件语法、分类产物、命令注册表与 PATH、supervisor 停止协议、预览会话归属、
  OHOS wire 增量、认证、转发 ZIP 与产物授权、同一 run 溯源。
- 删除未落地形状的占位措辞。Core 提交 SHA、Dart 调用符号名、驱动参数形状由各 owner 在 PR 全绿后写进 receipt，本文件不复述。
- A17–A24 按最新设计改写，新增 A27–A36 覆盖 PIE 分类、16 KiB、PATH、身份、协商、预览、双 APK 门禁、溯源与签名。
- Lua 结论保留并加强：compile 走无执行 `lua_dump`，v1 只接 Lua。
- 文本上限与对齐数值分开写：D1 用 Android 64 KiB 文本上限与 OHOS 4 KiB，A28 用 Android 16 KiB 装载对齐。
- 补 wire 终态说明：`resultJson` 是新增规范 JSON 字符串（`status`/`exitCode`/`confirmedStop`/`reason`/`outputTruncated`），`exitCode` 参数保留给旧解码器，两者必须一致。
- 明确 `capabilitiesDigest` 名称和标量类型，并把 `busy` 加入原因词表。

## 8. 证据边界

- 源码位置来自 `E:/MyNewProjects/QFLIProjects/` 下各 canonical clone 的当前工作区。
- 未验证任何 SHA，含 Go `6a516cc` 与 Lua `5c16307`。
- 未跑 CI。第 5 节是测试设计，不是测试结果。
- Core 的提交 SHA、Dart 调用符号名、驱动参数最终形状由各 owner 在 PR 全绿后写进 receipt。
- 未实测双 APK 跨目录执行、OHOS 调用方身份、受控产物授权生命周期。这些是显式门禁，不是已完成项。

## 9. Amendment 4 execution and acceptance vectors

The normative token rule is in `design.md` section 3, with archive and artifact
uses in sections 4.1 and 7. This section specifies follow-up work, not a passing
implementation or an additional grammar. Review evidence is in
`research/amendment4-review-receipt.md`.

Execution order:

1. Root reviews and publishes the amendment-4 documentation commit, then sends
   its immutable contract receipt to Core, Next, SQL and all language owners.
2. Core coordinates the Dart artifact validator at
   `lib/interop/toolchain_protocol.dart:15,252` and the OHOS validator at
   `interop/ohos/receiver/v1/payload_grants.ets:108`. Those narrower artifact-ID
   checks must follow the adopted fullmatch rule. Dart engine validation at
   `lib/interop/interop_capabilities.dart:423` and OHOS engine validation at
   `interop/ohos/receiver/v1/capability_codec.ets:68` already use visible ASCII.
   These locations describe source candidate
   `009fbc3c23860780f9383a4c994fa95b3334b6b8`, not green validation.
3. Next applies the same rule when implementing `Archive.id` and exact archive
   references. The reviewed Core source has no Archive.id parser. Do not infer
   a shared parser or completed asset installation from the engine validators.
4. Owners run A45 in GitHub Actions for each implemented boundary. Preserve
   exact identity lookup, SQL advertised-engine membership, independent path
   validation, closed object shapes and existing canonical JSON escaping.
5. Root records actual PR/source SHA, run ID and job conclusions before any
   implementation acceptance. No hosted result is supplied by this amendment.

A45 vectors apply to all three fields in otherwise valid enclosing documents:

| Decoded token or operation | Required result |
| --- | --- |
| Every individual character U+0021..U+007E, including `!`, `~`, `/`, `\`, `:` and `"` | Accept lexically; no alphanumeric-leading rule |
| 64 visible-ASCII characters, including 64 quotes or backslashes | Accept lexically; escaped wire size does not change token length |
| JSON `"!"` and `"\u0021"`; JSON `"/"`, `"\/"` and `"\u002f"` | Decode to the same exact identity; use unchanged canonical escaping |
| 64 decoded characters spelled with JSON Unicode escapes | Accept lexically after decoding; count decoded characters |
| Empty string, ASCII space, leading/trailing space, or embedded space | Reject |
| Any U+0000..U+001F control, including decoded NUL, tab, CR, LF and a trailing LF | Reject the complete token; prefix matching is insufficient |
| DEL U+007F, U+0080, `é`, `中` or any other non-ASCII character | Reject |
| 65 visible-ASCII characters, literal or escape-spelled | Reject after decoding |
| Null, number, boolean, array or object instead of a token string | Reject under the unchanged enclosing schema |
| `A` versus `a`; `/` versus `%2F`; punctuation-bearing archive references | Keep distinct exact identities; no case folding or percent/path decoding |
| Repeated decoded identity where uniqueness is required | Reject; alternate JSON escape spelling does not create a new identity |
| `../x`, `/`, `\` or `:` in an ID versus in a separately constrained path | Accept the ID lexically; retain all existing path checks and never interpret the ID as a path, URI or shell expression |
| SQL engine token is lexically valid but not currently advertised | Reject query selection under the existing action-specific membership checks |
| Unknown object key, command name, version or type token outside its named grammar | Preserve existing rejection; A45 changes no other vocabulary |

The signature-member classifier was accepted separately at
`3ae0f5b7648df0f3585cbdbb6fb2243b135383d2`; that acceptance remains in force.
The HTTP preview proof, preserved-binary acquisition and canonical ZIP/payload
inventory adapter remain unadopted separate proposals. Amendment 4 adopts none
of those proposals, adds no fields and changes no schema shape, protocol version,
runtime gate or signing requirement.

## 10. Amendment 5 execution and acceptance vectors

The normative package grammar is in `design.md` §6.3. Review evidence is in
`research/amendment5-review-receipt.md`; the reviewed source is the proposal
commit `7e6dacc838b65684c2ccd0f4798c0a7558431b9f` and its draft blob
`b5b1e9b17f6ff60d460edea6b973b03b731ac970`. This section specifies follow-up
work, not a passing implementation or a second grammar.

Execution order:

1. Root commits this amendment. That commit is the receipt sent to Core, Next,
   Web and other Android driver owners.
2. Core adds the 223-byte ceiling beside the existing segment grammar in
   `lib/interop/toolchain_protocol.dart:12–14`. Closed lease validation keeps
   catalog membership out of scope.
3. Next keeps its prelaunch catalog/host rejection and installed-package identity
   checks. The explicit ceiling covers names reaching the lease boundary, not
   catalog admission.
4. Owners run A46 in GitHub Actions at each implemented boundary. Keep path,
   command, native-basename, type-token, version, session, digest and canonical
   escaping rules unchanged.
5. Root records actual PR/source SHA, run ID and job conclusions before any
   implementation acceptance. No hosted result is supplied by this amendment.

A46 vectors use otherwise valid request and lease envelopes. `repeat(x,n)`
denotes n concatenated copies when authoring fixtures.

| Decoded packageName or operation | Required result |
| --- | --- |
| `a.b` | Accept: 3-byte minimum |
| `A.B0_`, `com.Example_tool.V2`, `a.class` | Accept; preserve case; no keyword or DNS rule |
| Each of the eleven frozen extension IDs | Accept; retain exact catalog binding |
| `a.` + `repeat(a,220)` and `a.` + `repeat(a,221)` | Accept at exactly 222 and 223 bytes |
| `a.` + `repeat(a,222)` and `a.` + `repeat(a,254)` | Preaccept reject at 224 and 256 bytes; no truncation |
| JSON `"a.b"` versus `"\u0061\u002eb"` | Both decode to the same accepted 3-byte identity |
| 223-byte valid name spelled entirely with JSON Unicode escapes | Accept after decoding; escape spelling is not the limit |
| 224-byte valid-shaped name spelled with JSON Unicode escapes | Preaccept reject after decoding |
| Empty string, `a`, `ab`, `android`, `.a`, `a.`, `a..b`, `.`, `..` | Preaccept reject: not two nonempty letter-leading segments |
| `1a.b`, `_a.b`, `a.1b`, `a._b`, `a.$b` | Preaccept reject: invalid segment start |
| `a.b-c`, `a.b+c`, `a/b`, `a\b`, `a:b`, `a."b` | Preaccept reject: punctuation outside the package grammar |
| Leading, trailing or embedded space; tab, CR, LF, CRLF, NUL or DEL anywhere | Preaccept reject the complete decoded value, including `a.b` plus LF |
| JSON escapes decoding to NUL, space, tab, CR/LF, slash or backslash in the package | Preaccept reject; escaped spelling cannot bypass validation |
| `é.b`, `a.中`, full-width letters or dot, U+2028/U+2029, supplementary Unicode | Preaccept reject non-ASCII regardless of UTF-8 length |
| Null, number, boolean, array, object or missing packageName | Preaccept reject under the unchanged closed lease |
| Duplicate lease packageName keys, including escape-equivalent key spelling | Preserve strict JSON preaccept rejection |
| `a.B` versus `a.b`; JSON literal versus equivalent escape spelling | Case variants stay distinct; decoded escape equivalents are identical |
| Syntactically valid name absent from Next's allowlist or equal to the host app | Grammar passes; Next rejects before package lookup and driver start |
| Syntactically valid name differing from returned installed facts or a changed snapshot | Grammar passes; identity/recheck fails; no launch or retarget |
| Generic driver request with a valid different package, e.g. SQL under a Web envelope | Accept and echo that exact lease; lexical validity alone authorizes no work |
| First `accepted` lease differing from the registered expected lease | Host/Core correlation failure with cleanup and no success |
| Later action or owner semantic failure | Correlated structured error after `accepted`; no new error code |
| 201..223-byte lease name versus release `testApk.applicationId` | Lease stage accepts; the unchanged 200-character test-record schema still rejects that record |

Keep the stages separate in fixtures. Do not install boundary-name APKs to test
the portable grammar. Amendment 5 adds no field, event, error code, schema
shape, protocol version, HTTP proof, acquisition path or ZIP adapter rule.

## 11. Amendment 6 execution and acceptance vectors

The normative JSON product rules are in `design.md` §2, §4.2 and §7. Exact
proposal commit `a5d582cb9934c854889e1ece2864e917d238c017` contains proposal
blob `aab7a9bd7db406686f4e5562be9a090ced1ac81f`. Review evidence and the
additional inherited-surface source distinction are recorded in
`research/amendment6-review-receipt.md`. This section defines follow-up work
and A47 requirements; it supplies no implemented selector, package integration,
runtime success or universal parity result. A1–A46 remain unchanged.

Execution order:

1. Root publishes the reviewed amendment. The containing publication commit is
   the immutable A6 receipt sent to JSON and the affected owners. Do not invent
   its own SHA in the draft. A5 remains the predecessor and retains authority
   outside the explicit A6 JSON product exception.
2. JSON records a per-surface inventory of existing admission, complete output,
   diagnostics, formatting/apply behavior, cancellation and stale-result rules.
   Separate Workbench/product Tools text limits, Run/check file-byte limits,
   and inherited Core editor Format/common JSON-card behavior. At accepted Core
   `97cad7ed134f6f9f3f1dae00a1a4a51586b4a524`, the latter two services have
   no explicit Workbench 2 Mi UTF-16 input or 4 Mi UTF-16 output caps. JSON
   leaves `codeFormatter` unset; its Tools grid supplies no `commonToolOverrides`.
   Retain those inherited surfaces. Before replacing either, record a separate explicit
   owner design resolving its admission/execution and preserving its existing
   behavior, then obtain reviewed implementation and hosted evidence. No new
   cap, fallback or common-card/entry-point removal is authorized.
3. JSON implements the product-local selector before action startup. Match
   platform API and actual process ABI/bitness to the installed product
   ABI/payload. Use one decision across Run/preview, terminal check/format,
   document manual validate/format and product Tools format. Keep inherited Core
   replacements subject to step 2. Device `Build.SUPPORTED_ABIS`, missing
   identity, payload failure and document size cannot select legacy. Shared
   errors remain shared results, with one execution and zero local retries.
4. JSON resolves the worker's narrower 2 MiB UTF-8 admission through a separate
   reviewed implementation before parity claims. Preserve the existing 2 Mi
   UTF-16 text, 2 MiB file-byte and 4 Mi UTF-16 output boundaries only where
   already enforced. Account for inherited surfaces separately. A common-domain
   parity pass cannot authorize a reduced accepted domain, partial output,
   changed apply behavior or a new worker envelope under this amendment.
5. JSON integrates approved shared staging into ordinary ARM64/x86_64 product
   outputs and retains the ARMv7 split, all three AAB ABIs and minSdk 24. Review
   selected-ABI comparator/fixture work against each normal split and
   device-targeted installed APK set from the real AAB. Bind the full worker,
   runtime/dependency members, common assets and installed native directory to
   the matching extension ABI and pinned stage with exact sizes/hashes. Keep
   the extension's complete universal two-ABI inventory and cardinality.
6. JSON runs A47 on GitHub-hosted runners. Source-level selector/comparator
   fixtures may precede device coverage but are not runtime proof. Runtime
   receipts identify actual API, process ABI/bitness, installed package/output
   set, native directory, selected route and page size. Do not infer ARM64 or
   ARMv7 execution from x86_64 execution or compilation. Existing extension
   Next-UID/API 29/actual 16 KiB runtime gates remain independent.
7. Root records actual implementation PR/source SHAs, producer/comparator/fixture
   revisions, per-surface owner decisions, package/member hashes, run IDs and
   job conclusions before accepting integrated support or parity. The accepted
   Core pin remains unchanged; this documentation supplies no runtime pin,
   provenance, harness, signing or release acceptance.

A47 vectors cover the selected product route and the retained surface inventory:

| Product environment, surface or operation | Required result |
| --- | --- |
| API 24 and API 28, each already supported compatible product ABI | Select `legacy-product` before execution; retain manual validate/format, Run/preview, terminal and product Tools behavior |
| API 29+, actual 32-bit ARMv7 product process on a compatible ARM64 device | Select `legacy-product`; device ARM64 support cannot select shared |
| API 29+, actual ARM64 or x86_64 product process | Select `shared-product`; match installed ABI/payload and require same-ABI worker/runtime bytes |
| Unknown process identity or mismatch with installed product ABI/payload | Explicit failure before execution; no legacy choice from missing identity |
| Shared-supported product with missing, corrupt, incompatible or unaccepted payload | Package/integration failure; no app-local retry or shared-support claim |
| Shared startup error, invalid input, timeout, cancellation or runtime failure | Preserve the shared outcome; one action execution and zero legacy retries |
| Route comparison across Run/preview, terminal check/format, document manual validate/format and product Tools format | Same pre-execution applicability decision; incremental editing stays app-local and inherited Core replacements remain owner-gated |
| Ordinary ARMv7, ARM64 and x86_64 APKs plus the real three-ABI AAB | Retain every output, minSdk and entry point; ARMv7 follows explicit legacy applicability and supported 64-bit outputs contain verified shared payload |
| Selected-ABI normal split and device-targeted installed AAB APK set | Exact full worker/runtime/dependency sizes/hashes equal matching extension ABI and stage; include common assets, actual installed ABI/native directory and route |
| Only a universal comparison APK, AAB filename or `base/lib` listing | Insufficient normal-product or installed-route evidence |
| Workbench/product Tools text boundary, Run/check file-byte boundary and bounded product formatted output | Preserve each actual enforcing surface's 2 Mi UTF-16, 2 MiB bytes or 4 Mi UTF-16 boundary; never generalize units or caps |
| Inherited Core editor Format and common JSON card | Retain existing behavior and entry points; no explicit Workbench input/output caps may be silently added, no common card may be removed, and replacement/parity claims require the separate explicit owner design and reviewed hosted implementation receipt |
| Multibyte input accepted by a prior text surface but above 2 MiB UTF-8 | Preserve that surface's admission; current adapter refusal remains a parity gap, never a new accepted limit or size-based legacy route |
| Corpus over only a declared common admission domain | Compare outcomes, then separately prove retained surface boundaries/refusals; common-domain success alone cannot establish product parity |
| Duplicates, numbers, Unicode/surrogates, pointers, exact diagnostics/UTF-16 positions, depth/nodes and formatting | Compare against each surface's actual existing implementation; do not equate inherited Core services with Workbench semantics |
| Complete formatted output, user-approved apply, cancellation and stale edits | No partial output or automatic source mutation; preserve the surface's apply contract, owned cancellation and stale-result rejection |
| Source selector/comparator fixtures or successful compilation without target runtime records | Source evidence only; no inferred ARM64/ARMv7 execution or integrated-runtime success |
| Extension availability and cross-app execution | Universal two-ABI/API 29+ package and existing Next-UID/actual-16-KiB gates remain; no legacy cross-app profile |

Amendment 6 changes JSON Android product applicability and adds the retained
surface/package acceptance gates only. It adds no public field, event, error,
capability, schema or transport change and approves no Core upgrade, runtime
acquisition, link inputs, HTTP proof, ZIP adapter, provenance or release rule.
