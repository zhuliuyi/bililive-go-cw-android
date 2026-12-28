# Bililive-go-cw Android 客户端

对应 [`zhuliuyi/Bililive-go-cw`](https://github.com/zhuliuyi/Bililive-go-cw) 的轻量原生 Android 客户端（Kotlin + Jetpack Compose + Material 3），专注通过 NAS / 内网穿透地址远程管理直播间与监控录制状态（不包含录像播放、文件管理等重型功能）。

## 功能特性

- **多服务器管理与切换**：支持同时收藏外网穿透地址（HTTPS）与局域网直连地址（HTTP），一键切换
- **密码登录与会话保持**：对接 `/api/auth/login`，通过持久化 `bililive_session` Cookie 保持登录态，支持修改登录密码与退出登录
- **SSE 实时状态同步**：前台自动订阅 `/api/sse`，开播/录制/列表变更自动刷新，切后台自动断开省电，支持内网穿透断线指数退避重连
- **直播间管理**：
  - 列表自动按「置顶 → 录制中 → 开播中 → 监控中 → 已停止」排序，支持搜索、状态筛选、下拉刷新
  - 支持**单条或多行批量添加**直播间（可选立即监控 / 仅开播提醒）
  - 一键开关监控、直接启停录制、强制刷新状态、编辑配置（备注名/置顶/仅提醒/仅音频）、删除直播间
- **房间详情抽屉**：点击任意直播间卡片可查看概览、复制链接、**切换清晰度/流**、查看最近 **150 行房间日志** 以及 **开播/改名历史**
- **服务器状态概览**：查看服务端版本、SSE 实时连接状态、FFmpeg 就绪状态（异常可一键重试）、OpenList 云上传状态

## 版本与发布规范

- 每次功能迭代或修复发布前，**必须递增** `app/build.gradle.kts` 中的 `versionCode`（+1）和 `versionName`（语义化版本）。
- 推送 `v*` 标签（例如 `git tag v0.2.0 && git push origin v0.2.0`）后，GitHub Actions 会自动运行单测、构建 R8 压缩后的可安装 APK，并在 **Releases** 页面直接发布供下载。

## 本地构建

```bash
gradle testDebugUnitTest --no-daemon
gradle assembleRelease --no-daemon
```
