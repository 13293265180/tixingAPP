# 验收记录与安装使用说明

- 日期：2026-12-28
- 依据：`PRD.md` 第 10 节（21 条验收标准）
- 交付物：`app/build/outputs/apk/release/app-release.apk`（8,799,058 bytes，V2 签名有效，可直接安装）
- 自动化结果：**108 个测试 / 17 个测试类，0 失败，0 错误，0 跳过**（`:app:testDebugUnitTest --rerun-tasks` 强制全量重跑，3m22s BUILD SUCCESSFUL；含真机 bug 修复的 2 个回归测试与提醒增强新增用例）
- 增强增量：QQ 持续提醒 + 玻璃质感视觉，范围见 `PRD.md` 第 11 节，验收见本文第五节
- 界面交互增强：仅 UI 表现层动效，不改任何应用功能，见本文第六节
- 真机：无线调试 `10.245.59.106:33275`，`PPG-AN00`，Android 17 / SDK 37

## 一、21 条验收逐项核对

状态说明：✅ 已在真机或自动化测试中验证；🔶 部分覆盖、仍有环境限制；⏳ 需要真实 QQ 消息/用户配合，当前**未执行**，不视为通过。

| # | 验收项 | 状态 | 依据 / 待办 |
| --- | --- | --- | --- |
| 1 | APK 安装成功，冷启动 2 秒内进首页，无登录页 | ✅ | `install -r` Success；`am start -W` 首次 232ms、强杀后 161ms（COLD），直接进首页，无登录页 |
| 2 | 开启飞行模式后五模块功能可用 | 🔶 | `dumpsys package` 请求权限仅 `VIBRATE`（另两项为系统自动注入），**无 INTERNET 权限**，代码全本地 Room/DataStore；未做破坏性断网（开启飞行模式会中断无线 adb），建议手动开飞行模式复核 |
| 3 | 新增 3 条计划（仅标题/含时间段/含高优先），按时间排序 | ✅ | `PlanLogicTest`、`PlanViewModelTest`、`RoomDaoTest`；真机三条按 08:00–10:00 → 高优先 → 无时间 排列 |
| 4 | 勾选后首页完成数/进度 +1，沉底划线进入已完成折叠 | ✅ | `PlanViewModelTest`、`HomeViewModelTest`、`FullFlowSmokeTest`；真机首页"已完成 1/3"，计划页"已完成 1 条（展开）" |
| 5 | 左滑删除 5 秒内撤销 | ✅ | `PlanViewModelTest`、`MemoViewModelTest`；真机 `input swipe` 左滑 → "已删除一条备忘 / 撤销" → 立即撤销列表完全恢复；超时后撤销窗口关闭也已验证 |
| 6 | 顺延未完成到明天，今日不再显示 | ✅ | `RoomDaoTest`、`PlanViewModelTest`；真机"已顺延 2 条到明天"，今天剩 0 件，明天页出现这 2 条 |
| 7 | 杀掉进程重新打开，计划数据保留 | ✅ | 真机 `am force-stop` 后冷启动 161ms，首页/计划页与强杀前截图完全一致，备忘相对时间从"刚刚"变"2 分钟前" |
| 8 | 首页输入框记一条，不跳转即保存并出现在备忘页顶部 | ✅ | `HomeViewModelTest`、`MemoViewModelTest`；真机"已记下"、首页"最近：…"、备忘页顶部同条显示"刚刚" |
| 9 | 置顶排最前、搜索过滤、删除撤销、重启保留 | ✅ | `MemoViewModelTest`、`RoomDaoTest`；真机四项逐条执行通过（置顶标记、搜索 alpha 只剩 1 条、撤销恢复、重启仍在） |
| 10 | 未授权显示"去开启"并跳系统设置，授权后显示守护中 | ✅ | 真机完整往返：停用系统开关 → App 显示"未开启通知使用权"+首次说明弹窗+"去开启通知使用权" → 跳系统设置 → 开启 → 返回立即显示"守护中"；**并修复了状态滞留 bug**（见第四节） |
| 11 | 白名单联系人来 QQ 消息按节奏震动并写命中记录 | ⏳ | 匹配逻辑由 `ReminderMatcherTest` 覆盖，`QQListenerService` 已由系统绑定、震动播放链路已由 #14 证实；仍需真实 QQ 消息 |
| 12 | 非白名单不震动、不写命中记录 | ⏳ | `ReminderMatcherTest` 覆盖不匹配分支；仍需真实 QQ 消息 |
| 13 | 关闭总开关后白名单消息也不再震动 | ⏳ | `ReminderViewModelTest` 覆盖开关写回、服务内检查已实现；仍需真实 QQ 消息 |
| 14 | 试听立即按当前节奏震动，自定义节奏可保存生效 | ✅ | `VibrationPatternsTest`、`ReminderViewModelTest`；真机保存 `0,300,100,300` 后"当前：自定义"，`dumpsys vibrator_manager` 记录 `com.personal.workbench` 触发 `Step=0,300,100,300`（738ms），另有预设 `[0,160,140,160,140,600]`（1233ms）与 40ms 完成轻震动 |
| 15 | App 退到后台时第 11、12 条依然成立 | ⏳ | 后台监听服务与页面解耦、已绑定 `hasBound=true`；仍依赖 11/12 的真实 QQ 消息与后台保活设置 |
| 16 | 导出备份得到 1 个文件，可保存到自选位置 | ✅ | `SettingsViewModelTest`、`BackupManagerTest`；真机 SAF 创建文档保存到「下载内容」，`workbench-backup.json` 993 bytes，含 `schemaVersion/appVersion/exportedAt/data/settings` 与 3 计划/2 备忘/1 白名单/0 命中 |
| 17 | 清空需二次确认，确认后各列表为空 | ✅ | `SettingsViewModelTest`；真机确认弹窗"将删除全部计划、备忘、白名单和命中记录，且不可恢复"，确认后"已清空全部业务数据"，首页 0/0、计划剩 0、白名单 0 |
| 18 | 恢复后各模块与导出时一致、有覆盖确认、恢复前自动备份 | ✅ | `BackupManagerTest`、`SettingsViewModelTest`（含自动备份落盘内容校验、失败中止恢复）；真机覆盖确认列出"计划 3 条、备忘 2 条、白名单 1 个…"，确认后"已恢复，恢复前的数据已自动备份"，各模块与导出时一致 |
| 19 | 超 7 天首页出现备份提醒，关闭偏好后不出现 | ✅ | `HomeViewModelTest`（从未备份/3 天/8 天/关闭偏好）；真机从未备份时出现"备份提醒"条、导出后消失、恢复后因 `lastBackupAt=0` 再次出现 |
| 20 | 添加编辑均为底部弹层，返回键先关弹层再切页面 | ✅ | 真机：打开计划底部弹层 → 第 1 次返回只关弹层仍在计划页 → 第 2 次返回切回首页 |
| 21 | 各模块空状态有引导文案与按钮，无白屏 | ✅ | `EmptyState` 组件、`AppRootSmokeTest`、`FullFlowSmokeTest`；真机 5 个 Tab 截图均有空态文案与按钮、无白屏 |

**结论**：21 条中 18 条已在真机/自动化中通过；#2 因会中断无线调试只做静态核验；#11、#12、#13、#15 需要真实 QQ 消息配合，仍不宣称通过。真机验收发现的 1 个状态滞留缺陷已定位、修复、补回归测试并重装验证。后续追加的 22–27 条增强验收见第五节。

## 二、安装与使用

