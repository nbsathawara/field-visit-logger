package com.nbs.fieldvisists.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VisitDao {
    @Query("SELECT * FROM visits ORDER BY timestamp DESC")
    fun getAllVisits(): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits WHERE timestamp >= :startOfDayTimestamp ORDER BY timestamp DESC")
    fun getTodayVisits(startOfDayTimestamp: Long): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits WHERE id = :id LIMIT 1")
    suspend fun getVisitById(id: String): VisitEntity?

    @Query("SELECT * FROM visits WHERE syncStatus IN ('PENDING', 'FAILED') ORDER BY timestamp ASC")
    suspend fun getUnsyncedVisits(): List<VisitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisit(visit: VisitEntity)

    @Update
    suspend fun updateVisit(visit: VisitEntity)

    @Query("UPDATE visits SET syncStatus = :status, lastSyncAttempt = :timestamp, syncErrorMessage = :errorMessage WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: String, timestamp: Long?, errorMessage: String?)

    @Query("DELETE FROM visits")
    suspend fun deleteAllVisits()
}
