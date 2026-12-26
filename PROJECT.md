# Ayato Clock 项目记录

- 包名: com.adrian.ayatoclock
- 技术栈: Kotlin + Jetpack Compose + Material 3 (Material You 动态取色), minSdk 26, target/compileSdk 36
- 目标设备: Adrian 的魅族 21 Note (Android 16)
- 许可证: 本项目原创实现, Apache-2.0; 参考项目见 RESEARCH.md, 未整段复制 GPL 代码
- 发布: GitHub (待建仓) + 本地 APK

## 迭代
- v0.1 时钟/世界时钟/模拟表盘骨架
- v0.2 闹钟 (精确闹钟/重复/贪睡/全屏响铃/开机恢复)
- v0.3 秒表(计圈) + 计时器(预设/进度/后台响铃)
- v0.4 屏显时钟 (全屏/常亮/AMOLED/防烧屏位移) + 系统屏保 DreamService
- v1.0 桌面小部件 + 单元测试 + 发布
- v1.1 审计后小修 (见 CHANGELOG)

## 待真机确认
- Flyme 后台限制下闹钟准时性、锁屏全屏响铃、屏保入口、动态取色效果
- v1.2 音乐: MediaSession 连接其他音乐软件 + LRCLIB 同步歌词 + 本地音乐播放; 屏显显示歌词行
- 发布到 GitHub (Adrian 要求)

## 发布记录
- GitHub: https://github.com/boxuanyang6-ux/ayato-clock (公开, main)
- v1.0.0 APK sha256 d3173ce149a8c5525f539207bd2b856a8830bf240d15bd17ebc449776f6acd43
- v1.1.0 APK sha256 5619ba04e55c3f38e091ce2a3be7ead70c02a1fc3b556a2dceeb67ad4ec55af8
- 单元测试 5 个全过; 签名 v2 验证通过; 零 Java 文件
- 注意: gradle-wrapper.jar 为二进制, 未随快照推送, 仓库内 gradlew 需补 jar 才能用
