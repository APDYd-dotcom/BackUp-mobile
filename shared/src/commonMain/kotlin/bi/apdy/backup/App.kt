package bi.apdy.backup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.VaultApiClient
import bi.apdy.backup.data.repository.AuthRepository
import bi.apdy.backup.data.repository.VaultRepository
import bi.apdy.backup.ui.AccountDetailScreen
import bi.apdy.backup.ui.AddAccountScreen
import bi.apdy.backup.ui.ProfileScreen
import bi.apdy.backup.ui.SignInScreen
import bi.apdy.backup.ui.VaultDashboardScreen
import bi.apdy.backup.viewmodel.AuthUiState
import bi.apdy.backup.viewmodel.AuthViewModel
import bi.apdy.backup.viewmodel.VaultViewModel

@Composable
fun App() {
    val apiClient = remember { VaultApiClient() }
    val authRepository = remember { AuthRepository(apiClient) }
    val vaultRepository = remember { VaultRepository(apiClient) }

    val authViewModel = remember { AuthViewModel(authRepository) }
    val vaultViewModel = remember { VaultViewModel(vaultRepository) }

    val authState by authViewModel.uiState.collectAsState()
    var currentTab by remember { mutableStateOf("vault") }
    var currentScreen by remember { mutableStateOf("main") }
    var selectedAccount by remember { mutableStateOf<AccountEntry?>(null) }

    MaterialTheme {
        if (authState is AuthUiState.LoggedIn) {
            when (currentScreen) {
                "add" -> {
                    AddAccountScreen(vaultViewModel = vaultViewModel) {
                        currentScreen = "main"
                    }
                }
                "detail" -> {
                    selectedAccount?.let { account ->
                        AccountDetailScreen(
                            account = account,
                            vaultViewModel = vaultViewModel,
                            onBack = { currentScreen = "main" }
                        )
                    } ?: run {
                        currentScreen = "main"
                    }
                }
                else -> {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = currentTab == "vault",
                                    onClick = { currentTab = "vault" },
                                    icon = { Text("🔒") },
                                    label = { Text("Vault") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == "security",
                                    onClick = { currentTab = "security" },
                                    icon = { Text("🛡️") },
                                    label = { Text("Security") }
                                )
                            }
                        }
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding)) {
                            if (currentTab == "vault") {
                                VaultDashboardScreen(
                                    vaultViewModel = vaultViewModel,
                                    authViewModel = authViewModel,
                                    onAddAccount = { currentScreen = "add" },
                                    onAccountClick = { account ->
                                        selectedAccount = account
                                        currentScreen = "detail"
                                    }
                                )
                            } else {
                                ProfileScreen(authViewModel = authViewModel)
                            }
                        }
                    }
                }
            }
        } else {
            SignInScreen(authViewModel = authViewModel)
        }
    }
}
