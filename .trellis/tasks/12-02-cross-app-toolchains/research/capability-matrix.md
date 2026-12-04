# 11 仓库真实能力矩阵（Android / OHOS）

任务：`.trellis/tasks/12-02-cross-app-toolchains/`。
用途：给 root 定共同能力模型。冻结前的事实底稿。
写入范围：仅本文件。未实现、未跑 Git、未构建/测试/分析、未下载、未派发子代理。

审计基线：`E:/MyNewProjects/QFLIProjects/` 下 11 个 canonical clone 的当前工作区。
证据级别：源码级。没有任何一条来自真机运行。

## 0. 读法（先看这一节）

本表用两列分开两种完全不同的能力，混在一起就是冻结事故的根源：

- **本机执行（in-app）**：语言应用自己进程内能做什么。MethodChannel、FFI、napi、纯 Dart 都算。
- **跨应用（qfli-interop/1）**：能作为 Studio 的 Want 接收端，替 Studio 编译运行。

状态标记，只有这四种：

| 标记 | 含义 |
| --- | --- |
| `proven` | 源码能证明该路径存在。不等于已验证可用 |
| `declared` | 仅 owner 口头声明，源码未找到对应实现 |
| `absent` | 源码证明不存在 |
| `unknown` | 无证据。**不得写成 supported** |

铁律：`unknown` 与 `absent` 都不能进"支持"集合。`declared` 只能进设计讨论，不能进冻结契约。

## 1. 跨应用列（决定性事实）

**11 个仓库里只有 java 有 OHOS 跨应用接收端。**

逐个核对 `ohos/entry/src/main/ets/interop/InteropReceiver.ets`、
`InteropAbility.ets`、`ohos/entry/src/main/module.json5` 的 `InteropAbility` 条目：

| 仓库 | InteropReceiver | InteropAbility | module.json5 导出 | 结论 |
| --- | --- | --- | --- | --- |
| java | 有 | 有 | 有 | `proven` |
| 其余 10 个 | 无 | 无 | 无 | `absent` |

因此 OHOS 跨应用执行能力当前集合是：`java = {compile, run}`，其他 10 个为空集。
`analyze` 只是 legacy payload-free probe：`compileAndRun` 收到 `action==='analyze'` 就直接回一条 `done`，
不读源码、不编译、不分析。它只用于探测接收端是否存活，
不是执行能力，不进用户可见动作集合，也不进能力文档的 `actions`。

**Studio 侧已有不一致**：`ALLOWED_RECEIVERS` 列了 3 项
（`com.azurekiln.qfli.java`、`.cpp`、`.pyflow`，`StudioInterop.ets:52-56`），
但 cpp 与 pyflow 仓库没有导出 `InteropAbility`。
今天实际表现是探测拿到 16000001 并报"未安装"（`StudioInterop.ets:442-490`），结果安全但名单是错的。
core 的 `InteropTargets.all` 同样只有 java/cpp/python 三项（`interop_targets.dart:71`）。

## 2. 本机执行能力矩阵

### 2.1 Android

| 仓库 | compile | run | analyze | 其它 | 证据 | 状态 |
| --- | --- | --- | --- | --- | --- | --- |
| cpp | 是（clang） | 是 | 未找到 | — | `lib/clang_runner.dart:22-25`；`android/.../NativeCompilerBridge.kt:26` 通道 `qfli_forge/native` | `proven` |
| dart | 是（Kernel） | 是（官方 SDK：source 与 `.dill`） | 是（离线扫描） | format | `lib/native_dart_toolchain.dart:18-22`、`:79-99` `--snapshot-kind=kernel` | `proven` |
| go | **否** | 是（解释执行） | 是 | format | `lib/go_platform.dart:13-18` android→`embeddedInterpreter`；`native_go_bridge_ffi.dart:78` `QfliGoRun`；`native/go_runtime/README.md:1,10` vendored Yaegi | `proven` |
| java | 是（javac，主 UID 子进程） | 是 | 仅 payload-free probe，不是用户分析 | — | `android/.../JdkRuntime.kt:14,73-75` | `proven` |
| json | 否 | 否 | 是 | format/minify/sort/get | `lib/json/json_runner.dart:12,38,83` | `proven` |
| lua | 是（`lua_dump`→`.luac`，不执行） | 是（source + `.luac`） | 是 | compile(lua_dump), run, analyze | `native/src/qfli_lua.c:746-782` `compile_file()`；`:776` `qfli_lua_compile`；`lib/lua_toolchain.dart:236-239`；`lib/lua_runner.dart:71` | `proven` |
| note | 否 | 否 | 否 | 预览/大纲/统计/表格/HTML | `lib/workspace/markdown_tools.dart:1-16` | `proven` |
| python | 否 | 是（嵌入式 MicroPython） | 是 | — | `lib/python_native_library.dart:11-12`；`lib/python_terminal.dart:1-45` | `proven` |
| rust | **否** | 是（Miri） | 是 | — | `lib/rust_runner.dart:52-70`；`lib/native_miri_analyzer.dart:51` | `proven` |
| sql | 否 | 否 | 是 | 项目引擎 query/script（FFI，非 CLI） | `lib/sql_runner.dart:26-28` `SqlProgramEngine`；`:99` `executeScript`；`lib/mysql_database.dart:58` | `proven` |
| web | 否 | 否 | 是 | 预览（nginx 或 Dart 中间件） | `lib/services/web_runtime.dart:12-24` | `proven` |

