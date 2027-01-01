# 开发记录 · PersonalWorkbench（个人工作台）

> 面向接手开发者的项目手册。读完之后应当能：说清这个项目是什么、在本机把它跑起来、找到任何一处功能的代码、避开已经踩过的坑。
> 最后更新：2027-01-01 19:25 · 当前交付：`app/build/outputs/apk/release/app-release.apk`（10,589,402 bytes）

---

## 0. 30 秒了解这个项目

一个**只给一个人用、只装在一台安卓 17 手机上**的本地工作生活 App：把「今天要做什么、随手要记什么、哪些 QQ 消息不能漏」集中在一处。

- 目标设备：`PPG-AN00`，Android 17 / SDK 37；启动默认进首页，冷启动约 76–230ms。
- 五个底部 Tab：首页、计划、备忘、提醒、设置；所有添加/编辑用底部弹层，页面层级最多两层。
- 应用名「提醒」，自适应液态玻璃水滴图标；视觉为 ghn-ui 流体玻璃风格（见第 7 节与 `ACCEPTANCE.md` 第七节）。
- 硬性约束：**无登录、无账号、无云数据库、无服务器、不部署、不上架、App 不发起任何网络请求**；数据只存在手机本机，离线完整可用；交付物是可直接安装的 APK。
- 技术本质：单 module 原生 Android，Kotlin + Jetpack Compose(M3) + Room + DataStore + NotificationListenerService + SAF 备份 + VibrationEffect；**没有任何网络/云 SDK**。
- 当前状态：功能已定稿并交付，**149 个单元测试 / 20 个测试类全绿**；后台提醒由常驻前台服务 `AlertService` + CPU 唤醒锁 + `AlertDispatcher` **同步派发**（通知回调里不跑协程、不读磁盘）+ 内存快照 `AlertConfig` 保障，循环波形由系统 VibratorService 独立播放，支持三态响铃（关闭 / 普通 / 强制），**QQ 与微信共用同一套白名单提醒链路**。剩余工作主要是需要真人/真机配合的验证，见第 6 节。

一句话区分模块（这是产品设计的硬要求，不是「同一个任务列表换名字」）：
- **计划**：有时间段、优先级、完成状态、完成后折叠、未完成顺延明天。
- **备忘**：无时间、无分类、无完成态，即输即存、搜索、置顶、相对时间。
- **提醒**：只有白名单里的人/群来 QQ 消息才震动，其余静默。

---

## 1. 版本与开发脉络

| 时间 | 阶段 | 产物 / 结论 | 记录位置 |
| --- | --- | --- | --- |
| 2026-12-28 上午 | 需求澄清、页面结构与交互设计 | 5 Tab 框架、首页聚合、模块差异化、3 项拍板 | `.workbuddy/memory/2026-12-28.md` |
| 上午 | PRD 定稿 | `PRD.md` 10 节 + 21 条验收标准 | `PRD.md` |
| 上午 | 开发计划 | 阶段 0–8（最高风险的 QQ 监听/震动最小 demo 先行） | memory 日志 |
| 中午 | 阶段 0–8 开发完成 | 89 例测试、首个 release APK、21 条逐项核对 | `ACCEPTANCE.md` 一~三节 |
| 13:15–14:00 | 真机无线调试验收 | 18/21 条通过；修「通知使用权状态滞留」缺陷，测试 89→91 | `ACCEPTANCE.md` 四节 |
| 14:00–14:30 | 增强增量 | QQ 持续提醒（亮屏/循环震动/停止震动通知/自检）+ 玻璃质感 UI | `PRD.md` 11 节 |
| 15:00 | 增量收尾 | 108 例全绿、更正文档、真机自检链路硬证据 | `ACCEPTANCE.md` 五节 |
| 15:15–15:45 | 界面交互增强（不改功能） | 弹簧指示器、按压缩放、左滑揭示、列表进出动画、进度条平滑 | `ACCEPTANCE.md` 六节 |
| 16:00 | 交接文档 | `DEVELOPMENT.md` 项目手册 | 本文 |
| 16:55 | ghn-ui 视觉复刻 + 换图标改名（不改功能） | 流体玻璃视觉层、自适应水滴图标、名称「提醒」 | `ACCEPTANCE.md` 七节 |
| 17:45 | 后台全状态提醒修复 + 响铃 | 常驻前台守护 `AlertService`、`PARTIAL_WAKE_LOCK`、三态响铃；测试 108→123 例，APK 9,680,542 bytes | `PRD.md` 12 节、`ACCEPTANCE.md` 八节 |
| 17:55 | 收尾复核（仅文案） | 提醒页「停止震动」提示统一为「停止提醒」，重跑全量测试与打包、真机复核 | `ACCEPTANCE.md` 8.6 |
| 19:10 | 反复触发修复 + 微信来源 | `AlertDispatcher` 兜底派发、命中复位与自愈；QQ/微信共用白名单；测试 123→138 例 | `PRD.md` 13 节、`ACCEPTANCE.md` 九节 |
| 20:05 | 真实消息后台态修复 + 持续震动 | NLS 回调改同步派发 + 内存快照；循环波形改系统侧有限长波形；`isPlaying` 状态修复波形自然结束后不再起振；测试 138→149 例 | `PRD.md` 14 节、`ACCEPTANCE.md` 十节 |
| 20:45 | 提交 GitHub | 初始化 `main`、`.gitignore`、230 文件推送到 `13293265180/tixingAPP` | `DEVELOPMENT.md` 2.2 |
| 23:25 | 换成用户指定背景图（不改功能） | `drawable-nodpi/bg_road_dusk.jpg` 铺底 + 可读性遮罩与玻璃叠层；APK 10,573,018 bytes；真机五页与自检复核 | `PRD.md` 15 节、`ACCEPTANCE.md` 十一节 |
| 2027-01-01 19:21 | 按 Pixso 液态玻璃 + iOS 26 复刻视觉层（不改功能） | 材质分层、iOS 语义色/字阶/大标题、浮动 TabBar、iOS 开关/按钮/胶囊/进度条；APK 10,589,402 bytes；真机离线，用离屏渲染核对 | `PRD.md` 16 节、`ACCEPTANCE.md` 十二节 |
| 2027-01-01 19:51 | 第七轮真机复核闭环 | 重新配对（pairing 码）+ mDNS 轮询连上 `10.245.179.56:44375`；五页截图与自检链路通过；提醒页标题 32→28sp 去孤字 | `ACCEPTANCE.md` 12.4 |

