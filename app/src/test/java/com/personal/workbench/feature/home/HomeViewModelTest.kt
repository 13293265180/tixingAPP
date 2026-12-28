package com.personal.workbench.feature.home

import com.personal.workbench.data.AppSettings
import com.personal.workbench.data.HitRecordEntity
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.data.WhitelistEntryEntity
import com.personal.workbench.testutil.FakeMemoStore
import com.personal.workbench.testutil.FakePlanStore
import com.personal.workbench.testutil.FakeReminderStore
import com.personal.workbench.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = "2026-12-28"
    private val now = 1_800_000_000_000L

    private fun homeViewModel(
        plans: FakePlanStore = FakePlanStore(),
        memos: FakeMemoStore = FakeMemoStore(),
        reminders: FakeReminderStore = FakeReminderStore(),
        granted: Boolean = true,
        onCompleted: () -> Unit = {}
    ) = HomeViewModel(
        plans = plans,
        memos = memos,
        reminders = reminders,
        todayProvider = { today },
        clock = { now },
        permissionProvider = { granted },
        onCompleted = onCompleted
    )

    @Test
    fun `首页聚合今日计划摘要且按时间排序`() = runTest {
        val plans = FakePlanStore()
        plans.all.value = listOf(
            PlanEntity(id = 1, title = "晚上", date = today, startMinutes = 1200),
            PlanEntity(id = 2, title = "早上", date = today, startMinutes = 540),
            PlanEntity(id = 3, title = "已完成", date = today, done = true, doneAt = 1),
            PlanEntity(id = 4, title = "明天", date = "2026-12-29")
        )
        val state = homeViewModel(plans = plans).state.value
        assertEquals(3, state.totalCount)
        assertEquals(1, state.doneCount)
        assertEquals(listOf("早上", "晚上"), state.undonePlans.map { it.title })
        assertEquals("周一", state.weekday)
    }

    @Test
    fun `首页不跳转可直接勾选计划`() = runTest {
        var ticks = 0
        val plans = FakePlanStore()
        plans.all.value = listOf(PlanEntity(id = 1, title = "A", date = today))
        val vm = homeViewModel(plans = plans, onCompleted = { ticks++ })
        val plan = vm.state.value.undonePlans[0]
        vm.setPlanDone(plan, true)
        assertEquals(1, vm.state.value.doneCount)
        assertEquals(0, vm.state.value.undonePlans.size)
        assertEquals(1, ticks)
    }

    @Test
    fun `首页不跳转可直接记备忘`() = runTest {
        val memos = FakeMemoStore()
        val vm = homeViewModel(memos = memos)
        vm.setMemoDraft("  快递取件码 8892  ")
        vm.addMemoFromHome()
        assertEquals(1, memos.all.value.size)
        assertEquals("快递取件码 8892", memos.all.value[0].text)
        assertEquals("", vm.state.value.memoDraft)
        assertEquals("快递取件码 8892", vm.state.value.recentMemo?.text)
        assertEquals("已记下", vm.state.value.snackbar)
        vm.consumeSnackbar()
        assertEquals(null, vm.state.value.snackbar)
    }

    @Test
    fun `首页空白备忘不落库`() = runTest {
        val memos = FakeMemoStore()
        val vm = homeViewModel(memos = memos)
        vm.setMemoDraft("  ")
        vm.addMemoFromHome()
        assertTrue(memos.all.value.isEmpty())
    }

    @Test
    fun `首页聚合提醒状态与命中`() = runTest {
        val reminders = FakeReminderStore()
        reminders.whitelistFlow.value = listOf(
            WhitelistEntryEntity(id = 1, keyword = "老妈"),
            WhitelistEntryEntity(id = 2, keyword = "项目组群", type = "group")
        )
        reminders.hitsFlow.value = listOf(
            HitRecordEntity(id = 1, sourceTitle = "老妈", matchedKeyword = "老妈", happenedAt = now - 1000),
            HitRecordEntity(id = 2, sourceTitle = "项目组群", matchedKeyword = "项目组群", happenedAt = now)
        )
        reminders.settingsFlow.value = AppSettings(reminderEnabled = false)
        val state = homeViewModel(reminders = reminders).state.value
        assertFalse(state.reminderEnabled)
        assertEquals(2, state.whitelistCount)
        assertEquals(2, state.todayHits)
        assertNotNull(state.latestHit)
        assertEquals("项目组群", state.latestHit?.sourceTitle)
    }

    @Test
    fun `从未备份时首页显示备份提醒`() = runTest {
        val state = homeViewModel().state.value
        assertTrue(state.backupStale)
    }

    @Test
    fun `7天内备份不提醒超过7天提醒`() = runTest {
        val reminders = FakeReminderStore()
        val vm = homeViewModel(reminders = reminders)
        reminders.settingsFlow.value = AppSettings(lastBackupAt = now - 3L * 24 * 3600 * 1000)
        assertFalse(vm.state.value.backupStale)
        reminders.settingsFlow.value = AppSettings(lastBackupAt = now - 8L * 24 * 3600 * 1000)
        assertTrue(vm.state.value.backupStale)
    }

    @Test
    fun `关闭备份提醒偏好后不显示`() = runTest {
        val reminders = FakeReminderStore()
        val vm = homeViewModel(reminders = reminders)
        reminders.settingsFlow.value = AppSettings(showBackupReminder = false)
        assertFalse(vm.state.value.backupStale)
    }

    @Test
    fun `从系统设置返回后刷新权限状态`() = runTest {
        var granted = false
        val vm = HomeViewModel(
            plans = FakePlanStore(), memos = FakeMemoStore(), reminders = FakeReminderStore(),
            todayProvider = { today }, clock = { now }, permissionProvider = { granted }
        )
        vm.refreshPermission()
        assertFalse(vm.state.value.permissionGranted)
        granted = true
        vm.refreshPermission()
        assertTrue(vm.state.value.permissionGranted)
    }
}
