package com.personal.workbench.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.personal.workbench.data.AppDatabase
import com.personal.workbench.data.AppSettings
import com.personal.workbench.data.DataRepository
import com.personal.workbench.data.MemoEntity
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.data.SettingsStore
import com.personal.workbench.data.WhitelistEntryEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupManagerTest {

    private lateinit var db: AppDatabase
    private lateinit var settingsStore: SettingsStore
    private lateinit var manager: BackupManager
    private lateinit var repo: DataRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = AppDatabase.inMemory(context)
        settingsStore = SettingsStore(context)
        repo = DataRepository(db)
        manager = BackupManager(repo, settingsStore)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun expectBackupException(block: () -> Unit) {
        try {
            block()
            fail("应当抛出 BackupException")
        } catch (e: BackupException) {
            assertNotNull(e.message)
        }
    }

    @Test
    fun `导出与解析往返保留数据和设置`() = runBlocking {
        db.planDao().insert(PlanEntity(id = 1, title = "计划A", date = "2026-12-28", priority = 1))
        db.memoDao().insert(MemoEntity(id = 2, text = "备忘A", pinned = true))
        db.whitelistDao().insert(WhitelistEntryEntity(id = 3, keyword = "老妈"))
        settingsStore.setPattern("short", "")
        settingsStore.setShowBackupReminder(false)

        val json = manager.exportJson()
        val parsed = manager.parse(json)
        assertEquals(1, parsed.schemaVersion)
        assertTrue(parsed.exportedAt > 0)
        assertEquals(listOf("计划A"), parsed.data.plans.map { it.title })
        assertEquals(1, parsed.data.plans[0].priority)
        assertEquals(listOf("备忘A"), parsed.data.memos.map { it.text })
        assertTrue(parsed.data.memos[0].pinned)
        assertEquals(listOf("老妈"), parsed.data.whitelist.map { it.keyword })
        assertEquals("short", parsed.settings.patternId)
        assertEquals(false, parsed.settings.showBackupReminder)
    }

    @Test
    fun `导出并标记会更新最近备份时间`() = runBlocking {
        val before = settingsStore.current().lastBackupAt
        manager.exportAndMark()
        assertTrue(settingsStore.current().lastBackupAt > before)
    }

    @Test
    fun `损坏或非法备份文件被逐一拒绝`() {
        expectBackupException { manager.parse("这不是 JSON") }
        expectBackupException { manager.parse("") }
        expectBackupException { manager.parse("{}") }
        val base = "\"appVersion\":\"1.0.0\",\"data\":{},\"settings\":{}"
        expectBackupException { manager.parse("{\"schemaVersion\":99,\"exportedAt\":1,$base}") }
        expectBackupException { manager.parse("{\"schemaVersion\":0,\"exportedAt\":1,$base}") }
        expectBackupException { manager.parse("{\"schemaVersion\":1,\"exportedAt\":0,$base}") }
        expectBackupException { manager.parse("{\"schemaVersion\":1,\"exportedAt\":1,\"appVersion\":\"1.0.0\",\"settings\":{}}") }
        expectBackupException { manager.parse("{\"schemaVersion\":1,\"exportedAt\":1,\"appVersion\":\"1.0.0\",\"data\":{}}") }
        expectBackupException {
            manager.parse("{\"schemaVersion\":1,\"exportedAt\":1,\"data\":{\"plans\":[{\"title\":\"\",\"date\":\"2026-12-28\"}]},\"settings\":{}}")
        }
        expectBackupException {
            manager.parse("{\"schemaVersion\":1,\"exportedAt\":1,\"data\":{\"plans\":[{\"title\":\"A\",\"date\":\"bad-date\"}]},\"settings\":{}}")
        }
        expectBackupException {
            manager.parse("{\"schemaVersion\":1,\"exportedAt\":1,\"data\":{\"memos\":[{\"text\":\"\"}]},\"settings\":{}}")
        }
    }

    @Test
    fun `恢复在覆盖前调用自动备份回调`() = runBlocking {
        db.memoDao().insert(MemoEntity(id = 1, text = "当前数据"))
        val backup = BackupFile(
            data = com.personal.workbench.data.DataSnapshot(
                plans = listOf(PlanEntity(id = 9, title = "备份中的计划", date = "2026-12-30"))
            ),
            settings = AppSettings(patternId = "short", completionHaptic = false)
        )
        var snapshotBeforeOverwrite = ""
        manager.restore(backup) { safety ->
            snapshotBeforeOverwrite = safety
            // 回调执行时数据尚未被覆盖
            assertTrue(repo.snapshot().memos.any { it.text == "当前数据" })
        }
        assertTrue(snapshotBeforeOverwrite.contains("当前数据"))
        val after = repo.snapshot()
        assertEquals(listOf("备份中的计划"), after.plans.map { it.title })
        assertTrue(after.memos.isEmpty())
        assertEquals("short", settingsStore.current().patternId)
        assertEquals(false, settingsStore.current().completionHaptic)
    }

    @Test
    fun `自动备份回调失败时恢复中止且数据不变`() = runBlocking {
        db.memoDao().insert(MemoEntity(id = 1, text = "当前数据"))
        val backup = BackupFile(
            data = com.personal.workbench.data.DataSnapshot(
                memos = listOf(MemoEntity(id = 7, text = "备份数据"))
            )
        )
        try {
            manager.restore(backup) { throw BackupException("落盘失败") }
            fail("应当抛出异常")
        } catch (e: BackupException) {
            assertEquals("落盘失败", e.message)
        }
        assertEquals(listOf("当前数据"), repo.snapshot().memos.map { it.text })
    }

    @Test
    fun `清空全部业务数据`() = runBlocking {
        db.planDao().insert(PlanEntity(title = "P", date = "2026-12-28"))
        db.memoDao().insert(MemoEntity(text = "M"))
        manager.clearAll()
        val after = repo.snapshot()
        assertTrue(after.plans.isEmpty() && after.memos.isEmpty() && after.whitelist.isEmpty() && after.hits.isEmpty())
    }

    @Test
    fun `导出解析往返保留响铃模式`() = runBlocking {
        settingsStore.setRingMode("forced")
        val parsed = manager.parse(manager.exportJson())
        assertEquals("forced", parsed.settings.ringMode)
    }

    @Test
    fun `旧备份缺少响铃模式时补默认值`() {
        val old = """
            {"schemaVersion":1,"exportedAt":1,"appVersion":"1.0.0",
             "data":{"plans":[],"memos":[],"whitelist":[],"hits":[]},
             "settings":{"reminderEnabled":true,"patternId":"two_short_one_long","customPattern":"",
                         "showBackupReminder":true,"completionHaptic":true,"lastBackupAt":0}}
        """.trimIndent()
        val parsed = manager.parse(old)
        assertEquals("off", parsed.settings.ringMode)
    }
}
