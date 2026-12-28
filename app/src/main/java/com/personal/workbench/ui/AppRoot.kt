package com.personal.workbench.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.workbench.WorkbenchApp
import com.personal.workbench.feature.home.HomeScreen
import com.personal.workbench.feature.memo.MemoScreen
import com.personal.workbench.feature.plan.PlanScreen
import com.personal.workbench.feature.reminder.ReminderScreen
import com.personal.workbench.feature.settings.SettingsScreen

enum class AppTab(val label: String) {
    HOME("首页"), PLAN("计划"), MEMO("备忘"), REMINDER("提醒"), SETTINGS("设置")
}

@Composable
fun AppRoot(app: WorkbenchApp) {
    var currentName by rememberSaveable { mutableStateOf(AppTab.HOME.name) }
    val snackbarHostState = remember { SnackbarHostState() }
    val current = AppTab.valueOf(currentName)

    // 弹层由 Compose 自动优先拦截返回键；无弹层时从其他模块先回首页
    BackHandler(enabled = current != AppTab.HOME) {
        currentName = AppTab.HOME.name
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                // ghn-ui OriginLiquidDock：七波段光谱色散胶囊 + 双水滴融球指示器
                LiquidDock(selected = current, onSelect = { currentName = it.name })
            }
        ) { padding ->
            when (current) {
                AppTab.HOME -> HomeScreen(
                    viewModel = viewModel(factory = Factories.home(app)),
                    snackbarHostState = snackbarHostState,
                    onNavigate = { currentName = it.name },
                    modifier = Modifier.padding(padding)
                )
                AppTab.PLAN -> PlanScreen(
                    viewModel = viewModel(factory = Factories.plan(app)),
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.padding(padding)
                )
                AppTab.MEMO -> MemoScreen(
                    viewModel = viewModel(factory = Factories.memo(app)),
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.padding(padding)
                )
                AppTab.REMINDER -> ReminderScreen(
                    viewModel = viewModel(factory = Factories.reminder(app)),
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.padding(padding)
                )
                AppTab.SETTINGS -> SettingsScreen(
                    viewModel = viewModel(factory = Factories.settings(app)),
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.padding(padding)
                )
            }
        }

        // 顶边/底边渐进模糊（FastTopEdgeBlur 观感），不拦截触摸
        EdgeBlurOverlay()

        // 顶部玻璃提示条（TopGlassToast）：沿用 SnackbarHostState 的行为与撤销动作
        Box(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .border(1.dp, Color(0x55FFFFFF), Glass.controlShape),
                    containerColor = Glass.snackbarColor,
                    contentColor = Color.White,
                    actionColor = Color(0xFF9CC8FF),
                    shape = Glass.controlShape
                )
            }
        }
    }
}
