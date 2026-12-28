package com.personal.workbench.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.personal.workbench.WorkbenchApp
import com.personal.workbench.domain.AlertSources

/**
 * 常驻前台守护服务：提升进程优先级，让息屏、锁屏、App 未打开、Doze 时提醒链路不被冻结。
 *
 * 注意：本服务只负责「保活 + 编排兜底」，不再是提醒动作的必需通路。
 * 命中动作统一由 AlertDispatcher 派发，服务不可达时仍在应用进程内执行，
 * 避免系统回收 FGS 或后台启动被拒之后整条链路静默失活。
 */
class AlertService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable {
        (application as? WorkbenchApp)?.reminderAlerter?.stopAll()
    }

    override fun onCreate() {
        super.onCreate()
        // 任一 stopAll() 都要撤掉本服务的兜底定时器，避免旧定时器打断新一轮提醒
        (application as? WorkbenchApp)?.alertStopHook = { handler.removeCallbacks(timeout) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? WorkbenchApp
        val guard = app?.reminderNotifier?.buildGuardNotification()
            ?: NotificationCompat.Builder(this, ReminderNotifier.GUARD_CHANNEL_ID)
                .setSmallIcon(com.personal.workbench.R.drawable.ic_notification)
                .setContentTitle("提醒守护中")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        runCatching { startForeground(ReminderNotifier.GUARD_NOTIFICATION_ID, guard) }
            .onFailure { Log.w(TAG, "进入前台失败", it) }

        when (intent?.action) {
            ACTION_HIT -> app?.let {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val keyword = intent.getStringExtra(EXTRA_KEYWORD).orEmpty()
                val source = intent.getStringExtra(EXTRA_SOURCE)?.takeIf { s -> s.isNotBlank() }
                    ?: AlertSources.QQ
                handler.removeCallbacks(timeout)
                handler.postDelayed(timeout, TIMEOUT_MS)
                // 与真实命中、自检完全相同的同步派发路径
                it.alertDispatcher.execute(title, keyword, source)
            }
            ACTION_STOP -> {
                handler.removeCallbacks(timeout)
                app?.reminderAlerter?.stopAll()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        (application as? WorkbenchApp)?.let {
            it.alertStopHook = {}
            it.reminderAlerter.stopAll()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        private const val TAG = "WorkbenchAlert"
        const val ACTION_HIT = "com.personal.workbench.HIT_ALERT"
        const val ACTION_STOP = "com.personal.workbench.STOP_SERVICE_ALERT"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_KEYWORD = "extra_keyword"
        private const val EXTRA_SOURCE = "extra_source"
        const val TIMEOUT_MS = 5 * 60 * 1000L + 30_000L

        /** 尽力拉起常驻守护；后台启动被系统拒绝时静默降级，提醒由 dispatcher 兜底 */
        fun ensureRunning(context: Context) {
            val intent = Intent(context, AlertService::class.java)
            val started = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { Log.w(TAG, "启动守护服务失败（由应用内链路兜底）", it) }.isSuccess
            if (!started) {
                // 服务已在运行时普通 startService 仍然可用
                runCatching { context.startService(intent) }
            }
        }

        /** 命中白名单后把动作派发给守护服务；返回是否成功派发 */
        fun dispatchHit(context: Context, title: String, keyword: String, source: String): Boolean {
            val intent = Intent(context, AlertService::class.java)
                .setAction(ACTION_HIT)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_KEYWORD, keyword)
                .putExtra(EXTRA_SOURCE, source)
            return runCatching {
                context.startService(intent)
                true
            }.onFailure { Log.w(TAG, "派发命中失败（由应用内链路兜底）", it) }
                .getOrDefault(false)
        }
    }
}
