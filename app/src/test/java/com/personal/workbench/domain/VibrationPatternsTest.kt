package com.personal.workbench.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VibrationPatternsTest {

    @Test
    fun `预设节奏可按id解析`() {
        assertArrayEquals(longArrayOf(0, 300), VibrationPatterns.resolve("short", ""))
        assertArrayEquals(longArrayOf(0, 160, 140, 160, 140, 600), VibrationPatterns.resolve("two_short_one_long", ""))
    }

    @Test
    fun `未知id回退到默认节奏`() {
        assertArrayEquals(VibrationPatterns.default.timings, VibrationPatterns.resolve("not_exists", ""))
    }

    @Test
    fun `合法自定义节奏可解析且支持中文逗号`() {
        assertArrayEquals(longArrayOf(0, 200, 100, 400), VibrationPatterns.parse("0，200，100，400"))
    }

    @Test
    fun `自定义节奏序列化后可往返解析`() {
        val timings = longArrayOf(0, 120, 80, 120, 80, 500)
        assertArrayEquals(timings, VibrationPatterns.parse(VibrationPatterns.serialize(timings)))
    }

    @Test
    fun `自定义id使用自定义节奏`() {
        assertArrayEquals(longArrayOf(0, 100, 50, 100), VibrationPatterns.resolve(VibrationPatterns.CUSTOM_ID, "0,100,50,100"))
    }

    @Test
    fun `非法自定义节奏回退默认`() {
        assertArrayEquals(VibrationPatterns.default.timings, VibrationPatterns.resolve(VibrationPatterns.CUSTOM_ID, "abc"))
    }

    @Test
    fun `非法输入逐一拒绝`() {
        assertNull(VibrationPatterns.parse(""))
        assertNull(VibrationPatterns.parse("0"))
        assertNull(VibrationPatterns.parse("100,200"))
        assertNull(VibrationPatterns.parse("0,-100"))
        assertNull(VibrationPatterns.parse("0,6000"))
        assertNull(VibrationPatterns.parse("0,0,0,0"))
        assertNull(VibrationPatterns.parse("0,abc"))
        assertNull(VibrationPatterns.parse("0,5000,0,5000,0,5000,0,5000"))
        assertNull(VibrationPatterns.parse("0,10,10,10,10,10,10,10,10,10,10,10,10"))
    }

    @Test
    fun `节奏标签可读`() {
        assertEquals("短促一下", VibrationPatterns.labelOf("short"))
        assertEquals("自定义", VibrationPatterns.labelOf(VibrationPatterns.CUSTOM_ID))
    }

    @Test
    fun `持续震动使用循环波形而单次震动不循环`() {
        val timings = longArrayOf(0, 160, 140, 600)
        val looping = VibrationPatterns.waveform(timings, true)
        assertArrayEquals(timings, looping.timings)
        assertEquals(0, looping.repeatIndex)

        val once = VibrationPatterns.waveform(timings, false)
        assertEquals(-1, once.repeatIndex)
    }

    @Test
    fun `不足两段的波形不会进入循环`() {
        assertEquals(-1, VibrationPatterns.waveform(longArrayOf(0), true).repeatIndex)
        assertEquals(-1, VibrationPatterns.waveform(longArrayOf(), true).repeatIndex)
    }

    @Test
    fun `有限长循环波形重复节奏且自带系统侧时长上限`() {
        val timings = longArrayOf(0, 200, 100, 200) // 周期 500ms
        val wave = VibrationPatterns.loopingWaveform(timings, 5_000L)
        assertEquals(-1, wave.repeatIndex)          // 不再依赖无限 repeat=0
        assertEquals(10, wave.timings.size / timings.size)
        assertEquals(5_000L, wave.timings.sum())
        assertArrayEquals(timings, wave.timings.copyOfRange(0, timings.size))
    }

    @Test
    fun `有限长循环波形周期数有上限且短节奏也不会超长`() {
        val wave = VibrationPatterns.loopingWaveform(longArrayOf(0, 10), 5 * 60 * 1000L)
        assertEquals(-1, wave.repeatIndex)
        assertEquals(VibrationPatterns.MAX_WAVE_CYCLES * 2, wave.timings.size)
    }

    @Test
    fun `零时长节奏退化为单次波形`() {
        val wave = VibrationPatterns.loopingWaveform(longArrayOf(0, 0), 5_000L)
        assertEquals(-1, wave.repeatIndex)
        assertEquals(2, wave.timings.size)
    }
}
