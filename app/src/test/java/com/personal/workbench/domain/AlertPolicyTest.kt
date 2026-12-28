package com.personal.workbench.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertPolicyTest {

    @Test
    fun `总开关关闭时命中也不震动不亮屏`() {
        val d = AlertPolicy.decide(reminderEnabled = false, matched = true, screenOn = false)
        assertFalse(d.vibrate)
        assertFalse(d.wakeScreen)
        assertFalse(d.showNotification)
        assertFalse(d.looping)
    }

    @Test
    fun `未命中白名单时完全静默`() {
        val d = AlertPolicy.decide(reminderEnabled = true, matched = false, screenOn = false)
        assertFalse(d.vibrate)
        assertFalse(d.wakeScreen)
        assertFalse(d.showNotification)
    }

    @Test
    fun `息屏命中需要亮屏并持续震动`() {
        val d = AlertPolicy.decide(reminderEnabled = true, matched = true, screenOn = false)
        assertTrue(d.vibrate)
        assertTrue(d.wakeScreen)
        assertTrue(d.showNotification)
        assertTrue(d.looping)
    }

    @Test
    fun `亮屏命中只持续震动不重复点亮屏幕`() {
        val d = AlertPolicy.decide(reminderEnabled = true, matched = true, screenOn = true)
        assertTrue(d.vibrate)
        assertFalse(d.wakeScreen)
        assertTrue(d.showNotification)
        assertTrue(d.looping)
    }

    @Test
    fun `息屏与后台命中同样执行完整动作并透传响铃模式`() {
        val d = AlertPolicy.decide(
            reminderEnabled = true,
            matched = true,
            screenOn = false,
            ringMode = RingPolicy.FORCED
        )
        assertTrue(d.vibrate)
        assertTrue(d.wakeScreen)
        assertTrue(d.showNotification)
        assertTrue(d.looping)
        org.junit.Assert.assertEquals(RingPolicy.FORCED, d.ringMode)
    }

    @Test
    fun `总开关关闭时响铃模式也强制归零`() {
        val d = AlertPolicy.decide(
            reminderEnabled = false,
            matched = true,
            screenOn = true,
            ringMode = RingPolicy.FORCED
        )
        assertFalse(d.vibrate)
        org.junit.Assert.assertEquals(RingPolicy.OFF, d.ringMode)
    }
}
