package com.personal.workbench.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.personal.workbench.MainActivity
import com.personal.workbench.WorkbenchApp
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.domain.PlanLogic
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 端到端联动：真实本地数据 → 首页聚合 → 勾选写回 → 各模块同步 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FullFlowSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `真实数据经首页与各模块实时联动`() {
        val app = ApplicationProvider.getApplicationContext<WorkbenchApp>()
        runBlocking {
            app.planRepository.save(PlanEntity(title = "端到端测试计划", date = PlanLogic.today()))
            app.memoRepository.add("端到端测试备忘")
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("已完成 0/1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("端到端测试计划").assertIsDisplayed()

        // 首页卡片内直接勾选，进度应变为 1/1
        composeRule.onAllNodes(isToggleable())[0].performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("已完成 1/1").fetchSemanticsNodes().isNotEmpty()
        }

        // 计划页：已完成折叠区存在；备忘页：备忘可见
        composeRule.onNodeWithText("计划").performClick()
        composeRule.onNodeWithText("已完成 1 条（展开）").assertIsDisplayed()
        composeRule.onNodeWithText("备忘").performClick()
        composeRule.onNodeWithText("端到端测试备忘").assertIsDisplayed()

        // 设置页与提醒页能正常打开
        composeRule.onNodeWithText("提醒").performClick()
        composeRule.onNodeWithText("提醒总开关").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("设置").performClick()
        composeRule.onNodeWithText("导出备份").assertIsDisplayed()
    }
}
