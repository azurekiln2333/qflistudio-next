# 第五期：多平台备份和登录同步

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

一个主仓库，其他平台单向备份。新设备扫码后各平台不用再登录，一次恢复全部仓库和远端。

## 先后关系

依赖第二期的设备名单和加密钥匙。动手前先修绿 qflistudio-git-manager 的 PR #1。

## 要求

- 通用 Git 接口：填地址和令牌就能当备份，不改代码。
- 先做 Gitee 和 CNB，再做 GitLab。GitCode 先走通用 Git。
- 一条账号规则管所有仓库，单个项目能另外改。第一次建仓库前先列给人看。
- 电脑按对比补齐备份，哪台关机都有另一台补。
- 各平台登录在设备上加密后同步，服务器打不开。GitHub 和 GitLab 续期一次只让一台做。
- 三种登录方式：一键授权、访问令牌、SSH 密钥。SSH 私钥每台一把，不同步。

## 不做

- 合并请求和议题的备份
- Git LFS 备份，第一版只标出来

## 验收

- [ ] 新电脑登录、扫码、点一次恢复，仓库和远端都对，不用再登录任何平台。
- [ ] 备份平台上的分支被人改过，程序停下问，不覆盖。
- [ ] 两台设备同时续期，都不掉线。
- [ ] `../12-26-project-workbench/security.md` 里标「第 5 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/signin-and-encryption.md`
- `../12-26-project-workbench/research/status-hosts-and-backup.md`

## 动手前

补 `design.md` 和 `implement.md`，再把 `task.json` 的状态改成 `in_progress`。
