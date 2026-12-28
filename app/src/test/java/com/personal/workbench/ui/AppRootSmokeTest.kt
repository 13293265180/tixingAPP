package com.personal.workbench.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.personal.workbench.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppRootSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `启动默认首页且五个Tab可切换`() {
        // 真实首页：日期副标 + 计划/备忘两个「查看全部」入口
        composeRule.onNodeWithText("今天").assertIsDisplayed()
        composeRule.onAllNodesWithText("查看全部").assertCountEquals(2)

        composeRule.onNodeWithText("计划").performClick()
        composeRule.onNodeWithText("今日计划").assertIsDisplayed()
        composeRule.onNodeWithText("备忘").performClick()
        composeRule.onNodeWithText("快速备忘").assertIsDisplayed()
        composeRule.onNodeWithText("提醒").performClick()
        composeRule.onNodeWithText("消息提醒（QQ / 微信）").assertIsDisplayed()
        composeRule.onNodeWithText("设置").performClick()
        composeRule.onNodeWithText("数据与设置").assertIsDisplayed()
        composeRule.onNodeWithText("首页").performClick()
        composeRule.onNodeWithText("今天").assertIsDisplayed()
    }
}
