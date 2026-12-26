# 怎么做

## 现在到哪了（2026-12-26 19:45，北京时间）

用户说「你能不能只出方案上推github」。所以这里只到文字方案，界面代码和打包都停了，由接手的 agent 做。**手机首页的样子用户还没点头，** 他要在真机上看过再定。

## 先做：能装的手机首页预览

只有首页、工作区清单和项目详情，用编的数据，不连网，不读写文件。现在的首页一行不改，不合并。

**已有的半成品：** 分支 `claude/project-thread-fwu7ks`，目录 `previews/phone_home/`，工作流 `.github/workflows/ui-preview.yml`。它是独立小应用，包名 `com.azurekiln.qflistudio.uipreview`，能和正式 App 并排装。提交 `67b9e66`，run `51942612503` 停在静态检查，还没打出过包，测试也没跑到。剩下的事：

1. `lib/data.dart` 的 `StepState` 和 Flutter 自带的重名，改名。
2. `lib/settings.dart` 里用小数当键的常量 `Map`，去掉 `const`。
3. `flutter analyze` 加 `--no-fatal-infos`，Flutter 3.50 会对 `material.dart` 报弃用提示，主工作流也是这么跑的。
4. `lib/home.dart` 的常显搜索栏换成标题顶栏，加「项目、工作区」切换和工作区清单。

| 文件 | 管什么 |
| --- | --- |
| `lib/tokens.dart` | 全部颜色、圆角、字体，`QfliTokens`（`ThemeExtension`）和主题。圆角只有 `defaultRadius` |
| `lib/glass.dart` | `QfliGlass`，玻璃和纯色回退唯一的实现 |
| `lib/avatar.dart` | 头像和五段环 |
| `lib/data.dart` | 示例数据：24 个编的项目，和网页样张一样。补 3 个工作区：一个有事等你，一个有成员没下载，一个安静 |
| `lib/home.dart`、`cards.dart`、`sheets.dart` | 首页、卡片和行、弹层 |
| `lib/settings.dart` | 预览用的开关：深浅色、玻璃或纯色、圆角 4 到 10、最慢一帧的毫秒数 |
| `test/preview_test.dart` | 截图、筛选、撤销合并、字体 200%、对比度、不许有渐变和第二个圆角 |

**玻璃：** iOS 和安卓用 `BackdropFilter`，顶栏和导航栏放进一个 `BackdropGroup`，弹层打开时关掉底下两块。鸿蒙默认纯色。数值和条件见 `design.md` 的「玻璃」。

**打包：** 推到 `claude/**` 分支、改到 `previews/` 就会自动跑，也能手动触发。

| 系统 | 出什么 | 怎么装 |
| --- | --- | --- |
| 安卓 | arm64 的 APK，测试签名 | 从 run 页面下载，直接装。签名钥匙留在缓存里，下一版能盖着装 |
| iPhone | 没签名的 IPA | 要用自己的 Apple ID 或证书重签才能装 |
| 鸿蒙 | 工作流里还没有这一项 | 照 `app-installers.yml` 的 `ohos` 任务加。出来的 HAP 没签名，也要自己签 |

## 正式做的步骤

前提：用户看过全部界面并点头。构建和测试只在 GitHub Actions 跑，本机不装依赖不编译（`AGENTS.md`）。每步一个 PR，CI 全绿，等用户点合并。提交信息不带任何署名行。

1. **主题。** core：`AppTheme` 换手写配色，加 `QfliTokens` 和 `QfliGlass`。加两个测试：扫 `lib/`，不许出现渐变类、彩色阴影和第二个圆角数；逐对算对比度不低于 4.5。先在 CI 里确认鸿蒙分支能编过 `BackdropFilter.grouped`，不行就用普通的。
2. **共用件。** `ProjectAvatar`（带环）、项目行、等你卡、五步条、进度卡。每个状态一张截图测试，浅色深色、字体 100% 和 200%。仓库里已有 `*_shots_test.dart` 的写法可以照抄。
3. **手机首页和工作区清单。** 数据先用现有 `ProjectStore`，等账号清单接口合了再换。旧标签的入口逐个对照 `screens.md` 第 1 节的表，一个不能少。
4. **电脑首页和外壳。** 侧栏、表格、右栏、命令面板。窄窗四档各一张截图。
5. **一件事。** 手机四页签，电脑三栏。编辑器仍是同一个实例，跑 `retained_editor_test.dart` 守住。
6. **其余界面。** 跟着父任务的分期走，没到的那期不露半成品入口。
7. **换皮。** 工具、教程、我的、设置。

回滚：第 3、4 步各放一个开关（`设置 > 外观 > 用旧首页`），真机验过再去掉开关。去掉之前问用户。

## 上次返工的教训，这次怎么防

| 上次 | 这次 |
| --- | --- |
| 三层页面跳转 | 首页到任何常用操作不超过两步，PR 里写明步数 |
| 出现第二个编辑器 | 有测试守着 |
| 点了没反应 | 100 毫秒内要有变化 |
| 没人看过界面就交付 | 每个 PR 附 CI 出的截图，用户看过才合 |

## 要用户的真机才能验的

iPhone、安卓中端机、鸿蒙机、Windows：玻璃滑动帧率、返回手势、安全区、输入法顶起。鸿蒙的玻璃默认关，量过再定。

## 接手的 agent

- 样子以 `design.md` 和 `preview/` 为准，两者不一致时先看 `design.md` 顶上「用户的决定」。
- `preview/` 是网页，不是要搬进应用的代码。看它：在 `preview/` 起任意静态服务器，打开 `index.html`。
- 字体文件没放进 main，只在 `claude/project-thread-fwu7ks` 分支的 `12-26-workbench-ui-redesign/preview/fonts/`（都是 OFL）。没有它们时样张用系统字体，版式不变。那个分支上的 `12-26-workbench-ui-redesign` 是旧副本，以这里为准。
- 还没画的界面在 `screens.md` 里只有文字。画好以后把样张补进 `preview/`，并在对应小节标「有样张」。
- 改了用户定过的东西，先问用户。
