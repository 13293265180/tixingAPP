package com.personal.workbench.reminder

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Vibrator
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VibrationPlayerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun player(): VibrationPlayer {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        return VibrationPlayer(context, Handler(Looper.getMainLooper()), vibrator)
    }

    @Test
    fun `持续震动进入循环状态`() {
        val p = player()
        p.playLooping(longArrayOf(0, 160, 140, 600), 30_000L)
        assertTrue(p.isLooping)
        p.cancel()
        assertFalse(p.isLooping)
    }

    @Test
    fun `单次震动不进入循环状态`() {
        val p = player()
        p.playOnce(longArrayOf(0, 300))
        assertFalse(p.isLooping)
        p.lightTick()
        assertFalse(p.isLooping)
    }

    @Test
    fun `循环震动在兜底时长后自动停止`() {
        val p = player()
        p.playLooping(longArrayOf(0, 200, 100, 200), 8_000L)
        assertTrue(p.isLooping)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertFalse(p.isLooping)
    }

    @Test
    fun `主动取消后不再有残留的自动停止任务`() {
        val p = player()
        p.playLooping(longArrayOf(0, 200, 100, 200), 8_000L)
        p.cancel()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertFalse(p.isLooping)
        // 再次开启仍可正常循环
        p.playLooping(longArrayOf(0, 200, 100, 200), 8_000L)
        assertTrue(p.isLooping)
        p.cancel()
    }

    @Test
    fun `Robolectric震动服务可用时波形能被下发`() {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        val p = VibrationPlayer(context, Handler(Looper.getMainLooper()), vibrator)
        p.playLooping(longArrayOf(0, 200, 100, 200), 8_000L)
        assertTrue(shadowOf(vibrator).isVibrating)
        p.cancel()
    }
}