版本说明：PRD 里的「第二版」是需求定稿范围（即最初的第一版草案经确认后的定稿）；`PRD.md` 第 11 节是交付后追加的增量，正文 1–10 节的定稿范围与约束从未改动。应用版本始终是 `versionCode 1 / versionName 1.0.0`。

---

## 2. 环境与构建（先把项目跑起来）

### 2.1 版本矩阵

| 项 | 值 |
| --- | --- |
| AGP / Gradle | 9.5.0 / 9.6.0 |
| Kotlin / Compose 插件 | 2.2.10 / `org.jetbrains.kotlin.plugin.compose` |
| Compose BOM / Material3 | 2026.02.01 / 1.4.0（动画库 1.10.4） |
| Room / DataStore | 2.7.2 / 1.1.1 |
| Gson | 2.11.0 |
| compileSdk / minSdk / targetSdk | 37 / 26 / 37 |
| JDK | 17（`C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot`） |
| Android SDK | `D:\xiazai\AndroidDev\sdk` |
| 签名 | 复用本机 debug 签名（`signingConfigs.getByName("debug")`），V2 有效，个人自用可直接安装 |

### 2.2 关键环境坑

**本机 `gradle` 不在 PATH**，必须用绝对路径：

```bash
GRADLE=/c/Users/wfgh/.gradle/wrapper/dists/gradle-9.6.0-bin/42k10rwplmzkhuboz9kdazi7s/gradle-9.6.0/bin/gradle
cd /c/Users/wfgh/WorkBuddy/spaces/2026_11_27_19-25-42
$GRADLE :app:testDebugUnitTest :app:assembleRelease --console=plain
```

- 强制全量重跑（改过核心代码时）：`$GRADLE :app:testDebugUnitTest --rerun-tasks`
- 单元测试 149 例 / 20 类，0 失败 0 错误 0 跳过；约 1–3 分钟。
- `$GRADLE :app:compileDebugKotlin` 可快速验证编译。

**GitHub 提交**：远端 `https://github.com/13293265180/tixingAPP.git`（公开仓库，默认分支 `main`），凭据走已登录的 `gh.exe` credential helper。本机 schannel 吊销检查会报 `CRYPT_E_NO_REVOCATION_CHECK`（与 `curl` 需要 `--ssl-no-revoke` 同源），`git ls-remote` / `push` 需临时关闭验证，**不要写入全局配置**：

```bash
GIT_SSL_NO_VERIFY=1 git -c http.version=HTTP/1.1 push origin main
```

`.gitignore` 排除 `.gradle/` / `.kotlin/` / `.workbuddy/` / 构建中间产物 / `*.bin` 原始截屏缓存，只保留 `app/build/outputs/apk/release/app-release.apk` 作为可安装交付物。

### 2.3 校验与安装

```bash
APKSIGNER=/d/xiazai/AndroidDev/sdk/build-tools/37.0.0/apksigner.bat
AAPT2=/d/xiazai/AndroidDev/sdk/build-tools/37.0.0/aapt2.exe
$APKSIGNER verify --verbose app/build/outputs/apk/release/app-release.apk
$AAPT2 dump permissions app/build/outputs/apk/release/app-release.apk
```