1. **安装**：把 `app/build/outputs/apk/release/app-release.apk` 传到手机，用文件管理器安装；或数据线执行 `adb install -r app-release.apk`。首次安装需允许"未知来源"。
2. **无登录**：打开即进首页，无需账号、不联网。
3. **开启 QQ 提醒（关键）**：底部「提醒」→ 首次会弹出说明 → 点「去开启通知使用权」→ 在系统设置里给「个人工作台」打开通知使用权（系统确认框选「允许」）→ 返回后状态显示"守护中"。
4. **后台保活**：同一页点「允许后台运行（免电池优化）」，把 App 加入电池优化白名单；同时确保 QQ 自身的通知是开启的。
   - **荣耀设备注意**：本机 `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 被系统忽略（`runCatching` 静默兜底，`dumpsys deviceidle whitelist` 未包含本 App）。需手动：系统设置 → 应用 → 个人工作台 → 耗电详情/电池 → 关闭"自动管理"并允许后台活动、加入受保护应用。
5. **白名单**：「+ 添加」输入联系人备注名或群名，选好友/群；只有标题包含这些名字的 QQ 通知才震动。对方改备注或群改名后，需要同步改白名单。
6. **震动节奏**：选预设或自定义（如 `0,200,100,200`，单位毫秒），点「试听震动」立即感受；命中记录可在同页查看或清空。
7. **日常**：「计划」管今天的事（时间段、优先级、完成、顺延），「备忘」随手记（置顶、搜索），首页可直接勾选和记备忘。
8. **数据安全**：数据只在本机，卸载或清除应用数据会丢失。到「设置」→「导出备份」定期保存 JSON 文件；「从备份恢复」会先确认覆盖内容，并在覆盖前把当前数据自动备份到 App 私有目录 `files/auto-backups/`。「清空全部数据」需要二次确认且不可恢复。

## 三、本次开发与测试产物

- 源码：`app/src/main/java/com/personal/workbench/`（data / domain / backup / reminder / feature / ui）
- 测试：`app/src/test/java/com/personal/workbench/`（17 个测试类，108 个用例）
- 构建：Kotlin 2.2.10 + Jetpack Compose(M3) + Room 2.7.2 + DataStore，AGP 9.5.0 / Gradle 9.6.0 / compileSdk 37
- 全量命令：本机 `gradle` 不在 PATH，需用绝对路径 `C:/Users/wfgh/.gradle/wrapper/dists/gradle-9.6.0-bin/42k10rwplmzkhuboz9kdazi7s/gradle-9.6.0/bin/gradle :app:testDebugUnitTest :app:assembleRelease`
- 版本：versionCode 1 / versionName 1.0.0
- 真机截图：`screenshots/`；真机导出的备份留档：`backups/workbench-backup.json`

## 四、真机无线调试记录（2026-12-28）

### 4.1 环境与安装
- 连接：`adb connect 10.245.59.106:33275` → `device product:PPG-AN00`
- 版本：`ro.build.version.release=17`，`ro.build.version.sdk=37`
- APK：`install -r` Success；冷启动 `TotalTime: 232`（首次）/ `161`（强杀后）
- 权限：`android.permission.VIBRATE: granted=true`，无 INTERNET 权限
- 通知使用权：`enabled_notification_listeners` 含 `com.personal.workbench/com.personal.workbench.reminder.QQListenerService`；`dumpsys activity services` 显示 `hasBound=true`

### 4.2 发现并修复的缺陷：通知使用权状态滞留
- **现象**：在系统设置停用通知使用权后，返回 App，提醒页仍显示"守护中 / 通知使用权已开启"。
- **根因**：`ReminderScreen.kt` 与 `HomeScreen.kt` 用 `LaunchedEffect(Unit) { viewModel.refreshPermission() }`，只在 Composable 首次进入组合时执行；从系统设置返回时 Activity 仅走 `onResume`，Compose 组合不重建，权限状态不刷新。
- **修复**：两处改为 `LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }`。
- **回归测试**：新增 `app/src/test/java/com/personal/workbench/ui/PermissionRefreshTest.kt`，用可控 `LifecycleOwner` + 可控 `permissionProvider` 模拟"从系统设置返回"，对提醒页和首页各做"未授权 → 授权 → 再停用"的双向断言。测试总数 89 → 91，全量通过。
- **重装验证**：重新 `assembleRelease` 并安装后，停用 → 显示"未开启通知使用权"+首次说明弹窗+去开启按钮 → 跳系统设置开启 → 按返回键回 App 立即显示"守护中"，首页同步显示"守护中"。

### 4.3 测试注入说明
- 真机默认输入法为微信键盘，`adb shell input text` 会被智能转换（逗号变中文逗号、数字被合并），无法稳定写入合法自定义节奏序列；临时切换 `com.baidu.input_hihonor` 完成输入后**已切回微信键盘**。
- 自定义节奏、白名单关键词等通过该方式注入；不影响产品逻辑，`VibrationPatterns.parse` 本身也兼容中文逗号与空格分隔。

### 4.4 仍需用户配合的核验
1. 当前白名单 2 条：`QQTestFriend`（测试名）与 1 条中文联系人名；确认后者与 QQ 通知标题里的备注名/群名一致，用另一台设备/另一个账号发 QQ 消息，验证 #11（命中震动 + 命中记录）、#12（非白名单不震动）、#13（关闭总开关后不震动）、#15（App 退后台仍成立）。
2. 手动开飞行模式复核 #2（会中断无线 adb，故本次未执行）。
3. 按第二节第 4 点手动把 App 加入电池优化白名单，保证后台监听存活。

---

## 五、增强增量收尾与复核（2026-12-28 15:00）

对应 `PRD.md` 第 11 节与验收 22–27。本轮不改动第二版定稿范围，只做核查、验证、打包与文档收口。

### 5.1 交付状态

- 代码核查：QQ 持续提醒（`AlertPolicy` / `ReminderAlerter` / `VibrationPlayer` / `ScreenWaker` / `ReminderNotifier` / `ReminderStopReceiver`）与玻璃视觉（`Glass` / `Theme` / `Components` / `AppRoot`）均已完整接入，无半成品；`MainActivity.onResume` 调用 `stopAll()`，Manifest 声明 receiver 与权限。
- 全量验证：`:app:testDebugUnitTest --rerun-tasks` 强制重跑 **108 例 / 17 类，0 失败、0 错误、0 跳过**，BUILD SUCCESSFUL in 3m22s；`:app:assembleRelease` 成功（产物与 14:26 构建一致，任务 UP-TO-DATE）。
- APK：`app/build/outputs/apk/release/app-release.apk`，8,782,674 bytes，`apksigner verify` → `Verifies`，V2 签名有效（1 signer）。
- 权限静态核验（`aapt2 dump permissions`）：`VIBRATE`、`WAKE_LOCK`、`POST_NOTIFICATIONS`，以及系统自动注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；**无 INTERNET 权限**，仍满足全离线约束。
- 已知编译告警：`BackupManager.kt:72` 的 `Condition is always 'false'`，是 Kotlin 对 Gson 反序列化所得 Java 平台类型的静态误判；运行时 null 校验仍生效，且由 `BackupManagerTest` 覆盖，不影响功能。

### 5.2 真机复核（无线 adb `10.245.59.106:33275`，Android 17 / SDK 37）

设备已安装 14:27 版本（即当前 APK），通知使用权已开启（`enabled_notification_listeners` 含 `QQListenerService`），POST_NOTIFICATIONS 已授权。执行"息屏 → 自检广播 → 采集状态 → 停止广播"：

| 检查点 | 结果 |
| --- | --- |
| 亮屏 | `input keyevent 26` 后 `mWakefulness=Dozing`；`am broadcast -a com.personal.workbench.TEST_ALERT -p com.personal.workbench` 后变为 `Awake` / `mWakefulness=1`、`mScreenState=ON` ✅ |
| 循环震动 | `dumpsys vibrator_manager`：`12-28 14:58:06.776 \| effect \| cancelled_by_user \| duration: 7095ms \| com.personal.workbench \| played: [Step=0,160,140,160,140,600], repeat=0` ✅ 波形为当前预设「两短一长」且 `repeat=0` 循环 |
| 通知与「停止震动」 | `dumpsys notification`：`android.title=String (QQ 提醒 · 自检)`，action `[0] "停止震动"` ✅ |
| 停止效果 | 发 `STOP_ALERT` 后，震动记录为 `cancelled_by_user`（7095ms 后被取消），通知标题 grep 计数为 0（已消失）✅ |
| 命中记录落库 | 首页 QQ 提醒状态卡显示"守护中 / 白名单 2 个 · 今日命中 3 次 / 最近 14:58 · 测试提醒（自检）" ✅ |
| 玻璃 UI | 真机截图 `screenshots/final_check2.png`（首页）、`screenshots/final_reminder.png`（提醒页）：深色渐变+光斑背景、半透明卡片高光描边、悬浮玻璃底部导航、五 Tab 正常，无白屏 ✅ |

补充：本次截取首页首张图时页面保留了上次滚动位置，日期被状态栏裁切；滚到顶部后 `2026-12-28 周一` 完整显示，属正常滚动状态而非布局缺陷。

### 5.3 22–27 逐项结论

| # | 状态 | 依据 |
| --- | --- | --- |
| 22 息屏自检：亮屏 + 循环震动 + 通知 | ✅ | 5.2 亮屏/波形/通知三行 + `AlertPolicyTest`、`ReminderAlerterTest` |
| 23 停止震动 / 打开 App 后收尾 | ✅ | 5.2 停止效果 + `ReminderAlerterTest`「停止提醒会取消震动释放亮屏并收掉通知」 |
| 24 5 分钟兜底、取消无残留 | ✅ | `VibrationPlayerTest` 4 例（循环、单次、兜底自动停止、无残留任务）；真机不做 5 分钟等待 |
| 25 总开关关闭 / 未命中完全静默 | ✅ | `AlertPolicyTest` 2 例 + `ReminderAlerterTest`「总开关关闭时完全无动作」；真实 QQ 消息场景仍见 #13 |
| 26 五 Tab 玻璃 UI 正常、无白屏 | ✅ | 真机首页与提醒页截图；`AppRootSmokeTest` 覆盖五 Tab 组合 |
| 27 权限与签名 | ✅ | `aapt2 dump permissions` + `apksigner verify` |

### 5.4 仍然存在的限制

- #11/#12/#13/#15 仍需**真实 QQ 消息**配合；自检链路验证的是编排逻辑，不能替代真实通知到达。
- #2 飞行模式复核仍会中断无线 adb，未执行。
- `dumpsys deviceidle whitelist` 仍不含本 App（荣耀系统忽略 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`），需按第二节第 4 点手动设置，否则后台监听可能被系统限制。

