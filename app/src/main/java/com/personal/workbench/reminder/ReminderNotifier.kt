package com.personal.workbench.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personal.workbench.MainActivity
import com.personal.workbench.R
import com.personal.workbench.domain.AlertSources

/**
 * 命中提醒通知：heads-up 形式提示，并提供「停止提醒」按钮，
 * 让用户不必解锁进 App 就能停止持续震动。
 */
class ReminderNotifier(private val context: Context) : AlertNotifier {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "消息提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "QQ / 微信白名单消息到达时提示并持续震动"
                enableVibration(false) // 节奏由 VibrationPlayer 控制，不让渠道叠加震动
                setSound(null, null)
            }
            val guard = NotificationChannel(GUARD_CHANNEL_ID, "后台守护", NotificationManager.IMPORTANCE_LOW).apply {
                description = "保持提醒监听在息屏与后台运行"
                enableVibration(false)
                setSound(null, null)
            }
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.createNotificationChannels(listOf(channel, guard))
        }
    }

    /** 前台服务的常驻守护通知：静默、低优先级，不叠加震动与声音 */
    fun buildGuardNotification(): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            context, 3,
            Intent(context, MainActivity::class.java).setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(context, GUARD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("提醒守护中")
            .setContentText("QQ / 微信白名单消息到达时会震动并按设置响铃")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .setVibrate(null)
            .setSound(null)
            .build()
    }

    override fun notifyHit(sourceTitle: String, keyword: String, source: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val stopIntent = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, ReminderStopReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openIntent = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java).setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${AlertSources.label(source)} · $keyword")
            .setContentText(sourceTitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_notification, "停止提醒", stopIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setVibrate(null)
            .setSound(null)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    override fun cancel() {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    companion object {
        const val CHANNEL_ID = "qq_hit_alert"
        const val GUARD_CHANNEL_ID = "alert_guard"
        const val NOTIFICATION_ID = 1001
        const val GUARD_NOTIFICATION_ID = 1002
        const val ACTION_STOP = "com.personal.workbench.STOP_ALERT"
        /** 自检：触发一次完整提醒链路（亮屏 + 持续震动 + 通知），无需真实 QQ / 微信消息 */
        const val ACTION_TEST = "com.personal.workbench.TEST_ALERT"
        /** 自检微信来源：与 ACTION_TEST 同一链路，仅来源标签不同 */
        const val ACTION_TEST_WECHAT = "com.personal.workbench.TEST_WECHAT_ALERT"
    }
}
