package com.personal.workbench.reminder

import com.personal.workbench.data.AppSettings
import com.personal.workbench.domain.AlertConfig
import com.personal.workbench.domain.AlertSources
import com.personal.workbench.domain.RingPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖「只有打开应用状态才有反应」的根因：
 * 命中必须在通知回调线程同步完成，不依赖协程调度、磁盘 IO 或守护服务是否可达。
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AlertDispatcherTest {

    private class FakeVibrator : AlertVibrator {
        var plays = 0
        var cancels = 0
        var lastLooping = false
        var lastTimings: LongArray? = null
        override val isPlaying: Boolean get() = lastLooping
        override fun play(timings: LongArray, looping: Boolean, maxDurationMs: Long) {
            plays++
            lastLooping = looping
            lastTimings = timings
        }
        override fun cancel() {
            cancels++
            lastLooping = false
        }
    }

    private class FakeScreen : AlertScreen {
        override val isScreenOn = true
        var wakes = 0
        override fun wake() { wakes++ }
        override fun release() = Unit
    }

    private class FakeNotifier : AlertNotifier {
        var sources = mutableListOf<String>()
        override fun notifyHit(sourceTitle: String, keyword: String, source: String) { sources.add(source) }
        override fun cancel() = Unit
    }

    private class FakeRinger : AlertRinger {
        var modes = mutableListOf<String>()
        override fun play(mode: String) { modes.add(mode) }
        override fun stop() = Unit
    }

    private class FakeHold : AlertHold {
        var acquires = 0
        var releases = 0
        override fun acquire() { acquires++ }
        override fun release() { releases++ }
    }

    private class Harness(
        scope: CoroutineScope,
        ensureThrows: Boolean = false,
        snapshotThrows: Boolean = false,
        initiallyUnready: Boolean = false
    ) {
        val vibrator = FakeVibrator()
        val screen = FakeScreen()
        val notifier = FakeNotifier()
        val ringer = FakeRinger()
        val hold = FakeHold()
        val errors = mutableListOf<Exception>()
        val hits = mutableListOf<Pair<String, String>>()
        var warmCalls = 0
        var config = AlertConfig(
            settings = AppSettings(ringMode = RingPolicy.FORCED),
            whitelist = emptyList(),
            ready = !initiallyUnready
        )
        val alerter = ReminderAlerter(
            vibrator = vibrator,
            screen = screen,
            notifier = notifier,
            settingsProvider = { config.settings },
            recordHit = { _, _ -> },
            ringer = ringer,
            hold = hold
        )
        val dispatcher = AlertDispatcher(
            alerter = alerter,
            hold = hold,
            scope = scope,
            snapshotProvider = {
                if (snapshotThrows) throw IllegalStateException("快照读取失败")
                config
            },
            ensureSnapshot = {
                warmCalls++
                config = config.copy(ready = true)
            },
            recordHit = { title, keyword -> hits.add(title to keyword) },
            ensureService = {
                if (ensureThrows) throw IllegalStateException("后台 FGS 启动被拒绝")
            },
            onError = { errors.add(it) }
        )
    }

    @Test
    fun `派发在调用线程同步启动循环震动不依赖协程`() = runTest {
        val h = Harness(this)
        // 不调用 advanceUntilIdle，验证震动是同步发生的
        h.dispatcher.dispatch("老妈", "老妈", AlertSources.WECHAT)
        assertEquals(1, h.vibrator.plays)
        assertTrue(h.vibrator.lastLooping)
        assertEquals(1, h.ringer.modes.size)
        assertEquals(RingPolicy.FORCED, h.ringer.modes.single())
        assertEquals(listOf(AlertSources.WECHAT), h.notifier.sources)
        assertTrue(h.hold.acquires >= 1)
    }

    @Test
    fun `守护服务启动被拒时仍同步完成提醒`() = runTest {
        val h = Harness(this, ensureThrows = true)
        h.dispatcher.dispatch("老妈", "老妈")
        assertEquals(1, h.vibrator.plays)
        assertEquals(0, h.vibrator.cancels)
        assertEquals(1, h.errors.size)
        advanceUntilIdle()
        assertEquals(1, h.hits.size)
    }

    @Test
    fun `缓存未就绪时预热一次后同步提醒`() = runTest {
        val h = Harness(this, initiallyUnready = true)
        h.dispatcher.dispatch("老妈", "老妈")
        assertEquals(1, h.warmCalls)
        assertTrue(h.dispatcher.snapshot().ready)
        assertEquals(1, h.vibrator.plays)
    }

    @Test
    fun `命中记录异步落库并带来源前缀`() = runTest {
        val h = Harness(this)
        h.dispatcher.dispatch("老妈", "老妈", AlertSources.WECHAT)
        advanceUntilIdle()
        assertEquals("[微信] 老妈" to "老妈", h.hits.single())
    }

    @Test
    fun `持续提醒期间的重复命中不打断正在进行的震动`() = runTest {
        val h = Harness(this)
        repeat(3) { h.dispatcher.dispatch("老妈", "老妈") }
        assertEquals(1, h.vibrator.plays)   // 只启动一次循环波形
        assertEquals(0, h.vibrator.cancels) // 后续命中不取消
        assertEquals(3, h.notifier.sources.size)
        advanceUntilIdle()
        assertEquals(3, h.hits.size)
    }

    @Test
    fun `循环波形自然结束后再次命中仍会重新震动`() = runTest {
        val h = Harness(this)
        h.dispatcher.dispatch("老妈", "老妈")
        assertEquals(1, h.vibrator.plays)
        // 模拟 VibratorService 播完 5 分钟上限波形（无需 App 定时器参与）
        h.vibrator.cancel()
        h.dispatcher.dispatch("老妈", "老妈")
        assertEquals(2, h.vibrator.plays)
        assertTrue(h.vibrator.lastLooping)
    }

    @Test
    fun `快照异常时复位状态不留下卡住的唤醒锁`() = runTest {
        val h = Harness(this, snapshotThrows = true)
        h.dispatcher.dispatch("老妈", "老妈")
        assertEquals(0, h.vibrator.plays)
        assertEquals(1, h.errors.size)
        assertEquals(1, h.hold.releases)
        assertEquals(1, h.vibrator.cancels)
    }

    @Test
    fun `停止后再次命中可以重新启动持续震动`() = runTest {
        val h = Harness(this)
        h.dispatcher.dispatch("老妈", "老妈")
        h.alerter.stopAll()
        h.dispatcher.dispatch("老妈", "老妈")
        assertEquals(2, h.vibrator.plays)
        assertTrue(h.vibrator.lastLooping)
    }
}