权限应恒为 `VIBRATE` / `WAKE_LOCK` / `POST_NOTIFICATIONS` / `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` / `MODIFY_AUDIO_SETTINGS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，**出现 INTERNET 就是破坏了离线约束**。后三项为第三轮的常驻守护与响铃所需，仍不涉及任何网络能力。

```bash
ADB=/d/xiazai/AndroidDev/sdk/platform-tools/adb.exe
$ADB devices            # 无线调试重开后端口会变，以实际列出的设备 ID 为准
DEV="-s adb-AVAY025821001984-TR073n._adb-tls-connect._tcp"
$ADB $DEV install -r app/build/outputs/apk/release/app-release.apk
$ADB $DEV shell am start -W -n com.personal.workbench/.MainActivity
```

`gradle.properties` 里 `org.gradle.caching=true`、`parallel=true`、`android.newDsl=false`（AGP 会打印 legacy variant API 废弃警告，属已知噪声，不影响构建）。

---

## 3. 代码地图

```
app/src/main/java/com/personal/workbench/
├── WorkbenchApp.kt           Application：手动装配所有 Repository / Manager / 提醒组件
├── MainActivity.kt           ComponentActivity，setContent { WorkbenchTheme { AppRoot(app) } }
│                             onResume 调 reminderAlerter.stopAll()（回到前台即停提醒）
├── ui/                       纯表现层（iOS 26 Liquid Glass 材质分层）
│   ├── AppRoot.kt            5 Tab + Scaffold + 悬浮玻璃 TabBar + 胶囊提示条
│   ├── Glass.kt / Theme.kt   视觉 token：iOS 系统语义色、材质分层、iOS 字阶、LIGHT_ANGLE -45°
│   ├── Liquid.kt             Canvas 液态玻璃引擎：背景+遮罩、内容厚材质卡片、浮动 TabBar、iOS 开关/按钮/胶囊/进度条
│   ├── Components.kt         SectionCard / EmptyState / SwipeDeleteContainer / FormSheet / TimePickerDialog
│   ├── Motion.kt             动效规格与 pressScale / rememberPressInteraction
│   └── Factories.kt          ViewModelFactory（无 DI 框架，手动传依赖与回调）
├── feature/<模块>/
│   ├── *Screen.kt            各 Tab 的 Compose 页面
│   └── *ViewModel.kt         状态 + 业务操作（StateFlow）
├── domain/                   无 Android 依赖的纯逻辑：PlanLogic / ReminderMatcher /
│                             VibrationPatterns / AlertPolicy / RingPolicy /
│                             AlertSources / AlertConfig（提醒内存快照） / TimeText
├── data/                     Entities / Daos / AppDatabase / Repositories / SettingsStore
├── backup/BackupManager.kt   备份 JSON 的导出、校验、恢复（纯逻辑，SAF 读写在 UI 层）
└── reminder/                 后台提醒链路（与页面解耦）
    ├── QQListenerService.kt       NotificationListenerService，类名保留以维持已授权组件名；
    │                             只读 QQ / 微信通知标题，回调内同步匹配并同步派发（无协程 / 无磁盘 IO）
    ├── AlertDispatcher.kt         命中动作唯一派发入口：回调线程同步持锁 → 读内存快照 → hitNow；
    │                             命中记录等 IO 事后异步，服务不可达不影响提醒
    ├── AlertService.kt            常驻前台守护（specialUse / START_STICKY），命中编排与 5'30" 兜底
    ├── AlertWakeLock.kt           PARTIAL_WAKE_LOCK 抽象（CpuWakeLock / NoOpHold）
    ├── RingPlayer.kt              MediaPlayer 循环响铃；强制响铃走 ALARM 流并临时拉高闹钟音量
    ├── ReminderAlerter.kt         命中动作编排：hitNow 同步快速路径 + onHit 兼容路径；stopAll 统一收尾
    ├── VibrationPlayer.kt         波形播放，循环波形展开成系统侧有限长波形（自带时长上限）
    ├── ScreenWaker.kt             息屏点亮（Display.STATE_ON 判定）
    ├── ReminderNotifier.kt        heads-up 通知 +「停止提醒」action + 命中/守护两个渠道
    └── ReminderStopReceiver.kt    ACTION_STOP / ACTION_TEST / ACTION_TEST_WECHAT 广播入口