### 2.2 OHOS

| 仓库 | compile | run | analyze | 其它 | 证据 | 状态 |
| --- | --- | --- | --- | --- | --- | --- |
| cpp | 是（clang） | 是 | 未找到 | — | `ohos/.../cpp/qfli_ohos_runner.cpp:9,21` fork/exec clang | `proven` |
| dart | **否** | 是（便携解释器，仅 source） | 是 | format | `native_dart_toolchain.dart:18-22` 不含 ohos；`dart_runner.dart:358-374` 回退 `startPortableDart` | `proven` |
| go | **否** | 是（解释执行） | 是 | format | `lib/go_platform.dart:15` ohos→`embeddedInterpreter`；`lib/native_go_analysis_ffi.dart:25-26`；`ohos/entry/libs/{arm64-v8a,x86_64}/libqfli_go_runtime.so` | `proven` |
| java | 是 | 是 | 仅 payload-free probe（`analyze` 立即回 `done`，不读源码、不编译、不分析） | — | `InteropReceiver.ets`；`compileAndRun` 中 `action==='analyze'` 时 `emit(...,'done','能力探测完成',0)` 直接返回 | `proven` |
| json | 否 | 否 | 是 | format/minify/sort/get | 纯 Dart，无平台分支 | `proven` |
| lua | 是（`lua_dump`→`.luac`，不执行） | 是（source + `.luac`） | 是 | compile(lua_dump), run, analyze | `native/src/qfli_lua.c:746-782`、`:776` `qfli_lua_compile`；`lib/lua_toolchain.dart:236-239`；`lib/lua_runner.dart:71`；`ohos/entry/src/main/cpp/CMakeLists.txt:4-7` | `proven` |
| note | 否 | 否 | 否 | 预览/大纲/统计/表格/HTML | 同上，纯 Flutter | `proven` |
| python | 否 | 是（嵌入式 MicroPython） | 是 | — | `python_native_library.dart:11-12`；`.github/workflows/native-ohos.yml:90` | `proven` |
| rust | **否** | 是（Miri） | 是 | — | `rust_runner.dart:52-55` 强制 embedded；`native_miri_assets.dart:47-48` ohos target | `proven` |
| sql | 否 | 否 | 是 | 项目引擎 query/script（FFI，非 CLI） | `lib/main.dart:49` ohos nativeStartup；`ohos/.../cpp/qfli_sql_napi.cpp:571` | `proven` |
| web | 否 | 否 | 是 | 预览（嵌入式 nginx 或 Dart WebDevServer） | `web_runtime.dart:50-60`；`nginx_host.dart:122` 通道 `qflistudio/nginx`；`ohos/.../ets/entryability/NginxBridge.ets` | `proven` |

## 3. 与 owner 声明的对照

