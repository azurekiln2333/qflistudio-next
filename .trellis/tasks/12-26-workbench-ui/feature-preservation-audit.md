# 功能保留映射

**基线（GitHub API 最新 main，2026-12-27 核实）：**
- `qflistudio-core` `main`：`31aefb8`（Merge PR #15 account-projects）
- `qflistudio-next` `main`：`954736b`（docs policy）

**判定词：**
- **已有**：`main` 代码里就有
- **预览**：预览 worktree / 样张里有，正式代码没有
- **待验收**：worktree 已写、未合 `main`、未过 CI
- **缺失**：谁都没写

**正式界面待真机点头**：以下「待验收」和「预览」项均需所有者真机确认后才算完成。

---

## 一、首页旧入口 → 新位置

| 旧入口 | 新位置 | 状态 | 证据 |
|---|---|---|---|
| 手机搜索返回键 | 搜索打开时先关搜索，再退出页面 | **待验收** | `889a485` `home_page.dart:652-658` PopScope，`test/home_search_pop_test.dart` 272 行 7 用例 |
| 手机 AppBar 蓝色 | 薄荷纯色 | **待验收** | `ui-theme-20261226` `lib/theme/qfli_tokens.dart`（未提交）含 `brand=0xFF1FCBA1` |
| 手机导航栏 | 玻璃效果 | **待验收** | `ui-theme-20261226` `lib/theme/qfli_glass.dart` + `qfli_glass_enabled_builder.dart` + `qfli_glass_preference.dart`（均未提交）；`ui-glass-20261226` `lib/widgets/qfli_glass.dart`（未提交，**重复**） |
| 手机「项目 / 工作区」TabBar | SegmentedButton | **缺失** | main `home_page.dart:816` 仍是 TabBar |
| 手机 FAB「新建项目」 | 「说件事」主按钮 | **预览** | `previews/phone_home/lib/sheets.dart` `SaySheet`；`ui-phone-home` 未提交补丁含 `AddSheet` |
| 手机工作区列表 | 多选合成新工作区 | **预览** | `ui-phone-home` 未提交补丁 `home.dart` 含 `_startSelect` / `_toggleSelect` / `_exitSelect` / `_mergeSelected` |
| 手机工作区点开 | 打开编辑器 | **已有** | `saved_workspaces_tab.dart:88` `openEditorPage` |
| 手机编辑器返回链 | 编辑器 → 文件浏览器 → 首页 | **待验收** | `retained_editor_host.dart:296` `_back`；`889a485` 在 `home_page.dart` 加搜索 PopScope |
| 电脑侧栏 80px 图标 | 208px 带文字 | **待验收** | `ui-desktop-shell-20261227` `workbench_chrome.dart`（未提交），`test/workbench_rail_width_test.dart`（未提交） |
| 电脑窗口 720/1100 两档 | 4 档宽度布局 | **待验收** | `ui-desktop-shell-20261227` `breakpoints.dart`（未提交），`test/workbench_breakpoint_boundaries_test.dart`（未提交） |
| 电脑无命令面板 | Ctrl K 命令面板 | **待验收** | `ui-desktop-shell-20261227` `lib/shell/command_bar.dart`（未提交），`test/command_bar_test.dart`（未提交） |
| 电脑返回链 | 编辑器 → 项目 → 工作区 | **已有** | `large_screen_workbench.dart:271` PopScope |
| 编辑器保活 | 后台保留编辑器状态 | **已有** | `retained_editor_host.dart` 整个文件 |
| 设置页无玻璃开关 | 玻璃效果设置项 | **待验收** | `ui-theme-20261226` `settings_page.dart` + `settings_store.dart`（已修改）+ `qfli_glass_preference.dart`（未提交） |
| 快捷键 | Ctrl K / 上下键 / Esc 已接；T / M 未接 | **待验收** | `command_bar.dart:170-184` 含 Esc / 上下键，`large_screen_workbench.dart:374` 含 Ctrl K；T / M 未出现 |

---

## 二、P1 范围（12-26-workbench-p1-loop）

