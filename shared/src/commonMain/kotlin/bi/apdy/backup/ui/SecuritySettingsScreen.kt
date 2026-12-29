package bi.apdy.backup.ui

import bi.apdy.backup.data.remote.toUserMessage

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.TotpEnabled
import bi.apdy.backup.data.remote.TotpSetup
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.SecurityViewModel
import kotlinx.coroutines.launch

/** "Two-factor authentication" (web Settings page), available to every role. */
@Composable
fun SecuritySettingsScreen(securityViewModel: SecurityViewModel) {
    val state by securityViewModel.uiState.collectAsState()
    val status = state.status
    val scope = rememberCoroutineScope()

    var totpSetup by remember { mutableStateOf<TotpSetup?>(null) }
    var backupCodes by remember { mutableStateOf<List<String>?>(null) }
    var emailMode by remember { mutableStateOf(false) }
    var emailCode by remember { mutableStateOf("") }
    var totpCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var disableCode by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun <T> act(defaultError: String, block: suspend () -> Result<T>, onSuccess: (T) -> Unit) {
        scope.launch {
            loading = true
            error = null
            message = null
            block().onSuccess(onSuccess).onFailure { error = it.toUserMessage(defaultError) }
            loading = false
        }
    }

    DarkBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DarkPageHeader(
                eyebrow = "Account security",
                title = "Two-factor authentication",
                subtitle = "Protect sign-in with email codes or an authenticator app."
            ) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill("Email ${if (status.emailEnabled) "on" else "off"}", status.emailEnabled)
                    StatusPill("Authenticator ${if (status.totpEnabled) "on" else "off"}", status.totpEnabled)
                }
            }

            (error ?: state.error)?.let { Banner(it) }
            message?.let { Banner(it, BannerKind.Success) }

            if (!state.loading && state.error != null) {
                OutlineButton("Try again", onClick = securityViewModel::refresh, modifier = Modifier.fillMaxWidth())
            }

            if (!state.loading && state.error == null) {
                DarkCard(
                    border = if (status.smtpConfigured) Tw.Emerald400.copy(alpha = 0.3f) else Tw.Amber500.copy(alpha = 0.3f),
                    background = if (status.smtpConfigured) Tw.Emerald400.copy(alpha = 0.1f) else Tw.Amber500.copy(alpha = 0.1f)
                ) {
                    Text("Email delivery", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (status.smtpConfigured) {
                            "Email OTP is ready" + (status.smtpFrom?.let { " from $it" } ?: "") + "."
                        } else {
                            "Email OTP is unavailable until the server administrator configures SMTP."
                        },
                        color = if (status.smtpConfigured) Tw.Emerald300 else Tw.Amber200,
                        fontSize = 13.sp
                    )
                }
            }

            DarkCard {
                Text("Email verification", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Receive a six-digit code for sign-in challenges.", color = Tw.Slate400, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                if (status.emailEnabled) {
                    EnabledBadge()
                } else {
                    SolidButton("Enable email 2FA", enabled = !loading, onClick = {
                        act("Could not send email code", { securityViewModel.sendEmailCode() }) {
                            emailMode = true
                            message = "Verification code sent"
                        }
                    })
                }
                if (emailMode && !status.emailEnabled) {
                    Spacer(Modifier.height(14.dp))
                    CodeField(emailCode, { emailCode = it }, placeholder = "6-digit email code")
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Verify email code", height = 44.dp, enabled = emailCode.length == 6, loading = loading, onClick = {
                        act("Invalid email code", { securityViewModel.verifyEmailCode(emailCode) }) {
                            emailMode = false
                            emailCode = ""
                            message = "Email verification enabled"
                        }
                    })
                }
            }

            DarkCard {
                Text("Authenticator app", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Use Google Authenticator or another TOTP app.", color = Tw.Slate400, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                if (status.totpEnabled) {
                    EnabledBadge()
                } else {
                    SolidButton("Set up authenticator", enabled = !loading, onClick = {
                        act("Could not start setup", { securityViewModel.startTotpSetup() }) {
                            totpSetup = it
                            backupCodes = null
                        }
                    })
                }
            }

            totpSetup?.takeIf { !status.totpEnabled }?.let { setup ->
                DarkCard {
                    Text("Scan the QR code", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    TotpEnrollment(setup.qrCodeDataUrl, setup.manualKey)
                    Spacer(Modifier.height(16.dp))
                    CodeField(totpCode, { totpCode = it }, placeholder = "6-digit authenticator code")
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Verify and enable", enabled = totpCode.length == 6, loading = loading, onClick = {
                        act("Invalid code", { securityViewModel.verifyTotp(totpCode, reconfiguring = false) }) { result: TotpEnabled ->
                            backupCodes = result.backupCodes
                            totpSetup = null
                            totpCode = ""
                            message = "Authenticator app enabled"
                        }
                    })
                }
            }

            backupCodes?.takeIf { it.isNotEmpty() }?.let { BackupCodesCard(it) }

            if (status.emailEnabled || status.totpEnabled) {
                DarkCard(border = Tw.Red500.copy(alpha = 0.2f)) {
                    Text("Disable two-factor authentication", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    DarkTextField(password, { password = it }, placeholder = "Account password", isPassword = true)
                    if (status.totpEnabled) {
                        Spacer(Modifier.height(12.dp))
                        CodeField(disableCode, { disableCode = it }, placeholder = "Authenticator code")
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlineButton(
                        "Disable 2FA",
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = Tw.Red500.copy(alpha = 0.4f),
                        contentColor = Tw.Red300,
                        enabled = password.isNotEmpty() && !loading,
                        onClick = {
                            act("Could not disable 2FA", { securityViewModel.disableTwoFactor(password, disableCode) }) {
                                password = ""
                                disableCode = ""
                                message = "Two-factor authentication disabled"
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun EnabledBadge(text: String = "Enabled") {
    Banner(text, BannerKind.Success)
}
