package bi.apdy.backup.ui

import bi.apdy.backup.data.remote.toUserMessage

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.TotpSetup
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.SecurityViewModel
import kotlinx.coroutines.launch

/** Admin / Super Admin / Owner profile (web Profile page): name, email, password, master key, authenticator. */
@Composable
fun ProfileScreen(
    user: User,
    securityViewModel: SecurityViewModel,
    onProfileChanged: () -> Unit,
    onLogout: () -> Unit
) {
    val state by securityViewModel.uiState.collectAsState()

    DarkBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DarkCard(border = Tw.Indigo400.copy(alpha = 0.15f), background = Tw.Indigo950) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(user.initial, size = 56.dp, corner = 18.dp, fontSize = 24)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Eyebrow(when { user.isOwner -> "Owner profile"; user.isSuperAdmin -> "Super Admin profile"; else -> "Admin profile" }, Tw.Indigo300)
                        Spacer(Modifier.height(4.dp))
                        Text(user.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(user.email, color = Tw.Slate400, fontSize = 13.sp)
                    }
                }
            }

            state.error?.let { Banner(it) }

            NameSection(user, securityViewModel, onProfileChanged)
            ChangeEmailSection(user, securityViewModel, onProfileChanged)
            ChangePasswordSection(securityViewModel)
            if (user.hasMasterKey) MasterKeySection(securityViewModel, state.masterKeyConfigured)
            AuthenticatorSection(securityViewModel, state.status.totpEnabled)

            OutlineButton(
                "Sign out",
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                borderColor = Tw.Red500.copy(alpha = 0.4f),
                contentColor = Tw.Red300
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun NameSection(user: User, vm: SecurityViewModel, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember(user.name) { mutableStateOf(user.name) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val cleaned = name.trim().replace(Regex("\\s+"), " ")

    DarkCard {
        SectionTitle("Your name", "Shown to your team, in approvals and in the audit log.")
        error?.let { Banner(it); Spacer(Modifier.height(12.dp)) }
        message?.let { Banner(it, BannerKind.Success); Spacer(Modifier.height(12.dp)) }
        DarkTextField(name, { name = it.take(80) }, label = "Full name", placeholder = "Your full name")
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Save name",
            height = 44.dp,
            loading = saving,
            enabled = cleaned.isNotEmpty() && cleaned != user.name,
            onClick = {
                error = null
                message = null
                if (cleaned.length < 2) {
                    error = "Enter a name between 2 and 80 characters."
                } else scope.launch {
                    saving = true
                    vm.changeName(cleaned)
                        .onSuccess { message = it; onChanged() }
                        .onFailure { error = it.toUserMessage("Could not update your name") }
                    saving = false
                }
            }
        )
    }
}

@Composable
private fun ChangeEmailSection(user: User, vm: SecurityViewModel, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var newEmail by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    DarkCard {
        SectionTitle("Change email", "You sign in and receive verification codes at ${user.email}.")
        error?.let { Banner(it); Spacer(Modifier.height(12.dp)) }
        message?.let { Banner(it, BannerKind.Success); Spacer(Modifier.height(12.dp)) }
        DarkTextField(
            newEmail, { newEmail = it.take(254) },
            label = "New email", placeholder = "name@example.com", keyboardType = KeyboardType.Email
        )
        Spacer(Modifier.height(12.dp))
        DarkTextField(
            confirm, { confirm = it.take(254) },
            label = "Confirm new email", placeholder = "Re-enter new email", keyboardType = KeyboardType.Email
        )
        Spacer(Modifier.height(12.dp))
        DarkTextField(password, { password = it }, label = "Current password", placeholder = "Current password", isPassword = true)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Update email",
            height = 44.dp,
            loading = saving,
            enabled = newEmail.isNotBlank() && confirm.isNotBlank() && password.isNotEmpty(),
            onClick = {
                error = null
                message = null
                val email = newEmail.trim().lowercase()
                when {
                    !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email) -> error = "Enter a valid email address."
                    email != confirm.trim().lowercase() -> error = "The two email addresses do not match."
                    else -> scope.launch {
                        saving = true
                        vm.changeEmail(password, email)
                            .onSuccess {
                                message = it
                                newEmail = ""; confirm = ""; password = ""
                                onChanged()
                            }
                            .onFailure { error = it.toUserMessage("Could not update your email") }
                        saving = false
                    }
                }
            }
        )
    }
}

