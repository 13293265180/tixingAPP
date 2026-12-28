package com.personal.workbench.reminder

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.personal.workbench.WorkbenchApp
import com.personal.workbench.domain.AlertSources
import com.personal.workbench.domain.ReminderMatcher

/**
 * 后台常驻的 QQ / 微信通知监听（类名保留 QQListenerService，避免已授予的「通知使用权」组件名失效）。
 *
 * 只处理 AlertSources.packages 里的两个包，只读通知标题 / 正文前缀，不读取聊天内容。
 *
 * 第五轮修复：回调里**不再启动协程、不再读 DataStore / Room**。
 * 息屏 / Doze 下系统只给通知回调一个极短窗口，协程与磁盘 IO 跑不完，
 * 导致「只有打开应用时才有反应」。现在用内存快照同步匹配并同步启动提醒，
 * 循环波形交给系统 VibratorService 独立播放，进程随后被冻结也不影响持续震动。
 */
class QQListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        AlertService.ensureRunning(this)
        (application as? WorkbenchApp)?.refreshAlertConfig()
        Log.d(TAG, "通知监听已连接")
    }

    override fun onListenerDisconnected() {
        AlertService.ensureRunning(this)
        Log.d(TAG, "通知监听断开，尝试拉起守护")
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val source = AlertSources.fromPackage(sbn.packageName) ?: return
        val app = application as? WorkbenchApp ?: return
        val extras = sbn.notification?.extras ?: return

        // MessagingStyle 通知（微信常见）可能把联系人 / 群名放在会话标题或子标题里
        val titles = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        )
        val title = titles.firstOrNull { it.isNotBlank() }
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

        // 全程同步：内存快照匹配 → 同步派发（内含持锁 / 亮屏 / 循环震动 / 响铃 / 通知）
        val hit = ReminderMatcher.match(titles, text, app.alertDispatcher.snapshot().whitelist)
        if (hit == null) {
            Log.d(TAG, "未命中白名单：$source / $title")
            return
        }
        Log.d(TAG, "命中白名单：$source / ${hit.keyword}")
        app.alertDispatcher.dispatch(title ?: text.orEmpty(), hit.keyword, source)
    }

    companion object {
        private const val TAG = "WorkbenchAlert"
        const val QQ_PACKAGE = AlertSources.QQ_PACKAGE
        const val WECHAT_PACKAGE = AlertSources.WECHAT_PACKAGE
    }
}
