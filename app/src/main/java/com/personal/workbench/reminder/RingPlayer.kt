package com.personal.workbench.reminder

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import com.personal.workbench.domain.RingPolicy

/** 响铃控制抽象，便于替换与测试 */
interface AlertRinger {
    fun play(mode: String)
    fun stop()
}

/**
 * 命中提醒的响铃播放：
 * - 普通响铃：跟随系统铃声音量/静音状态（USAGE_NOTIFICATION_RINGTONE），静音时不出声；
 * - 强制响铃：改用 ALARM 音频流（静音/震动模式下仍可出声），并临时把闹钟音量拉到 80%，
 *   停止提醒时恢复原音量，不改变系统静音开关与勿扰策略。
 * 铃声循环播放，与持续震动一起由「停止提醒」/打开 App / 5 分钟兜底统一收尾。
 */
class RingPlayer(private val context: Context) : AlertRinger {

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var player: MediaPlayer? = null
    private var originalAlarmVolume: Int? = null

    @Synchronized
    override fun play(mode: String) {
        val ringerMode = audio.ringerMode
        val ringVolume = audio.getStreamVolume(AudioManager.STREAM_RING)
        if (!RingPolicy.shouldRing(mode, ringerMode, ringVolume)) return
        stopInternal()

        val useAlarm = RingPolicy.useAlarmStream(mode)
        if (useAlarm) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val current = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            val target = (max * 0.8f).toInt().coerceAtLeast(1)
            if (current < target) {
                originalAlarmVolume = current
                runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }
            }
        }

        val usage = if (useAlarm) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_NOTIFICATION_RINGTONE
        }
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: return

        val created = runCatching {
            MediaPlayer().apply {
                setDataSource(context, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                start()
            }
        }.onFailure { restoreVolume() }.getOrNull() ?: return
        player = created
    }

    @Synchronized
    override fun stop() = stopInternal()

    private fun stopInternal() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
        restoreVolume()
    }

    private fun restoreVolume() {
        originalAlarmVolume?.let {
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) }
        }
        originalAlarmVolume = null
    }
}

/** 测试/降级用的空实现 */
object NoOpRinger : AlertRinger {
    override fun play(mode: String) = Unit
    override fun stop() = Unit
}
