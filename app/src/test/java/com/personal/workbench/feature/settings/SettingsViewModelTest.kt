package com.personal.workbench.feature.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.personal.workbench.backup.BackupManager
import com.personal.workbench.data.AppDatabase
import com.personal.workbench.data.DataRepository
import com.personal.workbench.data.MemoEntity
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.data.SettingsStore
import com.personal.workbench.testutil.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var db: AppDatabase
    private lateinit var settingsStore: SettingsStore
    private lateinit var repo: DataRepository
    private lateinit var autoBackupDir: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = AppDatabase.inMemory(context)
        settingsStore = SettingsStore(context)
        repo = DataRepository(db)
        autoBackupDir = File(context.filesDir, "test-auto-backups")
        autoBackupDir.deleteRecursively()
    }

    @After
    fun tearDown() {
        db.close()
        autoBackupDir.deleteRecursively()
    }

    private fun viewModel(dir: File? = autoBackupDir) = SettingsViewModel(
        backupManager = BackupManager(repo, settingsStore),
        settingsStore = settingsStore,
        autoBackupDir = dir
    )

    private suspend fun awaitSnackbar(vm: SettingsViewModel, textPart: String) =
        withTimeout(5000) { vm.state.first { it.snackbar?.contains(textPart) == true } }

    @Test
    fun `导出更新最近备份时间并提示`() = runBlocking {
        val vm = viewModel()
        val json = vm.exportJson()
        assertTrue(json.contains("schemaVersion"))
        assertTrue(settingsStore.current().lastBackupAt > 0)
        assertFalse(vm.state.value.lastBackupText == "从未备份")
        vm.onExportWritten()
        assertEquals("已导出备份", vm.state.value.snackbar)
    }

    @Test
    fun `损坏备份文件给出提示且不进入恢复确认`() = runBlocking {
        val vm = viewModel()
        vm.parseBackup("坏文件")
        assertNull(vm.state.value.pendingRestore)
        assertTrue(vm.state.value.snackbar!!.contains("损坏") || vm.state.value.snackbar!!.contains("格式"))
    }

    @Test
    fun `恢复完整流程覆盖数据并落盘自动备份`() = runBlocking {
        val vm = viewModel()
        db.planDao().insert(PlanEntity(id = 1, title = "备份中的计划", date = "2026-12-28"))
        db.memoDao().insert(MemoEntity(id = 2, text = "备份中的备忘"))
        settingsStore.setPattern("short", "")
        val backupJson = vm.exportJson()

        // 覆盖前把当前数据改成另一套
        repo.clearAll()
        db.planDao().insert(PlanEntity(id = 3, title = "恢复前的数据", date = "2026-12-29"))
        settingsStore.setPattern("double", "")

        vm.parseBackup(backupJson)
        val pending = vm.state.value.pendingRestore
        assertNotNull(pending)
        assertEquals(1, pending!!.data.plans.size)
        assertEquals(1, pending.data.memos.size)

        vm.confirmRestore()
        awaitSnackbar(vm, "已恢复")
        assertEquals(listOf("备份中的计划"), repo.snapshot().plans.map { it.title })
        assertEquals(listOf("备份中的备忘"), repo.snapshot().memos.map { it.text })
        assertEquals("short", settingsStore.current().patternId)
        assertNull(vm.state.value.pendingRestore)

        val safetyFiles = autoBackupDir.listFiles()?.filter { it.name.startsWith("auto-backup-") }
        assertNotNull(safetyFiles)
        assertEquals(1, safetyFiles!!.size)
        assertTrue(safetyFiles[0].readText().contains("恢复前的数据"))
    }

    @Test
    fun `自动备份失败时中止恢复且数据不变`() = runBlocking {
        val vm = viewModel(dir = null)
        db.memoDao().insert(MemoEntity(id = 1, text = "当前数据"))
        val backupJson = BackupManager(repo, settingsStore).exportJson()
        db.memoDao().insert(MemoEntity(id = 2, text = "改动后的数据"))
        vm.parseBackup(backupJson)
        vm.confirmRestore()
        awaitSnackbar(vm, "自动备份")
        assertNotNull(vm.state.value.pendingRestore)
        val titles = repo.snapshot().memos.map { it.text }
        assertTrue(titles.contains("当前数据") && titles.contains("改动后的数据"))
    }

    @Test
    fun `清空需二次确认且执行后业务数据为空`() = runBlocking {
        val vm = viewModel()
        db.planDao().insert(PlanEntity(title = "P", date = "2026-12-28"))
        db.memoDao().insert(MemoEntity(text = "M"))
        vm.showClearDialog()
        assertTrue(vm.state.value.clearDialogVisible)
        vm.hideClearDialog()
        assertFalse(vm.state.value.clearDialogVisible)
        assertEquals(1, repo.snapshot().plans.size)

        vm.showClearDialog()
        vm.confirmClear()
        awaitSnackbar(vm, "已清空")
        assertTrue(repo.snapshot().plans.isEmpty() && repo.snapshot().memos.isEmpty())
    }

    @Test
    fun `偏好开关写回且总开关与提醒页同源`() = runBlocking {
        val vm = viewModel()
        vm.setShowBackupReminder(false)
        vm.setCompletionHaptic(false)
        vm.setReminderEnabled(false)
        withTimeout(5000) {
            vm.state.first {
                !it.settings.showBackupReminder && !it.settings.completionHaptic && !it.settings.reminderEnabled
            }
        }
        assertEquals(false, settingsStore.current().showBackupReminder)
        assertEquals(false, settingsStore.current().completionHaptic)
        assertEquals(false, settingsStore.current().reminderEnabled)
        assertEquals(false, vm.state.value.settings.reminderEnabled)
    }

    @Test
    fun `文件读写错误可提示`() = runBlocking {
        val vm = viewModel()
        vm.reportError("读取备份文件失败")
        assertEquals("读取备份文件失败", vm.state.value.snackbar)
        vm.consumeSnackbar()
        assertNull(vm.state.value.snackbar)
    }
}