| 仓库 | owner 声明 | 源码是否支持该声明 | 差异 |
| --- | --- | --- | --- |
| rust | run=Miri，analyze，无 native compile | 是 | 无。两平台都强制 embedded（`rust_runner.dart:52-55`） |
| dart | Android 官方 SDK：source 与 `.dill` 运行 + Kernel 编译；OHOS 仅 portable source run | 是 | 无。OHOS 无 Kernel；raw `dartvm` 不接受子命令 |
| python | JNI 缺 CLI | 是 | `python_terminal.dart` 明确拒绝 `-m`、`-c`、额外操作数，无 `sys.argv` 契约 |
| web | 预览含 bridge | 是 | Android 走 `nginxPath`，OHOS 走 `EmbeddedNginxHost`，`auto` 可降级到 Dart `WebDevServer` |
| json | format/validate | 是 | 纯 Dart，两平台同源 |
| sql | query | 是 | 结构化项目引擎 query/script，两平台均为 FFI/napi，不是 CLI；Android `sqlab`、OHOS `sql` 身份不动 |
| note | preview | 是 | 另有大纲、统计、表格对齐、HTML 复制 |
| cpp | 无单独声明 | — | 源码证明两平台都有 clang 编译运行，**但只是本机，不是跨应用** |
| go | `6a516cc` interpreted run only | 是 | 移动端只有解释执行，**没有 compile**。桌面才用官方 SDK |
| java | Android 官方 SDK（javac）+ 主 UID 子进程；无 Analyze | 是 | OHOS 有跨应用接收端；Android 无跨应用 |
| lua | 无单独声明 | — | 源码证明两平台都有 run 与 compile（`lua_dump`），本机；v1 只接 Lua |

没有一条 owner 声明被源码推翻。但也没有一条能证明跨应用可用——除 java。

## 4. 对共同模型的直接影响

### 4.1 能力不能只写动作名

同一个 `compile` 在不同平台指不同东西：

- cpp：clang 编译（两平台本机）
- dart：Android 是 Kernel 编译，OHOS 没有
- java：javac（两平台本机，OHOS 还有跨应用）
- go：**没有 compile**。移动端只有解释执行，桌面才用官方 SDK
- rust：**没有 compile**

所以能力项不能只写动作名。`design.md` 第 3 节把一项动作写成 ActionDescriptor，
必填 `action`、`languages`、`engine`、`mode`、`inputs`、`outputs`，
按动作再带 `acceptedExtensions`、`stdinPolicy`、`commands`、`queryModes`、`analysisLevel`。
`engine` 写实际值，由 owner 在 `toolchain/capabilities.json` 填（clang、javac、kernel、
miri、micropython、nginx、lua-vm 等）。`design.md` §3 示例用带版本的 token（`dart-3.13.5`），
只要满足 ASCII token 语法即可，本文件不固定字面值。
`mode` 取 design §3 的封闭枚举。不要用"compile"一个词概括不同平台的实现。

### 4.2 跨应用列与本机列必须显式分开

PRD 第 2 节说"把 java 的做法推广到另外 10 个语言应用"，第 3 节说"Android 扩展包的 meta-data 和 OHOS 的能力应答里声明的内容要相同"。

按源码，这条做不到：

- Android 扩展包是**主 UID 子进程执行**：`ProcessBuilder` 起的是主应用同 UID 的子进程，
  直接跑 `nativeLibraryDir` 里的文件。它是进程外执行，不是进程内 JNI 加载。
- OHOS 跨应用是**另一个应用执行**（Want），能力来自跨应用列。
- 两列在 10 个仓库上是空集对非空集。要求"两端声明相同"，等于要求 10 个仓库先做出接收端。
- **Java 的 Android 跨应用并未实现**：Android 侧只有主 UID 子进程执行自己的 JDK，
  没有"向另一个 app 发起编译"这回事。跨应用目前只有 OHOS java 一条路。

已定写法：两平台发布同一份规范化文档，`platforms` 下分 `android` 与 `ohos` 两个 profile。
共同模型只规定**字段结构、词汇与拒收规则**，不规定两个 profile 取值相同。
PRD 第 3 节"两端声明相同"因此成立，同时不要求 Dart 在 OHOS 上伪造 compile。
字段名与 profile 子键见 `design.md` 第 3 节，见本文件 4.6。

### 4.3 Android 打包前置条件已有差距

PRD 要求扩展包 `jniLibs.useLegacyPackaging = true`。
有 Android 模块的 10 个仓库中，5 个已满足（java、cpp、web、sql、dart），
5 个未满足（lua、go、python、json、note）。

