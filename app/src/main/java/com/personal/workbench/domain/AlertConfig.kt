package com.personal.workbench.domain

import com.personal.workbench.data.AppSettings
import com.personal.workbench.data.WhitelistEntryEntity

/**
 * 提醒链路的同步快照：偏好 + 白名单。
 * 息屏 / Doze 下通知回调窗口极短，不能再临时读 DataStore / Room，
 * 因此由 WorkbenchApp 常驻收集 Flow 维护内存缓存，命中时同步读取。
 */
data class AlertConfig(
    val settings: AppSettings = AppSettings(),
    val whitelist: List<WhitelistEntryEntity> = emptyList(),
    /** 缓存是否已被真实数据填充过；false 时同步路径会做一次阻塞式预热 */
    val ready: Boolean = false
)
