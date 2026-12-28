package com.personal.workbench

import android.app.Application
import android.util.Log
import com.personal.workbench.backup.BackupManager
import com.personal.workbench.data.AppDatabase
import com.personal.workbench.data.DataRepository
import com.personal.workbench.data.MemoRepository
import com.personal.workbench.data.PlanRepository
import com.personal.workbench.data.ReminderRepository
import com.personal.workbench.data.SettingsStore
import com.personal.workbench.domain.AlertConfig
import com.personal.workbench.reminder.AlertDispatcher
import com.personal.workbench.reminder.AlertService
import com.personal.workbench.reminder.CpuWakeLock
import com.personal.workbench.reminder.ReminderAlerter
import com.personal.workbench.reminder.ReminderNotifier
import com.personal.workbench.reminder.RingPlayer
import com.personal.workbench.reminder.ScreenWaker
import com.personal.workbench.reminder.VibrationPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class WorkbenchApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 由 AlertService 注册：任一 stopAll() 都要撤掉守护服务的兜底定时器 */
    @Volatile
    var alertStopHook: () -> Unit = {}

    /**
     * 提醒链路的内存快照：偏好 + 白名单。
     * 息屏 / Doze 下通知回调窗口极短，命中时必须同步可读，不能临时读 DataStore / Room。
     */
    @Volatile
    var alertConfig: AlertConfig = AlertConfig()
        private set

    @Synchronized
    fun updateConfig(block: (AlertConfig) -> AlertConfig) {
        alertConfig = block(alertConfig)
    }

    /** 缓存未就绪时的一次性阻塞预热，只在进程重启后的首次命中触发 */
    private fun warmAlertConfig() {
        runBlocking(Dispatchers.IO) { loadConfig() }
    }

    /** 一次性刷新（非 Flow 常驻），由打开 App / 系统绑定监听 / 备份恢复触发 */
    fun refreshAlertConfig() {
        appScope.launch(Dispatchers.IO) { runCatching { loadConfig() } }
    }

    private suspend fun loadConfig() {
        val settings = settingsStore.current()
        val whitelist = reminderRepository.observeWhitelist().first()
        updateConfig { AlertConfig(settings, whitelist, ready = true) }
    }

    lateinit var database: AppDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var planRepository: PlanRepository
        private set
    lateinit var memoRepository: MemoRepository
        private set
    lateinit var reminderRepository: ReminderRepository
        private set
    lateinit var dataRepository: DataRepository
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var vibrationPlayer: VibrationPlayer
        private set
    lateinit var screenWaker: ScreenWaker
        private set
    lateinit var reminderNotifier: ReminderNotifier
        private set
    lateinit var ringPlayer: RingPlayer
        private set
    lateinit var alertHold: CpuWakeLock
        private set
    lateinit var reminderAlerter: ReminderAlerter
        private set
    lateinit var alertDispatcher: AlertDispatcher
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.build(this)
        settingsStore = SettingsStore(this)
        planRepository = PlanRepository(database.planDao())
        memoRepository = MemoRepository(database.memoDao())
        reminderRepository = ReminderRepository(database.whitelistDao(), database.hitRecordDao(), settingsStore)
        dataRepository = DataRepository(database)
        backupManager = BackupManager(dataRepository, settingsStore)
        vibrationPlayer = VibrationPlayer(this)
        screenWaker = ScreenWaker(this)
        reminderNotifier = ReminderNotifier(this)
        reminderNotifier.ensureChannel()
        ringPlayer = RingPlayer(this)
        alertHold = CpuWakeLock(this)
        reminderAlerter = ReminderAlerter(
            vibrator = vibrationPlayer,
            screen = screenWaker,
            notifier = reminderNotifier,
            settingsProvider = { settingsStore.current() },
            recordHit = { title, keyword -> reminderRepository.recordHit(title, keyword) },
            ringer = ringPlayer,
            hold = alertHold,
            onStopped = { alertStopHook() }
        )
        alertDispatcher = AlertDispatcher(
            alerter = reminderAlerter,
            hold = alertHold,
            scope = appScope,
            snapshotProvider = { alertConfig },
            ensureSnapshot = { warmAlertConfig() },
            recordHit = { title, keyword -> reminderRepository.recordHit(title, keyword) },
            ensureService = { AlertService.ensureRunning(this@WorkbenchApp) },
            onError = { Log.w(TAG, "提醒链路异常", it) }
        )
    }

    companion object {
        private const val TAG = "WorkbenchAlert"
    }
}
