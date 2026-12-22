package com.nbs.fieldvisists

import com.nbs.fieldvisists.data.SyncStatus
import com.nbs.fieldvisists.data.VisitDao
import com.nbs.fieldvisists.data.VisitEntity
import com.nbs.fieldvisists.data.VisitRepositoryImpl
import com.nbs.fieldvisists.sync.FakeSyncApiImpl
import com.nbs.fieldvisists.sync.NetworkMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeVisitDao : VisitDao {
    private val visitsMap = mutableMapOf<String, VisitEntity>()
    private val visitsFlow = MutableStateFlow<List<VisitEntity>>(emptyList())

    private fun emit() {
        visitsFlow.value = visitsMap.values.sortedByDescending { it.timestamp }
    }

    override fun getAllVisits(): Flow<List<VisitEntity>> = visitsFlow

    override fun getTodayVisits(startOfDayTimestamp: Long): Flow<List<VisitEntity>> {
        return visitsFlow.map { list ->
            list.filter { it.timestamp >= startOfDayTimestamp }
        }
    }

    override suspend fun getVisitById(id: String): VisitEntity? = visitsMap[id]

    override suspend fun getUnsyncedVisits(): List<VisitEntity> {
        return visitsMap.values.filter {
            it.syncStatus == SyncStatus.PENDING.name || it.syncStatus == SyncStatus.FAILED.name
        }
    }

    override suspend fun insertVisit(visit: VisitEntity) {
        visitsMap[visit.id] = visit
        emit()
    }

    override suspend fun updateVisit(visit: VisitEntity) {
        visitsMap[visit.id] = visit
        emit()
    }

    override suspend fun updateSyncStatus(
        id: String,
        status: String,
        timestamp: Long?,
        errorMessage: String?
    ) {
        val existing = visitsMap[id] ?: return
        visitsMap[id] = existing.copy(
            syncStatus = status,
            lastSyncAttempt = timestamp,
            syncErrorMessage = errorMessage
        )
        emit()
    }

    override suspend fun deleteAllVisits() {
        visitsMap.clear()
        emit()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class VisitSyncTest {

    private lateinit var fakeDao: FakeVisitDao
    private lateinit var fakeApi: FakeSyncApiImpl
    private lateinit var repository: VisitRepositoryImpl
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        fakeDao = FakeVisitDao()
        fakeApi = FakeSyncApiImpl()
        repository = VisitRepositoryImpl(
            visitDao = fakeDao,
            api = fakeApi,
            ioDispatcher = testDispatcher
        )
    }

    @Test
    fun testLogVisitWhenOnline_SavesLocallyAndSyncsSuccessfully() = runTest(testDispatcher) {
        fakeApi.setNetworkMode(NetworkMode.ONLINE)

        val visit = repository.logVisit(
            shopName = "Apex Groceries",
            outcome = "Sale Made",
            notes = "Ordered 10 boxes of detergent",
            photoUri = "content://media/external/images/1"
        )

        val savedVisits = repository.allVisits.first()
        assertEquals(1, savedVisits.size)
        val savedVisit = savedVisits.first()

        assertEquals("Apex Groceries", savedVisit.shopName)
        assertEquals("Sale Made", savedVisit.outcome)
        assertEquals(SyncStatus.SYNCED, savedVisit.syncStatus)
    }

    @Test
    fun testLogVisitWhenOffline_SavesLocallyAndMarksFailed() = runTest(testDispatcher) {
        fakeApi.setNetworkMode(NetworkMode.OFFLINE)

        val visit = repository.logVisit(
            shopName = "Corner Mart",
            outcome = "Follow-up Required",
            notes = "Owner unavailable, check back tomorrow"
        )

        val savedVisits = repository.allVisits.first()
        assertEquals(1, savedVisits.size)
        val savedVisit = savedVisits.first()

        assertEquals("Corner Mart", savedVisit.shopName)
        assertEquals(SyncStatus.FAILED, savedVisit.syncStatus)
        assertNotNull(savedVisit.syncErrorMessage)
        assertTrue(savedVisit.syncErrorMessage!!.contains("No network connection"))
    }

    @Test
    fun testRetryVisitWhenNetworkRecovers_SyncsPendingAndFailedVisits() = runTest(testDispatcher) {
        // Step 1: Log 2 visits while offline
        fakeApi.setNetworkMode(NetworkMode.OFFLINE)

        repository.logVisit("Shop 1", "Closed", "Door locked")
        repository.logVisit("Shop 2", "No Interest", "Competitor contract active")

        val offlineVisits = repository.allVisits.first()
        assertEquals(2, offlineVisits.size)
        assertTrue(offlineVisits.all { it.syncStatus == SyncStatus.FAILED })

        // Step 2: Network recovers
        fakeApi.setNetworkMode(NetworkMode.ONLINE)

        // Step 3: Trigger sync
        val syncSummary = repository.syncPendingVisits()

        assertEquals(2, syncSummary.totalAttempted)
        assertEquals(2, syncSummary.totalSuccess)
        assertEquals(0, syncSummary.totalFailed)

        val syncedVisits = repository.allVisits.first()
        assertTrue(syncedVisits.all { it.syncStatus == SyncStatus.SYNCED })
    }
}
