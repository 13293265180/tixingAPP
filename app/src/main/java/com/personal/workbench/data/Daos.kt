package com.personal.workbench.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE date = :date")
    fun observeByDate(date: String): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans")
    fun observeAll(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans")
    suspend fun getAll(): List<PlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: PlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(plans: List<PlanEntity>)

    @Update
    suspend fun update(plan: PlanEntity)

    @Delete
    suspend fun delete(plan: PlanEntity)

    @Query("UPDATE plans SET date = :toDate WHERE date = :fromDate AND done = 0")
    suspend fun postponeUnfinished(fromDate: String, toDate: String): Int

    @Query("DELETE FROM plans")
    suspend fun deleteAll()
}

@Dao
interface MemoDao {
    @Query("SELECT * FROM memos ORDER BY pinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<MemoEntity>>

    @Query("SELECT * FROM memos")
    suspend fun getAll(): List<MemoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memo: MemoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(memos: List<MemoEntity>)

    @Update
    suspend fun update(memo: MemoEntity)

    @Delete
    suspend fun delete(memo: MemoEntity)

    @Query("DELETE FROM memos")
    suspend fun deleteAll()
}

@Dao
interface WhitelistDao {
    @Query("SELECT * FROM whitelist ORDER BY id ASC")
    fun observeAll(): Flow<List<WhitelistEntryEntity>>

    @Query("SELECT * FROM whitelist")
    suspend fun getAll(): List<WhitelistEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WhitelistEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WhitelistEntryEntity>)

    @Update
    suspend fun update(entry: WhitelistEntryEntity)

    @Delete
    suspend fun delete(entry: WhitelistEntryEntity)

    @Query("DELETE FROM whitelist")
    suspend fun deleteAll()
}

@Dao
interface HitRecordDao {
    @Query("SELECT * FROM hit_records ORDER BY happenedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<HitRecordEntity>>

    @Query("SELECT COUNT(*) FROM hit_records WHERE happenedAt >= :dayStartMillis")
    fun observeCountSince(dayStartMillis: Long): Flow<Int>

    @Query("SELECT * FROM hit_records ORDER BY happenedAt DESC LIMIT 1")
    fun observeLatestHit(): Flow<HitRecordEntity?>

    @Query("SELECT * FROM hit_records")
    suspend fun getAll(): List<HitRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: HitRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<HitRecordEntity>)

    @Query("DELETE FROM hit_records")
    suspend fun deleteAll()
}