| 仓库 | useLegacyPackaging | externalNativeBuild | android applicationId |
| --- | --- | --- | --- |
| java | 是（`android/app/build.gradle.kts:42`） | 否 | `com.azurekiln.qfli.jvmx` |
| cpp | 是（`:20-21`） | 否 | 仓库无 `release-artifacts.json`，未核 |
| lua | **否** | 是 | `com.azurekiln.qfli.script` |
| go | **否** | 否（.so 直放 jniLibs） | `com.azurekiln.qfli.goshift` |
| web | 是 | 是 | `com.azurekiln.qfli.webforge` |
| python | **否** | 是 | `com.azurekiln.qfli.pyflow` |
| sql | 是 | 否 | `com.azurekiln.qfli.sqlab` |
| dart | 是 | 否 | `com.azurekiln.qfli.dartwing` |
| json | **否** | 否 | `com.azurekiln.qfli.json` |
| note | **否** | 否 | `com.azurekiln.qfli.note` |

Android applicationId 与 product-rollout 2.4 的 OHOS bundleName 末段有 5 处不同：
`dartwing` vs `dart`、`goshift` vs `go`、`rustcore` vs `rust`、`sqlab` vs `sql`、`webforge` vs `web`。
扩展包包名按 PRD 取 bundleName 末段，因此不能照搬现有 Android applicationId。

扩展包模块若从零新建，不受此影响。但"工具链和语言应用在 Android 上用的是同一套"这条要求，
意味着 .so 的来源要复用现有构建，10 个仓库的打包配置得先对齐。

### 4.4 动作词汇（已定映射，不发明能力）

| 合同值 | 谁能声明 | 依据 |
| --- | --- | --- |
| `compile` + engine=`clang` | cpp（两平台） | 2.1/2.2 |
| `compile` + engine=`kernel` | dart（仅 Android） | 2.1 |
| `compile` + engine=`javac` | java（两平台） | 2.1/2.2 |
| ~~`compile` + engine=`go-build`~~ | **无仓库可声明** | 移动端只有解释执行，见 2.1/2.2 更正 |
| `run` + engine=`miri` | rust（两平台） | 2.1/2.2 |
| `run` + engine=`micropython` | python（两平台） | 2.1/2.2 |
| `run` + engine=`dart-vm` / `portable` | dart（Android / OHOS） | 2.1/2.2 |
| `compile` + engine=`lua_dump` | lua（两平台） | `native/src/qfli_lua.c:746-782`。`luaL_loadfilex` 只加载不执行，`lua_dump` 写 `.luac` |
| `run` + engine=`lua-vm` | lua（两平台，source 与 `.luac`） | 2.1/2.2；`lib/lua_runner.dart:71` |
| `analyze` | 有真实静态分析的仓库：dart、go、rust、python、lua | 2.1/2.2。**java 跨应用的 `analyze` 只是 payload-free probe**，不进用户可见动作。**cpp 未找到实现**，不得声明 |
| Lua v1 边界 | 只接 `.lua` / `.luac` | `.js`/`.mjs`/`.ts`/`.sh` 虽在本机支持（`lua_runner.dart:54-61`），不进 v1 动作集合 |
| `format` / `validate` | json（两平台） | 2.1/2.2 |
| `query` | sql（两平台） | 2.1/2.2 |
| `preview` + `mode=document-preview` | web、note（两平台） | 2.1/2.2、design §3.1、§10 |

`preview` 对 web 需要本地 HTTP 服务，对 note 是文档渲染。**不改动作名，不拆 `preview:server`**。
区别由三处字段承担：

- `mode` 固定 `document-preview`。
- `presentation`：Android web 是 `caller`（Next/Core 拥有桥、token、监听器与 teardown），
  OHOS 是 `receiver`（语言接收端拥有预览 UI 与资源）。
- `engine` 写实际引擎，例如 nginx 或 owner 的渲染器标识。

Android 的 `preview-ready.preview` 按 design §10 返回桥地址、实际端口和会话 URL。
Web 使用 Nginx，Note 使用直连桥。Note 驱动先交付已校验的 `html-document`。
Note 的产品标识是 `note`，预览请求使用 `markdown`，扩展名为 `.md` 或 `.markdown`。
Android 的 `presentation` 固定为 `caller`。OHOS 声明 `presentation=receiver`、`delivery=final`，
终帧只在用户关闭、超时、确认取消或接收端失败后发一次。

### 4.5 跨应用列目前全空，预研不算支持

把三列分开，避免把预研当成现有能力：

