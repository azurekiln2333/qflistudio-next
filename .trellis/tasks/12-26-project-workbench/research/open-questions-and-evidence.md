# 还没确认的，和代码依据

> 来源：2026-12-26 与项目所有者定的方案。文中「你」指项目所有者。先读 `../prd.md`，那里写明哪些是所有者定的、哪些是默认。

## 还没确认的

- 没确认 GitCode 的仓库额度和镜像规则，它的镜像说明页打不开。建个测试仓库推一次就知道。
- 没查到 Gitee 和 CNB 的接口次数限制，也没看到 CNB 写明私有仓库是否免费。第五期动手前各跑一次测试。
- 从 App 里替用户开他自己的 Codespaces，条款没有直接说行不行。第六期前去问 GitHub。
- `remote_agent` 和不带界面的内置 AI 在 2 核 2 GB 上吃多少内存，没测过。Codex 和 Pi 也没测。第二期第一件事就是量这个。
- 苹果上架有风险。2026 年 3 月苹果卡过 Replit 的更新，要求它[用外部浏览器打开预览](https://www.macrumors.com/2026/03/18/apple-blocks-updates-for-vibe-coding-apps/)。要上 App Store，iPhone 版预览也照这个做。

- 没连过真实的 Komodo。第四期先拿一个不要紧的服务，把上线、弄坏、回滚走一遍。
- GitHub 文档写同一个应用给同一个人最多发 10 个令牌，没写明算不算 GitHub App。登录加密同步以后大家共用一个，就碰不到这个数。

## 代码依据

以 12 月 26 日的 main 为准，只读了代码，没有改动任何仓库。

- 项目按本机文件夹路径记：core `lib/models/project.dart`
- 仓库和本地项目的对应已经有了：core `lib/github/github_project_links.dart:26`
- 手机推送另外弹框要令牌：core `lib/pages/git/git_local_view.dart:949`
- 登录只存访问令牌，`lib/github` 里没有刷新令牌的处理；[GitHub 默认 8 小时过期](https://docs.github.com/en/apps/creating-github-apps/authenticating-with-a-github-app/refreshing-user-access-tokens)
- 内置 AI 没有提交、合并请求和构建工具：core `lib/vibe_coding/vibe_tools.dart:876`
- 自己填 AI 接口和密钥已经支持：core `lib/vibe_coding/vibe_agent_facade.dart:1582`
- 上次改版为什么退回：next `.trellis/tasks/11-12-agents-workbench/research/F-rework-audit.md`
- 费用和条款：[Actions 计费](https://docs.github.com/en/billing/concepts/product-billing/github-actions)、[Codespaces 计费](https://docs.github.com/en/billing/concepts/product-billing/github-codespaces)、[GitHub 附加条款](https://docs.github.com/en/site-policy/github-terms/github-terms-for-additional-products-and-features)、[应用权限表](https://docs.github.com/en/rest/authentication/permissions-required-for-github-apps)

- 仓库列表现在没留大小、是否复刻和最近推送：core `lib/github/github_api.dart:247`
- 云项目已经有「没缓存、缓存中、已缓存、失败」四种状态可以直接用：core `lib/models/cloud_project.dart`
- 云项目现在是并进本机列表里的另一类：core `lib/store/project_store.dart:694`，区分两类的判断散在 18 个文件里，所以先在上面加一层，不一次全改

- Codex 和 ACP 的步骤已经能读：core `lib/harness/protocol/codex.dart:1164`、`acp.dart:769`；Pi 只读扩展给的：`pi.dart:1639`
- 内置 AI 的步骤最多 20 条：core `lib/vibe_coding/vibe_plan.dart`
- 手机看电脑上的 worktree 现在报不支持：core `lib/remote_control/models/protocol.dart:380`
- 看门狗的默认规则照你自己写的：next `.trellis/tasks/12-02-product-rollout/prd.md` 第 0 节
- 手机上的 Git 没编进 SSH：git `native/CMakeLists.txt:120`
