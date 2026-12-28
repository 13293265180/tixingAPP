package com.personal.workbench.feature.reminder

import com.personal.workbench.data.HitRecordEntity
import com.personal.workbench.domain.VibrationPatterns
import com.personal.workbench.testutil.FakeReminderStore
import com.personal.workbench.testutil.MainDispatcherRule
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReminderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun viewModel(
        store: FakeReminderStore = FakeReminderStore(),
        granted: Boolean = true,
        onPreview: (LongArray) -> Unit = {},
        onStopPreview: () -> Unit = {},
        onSetRingMode: (String) -> Unit = {},
        onPreviewRing: (String) -> Unit = {},
        onStopRing: () -> Unit = {}
    ) = ReminderViewModel(
        store = store,
        permissionProvider = { granted },
        onPreview = onPreview,
        onStopPreview = onStopPreview,
        onSetRingMode = onSetRingMode,
        onPreviewRing = onPreviewRing,
        onStopRing = onStopRing
    )

    @Test
    fun `状态文本覆盖未授权已暂停守护中`() = runTest {
        val unauthorized = viewModel(granted = false)
        assertEquals("未开启通知使用权", unauthorized.state.value.status)
        val store = FakeReminderStore()
        val vm = viewModel(store)
        assertEquals("守护中", vm.state.value.status)
        vm.setEnabled(false)
        assertEquals("已暂停", vm.state.value.status)
        assertFalse(store.settingsFlow.value.reminderEnabled)
    }

    @Test
    fun `权限状态可刷新`() = runTest {
        var granted = false
        val vm = ReminderViewModel(
            store = FakeReminderStore(), permissionProvider = { granted }, onPreview = {}
        )
        vm.refreshPermission()
        assertFalse(vm.state.value.permissionGranted)
        granted = true
        vm.refreshPermission()
        assertTrue(vm.state.value.permissionGranted)
    }

    @Test
    fun `白名单可添加删除与启停`() = runTest {
        val store = FakeReminderStore()
        val vm = viewModel(store)
        vm.showAddDialog()
        vm.setNewType("group")
        vm.setNewKeyword("  项目组群  ")
        vm.addEntry()
        assertEquals(1, vm.state.value.whitelist.size)
        assertEquals("项目组群", vm.state.value.whitelist[0].keyword)
        assertEquals("group", vm.state.value.whitelist[0].type)
        assertFalse(vm.state.value.addDialogVisible)

        val entry = vm.state.value.whitelist[0]
        vm.setEntryEnabled(entry, false)
        assertFalse(vm.state.value.whitelist[0].enabled)
        vm.deleteEntry(vm.state.value.whitelist[0])
        assertTrue(vm.state.value.whitelist.isEmpty())
    }

    @Test
    fun `空白与重复名称被拒绝`() = runTest {
        val store = FakeReminderStore()
        val vm = viewModel(store)
        vm.showAddDialog()
        vm.addEntry()
        assertNotNull(vm.state.value.snackbar)
        assertTrue(store.whitelistFlow.value.isEmpty())

        vm.setNewKeyword("老妈")
        vm.addEntry()
        vm.showAddDialog()
        vm.setNewKeyword("老妈")
        vm.addEntry()
        assertEquals(1, store.whitelistFlow.value.size)
        assertTrue(vm.state.value.snackbar!!.contains("已经有"))
    }

    @Test
    fun `选择预设节奏写入设置`() = runTest {
        val store = FakeReminderStore()
        val vm = viewModel(store)
        vm.choosePattern("short")
        assertEquals("short", store.settingsFlow.value.patternId)
        assertEquals("short", vm.state.value.patternId)
        assertFalse(vm.state.value.customEditing)
    }

    @Test
    fun `自定义节奏合法才保存`() = runTest {
        val store = FakeReminderStore()
        val vm = viewModel(store)
        vm.choosePattern(VibrationPatterns.CUSTOM_ID)
        assertTrue(vm.state.value.customEditing)
        vm.setCustomDraft("0,abc")
        vm.saveCustomPattern()
        assertTrue(vm.state.value.customEditing)
        assertNotNull(vm.state.value.snackbar)
        assertEquals("two_short_one_long", store.settingsFlow.value.patternId)

        vm.setCustomDraft("0，120，80，500")
        vm.saveCustomPattern()
        assertFalse(vm.state.value.customEditing)
        assertEquals(VibrationPatterns.CUSTOM_ID, store.settingsFlow.value.patternId)
        assertEquals("0,120,80,500", store.settingsFlow.value.customPattern)
    }

    @Test
    fun `试听按当前节奏震动`() = runTest {
        var played: LongArray? = null
        val store = FakeReminderStore()
        val vm = viewModel(store, onPreview = { played = it })
        vm.choosePattern("short")
        vm.preview()
        assertArrayEquals(longArrayOf(0, 300), played)
        assertTrue(vm.state.value.previewing)

        store.settingsFlow.value = store.settingsFlow.value.copy(
            patternId = VibrationPatterns.CUSTOM_ID,
            customPattern = "0,100,50,100"
        )
        vm.stopPreview()
        assertFalse(vm.state.value.previewing)
        vm.preview()
        assertArrayEquals(longArrayOf(0, 100, 50, 100), played)
    }

    @Test
    fun `试听为持续震动且可手动停止`() = runTest {
        var starts = 0
        var stops = 0
        val vm = viewModel(
            onPreview = { starts++ },
            onStopPreview = { stops++ }
        )
        vm.preview()
        assertEquals(1, starts)
        assertTrue(vm.state.value.previewing)
        vm.preview() // 再点一次即停止
        assertEquals(1, stops)
        assertFalse(vm.state.value.previewing)
        vm.preview() // 还能再次开始
        assertEquals(2, starts)
        vm.stopPreview()
        assertEquals(2, stops)
    }

    @Test
    fun `命中记录可清空`() = runTest {
        val store = FakeReminderStore()
        store.hitsFlow.value = listOf(HitRecordEntity(id = 1, sourceTitle = "老妈", matchedKeyword = "老妈"))
        val vm = viewModel(store)
        assertEquals(1, vm.state.value.hits.size)
        vm.clearHits()
        assertTrue(vm.state.value.hits.isEmpty())
    }

    @Test
    fun `首次未授权时弹权限说明且可关闭`() = runTest {
        val vm = viewModel(granted = false)
        assertTrue(vm.state.value.firstRunPromptVisible)
        vm.dismissFirstRunPrompt()
        assertFalse(vm.state.value.firstRunPromptVisible)
        vm.refreshPermission()
        assertFalse(vm.state.value.firstRunPromptVisible)
    }

    @Test
    fun `已授权时不弹权限说明`() = runTest {
        assertFalse(viewModel(granted = true).state.value.firstRunPromptVisible)
    }

    @Test
    fun `关闭总开关后不写命中但仍保留设置`() = runTest {
        val store = FakeReminderStore()
        val vm = viewModel(store)
        vm.setEnabled(false)
        assertFalse(store.settingsFlow.value.reminderEnabled)
        vm.setEnabled(true)
        assertTrue(store.settingsFlow.value.reminderEnabled)
    }

    @Test
    fun `响铃模式可设置且非法值归一化为关闭`() = runTest {
        val store = FakeReminderStore()
        var written: String? = null
        val vm = viewModel(store, onSetRingMode = { mode ->
            written = mode
            store.settingsFlow.update { it.copy(ringMode = mode) }
        })
        vm.setRingMode("forced")
        assertEquals("forced", written)
        assertEquals("forced", vm.state.value.ringMode)
        vm.setRingMode("bad")
        assertEquals("off", written)
        assertEquals("off", vm.state.value.ringMode)
    }

    @Test
    fun `响铃关闭时试听给出提示而不播放`() = runTest {
        var plays = 0
        val vm = viewModel(onPreviewRing = { plays++ })
        vm.previewRing()
        assertEquals(0, plays)
        assertNotNull(vm.state.value.snackbar)
        assertFalse(vm.state.value.ringPreviewing)
    }

    @Test
    fun `试听响铃可开始与停止`() = runTest {
        val store = FakeReminderStore()
        var plays = 0
        var stops = 0
        val vm = viewModel(
            store,
            onSetRingMode = { mode -> store.settingsFlow.update { it.copy(ringMode = mode) } },
            onPreviewRing = { plays++ },
            onStopRing = { stops++ }
        )
        vm.setRingMode("normal")
        vm.previewRing()
        assertEquals(1, plays)
        assertTrue(vm.state.value.ringPreviewing)
        vm.previewRing()
        assertEquals(1, stops)
        assertFalse(vm.state.value.ringPreviewing)
    }
}
