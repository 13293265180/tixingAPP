package com.personal.workbench.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimeText {
    private val dateFormatter = DateTimeFormatter.ofPattern("M月d日")

    /** 相对时间：刚刚 / N 分钟前 / N 小时前 / M月d日 */
    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - millis
        return when {
            diff < 60_000L -> "刚刚"
            diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
            diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
            else -> Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormatter)
        }
    }

    fun clock(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    fun weekday(isoDate: String): String {
        val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return names[LocalDate.parse(isoDate).dayOfWeek.value - 1]
    }
}