```

`app/src/main/res/drawable-nodpi/bg_road_dusk.jpg` 是用户指定的黄昏公路背景图（1264×2228，892 KB）；必须放 `-nodpi`，否则系统会按 mdpi 基准在 560dpi 屏上放大 3.5 倍导致模糊与内存暴涨。`LiquidBackdrop` 用 `ContentScale.Crop` 等比裁切铺满，再叠低透明度光学渐变、可读性竖向遮罩、45° 斜纹与网格；卡片玻璃 `Glass.panelColor` 加深到 `0x8C0B1420` 保证亮云/霞光区白字仍可读。

`WorkbenchApp.alertConfig` 是提醒链路的内存快照（`AppSettings` + 白名单 + `ready`）：由提醒页已有 Flow（`settings` / `observeWhitelist`）与 `onListenerConnected` / `MainActivity.onResume` 的一次性刷新填充；进程冷启动后首次命中若未就绪，`AlertDispatcher.snapshot()` 会做一次阻塞式预热。**不要在这里再加常驻 Room Flow**（见第 7 节 Robolectric SQLite 冲突踩坑）。

测试在 `app/src/test/java/com/personal/workbench/`（20 个测试类），分层覆盖：
- `domain/`：PlanLogic、ReminderMatcher、VibrationPatterns、AlertPolicy、RingPolicy、AlertSources、TimeText
- `feature/`：五个 ViewModel
- `data/`：RoomDaoTest（Robolectric 内存库）
- `backup/`、`reminder/`：BackupManager、ReminderAlerter、VibrationPlayer、AlertDispatcher（含响铃、唤醒锁、反复触发与服务不可达兜底用例）
- `ui/`：AppRootSmokeTest、FullFlowSmokeTest、PermissionRefreshTest（Compose UI 测试）
- `testutil/`：MainDispatcherRule、FakeStores（伪造时间递增，避免同毫秒排序不稳定）

---

## 4. 架构与数据流

**单向数据流**：`Screen → ViewModel(StateFlow) → Repository(接口) → Room / DataStore`。UI 只发意图、订阅状态，不直接碰数据库。

**装配方式**：没有 Hilt/Koin。`WorkbenchApp.onCreate()` 里手工 new 出全部依赖，`ui/Factories.kt` 用 `viewModelFactory { initializer { ... } }` 把 Repository、权限查询 lambda、震动回调传给各 ViewModel。

**几条必须维持的一致性约定**：
1. 首页**不存自己的数据**，只读聚合其他模块 + 两个快捷写入口（勾选计划、记备忘），写入直接落到对应模块，数据源唯一。
2. 设置页的「提醒总开关」与提醒页开关、首页状态卡**读同一个 `reminderEnabled`**。
3. 首页备份提醒条与设置页「最近备份时间」都读 `lastBackupAt`。
4. **后台监听与页面解耦**：`QQListenerService` 由系统绑定常驻，退出提醒页不影响提醒；页面只负责配置与展示。
5. 震动节奏只由 `VibrationPlayer` 控制，通知渠道关闭自身震动与声音，避免叠加。

**提醒链路**（不需要打开 App，第五轮修复后）：
```
QQ / 微信新通知 → QQListenerService.onNotificationPosted（系统 binder 回调线程，全程同步）
   读 EXTRA_TITLE / EXTRA_CONVERSATION_TITLE / EXTRA_SUB_TEXT / EXTRA_TEXT
   → ReminderMatcher.match(..., alertDispatcher.snapshot().whitelist)   // 内存快照，无 Room/DataStore 读
   → AlertDispatcher.dispatch：同步持 PARTIAL_WAKE_LOCK → 尽力拉起守护 → 读内存快照
   → ReminderAlerter.hitNow：校验总开关 → 息屏则亮屏 → 循环震动 → 响铃 → 通知
   → 事后 scope.launch { recordHit }（命中记录落库异步，失败不影响提醒）
