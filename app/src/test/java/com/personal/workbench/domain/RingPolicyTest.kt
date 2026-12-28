package com.personal.workbench.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingPolicyTest {

    @Test
    fun `关闭响铃时任何状态都不响`() {
        assertFalse(RingPolicy.shouldRing(RingPolicy.OFF, RingPolicy.RINGER_MODE_NORMAL, 7))
        assertFalse(RingPolicy.shouldRing(null, RingPolicy.RINGER_MODE_NORMAL, 7))
        assertEquals(RingPolicy.OFF, RingPolicy.normalize("unknown"))
        assertEquals(RingPolicy.OFF, RingPolicy.normalize(null))
    }

    @Test
    fun `普通响铃在静音或震动模式下不响`() {
        assertFalse(RingPolicy.shouldRing(RingPolicy.NORMAL, RingPolicy.RINGER_MODE_SILENT, 7))
        assertFalse(RingPolicy.shouldRing(RingPolicy.NORMAL, RingPolicy.RINGER_MODE_VIBRATE, 7))
    }

    @Test
    fun `普通响铃在铃声音量为零时不响`() {
        assertFalse(RingPolicy.shouldRing(RingPolicy.NORMAL, RingPolicy.RINGER_MODE_NORMAL, 0))
        assertTrue(RingPolicy.shouldRing(RingPolicy.NORMAL, RingPolicy.RINGER_MODE_NORMAL, 3))
    }

    @Test
    fun `强制响铃在静音状态下也响且使用闹钟流`() {
        assertTrue(RingPolicy.shouldRing(RingPolicy.FORCED, RingPolicy.RINGER_MODE_SILENT, 0))
        assertTrue(RingPolicy.shouldRing(RingPolicy.FORCED, RingPolicy.RINGER_MODE_VIBRATE, 0))
        assertTrue(RingPolicy.useAlarmStream(RingPolicy.FORCED))
        assertFalse(RingPolicy.useAlarmStream(RingPolicy.NORMAL))
        assertFalse(RingPolicy.useAlarmStream(RingPolicy.OFF))
    }

    @Test
    fun `模式标签与说明`() {
        assertEquals("关闭响铃", RingPolicy.label(RingPolicy.OFF))
        assertEquals("普通响铃", RingPolicy.label(RingPolicy.NORMAL))
        assertEquals("强制响铃", RingPolicy.label(RingPolicy.FORCED))
        assertEquals("普通", RingPolicy.shortLabel(RingPolicy.NORMAL))
        assertEquals("强制", RingPolicy.shortLabel(RingPolicy.FORCED))
        assertTrue(RingPolicy.description(RingPolicy.FORCED).contains("静音"))
        assertTrue(RingPolicy.description(RingPolicy.NORMAL).contains("静音"))
    }
}
