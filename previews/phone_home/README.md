# 手机首页预览

给真机看样子用的独立小应用。只有手机首页和项目详情，项目都是编的，不连网，不读写文件。

- 设计说明：`.trellis/tasks/12-26-workbench-ui/design.md`（在 `main`）。
- 它有自己的包名 `com.azurekiln.qflistudio.uipreview`，和正式的 QFLI 并排装，互不影响。
- 正式应用的首页一行没改。样子定了以后，`lib/tokens.dart`、`glass.dart`、`avatar.dart` 搬进 core，其余按 `implement.md` 重写。
- 圆角只有 `QfliTokens.defaultRadius` 一处。
- 平台目录由 `.github/workflows/ui-preview.yml` 现场生成，不进仓库。不要在本机构建。
