package com.personal.workbench.ui

import androidx.activity.compose.setContent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.workbench.MainActivity
import com.personal.workbench.feature.home.HomeScreen
import com.personal.workbench.feature.home.HomeViewModel
import com.personal.workbench.feature.reminder.ReminderScreen
import com.personal.workbench.feature.reminder.ReminderViewModel
import com.personal.workbench.testutil.FakeMemoStore
import com.personal.workbench.testutil.FakePlanStore
import com.personal.workbench.testutil.FakeReminderStore
import com.personal.workbench.testutil.MainDispatcherRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 真机验收发现的回归：从系统「通知使用权」设置页返回时 Activity 只触发 onResume，
 * Compose 组合不会重建。原先用 LaunchedEffect(Unit) 只在首次进入组合时刷新权限，
 * 导致系统开关已关闭但页面仍显示「守护中」。
 *
 * 用可控 LifecycleOwner + 可控 permissionProvider 覆盖该场景；
 * MainActivity 已在 onCreate 里 setContent，因此复用 Activity 的 setContent 替换内容。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionRefreshTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private fun resumedOwner(): TestLifecycleOwner = TestLifecycleOwner().apply {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    /** 模拟从系统设置页返回：只派发 ON_PAUSE / ON_RESUME，不重建组合 */
    private fun resumeFromSettings(owner: TestLifecycleOwner) {
        composeRule.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `提醒页在ON_RESUME时刷新通知使用权状态`() {
        var granted = false
        val owner = resumedOwner()
        val vm = ReminderViewModel(FakeReminderStore(), permissionProvider = { granted })
        vm.dismissFirstRunPrompt()

        composeRule.runOnUiThread {
            composeRule.activity.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    ReminderScreen(viewModel = vm, snackbarHostState = SnackbarHostState())
                }
            }
        }
        composeRule.onAllNodesWithText("未开启通知使用权").assertCountEquals(1)

        granted = true
        resumeFromSettings(owner)
        composeRule.onAllNodesWithText("守护中").assertCountEquals(1)

        granted = false
        resumeFromSettings(owner)
        composeRule.onAllNodesWithText("未开启通知使用权").assertCountEquals(1)
    }

    @Test
    fun `首页在ON_RESUME时刷新通知使用权状态`() {
        var granted = false
        val owner = resumedOwner()
        val vm = HomeViewModel(
            plans = FakePlanStore(),
            memos = FakeMemoStore(),
            reminders = FakeReminderStore(),
            permissionProvider = { granted }
        )

        composeRule.runOnUiThread {
            composeRule.activity.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    HomeScreen(
                        viewModel = vm,
                        snackbarHostState = SnackbarHostState(),
                        onNavigate = {}
                    )
                }
            }
        }
        composeRule.onAllNodesWithText("未开启通知使用权").assertCountEquals(1)

        granted = true
        resumeFromSettings(owner)
        composeRule.onAllNodesWithText("守护中").assertCountEquals(1)

        granted = false
        resumeFromSettings(owner)
        composeRule.onAllNodesWithText("未开启通知使用权").assertCountEquals(1)
    }
}
