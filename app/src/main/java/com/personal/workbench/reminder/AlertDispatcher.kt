package com.personal.workbench.reminder

import com.personal.workbench.domain.AlertConfig
import com.personal.workbench.domain.AlertSources
import com.personal.workbench.domain.VibrationPatterns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 命中动作的唯一派发入口，**同步执行**。
 *
 * 第五轮修复：此前真实消息走 NLS 回调协程 → 读 DataStore/Room → 再派发，
 * 而自检广播直接派发，两条路径不同。息屏 / Doze 下系统只给通知回调一个极短窗口，
 * 协程与 IO 跑不完，于是「只有打开应用时才有反应」。
 *
 * 现在回调里同步完成：持唤醒锁 → 读内存快照 → 启动循环震动 / 亮屏 / 响铃 / 通知，
 * 循环波形交给系统 VibratorService 独立播放；命中记录等 IO 全部放到事后异步。
 * 前台守护服务只负责提升进程优先级，不再是动作能否执行的前提。
 */
class AlertDispatcher(
    private val alerter: ReminderAlerter,
    private val hold: AlertHold,
    private val scope: CoroutineScope,
    /** 同步读取内存快照，不触碰磁盘 */
    private val snapshotProvider: () -> AlertConfig,
    /** 缓存未就绪时的一次性阻塞预热（仅进程重启后的首次命中会触发） */
    private val ensureSnapshot: () -> Unit = {},
    /** 命中记录落库，异步执行且失败不影响提醒 */
    private val recordHit: suspend (String, String) -> Unit = { _, _ -> },
    /** 尽力拉起常驻守护，失败不影响提醒 */
    private val ensureService: () -> Unit = {},
    /** 异常日志钩子，避免纯 JVM 测试触碰 Android Log */
    private val onError: (Exception) -> Unit = {}
) {
    /** 供通知监听做同步白名单匹配；必要时预热一次 */
    @Synchronized
    fun snapshot(): AlertConfig {
        var config = snapshotProvider()
        if (!config.ready) {
            runCatching(ensureSnapshot).onFailure { if (it is Exception) onError(it) }
            config = snapshotProvider()
        }
        return config
    }

    fun dispatch(title: String, keyword: String, source: String = AlertSources.QQ) {
        // 同步持锁：通知到达会短暂唤醒系统，此时不持锁则后续动作可能被冻结
        hold.acquire()
        runCatching(ensureService).onFailure { if (it is Exception) onError(it) }
        try {
            val config = snapshot()
            val timings = VibrationPatterns.resolve(config.settings.patternId, config.settings.customPattern)
            // 关键：同步把循环波形下发给系统，不依赖协程调度
            alerter.hitNow(title, keyword, source, config.settings, timings)
            scope.launch {
                try {
                    recordHit(AlertSources.prefix(source) + title, keyword)
                } catch (e: Exception) {
                    onError(e)
                }
            }
        } catch (e: Exception) {
            onError(e)
            alerter.stopAll()
        }
    }

    /** 兼容守护服务的调用形式，实际走同一条同步路径 */
    fun execute(title: String, keyword: String, source: String = AlertSources.QQ) =
        dispatch(title, keyword, source)
}