| 项 | 状态 | 等什么 | 证据 |
|---|---|---|---|
| 任务 / 卡片数据模型 | **缺失** | 所有者定「等你 / 在跑 / 其他」数据结构 | `ui-components` 已写 `waiting_card.dart`、`running_row.dart` 纯 UI 组件，不接真实数据 |
| 五段环每段状态 | **缺失** | 所有者定五段数据来源 | `ui-components` 已写 `project_avatar.dart` 头像本体，状态数据未定 |
| 会话 → 事情关联 | **缺失** | `12-26-workbench-p1-loop` 定契约 | `HarnessSessionInfo`（`harness/harness_host.dart:129-148`）现有 10 字段，无关联 |
| 构建记录数据模型 | **缺失** | 所有者定字段、存储 | 无代码 |
| 通知触发 / 渠道 / 权限 | **缺失** | 所有者定策略 | `ui-phone-home` 未提交补丁已写 `HomeNotice` / `showNotice` UI，真实通知源未定 |

---

## 三、必须等用户决定

| # | 事项 | 影响 |
|---|---|---|
| 1 | server #3 项目清单表合并 | 工作区账号同步 |
| 2 | 任务 / 卡片数据模型 | 三段清单、五段环、进度卡、通知 |
| 3 | 构建记录数据模型 | 构建页、通知 |
| 4 | `HarnessSessionInfo` 事情关联方式 | 会话列表「点开回到它所在的事」 |
| 5 | 手机筛选条件数据来源 | 筛选条 |
| 6 | 通知策略 | 锁屏 + 应用内通知 |
| 7 | `qfli_tokens.dart` 双份定主次 | tokens 合并 |
| 8 | `qfli_glass.dart` 双份定主次 | 玻璃合并 |
| 9 | 600px 窄屏布局风险 | 手机端最小宽度适配 |

---

## 四、预览与正式对照

| 预览已有 | 正式状态 | 差距 |
|---|---|---|
| 薄荷纯色、圆角 8 | 待验收（`ui-theme`） | 未提交、未合并 |
| 玻璃 / 纯色切换 | 待验收（`ui-theme`） | 未提交、未合并 |
| 三段清单布局 | 缺失（数据模型未定） | 纯 UI 组件已写，不接真实数据 |
| 说件事弹层 | 预览 | 未提交 |
| 项目详情弹层 | 预览 | 未提交 |
| 工作区多选合成 | 预览 | 未提交 |
| 状态提示 / 失败截图 | 预览 | 未提交 |
| 5 个新 Sheet | 预览 | 未提交 |
| Ctrl K 命令面板 | 待验收（`ui-desktop-shell`） | 未提交、未合并 |
| 208px 侧栏 | 待验收（`ui-desktop-shell`） | 未提交、未合并 |
| 4 档宽度 | 待验收（`ui-desktop-shell`） | 未提交、未合并 |

---

## 五、CI 状态（2026-12-27 核实）

### next PR #12（`7fbc70a`，AccessibilityBridge）

| Job | 状态 |
|---|---|
| Android accessibility bridge host tests | **success** |
| Android release APKs | **success** |
| Linux packages | **success** |
| Windows installer | **success** |
| OHOS unsigned HAP and APP | **success** |
| iOS unsigned IPA | **pending** |
| macOS DMG | **pending** |
| Studio Git iOS integration test | **pending** |

### phone-home 预览 CI（run `51951482478`，2026-12-26）

| Job | 状态 |
|---|---|
| analyze + test + 截图 + 打包 | **success** |

---

## 六、不能虚构的数据契约

- 「等你 / 在跑」状态、五段环每段状态、任务进度卡每步、构建记录，在 `main` 和六个 UI worktree 里都没有数据模型。
- `HarnessSessionInfo` 现有 10 字段，无会话 → 事情关联。不写推测字段名。
- `lib/host/` 在 `main@31aefb8` 真实存在（PR #14）。

---

## 七、审计范围

- 只读：不改任何代码文件，不新建任务，不跑构建 / 测试 / 分析 / 安装。
- 基准：`.trellis/tasks/12-26-workbench-ui/preview/index.html`（真实样张）、`screens.md`、`design.md`、`components.md`。
- 代码基线：`qflistudio-core@main = 31aefb8`、`qflistudio-next@main = 954736b`、六个 core UI worktree、三个 next 预览 worktree。
- 未覆盖：`qflistudio-next/lib` 只有 3 个文件，不是 UI 主战场。
- 未覆盖：`.trellis/tasks/11-25-workbench-ui-cleanup/prd.md` 的 R1-R24 已并入 `screens.md`，不再单独对。