停止途径：打开 App(onResume) / 通知按钮 / adb STOP_ALERT / 波形 5 分钟系统侧上限（守护服务仍常驻）
```
- 关键设计一：命中动作原先在 NLS 回调协程里跑，进程无前台优先级、无 CPU 唤醒锁，息屏/Doze 下会被冻结，因此「只有亮屏且 App 前台才有反应」。`onListenerConnected()` 里拉起 FGS、`START_STICKY` 保证被回收后重启、唤醒锁 5'30" 超时兜底。
- 关键设计二（第四轮）：FGS 被系统回收或后台启动被拒时，`startService` / `startForegroundService` 抛异常曾被 `runCatching` 吞掉，导致「前两次有效、之后各状态都没反应」。现在 FGS **只负责保活**，`AlertDispatcher` 是动作唯一入口，服务不可达也会在应用进程内执行；`ReminderAlerter` 每轮命中先 `reset()` 清掉上一轮，`stopAll()` 通过 `alertStopHook` 撤掉服务兜底定时器，`MainActivity.onResume` 每次拉起守护实现自愈。
- 关键设计三（第五轮）：**自检广播与真实消息曾经是两条路径** —— 广播直连派发，真实消息走 NLS 回调协程 + 读 DataStore/Room。息屏 Doze 下系统只给通知回调极短窗口，协程与磁盘 IO 跑不完，所以「只有打开应用时才有反应」。现在 NLS 回调内**全程同步**：白名单与偏好读 `WorkbenchApp.alertConfig` 内存快照，`AlertDispatcher.dispatch` 同步持锁并同步调 `hitNow` 把循环波形下发给系统 VibratorService；命中记录、来源前缀等 IO 全部事后异步。快照由提醒页已有 Flow + `onListenerConnected` / `onResume` 的一次性刷新维持，冷启动首次命中会做一次阻塞预热。
- 关键设计四（持续震动）：`VibrationPatterns.loopingWaveform` 把节奏重复展开成一条有限长波形（`repeatIndex=-1`，最多 300 个周期）交给系统侧独立播放，不再依赖 App 进程里的 `repeat=0` 无限循环 + Handler 定时器取消；进程被冻结也不会提前停震。相应地 `AlertVibrator.isPlaying` 暴露播放状态，`hitNow` 用它判断是否需要重新起振，避免波形自然结束后编排层 `active` 残留导致后续命中静默。
- 来源：`domain/AlertSources.kt` 定义 QQ (`com.tencent.mobileqq`) 与微信 (`com.tencent.mm`)，`QQListenerService` 类名保留以维持已授权的「通知使用权」组件名；两个来源共用同一白名单、节奏、响铃、总开关与命中记录，命中记录加 `[QQ] ` / `[微信] ` 前缀，通知按来源显示标签。
- 响铃三态（`domain/RingPolicy.kt` 纯逻辑，`reminder/RingPlayer.kt` 播放）：`off` 只震动；`normal` 静音/震动或铃声音量 0 时不响；`forced` 用 `USAGE_ALARM` 流、临时把闹钟音量拉到 80% 并在停止后恢复，静音下也响。
- 前提：系统授予「通知使用权」、允许后台运行，且 QQ / 微信自身通知开启；勿扰模式若屏蔽闹钟，强制响铃仍可能被系统静音。

---

## 5. 数据模型与备份格式

### Room（`workbench.db`，version 1，4 张表）

| 表 | 关键字段 |
| --- | --- |
| `plans` | id、title、`date`(yyyy-MM-dd)、`startMinutes`/`endMinutes`(可空，当天分钟数)、`priority`(0 普通/1 高)、note、done、doneAt、createdAt |
| `memos` | id、text、createdAt、updatedAt、pinned |
| `whitelist` | id、keyword（联系人备注名或群名）、type(friend/group)、enabled |
| `hit_records` | id、sourceTitle、matchedKeyword、happenedAt |

### DataStore（`settings`，`AppSettings`）

`reminderEnabled`、`patternId`、`customPattern`、`showBackupReminder`、`completionHaptic`、`lastBackupAt`、`ringMode`（`off` / `normal` / `forced`，默认 `off`）。
默认节奏 `two_short_one_long` = `[0,160,140,160,140,600]`；自定义节奏规则见 `VibrationPatterns.parse`（2–12 段、首段 0、每段 ≤5000ms、总时长 ≤15000ms）。

### 备份 JSON（`schemaVersion = 1`）

顶层必需字段：`schemaVersion`、`exportedAt`、`appVersion`、`data`、`settings`。`data` = `DataSnapshot(plans, memos, whitelist, hits)`。留档样例：`backups/workbench-backup.json`。

规则：
- 导出：`CreateDocument("application/json")` → 写文件 → 更新 `lastBackupAt`。
- 解析校验：必需字段、版本不高于当前、导出时间 > 0、计划标题非空且日期合法、备忘正文非空；**不合法不产生任何写入**。
- 恢复：先 `exportJson()` 得到当前数据 → **自动备份落盘成功后**才 `replaceAll` 覆盖 → 覆盖前 UI 显示数量确认。自动备份落在 App 私有目录 `files/auto-backups/`。
- 清空全部数据：红色危险操作，二次确认，不可恢复。
- `ringMode` 纳入备份 JSON；旧备份缺少该字段时按 `off` 兼容（`BackupManager.parse` 先补默认值再反序列化），由 `BackupManagerTest` 覆盖。

---

## 6. 功能范围与验收状态

### 五个 Tab 的职责
| Tab | 本版功能 |
| --- | --- |
| 首页 | 日期、今日计划卡（进度条/可勾选/查看全部）、快速备忘卡（不跳转即存）、QQ 提醒状态卡、超 7 天备份提醒条 |
| 计划 | 增删改、勾选完成、时间段、优先级、完成后沉底划线并折叠、未完成顺延明天、左滑删除 5 秒撤销 |
| 备忘 | 即输即存、编辑、置顶、搜索、相对时间、左滑删除撤销 |
| 提醒 | 总开关、权限引导、QQ / 微信通用白名单、节奏预设/自定义/试听、响铃三态 + 试听响铃、命中记录、QQ / 微信自检提醒、电池优化入口 |
| 设置 | 导出备份、从备份恢复、清空数据（二次确认）、3 个偏好开关、关于 |

### 验收（`PRD.md` 10 节 21 条 + 11 节 22–27 条 + 12 节 28–37 条 + 13 节 38–44 条 + 14 节 45–50 条 + 15 节 51–55 条 + 16 节 56–62 条）
- **18/21 基础项 + 6/6 增量项 + 第三轮 28–37 中 8 项通过、2 项 🔶 + 第四轮 38–44 全部通过 + 第五轮 45–50 全部通过 + 第六轮 51–55 全部通过 + 第七轮 56–62 全部通过（离屏渲染 + 19:51 真机复核）**，逐项证据在 `ACCEPTANCE.md` 一、五、八、九、十、十一、十二节；最新全量 **149 例 / 20 类** 0 失败 0 错误 0 跳过。
- 仍需真人配合或存在设备限制，**不宣称通过**：
  1. `#11/#12/#13/#15`：需要真实 QQ / 微信消息（白名单命中/非白名单静默/总开关/退到后台）。自检广播与真实命中共享派发链路，但不能替代真实通知到达。
  2. `#2` 飞行模式复核：开飞行模式会中断无线 adb，本次只做了静态核验（无 INTERNET 权限）。
  3. 荣耀系统忽略 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，`dumpsys deviceidle whitelist` 不含本 App，需手动把 App 加入电池优化白名单；FGS 已显著提升后台存活，但不等于免电池优化。
  4. `#33` 5 分钟兜底、`#35` 普通响铃非静音态：仅静态核对 / `RingPolicyTest` 覆盖；荣耀 `settings put global mode_ringer` 不改变 AudioManager 内部 ringerMode，真机无法可靠切出非静音态。
  5. 勿扰模式若在系统设置里屏蔽闹钟，强制响铃可能被系统静音，需用户放行。
  6. 真实微信消息到达的端到端验证仍需用户配合（自检不能替代真实通知到达）；连续多次自检、微信来源自检与自愈已于 19:21 在真机复核通过，见 `ACCEPTANCE.md` 9.4。
  7. 第五轮**真实 NLS 回调路径**仍需真实 QQ / 微信消息端到端复核：20:09 真机息屏首轮自检走的是与 NLS 回调相同的 `AlertDispatcher.dispatch`，但 NLS 回调本身的同步执行只能由真实通知到达触发；无线调试在息屏后掉线，5 轮连续复核未完成，见 `ACCEPTANCE.md` 10.4。

