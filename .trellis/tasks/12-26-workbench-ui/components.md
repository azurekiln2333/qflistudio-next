# 组件和现有代码的对应

状态：**提案。** 路径都在 `qflistudio-core/lib/` 下，2026-12-26 读的 `main`。
「留」是只换颜色字体；「改」是改结构；「新」是没有。

## 基础

| 组件 | 现有 | 怎么办 |
| --- | --- | --- |
| 主题 | `theme/app_theme.dart` `AppTheme` | 改。`fromSeed` 换成手写 `ColorScheme`，加 `QfliTokens`（`ThemeExtension`）。圆角只有 `QfliTokens.radius` 一处，按钮、筛选条、导航指示器、弹层、对话框、菜单、输入框、开关的主题都从它取 |
| 电脑主题 | `shell/workbench_theme.dart` `WorkbenchTheme` | 改。只覆盖密度、`bgDesktop`、`panel`。圆角和手机同一个数 |
| 断点 | `layout/breakpoints.dart` | 改。加 1280 一档，数值只写在这里 |
| 设备类别 | `layout/app_form_factor.dart` | 留。平板继续走电脑这套 |
| 焦点框 | `WorkbenchFocusOutline` | 留 |
| 玻璃底 `QfliGlass` | 无 | 新。一处实现，里面判断回退，别处不许直接写 `BackdropFilter` |
| 项目图标 `ProjectAvatar` | `widgets/language_badge.dart` 是语言文字标签 | 新。不放字：先用选的图标，再用项目自己的，都没有就放文件夹。外面的环跟着方块走；侧栏和电脑项目表改用名字右边的小圆圈。首页列表和卡片右下角放语言 logo。语言文字标签挪到详情里，不删 |

## 首页

| 组件 | 现有 | 怎么办 | 状态 |
| --- | --- | --- | --- |
| 首页骨架 | `pages/home_page.dart` `HomeTab`（2484 行） | 改。拆成清单、筛选、三段。`TabBarView` 换成一张 `CustomScrollView` | 加载、空、离线、过期 |
| 筛选条 | `pages/home_project_tabs.dart` `ProjectScope`、`HomeTabOrderStore` | 改。枚举名不能改，存盘在用。新值往后加 | 选中、按下、带数、禁用 |
| 手机顶栏 | `HomePage` 的 `AppBar`、`widgets/collapsed_search_field.dart` | 留，换颜色，外面包 `QfliGlass`。搜索打开时按钮不消失，变成关闭。加 `PopScope`，系统返回先关搜索 | 平时、搜索空、输入中、滑动后 |
| 项目和工作区切换 | 无，现在是标签页 | 新。`SegmentedButton`，记住上次选的 | 选中、按下 |
| 工作区清单 | `workspace/saved_workspaces_tab.dart` | 改成行。打开前的检查和缺成员的处理全留 | 见 `screens.md` 1.1 |
| 工作区设置 | `workspace/workspace_dialogs.dart` | 留，补多选新建的入口 | 新建、改名、加减成员、设主项目、删除 |
| 工作区存储 | `workspace/workspace_store.dart`、`saved_workspace.dart` | 留。成员改认账号里的项目编号，路径只当本机线索。旧文件照读 | 本机、已同步、离线 |
| 项目行 | `widgets/project_card.dart` `ProjectCard` | 改成行。`ProjectCardAction` 八个动作全留 | 见 `screens.md` 第 1 节 |
| 电脑项目行 | `shell/workbench_explorer.dart` `WorkbenchProjectRow` | 改成表格行 | 悬停、选中、焦点、拖入 |
| 克隆进度 | `widgets/home_git_clone_tasks.dart` | 改。并进对应的项目行 | 进行、取消、失败 |
| GitHub 仓库列表 | `pages/git/github_repository_list.dart` | 留给「添加项目」用，清单里不再单独一页 | 不变 |
| 等你卡 `WaitingCard` | 无 | 新。三种内容：画面、选项、日志 | 等试、等选、没过、处理中、撤销倒计时 |
| 在跑行 `RunningRow` | `harness/ui/home_agents_tab.dart` `AgentsRowTile` 接近 | 新，状态文案复用 `hub_status.dart` | 在改、构建、排队、停在存好处、断线 |
| 导航栏 | `HomePage` 里的 `NavigationBar` | 留。换颜色，外面包 `QfliGlass`，页面 `extendBody: true` | 选中、按下、角标 |
| 主按钮 | `FloatingActionButton.extended`「新建项目」 | 改成「说件事」。新建项目在右上角菜单里 | 展开、收起、按下 |
| 详情弹层 `ProjectSheet` | `showModalBottomSheet` 主题已有 | 新 | 见第 2 节 |

## 一件事

| 组件 | 现有 | 怎么办 |
| --- | --- | --- |
| 对话时间线 | `agent_ui/widgets/agent_conversation_timeline.dart` | 留 |
| 对话一条 | `agent_conversation_event_tile.dart` | 留，换颜色 |
| 输入框 | `chat/composer_card.dart` `ComposerCard` | 留。模型列表为空时也要显示选择器，上次返工的教训 |
| 批准卡 | `chat/write_approval_card.dart`、`remote_control/widgets/permission_card.dart`、`codex_approval_card.dart` | 改成同一个外观，逻辑不动 |
| 五步条 `LoopSteps` | 无 | 新。和环同一份数据 |
| 进度卡 `PlanCard` | `trellis/trellis_task_panel_view.dart` 接近 | 新 |
| 差异 | `pages/git/git_local_view.dart` 里有 | 改，抽出来共用 |
| 构建日志 | 无 | 新 |
| 会话状态签 | `harness/ui/hub_status.dart` `HarnessStatusChip`、`remote_control/widgets/herdr_status.dart` | 改，用词按 `design.md` |

## 电脑外壳

| 组件 | 现有 | 怎么办 |
| --- | --- | --- |
| 外壳 | `shell/large_screen_workbench.dart` | 改布局，状态仍用同一个 `WorkbenchState` |
| 侧栏 | `shell/workbench_chrome.dart` `WorkbenchActivityRail`（80 宽） | 改成 208 宽带文字，窄窗收成 64 图标条。`WorkbenchActivity` 的值不动 |
| 会话面板 | `shell/workbench_agent_pane.dart` | 留，放进一件事的中栏 |
| 分隔条 | `WorkbenchSidebarDivider` | 留 |
| 界面缩放 | `shell/ui_zoom.dart` | 留 |
| 窗口标题栏 | 系统自带 | 新。自绘要各系统单独接，放最后做，不做也能用 |
| 右栏 `SideStack` | 无 | 新。进度卡、在哪跑、线上 |
| 命令面板 `CommandBar` | 无 | 新 |

## 每个可点的东西都要有的状态

平常、悬停（`ink` 6%）、按下（`ink` 10%）、焦点（`brand` 2 像素外框）、禁用（38% 不透明）、处理中（文字换成进度，宽度不变）。

点击后 100 毫秒内必须有变化。发出去的请求没回来前，按钮显示处理中，不许没反应。
