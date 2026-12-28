package com.personal.workbench.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** ISO 日期，yyyy-MM-dd，计划只属于某一天 */
    val date: String,
    /** 当天分钟数，0..1439；无时间段时为 null */
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
    /** 0=普通 1=高 */
    val priority: Int = 0,
    val note: String = "",
    val done: Boolean = false,
    val doneAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "memos")
data class MemoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false
)

@Entity(tableName = "whitelist")
data class WhitelistEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 联系人备注名或群名关键词，按通知标题包含匹配 */
    val keyword: String,
    /** friend / group */
    val type: String = "friend",
    val enabled: Boolean = true
)

@Entity(tableName = "hit_records")
data class HitRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceTitle: String,
    val matchedKeyword: String,
    val happenedAt: Long = System.currentTimeMillis()
)
