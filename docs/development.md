# 开发者文档

本文记录 QFLIStudioN 的开发工作区、云端验证要求和历史仓库布局。面向开发者，不是用户指南。

## 项目仓库

主应用和共享内核位于两个独立的 GitHub 仓库：

| 用途 | GitHub 仓库 | 标准克隆目录 |
| --- | --- | --- |
| 主应用 | `azurekiln2333/qflistudio-next` | `qflistudio-next/` |
| 共享内核 | `azurekiln2333/qflistudio-core` | `qflistudio-core/` |

主应用通过相邻目录 `../qflistudio-core` 引用共享内核。共享内核的 Dart 包名为 `qfli_studio_core`。标准目录名只表示克隆目标，不表示本机已经存在该目录。

历史 README 的新工作区示例使用以下命令克隆主应用和内核：

```bash
mkdir qflistudio-workspace
cd qflistudio-workspace
git clone --branch main --single-branch https://github.com/azurekiln2333/qflistudio-next.git qflistudio-next
git clone --branch main --single-branch https://github.com/azurekiln2333/qflistudio-core.git qflistudio-core
git -C qflistudio-core checkout --detach 1ae4674a4b153701b0c3b3ff04b1a1b77a318611
```

最后一条命令固定到当时核对的内核提交。该示例保留原 README 的历史记录，不是当前兼容版本。为其他应用检出时，应读取该应用提交的 `.github/workflows/app-installers.yml` 中的 `CORE_REF`。手动运行工作流时，若覆盖该值，应记录实际使用的完整内核 SHA。

其他语言应用位于独立仓库，按任务需要克隆。克隆主应用和内核不会自动克隆这些仓库。旧 `apps/`、`packages/` 和 pub workspace 路径只属于历史目录布局。

| GitHub 仓库 | 标准克隆目录 | 产品 |
| --- | --- | --- |
| `azurekiln2333/qflistudio-cpp` | `qflistudio-cpp/` | C/C++ Forge |
| `azurekiln2333/qflistudio-web` | `qflistudio-web/` | WebForge |
| `azurekiln2333/qflistudio-python` | `qflistudio-python/` | PyFlow |
| `azurekiln2333/qflistudio-java` | `qflistudio-java/` | JVMX |
| `azurekiln2333/qflistudio-lua` | `qflistudio-lua/` | Script |
| `azurekiln2333/qflistudio-dart` | `qflistudio-dart/` | DartWing |
| `azurekiln2333/qflistudio-rust` | `qflistudio-rust/` | RustCore |
| `azurekiln2333/qflistudio-go` | `qflistudio-go/` | GoShift |
| `azurekiln2333/qflistudio-sql` | `qflistudio-sql/` | SQLab |
| `azurekiln2333/qflistudio-json` | `qflistudio-json/` | QFLIJson |
| `azurekiln2333/qflistudio-note` | `qflistudio-note/` | QFLINote |

## 云端执行限制

本机只进行源代码编辑、Git 元数据检查和文本检查。构建、测试、分析、格式化、代码生成、依赖解析、依赖安装和打包都由 GitHub Actions 执行。本机不启动 WSL 或产品，不下载或解压构建产物，也不把临时依赖目录放进仓库。

打开工作区时，关闭 IDE 自动构建、自动测试、自动依赖安装和项目 Sync。`--no-pub` 不构成本机验证的例外。

通过 GitHub Actions 检查云端结果。可用 `gh run list` 查看运行，用 `gh run view --log-failed` 查看失败日志。保留构建产物在 GitHub Actions，不下载到工作区。

## 工作流与内核版本

主应用的云端安装包工作流位于 [`.github/workflows/app-installers.yml`](../.github/workflows/app-installers.yml)。该工作流使用 `CORE_REF` 选择内核版本；手动运行提供的 `core_ref` 输入可以覆盖默认值。其他工作流或任务可能使用不同的固定版本，必须以目标提交上的工作流文件为准。

内核版本与应用版本必须作为一个明确的源代码组合检查。路径依赖的锁文件记录内核路径和包版本，不记录内核 Git 提交 SHA。云端验证应同时确认：

- 应用仓库完整提交 SHA、包名和版本。
- 内核仓库完整提交 SHA、包名和版本。
- 工作流使用的 `CORE_REF`，以及任何手动覆盖值。
- 锁文件中的内核路径与包版本。
- 解析后的依赖路径确实指向该次云端检出的内核。

必须记录解析后的内核提交 SHA。不能用内核 `main` 的最新提交代替应用锁定的兼容版本。旧提交的 CI 通过记录不能证明新提交通过验证。

