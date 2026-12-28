package com.personal.workbench.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

interface PlanStore {
    fun observe(date: String): Flow<List<PlanEntity>>
    fun observeAll(): Flow<List<PlanEntity>>
    suspend fun save(plan: PlanEntity): Long
    suspend fun reinsert(plan: PlanEntity): Long
    suspend fun delete(plan: PlanEntity)
    suspend fun setDone(plan: PlanEntity, done: Boolean)
    suspend fun postponeUnfinished(fromDate: String, toDate: String): Int
}

class PlanRepository(private val dao: PlanDao) : PlanStore {
    override fun observe(date: String): Flow<List<PlanEntity>> = dao.observeByDate(date)
    override fun observeAll(): Flow<List<PlanEntity>> = dao.observeAll()
    override suspend fun save(plan: PlanEntity): Long =
        if (plan.id == 0L) dao.insert(plan) else { dao.update(plan); plan.id }
    override suspend fun reinsert(plan: PlanEntity): Long = dao.insert(plan)
    override suspend fun delete(plan: PlanEntity) = dao.delete(plan)
    override suspend fun setDone(plan: PlanEntity, done: Boolean) {
        dao.update(plan.copy(done = done, doneAt = if (done) System.currentTimeMillis() else null))
    }
    override suspend fun postponeUnfinished(fromDate: String, toDate: String): Int =
        dao.postponeUnfinished(fromDate, toDate)
}

interface MemoStore {
    fun observeAll(): Flow<List<MemoEntity>>
    suspend fun add(text: String): Long
    suspend fun save(memo: MemoEntity): Long
    suspend fun reinsert(memo: MemoEntity): Long
    suspend fun setPinned(memo: MemoEntity, pinned: Boolean)
    suspend fun delete(memo: MemoEntity)
}

class MemoRepository(private val dao: MemoDao) : MemoStore {
    override fun observeAll(): Flow<List<MemoEntity>> = dao.observeAll()
    override suspend fun add(text: String): Long = dao.insert(MemoEntity(text = text.trim()))
    override suspend fun save(memo: MemoEntity): Long =
        dao.insert(if (memo.id == 0L) memo else memo.copy(updatedAt = System.currentTimeMillis()))
    override suspend fun reinsert(memo: MemoEntity): Long = dao.insert(memo)
    override suspend fun setPinned(memo: MemoEntity, pinned: Boolean) = dao.update(memo.copy(pinned = pinned))
    override suspend fun delete(memo: MemoEntity) = dao.delete(memo)
}

interface ReminderStore {
    val settings: Flow<AppSettings>
    fun observeWhitelist(): Flow<List<WhitelistEntryEntity>>
    fun observeHits(): Flow<List<HitRecordEntity>>
    fun observeTodayHits(dayStartMillis: Long): Flow<Int>
    fun observeLatestHit(): Flow<HitRecordEntity?>
    suspend fun addWhitelist(keyword: String, type: String): Long
    suspend fun setEntryEnabled(entry: WhitelistEntryEntity, enabled: Boolean)
    suspend fun deleteEntry(entry: WhitelistEntryEntity)
    suspend fun clearHits()
    suspend fun setReminderEnabled(value: Boolean)
    suspend fun setPattern(id: String, custom: String)
    suspend fun recordHit(sourceTitle: String, keyword: String): Long
}

class ReminderRepository(
    private val whitelistDao: WhitelistDao,
    private val hitDao: HitRecordDao,
    private val settingsStore: SettingsStore
) : ReminderStore {
    override val settings: Flow<AppSettings> = settingsStore.settings
    override fun observeWhitelist(): Flow<List<WhitelistEntryEntity>> = whitelistDao.observeAll()
    override fun observeHits(): Flow<List<HitRecordEntity>> = hitDao.observeRecent()
    override fun observeTodayHits(dayStartMillis: Long): Flow<Int> = hitDao.observeCountSince(dayStartMillis)
    override fun observeLatestHit(): Flow<HitRecordEntity?> = hitDao.observeLatestHit()
    override suspend fun addWhitelist(keyword: String, type: String): Long =
        whitelistDao.insert(WhitelistEntryEntity(keyword = keyword.trim(), type = type))
    override suspend fun setEntryEnabled(entry: WhitelistEntryEntity, enabled: Boolean) =
        whitelistDao.update(entry.copy(enabled = enabled))
    override suspend fun deleteEntry(entry: WhitelistEntryEntity) = whitelistDao.delete(entry)
    override suspend fun clearHits() = hitDao.deleteAll()
    override suspend fun setReminderEnabled(value: Boolean) = settingsStore.setReminderEnabled(value)
    override suspend fun setPattern(id: String, custom: String) = settingsStore.setPattern(id, custom)
    override suspend fun recordHit(sourceTitle: String, keyword: String): Long =
        hitDao.insert(HitRecordEntity(sourceTitle = sourceTitle, matchedKeyword = keyword))
}

data class DataSnapshot(
    val plans: List<PlanEntity> = emptyList(),
    val memos: List<MemoEntity> = emptyList(),
    val whitelist: List<WhitelistEntryEntity> = emptyList(),
    val hits: List<HitRecordEntity> = emptyList()
)

/** 备份/恢复/清空的事务入口 */
class DataRepository(private val db: AppDatabase) {
    suspend fun snapshot(): DataSnapshot = DataSnapshot(
        plans = db.planDao().getAll(),
        memos = db.memoDao().getAll(),
        whitelist = db.whitelistDao().getAll(),
        hits = db.hitRecordDao().getAll()
    )

    suspend fun replaceAll(snapshot: DataSnapshot) {
        db.withTransaction {
            db.planDao().deleteAll()
            db.memoDao().deleteAll()
            db.whitelistDao().deleteAll()
            db.hitRecordDao().deleteAll()
            db.planDao().insertAll(snapshot.plans)
            db.memoDao().insertAll(snapshot.memos)
            db.whitelistDao().insertAll(snapshot.whitelist)
            db.hitRecordDao().insertAll(snapshot.hits)
        }
    }

    suspend fun clearAll() {
        db.planDao().deleteAll()
        db.memoDao().deleteAll()
        db.whitelistDao().deleteAll()
        db.hitRecordDao().deleteAll()
    }
}
