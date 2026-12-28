package com.personal.workbench.feature.plan

import com.personal.workbench.data.PlanEntity
import com.personal.workbench.testutil.FakePlanStore
import com.personal.workbench.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlanViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = "2026-12-28"
    private fun viewModel(store: FakePlanStore, onCompleted: () -> Unit = {}): PlanViewModel =
        PlanViewModel(store = store, todayProvider = { today }, onCompleted = onCompleted)

    private fun addPlan(vm: PlanViewModel, title: String, start: Int? = null, end: Int? = null, priority: Int = 0) {
        vm.openEditor(null)
        // 设了开始时间就必须同时设结束时间（产品规则：时间段需成对）
        val effectiveEnd = end ?: start?.plus(60)
        vm.updateEditor { it.copy(title = title, start = start, end = effectiveEnd, priority = priority) }
        vm.saveEditor()
    }

    @Test
    fun `新增计划后出现在未完成列表`() = runTest {
        val vm = viewModel(FakePlanStore())
        addPlan(vm, "写季度总结", 570, 660, 1)
        assertEquals(listOf("写季度总结"), vm.state.value.undone.map { it.title })
        assertEquals(570, vm.state.value.undone[0].startMinutes)
        assertEquals(1, vm.state.value.undone[0].priority)
        assertFalse(vm.state.value.editor.visible)
    }

    @Test
    fun `列表按时间排序且已完成沉底`() = runTest {
        val store = FakePlanStore()
        val vm = viewModel(store)
        addPlan(vm, "晚上", 20 * 60)
        addPlan(vm, "早上", 9 * 60)
        addPlan(vm, "无时间")
        assertEquals(setOf("早上", "晚上", "无时间"), store.all.value.map { it.title }.toSet())
        assertEquals(listOf("早上", "晚上", "无时间"), vm.state.value.undone.map { it.title })
        val done = vm.state.value.undone.first()
        vm.setDone(done, true)
        assertEquals(listOf("晚上", "无时间"), vm.state.value.undone.map { it.title })
        assertEquals(listOf("早上"), vm.state.value.done.map { it.title })
        assertNotNull(vm.state.value.done[0].doneAt)
    }

    @Test
    fun `勾选完成时触发轻反馈钩子`() = runTest {
        var ticks = 0
        val vm = viewModel(FakePlanStore(), onCompleted = { ticks++ })
        addPlan(vm, "A")
        vm.setDone(vm.state.value.undone[0], true)
        assertEquals(1, ticks)
        vm.setDone(vm.state.value.done[0], false)
        assertEquals(1, ticks)
    }

    @Test
    fun `取消完成后回到未完成`() = runTest {
        val vm = viewModel(FakePlanStore())
        addPlan(vm, "A")
        vm.setDone(vm.state.value.undone[0], true)
        vm.setDone(vm.state.value.done[0], false)
        assertEquals(1, vm.state.value.undone.size)
        assertTrue(vm.state.value.done.isEmpty())
    }

    @Test
    fun `编辑保留完成状态并更新标题`() = runTest {
        val vm = viewModel(FakePlanStore())
        addPlan(vm, "原标题", 600)
        vm.setDone(vm.state.value.undone[0], true)
        val plan = vm.state.value.done[0]
        vm.openEditor(plan)
        vm.updateEditor { it.copy(title = "新标题") }
        vm.saveEditor()
        assertEquals(listOf("新标题"), vm.state.value.done.map { it.title })
        assertEquals(plan.id, vm.state.value.done[0].id)
        assertEquals(600, vm.state.value.done[0].startMinutes)
    }

    @Test
    fun `删除后可在撤销窗口恢复`() = runTest {
        val vm = viewModel(FakePlanStore())
        addPlan(vm, "A")
        val plan = vm.state.value.undone[0]
        vm.delete(plan)
        assertTrue(vm.state.value.undone.isEmpty())
        assertTrue(vm.state.value.undoAvailable)
        assertNotNull(vm.state.value.snackbar)
        vm.undoDelete()
        assertEquals(listOf("A"), vm.state.value.undone.map { it.title })
        assertFalse(vm.state.value.undoAvailable)
    }

    @Test
    fun `Snackbar消失后撤销窗口关闭`() = runTest {
        val vm = viewModel(FakePlanStore())
        addPlan(vm, "A")
        vm.delete(vm.state.value.undone[0])
        vm.consumeSnackbar()
        assertNull(vm.state.value.snackbar)
        vm.undoDelete()
        assertTrue(vm.state.value.undone.isEmpty())
    }

    @Test
    fun `顺延只移动未完成事项并提示条数`() = runTest {
        val vm = viewModel(FakePlanStore())
        addPlan(vm, "未完成A")
        addPlan(vm, "未完成B")
        addPlan(vm, "已完成")
        vm.setDone(vm.state.value.undone.first { it.title == "已完成" }, true)
        vm.postponeUnfinished()
        assertTrue(vm.state.value.undone.isEmpty())
        assertEquals(listOf("已完成"), vm.state.value.done.map { it.title })
        assertTrue(vm.state.value.snackbar!!.contains("2 条"))
        vm.selectDate("2026-12-29")
        assertEquals(setOf("未完成A", "未完成B"), vm.state.value.undone.map { it.title }.toSet())
    }

    @Test
    fun `无未完成事项时顺延给出提示`() = runTest {
        val vm = viewModel(FakePlanStore())
        vm.postponeUnfinished()
        assertEquals("没有需要顺延的事项", vm.state.value.snackbar)
    }

    @Test
    fun `空标题与非法时间段被拒绝且不落库`() = runTest {
        val store = FakePlanStore()
        val vm = viewModel(store)
        vm.openEditor(null)
        vm.saveEditor()
        assertEquals("标题不能为空", vm.state.value.editor.error)
        assertTrue(store.all.value.isEmpty())

        vm.updateEditor { it.copy(title = "合法标题", start = 600, end = 500, error = null) }
        vm.saveEditor()
        assertNotNull(vm.state.value.editor.error)
        assertTrue(store.all.value.isEmpty())

        vm.updateEditor { it.copy(start = 600, end = 700, error = null) }
        vm.saveEditor()
        assertEquals(1, store.all.value.size)
        assertTrue(vm.state.value.editor.error == null)
    }

    @Test
    fun `切换日期只观察该天数据`() = runTest {
        val store = FakePlanStore()
        store.all.value = listOf(
            PlanEntity(id = 1, title = "今天", date = today),
            PlanEntity(id = 2, title = "明天", date = "2026-12-29")
        )
        val vm = viewModel(store)
        assertEquals(listOf("今天"), vm.state.value.undone.map { it.title })
        vm.selectDate("2026-12-29")
        assertEquals(listOf("明天"), vm.state.value.undone.map { it.title })
    }

    @Test
    fun `已完成折叠开关可切换`() = runTest {
        val vm = viewModel(FakePlanStore())
        assertTrue(vm.state.value.doneCollapsed)
        vm.toggleDoneCollapsed()
        assertFalse(vm.state.value.doneCollapsed)
    }
}
