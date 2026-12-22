package com.nbs.fieldvisists.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nbs.fieldvisists.data.SyncStatus
import com.nbs.fieldvisists.data.Visit
import com.nbs.fieldvisists.data.VisitRepository
import com.nbs.fieldvisists.sync.NetworkMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VisitsViewModel(
    private val repository: VisitRepository
) : ViewModel() {

    val todayVisits: StateFlow<List<Visit>> = repository.todayVisits.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val networkMode: StateFlow<NetworkMode> = repository.networkMode

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun setNetworkMode(mode: NetworkMode) {
        repository.setNetworkMode(mode)
        if (mode == NetworkMode.ONLINE || mode == NetworkMode.INTERMITTENT) {
            syncPendingVisits()
        }
    }

    fun logVisit(
        shopName: String,
        outcome: String,
        notes: String,
        photoUri: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val visit = repository.logVisit(
                shopName = shopName,
                outcome = outcome,
                notes = notes,
                photoUri = photoUri
            )
            _isSyncing.value = false

            if (visit.syncStatus == SyncStatus.SYNCED) {
                _syncMessage.value = "Visit logged & synced successfully!"
            } else {
                _syncMessage.value = "Visit saved locally! Will sync when online."
            }
            onSuccess()
        }
    }

    fun syncPendingVisits() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncPendingVisits()
            _isSyncing.value = false

            if (result.totalAttempted == 0) {
                _syncMessage.value = "All visits are already up to date!"
            } else if (result.totalFailed == 0) {
                _syncMessage.value = "Successfully synced ${result.totalSuccess} visit(s)!"
            } else {
                _syncMessage.value = "Synced ${result.totalSuccess}, failed ${result.totalFailed}. Tap retry to try again."
            }
        }
    }

    fun retryVisit(visitId: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            val success = repository.retryVisit(visitId)
            _isSyncing.value = false

            if (success) {
                _syncMessage.value = "Visit synced successfully!"
            } else {
                _syncMessage.value = "Retry failed. Check network connection."
            }
        }
    }

    class Factory(private val repository: VisitRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(VisitsViewModel::class.java)) {
                return VisitsViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
