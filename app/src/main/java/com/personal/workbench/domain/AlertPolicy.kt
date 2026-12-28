package com.personal.workbench.domain

/** 命中白名单后的动作决策：是否需要震动、亮屏、发通知、循环播放，以及响铃模式 */
data class AlertDecision(
    val vibrate: Boolean,
    val wakeScreen: Boolean,
    val showNotification: Boolean,
    val looping: Boolean,
    /** 透传给响铃播放器的模式（off / normal / forced） */
    val ringMode: String = RingPolicy.OFF
)

object AlertPolicy {
    /**
     * @param screenOn 当前屏幕是否点亮；息屏命中才需要主动点亮屏幕
     * 持续震动是固定行为：命中后循环播放，直到用户打开 App 或点「停止提醒」。
     * 只要命中且总开关开启，无论屏幕状态与 App 是否在前台，都执行完整动作。
     */
    fun decide(
        reminderEnabled: Boolean,
        matched: Boolean,
        screenOn: Boolean,
        ringMode: String = RingPolicy.OFF
    ): AlertDecision {
        if (!reminderEnabled || !matched) {
            return AlertDecision(
                vibrate = false,
                wakeScreen = false,
                showNotification = false,
                looping = false,
                ringMode = RingPolicy.OFF
            )
        }
        return AlertDecision(
            vibrate = true,
            wakeScreen = !screenOn,
            showNotification = true,
            looping = true,
            ringMode = RingPolicy.normalize(ringMode)
        )
    }
}
