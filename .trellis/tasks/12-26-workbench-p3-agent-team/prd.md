# 第三期：主 agent 带队

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

一张卡交给一支队伍：1 个队长、4 个子 agent、1 个看门狗。每个 agent 一个 worktree。

## 先后关系

依赖第二期的设备互联。

## 要求

- 队伍能存成模板。每个 agent 单独设工具、模型、推理强度，下一轮生效。
- 每个 agent 一个 worktree，界面写分支、改了几个文件、提交没有、跟谁改了同一个文件。
- 对外还是一张卡、一个合并请求。队长合各个分支，只推一次。
- 在工作区里开的卡能改几个仓库：每个仓库一个分支、一个合并请求、一次构建。合并是一步，列出全部仓库，有一个没过就不能合，中途没合成就停下写明停在哪个。
- 看门狗先用程序判断断线、卡住、反复报错，重新派任务。连着 3 次限流换备用模型，下个任务换回。
- Codex、Claude Code、Pi 和走 ACP 的工具都能进队伍。拿不到的步骤和用量不显示，不编。
- 本机 MCP 入口：Codex、Claude Code 能读卡片、更新进度，不开到网上。
- 认出电脑上装的 LocalMCP，能看状态、一键打开。

## 不做

- 在手机上跑整支队伍

## 验收

- [ ] 拔掉一个子 agent，看门狗在 2 分钟内重新派，进度不丢。
- [ ] 两个 agent 改同一个文件，界面标出来，队长合并后构建通过。
- [ ] 一张卡改两个仓库，其中一个构建没过，合并点不了，修好后一步合完。
- [ ] 电脑重启后，队伍从存好的地方接着做。
- [ ] `../12-26-project-workbench/security.md` 里标「第 3 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/agents-and-deploy.md`

## 动手前

补 `design.md` 和 `implement.md`，再把 `task.json` 的状态改成 `in_progress`。
