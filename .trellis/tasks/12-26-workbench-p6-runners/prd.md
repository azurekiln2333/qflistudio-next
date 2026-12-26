# 第六期：补齐 AI 能跑的地方

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

没有电脑也能用自己的 Codespaces，或排队用 QFLI 服务器。手机断网时用语言 App 跑。

## 先后关系

依赖第二期的换机器和不带界面的 AI 程序。QFLI 服务器先只给所有者用。

## 要求

- Codespaces 由用户自己开、花自己的额度、只开发自己的仓库。
- QFLI 服务器只改代码，不运行用户的代码。一台先跑 1 件，每件最多 30 分钟。
- 服务器用 GitHub 的一小时令牌，只开一个仓库。AI 碰不到令牌，只能推这张卡的分支。
- 手机断网时，卡片能调用语言 App 的工具链。
- 给网页版 ChatGPT 用的 MCP 入口：默认关，只读，只开一个项目，到期自动关。

## 不做

- 把 Actions 或 Codespaces 当收费卖点

## 验收

- [ ] 两个账号互相看不到文件和密钥。
- [ ] 时间、数量、花费的上限都拦得住。服务器重启后能接着做。
- [ ] 动手前先向 GitHub 问清从 App 里替用户开 Codespaces 行不行。
- [ ] `../12-26-project-workbench/security.md` 里标「第 6 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/connection-and-localmcp.md`

## 动手前

补 `design.md` 和 `implement.md`，再把 `task.json` 的状态改成 `in_progress`。
