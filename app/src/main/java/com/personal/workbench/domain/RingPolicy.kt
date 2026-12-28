package com.personal.workbench.domain

/**
 * 响铃策略（纯逻辑，无 Android 依赖，便于单测）：
 * - off：不响铃
 * - normal：普通响铃，只有手机处于非静音且铃声音量 > 0 时才响
 * - forced：强制响铃，静音/震动模式下也响（播放时改用 ALARM 音频流并临时拉高闹钟音量）
 */
object RingPolicy {
    const val OFF = "off"
    const val NORMAL = "normal"
    const val FORCED = "forced"

    /** 与 android.media.AudioManager.RINGER_MODE_* 对应，避免 domain 层依赖 Android */
    const val RINGER_MODE_SILENT = 0
    const val RINGER_MODE_VIBRATE = 1
    const val RINGER_MODE_NORMAL = 2

    val modes = listOf(OFF, NORMAL, FORCED)

    fun normalize(mode: String?): String = if (mode != null && mode in modes) mode else OFF

    fun label(mode: String?): String = when (normalize(mode)) {
        NORMAL -> "普通响铃"
        FORCED -> "强制响铃"
        else -> "关闭响铃"
    }

    fun shortLabel(mode: String?): String = when (normalize(mode)) {
        NORMAL -> "普通"
        FORCED -> "强制"
        else -> "关闭"
    }

    fun description(mode: String?): String = when (normalize(mode)) {
        NORMAL -> "静音状态下不响，非静音状态下响"
        FORCED -> "手机静音状态下也响铃"
        else -> "只震动，不响铃"
    }

    /** @param ringerMode AudioManager.ringerMode；@param ringVolume STREAM_RING 当前音量 */
    fun shouldRing(mode: String?, ringerMode: Int, ringVolume: Int): Boolean = when (normalize(mode)) {
        FORCED -> true
        NORMAL -> ringerMode == RINGER_MODE_NORMAL && ringVolume > 0
        else -> false
    }

    /** 强制响铃使用 ALARM 流，静音模式下仍可出声 */
    fun useAlarmStream(mode: String?): Boolean = normalize(mode) == FORCED
}
