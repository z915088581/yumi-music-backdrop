# YUMI MUSIC Android 1.0.0

原生 Android 车机播放器第一版，五平台官方音源，彻底移除 SPlayer / UnblockNeteaseMusic 解灰链路。

![预览](https://raw.githubusercontent.com/z915088581/yumi-music-android/main/docs/preview-android.png)

> 预览为按 v1.0.0 实际布局绘制的界面示意，实机效果以 APK 为准。

## 安装

下载 `YUMI-MUSIC-1.0.0.apk`，直接安装。

- 包名：`yumi.music`
- versionName：`1.0.0`
- minSdk 17（Android 4.2+） / targetSdk 24（Android 7.0+）
- 横屏车机布局，同时适配手机竖屏

## 本版内容

- 五源官方接口：网易云 / 酷狗 / 酷我 / QQ音乐 / 汽水音乐
- 删除 SPlayer 中转、UnblockNeteaseMusic 解灰、第三方聚合线路
- 保留「自填接口」入口，可填自己的 `/api/search`、`/api/play`、`/api/lyric`
- 来源标签、跨源官方回退、收藏/歌单/最近播放持久化 source/sid
- 汽水音乐：官方无公开搜索，支持粘贴分享链接/`track_id` 解析与官方试听流

## 已知限制

- 汽水音乐搜索需粘贴分享链接或曲目 ID；播放为官方试听流，约 60 秒
- 酷我歌词接口不稳定时显示“暂无歌词”
- 当前云构建环境无 KVM，未做模拟器安装跑测；APK 编译与签名校验已通过

## 验证

- `./gradlew :app:assembleRelease` 构建通过
- APK 签名校验通过
- 网易 VIP 曲跨源回退 QQ 实测成功
