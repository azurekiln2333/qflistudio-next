# 各平台登录方式和加密

> 来源：2026-12-26 与项目所有者定的方案。文中「你」指项目所有者。先读 `../prd.md`，那里写明哪些是所有者定的、哪些是默认。

## 各平台的登录方式

| 平台 | 一键授权 | 令牌多久过期 | SSH | App 能替你登记 SSH 公钥吗 |
| --- | --- | --- | --- | --- |
| GitHub | 设备码，已有 | 8 小时，能续，半年不用要重登 | 能，22 端口被封可[走 443](https://docs.github.com/en/authentication/troubleshooting-ssh/using-ssh-over-the-https-port) | [能](https://docs.github.com/en/rest/users/keys)，要「Git SSH keys 写」权限 |
| GitLab | [设备码](https://docs.gitlab.com/api/oauth2/) | 约 2 小时，能续 | 能，也能[走 443](https://docs.gitlab.com/user/gitlab_com/) | [能](https://docs.gitlab.com/api/user_keys/) |
| CNB | 有，应用要[先过审核](https://docs.cnb.cool/zh/oauth/developer.html) | 8 小时，能续 180 天 | [不支持](https://docs.cnb.cool/en/guide/git-access.html) | 不用 |
| Gitee | [要应用密钥](https://gitee.com/api/v5/oauth_doc)，先不用 | 一键授权的是 1 天 | 能，没查到能不能走 443 | 能 |
| GitCode | [要应用密钥](https://docs.gitcode.com/docs/apis/oauth)，先不用 | 文档没写清 | 能，没查到能不能走 443 | 没找到接口，要[自己贴](https://docs.gitcode.com/docs/users/new-ssh) |

同一个人在自己的几台设备上用一个登录，[GitHub](https://docs.github.com/en/site-policy/github-terms/github-terms-of-service) 和 [CNB](https://docs.cnb.cool/en/saas/terms.html) 的条款都只要求账号本人用，没限制设备数。Gitee 没写。GitLab 和 GitCode 的还没核对。

## 登录信息怎么加密

- **用现成的库：** libsodium，App 用 [sodium](https://pub.dev/packages/sodium)，电脑连接程序用 sodium-native。不自己写算法。
- **怎么加密：** 账号有一把随机钥匙，令牌用它加密。每条带版本号，服务器拿旧的来充数，设备能发现。
- **新设备加入：** 二维码里有新设备的公钥和一次性口令，几分钟过期。钥匙用这把公钥封好再传，两边用口令互相核对。
- **钥匙放哪：** 各系统自带的安全存储。鸿蒙版还没接上，要先补，补好前鸿蒙连不了这些平台。没界面的 VPS 没有这种存储，只能放在只有本人能读的文件里。
- **续期做到一半断了：** 新令牌先存本机再上传。真丢了，重新授权一次。
