# 时光时钟 Ayato Clock

一款 Kotlin + Jetpack Compose 写的安卓时钟: 时钟、闹钟、秒表、计时器、屏显时钟、音乐与歌词, 一体成型。

## 功能

- **时钟**: 模拟表盘 + 数字时钟, 世界时钟(18 个城市可选), 下个闹钟提示, 24 小时制/秒显示可调
- **闹钟**: 精确闹钟(AlarmManager.setAlarmClock)、星期重复、标签、振动、贪睡 5 分钟、
  锁屏全屏响铃、开机/改时区自动恢复
- **秒表**: 计圈、圈速差
- **计时器**: 预设与滑杆、进度环、切到后台到时照样响铃
- **屏显时钟**: 全屏常亮大时钟, 数字/模拟/AMOLED 省电三种样式, 防烧屏微移, 亮度调节;
  可设为系统屏保(DreamService); 桌面小部件
- **音乐**: 扫描并播放本地音乐(搜索、随机、单曲/列表循环、进度拖动、后台播放通知);
  通过系统 MediaSession 连接 QQ音乐/网易云/Spotify 等其他音乐软件, 读取正在播放并控制;
  歌词按歌名从 LRCLIB 匹配同步歌词, **时间与歌词同屏显示**(音乐页顶部时钟 + 屏显时钟)
- **外观**: Material 3 + Material You 动态取色, 深色模式跟随系统, 无广告

## 权限说明

| 权限 | 用途 |
|---|---|
| 精确闹钟 / 通知 / 全屏通知 | 闹钟与计时器准时响铃 |
| 音乐和音频 | 扫描本地歌曲 |
| 通知使用权(可选) | 读取其他音乐软件的 MediaSession 播放状态, 不读通知内容 |
| 网络 | 向 LRCLIB 查询歌词 |

## 构建

需要 JDK 17、Android SDK 36。

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

minSdk 26, targetSdk 36。

## 参考与致谢

功能与交互参考了这些开源项目(调研见 [RESEARCH.md](RESEARCH.md)):
Chrono、BlackyHawky/Clock(AOSP DeskClock 系)、Fossify Clock、ClockYou、QRAlarm、Whakaara。
本项目为原创实现, 未复制 GPL 项目代码。歌词数据来自 [LRCLIB](https://lrclib.net)。

## 许可证

Apache License 2.0, 见 [LICENSE](LICENSE)。
