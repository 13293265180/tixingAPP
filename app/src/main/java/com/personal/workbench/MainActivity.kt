package com.personal.workbench

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.personal.workbench.reminder.AlertService
import com.personal.workbench.ui.AppRoot
import com.personal.workbench.ui.WorkbenchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as WorkbenchApp
        setContent {
            WorkbenchTheme {
                AppRoot(app)
            }
        }
    }

    /**
     * 用户把 App 带回前台，说明已经注意到提醒：停止持续震动、释放亮屏、收掉通知。
     * 顺带在前台把常驻守护服务拉回来（前台启动 FGS 不受后台限制），实现「每次打开即自愈」。
     */
    override fun onResume() {
        super.onResume()
        (application as? WorkbenchApp)?.let {
            it.reminderAlerter.stopAll()
            it.refreshAlertConfig()
        }
        AlertService.ensureRunning(this)
    }
}
