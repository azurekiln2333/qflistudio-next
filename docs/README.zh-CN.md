# QFLIStudioN

[English](../README.md) | 简体中文 | [繁體中文](README.zh-TW.md)

QFLIStudioN 是面向 Android、iOS、HarmonyOS、Windows、Linux 和 macOS 用户的代码编辑器与学习社区。应用提供教程、讨论、云端项目和在线终端。

## 截图

![浅色主题下的个人页](../docs/previews/profile-light.png)

更多预览：[深色主题下的个人页](../docs/previews/profile-dark.png)、[设置页](../docs/previews/settings-light.png)。预览使用演示数据。

## 功能

- **按语言新建项目。** 你可以选择 20 个模板之一，如 Python、Java、C++ 或 Markdown。编辑器会打开模板文件。项目名称可以重复，显示名称与文件夹名称分开保存。
- **代码编辑器。** 你可以在标签页中打开文件、折叠代码、查找和替换文本，也可以跳转到指定行。还可以格式化文件并查看代码缩略图。在设置中导入 TextMate 主题和 VS Code 配色文件。
- **运行和预览。** 通过本地服务器在浏览器中预览 HTML。电脑端通过本地工具链运行 Python、Dart、Java、C 和 C++。在 HarmonyOS 上安装 QFLIJVMX 后，点击执行按钮会将 Java 项目交给该应用。
- **两个终端。** 在本地沙箱中运行文件命令。登录后，可在隔离的在线沙箱中运行其他命令。
- **云端项目与 Git。** 云端项目会保存并同步到服务器。本地项目支持提交、分支、合并、推送、拉取和克隆仓库。
- **教程与讨论。** 阅读社区教程和讨论，搜索内容、点赞，并在树状评论中回复。你可以发布自己的帖子，最多添加五个标签。
- **工具。** 搜索五十多种工具，例如哈希、Base64、JSON、JWT 和子网计算器。收藏常用工具。
- **Agents。** 在一个面板中查看此设备、Herdr 终端窗格和已配对电脑上的 AI 会话。在设置中配对电脑，再打开编辑器里的 Agents 面板。

## 支持平台

Android、iOS、HarmonyOS、Windows、Linux 和 macOS。

从 [GitHub Releases](https://github.com/azurekiln2333/qflistudio-next/releases) 下载安装包。

## 快速上手

1. 从 GitHub Releases 下载并安装应用。
2. 打开 **主页**，点击 **新建项目**，再选择语言。
3. 编辑模板文件并点击 **保存**。在电脑上按 Ctrl+S 或 Cmd+S。
4. 点击 **执行**，预览或运行文件。
5. 在 HarmonyOS 上编译 Java 前，先安装 QFLIJVMX。手机上运行其他语言时，在 **我的** 页面登录后打开在线终端。

## 隐私

本地项目保存在设备上。在线运行时，应用会将项目副本上传到沙箱。副本随当前会话保留，沙箱会在重置、超时或断开连接时清除副本。

云端项目、社区、在线终端和 AI 助手会向 `https://qfli.suanxiwanjie.cn` 发送数据。AI 请求包含你的提示词和附加的文件内容。Android 只申请网络权限。iOS 不申请数据权限。HarmonyOS 还申请网络状态和剪贴板权限，供你粘贴代码。

## 不支持的功能

- Android 和 iOS 手机上的 Python、Java、C 和 C++ 只能通过在线终端运行。
- HarmonyOS 上，只有 Java 能通过 QFLI 应用运行，且必须安装 QFLIJVMX。Python、C 和 C++ 通过在线终端运行。
- 在线终端不提供 Kotlin 或 C# 运行环境。
- 在线沙箱无法访问互联网，因此不能下载软件包。

## 相关项目

QFLIStudioN 与 11 个单语言应用共用编辑器核心。每个应用都使用独立仓库。

| 产品 | 语言或类型 | 仓库 |
| --- | --- | --- |
| QFLIStudio Core | 共享编辑器核心 | [qflistudio-core](https://github.com/azurekiln2333/qflistudio-core) |
| QFLIForge | C 和 C++ | [qflistudio-cpp](https://github.com/azurekiln2333/qflistudio-cpp) |
| QFLIWebForge | Web | [qflistudio-web](https://github.com/azurekiln2333/qflistudio-web) |
| QFLIPyFlow | Python | [qflistudio-python](https://github.com/azurekiln2333/qflistudio-python) |
| QFLIJVMX | Java | [qflistudio-java](https://github.com/azurekiln2333/qflistudio-java) |
| QFLIScript | Lua、JavaScript、TypeScript 和 Shell | [qflistudio-lua](https://github.com/azurekiln2333/qflistudio-lua) |
| QFLIDartWing | Dart | [qflistudio-dart](https://github.com/azurekiln2333/qflistudio-dart) |
| QFLIRustCore | Rust | [qflistudio-rust](https://github.com/azurekiln2333/qflistudio-rust) |
| QFLIGoShift | Go | [qflistudio-go](https://github.com/azurekiln2333/qflistudio-go) |
| QFLISQLab | SQL | [qflistudio-sql](https://github.com/azurekiln2333/qflistudio-sql) |
| QFLIJson | JSON | [qflistudio-json](https://github.com/azurekiln2333/qflistudio-json) |
| QFLINote | Markdown | [qflistudio-note](https://github.com/azurekiln2333/qflistudio-note) |

## 许可证

QFLIStudioN 使用 GNU 通用公共许可证第 3 版。请阅读 [LICENSE](../LICENSE) 查看完整条款。

编辑器使用 MIT 许可证的 [re_editor](https://github.com/azurekiln2333/qflistudio-core/blob/main/vendor/re_editor/LICENSE) 和 [xterm](https://github.com/azurekiln2333/qflistudio-core/blob/main/vendor/xterm/LICENSE)。共享核心包中的 Roboto Mono 字体使用 [SIL 开放字体许可证第 1.1 版](https://github.com/azurekiln2333/qflistudio-core/blob/main/assets/fonts/roboto_mono/OFL.txt)。应用内的 **关于** 页面列出全部开源许可证。

开发者文档：[docs/development.md](../docs/development.md)
