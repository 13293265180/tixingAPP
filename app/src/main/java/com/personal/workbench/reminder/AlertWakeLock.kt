package com.personal.workbench.reminder

import android.content.Context
import android.os.PowerManager

/**
 * 提醒期间的 CPU 唤醒锁抽象。
 * 息屏 / Doze 状态下，仅靠通知监听的 binder 回调不足以保证协程、震动与响铃链路跑完，
 * 命中时同步持有 PARTIAL_WAKE_LOCK，让进程在提醒结束前保持 CPU 运行。
 */
interface AlertHold {
    fun acquire()
    fun release()
}

class CpuWakeLock(context: Context) : AlertHold {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var lock: PowerManager.WakeLock? = null

    @Synchronized
    override fun acquire() {
        val current = lock
        if (current != null && current.isHeld) {
            // 非引用计数锁：重复 acquire 会刷新超时，保证连续命中时 CPU 唤醒不中断
            runCatching { current.acquire(TIMEOUT_MS) }
            return
        }
        val next = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "PersonalWorkbench:AlertHold"
        )
        next.setReferenceCounted(false)
        runCatching {
            next.acquire(TIMEOUT_MS)
            lock = next
        }
    }

    @Synchronized
    override fun release() {
        runCatching { lock?.takeIf { it.isHeld }?.release() }
        lock = null
    }

    companion object {
        /** 略长于 5 分钟震动兜底，防止异常情况下永久持锁 */
        const val TIMEOUT_MS = 5 * 60 * 1000L + 30_000L
    }
}

/** 测试/降级用的空实现，不触碰系统资源 */
object NoOpHold : AlertHold {
    override fun acquire() = Unit
    override fun release() = Unit
}
