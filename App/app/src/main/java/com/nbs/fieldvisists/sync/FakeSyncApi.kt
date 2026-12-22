package com.nbs.fieldvisists.sync

import com.nbs.fieldvisists.data.Visit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

enum class NetworkMode(val label: String, val description: String) {
    ONLINE("Online", "100% Signal - Sync succeeds"),
    OFFLINE("Offline", "No Signal - Saves locally"),
    INTERMITTENT("Intermittent", "Weak Signal - 50% Failures"),
    FORCE_FAILURE("Server Error", "Server 503 - Requires retry")
}

interface FakeSyncApi {
    val networkMode: StateFlow<NetworkMode>
    fun setNetworkMode(mode: NetworkMode)
    suspend fun syncVisit(visit: Visit): Boolean
}

class FakeSyncApiImpl : FakeSyncApi {
    private val _networkMode = MutableStateFlow(NetworkMode.ONLINE)
    override val networkMode: StateFlow<NetworkMode> = _networkMode.asStateFlow()

    override fun setNetworkMode(mode: NetworkMode) {
        _networkMode.value = mode
    }

    override suspend fun syncVisit(visit: Visit): Boolean {
        // Simulate network latency
        delay(600.milliseconds)

        return when (_networkMode.value) {
            NetworkMode.ONLINE -> true
            NetworkMode.OFFLINE -> throw IOException("No network connection available")
            NetworkMode.INTERMITTENT -> {
                if (Random.nextBoolean()) {
                    true
                } else {
                    throw IOException("Network connection timed out")
                }
            }
            NetworkMode.FORCE_FAILURE -> throw IOException("HTTP 503 Service Unavailable")
        }
    }
}
