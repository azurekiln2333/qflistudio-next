# 主应用联动全部语言应用：跨应用编译和运行

用户 2026-12-02 批准。各主 agent 直接执行，不用再问用户。

## 目标

用户在主应用 QFLIStudio 打开任一语言的项目，点运行。主应用调用这门语言的工具链编译、运行，输出显示在主应用的终端里。在 Android 上，主应用的终端还能直接执行这些工具链的命令。

现状：

- 只有 java 走通了 OHOS 联动，见任务 `11-01-ohos-app-interop`，协议 `qfli-interop/1`。
- Android 没有联动。

范围：

- 语言仓库共 11 个：cpp、dart、go、java、json、lua、note、python、rust、sql、web。
- next（主应用）和 core（共享包）。

## 1. Android：工具链扩展包

参照 MT 管理器的终端扩展包和 Termux 插件。用户装好扩展包，主应用就能调用。扩展包在桌面上没有图标。

### 1.1 扩展包

- 每个语言仓库额外产出一个扩展包 APK。包名 `com.azurekiln.qfli.<名字>.toolchain`。`<名字>` 取 product-rollout prd 2.4 表中 bundleName 的末段，例如 pyflow、script。
- 扩展包是纯 Android 模块，不带 Flutter。它只装工具链。
- 桌面上不显示图标：
  - 不声明 MAIN/LAUNCHER activity。
  - 不申请任何权限。Android 10 起，没有启动 activity 但申请了权限的应用会显示一个"应用详情"图标。
  - 检查合并后的清单。依赖带进来的权限用 `tools:node="remove"` 删除。
- 可执行文件改名为 `lib<命令>.so`，放进 `jniLibs`。Gradle 设 `packaging.jniLibs.useLegacyPackaging = true`，让系统安装时把它们解压到 nativeLibraryDir。Android 10 起应用数据目录里的文件不能执行，所以可执行文件只能放在这里。
- 标准库、运行库等数据文件放 assets。
- ABI：arm64-v8a 和 x86_64。.so 按 16 KB 页对齐。
- 在 `<meta-data>` 里声明这些内容：协议版本、语言、工具链版本、支持的动作、命令表（命令名对应 .so 文件名，例如 `javac` 对应 `libjavac.so`）、assets 版本。字段名在 design.md 里定。
- 工具链和语言应用在 Android 上用的是同一套。
- 语言应用本身保留，照常有图标、课程和编辑器。

### 1.2 主应用

- 在清单 `<queries>` 里列出 11 个扩展包名。这是 Android 11 起的包可见性要求。
- 用 PackageManager 找到扩展包，读出 nativeLibraryDir 和 meta-data。
- release 构建只接受和主应用签名证书相同的扩展包。中央签名仓用同一把密钥签主应用和扩展包。证书不同就拒绝调用，并提示用户安装官方扩展包。debug 构建的规则在 design.md 里定。
- 第一次使用扩展包，或扩展包版本变了：把它的 assets 解压到主应用的私有目录。
- 用 ProcessBuilder 直接执行 nativeLibraryDir 里的文件。进程以主应用身份运行，工作目录是项目目录。stdin、stdout、stderr 接到主应用终端。取消时结束整个进程树。
- 主应用终端的 PATH 加入已安装扩展包的命令。用户可以在终端里直接执行 `javac`、`python`、`clang` 等命令。
- 项目语言对应的扩展包没装时，运行按钮显示安装提示和 GitHub Releases 下载链接。

## 2. OHOS：沿用 qfli-interop/1

OHOS 不允许一个应用执行另一个应用的文件。所以 OHOS 沿用 `11-01-ohos-app-interop` 的 Want 方案：主应用发出请求，语言应用用自己的工具链编译运行，再把结果发回主应用。

- 把 java 的做法推广到另外 10 个语言应用。共享接收端放在 core，每个语言应用接入。
- 主应用的接收方白名单补全 11 个 bundleName（见 product-rollout prd 2.4）。
- 语言应用没装时，主应用提示安装。

## 3. 每个语言应用声明自己的能力

每个仓库按实际工具链声明动作。参考：

| 仓库 | 动作 |
|---|---|
| cpp、go、rust、java、dart | compile、run |
| python、lua | run |
| sql | 执行查询 |
| json | 校验、格式化 |
| note、web | 按仓库现有能力定，例如预览 |

Android 扩展包的 meta-data 和 OHOS 的能力应答里声明的内容要相同。

## 4. 分工

| 仓库 | 工作区 | 负责 |
|---|---|---|
| next | w6D | 牵头。先写 `design.md`（扩展包契约、签名规则、assets 解压、PATH、OHOS 协议补充）和 `implement.md`。提交后在 design.md 顶部写"契约冻结"，再用 herdr 通知其他主 agent。然后做主应用这一侧。 |
| core | w6A | 共享代码：OHOS 接收端、能力声明模型、Dart 侧调用 API。 |
| 11 个语言仓库 | 见 product-rollout prd 2.4 | 扩展包模块和 CI 产物、OHOS 接收端接入、能力声明。契约冻结后再开工。冻结之前可以先调研本语言工具链在 Android 上怎么打包。 |
| qflistudio-release | w82 | 把扩展包加进 apps.json 和签名流程。收到 next 通知后再做。 |

每个语言仓库在 `.github/release-artifacts.json` 里加一项 `androidToolchain`，格式和 `android` 一项相同。

## 5. 验收

- Android 端到端：GitHub Actions 起 x86_64 Android 模拟器，装主应用和扩展包，编译并运行 hello world，检查输出。每个有 compile 或 run 动作的语言仓库至少跑一个用例。
- 扩展包没有桌面图标：CI 用 `aapt2 dump badging` 检查，结果里没有 `launchable-activity`，也没有 `uses-permission`。
- 签名一致：用中央签名仓的产物检查主应用和扩展包的证书相同。
- OHOS：协议编解码和路径校验的单元测试在 CI 通过。汇报里列出需要用户在真机上验证的项目。
- 规则同 product-rollout：改代码走 PR，CI 全绿后合入，只保留 main，提交不加署名，本机不构建。

## 6. 汇报

每个主 agent 在自己的 pane 和本仓库 Trellis 任务里汇报：扩展包包名、artifact 名、提交 SHA、run ID 和 job 结论。