### 明确不做（不要误加）
登录/账号/云同步/服务器/上架、多设备多用户、读取 QQ 消息正文或代发消息（**只读通知标题**）、iOS/网页/桌面版、复杂统计/AI 对话/换肤/桌面小部件、**备忘一键转为今日计划**（已确认留到后续版本）。

---

## 7. 开发约定与踩坑清单（接手必读）

**约定**
- 任何改动都不能引入 `INTERNET` 权限或网络请求；不能引入账号/云 SDK。
- **不放宽测试来让构建变绿**：历史上所有失败都靠修真实问题、并补回归测试解决。
- UI 表现层与功能层分离。曾有一轮需求明确「只优化界面交互、不修改应用功能」，做法是只改 `ui/` 与 `feature/*Screen.kt`，ViewModel/数据/权限/Manifest 一律不动。
- 动画优先用**交互/状态驱动**（初始帧即终态），不用「进入时自动播放」的淡入：Robolectric Compose 测试不推进动画时钟，初始透明帧会让 `assertIsDisplayed` 失败。
- 提交前跑 `$GRADLE :app:testDebugUnitTest :app:assembleRelease`，并核对签名与权限。

**已踩过的坑**

| 坑 | 处理 |
| --- | --- |
| Compose 插件 ID 写成旧版 | 用 `org.jetbrains.kotlin.plugin.compose` |
| DataStore `edit` 需要可写类型 | lambda 参数是 `MutablePreferences` |
| Gson 默认构造让 `{}` 被当成合法备份 | `parse` 先显式检查必需字段，再逐项校验 |
| 恢复可能误覆盖 | 自动备份必须**先落盘成功**再覆盖，落盘失败则中止 |
| 从系统「通知使用权」返回仍显示「守护中」 | Activity 只走 `onResume`、Compose 组合不重建；用 `LifecycleEventEffect(ON_RESUME)` 而非 `LaunchedEffect(Unit)`，并补 `PermissionRefreshTest` |
| 编辑弹层关闭时机 | 校验通过即关闭，不等 IO 完成 |
| 测试同毫秒排序不稳定 | Fake 时间戳递增 |
| 荣耀 AOD/Doze 下 `isInteractive` 误判亮屏 | 以 `Display.STATE_ON` 为准 |
| `androidx.compose.animation.animateFloatAsState` 找不到 | Compose 1.10 起在 `androidx.compose.animation.core` 包 |
| 底部栏指示器 `fillMaxHeight()` 撑满全屏、挤没内容区 | 底部栏固定 `height(80.dp)` |
| `SwipeToDismissBoxState.progress` 静止恒为 1，导致揭示层一直染红 | 它是「当前值→目标值动画分数」；用 `requireOffset()` / 96dp 阈值算滑动进度 |
| 微信键盘下 `adb input text` 智能转换、空格被吞 | 用 `%s` 转义空格（如 `be%sta%snote`），必要时临时切 `com.baidu.input_hihonor` 后切回 |
| 自绘 Dock 用 `Box.clickable` 换掉 NavigationBarItem | UI 冒烟测试按文本定位并点击 Tab 的语义被破坏（2 例失败，且首页同名文案掩盖前几步断言）；保留 M3 导航组件承载点击，玻璃与融球由 Canvas 自绘 |
| 真机截图 1264x2800 在预览里缩放显示 | 用 `uiautomator dump` 取实际 bounds 再 `adb input tap`，勿凭肉眼估坐标（误点输入框会弹键盘） |
| 本机 `curl` 访问 raw.githubusercontent.com 报 `CRYPT_E_NO_REVOCATION_CHECK` | 加 `--ssl-no-revoke`；`git clone` 在本环境会卡住 |
| `res/mipmap-xxxhdpi/ic_launcher.miora` 让 `:app:packageDebugResources` 失败（资源名必须以 .xml/.png 结尾） | 把 WorkBuddy 媒体画布文件移出 `res/` 目录，资源目录只留合法资源 |
| 息屏/亮屏但 App 未前台时命中不震动 | 命中动作原在 NLS 回调协程里、无前台优先级与 CPU 唤醒锁；改为 `onListenerConnected` 拉起常驻 FGS、同步持 `PARTIAL_WAKE_LOCK`、由 `AlertService` 编排，`stopAll()` 统一收尾 |
| 荣耀真机切不出非静音态 | `settings put global mode_ringer 2` 只改了设置值，AudioManager 内部仍 `mode_ringer=0`；不强行改系统，非静音响铃逻辑交给 `RingPolicyTest`，真机只验证静音不响 |
| 通知按钮文案改「停止提醒」后页面提示仍写「停止震动」 | 文案残留不影响功能，但会误导用户；统一为「停止提醒」并重跑测试/打包 |
| 前两次提醒有效、之后各手机状态都没反应 | 命中动作只在 `AlertService.onStartCommand` 里跑，FGS 被回收或后台启动被拒时 `startService` 抛异常被 `runCatching` 吞掉；改为 `AlertDispatcher` 统一派发 + 应用进程内兜底执行，FGS 只保活 |
| 连续命中状态卡住、旧定时器打断新一轮 | `ReminderAlerter` 加 `active` + `reset()`，每轮命中先清上一轮；`stopAll()` 通过 `alertStopHook` 撤掉服务兜底定时器；`CpuWakeLock.acquire()` 已持锁时刷新超时 |
| 加入微信监听不能改 `QQListenerService` 类名 | Manifest 组件名对应已授予的「通知使用权」，改名会让系统认为授权失效、需用户重新开启；保留类名，只扩展监听包名 |
| 微信通知标题取不到联系人名 | 微信常用 MessagingStyle，名字可能在 `EXTRA_CONVERSATION_TITLE` / `EXTRA_SUB_TEXT`；`ReminderMatcher.match(titles, ...)` 支持多候选标题，并兼容 `[2条]`、`(3条新消息)`、中文冒号 |
| 自检每次都响、真实消息只有打开 App 才有反应 | 自检广播直连 `dispatch`，真实消息却在 NLS 回调里启动协程并读 DataStore/Room；息屏 Doze 下回调窗口极短，协程与磁盘 IO 跑不完。改为回调内全程同步 + 内存快照 `AlertConfig`，IO 事后异步 |
| `WorkbenchApp` 里加常驻 Room Flow 后 Robolectric 报 SQLite 连接冲突 | 测试里多个 Application 实例会叠加常驻连接；改为复用提醒页已有的 `settings` / `observeWhitelist` Flow 同步缓存，不新增常驻数据库查询 |
| 无限循环波形 `repeat=0` 依赖 App 定时器取消 | 改为 `VibrationPatterns.loopingWaveform` 展开有限长波形交给系统 VibratorService，自带时长上限；真机 `playedEffect` 为 1200 段 Composed 波形 |
| 波形播完后下一次命中静默 | `ReminderAlerter.active` 在波形自然结束时不会复位；给 `AlertVibrator` 加 `isPlaying`，`hitNow` 以播放器真实状态判断是否重新起振 |
| 无线调试在息屏后掉线 | 20:09 息屏首轮自检完成后 `10.245.59.106:43971` 变 offline、mDNS 无服务（10060）；息屏 Wi-Fi 休眠或系统关掉无线调试都会导致，需在手机上重新开启无线调试或插数据线 |
| 背景图放错密度目录会糊 | 必须放 `res/drawable-nodpi/`，放默认 `drawable/` 会被当 mdpi 在 560dpi 屏放大 3.5 倍；`ContentScale.Crop` + `Alignment.Center` 才能等比裁切铺满 |
| 图片中部亮云让白字看不清 | 竖向可读性遮罩只在顶/底加深，中部保持约 25%；卡片 `panelColor` 加深到 `0x8C0B1420`；斜纹/网格 alpha 降到 0.022/0.018 免得像划痕 |
| `screencap` 偶尔抓到 2800×1264 横屏图 | 荣耀 `PreloadDisplay` 虚拟显示处于 ON 时会干扰默认截屏；`screencap -d 0` 本机不支持，重截一次即可，用 PIL 检查尺寸再交付 |
| 自定义 `SquircleShape`（`Outline.Generic`）让卡片内控件点不动 | 用于 `Modifier.shadow(shape)` + `clip(shape)` 后，Robolectric 下卡片内 Checkbox 的命中测试失效（`FullFlowSmokeTest` 超时，日志确认回调从未触发）；回退 `RoundedCornerShape(26.dp)` 即恢复。**不要用自定义 Path 作为卡片裁剪形状** |
| Robolectric 下 `captureToImage()` 超时 | Compose 的 `captureToImage` 依赖 PixelCopy，在 Robolectric 下等不到回调；改用 `@GraphicsMode(NATIVE)` + `activity.window.decorView.draw(Canvas)` 把整屏画进 Bitmap 落盘，可离线看真实排版与配色 |
| 主题 primary 用亮青导致按钮与文字链两种蓝 | 主色统一为 iOS systemBlue `#0A84FF` + 白字后，M3 `Button` 与 `LiquidButton` 渐变、`TextButton` 链接色一致 |

