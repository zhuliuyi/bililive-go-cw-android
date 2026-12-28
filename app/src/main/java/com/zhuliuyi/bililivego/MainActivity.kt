package com.zhuliuyi.bililivego

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhuliuyi.bililivego.ui.AppScreen
import com.zhuliuyi.bililivego.ui.MainViewModel
import com.zhuliuyi.bililivego.ui.screens.ConnectScreen
import com.zhuliuyi.bililivego.ui.screens.LivesScreen
import com.zhuliuyi.bililivego.ui.screens.LoginScreen
import com.zhuliuyi.bililivego.ui.theme.BililiveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BililiveApp
        setContent {
            BililiveTheme {
                val vm: MainViewModel = viewModel(factory = MainViewModel.factory(app.repository))
                val state by vm.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val lifecycleOwner = LocalLifecycleOwner.current

                // 前台自动恢复 SSE 实时推送，后台自动断开以省电
                DisposableEffect(lifecycleOwner, vm) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> vm.onAppForeground()
                            Lifecycle.Event.ON_STOP -> vm.onAppBackground()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(vm) {
                    vm.toast.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                when (state.screen) {
                    AppScreen.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    AppScreen.Connect -> {
                        ConnectScreen(
                            initialUrl = state.serverUrl,
                            savedServers = state.savedServers,
                            isBusy = state.isBusy,
                            errorMessage = state.errorMessage,
                            onClearError = vm::clearError,
                            onConnect = vm::connectServer,
                            onRemoveServer = vm::removeSavedServer,
                        )
                    }

                    AppScreen.Login -> {
                        LoginScreen(
                            serverUrl = state.serverUrl,
                            initialUsername = state.username,
                            isBusy = state.isBusy,
                            errorMessage = state.errorMessage,
                            onClearError = vm::clearError,
                            onLogin = vm::login,
                            onSwitchServer = vm::switchServer,
                        )
                    }

                    AppScreen.Home -> {
                        LivesScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            onSelectTab = vm::selectTab,
                            onRefresh = vm::refreshLives,
                            onRefreshFiles = { vm.loadFiles() },
                            onOpenFolder = vm::openFolder,
                            onNavigateUpFolder = vm::navigateUpFolder,
                            onNavigateToFolder = vm::loadFiles,
                            onFilesSearchChange = vm::setFilesSearchQuery,
                            onToggleFileSelectionMode = vm::toggleFileSelectionMode,
                            onExitFileSelectionMode = vm::exitFileSelectionMode,
                            onToggleFileSelection = vm::toggleFileSelection,
                            onToggleSelectAllFiles = vm::toggleSelectAllFiles,
                            onRenameFile = vm::renameFileEntry,
                            onDeleteFile = vm::deleteFileEntry,
                            onBatchDeleteFiles = vm::batchDeleteSelectedFiles,
                            onRefreshSystemStatus = vm::loadSystemStatus,
                            onRetryFFmpeg = vm::retryFFmpeg,
                            onSearchChange = vm::setSearchQuery,
                            onFilterChange = vm::setFilter,
                            onAddLives = vm::addLives,
                            onUpdateRoom = vm::updateRoom,
                            onToggleListening = vm::toggleListening,
                            onToggleRecord = vm::toggleDirectRecord,
                            onForceRefreshRoom = vm::forceRefreshRoom,
                            onSwitchStream = vm::switchStream,
                            onDeleteRoom = vm::deleteRoom,
                            onOpenDetail = vm::openRoomDetail,
                            onCloseDetail = vm::closeRoomDetail,
                            onRefreshDetail = vm::refreshRoomDetail,
                            onQuickConnect = vm::connectServer,
                            onSwitchServer = vm::switchServer,
                            onChangePassword = vm::changePassword,
                            onLogout = vm::logout,
                        )
                    }
                }
            }
        }
    }
}
