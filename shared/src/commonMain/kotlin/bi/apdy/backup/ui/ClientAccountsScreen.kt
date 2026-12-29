package bi.apdy.backup.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.viewmodel.VaultViewModel

/** Admin view of one client's accounts (web ClientAccountView). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientAccountsScreen(client: User, viewer: User, vaultViewModel: VaultViewModel) {
    val state by vaultViewModel.uiState.collectAsState()
    val c = LocalPageColors.current
    var showForm by remember { mutableStateOf(false) }

    PageBackground {
        PullToRefreshBox(isRefreshing = state.loading && state.accounts.isNotEmpty(), onRefresh = vaultViewModel::loadAccounts) {
            LazyColumn(
                Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    PageHeader(
                        eyebrow = "Client vault",
                        title = client.name.ifBlank { "Client" },
                        subtitle = client.email
                    ) {
                        Spacer(Modifier.height(16.dp))
                        if (!state.loading) {
                            CountChip(state.accounts.size, "Saved accounts", "For this client", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(12.dp))
                        }
                        SolidButton(
                            if (showForm) "Close" else "Add account",
                            onClick = { showForm = !showForm },
                            icon = if (showForm) VaultIcons.Close else VaultIcons.Plus,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (showForm) {
                    item {
                        AddAccountForm(
                            vaultViewModel,
                            title = "Add new account",
                            subtitle = "Store a credential in ${client.name.ifBlank { "this client" }}'s vault.",
                            onSaved = { showForm = false }
                        )
                    }
                }
                item {
                    Text("Saved accounts", color = c.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                state.error?.let { item { PageBanner(it) } }
                when {
                    state.loading && state.accounts.isEmpty() -> item { LoadingCard("Loading accounts...") }
                    state.error != null && state.accounts.isEmpty() -> item {
                        EmptyCard("Accounts could not be loaded", "Pull down to try again.")
                    }
                    state.accounts.isEmpty() -> item {
                        EmptyCard("No accounts yet", "Add this client's first account to get started.")
                    }
                    else -> items(state.accounts, key = { it.id }) { account ->
                        AccountCard(account, viewer, vaultViewModel)
                    }
                }
            }
        }
    }
}
