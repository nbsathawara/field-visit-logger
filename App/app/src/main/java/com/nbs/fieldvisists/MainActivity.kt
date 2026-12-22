package com.nbs.fieldvisists

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nbs.fieldvisists.data.FieldVisitsDatabase
import com.nbs.fieldvisists.data.VisitRepositoryImpl
import com.nbs.fieldvisists.sync.FakeSyncApiImpl
import com.nbs.fieldvisists.ui.LogVisitScreen
import com.nbs.fieldvisists.ui.SplashScreen
import com.nbs.fieldvisists.ui.TodayVisitsScreen
import com.nbs.fieldvisists.ui.VisitsViewModel
import com.nbs.fieldvisists.ui.theme.FieldVisistsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = FieldVisitsDatabase.getDatabase(applicationContext)
        val fakeApi = FakeSyncApiImpl()
        val repository = VisitRepositoryImpl(
            visitDao = database.visitDao(),
            api = fakeApi,
            context = applicationContext
        )
        val viewModelFactory = VisitsViewModel.Factory(repository)

        setContent {
            FieldVisistsTheme {
                FieldVisitsApp(viewModelFactory = viewModelFactory)
            }
        }
    }
}

@Composable
fun FieldVisitsApp(viewModelFactory: VisitsViewModel.Factory) {
    val navController = rememberNavController()
    val viewModel: VisitsViewModel = viewModel(factory = viewModelFactory)

    val visits by viewModel.todayVisits.collectAsState()
    val networkMode by viewModel.networkMode.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()

    NavHost(
        navController = navController,
        startDestination = "splash"
    ) {
        composable("splash") {
            SplashScreen(
                onSplashFinished = {
                    navController.navigate("today_visits") {
                        popUpTo("splash") { inclusive = true }
                    }
                }
            )
        }

        composable("today_visits") {
            TodayVisitsScreen(
                visits = visits,
                networkMode = networkMode,
                isSyncing = isSyncing,
                syncMessage = syncMessage,
                onClearSyncMessage = { viewModel.clearSyncMessage() },
                onNetworkModeChange = { mode -> viewModel.setNetworkMode(mode) },
                onSyncNowClick = { viewModel.syncPendingVisits() },
                onRetryVisitClick = { visitId -> viewModel.retryVisit(visitId) },
                onLogVisitClick = { navController.navigate("log_visit") }
            )
        }

        composable("log_visit") {
            LogVisitScreen(
                onBackClick = { navController.popBackStack() },
                onSaveVisit = { shopName, outcome, notes, photoUri ->
                    viewModel.logVisit(
                        shopName = shopName,
                        outcome = outcome,
                        notes = notes,
                        photoUri = photoUri,
                        onSuccess = { navController.popBackStack() }
                    )
                },
                isSyncing = isSyncing
            )
        }
    }
}