---

## 六、界面交互增强（2026-12-28 15:45，不改应用功能）

需求：优化界面交互、加入高级交互设计，**不修改应用功能**。本轮只改 `ui/` 与 `feature/*Screen.kt` 的表现层；ViewModel、Repository、Entity、备份、提醒链路、权限、Manifest 与 `PRD.md` 功能范围一律未动。

### 6.1 改动清单

| 交互 | 实现 | 文件 |
| --- | --- | --- |
| 弹簧滑动导航指示器 | 悬浮玻璃导航栏内一条随选中 Tab 滑动的胶囊（`animateDpAsState` + 无回弹 spring）；M3 自带 indicator 置透明避免双层高亮；固定 80dp 导航高度 | `ui/AppRoot.kt` |
| 按压缩放回弹 | 通过 `MutableInteractionSource` 只观察按压、不消费点击，弹簧缩放 0.96→1；覆盖主要按钮（记下 / 添加计划 / 保存 / + 添加 / 试听 / 导出备份）、空状态按钮与导航图标 | `ui/Motion.kt`、`ui/Components.kt`、五个页面 |
| 左滑删除渐进揭示 | 随实际拖拽位移渐显红色揭示层、文字与「×」图标做缩放淡入，并按滑动方向左右对齐；静止时不染色 | `ui/Components.kt` |
| 列表项进出动画 | 计划/备忘 `LazyColumn` 项使用 `animateItem()`，删除、新增、排序、已完成折叠展开均有平滑进出 | `feature/plan/PlanScreen.kt`、`feature/memo/MemoScreen.kt` |
| 进度条平滑追赶 | 首页完成数变化时进度以无回弹 spring 平滑过渡，不再瞬间跳变 | `feature/home/HomeScreen.kt` |

设计约束：刻意不采用「进入时自动播放」的动画（交错淡入、Tab 淡入淡出）。这类动画初始帧透明，在 Robolectric Compose 测试中会让节点长期不可见；全部改为交互/状态驱动，初始帧即终态，不依赖动画时钟。

### 6.2 验证结果

