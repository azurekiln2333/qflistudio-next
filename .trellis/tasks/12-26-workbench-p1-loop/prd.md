# 第一期：项目清单和从改代码到合并的一圈

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

打开就是合好的项目清单。对一个网页或 Flutter 安卓项目说一句话，AI 改、GitHub 构建、失败自己修、所有者试用后合并。

## 先后关系

只支持 GitHub。底层部分已开工：GitHub 登录续期和推送、托管平台接口、账号项目清单。界面等 12-26-workbench-ui 定稿。

## 要求

- 首页只有一张项目清单，云项目和本地项目不再分两类。每行写明下载状态、大小、分支。
- `lib/host` 有 `GitHost` 接口，GitHub 走它，没有绕过它的特例。
- 登录会续期。续期失败只停当前卡片，重新登录后接着做。
- 推送用已登录的账号，不再弹框要用户名和令牌。
- 提交、推送、查构建由程序做，模型只改代码和读日志。
- 同一处连着 3 次构建没过就停下问。
- 任务进度卡：做完一步打一个勾，电脑在右上角，手机收成「3/7」。
- 合并由人点，点完 6 秒内能撤销。
- `server` 加两张小表：项目清单、卡片归属。字段见 `research/loop-walkthrough.md`。

## 不做

- 锁屏后继续改
- 带队
- 上线
- 一个项目同时跑几件事
- GitHub 以外的平台
- iPhone 安装包

## 验收

- [ ] 拿一个真实网页项目，从手机说一句话走到合并，故意让第一次构建失败。
- [ ] 拿一个 Flutter 安卓项目，装上构建出的测试包，再装第二次，不用先卸载。
- [ ] 两台设备同时打开一张卡，只有一台能改。
- [ ] 令牌过期后接着做，卡片和改动都在。
- [ ] `../12-26-project-workbench/security.md` 里标「第 1 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/loop-walkthrough.md`
- `../12-26-project-workbench/research/status-hosts-and-backup.md`