共享内核的目录布局、依赖解析和云端工作流检出约定见 [仓库布局规范](../.trellis/spec/frontend/repository-layout.md)。规范中的固定 SHA、工作流细节和矩阵说明以其适用范围为准，不在本文重复维护。

## 云端验证与验收证据

云端验证应针对确切的应用和内核 SHA 组合。检查结果时，记录应用和内核的完整提交、包名与版本、实际 `CORE_REF`、依赖锁文件信息、解析后的包路径、GitHub Actions 运行 ID、各必需 job 结论及产物来源。

只有同一组源代码 SHA 对应的云端结果才能作为该组合的构建或测试证据。新的提交需要新的云端结果。不要把旧提交的绿灯用于证明新提交，也不要把云端构建结果写成真机验收结论。

真机验收与云端 CI 分开记录。云端构建、模拟器检查和设备运行是不同证据。报告时明确标记每项已执行的检查和未执行的检查，不把一个平台的结果扩展成其他平台的结论。

本仓库当前只通过 GitHub Actions 生成获准的构建产物。不要使用本地产物或临时依赖目录，也不要把它们复制到克隆目录。签名、产物校验和设备验收遵循云端发布流程及单独授权。发布和签名的具体规则以 [仓库协作规则](../AGENTS.md) 及对应的发布工作流为准。

## 实现事实与规格导航

迁移来源：旧 README，提交 `699fdac8e413dbf87e701f83d24d62940ba24ee5`。
此节保留开发事实。当前实现以目标内核版本及所链接的规格为准。

### 首页、项目与编辑器

- 首页启动、原生窗口颜色和页面延迟加载见[启动与渲染改进](startup-and-performance.md)。
- 项目列表采用原生 Material 下拉刷新。空列表、短列表、收藏、历史和云列表均可刷新。
- 本地项目目录、`.qfli/project.json` 和重名规则见[项目存储规范](../.trellis/spec/frontend/project-storage.md)。
- 回收站、文件备份和历史记录见[首页恢复规范](../.trellis/spec/frontend/home-recovery.md)。
- 本地分支读取和刷新规则见[本地 Git 界面规范](../.trellis/spec/frontend/git-ui.md)。
- 共享内核和编辑器依赖边界见[仓库布局规范](../.trellis/spec/frontend/repository-layout.md)。
- 编辑器字体、文件页缓存和面板保留规则见[编辑器分页规范](../.trellis/spec/frontend/editor-paging.md)。
- TextMate 与 VS Code 高亮导入及兼容范围见[代码高亮说明](highlighting.md)。

编辑器基于共享内核的 `re_editor` 补丁版。语法高亮使用 `re_highlight`。导入兼容范围和性能边界见[代码高亮说明](highlighting.md)。

旧 README 按以下优先级描述运行分流：

1. 语言 App 注入的运行器优先接管，例如 C 版应用内解释器。
2. HTML 使用内置 `HttpServer` 监听 `127.0.0.1`。应用随后打开浏览器预览。
3. 桌面端 Python 和 Dart 调用本机解释器。输出进入终端面板。
4. 桌面端 Java、C 和 C++ 先编译再运行。移动端引导用户使用在线终端。

运行入口、会话取消和输出边界见[终端规范](../.trellis/spec/frontend/editor-terminal.md)与[进程生命周期规范](../.trellis/spec/frontend/process-lifecycle.md)。本地终端在应用沙箱内提供响应式 shell。命令超时为 30 秒。

### 语言 App 内容与运行时

语言 App 的本地教程和示例读取共享内核资源。跨产品生成任务须显式检出对应语言仓库。运行时状态以各 App 的云端版本为准。

原生 picoc 后端由独立的 `qflistudio-cpp` 仓库维护。检查该仓库自己的 README 和对应云端版本。旧 `qfli_c` 只作历史路径保留。

### 云项目、Git 与服务

旧 README 记录的云项目同步流程如下：

- 登录后可从主页更多菜单新建云项目。模板文件自动上传。
- 停止输入 2.5 秒后，编辑器自动写盘并推送。
- 手动保存立即推送。
- 状态栏显示同步中、已同步或离线。
- 文件树删除文件时，同步删除云端副本。
- 手动从云端拉取时，服务器内容覆盖本地。

上述 2.5 秒规则属于旧 README 的实现记录。当前自动保存以[编辑器分页规范](../.trellis/spec/frontend/editor-paging.md)为准。云缓存、删除与镜像的契约见[云项目缓存规范](../.trellis/spec/frontend/cloud-project-cache.md)。该规范注明了集成内核的适用范围。