- 全量测试 **108 例 / 17 类，0 失败、0 错误、0 跳过**（`:app:testDebugUnitTest`）；`assembleRelease` 成功。
- APK `app-release.apk` 8,799,058 bytes（15:43 构建），`apksigner verify` V2 有效；`aapt2 dump permissions` 仍仅 `VIBRATE` / `WAKE_LOCK` / `POST_NOTIFICATIONS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，**无 INTERNET**。
- 真机（`10.245.59.106:33275`，Android 17）：`install -r` Success，冷启动 76ms；`screenshots/motion_home.png`、`motion_reminder.png`、`motion_memo2.png` 显示指示器分别停在首/提/备三个 Tab，布局与玻璃视觉无回归。
- 左滑删除 + 撤销链路复核：滑动后 `be ta note` 从列表移除并出现「已删除一条备忘 / 撤销」Snackbar（`screenshots/motion_swipe.png`），证明 `SwipeDeleteContainer` 改造未破坏删除功能。

### 6.3 过程中发现并修复的两个问题

1. 底部栏指示器误用 `fillMaxHeight()` 把 `bottomBar` 撑满全屏，内容区被挤没，`AppRootSmokeTest` 与 `FullFlowSmokeTest` 的 `assertIsDisplayed` 失败；改为 `.height(80.dp)` 后 108 例恢复全绿。
2. `SwipeToDismissBoxState.progress` 是「当前值到目标值的动画分数」，静止停在锚点时恒为 1，不能表示滑动距离；首版揭示层因此在静止状态整块染红（真机截图可见）。改用 `requireOffset()` 的实际位移 / 96dp 阈值计算进度后静止态恢复玻璃质感（`screenshots/motion_memo2.png`）。

### 6.4 已知残留差异

- 左滑删除复核时撤销提示（SnackbarDuration.Short）在定位坐标期间过期，被删的测试备忘 `be ta note` 已用页面输入框重新记回，**内容一致，但创建时间变为「刚刚」**（原为「2 小时前」），相对时间显示与原记录不同。除此之外设备数据未改动。
- 第 5.4 节的三项真机限制（真实 QQ 消息、飞行模式、电池优化白名单）仍然存在，与本轮无关。

---

## 七、ghn-ui 视觉复刻与换图标改名（2026-12-28 16:55，不改应用功能）

需求：换一个好看的 App 图标、App 名称改为「提醒」、复刻 GitHub `drgtdrgtgsd/ghn-ui` 完善 App，**不改功能**。本轮只改 `ui/`、`feature/*Screen.kt` 表现层与 `res/` 资源；ViewModel、Repository、Entity、备份、提醒链路、权限、Manifest 功能声明与 `PRD.md` 第 1–11 节定稿范围一律未动。

### 7.1 复刻依据与改动清单

ghn-ui 是面向 Flutter Impeller 的流体玻璃 / GLSL 光学着色器组件库，本轮按其 README、演示动图与 `shaders/*.frag`、`origin_liquid_dock.dart`、`example/lib/showcase_home_page.dart` 提炼视觉规范并在 Compose 里等价实现：

| ghn-ui 元素 | 本 App 实现 | 文件 |
| --- | --- | --- |
| `_OpticalBackdropPainter` 对角五色渐变 + 45° 斜纹 + 横向细网格 | Canvas 光学背景 + 柔光团 + 压暗层 | `ui/Liquid.kt` / `ui/Glass.kt` |
| `kyant_capsule_lens.frag` 七波段光谱色散折射 | 沿圆角轮廓 7 条谱线偏移描边 + 45° 高光 + 内阴影 | `ui/Liquid.kt` |
| `OriginLiquidDock` 五弹簧阻尼物理 | lead/trail 双弹簧 + 双水滴融球拉丝 + 色散胶囊 Dock | `ui/Liquid.kt` / `ui/AppRoot.kt` |
| `KyantLiquidToggle` / `KyantLiquidSlider` | 水珠开关（按压膨胀、七波段折射环）、渐变进度条末端水珠 | `ui/Liquid.kt` |
| `Ios26FluidPopupButton` / `KyantLiquidPill` | 渐变液态主按钮、自适应胶囊选择项 | `ui/Liquid.kt` |
| `FastTopEdgeBlur` / `TopGlassToast` | 顶底渐进模糊遮罩、顶部玻璃提示条（沿用 SnackbarHostState） | `ui/Liquid.kt` / `ui/AppRoot.kt` |
| 卡片黑 46% 玻璃 + 白 8% 描边 | 深色玻璃卡片 + 色散边框 + 果冻弹层/底部弹层配色 | `ui/Components.kt` |

- **图标**：液态玻璃水滴 + 七波段色散边 + 涟漪，自适应图标 `mipmap-anydpi-v26/ic_launcher.xml`（含 monochrome 单色层）与各密度 foreground/background/legacy/round PNG；`ic_notification.xml` 换水滴剪影；Manifest 补 `android:icon` / `android:roundIcon`。
- **名称**：`app_name` → 「提醒」；提醒页权限引导文案同步改名，避免系统设置里找不到应用。
- **主题**：星夜极光配色（蓝 `#0A84FF` / 粉 `#FF5D8F`），M3 控件经 `colorScheme` 统一玻璃观感。
- **未复刻项**：Flutter/Impeller 专属 GLSL 运行时折射着色器与 3D 水晶启动向导（属新功能流程），以 Canvas 高保真 + 弹簧物理等价实现，避免引入渲染后端依赖、保持全离线与测试稳定。

### 7.2 验证结果

- **自动化**：`:app:testDebugUnitTest` 108 例 / 17 类，0 失败、0 错误、0 跳过；`assembleRelease` 成功。
- **APK**：`app/build/outputs/apk/release/app-release.apk`，9,663,846 bytes；`apksigner verify` V2 有效（1 signer）。
- **名称与图标**：`aapt2 dump badging` → `application-label:'提醒'`、`application: label='提醒' icon='res/BW.xml'`（自适应图标资源），各密度 icon 均已声明。
- **权限**：`aapt2 dump permissions` 仍仅 `VIBRATE` / `WAKE_LOCK` / `POST_NOTIFICATIONS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，**无 INTERNET**，全离线约束不变。
- **真机**（`10.245.59.106:33275`，Android 17 / SDK 37）：`install -r` Success，冷启动 272ms；五个 Tab 截图 `screenshots/liquid_home2.png`、`liquid_plan.png`、`liquid_memo.png`、`liquid_reminder.png`、`liquid_settings.png` 显示光学渐变、斜纹、色散玻璃卡片、融球 Dock 指示器、水珠开关/进度条与渐变胶囊均正常；Tab 切换、水珠开关、白名单与计划/备忘列表数据完好，无白屏、无功能回归。
- **过程中修复**：首版自绘 Dock 用 `Box.clickable` 承载导航，破坏了 UI 冒烟测试依赖的 `NavigationBarItem` 点击语义（2 例失败）；改回 M3 `NavigationBar`/`NavigationBarItem` 处理点击、视觉层仍由 Canvas 自绘后恢复全绿。
- 第一至六节的 21 条 + 22–27 条验收结论与三项真机限制（真实 QQ 消息、飞行模式、电池优化白名单）不受本轮影响。

---

## 八、后台全状态提醒修复与响铃（2026-12-28 17:45）

需求：修复「息屏收到含关键词消息不震动」「亮屏但 App 未打开也不震动」；要求只要有应用后台，任意手机状态下命中都有反应；新增可设置响铃（强制响铃静音也响、普通响铃静音不响）。范围见 `PRD.md` 第 12 节。

### 8.1 改动清单

| 项 | 实现 | 文件 |
| --- | --- | --- |
| 常驻前台守护 | `onListenerConnected` 拉起 FGS；低优先级静默通知进入前台；`START_STICKY` 重启；命中派发与 5 分 30 秒兜底 | `reminder/AlertService.kt`（新增） |
| CPU 唤醒锁 | `PARTIAL_WAKE_LOCK`，回调/命中时同步持有，停止时释放，5 分 30 秒超时兜底 | `reminder/AlertWakeLock.kt`（新增）、`QQListenerService.kt` |
| 命中派发 | NLS 只做匹配，同步持锁后交给守护服务编排；未命中释放锁 | `reminder/QQListenerService.kt` |
| 响铃策略 | 三态 `off/normal/forced`，静音判定与 ALARM 流决策（纯逻辑） | `domain/RingPolicy.kt`（新增） |
| 响铃播放 | `MediaPlayer` 循环铃声；强制走 `USAGE_ALARM` 并临时拉高闹钟音量、停止后恢复 | `reminder/RingPlayer.kt`（新增） |
| 编排扩展 | 响铃与唤醒注入 `ReminderAlerter`，`stopAll()` 统一收尾；通知按钮改「停止提醒」 | `ReminderAlerter.kt`、`ReminderNotifier.kt`、`ReminderAlerterTest` |
| 设置与偏好 | `ringMode` 进 DataStore / 备份 JSON；提醒页响铃卡片（三态胶囊 + 试听响铃）；`Factories` 注入音频回调 | `SettingsStore.kt`、`BackupManager.kt`、`ReminderViewModel.kt`、`ReminderScreen.kt`、`Factories.kt` |
| 权限与服务声明 | `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`MODIFY_AUDIO_SETTINGS`；`specialUse` FGS 类型与 property | `AndroidManifest.xml` |

### 8.2 验证结果

- **自动化**：`:app:testDebugUnitTest` **123 例 / 18 类，0 失败、0 错误、0 跳过**（新增 `RingPolicyTest` 6 例，扩充策略、编排、ViewModel、备份测试）；`assembleRelease` 成功。
- **APK**：`app-release.apk` 9,680,542 bytes；`apksigner verify` V2 有效（1 signer）；`aapt2 dump badging` 应用名「提醒」。
- **权限**（`aapt2 dump permissions`）：`VIBRATE`、`WAKE_LOCK`、`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`MODIFY_AUDIO_SETTINGS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；**无 INTERNET**。
- **FGS 类型**：`aapt2 dump xmltree` → `foregroundServiceType=0x40000000`（specialUse）+ `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE`。

### 8.3 真机硬证据（无线 adb `10.245.59.106:33275`，Android 17 / SDK 37）

| 检查点 | 结果 |
| --- | --- |
| 守护服务前台 | `dumpsys activity services`：`isForeground=true foregroundId=1002 types=0x40000000`，停止提醒后仍 `isForeground=true` ✅ |
| 息屏命中 | `input keyevent 26` 后 `mWakefulness=Dozing`；`TEST_ALERT` 后 `Awake`；`dumpsys vibrator_manager` 记录 `[0,160,140,160,140,600], repeat=0` 循环波形 ✅ |
| 唤醒锁 | `dumpsys power`：`PARTIAL_WAKE_LOCK 'PersonalWorkbench:AlertHold'` ACQ → `REL` ✅ |
| 通知 | `QQ 提醒 · 自检` + action `[0] "停止提醒"`；另有常驻 `提醒守护中` ✅ |
| 亮屏且 App 在后台 | 按 Home 后自检：通知、停止提醒 action 与唤醒锁均出现 ✅ |
| 停止收尾 | `STOP_ALERT` 后 `QQ 提醒 · 自检` 通知计数 0，唤醒锁 REL，守护服务仍前台 ✅ |
| 强制响铃（原本 `mode_ringer=0` 静音） | 提醒页选「强制」→ `当前：强制响铃`；`dumpsys media.audio_flinger` 本 App 活跃音轨 `yes 14050/11462 ... Usg 4`；`dumpsys audio` 显示 `usage=USAGE_ALARM ... stream: STREAM_ALARM(4)` ✅ |
| 静音+息屏命中响铃 | 活跃音轨 `4900 yes 14050/11462`，停止后活跃音轨计数 0 ✅ |
| 普通响铃静音不响 | 选「普通」→ `静音状态下不响，非静音状态下响`；试听后 `dumpsys media.audio_flinger` 本 App 活跃音轨数 0 ✅ |
| 响铃设置截图 | `screenshots/ring_settings.png` 显示响铃卡片、三态胶囊、试听按钮与说明 ✅ |

### 8.4 28–37 逐项结论

| # | 状态 | 依据 |
| --- | --- | --- |
| 28 息屏亮屏/循环震动/通知/唤醒锁 | ✅ | 8.3 五行硬证据 + `AlertPolicyTest`/`ReminderAlerterTest` |
| 29 亮屏且 App 后台仍提醒 | ✅ | 8.3 亮屏后台自检行 |
| 30 守护服务常驻前台 | ✅ | `dumpsys activity services` |
| 31 停止后资源全部释放 | ✅ | 8.3 停止收尾行 |
| 32 权限无 INTERNET | ✅ | `aapt2 dump permissions` |
| 33 5 分钟兜底与唤醒锁超时 | 🔶 | `AlertService` 定时器与 `CpuWakeLock.TIMEOUT_MS` 静态核对 + 停止链路验证；真机未等待 5 分钟 |
| 34 响铃三态可设置/试听 | ✅ | 提醒页截图 + `RingPolicyTest`/`ReminderViewModelTest` |
| 35 普通响铃静音不响、非静音响 | 🔶 | 静音态真机验证通过；非静音态由 `RingPolicyTest` 覆盖（`settings put global mode_ringer` 不改变荣耀 AudioManager 内部 ringerMode，真机未能可靠切出非静音态） |
| 36 强制响铃静音/息屏以 ALARM 流播放 | ✅ | `dumpsys media.audio_flinger` 活跃音轨 + `USAGE_ALARM` |
| 37 响铃模式纳入备份、旧备份兼容 | ✅ | `BackupManagerTest` 2 例（往返保留 `forced`、旧备份补 `off`） |

### 8.5 仍存在的限制

- #11/#12/#13/#15 真实 QQ 消息验证仍需用户配合；本轮自检走的是与真实命中**相同**的守护服务链路，但不能替代真实通知到达。
- 飞行模式复核 #2 仍会中断无线 adb；电池优化白名单仍需手动设置（FGS 已显著提升后台存活，但不等于免电池优化）。
- 勿扰模式若在系统设置里屏蔽闹钟，强制响铃可能被系统静音，需用户放行。
- 本轮把 App 响铃模式临时设为「普通」做验证，结束后已恢复为默认「关闭响铃」；设备原本 `mode_ringer=0`（静音），验证中的音量调整已复位到静音态。

### 8.6 收尾复核（2026-12-28 17:55，仅文案，不改功能）

- 校正遗留文案：提醒页节奏说明「点「停止震动」可停止」→「点「停止提醒」可停止」，与通知按钮一致；`ReminderAlerter` / `ReminderNotifier` / `ScreenWaker` / `VibrationPlayer` 的相关注释同步；8.5 的「设备响铃」更正为「App 响铃模式」。
- 重跑 `:app:testDebugUnitTest :app:assembleRelease`：BUILD SUCCESSFUL in 2m41s，**123 例 / 18 类，0 失败、0 错误、0 跳过**；APK `app-release.apk` 9,680,542 bytes，`apksigner verify` V2 有效（1 signer），`aapt2 dump badging` 应用名「提醒」；权限仍为 8.2 所列 6 项 + 系统注入项，**无 INTERNET**。
- 真机 `install -r` Success；`screenshots/final_ring_page.png` 显示「响铃」卡片（当前：关闭响铃）、三态胶囊、试听按钮与校正后的「停止提醒」文案；白名单 2 条、节奏「连震两下」等设备数据未改动。

---

## 九、提醒链路反复触发修复 + 微信来源（2026-12-28 19:10）

需求：修复「测试前两次可以，但后面又没反应了，各状态下都没反应」；「加入微信也可以实现同样的提醒」。范围见 `PRD.md` 第 13 节。

### 9.1 根因与改动清单

根因：命中动作只在 `AlertService.onStartCommand` 中执行，`dispatchHit` 靠后台 `startService` 派发；FGS 被系统回收或 Android 14+ 拒绝后台启动后，异常被 `runCatching` 吞掉，提醒链路**无兜底路径**；`onListenerConnected` 只拉起一次 FGS，异常路径不释放唤醒锁、旧定时器不复位，导致重复命中被吞。

| 项 | 实现 | 文件 |
| --- | --- | --- |
| 唯一派发入口 | 同步持锁 → 尽力拉起守护 → 尝试派发服务；失败则应用进程内直接执行，异常统一 `stopAll()` | `reminder/AlertDispatcher.kt`（新增） |
| 可重复触发 | `active` 状态 + `reset()`：新一轮命中先清上一轮震动/响铃/亮屏/通知；`stopAll()` 触发外部清理钩子 | `ReminderAlerter.kt`、`WorkbenchApp.alertStopHook`、`AlertService.onCreate` |
| 服务与锁加固 | `dispatchHit` 返回派发结果、`ensureRunning` 失败降级；已持锁时刷新 `PARTIAL_WAKE_LOCK` 超时；`ACTION_STOP` 撤掉兜底定时器 | `AlertService.kt`、`AlertWakeLock.kt` |
| 自愈 | 通知到达 / 监听断开 / 打开 App 时都尽力重新拉起守护（App 前台启动 FGS 不受后台限制） | `QQListenerService.kt`、`MainActivity.kt` |
| 微信来源 | 来源常量、包名映射、标签与命中记录前缀 | `domain/AlertSources.kt`（新增） |
| 微信监听 | 类名保留，来源扩展到 QQ + 微信；读取 `EXTRA_TITLE` / `EXTRA_CONVERSATION_TITLE` / `EXTRA_SUB_TEXT` 作为候选标题 | `QQListenerService.kt` |
| 匹配扩展 | 微信通用标题、中文冒号 / `[2条]` / `(3条新消息)`、多候选标题重载 | `ReminderMatcher.kt` |
| 通知与来源标签 | 命中通知按来源显示「QQ 提醒」/「微信提醒」，渠道名改「消息提醒」，守护通知文案覆盖两来源 | `ReminderNotifier.kt` |
| 自检入口 | 新增 `TEST_WECHAT_ALERT` 广播与提醒页「测试微信提醒（自检）」按钮 | `ReminderStopReceiver.kt`、`AndroidManifest.xml`、`ReminderScreen.kt` |
| 文案 | 首页 / 提醒页 / 设置页「QQ 震动提醒」→「消息提醒（QQ / 微信）」，「QQ 提醒总开关」→「提醒总开关」，权限引导覆盖两来源 | 三个 `*Screen.kt` |
| 测试 | 新增 `AlertSourcesTest`、`AlertDispatcherTest`；扩充 `ReminderMatcherTest`、`ReminderAlerterTest`；UI 冒烟测试跟随新文案 | `app/src/test/` |

### 9.2 验证结果

- **自动化**：`:app:testDebugUnitTest :app:assembleRelease` BUILD SUCCESSFUL；**138 例 / 20 个测试类，0 失败、0 错误、0 跳过**（较第三轮 123 例 / 18 类新增 15 例、2 个测试类）。
- **APK**：`app/build/outputs/apk/release/app-release.apk` 9,680,570 bytes；`apksigner verify` V2 有效（1 signer）；`aapt2 dump badging` 应用名「提醒」。
- **权限**（`aapt2 dump permissions`）：`VIBRATE`、`WAKE_LOCK`、`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`MODIFY_AUDIO_SETTINGS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；**无 INTERNET**，微信监听未引入任何新权限。
- **广播动作**（`aapt2 dump xmltree`）：receiver 声明 `STOP_ALERT`、`TEST_ALERT`、`TEST_WECHAT_ALERT`、`STOP_SERVICE_ALERT` 四项。
- **代码一致性**：`QQListenerService` 类名与 Manifest 组件名未变，已授予的「通知使用权」不需要重新开启；Room 表结构、备份 schema、`AppSettings` 字段均未改动，旧数据完全兼容。

### 9.3 38–44 逐项结论

| # | 状态 | 依据 |
| --- | --- | --- |
| 38 连续多次命中每次复位并重新提醒 | ✅ | `AlertDispatcherTest`「服务持续不可达时连续多次命中都能重新提醒」、`ReminderAlerterTest`「连续多次命中每次都复位上一轮并重新播放」 |
| 39 守护服务不可达仍在应用内提醒 | ✅ | `AlertDispatcherTest`「守护服务被系统回收或后台启动被拒时仍在应用内完成提醒」 |
| 40 异常时释放唤醒锁且下轮可触发 | ✅ | `AlertDispatcherTest`「执行异常时复位状态不留下卡住的唤醒锁」 |
| 41 微信命中走同一链路、来源标签正确 | ✅ | `AlertSourcesTest`、`ReminderMatcherTest`、`ReminderAlerterTest`「微信来源会透传到通知并在命中记录加前缀」 |
| 42 MessagingStyle / 通用标题 / 未读后缀 | ✅ | `ReminderMatcherTest` 新增 5 例 |
| 43 打开 App 自愈、停止后定时器不残留 | ✅ | `ReminderAlerterTest`「停止提醒会触发外部清理钩子」+ `MainActivity.onResume` / `AlertService` 静态核对 |
| 44 权限与签名、仅新增自检广播 | ✅ | `apksigner verify` + `aapt2 dump permissions` / `dump xmltree` |

### 9.4 真机复核（2026-12-28 19:21 完成）

无线调试重开后设备改用 mDNS 名称 `adb-AVAY025821001984-TR073n._adb-tls-connect._tcp`（原 `10.245.59.106:33275` 端口已失效，连接返回 10061）。Android 17 / SDK 37、`PPG-AN00`；`enabled_notification_listeners` 含 `com.personal.workbench/.reminder.QQListenerService`，三项运行时权限已授予。`install -r` Success，强杀后冷启动 238ms（COLD），直接进首页无登录页。

| 检查点 | 结果 |
| --- | --- |
| 守护服务前台 | `isForeground=true foregroundId=1002 types=0x40000000`；渠道名已更新为「消息提醒」；`createdFromFg=true`（App 前台自愈拉起） ✅ |
| **息屏连续 5 轮自检**（原缺陷复现场景） | 每轮 `mWakefulness=Dozing → Awake`；`CurrentVibration status=running`、`durationMs=-1`、`repeat=0`、`callerInfo=com.personal.workbench`，`createTime` 每轮刷新（19:18:22.996 / 29.468 / 35.620 / 41.884 / 48.074）；每轮通知命中数 1、唤醒锁 ACQ ✅ **5/5 全部有效，不再「两次之后没反应」** |
| 停止收尾 | `STOP_ALERT` 后 `CurrentVibration=null`、命中通知计数 0、`PersonalWorkbench:AlertHold` 最新为 REL、守护服务仍前台 ✅ |
| 亮屏且 App 在后台 | Home 后自检：`mWakefulness=Awake`、循环震动 running、「QQ 提醒 · 自检」+「停止提醒」action、唤醒锁 ACQ ✅ |
| 亮屏且 App 前台 | `am start` 后立即自检仍正常触发，与 `onResume` 的 stopAll 无竞态 ✅ |
| **打开 App 停止提醒** | `am start` 后震动 null、命中通知 0、唤醒锁 REL、FGS 仍 `isForeground=true` ✅ |
| **进程被回收后自愈** | `am kill com.personal.workbench` 后立即自检：循环震动 running（createTime 19:20:46.909）、「QQ 提醒 · 自检」、唤醒锁 ACQ、FGS 重启回前台 ✅ |
| **微信来源自检** | `TEST_WECHAT_ALERT` → 「微信提醒 · 自检」通知 + 循环震动 + 唤醒锁；无「QQ 提醒」标题 ✅ |
| 命中记录来源前缀 | 首页状态卡显示「最近 19:20 · [QQ] 测试提醒（自检）」，`[QQ] ` 前缀真机落库 ✅ |
| 页面文案 | 首页 / 提醒页显示「消息提醒（QQ / 微信）」「通知使用权已开启 · 监听 QQ 与微信」「提醒总开关」「QQ / 微信通用：…」；提醒页含「测试微信提醒（自检）」按钮与响铃卡片 ✅ |
| 截图 | `screenshots/verify4_home.png`、`verify4_reminder.png`、`verify4_ring_wechat.png` |

复现命令（供后续复核）：

```bash
ADB=/d/xiazai/AndroidDev/sdk/platform-tools/adb.exe
DEV="-s adb-AVAY025821001984-TR073n._adb-tls-connect._tcp"   # 无线调试重开后以 adb devices 为准
$ADB $DEV install -r app/build/outputs/apk/release/app-release.apk
for i in 1 2 3 4 5; do
  $ADB $DEV shell am broadcast -a com.personal.workbench.TEST_ALERT -p com.personal.workbench
  $ADB $DEV shell dumpsys vibrator_manager | grep -A5 CurrentVibration | grep status
  $ADB $DEV shell am broadcast -a com.personal.workbench.STOP_ALERT -p com.personal.workbench
done
$ADB $DEV shell am broadcast -a com.personal.workbench.TEST_WECHAT_ALERT -p com.personal.workbench
$ADB $DEV shell dumpsys notification --noredact | grep "微信提醒"
```

也可直接在「提醒」页连点「测试提醒（息屏亮屏 + 持续震动）」与「测试微信提醒（自检）」多次，观察是否每次都亮屏 + 持续震动 + 出现通知，再用「停止提醒」收尾。

### 9.5 仍存在的限制

- 第一至八节的真机限制（真实 QQ 消息 #11/#12/#13/#15、飞行模式 #2、荣耀电池优化白名单、勿扰屏蔽闹钟、普通响铃非静音态）不受本轮影响，仍需用户手动复核。
- 微信通知的标题格式随微信版本与系统厂商而异；若某个联系人/群始终不命中，可在「提醒」页把白名单关键词调整为通知栏里实际显示的名字，本轮已覆盖 MessagingStyle 多候选标题与常见聚合格式。
- 真实微信消息到达的端到端验证仍需用户配合（与第二轮自检链路同理，自检不能替代真实通知到达）。

---

## 十、真实消息后台态修复 + 持续震动（2026-12-28 20:10）

需求：「只有在打开应用状态才有反应，修复一下，并且持续震动」。范围见 `PRD.md` 第 14 节（45–50），不改动定稿范围、数据模型、备份 schema 与权限清单。

### 10.1 根因与改动清单

根因：**自检广播与真实消息走的是两条路径**。广播直连 `AlertDispatcher.dispatch`，真实消息却在 NLS 回调协程里读 DataStore / Room 再派发；息屏 Doze 下回调窗口极短，协程与磁盘 IO 跑不完，进程被冻结，于是只有 App 打开（退出 Doze）才有反应。此外 `repeat=0` 无限循环波形依赖 App 进程内的 Handler 定时器取消，进程被冻结时收尾不可靠。

| 项 | 实现 | 文件 |
| --- | --- | --- |
| 内存快照 | `AlertConfig(settings, whitelist, ready)`；提醒页已有 Flow + `onListenerConnected` + `onResume` 刷新，冷启动首次命中阻塞预热 | `domain/AlertConfig.kt`（新增）、`WorkbenchApp.kt`、`ui/Factories.kt`、`feature/reminder/ReminderViewModel.kt` |
| NLS 同步回调 | 回调线程同步匹配、同步派发；不启动协程、不读磁盘 | `reminder/QQListenerService.kt` |
| 唯一同步派发 | 同步持锁 → 尽力拉起守护 → 读快照 → `hitNow`；命中记录等 IO 事后异步 | `reminder/AlertDispatcher.kt`、`reminder/ReminderStopReceiver.kt` |
| 同步快速路径 | `hitNow(title, keyword, source, settings, timings)`；以 `AlertVibrator.isPlaying` 判断是否需重新起振 | `reminder/ReminderAlerter.kt` |
| 持续震动 | `loopingWaveform` 展开为系统侧有限长波形（最多 300 周期），不依赖 App 定时器 | `domain/VibrationPatterns.kt`、`reminder/VibrationPlayer.kt` |
| 自愈/保活 | `onResume` / `onListenerConnected` / `onListenerDisconnected` 刷新快照并拉起守护（沿用第九节） | `MainActivity.kt`、`QQListenerService.kt`、`AlertService.kt` |

### 10.2 验证结果

- **自动化**：`:app:testDebugUnitTest :app:assembleRelease` BUILD SUCCESSFUL in 2m2s；**149 例 / 20 个测试类，0 失败、0 错误、0 跳过**（较第四轮 138 例新增 11 例：`AlertDispatcherTest` 同步派发/服务不可达/预热/波形结束后重起振等，`ReminderAlerterTest` 同步快速路径与波形结束后重起振，`VibrationPatternsTest.loopingWaveform`）。
- **APK**：`app/build/outputs/apk/release/app-release.apk` **9,680,570 bytes**，`apksigner verify` V2 有效（Signer #1，SHA-256 `721b574b…72`）；`aapt2 dump badging` 应用名仍为「提醒」。最终于 20:18 重新打包一次（仅补 `VibrationPlayer` 波形下发失败时不误报播放状态），149 例测试与权限核验随之重跑通过。
- **权限**：`aapt2 dump permissions` 仍是 `VIBRATE`、`WAKE_LOCK`、`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`MODIFY_AUDIO_SETTINGS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；**无 INTERNET**。
- **静态核对**：`AlertService` 组件名、`QQListenerService` 组件名、receiver 4 个广播动作、Room 表与备份 schema 均未改动，已授予的「通知使用权」与设备数据不受影响。

### 10.3 45–50 逐项结论

| # | 状态 | 依据 |
| --- | --- | --- |
| 45 NLS 回调不启协程、不读磁盘 | ✅ | `QQListenerService.onNotificationPosted` 同步读 `snapshot().whitelist`；`AlertDispatcherTest`「派发在调用线程同步启动循环震动不依赖协程」 |
| 46 同步派发不依赖守护服务可达 | ✅ | `AlertDispatcherTest`「守护服务启动被拒时仍同步完成提醒」：1 次震动、0 次取消、错误已记录、命中记录仍落库 |
| 47 缓存未就绪预热后仍同步提醒 | ✅ | `AlertDispatcherTest`「缓存未就绪时预热一次后同步提醒」：`warmCalls=1`、`ready=true`、震动 1 次 |
| 48 循环波形自带系统侧上限 | ✅ | `VibrationPatternsTest` 3 例；真机 `playedEffect = Composed{segments=[Step{…} × 1200]}`、`status=running`（见 10.4） |
| 49 波形结束后再次命中重新起振 | ✅ | `ReminderAlerterTest`「同步快速路径在循环波形自然结束后仍能重新起振」、`AlertDispatcherTest`「循环波形自然结束后再次命中仍会重新震动」 |
| 50 权限/签名/应用名/既有数据 | ✅ | `apksigner verify` + `aapt2 dump permissions` / `dump badging`；真机 `install -r` Success |

### 10.4 真机复核（2026-12-28 20:09，首轮通过，随后设备掉线）

无线调试重开后端口为 `10.245.59.106:43971`（mDNS 名称 `adb-AVAY025821001984-TR073n._adb-tls-connect._tcp` 同时可用）。Android 17 / SDK 37；`install -r` Success，`lastUpdateTime=2026-12-28 20:08:55`（对应 20:08 打包版本；20:18 最终交付版仅多一处波形下发失败的兜底布尔，正常路径一致、未再安装）；`enabled_notification_listeners` 含 `com.personal.workbench/.reminder.QQListenerService`；`dumpsys activity services com.personal.workbench` 显示 `AlertService isForeground=true foregroundId=1002 types=0x40000000`、`startForegroundCount=1`，`QQListenerService` 由 `android` 绑定常驻；`dumpsys deviceidle` 为 `mScreenOn=false / mCharging=false / mState=INACTIVE`。

| 检查点 | 结果 |
| --- | --- |
| **息屏 + App 后台自检（第 1 轮）** | `mWakefulness=Dozing` → 广播 `TEST_ALERT` → `Awake`；`CurrentVibration status=running`、`createTime=12-28 20:09:21.846`、`callerInfo=uid=11462 opPkg=com.personal.workbench`；`playedEffect` 为 **1200 段 Composed 有限长循环波形**（`连震两下` × 300 周期 ≈ 2.75 分钟，系统侧独立播放）；通知「QQ 提醒 · 自检」含「停止提醒」action；`PersonalWorkbench:AlertHold (partial)` ACQ ✅ |
| **息屏连续 5 轮自检** | 第 1 轮 `Dozing→Awake` / 波形 1200 段 / 通知 1 / 唤醒锁 ACQ（20:10:01.010）；**第 2 轮起设备 `adb.exe: device offline`、10060，mDNS 无服务，未能完成 5 轮**，不宣称通过 |
| 停止收尾（掉线前最后一次广播） | 单独一轮 `STOP_ALERT` 后命中通知计数 0（见 9.4 的完整收尾证据，本轮未重复取全量） |

**本轮真机限制（不宣称通过）**：① 息屏后无线调试掉线，5 轮连续复核与 `am kill` 自愈场景未在新版 APK 上重跑（第四轮 19:21 的旧版证据不替代本轮）；② 自检广播与 NLS 回调共用同一个 `AlertDispatcher.dispatch`，但**真实通知到达触发的 NLS 同步回调仍需真实 QQ / 微信消息验证**；③ 9.5 与第 6 节列出的真实消息、飞行模式、电池优化白名单、勿扰屏蔽闹钟等老限制不变。

复现命令（设备恢复后）：

```bash
ADB=/d/xiazai/AndroidDev/sdk/platform-tools/adb.exe
DEV="-s 10.245.59.106:43971"   # 无线调试重开后端口会变，以 adb devices / adb mdns services 为准
export MSYS_NO_PATHCONV=1
$ADB $DEV install -r app/build/outputs/apk/release/app-release.apk
for i in 1 2 3 4 5; do
  $ADB $DEV shell am broadcast -a com.personal.workbench.STOP_ALERT -p com.personal.workbench
  $ADB $DEV shell dumpsys power | grep mWakefulness        # 应为 Dozing（必要时 input keyevent 26 息屏）
  $ADB $DEV shell am broadcast -a com.personal.workbench.TEST_ALERT -p com.personal.workbench
  $ADB $DEV shell dumpsys vibrator_manager | grep -A4 CurrentVibration | grep -E "status|createTime"
  $ADB $DEV shell dumpsys vibrator_manager | grep "playedEffect =" | grep -o "Step{" | wc -l
  $ADB $DEV shell dumpsys power | grep PersonalWorkbench:AlertHold | tail -1
done
```

最省事的是在手机上「提醒」页连点几次「测试提醒（息屏亮屏 + 持续震动）」，每次都应亮屏 + 持续震动 + 出现通知，再用「停止提醒」收尾；然后用另一台设备给白名单联系人发真实 QQ / 微信消息做端到端确认。

---

## 十一、替换为指定背景图（2026-12-28 23:30）

需求：「把 app 背景改为这个图片，完善 app」，图片为 `45.jpg`（黄昏公路长图，1264×2228，892 KB）。范围见 `PRD.md` 第 15 节（51–55），**只改表现层背景**，不动提醒链路、数据模型、备份 schema、权限与定稿功能。

### 11.1 改动清单

| 项 | 实现 | 文件 |
| --- | --- | --- |
| 背景资源 | `res/drawable-nodpi/bg_road_dusk.jpg`（nodpi 避免密度缩放） | 新增 |
| 全屏底图 | `Image` + `ContentScale.Crop` + `Alignment.Center` 等比裁切铺满；`GlassBackground` 入口名不变 | `ui/Liquid.kt` |
| 光学叠层 | 图片色阶五色对角渐变、45° 斜纹、横向细网格、蓝/橙柔光团，纹理 alpha 降到 0.022 / 0.018 | `ui/Glass.kt`、`ui/Liquid.kt` |
| 可读性 | 竖向遮罩只在顶/底加深，中部约 25%；`panelColor` 加深到 `0x8C0B1420`；兜底底色改图片取色 | 同上 |
| 主题 | 仍为深色 M3、白字，无新增权限/页面 | `ui/Theme.kt` 未改 |

调参过程：首版遮罩过重（中部 45%）导致云、霞光、公路几乎看不出、斜纹像划痕；按 23:25 真机截图调轻后定稿（顶部 55%、中部 20–25%、底部 40–65%）。

### 11.2 验证结果

- **自动化**：`:app:testDebugUnitTest` BUILD SUCCESSFUL，**149 例 / 20 类，0 失败 0 错误 0 跳过**；`painterResource` 加载 JPEG 在 Robolectric 下正常，UI 冒烟测试未受影响。
- **APK**：`app/build/outputs/apk/release/app-release.apk` **10,573,018 bytes**（23:25，较上版 +892,448 bytes 即图片体积），`apksigner verify` V2 有效；`aapt2 dump badging` 应用名仍为「提醒」。
- **权限**：`aapt2 dump permissions` 仍是 `VIBRATE`、`WAKE_LOCK`、`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`MODIFY_AUDIO_SETTINGS` + 系统注入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；**无 INTERNET**。

### 11.3 51–55 逐项结论

| # | 状态 | 依据 |
| --- | --- | --- |
| 51 五 Tab 共用背景、等比裁切铺满 | ✅ | `AppRoot` → `GlassBackground` → `LiquidBackdrop`；真机首页与提醒页截图 |
| 52 亮云/霞光区白字可读 | ✅ | 23:25 真机截图：卡片内文字、日期、底栏标签均清晰；遮罩与 `panelColor` 静态核对 |
| 53 提醒链路与数据不受影响 | ✅ | 149 例测试全绿；真机自检 `TEST_ALERT` 得 `status=running`、1200 段持续波形、通知 1、唤醒锁 ACQ，`STOP_ALERT` 后通知 0 |
| 54 权限/签名/应用名 | ✅ | `apksigner verify` + `aapt2 dump permissions` / `dump badging` |
| 55 既有数据不重置、冷启动正常 | ✅ | `install -r` 后白名单 3 条（QQTestFriend / 彭嘉瑞 / 吴佳妮）、备忘 `be ta note`、今日命中 50 次均完好；冷启动 WARM 262ms |

### 11.4 真机复核（2026-12-28 23:25，设备在线）

无线调试端口为 `10.245.59.106:46035`，adb ID `adb-AVAY025821001984-TR073n._adb-tls-connect._tcp`。`install -r` Success，冷启动 WARM 262ms，`uiautomator dump` 得 dock 实际 bounds `[110,2639][197,2695]` 等五个 Tab。

| 检查点 | 结果 |
| --- | --- |
| 首页（`screenshots/bg_home4.png`） | 深蓝夜空、月亮、云层、橙色霞光与公路/卡车清晰可辨；「2026-12-28 周一」、三张卡片内白字、底栏五个标签均清晰 ✅ |
| 提醒页（`screenshots/bg_reminder.png`） | 「消息提醒（QQ / 微信）」、状态卡、白名单 3 条、水珠开关、「+ 添加」渐变胶囊、震动节奏卡在图片背景上均可读 ✅ |
| 自检链路 | `TEST_ALERT` → `CurrentVibration status=running`（createTime 23:27:21.828）、`playedEffect` 1200 段、通知「QQ 提醒 · 自检」、`PersonalWorkbench:AlertHold` ACQ；`STOP_ALERT` 后通知 0 ✅ |
| 数据完整性 | 白名单 3 条、最近 `20:20 · [微信] 彭嘉瑞`、备忘与备份提醒条不变 ✅ |

截屏小插曲：荣耀 `PreloadDisplay` 虚拟显示干扰时曾抓到 2800×1264 横屏图，重截后为正常 1264×2800；无效截图已清理。

先前各轮仍未闭环的限制不变：真实 QQ / 微信消息端到端验证、飞行模式 #2、荣耀电池优化白名单、勿扰屏蔽闹钟、普通响铃非静音态。

---

## 十二、按 Pixso 液态玻璃 + iOS 26 Liquid Glass 复刻视觉层（2027-01-01）

需求：「复刻，按照Pixso里的液态玻璃教程、iOS UI等复刻到app上」。参考 Pixso 液态玻璃教程/帮助文档（光源角度与亮度、折射、深度、色散、模糊、亮度、饱和度、渐进模糊）与 Apple iOS 26 Liquid Glass 规范（材质分层、禁止玻璃叠玻璃、`.regular` 变体、胶囊与悬浮 TabBar）。**只改表现层**，范围见 `PRD.md` 第 16 节（56–62）。

> Pixso MCP 当时返回 `please open a design file`（没有打开的设计稿），因此按 Pixso 公开教程参数体系 + iOS 26 规范复刻；若之后在 Pixso 打开具体设计稿，可再按稿校准。

### 12.1 改动清单

| 项 | 实现 | 文件 |
| --- | --- | --- |
| Token 体系 | iOS 系统语义色（蓝 `#0A84FF`、青 `#64D2FF`、绿 `#30D158`、橙 `#FF9F0A`、红 `#FF453A`…）；`LIGHT_ANGLE=-45°`；材质分层 `materialDeep` / `panelColor` | `ui/Glass.kt`（重写） |
| 字阶 | iOS 比例 Typography（32/28/22/17/15/13sp）；主色改 systemBlue + 白字 | `ui/Theme.kt` |
| 画布层 | 保留黄昏公路背景；去掉斜纹/网格，只留低透明度对角叠层 + 可读性遮罩 + 左上冷色辉光 | `ui/Liquid.kt` |
| 内容层卡片 | 深色厚材质（26 圆角、顶部镜面高光、底部内阴影、白 14%→5% 顶光渐变），不再玻璃叠玻璃 | `ui/Liquid.kt` |
| 功能层 Dock | iOS 26 浮动 TabBar：胶囊玻璃底 + 单个白色玻璃选中胶囊（弹簧滑动）+ 色散细边；点击仍由 `NavigationBarItem` 承载 | `ui/Liquid.kt` |
| 开关 | iOS 风格：关闭白 16% 轨道 / 开启系统绿 + 白色圆钮，按压横向拉伸 | `ui/Liquid.kt` |
| 按钮 | `.glassProminent` 蓝青渐变胶囊 + 高光描边 + 蓝色柔光；禁用为半透明白 | `ui/Liquid.kt` |
| 胶囊/进度条 | 选中白色玻璃胶囊；10dp 细胶囊进度条（蓝青渐变 + 顶部高光） | `ui/Liquid.kt` |
| 弹层/提示 | `FormSheet` 顶部 32dp 圆角 + 拖拽条；Snackbar 改胶囊 | `ui/Glass.kt`、`ui/Components.kt`、`ui/AppRoot.kt` |
| 大字标题 | 首页日期 `headlineLarge` 32sp/700；提醒 / 设置 / 备忘 / 计划页标题同步 | `HomeScreen.kt` 等 4 个 Screen |
| 删除操作 | 左滑揭示与白名单删除改 iOS 红 `#FF453A` | `ui/Components.kt`、`ReminderScreen.kt` |

中途否决项：曾实现 `ui/Squircle.kt`（`Outline.Generic` 连续曲率圆角），但用于卡片 `shadow` + `clip` 后在 Robolectric 下**卡片内 Checkbox 完全点不动**（`FullFlowSmokeTest` 失败）。逐项实验确认是自定义 Outline 裁剪导致命中测试失效，已删除该文件、回退 `RoundedCornerShape(26.dp)`。

### 12.2 验证结果

- **自动化**：`:app:testDebugUnitTest :app:assembleRelease` BUILD SUCCESSFUL；**149 例 / 20 类，0 失败 0 错误 0 跳过**（含 `FullFlowSmokeTest` 勾选联动、`AppRootSmokeTest` 五 Tab 切换、`PermissionRefreshTest`）。
- **APK**：`app/build/outputs/apk/release/app-release.apk` **10,589,402 bytes**；`apksigner verify` V2 有效；`aapt2 dump badging` 应用名「提醒」。
- **权限**：仍为 `VIBRATE`、`WAKE_LOCK`、`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`MODIFY_AUDIO_SETTINGS` + 系统注入 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，**无 INTERNET**。
- **离屏视觉核对**（真机离线，改用 Robolectric `@GraphicsMode(NATIVE)` + `activity.window.decorView.draw(Canvas)` 渲染整屏，尺寸 411dp×891dp @xhdpi）：
  - `screenshots/ios_home.png`：大标题日期、三张深色玻璃卡、iOS 蓝文字链、蓝渐变「记下」、胶囊 Dock 选中「首」。
  - `screenshots/ios_reminder.png`：大标题「消息提醒（QQ / 微信）」、iOS 蓝「去开启通知使用权」、绿色开关、蓝渐变「+ 添加」、白色玻璃选中胶囊「两短一长」。
  - `screenshots/ios_settings.png`：大标题「数据与设置」、iOS 蓝「导出备份」、三枚绿色开关、红字「清空全部数据」、Dock 选中「设」。

### 12.3 56–62 逐项结论

| # | 状态 | 依据 |
| --- | --- | --- |
| 56 三层材质不玻璃叠玻璃 | ✅（离屏） | `Glass.kt` / `Liquid.kt` 静态核对；`ios_*.png` 卡片内为纯色厚材质 + 控件玻璃 |
| 57 Dock 悬浮玻璃胶囊 + 白色指示器，切换正常 | ✅ | `AppRootSmokeTest` / `FullFlowSmokeTest` 导航通过；`ios_home.png` / `ios_settings.png` 选中位置正确 |
| 58 开关 / 胶囊 / 进度条 / 主按钮为 iOS 26 形态 | ✅（离屏 + 真机） | `ios_*.png` 与真机截图 `ios_device_*.png` |
| 59 大标题、iOS 字阶、语义色统一 | ✅ | `Theme.kt` + 截图（提醒页标题 28sp 单行微调见 12.4） |
| 60 交互不因视觉改造失效 | ✅ | 149 例全绿；曾因 `SquircleShape` 失效已定位并回退 |
| 61 权限 / 签名 / 应用名 | ✅ | `apksigner` / `aapt2` |
| 62 真机视觉复核 | ✅（19:51 完成） | 见 12.4：五页真机截图与自检链路硬证据；提醒页大标题初装为 32sp 折行出现孤字「信）」，微调为 28sp 后单行 |

复现真机复核（设备在线后）：

```bash
ADB=/d/xiazai/AndroidDev/sdk/platform-tools/adb.exe
$ADB devices                      # 以实际设备 ID 为准
$ADB -s <ID> install -r app/build/outputs/apk/release/app-release.apk
$ADB -s <ID> shell am start -n com.personal.workbench/.MainActivity
$ADB -s <ID> exec-out screencap -p > screenshots/ios_home_device.png
```

先前各轮未闭环的限制不变：真实 QQ / 微信消息端到端验证、飞行模式 #2、荣耀电池优化白名单、勿扰屏蔽闹钟、普通响铃非静音态。


### 12.4 真机复核（2027-01-01 19:46–19:52，#62 闭环）

设备通过「无线调试 → 使用配对码配对设备」重新配对（`Successfully paired`），连接端口为 `10.245.179.56:44375`（端口随开关页面变化，用 `adb mdns services` 轮询 `_adb-tls-connect._tcp` 自动发现）。`install -r` Success，WARM 启动 263ms。

| 检查点 | 结果 |
| --- | --- |
| 首页（`screenshots/ios_device_home.png`） | 大标题「2027-01-01 周五」、深色厚材质卡片、iOS 蓝文字链、胶囊 Dock 选中「首页」白色玻璃胶囊 ✅ |
| 提醒页（`screenshots/ios_device_reminder.png`） | 大标题 28sp 单行（微调后无孤字）、iOS 绿色开关、蓝渐变「+ 添加」、白名单「启用/停用」蓝链接 +「删除」iOS 红、白玻璃选中胶囊「提/提醒」 ✅ |
| 设置页（`screenshots/ios_device_settings.png`） | 大标题「数据与设置」、iOS 蓝「导出备份」胶囊、三枚绿色开关、红字「清空全部数据」、Dock 选中「设/设置」 ✅ |
| 自检链路 | `TEST_ALERT` → `CurrentVibration status=running`（createTime 19:51:16.048）、`playedEffect` 1200 段持续波形、通知「QQ 提醒 · 自检」、`PersonalWorkbench:AlertHold` ACQ；`STOP_ALERT` 后通知 0 ✅ |
| 数据 | 白名单 2 条（彭嘉瑞 / 武佳妮）、最近命中 `12:17 · [微信] 彭嘉瑞`（今日真实微信命中记录保留）、备忘与备份状态未受影响 ✅ |

提醒页标题微调：`ReminderScreen` 标题从 `headlineLarge`(32sp) 改为 `headlineMedium`(28sp)，避免 361dp 屏宽下折行出现孤字；其余页面维持 32sp 大标题。重跑 149 例全绿后重新打包安装。