| 仓库 | Android 本机 | OHOS 本机 | Android 跨应用 |
| --- | --- | --- | --- |
| java | compile(javac), run | compile, run | 无（legacy analyze 仅 probe） |
| cpp | compile(clang), run | compile(clang), run | 空（无 PIE 驱动） |
| dart | compile(kernel), run(source+.dill), analyze, format | run(portable), analyze, format | 空（无 PIE 驱动） |
| go | run(interpreter), analyze, format | run(interpreter), analyze, format | **无**（解释器无 PIE） |
| rust | run(miri), analyze | run(miri), analyze | **无**（会话 API 无 PIE） |
| python | run(micropython), analyze | run(micropython), analyze | **无**（JNI 无 CLI） |
| sql | query, script | query, script | **无**（FFI 无 CLI） |
| json | format, validate | format, validate | 空（无 PIE 驱动） |
| note | preview | preview | 空（无 PIE 驱动） |
| web | preview(server) | preview(server) | 空（无 PIE 驱动） |
| lua | compile(lua_dump)→`.luac`, run(source+bytecode), analyze | compile(lua_dump)→`.luac`, run(source+bytecode), analyze | 空（无 PIE 驱动） |

预研可行性（`android-toolchain-contract.md` 里的 C++ `dlopen` 只读执行、
Rust/Python 包装候选）**不等于现有支持**。
任何 Android 跨应用动作上线前需：真实 PIE 驱动 + x86_64 云端实测 + S7 覆盖。

Lua 的 `compile` 是本机真实能力，不是从字节码推断：
`native/src/qfli_lua.c:746-782` 的 `compile_file()` 用 `luaL_loadfilex` 只加载不执行，
再用 `lua_dump()` 写字节码；导出 `qfli_lua_compile`（`:776`）与
`qfli_lua_compile_ex`（`:785`）；`lib/lua_toolchain.dart:236-239` 已接。
但 **v1 跨应用动作只接 Lua**：`.js` / `.mjs` / `.ts` / `.sh`
（`lib/lua_runner.dart:54-61`、`:74`、`:221`）不进动作集合。

### 4.6 两平台发布同一份能力文档

字段名、约束与拒绝规则**以 `design.md` 第 3 节为准**，本文件不另立字段名：

- 根字段：`schema: 1`、`protocol: qfli-toolchain/1`、`revision`、`language`、`languages`、
  `platforms`。`platforms` 只能含 `android` 与 `ohos` 两个键。
- 每个 profile 必填 `actions`、`commands`、`delivery`、`presentation`、`nestedPath`。
  `delivery` 取 `jsonl` / `final` / `none`，`presentation` 取 `caller` / `receiver`。
  未实现的 profile 用空 `actions`、空 `commands`、`delivery=none`、`nestedPath=false`。
- 规范化：拒重复键、浮点、NUL、非法 Unicode；UTF-8 输出；对象键按 Unicode 码点递归排序；
  去无意义空白；数组保序；摘录用小写十六进制。文档上限 16 KiB 规范化 UTF-8。
- schema 1 是封闭词表。未知字段、未知枚举、重复动作/命令、非法扩展名/引擎/mode 都**整份拒收**，
  不降级取已知子集。

各语言仓只维护 `toolchain/capabilities.json`，确定性生成两份资源：
Android `assets/qfli-toolchain/capabilities.json` 与 OHOS 接收端资源。
两份内容逐字节相同，同一个 `revision`，CI 比对并记录 SHA-256。
客户端只投影 `platforms.<当前平台>`，不合并、不取并集。

这样 PRD 第 3 节“两端声明相同”成立，同时各 profile 取值不同，
不需要为 Dart 伪造在 OHOS 上有 compile。

## 5. 未证实项清单（不得当 supported 用）

| 项 | 现状 | 需要什么才能升级 |
| --- | --- | --- |
| cpp OHOS clang 实际能否编译运行 | 源码有 fork/exec，无真机记录 | 真机或模拟器一次 compile+run 日志 |
| go OHOS `libqfli_go_runtime.so` 与脚本 ABI 对齐 | .so 在 `ohos/entry/libs/`，构建脚本生成 | CI 产物 SHA 与运行时加载记录 |
| rust Miri OHOS 资产是否随包 | `assets/miri` 只有 `.gitkeep`，资产由 CI 注入 | 打包后 `rawfile`/assets 清单 |
| python OHOS `libqfli_py.so` 是否随包 | 同上，jniLibs 为空，靠 CMake 构建 | 打包后 libs 清单 |
| web OHOS 嵌入式 nginx 是否随包 | `nginx_napi.cpp` + `prebuilt/` 已存在 | 打包后 so 清单与一次预览 |
| json / note Android 打包配置 | 本轮已核，两者均无 native 依赖 | 无需升级 |
| 任何仓库的 OHOS 跨应用 | 10 个均为 `absent` | 新增 `InteropAbility` + 接收端 |

