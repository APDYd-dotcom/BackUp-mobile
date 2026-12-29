package bi.apdy.backup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.VaultViewModel

/** "Vault overview" (web Dashboard): the signed-in user's accounts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultDashboardScreen(vaultViewModel: VaultViewModel, user: User) {
    val state by vaultViewModel.uiState.collectAsState()
    val c = LocalPageColors.current

    PageBackground {
        PullToRefreshBox(
            isRefreshing = state.loading && state.accounts.isNotEmpty(),
            onRefresh = vaultViewModel::loadAccounts
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    PageHeader(
                        eyebrow = "Personal vault",
                        title = "Vault overview",
                        subtitle = "Your secured accounts, credentials, backup codes, and notes in one place."
                    ) {
                        if (!state.loading && state.error == null) {
                            Spacer(Modifier.height(16.dp))
                            CountChip(state.accounts.size, "Saved accounts", "In your vault")
                        }
                    }
                }

                if (state.accounts.isNotEmpty()) {
                    item { SearchField(state.query, vaultViewModel::search) }
                }

                state.error?.let { item { PageBanner(it) } }

                when {
                    state.loading && state.accounts.isEmpty() -> item { LoadingCard("Loading your secure vault...") }
                    state.error != null && state.accounts.isEmpty() -> item {
                        EmptyCard("Your vault could not be loaded", "Pull down to try again.")
                    }
                    state.accounts.isEmpty() -> item {
                        EmptyCard(
                            "Your vault is empty",
                            if (user.isAdmin) "Add an account to get started."
                            else "Contact your administrator to add your social media accounts and backup codes."
                        )
                    }
                    state.filtered.isEmpty() -> item {
                        EmptyCard("No matching accounts", "Try a different platform, username, or client name.", VaultIcons.Search)
                    }
                    else -> items(state.filtered, key = { it.id }) { account ->
                        AccountCard(account, user, vaultViewModel)
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

/** Count tile shown in page headers (`rounded-2xl border bg-white/80`). */
@Composable
fun CountChip(count: Int, title: String, subtitle: String, modifier: Modifier = Modifier) {
    val c = LocalPageColors.current
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (c.isDark) Tw.Slate950.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.8f))
            .border(1.dp, if (c.isDark) Tw.Slate700 else Tw.Indigo100, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Tw.Indigo500.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(count.toString(), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = c.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(subtitle, color = c.textSubtle, fontSize = 11.sp)
        }
    }
}

@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val c = LocalPageColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search platform, username, or client", color = Tw.Slate400, fontSize = 13.sp) },
        leadingIcon = { Icon(VaultIcons.Search, null, tint = Tw.Slate400, modifier = Modifier.size(18.dp)) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(VaultIcons.Close, "Clear search", tint = Tw.Slate400, modifier = Modifier.size(16.dp))
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        textStyle = TextStyle(color = c.text, fontSize = 14.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.card,
            unfocusedContainerColor = c.card,
            focusedBorderColor = Tw.Indigo500,
            unfocusedBorderColor = c.cardBorder,
            cursorColor = Tw.Indigo500
        )
    )
}
