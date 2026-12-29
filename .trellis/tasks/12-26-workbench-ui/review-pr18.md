# PR #18 审查清单（review-pr18）

- PR：`azurekiln2333/qflistudio-core` #18 `feat/formal-phone-home`，head `23e08d1`（4 个提交：`7848e7c` 集成、`8239325` 修 actions/fixtures、`651fb6b` 修指针释放、`23e08d1` 截图场景间抽干 WorkspaceStore）。
- 范围：只找 bug 和漏功能；依据 `screens.md` §1/§1.1 与 `feature-preservation-audit.md`。不改代码。
- 方法：对照 PR 的 60 个变更文件逐一读源码与测试，并全库检索佐证。

## 结论

未发现确凿的 bug 或漏功能。PR 可用（check 与 test 全绿即可合并）。

## 逐项核对（均无问题）

| 项 | 结论 | 证据 |
| --- | --- | --- |
| FilterChip 圆角 | 无违规。`app_theme.dart` 的 `chipTheme` 统一 `shape: QfliTokens.shape`（radius 8），FilterChip 继承主题 | `lib/theme/app_theme.dart`（chipTheme）；`lib/widgets/home_project_filters.dart:359` |
| `statusLabel: ''` | 不算 bug。subtitle 非 null 时 ProjectRow 本来就用 subtitle 槽替换 statusLabel，空串永不渲染；screens.md §1.6「本机状态 · 分支 · 大小」的大小无数据模型，audit 禁止编造 | `lib/widgets/project_card.dart:517`；`lib/widgets/project_row.dart`（subtitle 替换分支） |
| 排序页签弹窗 | 已知取舍，代码注释明说「没有单独的弹窗」，菜单项只给指引 | `lib/pages/home_page.dart:1712,2372-2384` |
| LanguageBadge / hub_status 圆形 | 在 `test/theme/qfli_tokens_source_test.dart` `_legacy` 白名单内，PR 未触碰 | `lib/widgets/language_badge.dart`；`lib/harness/ui/hub_status.dart:115` |
| 八个卡片动作 | 全保留，经 `_menuEntries` 进详情弹层「更多」与底排 | `lib/widgets/project_card.dart`；`lib/widgets/project_card_action.dart` |
| 搜索 PopScope / 返回栈 | 有测试锁住 | `test/home_search_pop_test.dart`、`test/home_search_navigation_test.dart` |
| 工作区合并 / 多选 / 成员编辑 | 有测试锁住 | `test/workspace_*`、`test/main_saved_workspaces_tab_test.dart` |
| 薄荷色 / 玻璃 / 分段持久化 | 有测试锁住 | `test/theme/`、`test/home_segment_*` |
| Harness hub 装配顺序 | 内置 Agent → 本机 → Herdr → 已绑定电脑，接线唯一 | `lib/harness/hub/default_harness_hosts.dart`、`harness_hosts.dart` |
| 远程三类会话（Claude/Herdr/Codex） | 状态映射、审批只走显式 reply、detach 不结束会话，均正确 | `lib/harness/remote/remote_mapping.dart`、`remote_session.dart`、`remote_terminal.dart` |

## 已知且自文档化的缺口（不算新问题）

`test/workbench_home_feature_preservation_test.dart` 头部已声明：顶部状态横幅（离线 / GitHub 过期 / 同步关 / 无仓库授权）、空搜索「新建这个名字的项目」按钮、排序上/下弹窗（只有 snackbar 指引）、等你/在跑/其他分区的数据模型，均未实现。这些是 PR 自己记录的范围外项，不是本次审查发现的新 bug。

## 规矩更新说明

所有者 2026-12-28 规矩：不再写截图测试，screenshots job 失败不挡合并；PR 里已有的截图测试不删但不再投入。review-pr18 只审查不写测试，此规矩不改变本清单结论。
