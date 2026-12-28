package com.personal.workbench.reminder

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.view.Display

/**
 * 息屏命中时点亮屏幕。ACQUIRE_CAUSES_WAKEUP 保证熄灭状态下也能唤醒，
 * 限时持有后自动释放；用户打开 App 或停止提醒时由 stopAll 主动释放。
 */
class ScreenWaker(context: Context) : AlertScreen {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var wakeLock: PowerManager.WakeLock? = null

    /**
     * 只用 PowerManager.isInteractive 在 AOD/Doze 息屏态下仍会返回 true（荣耀等机型），
     * 因此以 Display 状态为准：仅 STATE_ON 视为屏幕真正点亮。
     */
    override val isScreenOn: Boolean
        get() = powerManager.isInteractive &&
            displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.state == Display.STATE_ON

    override fun wake() {
        if (isScreenOn) return
        @Suppress("DEPRECATION")
        val lock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE,
            "PersonalWorkbench:AlertWake"
        )
        lock.setReferenceCounted(false)
        runCatching {
            lock.acquire(WAKE_TIMEOUT_MS)
            wakeLock = lock
        }
    }

    override fun release() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
    }

    companion object {
        /** 亮屏最多保持 30 秒，之后系统自行息屏，避免一直耗电 */
        const val WAKE_TIMEOUT_MS = 30_000L
    }
}
