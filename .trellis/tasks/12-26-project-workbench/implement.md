# 动手顺序

父任务不写代码。每次开一个子任务，在自己的分支上做，走 PR。

## 顺序

1. `12-26-workbench-p1-loop` 和 `12-26-workbench-ui` 一起走。底层先做，界面等样张定稿。
2. `12-26-workbench-p2-devices`。先量内存、先测网络，再做加密和设备名单，最后做遥控和换机器。
3. `12-26-workbench-p3-agent-team` 和 `12-26-workbench-p4-deploy` 互不依赖，可以分给两个 agent。
4. `12-26-workbench-p5-multi-host`。
5. `12-26-workbench-p6-runners`。

## 第一期的顺序

- [ ] core `lib/github`：保存续期令牌并自动续期。
- [ ] core `lib/git`：推送用已登录的账号。
- [ ] core `lib/host`：`GitHost` 接口和 GitHub 适配器。登录和列仓库的行为不变。
- [ ] server：项目清单表、卡片归属表和接口。新表只加，不改旧表。上线前先备份数据库。
- [ ] core：账号项目清单，合并云项目和本地项目。
- [ ] next：网页和 Flutter 安卓的构建模板。
- [ ] core `lib/workbench`：卡片、步骤、构建状态、合并。
- [ ] core：首页和卡片页，照 `12-26-workbench-ui` 的定稿。

## 所有者要做的事

- [ ] 在 GitHub 的应用设置里，把 QFLI 的 GitHub App 权限开到 Contents、Pull requests、Actions、Workflows 读写。已经装过的账号要再同意一次。
- [ ] 每个 PR 全绿后点头合并。

## 每期都要查

- PR 的全部检查是 success，再看合入 `main` 后的新提交。
- 子任务 `prd.md` 的验收逐条过，证据写 run ID 和提交号。
- `security.md` 里这一期的规则逐条过。没过就不发布。
- 现有入口都能找到。

## 回退

- 新表和旧表分开，停用新接口就回到原来的样子。
- 新首页放在开关后面，关掉就是现在的首页。所有者验收后再去掉开关。
- 设备互联保留现有配对方式，直到新方式验收完。

## 每个子任务收尾时

更新自己的 `task.json` 和 `prd.md`，写明做到哪、分支、PR、没做的事。改了规划就同步改父任务，别留两种说法。