---

## 8. 真机调试手册

```bash
ADB=/d/xiazai/AndroidDev/sdk/platform-tools/adb.exe
DEV="-s adb-AVAY025821001984-TR073n._adb-tls-connect._tcp"   # 无线调试重开后端口会变，以 adb devices 为准
export MSYS_NO_PATHCONV=1             # Git Bash 下 /sdcard/... 会被转成 Windows 路径
```

- 截屏（避开 `adb pull` 的路径转换问题）：
  ```bash
  $ADB $DEV shell screencap -p /sdcard/Download/wb.png
  $ADB $DEV exec-out cat /sdcard/Download/wb.png > screenshots/wb.png
  ```
  大图可用 `python tools/shrink_screencap.py <raw> <out.png> [scale]` 缩小查看（`raw` 来自 `adb exec-out screencap`）。
- 提醒链路自检（无需真实 QQ 消息）：
  ```bash
  $ADB $DEV shell am broadcast -a com.personal.workbench.TEST_ALERT -p com.personal.workbench
  $ADB $DEV shell am broadcast -a com.personal.workbench.TEST_WECHAT_ALERT -p com.personal.workbench  # 微信来源自检
  $ADB $DEV shell am broadcast -a com.personal.workbench.STOP_ALERT -p com.personal.workbench
  $ADB $DEV shell dumpsys vibrator_manager | grep com.personal.workbench   # 看 callerInfo 与 playedEffect
  $ADB $DEV shell dumpsys vibrator_manager | grep "playedEffect =" | grep -o "Step{" | wc -l   # 有限长循环波形段数（如 1200）
  $ADB $DEV shell dumpsys notification --noredact | grep "QQ 提醒"
  $ADB $DEV shell dumpsys power | grep mWakefulness                        # 亮屏 Dozing → Awake
  $ADB $DEV shell dumpsys power | grep AlertHold                           # 唤醒锁 ACQ → REL
  $ADB $DEV shell dumpsys activity services | grep -E "isForeground|types="  # 守护服务前台
  $ADB $DEV shell dumpsys media.audio_flinger | grep 14050                  # 强制响铃活跃音轨
  ```
