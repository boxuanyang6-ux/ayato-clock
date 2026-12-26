# 开源时钟项目调研 (2026-12-26)

GitHub `topic:alarm-clock` 共 298 个仓库, 不可能逐个看完; 下表为头部项目 + F-Droid 在架代表作,
通过 GitHub 搜索与 F-Droid/IzzyOnDroid 目录核对。星数为调研当日 GitHub 数据。

| 项目 | 星数 | 语言 | 许可证 | 学什么 |
|---|---|---|---|---|
| vicolo-dev/chrono | 1835 | Dart/Flutter | GPL-3.0 | 四合一信息架构、闹钟日期范围、数学题关闭 |
| BlackyHawky/Clock | 1268 | Java | GPL-3.0 | AOSP DeskClock 完整功能、AMOLED、屏保、小部件、无网络权限 |
| FossifyOrg/Clock | 748 | Kotlin | GPL-3.0 | 极简、离线、权限克制、渐响闹钟、贪睡设置 |
| you-apps/ClockYou | 725 | Kotlin/Compose | GPL-3.0 | MD3 + 动态取色、Material You 小部件、隐私优先 |
| yuriykulikov/AlarmClock | 624 | Kotlin | 待核 | 老牌闹钟可靠性、跳过下一次 |
| SimpleMobileTools/Simple-Clock | 627 | Kotlin | GPL-3.0 | Fossify 前身, 世界时钟与小部件 |
| kaku2015/WeatherAlarmClock | 549 | Java | 待核 | 天气闹钟 (本项目不做, 需网络) |
| sweakpl/qralarm-android | 364 | Kotlin | 待核 | 扫码关闭闹钟 (后续候选) |
| fennifith/Alarmio | 340 | Java | 待核(已归档) | 设计与可读性、网络电台 |
| ahudson20/whakaara | 51 | Kotlin/Compose | MIT | Compose+Room 闹钟结构 |
| yassineAbou/Clock | 41 | Kotlin/Compose | Apache-2.0 | Compose 四合一、WorkManager 计时 |
| SysAdminDoc/AlarmClockXtreme | 66 | Kotlin/Compose | Apache-2.0 | 精确调度、关闭挑战 |
| firebirdberlin/nightdream | 48 | Java | 待核 | 床头屏显时钟、夜间模式 |

F-Droid 还在架: Chrono, Clock You, Clock (BlackyHawky), Fossify Clock, MA Clock,
LunaDial, NightDream, NFC Alarm Clock, QRAlarm, Shake Alarm Clock, Suntimes 等。

## 结论 (本项目取舍)
- 采用: 四合一 + 世界时钟 + 屏显/屏保 + 小部件 (AOSP/Chrono/ClockYou 共识功能集)
- 采用: 离线、无广告、无网络权限 (Fossify/ClockYou 隐私路线)
- 采用: Material You 动态取色 + 深色/AMOLED (ClockYou/BlackyHawky)
- 暂缓: 扫码/数学题关闭、天气、网络电台 (需要额外权限或网络, 列入后续迭代候选)
- 代码: 原创实现; GPL 项目只学功能与交互, 不复制代码, 避免许可证传染
