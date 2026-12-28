package com.zhuliuyi.bililivego

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                            isBusy = state.isBusy,
                            errorMessage = state.errorMessage,
                            onClearError = vm::clearError,
                            onConnect = vm::connectServer,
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

                    AppScreen.Lives -> {
                        LivesScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            onRefresh = vm::refreshLives,
                            onSearchChange = vm::setSearchQuery,
                            onFilterChange = vm::setFilter,
                            onAddLive = vm::addLive,
                            onUpdateRoom = vm::updateRoom,
                            onToggleListening = vm::toggleListening,
                            onToggleRecord = vm::toggleDirectRecord,
                            onForceRefreshRoom = vm::forceRefreshRoom,
                            onDeleteRoom = vm::deleteRoom,
                            onSwitchServer = vm::switchServer,
                            onLogout = vm::logout,
                        )
                    }
                }
            }
        }
    }
}
