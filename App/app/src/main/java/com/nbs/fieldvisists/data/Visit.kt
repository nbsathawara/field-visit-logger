package com.nbs.fieldvisists.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class SyncStatus {
    PENDING,
    SYNCING,
    SYNCED,
    FAILED
}

@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val shopName: String,
    val outcome: String,
    val notes: String,
    val photoUri: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING.name,
    val lastSyncAttempt: Long? = null,
    val syncErrorMessage: String? = null
) {
    fun toDomain(): Visit {
        return Visit(
            id = id,
            shopName = shopName,
            outcome = outcome,
            notes = notes,
            photoUri = photoUri,
            timestamp = timestamp,
            syncStatus = try { SyncStatus.valueOf(syncStatus) } catch (e: Exception) { SyncStatus.PENDING },
            lastSyncAttempt = lastSyncAttempt,
            syncErrorMessage = syncErrorMessage
        )
    }

    companion object {
        fun fromDomain(visit: Visit): VisitEntity {
            return VisitEntity(
                id = visit.id,
                shopName = visit.shopName,
                outcome = visit.outcome,
                notes = visit.notes,
                photoUri = visit.photoUri,
                timestamp = visit.timestamp,
                syncStatus = visit.syncStatus.name,
                lastSyncAttempt = visit.lastSyncAttempt,
                syncErrorMessage = visit.syncErrorMessage
            )
        }
    }
}

data class Visit(
    val id: String = UUID.randomUUID().toString(),
    val shopName: String,
    val outcome: String,
    val notes: String,
    val photoUri: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val lastSyncAttempt: Long? = null,
    val syncErrorMessage: String? = null
)