- 权限/后台状态：
  ```bash
  $ADB $DEV shell settings get secure enabled_notification_listeners
  $ADB $DEV shell dumpsys deviceidle whitelist | grep -i workbench
  $ADB $DEV shell dumpsys package com.personal.workbench | grep -E "versionName|granted"
  ```
- 坐标定位：`$ADB $DEV shell uiautomator dump /sdcard/Download/ui.xml`，再 `exec-out cat` 取节点 `bounds`。
- 真机离线时看界面：写一个 `@RunWith(RobolectricTestRunner::class) @GraphicsMode(NATIVE) @Config(sdk=[34], qualifiers="w411dp-h891dp-xhdpi")` 的临时测试，`waitForIdle()` 后 `activity.window.decorView.draw(Canvas(bitmap))` 落盘 PNG（`captureToImage()` 在 Robolectric 下会超时）。本轮截图即用此法生成于 `screenshots/ios_*.png`。
- **无线调试端口漂移**：荣耀的连接端口在每次退出/进入「无线调试」页面后都会变化，且连接服务不一定广播。可靠流程：手机开「使用配对码配对设备」→ `adb pair <IP:配对端口> <6位码>`（配对一次即可）→ 之后用循环轮询 `adb mdns services` 抓 `_adb-tls-connect._tcp` 出现即 `connect`；或让用户停在无线调试主页报最新 IP:端口立刻连。连不上时先确认手机未熄屏、仍在该页面。

---

## 9. 文档与产物索引

| 路径 | 内容 |
| --- | --- |
| `PRD.md` | 需求定稿（10 节 + 21 条验收）、第 11 节增强增量、第 12 节后台全状态提醒与响铃（28–37）、第 13 节反复触发修复与微信来源（38–44）、第 14 节 NLS 同步派发与持续震动（45–50）、第 15 节背景图替换（51–55）、第 16 节 Pixso 液态玻璃 + iOS 26 复刻（56–62） |
| `ACCEPTANCE.md` | 21 条逐项核对、安装使用说明、真机无线调试记录、增量/交互增强/视觉复刻/后台修复与响铃/微信来源/第五轮同步派发/第六轮背景图/第七轮 iOS 复刻验收；**查「某条为什么没过」看这里**，第四轮手动复核命令见 9.4、第五轮见 10.4、第六轮截图见 11.4、第七轮见十二节 |
| `DEVELOPMENT.md` | 本文，项目交接手册 |
| `.workbuddy/memory/2026-12-28.md` | 按时间追加的当日开发日志（append-only） |
| `screenshots/` | 真机截图与离屏渲染图，命名前缀对应各轮验收（含 `motion_*` 交互增强、`liquid_*` ghn-ui 视觉复刻复核图、`ring_settings.png`、`final_ring_page.png`、`verify4_*` 第四轮真机复核、`bg_home4.png` / `bg_reminder.png` 背景图复核、`ios_home.png` / `ios_reminder.png` / `ios_settings.png` 第七轮离屏渲染、`ios_device_*` 第七轮真机复核） |
| `backups/workbench-backup.json` | 真机导出的备份留档（993 bytes，含 3 计划/2 备忘/1 白名单） |
| `tools/shrink_screencap.py` | 截图缩小工具 |
| `app/build/outputs/apk/release/app-release.apk` | 当前可安装交付物 |

---

## 10. 后续可做（按优先级）

1. 连上真机按 `ACCEPTANCE.md` 10.4 补完 5 轮连续息屏自检；用真实 QQ / 微信消息端到端复核 NLS 同步回调路径并补齐 `#11/#12/#13/#15`，把白名单测试名换成真实备注名/群名。
2. 手动完成飞行模式复核 `#2` 与荣耀电池优化白名单设置。
3. 下一版功能：**备忘一键转为今日计划**（PRD 已确认留待后续版本）。
4. 常驻前台守护已实现；若真机长期使用后仍被系统查杀，优先检查电池优化白名单与「通知使用权」是否被系统回收，不得引入网络与账号。
5. 备份 schema 演进时递增 `BackupManager.SCHEMA_VERSION`，并在 `parse` 里做版本迁移分支。
6. 发新版时递增 `versionCode` / `versionName`（当前 1 / 1.0.0），`ACCEPTANCE.md` 的 APK 大小与签名信息需同步更新。