旧 README 的桌面本地 Git 使用系统 `git` CLI。操作包括初始化、状态、提交、历史、远端、推送和拉取。同一记录中的移动端本地项目没有 `git` 二进制。当前克隆后端和原生能力见[Git 克隆规范](../.trellis/spec/frontend/git-clone-progress.md)。本地仓库界面见[本地 Git 界面规范](../.trellis/spec/frontend/git-ui.md)。

云项目关闭服务器宿主机 Git 接口，但继续提供文件同步。在线终端是无网络的临时 gVisor 沙箱。它不能直接连接 GitHub 或 Gitee。云项目与沙箱不共享存储。

在线运行会将项目副本上传到沙箱。副本随会话保留，在重置、超时或断开连接时清除。云端项目、社区、在线终端和 AI 助手向 `https://qfli.suanxiwanjie.cn` 发送数据。AI 请求携带提示词和用户附加的文件内容。

服务统一连接官方 HTTPS 来源。地址由共享内核的 `lib/config/api_config.dart` 维护。登录和设置不提供自定义软件服务器入口。个人 AI 接口、Git 远端和本地网页预览保留各自用途。具体地址和部署边界见[云端服务配置](deployment.md)。

业务后端 `azurekiln-qfli-server` 不在当前仓库中。服务部署与沙箱限额见[云端终端与云项目](deployment.md#云端终端与云项目)。在线终端流和项目快照边界见[终端规范](../.trellis/spec/frontend/editor-terminal.md)。

### 社区与账户

个人页提供个人资料卡、积分与签到、创作入口和偏好设置。全局主题也在设置中调整。页面说明见[应用介绍](app-intro.md)。

社区将教程和讨论作为两种内容类型。专区包括 Java、Python、C/C++、前端、Flutter 和鸿蒙。内容可按专区和标签浏览。列表支持标题与正文搜索、分页和下拉刷新。

详情支持点赞、复制分享、树形评论和回复。用户可删除自己的内容。发布时可选内容类型和专区，最多填写五个标签。

登录和注册使用账号密码及 AZK OAuth2 网关。HarmonyOS 另支持华为 Account Kit。客户端和官方服务的职责边界见[登录与官方服务配置](deployment.md)，账户验证规则见[认证界面规范](../.trellis/spec/frontend/authentication.md)与[网关认证规范](../.trellis/spec/backend/gateway-auth.md)。

## 历史开发记录

仓库内部分文档保留旧目录结构、早期命令和历史验证记录。这些内容用于追溯，不是当前执行指引：

- [云端服务地址与部署](deployment.md) 记录服务地址、服务部署和云端终端配置。文中的本机操作示例不覆盖本仓库的云端执行限制。
- [代码高亮与自定义设置](highlighting.md) 记录高亮导入格式、兼容范围和性能边界。
- [启动与渲染改进](startup-and-performance.md) 保留历史实现记录及当时的验收方法。不要把历史结果当作当前提交的验证结果。
- [多语言 App 研究](multi-language-apps.md) 保留各语言运行时、解释器接入点和旧目录结构。
- [语言专属 App 与 HarmonyOS 研究](c-app-and-harmonyos.md) 保留 Dart 解释器、picoc 接入和历史验证记录。
- [会员方案](membership-plan.md) 记录定价与权益建议稿。它不代表客户端已开通付费功能。
- [大陆社区上线清单](community-launch.md) 记录社区上线的备案、审核和安全评估事项。
- [Vibe Coding 验收记录](vibe-acceptance.md) 保留开发者验收设计与历史接口信息。执行范围以当前任务和适用规范为准。
- 个人页演示预览：[浅色](previews/profile-light.png)、[深色](previews/profile-dark.png)。[设置页预览](previews/settings-light.png)同样使用演示资料。

### DevEco 与 C/C++ 设备构建

旧 README 记录从 `qfli_c/ohos` 打开 C App。当时使用 npm、ohpm 和 DevEco 生成 HAP。旧源码现由独立的 `qflistudio-cpp` 仓库维护。历史路径与排障过程见[HarmonyOS 历史构建记录](c-app-and-harmonyos.md#历史构建记录)。

当前工作区禁止本地依赖安装和 DevEco Sync。本地构建、签名和设备验证也在禁止范围内。桌面版和鸿蒙安装包只使用获准的 GitHub Actions 产物。签名、产物校验和设备验收遵循云端发布流程及独立授权。

功能规格以 `.trellis/spec/` 中适用的规范为准。任务级计划和证据保存在 `.trellis/tasks/`。README 不重复这些内部实现、CI、签名或验收说明。
