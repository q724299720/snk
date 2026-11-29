package com.snk.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedFoodRecordDao {
    @Query("SELECT * FROM cached_food_records WHERE user_id = :userId ORDER BY record_time DESC, id DESC")
    fun observeByUser(userId: Long): Flow<List<CachedFoodRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<CachedFoodRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: CachedFoodRecordEntity)

    @Query("DELETE FROM cached_food_records WHERE id = :recordId")
    suspend fun deleteById(recordId: Long)

    @Query("DELETE FROM cached_food_records WHERE id IN (:recordIds)")
    suspend fun deleteByIds(recordIds: List<Long>)

    @Query("DELETE FROM cached_food_records WHERE user_id = :userId")
    suspend fun deleteAllForUser(userId: Long)

    @Transaction
    suspend fun replaceAllForUser(userId: Long, records: List<CachedFoodRecordEntity>) {
        deleteAllForUser(userId)
        if (records.isNotEmpty()) {
            upsertAll(records)
        }
    }
}
