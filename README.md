# Bililive-go-cw Android 客户端

对应 [`zhuliuyi/Bililive-go-cw`](https://github.com/zhuliuyi/Bililive-go-cw) 的轻量原生 Android 客户端（Kotlin + Jetpack Compose + Material 3），专注通过 NAS / 内网穿透地址远程完成直播间的登录与基本增删改查管理。

## 功能

- **连接服务器**：输入 HTTPS / HTTP 地址（未填协议时默认补全 `https://`），自动检测服务端是否开启密码认证
- **密码登录**：对接服务端 `/api/auth/login`，通过持久化 `bililive_session` Cookie 保持登录态
- **直播间列表与筛选**：下拉刷新、搜索（主播名 / 备注 / 标题 / 平台 / 链接）、按状态筛选（全部 / 录制中 / 开播中 / 监控中 / 已停止）
- **添加直播间**：填写链接，可选立即开启监控、仅开播提醒模式
- **编辑直播间**：修改自定义备注名、置顶、监控开关、仅开播提醒、仅录制音频
- **删除直播间**：二次确认后删除
- **快捷操作**：开关监控、单条强制刷新状态、开播中/录制中直接启停录制

不包含录像播放、文件管理、弹幕查看等复杂功能，保持界面简单直接。

## 对接的服务端接口

无需修改 `Bililive-go-cw` 服务端，直接使用现有接口：

- `GET /api/auth/status`、`POST /api/auth/login`、`POST /api/auth/logout`
- `GET /api/info`
- `GET /api/lives`、`POST /api/lives`、`DELETE /api/lives/{id}`
- `PATCH /api/config/rooms/id/{id}`
- `GET /api/lives/{id}/start|stop|forceRefresh`
- `POST /api/lives/{id}/startRecord`、`POST /api/lives/{id}/stopRecord`

## 构建

```bash
gradle assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。推送到 `main` 分支后，GitHub Actions 也会自动构建并上传 Debug APK Artifact。
