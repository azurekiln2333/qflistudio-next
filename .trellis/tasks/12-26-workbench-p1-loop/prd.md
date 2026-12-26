# 第一期：项目清单和从改代码到合并的一圈

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

打开就是合好的项目清单。对一个网页或 Flutter 安卓项目说一句话，AI 改、GitHub 构建、失败自己修、所有者试用后合并。

## 先后关系

只支持 GitHub。界面等 12-26-workbench-ui 定稿。鸿蒙等 12-26-workbench-ohos-storage 做完再加入。

## 底层已经写好，别重写

2026-12-26 写完，所有者叫停了写代码。当天所有者点头，core 的三个 PR 已合并进 core `main`（`31aefb8`），12 项检查全绿，[run 51950844326](https://github.com/azurekiln2333/qflistudio-core/actions/runs/51950844326)。server #3 没合并。所有者说开工之前，不写代码，不跑构建。

| PR | 内容 | 状态 |
| --- | --- | --- |
| [core #13](https://github.com/azurekiln2333/qflistudio-core/pull/13) | GitHub 登录续期，用已登录的账号推送 | 已合并，`66a1ae7` |
| [core #14](https://github.com/azurekiln2333/qflistudio-core/pull/14) | `lib/host` 接口和 GitHub 适配器 | 已合并，`ba73e90` |
| [core #15](https://github.com/azurekiln2333/qflistudio-core/pull/15) | 账号项目清单：模型、合并、本机状态、同步 | 已合并，`31aefb8` |
| [server #3](https://github.com/azurekiln2333/azurekiln-qfli-server/pull/3) | 项目清单表和接口 | 没合并，`ba1e84c` 全绿 |

- server #3 只有项目清单。工作区表和卡片归属表还没做，要另开 PR 补。
- 交接记录：core `main` 的 [`.trellis/tasks/12-26-phase1-foundation/implement.md`](https://github.com/azurekiln2333/qflistudio-core/blob/main/.trellis/tasks/12-26-phase1-foundation/implement.md)。先读它再动手。它写在合并之前，合并状态以上面的表为准。
- 合 server #3 前先备份数据库，再等所有者点头。
- next 还锁着旧的 `CORE_REF`，现在的 App 不受影响。换新版要所有者点头。

## 要求

- 首页只有一张项目清单，云项目和本地项目不再分两类。每行写明下载状态、大小、分支。
- 首页「项目」「工作区」并排。工作区能新建、改名、加减成员、设主项目、打开、删除，跟账号同步。现有 `lib/workspace/` 接着用，旧文件照读。
- `lib/host` 有 `GitHost` 接口，GitHub 走它，没有绕过它的特例。
- 登录会续期。续期失败只停当前卡片，重新登录后接着做。
- 推送用已登录的账号，不再弹框要用户名和令牌。
- 提交、推送、查构建由程序做，模型只改代码和读日志。
- 同一处连着 3 次构建没过就停下问。
- 任务进度卡：做完一步打一个勾，电脑在右上角，手机收成「3/7」。
- 合并由人点，点完 6 秒内能撤销。
- `server` 加两张小表：项目清单、卡片归属。字段见 `research/loop-walkthrough.md`。工作区再加一张：工作区编号、账号、名字、成员的项目编号和顺序、主项目、版本号、改动时间。规则跟项目清单一样。

## 不做

- 锁屏后继续改
- 带队
- 上线
- 一个项目同时跑几件事
- 一张卡改几个仓库
- 鸿蒙，和网页、Flutter 安卓以外的构建模板
- GitHub 以外的平台
- iPhone 安装包

## 验收

- [ ] 拿一个真实网页项目，从手机说一句话走到合并，故意让第一次构建失败。
- [ ] 拿一个 Flutter 安卓项目，装上构建出的测试包，再装第二次，不用先卸载。
- [ ] 两台设备同时打开一张卡，只有一台能改。
- [ ] 三个项目合成一个工作区，另一台设备能看到并打开，其中一个没下载也能开。删掉工作区，三个项目都还在。
- [ ] 令牌过期后接着做，卡片和改动都在。
- [ ] `../12-26-project-workbench/security.md` 里标「第 1 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/loop-walkthrough.md`
- `../12-26-project-workbench/research/status-hosts-and-backup.md`
