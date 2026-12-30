package com.v2ray.ang.ui.mobile.main.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val selectedServer by mainViewModel.selectedServer.collectAsStateWithLifecycle()
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val isDarkTheme = LocalDarkTheme.current

    var showServerList by rememberSaveable { mutableStateOf(false) }
    val groupId = uiState.groups.firstOrNull()?.id ?: AppConfig.DEFAULT_NODE_SUBSCRIPTION_ID

    BackHandler(enabled = showServerList) {
        showServerList = false
    }

    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
        topBar = {
            MainTopBar(
                isLoading = isLoading,
                showServerList = showServerList,
                isUpdatingSubscription = uiState.isUpdatingSubscription,
                isTestingGemini = uiState.isTestingGemini,
                onOpenServerList = { showServerList = true },
                onCloseServerList = { showServerList = false },
                onTestGemini = { onAction(MainAction.TestGeminiServers) },
                onRefreshSubscription = { onAction(MainAction.UpdateSubscriptions) },
                onOpenSettings = { onNavigate(MainDestination.Settings) },
            )
        },
        floatingActionButton = {},
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showServerList) {
                GroupPagerPage(
                    groupId = groupId,
                    mainViewModel = mainViewModel,
                    selectedGuid = selectedGuid,
                    locateTarget = uiState.locateTarget,
                    doubleColumnDisplay = doubleColumnDisplay,
                    isUpdatingSubscription = uiState.isUpdatingSubscription,
                    onRefreshSubscription = { onAction(MainAction.UpdateSubscriptions) },
                    onSelectServer = { guid ->
                        onAction(MainAction.SelectServer(guid))
                        showServerList = false
                    },
                    contentPadding = PaddingValues(vertical = 4.dp)
                )
            } else {
                MainConnectPanel(
                    status = uiState.status,
                    displayText = displayText,
                    isRunning = isRunning,
                    isConnecting = uiState.isConnecting,
                    isTesting = uiState.isTesting,
                    isDarkTheme = isDarkTheme,
                    selectedServer = selectedServer,
                    isUpdatingSubscription = uiState.isUpdatingSubscription,
                    backgroundWorkerEnabled = uiState.backgroundWorkerEnabled,
                    onToggleBackgroundWorker = { enabled ->
                        onAction(MainAction.SetBackgroundWorkerEnabled(enabled))
                    },
                    onToggleService = { onAction(MainAction.ToggleService) },
                    onTestCurrentServer = { onAction(MainAction.TestCurrentServer) },
                    onOpenServers = { showServerList = true },
                )
            }
        }
    }
}
