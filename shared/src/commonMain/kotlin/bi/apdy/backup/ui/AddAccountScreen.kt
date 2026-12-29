package bi.apdy.backup.ui

import bi.apdy.backup.data.remote.toUserMessage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.AccountForm
import bi.apdy.backup.viewmodel.VaultViewModel
import kotlinx.coroutines.launch

/** "Add an account" (web AddAccount page). */
@Composable
fun AddAccountScreen(vaultViewModel: VaultViewModel, onSaved: () -> Unit) {
    PageBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PageHeader(
                eyebrow = "Vault management",
                title = "Add an account",
                subtitle = "Store credentials securely and keep related backup codes and notes together."
            )
            AddAccountForm(vaultViewModel, onSaved = onSaved)
            OrganizeTips()
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The account details card with Save / Clear actions; also used in the Admin client view. */
@Composable
fun AddAccountForm(
    vaultViewModel: VaultViewModel,
    title: String = "Account details",
    subtitle: String = "Fields marked required must be filled in.",
    onSaved: () -> Unit = {}
) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(AccountForm()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    VaultCard {
        Text(title, color = c.text, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = c.textSubtle, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = c.divider)
        Spacer(Modifier.height(16.dp))
        error?.let {
            PageBanner(it)
            Spacer(Modifier.height(16.dp))
        }
        AccountFormFields(form, onChange = { form = it })
        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = c.divider)
        Spacer(Modifier.height(16.dp))
        SolidButton(
            if (saving) "Saving account..." else "Save account",
            onClick = {
                scope.launch {
                    saving = true
                    error = null
                    vaultViewModel.addAccount(form)
                        .onSuccess { created ->
                            val n = created.notification
                            if (n != null && !n.emailSent) {
                                toast.error("Account added, but the Super Admin email was not sent (${n.emailsSent}/${n.recipients}).")
                            } else {
                                toast.success(if (n != null) "Account added and Super Admin notified!" else "Account added!")
                            }
                            form = AccountForm()
                            onSaved()
                        }
                        .onFailure { error = it.toUserMessage("Failed to add account") }
                    saving = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = form.isValid,
            loading = saving
        )
        Spacer(Modifier.height(12.dp))
        OutlineButton(
            "Clear form",
            onClick = {
                form = AccountForm()
                error = null
            },
            modifier = Modifier.fillMaxWidth(),
            borderColor = c.cardBorder,
            contentColor = c.textMuted
        )
    }
}

@Composable
private fun OrganizeTips() {
    val c = LocalPageColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (c.isDark) Tw.Indigo500.copy(alpha = 0.06f) else Tw.Indigo50.copy(alpha = 0.7f))
            .border(1.dp, if (c.isDark) Tw.Indigo400.copy(alpha = 0.15f) else Tw.Indigo100, RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        IconTile(
            VaultIcons.Lock,
            background = if (c.isDark) Tw.Indigo400.copy(alpha = 0.1f) else Tw.Indigo100,
            tint = if (c.isDark) Tw.Indigo300 else Tw.Indigo700,
            corner = 12.dp
        )
        Spacer(Modifier.height(16.dp))
        Text("Keep your vault organized", color = c.text, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Use a clear platform name and add a client label when it helps you find the account later.",
            color = c.textMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(16.dp))
        listOf("Credentials are stored encrypted.", "Backup codes and notes stay attached to the account.").forEach {
            Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(Tw.Indigo500))
                Spacer(Modifier.width(8.dp))
                Text(it, color = if (c.isDark) Tw.Slate300 else Tw.Slate600, fontSize = 13.sp)
            }
        }
    }
}
