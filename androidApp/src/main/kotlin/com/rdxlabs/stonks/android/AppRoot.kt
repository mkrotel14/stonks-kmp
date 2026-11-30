package com.rdxlabs.stonks.android

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rdxlabs.stonks.android.auth.model.AuthenticationAction
import com.rdxlabs.stonks.android.auth.model.AuthenticationRoute
import com.rdxlabs.stonks.android.auth.presentation.AuthenticationViewModel
import com.rdxlabs.stonks.android.auth.ui.LoginScreen
import com.rdxlabs.stonks.android.auth.ui.MfaScreen
import com.rdxlabs.stonks.android.auth.ui.OnboardingScreen
import com.rdxlabs.stonks.android.deployment.presentation.DeploymentViewModel
import com.rdxlabs.stonks.android.deployment.ui.ServerSelectionScreen
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.ui.HomeShellScreen
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

@Composable
fun AppRoot(container: AppContainer) {
    var deployment by remember { mutableStateOf<Deployment?>(null) }
    var autoEntered by remember { mutableStateOf(false) }
    val deploymentViewModel: DeploymentViewModel = viewModel(
        factory = viewModelFactory {
            initializer { DeploymentViewModel(container.deploymentRepository) }
        },
    )

    // Auto-enter the saved deployment once per launch: a session in the
    // keyring then restores straight into the app without showing the
    // server selection or login pages. Explicitly changing the server
    // (deployment -> null) stops auto-entry so the picker stays visible.
    if (deployment == null) {
        val deploymentState by deploymentViewModel.uiState.collectAsStateWithLifecycle()
        LaunchedEffect(deploymentState.savedDeployment) {
            if (!autoEntered && !deploymentState.isChecking) {
                val saved = deploymentState.savedDeployment
                if (saved != null) {
                    autoEntered = true
                    deployment = saved
                }
            }
        }
        ServerSelectionScreen(
            state = deploymentState,
            onAddressChanged = deploymentViewModel::onAddressChanged,
            onDiscover = { address ->
                deploymentViewModel.discover(address) { discovered -> deployment = discovered }
            },
            onUseSaved = { deploymentViewModel.useSaved { saved -> deployment = saved } },
        )
        return
    }

    val current = deployment ?: return
    val authViewModel: AuthenticationViewModel = viewModel(
        key = "auth-${current.url}",
        factory = viewModelFactory {
            initializer {
                AuthenticationViewModel(
                    deployment = current,
                    repository = container.authenticationRepository,
                )
            }
        },
    )
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    when (authState.route) {
        AuthenticationRoute.AUTHENTICATED -> HomeShellScreen(
            deployment = current,
            container = container,
            onLogout = { authViewModel.onAction(AuthenticationAction.Logout) },
        )
        AuthenticationRoute.MFA -> MfaScreen(authState, authViewModel::onAction)
        AuthenticationRoute.ONBOARDING -> OnboardingScreen(authState, authViewModel::onAction)
        AuthenticationRoute.RESTORING -> Surface {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        else -> LoginScreen(
            state = authState,
            onAction = authViewModel::onAction,
            onChangeServer = { deployment = null },
        )
    }
}
