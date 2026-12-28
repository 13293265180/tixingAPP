package com.personal.workbench.feature.memo

import com.personal.workbench.testutil.FakeMemoStore
import com.personal.workbench.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MemoViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `即输即存后清空草稿且出现在列表`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.setDraft("快递取件码 8892")
        vm.addFromDraft()
        assertEquals(listOf("快递取件码 8892"), vm.state.value.memos.map { it.text })
        assertEquals("", vm.state.value.draft)
    }

    @Test
    fun `空白内容不落库`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.setDraft("   ")
        vm.addFromDraft()
        assertTrue(store.all.value.isEmpty())
    }

    @Test
    fun `置顶备忘排在最前`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("普通1")
        vm.addText("普通2")
        val toPin = vm.state.value.memos.last()
        vm.setPinned(toPin, true)
        assertEquals("普通1", vm.state.value.memos.first().text)
        assertTrue(vm.state.value.memos.first().pinned)
        vm.setPinned(vm.state.value.memos.first(), false)
        assertTrue(vm.state.value.memos.none { it.pinned })
    }

    @Test
    fun `搜索按内容过滤且忽略大小写`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("快递取件码 8892")
        vm.addText("想看的书：置身事内")
        vm.setQuery("快递")
        assertEquals(listOf("快递取件码 8892"), vm.state.value.memos.map { it.text })
        vm.setQuery("")
        assertEquals(2, vm.state.value.memos.size)
        vm.addText("BOOK 备忘录")
        vm.setQuery("book")
        assertEquals(listOf("BOOK 备忘录"), vm.state.value.memos.map { it.text })
    }

    @Test
    fun `无搜索结果时列表为空但数据仍在`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("A")
        vm.setQuery("不存在")
        assertTrue(vm.state.value.memos.isEmpty())
        assertEquals(1, store.all.value.size)
    }

    @Test
    fun `编辑保存更新内容且保留id与置顶`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("原文")
        val memo = vm.state.value.memos[0]
        vm.setPinned(memo, true)
        val pinned = vm.state.value.memos[0]
        vm.openEditor(pinned)
        vm.updateEditor { it.copy(text = "改过的内容") }
        vm.saveEditor()
        assertEquals("改过的内容", vm.state.value.memos[0].text)
        assertEquals(pinned.id, vm.state.value.memos[0].id)
        assertTrue(vm.state.value.memos[0].pinned)
        assertFalse(vm.state.value.editor.visible)
    }

    @Test
    fun `编辑空内容被拒绝`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("原文")
        vm.openEditor(vm.state.value.memos[0])
        vm.updateEditor { it.copy(text = "  ") }
        vm.saveEditor()
        assertNotNull(vm.state.value.editor.error)
        assertEquals("原文", vm.state.value.memos[0].text)
    }

    @Test
    fun `删除后撤销可恢复`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("A")
        vm.delete(vm.state.value.memos[0])
        assertTrue(vm.state.value.memos.isEmpty())
        assertTrue(vm.state.value.undoAvailable)
        vm.undoDelete()
        assertEquals(listOf("A"), vm.state.value.memos.map { it.text })
        assertFalse(vm.state.value.undoAvailable)
    }

    @Test
    fun `Snackbar消失后不可撤销`() = runTest {
        val store = FakeMemoStore()
        val vm = MemoViewModel(store)
        vm.addText("A")
        vm.delete(vm.state.value.memos[0])
        vm.consumeSnackbar()
        vm.undoDelete()
        assertTrue(vm.state.value.memos.isEmpty())
    }
}
