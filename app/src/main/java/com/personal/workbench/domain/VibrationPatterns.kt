package com.personal.workbench.domain

/** 震动节奏：波形数组，偶数位为等待毫秒、奇数位为震动毫秒，首段必须为 0 */
data class VibrationPattern(val id: String, val label: String, val timings: LongArray) {
    override fun equals(other: Any?): Boolean =
        other is VibrationPattern && id == other.id && timings.contentEquals(other.timings)

    override fun hashCode(): Int = 31 * id.hashCode() + timings.contentHashCode()
}

object VibrationPatterns {
    const val CUSTOM_ID = "custom"

    val presets = listOf(
        VibrationPattern("short", "短促一下", longArrayOf(0, 300)),
        VibrationPattern("two_short_one_long", "两短一长", longArrayOf(0, 160, 140, 160, 140, 600)),
        VibrationPattern("double", "连震两下", longArrayOf(0, 200, 150, 200))
    )

    val default: VibrationPattern = presets[1]

    fun resolve(patternId: String, custom: String): LongArray =
        if (patternId == CUSTOM_ID) {
            parse(custom) ?: default.timings
        } else {
            presets.firstOrNull { it.id == patternId }?.timings ?: default.timings
        }

    fun labelOf(patternId: String): String =
        if (patternId == CUSTOM_ID) "自定义" else presets.firstOrNull { it.id == patternId }?.label ?: default.label

    /**
     * 解析自定义节奏，如 "0,200,100,200,100,600"。
     * 合法：2..12 段；首段为 0；每段 0..5000ms；至少一段震动 >0；总时长 <=15000ms。
     * 不合法返回 null。
     */
    fun parse(raw: String): LongArray? {
        val parts = raw.split(',', '，', ' ').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 2 || parts.size > 12) return null
        val values = parts.map { it.toLongOrNull() ?: return null }
        if (values.any { it < 0 || it > 5000 }) return null
        if (values.first() != 0L) return null
        val timings = values.toLongArray()
        if (!timings.indices.any { it % 2 == 1 && timings[it] > 0 }) return null
        if (timings.sum() > 15000) return null
        return timings
    }

    fun serialize(timings: LongArray): String = timings.joinToString(",")

    /**
     * 波形播放描述：repeatIndex = 0 表示播完从头循环（持续震动），-1 表示只播一次。
     * 少于 2 段无法形成有效波形，一律按单次处理。
     */
    data class VibrationWave(val timings: LongArray, val repeatIndex: Int)

    fun waveform(timings: LongArray, looping: Boolean): VibrationWave =
        VibrationWave(timings, if (looping && timings.size >= 2) 0 else -1)

    /**
     * 有限长循环波形：把节奏重复若干次拼成一条长波形（repeatIndex = -1）。
     *
     * 与 repeatIndex = 0 的无限循环相比，波形下发给系统 VibratorService 后由系统独立播放：
     * - App 进程在息屏 / Doze 下被冻结时，持续震动不会被打断；
     * - 时长自带上限（maxMs），不依赖 App 进程里的 Handler 定时器来收尾。
     */
    fun loopingWaveform(timings: LongArray, maxMs: Long): VibrationWave {
        if (timings.size < 2) return VibrationWave(timings, -1)
        val cycle = timings.sum()
        if (cycle <= 0L) return VibrationWave(timings, -1)
        val repeats = (maxMs / cycle).coerceIn(1L, MAX_WAVE_CYCLES.toLong()).toInt()
        val expanded = LongArray(timings.size * repeats)
        repeat(repeats) { i -> timings.copyInto(expanded, i * timings.size) }
        return VibrationWave(expanded, -1)
    }

    /** 波形最多重复次数，避免超长数组被 OEM VibratorService 拒绝 */
    const val MAX_WAVE_CYCLES = 300
}
