# 各个 agent 工具的能力，上线和回滚

> 来源：2026-12-26 与项目所有者定的方案。文中「你」指项目所有者。先读 `../prd.md`，那里写明哪些是所有者定的、哪些是默认。

## 各个 agent 工具能做到什么

| 工具 | 步骤 | 中途换模型 | token 用量 |
| --- | --- | --- | --- |
| Codex | 有，代码已能读 | [能，从下一轮起](https://learn.chatgpt.com/docs/app-server.md) | 有 |
| Claude Code | 有任务清单，要补读取 | [能](https://code.claude.com/docs/en/agent-sdk/typescript) | 有，金额是估算 |
| Pi | 自己不给，靠扩展 | [能](https://docs.earendil.com/pi/latest/rpc-commands) | 有 |
| 走 ACP 的工具 | 有，代码已能读 | 看各家 | 看各家 |
| 只在 Herdr 窗格里跑的 | 读不到就不显示 | 发 `/model` 命令，再读画面确认；确认不了就写「已发送」 | 读不到就不显示 |

Herdr 能起 agent、报「在做、空闲、等批准」，也有[建 worktree 的接口](https://herdr.dev/docs/socket-api/)。起 agent 现在的代码已经能调，建 worktree 还没接。token 用量现在一家都没读，手机也还看不了电脑上的 worktree，第三期补。

## 上线和回滚怎么做

部署文件单独放一个 Git 仓库，镜像版本号写在文件里。上线就是你点了以后，由程序改这一行、推上去，再让 Komodo 部署。单独放，改版本号就不会又触发一次构建，也不用碰项目的 main。Komodo [没有现成的回滚](https://docs.rs/crate/komodo_client/2.1.0/source/src/api/execute/stack.rs)，所以回滚就是改回上一版再部署一次。这样给它执行权限就够，不用给改配置的权限。

以后加别的部署方式，也走一个通用接口，各自写明会什么。下一个候选是 SSH 加 Docker Compose。
