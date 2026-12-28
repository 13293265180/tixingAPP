package com.personal.workbench.reminder

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.personal.workbench.domain.VibrationPatterns

/**
 * 震动播放。命中提醒会循环震动（不只是震一次），直到：
 * 用户打开 App、点通知里的「停止提醒」、点试听页的「停止试听」，或到达兜底时长自动停止。
 */
class VibrationPlayer(
    context: Context,
    private val handler: Handler = Handler(Looper.getMainLooper()),
    vibratorOverride: Vibrator? = null
) : AlertVibrator {

    private val vibrator: Vibrator? = vibratorOverride ?: defaultVibrator(context)

    @Volatile
    private var looping = false
    private val autoStop = Runnable { cancel() }

    val available: Boolean get() = vibrator?.hasVibrator() == true
    val isLooping: Boolean get() = looping
    override val isPlaying: Boolean get() = looping

    /**
     * @param looping true 时波形从头循环，实现「持续震动」
     * @param maxDurationMs 循环震动的最长兜底时长，避免无人响应时无限耗电
     */
    override fun play(timings: LongArray, looping: Boolean, maxDurationMs: Long) {
        val v = vibrator ?: return
        if (timings.size < 2) return
        // 循环波形展开成一条有限长波形交给系统 VibratorService 独立播放：
        // 进程被冻结时仍能持续震动，且到 maxDurationMs 自动结束，不依赖本进程定时器
        val wave = if (looping) {
            VibrationPatterns.loopingWaveform(timings, maxDurationMs.coerceAtLeast(MIN_LOOP_MS))
        } else {
            VibrationPatterns.waveform(timings, false)
        }
        // 开始新波形前先清掉上一轮，避免叠加与残留定时器
        cancelInternal()
        val started = runCatching { v.vibrate(VibrationEffect.createWaveform(wave.timings, wave.repeatIndex)) }.isSuccess
        // 系统（或 OEM 策略）拒绝下发时不能误报「正在震动」，否则后续命中会被编排层跳过
        this.looping = looping && started
        if (this.looping) {
            handler.removeCallbacks(autoStop)
            handler.postDelayed(autoStop, maxDurationMs.coerceAtLeast(MIN_LOOP_MS))
        }
    }

    /** 持续震动（循环波形） */
    fun playLooping(timings: LongArray, maxDurationMs: Long = DEFAULT_MAX_MS) =
        play(timings, looping = true, maxDurationMs = maxDurationMs)

    /** 单次震动（非提醒场景） */
    fun playOnce(timings: LongArray) = play(timings, looping = false, maxDurationMs = DEFAULT_MAX_MS)

    /** 完成勾选等场景的轻反馈，只震一次 */
    fun lightTick() {
        playOnce(longArrayOf(0, 40))
    }

    override fun cancel() = cancelInternal()

    private fun cancelInternal() {
        handler.removeCallbacks(autoStop)
        looping = false
        runCatching { vibrator?.cancel() }
    }

    companion object {
        /** 命中提醒最长持续 5 分钟，足够被注意到又不会无限震动 */
        const val DEFAULT_MAX_MS = 5 * 60 * 1000L
        /** 试听最长 8 秒 */
        const val PREVIEW_MAX_MS = 8 * 1000L
        private const val MIN_LOOP_MS = 1000L

        private fun defaultVibrator(context: Context): Vibrator? =
            if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
    }
}
