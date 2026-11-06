package com.spendly.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spendly.app.ui.home.HomeScreen
import com.spendly.app.ui.login.LoginScreen
import com.spendly.app.ui.register.RegisterScreen

@Composable
fun AppRoot(modifier: Modifier = Modifier, appViewModel: AppViewModel = viewModel()) {
    val sessionState by appViewModel.session.collectAsState()
    var showRegister by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        when (val state = sessionState) {
            SessionState.Loading ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))

            SessionState.LoggedOut ->
                if (showRegister) {
                    RegisterScreen(onGoToLogin = { showRegister = false })
                } else {
                    LoginScreen(onGoToRegister = { showRegister = true })
                }

            is SessionState.LoggedIn ->
                HomeScreen(name = state.session.name, onLogout = appViewModel::logout)
        }
    }
}