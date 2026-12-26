# Cloudflare Tunnel 和 LocalMCP

> 来源：2026-12-26 与项目所有者定的方案。文中「你」指项目所有者。先读 `../prd.md`，那里写明哪些是所有者定的、哪些是默认。

## Cloudflare Tunnel 给每台电脑开一条，要什么

| 问题 | 查到的 |
| --- | --- |
| 免登录的临时隧道能用吗 | 不能长期用。[官方写明](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/)只供测试，地址每次都变，不保证在线 |
| 要什么 | 一个域名，DNS 放在 Cloudflare。每台电脑一条隧道、一个随机的子域名 |
| 用谁的账号 | 先用你的，只给你自己的电脑开。别人想用，填他自己的 Cloudflare 隧道令牌 |
| 多少钱 | 一个账号[免费 1000 条](https://developers.cloudflare.com/tunnel/features/tunnels-for-platforms/)，超出每条每月 4.5 美元。关着的也算 |
| 用你的账号给所有用户开，风险在哪 | 有人能拿这条隧道架别的网站，挂的是你的域名。对外开放前，要能限量和一键停掉 |
| 长时间连着会断吗 | 会。[没数据就会被关](https://developers.cloudflare.com/network/websockets/)，Cloudflare 重启也会断，所以要定时发心跳、自动重连 |
| 国内 | 国内节点[只给企业版，还要备案](https://developers.cloudflare.com/china-network/)。普通账号走国外节点，[有人说慢、会断](https://v2ex.com/t/941418)，那是 2023 年的帖子 |

**怎么测：** 拿你家里的电脑开一条隧道，手机分别用移动、联通、电信和 Wi-Fi 连。每种连 10 分钟，记下连上要多久、来回要多少毫秒、断了几次，再跟中继比。第二期动手前先测，慢就把中继排到前面。

## LocalMCP 是怎么做的

- **临时地址：** 它按顺序试几家公共隧道，断了自动重连。这几家的服务器都看得到内容。
- **固定地址：** 绑自己的 Cloudflare 域名、用 Tailscale Funnel，或者在自己的 VPS 上装 FRP。
- **手机：** 扫电脑上的二维码，打开它的网页工作台，能搜会话、改文件、开终端。
- **多 agent：** 几个统一的命令，列出各家 agent、派活、取结果。跟 QFLI 用 Herdr 带队是同一个思路。
- **许可证：** Apache 2.0，要保留它的 NOTICE 文件。[能放进 GPL v3 的项目](https://www.apache.org/licenses/GPL-compatibility.html)，`qflistudio-next` 正好是。`qflistudio-core` 现在没有许可证文件，别把代码放那里。

只读了[它的说明](https://github.com/ssesweb/local-mcp)，没有安装或运行。说明里没写跑命令前会不会先问你。
