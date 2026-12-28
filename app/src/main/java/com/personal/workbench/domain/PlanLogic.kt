package com.personal.workbench.domain

import com.personal.workbench.data.PlanEntity
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object PlanLogic {

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun today(): String = LocalDate.now().format(dateFormatter)

    fun tomorrow(): String = LocalDate.now().plusDays(1).format(dateFormatter)

    fun plusDays(date: String, days: Long): String =
        LocalDate.parse(date, dateFormatter).plusDays(days).format(dateFormatter)

    fun dayStartMillis(date: String): Long =
        LocalDate.parse(date, dateFormatter).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /**
     * 未完成在前：按开始时间升序（无时间排最后），再按高优先、创建时间；
     * 已完成沉底，按完成时间倒序。
     */
    fun sort(plans: List<PlanEntity>): List<PlanEntity> =
        plans.sortedWith(
            compareBy<PlanEntity> { it.done }
                .thenBy { if (it.done) Long.MAX_VALUE - (it.doneAt ?: 0L) else 0L }
                .thenBy { it.startMinutes ?: Int.MAX_VALUE }
                .thenByDescending { it.priority }
                .thenBy { it.createdAt }
        )

    fun splitDone(sorted: List<PlanEntity>): Pair<List<PlanEntity>, List<PlanEntity>> {
        val undone = sorted.filter { !it.done }
        val done = sorted.filter { it.done }
        return undone to done
    }

    /** 校验时间段：结束必须晚于开始；两者要么都有要么都无 */
    fun validTimeRange(start: Int?, end: Int?): Boolean =
        if (start == null && end == null) true
        else if (start == null || end == null) false
        else end > start

    fun formatMinutes(minutes: Int?): String =
        if (minutes == null) "" else "%02d:%02d".format(minutes / 60, minutes % 60)

    fun formatRange(start: Int?, end: Int?): String =
        if (start == null) "" else formatMinutes(start) + (end?.let { "–" + formatMinutes(it) } ?: "")
}
