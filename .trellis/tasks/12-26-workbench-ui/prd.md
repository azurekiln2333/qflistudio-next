# UI 重构：电脑和手机两套界面

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

电脑一套（Linux、macOS、Windows），手机一套（iOS、Android、HarmonyOS）。两套共用颜色、图标、状态和文字。

## 先后关系

首页样张定稿后补全各界面。第一期的界面代码等这个任务。

## 要求

- 所有者已定：配色选「薄荷」。
- 所有者已定：不用渐变，手机端尤其不能有。只用纯色。
- 所有者已定：手机端多保留 MD3 的元素，再加玻璃效果这样的特色。
- 所有者已定：电脑端可以大改。样张里电脑端的样子可以。
- 所有者已定：两套不割裂，审美是第一要求。
- 默认：玻璃只放在浮起来的地方，比如导航、弹窗、进度卡。代码和列表底下用纯色。
- 默认：不支持玻璃或性能不够的设备用纯色代替。
- 要画的界面和状态以 `../12-26-project-workbench/research/screens-and-states.md` 为准。

## 不做

- 第二个编辑器
- 连跳三层页面

## 验收

- [ ] 浅色和深色都有。
- [ ] 首页到常用操作最多两步。
- [ ] 样张由所有者点头后，再写界面代码。
- [ ] 现有功能都能找到，位置对照见 `../12-26-project-workbench/design.md`。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/screens-and-states.md`

## 动手前

补 `design.md` 和 `implement.md`，再把 `task.json` 的状态改成 `in_progress`。
