package com.personal.workbench.testutil

import com.personal.workbench.data.AppSettings
import com.personal.workbench.data.HitRecordEntity
import com.personal.workbench.data.MemoEntity
import com.personal.workbench.data.MemoStore
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.data.PlanStore
import com.personal.workbench.data.ReminderStore
import com.personal.workbench.data.WhitelistEntryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakePlanStore : PlanStore {
    val all = MutableStateFlow<List<PlanEntity>>(emptyList())
    private var nextId = 1L

    override fun observe(date: String): Flow<List<PlanEntity>> = all.map { it.filter { p -> p.date == date } }
    override fun observeAll(): Flow<List<PlanEntity>> = all

    override suspend fun save(plan: PlanEntity): Long {
        if (plan.id == 0L) {
            val created = plan.copy(id = nextId++)
            all.update { it + created }
            return created.id
        }
        all.update { list -> list.map { if (it.id == plan.id) plan else it } }
        return plan.id
    }

    override suspend fun reinsert(plan: PlanEntity): Long {
        all.update { it + plan }
        return plan.id
    }

    override suspend fun delete(plan: PlanEntity) {
        all.update { it.filter { p -> p.id != plan.id } }
    }

    override suspend fun setDone(plan: PlanEntity, done: Boolean) {
        all.update { list ->
            list.map {
                if (it.id == plan.id) it.copy(done = done, doneAt = if (done) System.currentTimeMillis() else null) else it
            }
        }
    }

    override suspend fun postponeUnfinished(fromDate: String, toDate: String): Int {
        var moved = 0
        all.update { list ->
            list.map {
                if (it.date == fromDate && !it.done) {
                    moved++
                    it.copy(date = toDate)
                } else it
            }
        }
        return moved
    }
}

class FakeMemoStore : MemoStore {
    val all = MutableStateFlow<List<MemoEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<MemoEntity>> = all.map { list ->
        list.sortedWith(compareByDescending<MemoEntity> { it.pinned }.thenByDescending { it.createdAt })
    }

    override suspend fun add(text: String): Long {
        val id = nextId++
        // 递增时间戳，避免同一毫秒创建导致排序不稳定
        val memo = MemoEntity(id = id, text = text.trim(), createdAt = 1_000_000L + id, updatedAt = 1_000_000L + id)
        all.update { it + memo }
        return memo.id
    }

    override suspend fun save(memo: MemoEntity): Long {
        if (memo.id == 0L) {
            val created = memo.copy(id = nextId++)
            all.update { it + created }
            return created.id
        }
        all.update { list -> list.map { if (it.id == memo.id) memo.copy(updatedAt = System.currentTimeMillis()) else it } }
        return memo.id
    }

    override suspend fun reinsert(memo: MemoEntity): Long {
        all.update { it + memo }
        return memo.id
    }

    override suspend fun setPinned(memo: MemoEntity, pinned: Boolean) {
        all.update { list -> list.map { if (it.id == memo.id) it.copy(pinned = pinned) else it } }
    }

    override suspend fun delete(memo: MemoEntity) {
        all.update { it.filter { m -> m.id != memo.id } }
    }
}

class FakeReminderStore : ReminderStore {
    val settingsFlow = MutableStateFlow(AppSettings())
    val whitelistFlow = MutableStateFlow<List<WhitelistEntryEntity>>(emptyList())
    val hitsFlow = MutableStateFlow<List<HitRecordEntity>>(emptyList())
    private var nextId = 1L

    override val settings: Flow<AppSettings> = settingsFlow
    override fun observeWhitelist(): Flow<List<WhitelistEntryEntity>> = whitelistFlow
    override fun observeHits(): Flow<List<HitRecordEntity>> = hitsFlow
    override fun observeTodayHits(dayStartMillis: Long): Flow<Int> = hitsFlow.map { it.count { h -> h.happenedAt >= dayStartMillis } }
    override fun observeLatestHit(): Flow<HitRecordEntity?> = hitsFlow.map { it.maxByOrNull { h -> h.happenedAt } }

    override suspend fun addWhitelist(keyword: String, type: String): Long {
        val entry = WhitelistEntryEntity(id = nextId++, keyword = keyword.trim(), type = type)
        whitelistFlow.update { it + entry }
        return entry.id
    }

    override suspend fun setEntryEnabled(entry: WhitelistEntryEntity, enabled: Boolean) {
        whitelistFlow.update { list -> list.map { if (it.id == entry.id) it.copy(enabled = enabled) else it } }
    }

    override suspend fun deleteEntry(entry: WhitelistEntryEntity) {
        whitelistFlow.update { it.filter { e -> e.id != entry.id } }
    }

    override suspend fun clearHits() { hitsFlow.value = emptyList() }
    override suspend fun setReminderEnabled(value: Boolean) { settingsFlow.update { it.copy(reminderEnabled = value) } }
    override suspend fun setPattern(id: String, custom: String) {
        settingsFlow.update { it.copy(patternId = id, customPattern = custom) }
    }
    override suspend fun recordHit(sourceTitle: String, keyword: String): Long {
        val hit = HitRecordEntity(id = nextId++, sourceTitle = sourceTitle, matchedKeyword = keyword)
        hitsFlow.update { it + hit }
        return hit.id
    }
}
