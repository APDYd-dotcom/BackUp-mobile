package bi.apdy.backup.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.viewmodel.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    account: AccountEntry,
    vaultViewModel: VaultViewModel,
    onBack: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(account.platform) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "Platform: ${account.platform}", style = MaterialTheme.typography.titleLarge)
            Text(text = "Username: ${account.username}", style = MaterialTheme.typography.bodyLarge)

            if (!account.clientLabel.isNullOrBlank()) {
                Text(text = "Client Label: ${account.clientLabel}", style = MaterialTheme.typography.bodyMedium)
            }

            HorizontalDivider()

            Text(text = "Password", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (revealed) (account.password ?: "[No Password Set]") else "••••••••••••",
                    style = MaterialTheme.typography.bodyLarge
                )
                TextButton(onClick = { revealed = !revealed }) {
                    Text(if (revealed) "Hide" else "Reveal")
                }
            }

            if (!account.backupCodes.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Backup Codes:", style = MaterialTheme.typography.titleMedium)
                account.backupCodes.forEach { code ->
                    Text(text = "• $code", style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (!account.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Notes:", style = MaterialTheme.typography.titleMedium)
                Text(text = account.notes, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    vaultViewModel.deleteAccount(account.id)
                    onBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Delete Account")
            }
        }
    }
}
