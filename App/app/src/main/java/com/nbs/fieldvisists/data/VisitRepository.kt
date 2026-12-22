package com.nbs.fieldvisists.data

import android.content.Context
import android.net.Uri
import com.nbs.fieldvisists.sync.FakeSyncApi
import com.nbs.fieldvisists.sync.NetworkMode
import com.nbs.fieldvisists.util.ImageStorageHelper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID

data class SyncSummary(
    val totalAttempted: Int = 0,
    val totalSuccess: Int = 0,
    val totalFailed: Int = 0
)

interface VisitRepository {
    val todayVisits: Flow<List<Visit>>
    val allVisits: Flow<List<Visit>>
    val networkMode: StateFlow<NetworkMode>
    fun setNetworkMode(mode: NetworkMode)
    suspend fun logVisit(shopName: String, outcome: String, notes: String, photoUri: String? = null): Visit
    suspend fun syncPendingVisits(): SyncSummary
    suspend fun retryVisit(visitId: String): Boolean
}

class VisitRepositoryImpl(
    private val visitDao: VisitDao,
    private val api: FakeSyncApi,
    private val context: Context? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : VisitRepository {

    override val networkMode: StateFlow<NetworkMode> = api.networkMode

    override fun setNetworkMode(mode: NetworkMode) {
        api.setNetworkMode(mode)
    }

    private fun getStartOfDayTimestamp(): Long {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    override val todayVisits: Flow<List<Visit>> =
        visitDao.getTodayVisits(getStartOfDayTimestamp()).map { list ->
            list.map { it.toDomain() }
        }

    override val allVisits: Flow<List<Visit>> =
        visitDao.getAllVisits().map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun logVisit(
        shopName: String,
        outcome: String,
        notes: String,
        photoUri: String?
    ): Visit = withContext(ioDispatcher) {
        // If a temporary content URI was passed, copy file to app's internal storage
        val persistentPhotoPath = if (!photoUri.isNullOrBlank() && context != null && photoUri.startsWith("content://")) {
            ImageStorageHelper.saveImageToInternalStorage(context, Uri.parse(photoUri)) ?: photoUri
        } else {
            photoUri
        }

        val visit = Visit(
            id = UUID.randomUUID().toString(),
            shopName = shopName.trim(),
            outcome = outcome,
            notes = notes.trim(),
            photoUri = persistentPhotoPath,
            timestamp = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING,
            lastSyncAttempt = null,
            syncErrorMessage = null
        )

        // Save locally first (zero data loss requirement)
        visitDao.insertVisit(VisitEntity.fromDomain(visit))

        // Attempt immediate sync
        syncVisitInternal(visit)

        // Return current state from DB
        visitDao.getVisitById(visit.id)?.toDomain() ?: visit
    }

    override suspend fun syncPendingVisits(): SyncSummary = withContext(ioDispatcher) {
        val pendingVisits = visitDao.getUnsyncedVisits()
        var successCount = 0
        var failCount = 0

        for (entity in pendingVisits) {
            val visit = entity.toDomain()
            val success = syncVisitInternal(visit)
            if (success) {
                successCount++
            } else {
                failCount++
            }
        }

        SyncSummary(
            totalAttempted = pendingVisits.size,
            totalSuccess = successCount,
            totalFailed = failCount
        )
    }

    override suspend fun retryVisit(visitId: String): Boolean = withContext(ioDispatcher) {
        val entity = visitDao.getVisitById(visitId) ?: return@withContext false
        syncVisitInternal(entity.toDomain())
    }

    private suspend fun syncVisitInternal(visit: Visit): Boolean {
        val now = System.currentTimeMillis()
        visitDao.updateSyncStatus(
            id = visit.id,
            status = SyncStatus.SYNCING.name,
            timestamp = now,
            errorMessage = null
        )

        return try {
            val success = api.syncVisit(visit)
            if (success) {
                visitDao.updateSyncStatus(
                    id = visit.id,
                    status = SyncStatus.SYNCED.name,
                    timestamp = System.currentTimeMillis(),
                    errorMessage = null
                )
                true
            } else {
                visitDao.updateSyncStatus(
                    id = visit.id,
                    status = SyncStatus.FAILED.name,
                    timestamp = System.currentTimeMillis(),
                    errorMessage = "Sync failed"
                )
                false
            }
        } catch (e: Exception) {
            visitDao.updateSyncStatus(
                id = visit.id,
                status = SyncStatus.FAILED.name,
                timestamp = System.currentTimeMillis(),
                errorMessage = e.message ?: "Network error"
            )
            false
        }
    }
}
