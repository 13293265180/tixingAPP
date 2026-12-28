package com.personal.workbench.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomDaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = AppDatabase.inMemory(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `计划按日期隔离查询`() = runBlocking {
        db.planDao().insert(PlanEntity(title = "今天的事", date = "2026-12-28"))
        db.planDao().insert(PlanEntity(title = "明天的事", date = "2026-12-29"))
        val today = db.planDao().observeByDate("2026-12-28").first()
        assertEquals(listOf("今天的事"), today.map { it.title })
    }

    @Test
    fun `顺延只影响未完成事项并返回条数`() = runBlocking {
        db.planDao().insert(PlanEntity(title = "未完成A", date = "2026-12-28"))
        db.planDao().insert(PlanEntity(title = "未完成B", date = "2026-12-28"))
        db.planDao().insert(PlanEntity(title = "已完成", date = "2026-12-28", done = true, doneAt = 1))
        val moved = db.planDao().postponeUnfinished("2026-12-28", "2026-12-29")
        assertEquals(2, moved)
        val today = db.planDao().observeByDate("2026-12-28").first()
        assertEquals(listOf("已完成"), today.map { it.title })
        val tomorrow = db.planDao().observeByDate("2026-12-29").first()
        assertEquals(setOf("未完成A", "未完成B"), tomorrow.map { it.title }.toSet())
    }

    @Test
    fun `备忘按置顶和时间排序`() = runBlocking {
        db.memoDao().insert(MemoEntity(text = "旧", createdAt = 100, updatedAt = 100))
        db.memoDao().insert(MemoEntity(text = "新", createdAt = 200, updatedAt = 200))
        db.memoDao().insert(MemoEntity(text = "置顶但旧", createdAt = 50, updatedAt = 50, pinned = true))
        val list = db.memoDao().observeAll().first()
        assertEquals(listOf("置顶但旧", "新", "旧"), list.map { it.text })
    }

    @Test
    fun `命中记录支持今日计数与最新一条`() = runBlocking {
        val dayStart = 1_000_000L
        db.hitRecordDao().insert(HitRecordEntity(sourceTitle = "昨天", matchedKeyword = "A", happenedAt = dayStart - 1))
        db.hitRecordDao().insert(HitRecordEntity(sourceTitle = "今天1", matchedKeyword = "A", happenedAt = dayStart + 10))
        db.hitRecordDao().insert(HitRecordEntity(sourceTitle = "今天2", matchedKeyword = "B", happenedAt = dayStart + 20))
        assertEquals(2, db.hitRecordDao().observeCountSince(dayStart).first())
        assertEquals("今天2", db.hitRecordDao().observeLatestHit().first()?.sourceTitle)
        db.hitRecordDao().deleteAll()
        assertNull(db.hitRecordDao().observeLatestHit().first())
    }

    @Test
    fun `覆盖恢复先清空再插入`() = runBlocking {
        val repo = DataRepository(db)
        db.planDao().insert(PlanEntity(title = "旧计划", date = "2026-12-28"))
        db.memoDao().insert(MemoEntity(text = "旧备忘"))
        val snapshot = DataSnapshot(
            plans = listOf(PlanEntity(id = 9, title = "恢复的计划", date = "2026-12-30")),
            memos = listOf(MemoEntity(id = 8, text = "恢复的备忘")),
            whitelist = listOf(WhitelistEntryEntity(id = 7, keyword = "老妈")),
            hits = listOf(HitRecordEntity(id = 6, sourceTitle = "老妈", matchedKeyword = "老妈"))
        )
        repo.replaceAll(snapshot)
        val after = repo.snapshot()
        assertEquals(listOf("恢复的计划"), after.plans.map { it.title })
        assertEquals(listOf("恢复的备忘"), after.memos.map { it.text })
        assertEquals(1, after.whitelist.size)
        assertEquals(1, after.hits.size)
        assertTrue(after.plans.none { it.title == "旧计划" })
    }

    @Test
    fun `清空全部数据`() = runBlocking {
        val repo = DataRepository(db)
        db.planDao().insert(PlanEntity(title = "P", date = "2026-12-28"))
        db.memoDao().insert(MemoEntity(text = "M"))
        db.whitelistDao().insert(WhitelistEntryEntity(keyword = "W"))
        db.hitRecordDao().insert(HitRecordEntity(sourceTitle = "H", matchedKeyword = "W"))
        repo.clearAll()
        val after = repo.snapshot()
        assertTrue(after.plans.isEmpty() && after.memos.isEmpty() && after.whitelist.isEmpty() && after.hits.isEmpty())
    }
}
