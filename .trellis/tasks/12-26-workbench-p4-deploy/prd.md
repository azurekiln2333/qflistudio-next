# 第四期：合并后上线到自己的服务器

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

项目绑一个部署位置。合并后点一下上线，盯 5 分钟，坏了能回滚，再开新卡交给 AI。

## 先后关系

依赖第一期。先支持 Komodo。

## 要求

- 上线、重启、回滚都由人点。
- 部署文件单独放一个仓库，镜像写固定版本号，不用会变的标签。
- 回滚就是改回上一版再部署一次。改了数据库结构的，上线前单独提醒并先备份。
- 日志先遮掉密钥再给 AI。AI 只有看日志的权限。
- 平时服务挂了，告警进 QFLI，开一张新卡，AI 只查原因。

## 不做

- 另做一套运维面板
- 自动上线

## 验收

- [ ] 拿一个不要紧的服务，上线一个坏版本，看到卡片变红，回滚后恢复，再让 AI 修好重新上线。
- [ ] `../12-26-project-workbench/security.md` 里标「第 4 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/agents-and-deploy.md`

## 动手前

补 `design.md` 和 `implement.md`，再把 `task.json` 的状态改成 `in_progress`。
