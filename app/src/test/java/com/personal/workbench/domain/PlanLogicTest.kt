package com.personal.workbench.domain

import com.personal.workbench.data.PlanEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanLogicTest {

    private fun plan(
        id: Long,
        title: String,
        start: Int? = null,
        priority: Int = 0,
        done: Boolean = false,
        doneAt: Long? = null,
        createdAt: Long = id
    ) = PlanEntity(
        id = id, title = title, date = "2026-12-28", startMinutes = start,
        priority = priority, done = done, doneAt = doneAt, createdAt = createdAt
    )

    @Test
    fun `未完成按开始时间升序且无时间排最后`() {
        val sorted = PlanLogic.sort(
            listOf(
                plan(1, "无时间"),
                plan(2, "晚上", start = 20 * 60),
                plan(3, "早上", start = 9 * 60)
            )
        )
        assertEquals(listOf("早上", "晚上", "无时间"), sorted.map { it.title })
    }

    @Test
    fun `同一时间高优先在前`() {
        val sorted = PlanLogic.sort(
            listOf(
                plan(1, "普通", start = 600, priority = 0),
                plan(2, "高优先", start = 600, priority = 1)
            )
        )
        assertEquals(listOf("高优先", "普通"), sorted.map { it.title })
    }

    @Test
    fun `已完成沉底且按完成时间倒序`() {
        val sorted = PlanLogic.sort(
            listOf(
                plan(1, "早完成", start = 100, done = true, doneAt = 1000),
                plan(2, "未完成", start = 900),
                plan(3, "晚完成", start = 50, done = true, doneAt = 2000)
            )
        )
        assertEquals(listOf("未完成", "晚完成", "早完成"), sorted.map { it.title })
    }

    @Test
    fun `拆分未完成与已完成`() {
        val (undone, done) = PlanLogic.splitDone(
            PlanLogic.sort(listOf(plan(1, "A"), plan(2, "B", done = true, doneAt = 1)))
        )
        assertEquals(1, undone.size)
        assertEquals(1, done.size)
        assertEquals("B", done[0].title)
    }

    @Test
    fun `时间段校验`() {
        assertTrue(PlanLogic.validTimeRange(null, null))
        assertTrue(PlanLogic.validTimeRange(60, 120))
        assertFalse(PlanLogic.validTimeRange(120, 60))
        assertFalse(PlanLogic.validTimeRange(60, 60))
        assertFalse(PlanLogic.validTimeRange(60, null))
        assertFalse(PlanLogic.validTimeRange(null, 60))
    }

    @Test
    fun `日期计算跨月正确`() {
        assertEquals("2027-01-01", PlanLogic.plusDays("2026-12-31", 1))
        assertEquals("2026-12-28", PlanLogic.plusDays("2026-12-27", 1))
    }

    @Test
    fun `时间格式化`() {
        assertEquals("09:30", PlanLogic.formatMinutes(570))
        assertEquals("09:30–11:00", PlanLogic.formatRange(570, 660))
        assertEquals("", PlanLogic.formatRange(null, null))
    }
}