## 6. 已决事项与执行边界

旧四项未决已定，连同同步落定的执行边界共 10 条。取值见 `implement.md` 第 1 节 D1–D4，语义见 `design.md`：

1. 能力模型：ActionDescriptor，不再讨论四元组或扁平集合。字段见 design §3。
2. 能力文档：两平台同一份规范化文档加两个 profile（4.6），不再讨论“分开写”。
3. PRD 第 3 节“两端相同”由 `platforms{android,ohos}` 满足，不改 PRD 文字。
4. `preview` 不拆动作名。`mode=document-preview`，靠 `presentation` 与 `engine` 区分（4.4）。
5. 事件文本上限：Android 单块切分为 ≤4096 UTF-8 字节，整条序列化 JSONL 帧含 LF ≤64 KiB，
   保留 ≤128 KiB。OHOS 单次终帧 `text` ≤4 KiB，OHOS `stdin` ≤4 KiB 是输入上限。
   块粒度、帧上限、输入上限三者不同义，不得互换。
6. 取消会话状态：接线，唯一权威状态是 Core 共享接收端的 generation/busy 表，不删除语义。
7. 预览终帧：OHOS 只在用户关闭、超时、确认取消或接收端失败后发一次。
8. 产物命名：每扩展一个 universal `arm64-v8a` 加 `x86_64` APK，名字见 design §13.1。
9. 未证实项（第 5 节）用 CI 实测矩阵判定，**不用 `verified: bool` 自述**。
   执行层只信实际跑通的用例，不信任声明。
10. Android 跨应用动作目前全空（4.5）。任何一项要上线，需真实 PIE 驱动、
    x86_64 云端实测、S7 覆盖三者同时成立。

## 7. 证据边界

- 全部结论来自源码阅读，没有一条来自运行。
- 未跑 Git、未构建、未测试、未分析、未下载、未安装。
- "本机执行"一列的 `proven` 只表示代码路径存在，不表示该路径在真机上成功过。
- Java 跨应用 `analyze` 是 payload-free probe，不是用户可用的静态分析
  （`InteropReceiver.ets` 的 `compileAndRun` 在 `action === 'analyze'` 时
  直接 `emit(..., 'done', '能力探测完成', 0)` 返回，不读源码、不编译）。
- Android 侧不存在"跨应用"实现：所有 Android 执行都是主 UID 子进程，
  不是向另一个 app 发请求，也不是进程内 JNI 加载。
- 10 个语言仓库的跨应用能力本轮未做任何实现，`absent` 是对当前工作区的判断。
- Android 打包配置对 json、note 已核实（无 native 依赖）。
- 能力矩阵不重复 design 的数值上限。帧上限 64 KiB、块粒度 4096 字节、保留 128 KiB、
  OHOS 终帧 4 KiB 与 OHOS `stdin` 4 KiB 见 `implement.md` 第 1 节 D1 与 `design.md` §4.2、§6.3、§11.2。
  Android 16 KiB 装载对齐另见 A28，不与以上文本数值混用。
- SQL 的“项目引擎”指 `SqlProgramEngine`（`lib/sql_runner.dart:26-28`），
  它封装 `query` 与 `executeScript`（`:99`），不是 `mysql`/`sqlite3` CLI。
- Go 的 `6a516cc` 为 owner 提供的仓库 revision；本轮未校验该 SHA 存在，
  仅引用其能力结论（移动端解释执行）。
- Dart 的 Android 能力 = 官方 SDK：source 运行、`.dill` 运行、`compile kernel`。
  OHOS = portable 解释器，仅 source 运行，没有 `.dill`，没有 Kernel 编译。
- raw `dartvm` 不能声称支持 `dart run` / `dart compile` 命令：
  `dart_runner.dart:19-20` 明确写“raw VM cannot accept CLI subcommands
  (`dartvm run x.dart` treats `run` as a script name)”。
  Android 侧 `native_dart_toolchain.dart:64-67`、`:79-81` 也写“Neither is a
  CLI subcommand handed to the VM on Android”，Kernel 走 `--snapshot-kind=kernel`
  而不是 `compile kernel` 子命令。
  终端要暴露 `dart run` / `dart compile kernel`，**必须有一个 adapter 层**
  把子命令翻译成 VM 参数，不能把子命令直接交给 `dartvm`。