@Composable
private fun ChangePasswordSection(vm: SecurityViewModel) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    DarkCard {
        SectionTitle("Change password", "Use at least 12 characters.")
        error?.let { Banner(it); Spacer(Modifier.height(12.dp)) }
        message?.let { Banner(it, BannerKind.Success); Spacer(Modifier.height(12.dp)) }
        DarkTextField(current, { current = it }, label = "Current password", placeholder = "Current password", isPassword = true)
        Spacer(Modifier.height(12.dp))
        DarkTextField(new, { new = it.take(72) }, label = "New password", placeholder = "New password", isPassword = true)
        Spacer(Modifier.height(12.dp))
        DarkTextField(confirm, { confirm = it.take(72) }, label = "Confirm new password", placeholder = "Re-enter new password", isPassword = true)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Update password",
            height = 44.dp,
            loading = saving,
            enabled = current.isNotEmpty() && new.isNotEmpty() && confirm.isNotEmpty(),
            onClick = {
                error = null
                message = null
                when {
                    new.length < 12 -> error = "The new password must be at least 12 characters."
                    new != confirm -> error = "The new passwords do not match."
                    else -> scope.launch {
                        saving = true
                        vm.changePassword(current, new)
                            .onSuccess {
                                message = it
                                current = ""; new = ""; confirm = ""
                            }
                            .onFailure { error = it.toUserMessage("Could not change password") }
                        saving = false
                    }
                }
            }
        )
    }
}

@Composable
private fun MasterKeySection(vm: SecurityViewModel, configured: Boolean?) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var currentKey by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val isConfigured = configured == true

    DarkCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                SectionTitle("Super Admin master key", "Protects account reveals, Admin passwords and Super Admin sign-in.")
            }
            if (configured != null) StatusPill(if (isConfigured) "Configured" else "Not set", isConfigured)
        }
        error?.let { Banner(it); Spacer(Modifier.height(12.dp)) }
        message?.let { Banner(it, BannerKind.Success); Spacer(Modifier.height(12.dp)) }
        DarkTextField(password, { password = it }, label = "Account password", placeholder = "Current account password", isPassword = true)
        if (isConfigured) {
            Spacer(Modifier.height(12.dp))
            DarkTextField(currentKey, { currentKey = it }, label = "Current master key", placeholder = "Current master key", isPassword = true)
        }
        Spacer(Modifier.height(12.dp))
        DarkTextField(newKey, { newKey = it.take(72) }, label = "New master key", placeholder = "At least 12 characters", isPassword = true)
        Spacer(Modifier.height(12.dp))
        DarkTextField(confirm, { confirm = it.take(72) }, label = "Confirm master key", placeholder = "Re-enter the new master key", isPassword = true)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            if (isConfigured) "Change master key" else "Set master key",
            height = 44.dp,
            loading = saving,
            enabled = password.isNotEmpty() && newKey.isNotEmpty() && confirm.isNotEmpty() && (!isConfigured || currentKey.isNotEmpty()),
            onClick = {
                error = null
                message = null
                when {
                    newKey.length < 12 -> error = "The master key must be at least 12 characters."
                    newKey != confirm -> error = "Master key confirmation does not match."
                    newKey == password -> error = "The master key must be different from your account password."
                    else -> scope.launch {
                        saving = true
                        vm.setMasterKey(password, newKey, if (isConfigured) currentKey else null)
                            .onSuccess {
                                message = it
                                password = ""; currentKey = ""; newKey = ""; confirm = ""
                            }
                            .onFailure { error = it.toUserMessage("Could not save the master key") }
                        saving = false
                    }
                }
            }
        )
    }
}

private enum class TotpMode { None, Reconfigure, Remove }

