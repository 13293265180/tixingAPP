package com.personal.workbench.reminder

import com.personal.workbench.data.AppSettings
import com.personal.workbench.domain.AlertSources
import com.personal.workbench.domain.RingPolicy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderAlerterTest {

    private class FakeVibrator : AlertVibrator {
        var plays = 0
        var looping = false
        var lastTimings: LongArray? = null
        var cancels = 0
        override val isPlaying: Boolean get() = looping
        override fun play(timings: LongArray, looping: Boolean, maxDurationMs: Long) {
            plays++
            this.looping = looping
            lastTimings = timings
        }
        override fun cancel() {
            cancels++
            looping = false
        }
    }

    private class FakeScreen(var screenOn: Boolean) : AlertScreen {
        override val isScreenOn: Boolean get() = screenOn
        var wakes = 0
        var releases = 0
        override fun wake() {
            wakes++
            screenOn = true
        }
        override fun release() { releases++ }
    }

    private class FakeNotifier : AlertNotifier {
        var notified: Pair<String, String>? = null
        var lastSource: String? = null
        var sources = mutableListOf<String>()
        var cancels = 0
        override fun notifyHit(sourceTitle: String, keyword: String, source: String) {
            notified = sourceTitle to keyword
            lastSource = source
            sources.add(source)
        }
        override fun cancel() { cancels++ }
    }

    private class FakeRinger : AlertRinger {
        var played: String? = null
        var stops = 0
        override fun play(mode: String) { played = mode }
        override fun stop() { stops++ }
    }

    private class FakeHold : AlertHold {
        var acquires = 0
        var releases = 0
        override fun acquire() { acquires++ }
        override fun release() { releases++ }
    }

    private class Harness(
        settings: AppSettings = AppSettings(),
        screenOn: Boolean = true,
        onStopped: () -> Unit = {}
    ) {
        val vibrator = FakeVibrator()
        val screen = FakeScreen(screenOn)
        val notifier = FakeNotifier()
        val ringer = FakeRinger()
        val hold = FakeHold()
        val hits = mutableListOf<Pair<String, String>>()
        val alerter = ReminderAlerter(
            vibrator = vibrator,
            screen = screen,
            notifier = notifier,
            settingsProvider = { settings },
            recordHit = { title, keyword -> hits.add(title to keyword) },
            ringer = ringer,
            hold = hold,
            onStopped = onStopped
        )
    }

    @Test
    fun `息屏命中会记录亮屏持续震动并发通知`() = runTest {
        val h = Harness(screenOn = false)
        h.alerter.onHit("老妈", "老妈")
        assertEquals(listOf("[QQ] 老妈" to "老妈"), h.hits)
        assertEquals(1, h.screen.wakes)
        assertEquals(1, h.vibrator.plays)
        assertTrue(h.vibrator.looping)
        assertEquals("老妈" to "老妈", h.notifier.notified)
    }

    @Test
    fun `亮屏命中不重复点亮屏幕但仍持续震动`() = runTest {
        val h = Harness(screenOn = true)
        h.alerter.onHit("项目组群", "项目组群")
        assertEquals(0, h.screen.wakes)
        assertTrue(h.vibrator.looping)
        assertEquals(1, h.vibrator.plays)
    }

    @Test
    fun `总开关关闭时完全无动作`() = runTest {
        val h = Harness(settings = AppSettings(reminderEnabled = false), screenOn = false)
        h.alerter.onHit("老妈", "老妈")
        assertTrue(h.hits.isEmpty())
        assertEquals(0, h.screen.wakes)
        assertEquals(0, h.vibrator.plays)
        assertNull(h.notifier.notified)
    }

    @Test
    fun `使用当前震动节奏而不是固定节奏`() = runTest {
        val h = Harness(
            settings = AppSettings(patternId = "custom", customPattern = "0,300,100,300")
        )
        h.alerter.onHit("老妈", "老妈")
        assertArrayEquals(longArrayOf(0, 300, 100, 300), h.vibrator.lastTimings)
    }

    @Test
    fun `停止提醒会取消震动释放亮屏收掉通知并停响铃释放唤醒锁`() = runTest {
        val h = Harness(screenOn = false)
        h.alerter.onHit("老妈", "老妈")
        h.alerter.stopAll()
        assertEquals(1, h.vibrator.cancels)
        assertFalse(h.vibrator.looping)
        assertEquals(1, h.screen.releases)
        assertEquals(1, h.notifier.cancels)
        assertEquals(1, h.ringer.stops)
        assertEquals(1, h.hold.releases)
    }

    @Test
    fun `息屏命中会持有CPU唤醒锁并按响铃模式播放响铃`() = runTest {
        val h = Harness(
            settings = AppSettings(ringMode = RingPolicy.FORCED),
            screenOn = false
        )
        h.alerter.onHit("老妈", "老妈")
        assertEquals(1, h.hold.acquires)
        assertEquals("forced", h.ringer.played)
        assertEquals(1, h.vibrator.plays)
        assertEquals(1, h.screen.wakes)
    }

    @Test
    fun `响铃关闭时不调用播放器但仍震动`() = runTest {
        val h = Harness(settings = AppSettings(ringMode = "off"), screenOn = true)
        h.alerter.onHit("老妈", "老妈")
        assertEquals("off", h.ringer.played)
        assertEquals(1, h.vibrator.plays)
    }

    @Test
    fun `总开关关闭时不持锁不响铃`() = runTest {
        val h = Harness(settings = AppSettings(reminderEnabled = false, ringMode = "forced"))
        h.alerter.onHit("老妈", "老妈")
        assertEquals(0, h.hold.acquires)
        assertNull(h.ringer.played)
        assertEquals(0, h.vibrator.plays)
    }

    @Test
    fun `连续多次命中每次都复位上一轮并重新播放`() = runTest {
        val h = Harness(screenOn = false)
        repeat(4) { h.alerter.onHit("老妈", "老妈") }
        assertEquals(4, h.vibrator.plays)          // 每次都重新震动
        assertEquals(3, h.vibrator.cancels)        // 后三次先清掉上一轮
        assertEquals(3, h.notifier.cancels)
        assertEquals(3, h.ringer.stops)
        assertEquals(3, h.screen.releases)
        assertEquals(4, h.hold.acquires)
        assertEquals(4, h.hits.size)
        assertTrue(h.vibrator.looping)
    }

    @Test
    fun `微信来源会透传到通知并在命中记录加前缀`() = runTest {
        val h = Harness()
        h.alerter.onHit("老妈", "老妈", AlertSources.WECHAT)
        assertEquals(AlertSources.WECHAT, h.notifier.lastSource)
        assertEquals("[微信] 老妈" to "老妈", h.hits.single())
    }

    @Test
    fun `停止提醒会触发外部清理钩子`() = runTest {
        var hooks = 0
        val h = Harness(onStopped = { hooks++ })
        h.alerter.onHit("老妈", "老妈")
        assertEquals(0, hooks)                     // 新一轮命中的 reset 不应清掉服务兜底定时器
        h.alerter.stopAll()
        assertEquals(1, hooks)
    }

    @Test
    fun `同步快速路径直接启动循环震动并透传来源`() = runTest {
        val h = Harness(screenOn = false)
        h.alerter.hitNow("老妈", "老妈", AlertSources.WECHAT, AppSettings(), longArrayOf(0, 200, 100, 200))
        assertEquals(1, h.vibrator.plays)
        assertTrue(h.vibrator.looping)
        assertEquals(1, h.screen.wakes)
        assertEquals(AlertSources.WECHAT, h.notifier.lastSource)
        assertEquals(1, h.hold.acquires)
    }

    @Test
    fun `同步快速路径在持续提醒时不打断震动`() = runTest {
        val h = Harness()
        val settings = AppSettings()
        repeat(3) { h.alerter.hitNow("老妈", "老妈", AlertSources.QQ, settings, longArrayOf(0, 200, 100, 200)) }
        assertEquals(1, h.vibrator.plays)
        assertEquals(0, h.vibrator.cancels)
        assertEquals(3, h.notifier.sources.size)
    }

    @Test
    fun `同步快速路径在循环波形自然结束后仍能重新起振`() = runTest {
        val h = Harness(screenOn = false)
        val settings = AppSettings()
        val timings = longArrayOf(0, 200, 100, 200)
        h.alerter.hitNow("老妈", "老妈", AlertSources.QQ, settings, timings)
        assertEquals(1, h.vibrator.plays)
        // 模拟系统侧 5 分钟波形自然结束：进程内 active 标记残留，但播放器已停止
        h.vibrator.cancel()
        h.vibrator.cancels = 0
        h.alerter.hitNow("老妈", "老妈", AlertSources.QQ, settings, timings)
        assertEquals(2, h.vibrator.plays)
        assertTrue(h.vibrator.looping)
    }

    @Test
    fun `同步快速路径遇到总开关关闭会收掉提醒`() = runTest {
        val h = Harness()
        h.alerter.hitNow("老妈", "老妈", AlertSources.QQ, AppSettings(), longArrayOf(0, 200, 100, 200))
        h.alerter.hitNow("老妈", "老妈", AlertSources.QQ, AppSettings(reminderEnabled = false), longArrayOf(0, 200, 100, 200))
        assertEquals(1, h.vibrator.plays)
        assertEquals(1, h.vibrator.cancels)
        assertEquals(1, h.hold.releases)
    }
}
