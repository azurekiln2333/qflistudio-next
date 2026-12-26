# 第二期：登录就互联，放下手机也能跑

父任务：`../12-26-project-workbench/prd.md`。先读它，里面写明哪些是所有者定的、哪些是默认。

## 目标

登录同一个账号，手机看到并控制电脑上的 Herdr、终端和各家 agent。锁屏后 AI 在电脑或 VPS 上接着改。

## 先后关系

依赖第一期的卡片归属和每步存档。端到端加密、设备名单和移走设备要先做完，遥控才能发布。

## 要求

- 登录后设备自己出现，不用填地址。新电脑第一次要用旧设备扫码允许。
- 选路顺序：同一网络、Cloudflare Tunnel、自己的中继。界面写明走的哪条，也能手动固定。
- 手机和电脑之间端到端加密，中继和隧道只看到密文。
- 移走一台设备，正连着的立刻断。
- 电脑上能单独关掉「允许手机开终端」。开终端前手机要过指纹或面容。
- 锁屏时自动把卡片交给在线的电脑或 VPS，一张卡同一时间只归一台。
- 内置 AI 拆出不带界面的程序，能在小 VPS 上跑。
- 做好、要选、卡住时手机收到通知。通道、内容和没通道时的做法照 `../12-26-project-workbench/research/notifications.md`。

## 不做

- 各平台登录同步
- 给网页版 ChatGPT 用的 MCP 入口

## 验收

- [ ] 先量内存：不带界面的内置 AI 和 `companion/remote_agent` 在 2 核 2 GB 上占多少。
- [ ] 先测网络：移动、联通、电信、Wi-Fi 各连隧道 10 分钟，记连接时间、来回毫秒、断线次数，跟中继比。隧道慢就把中继排前面。
- [ ] 说完锁屏，电脑接手，改动不丢、不重复。
- [ ] iPhone 和鸿蒙应用关着时，1 分钟内收到通知。抓推送请求，里面没有项目名、卡片标题和对话。
- [ ] `../12-26-project-workbench/security.md` 里标「第 2 期」的每一条都通过。

## 参考

- `../12-26-project-workbench/design.md`
- `../12-26-project-workbench/security.md`
- `../12-26-project-workbench/research/connection-and-localmcp.md`
- `../12-26-project-workbench/research/signin-and-encryption.md`

## 动手前

补 `design.md` 和 `implement.md`，再把 `task.json` 的状态改成 `in_progress`。
