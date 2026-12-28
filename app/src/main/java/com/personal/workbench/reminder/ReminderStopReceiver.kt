package com.personal.workbench.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.personal.workbench.WorkbenchApp
import com.personal.workbench.domain.AlertSources

/**
 * 提醒链路的外部入口：
 * - ACTION_STOP：通知里的「停止提醒」（震动、响铃、亮屏、通知、唤醒锁一起收尾）
 * - ACTION_TEST / ACTION_TEST_WECHAT：自检，走与真实命中完全相同的派发链路（可息屏用 adb 广播验证）
 */
class ReminderStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? WorkbenchApp ?: return
        when (intent.action) {
            ReminderNotifier.ACTION_STOP, AlertService.ACTION_STOP -> {
                Log.d(TAG, "停止提醒")
                app.reminderAlerter.stopAll()
            }
            ReminderNotifier.ACTION_TEST, ReminderNotifier.ACTION_TEST_WECHAT -> {
                val source = if (intent.action == ReminderNotifier.ACTION_TEST_WECHAT) {
                    AlertSources.WECHAT
                } else {
                    AlertSources.QQ
                }
                Log.d(TAG, "自检提醒开始（$source，走统一派发链路）")
                app.alertDispatcher.dispatch("测试提醒（自检）", "自检", source)
            }
        }
    }

    companion object {
        private const val TAG = "WorkbenchAlert"
    }
}
