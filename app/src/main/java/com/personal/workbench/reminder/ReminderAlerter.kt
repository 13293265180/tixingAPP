package com.personal.workbench.reminder

import com.personal.workbench.data.AppSettings
import com.personal.workbench.domain.AlertPolicy
import com.personal.workbench.domain.AlertSources
import com.personal.workbench.domain.VibrationPatterns

/** 震动控制抽象，便于替换与测试 */
interface AlertVibrator {
    /** 循环波形是否仍在播放；波形自然结束 / 被取消后必须返回 false */
    val isPlaying: Boolean get() = false
    fun play(timings: LongArray, looping: Boolean = false, maxDurationMs: Long = VibrationPlayer.DEFAULT_MAX_MS)
    fun cancel()
}

/** 屏幕控制抽象：isScreenOn 用于判断是否需要主动点亮 */
interface AlertScreen {
    val isScreenOn: Boolean
    fun wake()
    fun release()
}

/** 提醒通知抽象 */
interface AlertNotifier {
    fun notifyHit(sourceTitle: String, keyword: String, source: String = AlertSources.QQ)
    fun cancel()
}

/**
 * 白名单命中后的统一动作编排：
 * 记录命中 → 息屏则点亮屏幕 → 按节奏持续循环震动 → 按响铃模式响铃 → 发可「停止提醒」的通知。
 *
 * 可重复触发：每次 onHit 先 reset() 清掉上一轮的震动、响铃、亮屏与通知，
 * 避免连续命中时被上一轮的残留状态吞掉；stopAll() 额外释放唤醒锁并通知外部清理定时器。
 */
class ReminderAlerter(
    private val vibrator: AlertVibrator,
    private val screen: AlertScreen,
    private val notifier: AlertNotifier,
    private val settingsProvider: suspend () -> AppSettings,
    private val recordHit: suspend (sourceTitle: String, keyword: String) -> Unit,
    /** 响铃播放器；默认空实现以兼容既有测试与无音频环境 */
    private val ringer: AlertRinger = NoOpRinger,
    /** CPU 唤醒锁；息屏/Doze 下保证整条链路跑完 */
    private val hold: AlertHold = NoOpHold,
    /** 停止提醒时的外部清理钩子（如撤掉守护服务的兜底定时器） */
    private val onStopped: () -> Unit = {}
) {
    /** 上一轮提醒是否仍在持续；用于只在必要时复位，避免多余的系统调用 */
    @Volatile
    private var active = false

    /**
     * 同步快速路径：不读 DataStore / Room、不依赖协程调度，在系统通知回调窗口内立即启动提醒。
     * 息屏 / Doze 下进程随时可能被冻结，必须先把循环波形交给系统 VibratorService。
     * 以播放器真实状态判断「是否仍在持续震动」：波形有 5 分钟系统侧上限，自然结束后
     * 进程内标记会残留，若不重新起振，下一次命中就会静默 —— 这正是「后面就没反应」的复发点。
     * 仍在持续震动时只更新通知，不打断正在进行的震动与响铃。
     */
    fun hitNow(
        sourceTitle: String,
        keyword: String,
        source: String,
        settings: AppSettings,
        timings: LongArray
    ) {
        val decision = AlertPolicy.decide(
            reminderEnabled = settings.reminderEnabled,
            matched = true,
            screenOn = screen.isScreenOn,
            ringMode = settings.ringMode
        )
        if (!decision.vibrate) {
            if (active || vibrator.isPlaying) reset()
            active = false
            hold.release()
            return
        }
        hold.acquire()
        if (!vibrator.isPlaying) {
            active = true
            if (decision.wakeScreen) screen.wake()
            vibrator.play(timings, looping = decision.looping)
            runCatching { ringer.play(decision.ringMode) }
        }
        if (decision.showNotification) notifier.notifyHit(sourceTitle, keyword, source)
    }

    suspend fun onHit(sourceTitle: String, keyword: String, source: String = AlertSources.QQ) {
        val settings = settingsProvider()
        val decision = AlertPolicy.decide(
            reminderEnabled = settings.reminderEnabled,
            matched = true,
            screenOn = screen.isScreenOn,
            ringMode = settings.ringMode
        )
        if (!decision.vibrate) {
            // 总开关关闭：连正在进行的提醒也一并收掉，保证完全静默
            if (active) reset()
            active = false
            hold.release()
            return
        }

        // 新一轮命中先复位上一轮，保证第 N 次命中一定重新震动、亮屏与响铃
        if (active) reset()
        active = true
        hold.acquire()
        recordHit(AlertSources.prefix(source) + sourceTitle, keyword)
        if (decision.wakeScreen) screen.wake()
        val timings = VibrationPatterns.resolve(settings.patternId, settings.customPattern)
        vibrator.play(timings, looping = decision.looping)
        // 响铃失败不能影响震动与通知链路
        runCatching { ringer.play(decision.ringMode) }
        if (decision.showNotification) notifier.notifyHit(sourceTitle, keyword, source)
    }

    /** 清掉表现层资源，但不释放唤醒锁、不触发外部钩子（供新一轮命中复用） */
    private fun reset() {
        vibrator.cancel()
        runCatching { ringer.stop() }
        screen.release()
        notifier.cancel()
    }

    /** 用户打开 App / 点通知「停止提醒」/ 兜底超时 / 链路异常时的统一收尾 */
    fun stopAll() {
        reset()
        active = false
        hold.release()
        runCatching(onStopped)
    }
}
