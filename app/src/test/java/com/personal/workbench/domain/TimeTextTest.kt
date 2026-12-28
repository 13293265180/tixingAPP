package com.personal.workbench.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeTextTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `相对时间各档位`() {
        assertEquals("刚刚", TimeText.relative(now - 30_000, now))
        assertEquals("5 分钟前", TimeText.relative(now - 5 * 60_000, now))
        assertEquals("2 小时前", TimeText.relative(now - 2 * 3_600_000, now))
    }

    @Test
    fun `超过一天显示日期`() {
        val result = TimeText.relative(now - 3 * 86_400_000, now)
        assertEquals(false, result.contains("分钟前"))
        assertEquals(false, result.contains("小时前"))
        assertEquals(true, result.contains("月"))
    }

    @Test
    fun `时钟补零`() {
        assertEquals("09:05", TimeText.clock(9, 5))
        assertEquals("20:00", TimeText.clock(20, 0))
    }
}