@Composable
private fun AuthenticatorSection(vm: SecurityViewModel, totpEnabled: Boolean) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(TotpMode.None) }
    var setup by remember { mutableStateOf<TotpSetup?>(null) }
    var reconfiguring by remember { mutableStateOf(false) }
    var backupCodes by remember { mutableStateOf<List<String>?>(null) }
    var password by remember { mutableStateOf("") }
    var factorCode by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun <T> act(defaultError: String, block: suspend () -> Result<T>, onSuccess: (T) -> Unit) {
        scope.launch {
            busy = true
            error = null
            message = null
            block().onSuccess(onSuccess).onFailure { error = it.toUserMessage(defaultError) }
            busy = false
        }
    }

    DarkCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                SectionTitle("Authenticator two-factor authentication", "Manage the TOTP app used to sign in.")
            }
            StatusPill(if (totpEnabled) "On" else "Off", totpEnabled)
        }
        error?.let { Banner(it); Spacer(Modifier.height(12.dp)) }
        message?.let { Banner(it, BannerKind.Success); Spacer(Modifier.height(12.dp)) }

        when {
            setup != null -> {
                TotpEnrollment(setup!!.qrCodeDataUrl, setup!!.manualKey)
                Spacer(Modifier.height(12.dp))
                CodeField(code, { code = it }, placeholder = "6-digit authenticator code")
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Verify and enable", height = 44.dp, enabled = code.length == 6, loading = busy, onClick = {
                    act("Invalid authenticator code", { vm.verifyTotp(code, reconfiguring) }) {
                        backupCodes = it.backupCodes
                        setup = null
                        code = ""
                        mode = TotpMode.None
                        message = if (reconfiguring) "New authenticator enabled" else "Authenticator app enabled"
                    }
                })
                Spacer(Modifier.height(8.dp))
                OutlineButton("Cancel", onClick = { setup = null; code = "" }, modifier = Modifier.fillMaxWidth())
            }
            !totpEnabled -> {
                SolidButton("Set up authenticator", enabled = !busy, onClick = {
                    act("Could not start setup", { vm.startTotpSetup() }) {
                        reconfiguring = false
                        setup = it
                        backupCodes = null
                    }
                })
            }
            mode == TotpMode.None -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SolidButton("Replace app", onClick = { mode = TotpMode.Reconfigure }, modifier = Modifier.weight(1f))
                    OutlineButton(
                        "Remove",
                        onClick = { mode = TotpMode.Remove },
                        modifier = Modifier.weight(1f),
                        borderColor = Tw.Red500.copy(alpha = 0.4f),
                        contentColor = Tw.Red300
                    )
                }
            }
            else -> {
                Text(
                    if (mode == TotpMode.Reconfigure) "Confirm your identity to replace the authenticator."
                    else "Confirm your identity to remove the authenticator. Email 2FA stays on if configured.",
                    color = Tw.Slate400,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                DarkTextField(password, { password = it }, placeholder = "Account password", isPassword = true)
                Spacer(Modifier.height(12.dp))
                CodeField(factorCode, { factorCode = it }, placeholder = "Current code or backup code", digitsOnly = false, maxLength = 12)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SolidButton(
                        if (mode == TotpMode.Reconfigure) "Continue" else "Remove authenticator",
                        modifier = Modifier.weight(1f),
                        color = if (mode == TotpMode.Reconfigure) Tw.Indigo600 else Tw.Red600,
                        loading = busy,
                        enabled = password.isNotEmpty() && factorCode.isNotEmpty(),
                        onClick = {
                            if (mode == TotpMode.Reconfigure) {
                                act("Could not start reconfiguration", { vm.beginReconfiguration(password, factorCode) }) {
                                    reconfiguring = true
                                    setup = it
                                    password = ""; factorCode = ""
                                }
                            } else {
                                act("Could not remove the authenticator", { vm.removeTotp(password, factorCode) }) {
                                    password = ""; factorCode = ""
                                    mode = TotpMode.None
                                    message = "Authenticator removed"
                                }
                            }
                        }
                    )
                    OutlineButton("Cancel", onClick = { mode = TotpMode.None }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
    backupCodes?.takeIf { it.isNotEmpty() }?.let { BackupCodesCard(it) }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Tw.Slate400, fontSize = 12.sp)
    }
}
