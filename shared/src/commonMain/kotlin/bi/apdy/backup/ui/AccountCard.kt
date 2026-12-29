package bi.apdy.backup.ui

import bi.apdy.backup.data.remote.toUserMessage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.AccountSecrets
import bi.apdy.backup.data.remote.ApprovalRequested
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.AccountForm
import bi.apdy.backup.viewmodel.VaultViewModel
import kotlinx.coroutines.launch

private enum class MasterKeyAction { Reveal, CopyPassword, CopyNotes, Edit }

private data class PendingApproval(val action: String, val request: ApprovalRequested, val verified: Boolean = false)

private const val MASK = "••••••••••••"

/**
 * One vault account, matching the web AccountCard: show/hide, copy, edit and delete.
 *
 * - Users and Admins: secrets are in the list response; edit/delete need a Super Admin approval OTP.
 * - Super Admin sessions: secrets are locked behind the master key; edits send the master key.
 */
@Suppress("DEPRECATION")
@Composable
fun AccountCard(account: AccountEntry, user: User, vaultViewModel: VaultViewModel) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val masterKeySession = user.isMasterKeySession

    var shown by remember { mutableStateOf(false) }
    var secrets by remember { mutableStateOf<AccountSecrets?>(null) }
    var masterKeyAction by remember { mutableStateOf<MasterKeyAction?>(null) }
    var masterKeyForEdit by remember { mutableStateOf<String?>(null) }
    var editForm by remember { mutableStateOf<AccountForm?>(null) }
    var approval by remember { mutableStateOf<PendingApproval?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    val locked = masterKeySession && secrets == null
    val username = if (masterKeySession) secrets?.username else account.username
    val password = if (masterKeySession) secrets?.password else account.password
    val notes = if (masterKeySession) secrets?.notes else account.notes
    val backupCodes = if (masterKeySession) secrets?.backupCodes else account.backupCodes

    fun copy(text: String, label: String) {
        clipboard.setText(AnnotatedString(text))
        toast.success("$label copied!")
    }

    fun saveEdit(form: AccountForm, approvalId: Int?) {
        scope.launch {
            busy = true
            dialogError = null
            vaultViewModel.updateAccount(account, form, approvalId, if (masterKeySession) masterKeyForEdit else null)
                .onSuccess {
                    toast.success("Account updated")
                    editForm = null
                    approval = null
                    shown = false
                    secrets = null
                    masterKeyForEdit = null
                }
                .onFailure { dialogError = it.toUserMessage("Update failed") }
            busy = false
        }
    }

    fun requestApproval(action: String, form: AccountForm?) {
        scope.launch {
            busy = true
            dialogError = null
            vaultViewModel.requestApproval(action, account, form)
                .onSuccess {
                    approval = PendingApproval(action, it)
                    toast.success("Ask a Super Admin for the approval OTP")
                }
                .onFailure {
                    if (action == "delete") toast.error(it.toUserMessage("Could not request approval"))
                    else dialogError = it.toUserMessage("Could not request approval")
                }
            busy = false
        }
    }

    // ---------------- Card ----------------
    VaultCard {
        Text(
            account.platform,
            color = c.text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!account.clientName.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row {
                Badge(
                    account.clientName,
                    background = if (c.isDark) Tw.Purple800.copy(alpha = 0.6f) else Tw.Purple100,
                    foreground = if (c.isDark) Color(0xFFD8B4FE) else Tw.Purple800
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (locked) "Username locked — reveal with master key" else username.orEmpty(),
            color = c.textSubtle,
            fontSize = 13.sp
        )

        if (locked || !backupCodes.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            FieldLabel("Backup codes")
            SecretBox(
                text = when {
                    locked -> "Locked — reveal with master key"
                    shown -> backupCodes.orEmpty()
                    else -> MASK
                },
                monospace = true,
                small = true
            )
        }

        if (locked || !notes.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { FieldLabel("Additional notes") }
                val canCopy = shown || masterKeySession
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Tw.Green600.copy(alpha = if (canCopy) 0.1f else 0.05f))
                        .clickable(enabled = canCopy) {
                            if (masterKeySession) masterKeyAction = MasterKeyAction.CopyNotes
                            else {
                                copy(notes.orEmpty(), "Notes")
                                vaultViewModel.recordEvent(account, "copy")
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(VaultIcons.Copy, null, tint = Tw.Green600.copy(alpha = if (canCopy) 1f else 0.4f), modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", color = Tw.Green600.copy(alpha = if (canCopy) 1f else 0.4f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(4.dp))
            SecretBox(
                text = when {
                    locked -> "Locked — reveal with master key"
                    shown -> notes.orEmpty()
                    else -> MASK
                }
            )
        }

        Spacer(Modifier.height(8.dp))
        SecretBox(
            text = when {
                locked -> "Locked — reveal with master key"
                shown -> password.orEmpty()
                else -> MASK
            },
            monospace = true
        )

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Tw.Blue600.copy(alpha = 0.1f))
                    .clickable {
                        when {
                            shown -> {
                                shown = false
                                if (masterKeySession) secrets = null
                            }
                            masterKeySession -> masterKeyAction = MasterKeyAction.Reveal
                            else -> {
                                vaultViewModel.recordEvent(account, "reveal")
                                shown = true
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Icon(
                    if (shown) VaultIcons.EyeOff else VaultIcons.Eye,
                    contentDescription = if (shown) "Hide password and backup codes" else "Show password and backup codes",
                    tint = Tw.Blue600,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TintedIconButton(VaultIcons.Copy, Tw.Green600, "Copy password", onClick = {
                    if (masterKeySession) masterKeyAction = MasterKeyAction.CopyPassword
                    else {
                        copy(account.password.orEmpty(), "Password")
                        vaultViewModel.recordEvent(account, "copy")
                    }
                })
                TintedIconButton(VaultIcons.Pencil, Tw.Yellow600, "Update account", onClick = {
                    dialogError = null
                    approval = null
                    if (masterKeySession) masterKeyAction = MasterKeyAction.Edit
                    else editForm = AccountForm.from(account)
                })
                TintedIconButton(VaultIcons.Trash, Tw.Red600, "Delete account", onClick = {
                    dialogError = null
                    if (user.isSuperAdmin) deleting = true else requestApproval("delete", null)
                })
            }
        }
    }

    // ---------------- Master key prompt ----------------
    masterKeyAction?.let { action ->
        var key by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        var verifying by remember { mutableStateOf(false) }
        DarkDialog(
            title = "Confirm with master key",
            description = "Enter your Super Admin master key to " + when (action) {
                MasterKeyAction.CopyPassword, MasterKeyAction.CopyNotes -> "copy this credential."
                MasterKeyAction.Edit -> "view and edit this account."
                MasterKeyAction.Reveal -> "reveal this account."
            },
            onDismiss = { masterKeyAction = null }
        ) {
            error?.let { Banner(it) }
            DarkTextField(key, { key = it }, placeholder = "Super Admin master key", isPassword = true)
            DialogButtons(
                confirmText = if (verifying) "Verifying..." else "Continue",
                loading = verifying,
                enabled = key.isNotEmpty(),
                onCancel = { masterKeyAction = null },
                onConfirm = {
                    scope.launch {
                        verifying = true
                        error = null
                        when (action) {
                            MasterKeyAction.CopyPassword, MasterKeyAction.CopyNotes -> {
                                val field = if (action == MasterKeyAction.CopyNotes) "notes" else "password"
                                vaultViewModel.copyField(account, key, field)
                                    .onSuccess {
                                        copy(it, if (field == "notes") "Notes" else "Password")
                                        masterKeyAction = null
                                    }
                                    .onFailure { error = it.toUserMessage("Could not copy this credential.") }
                            }
                            MasterKeyAction.Reveal, MasterKeyAction.Edit -> {
                                vaultViewModel.reveal(account, key)
                                    .onSuccess {
                                        secrets = it
                                        if (action == MasterKeyAction.Edit) {
                                            masterKeyForEdit = key
                                            editForm = AccountForm.from(account, it)
                                        } else {
                                            shown = true
                                        }
                                        masterKeyAction = null
                                    }
                                    .onFailure { error = it.toUserMessage("Could not verify master key.") }
                            }
                        }
                        verifying = false
                    }
                }
            )
        }
    }

    // ---------------- Edit dialog ----------------
    editForm?.let { form ->
        HeaderDialog(
            title = "Update account",
            accent = Tw.Indigo600,
            icon = VaultIcons.Pencil,
            onDismiss = {
                editForm = null
                if (masterKeySession) {
                    shown = false
                    secrets = null
                    masterKeyForEdit = null
                }
            }
        ) {
            dialogError?.let { PageBanner(it) }
            AccountFormFields(form, onChange = { editForm = it }, compact = true)
            DialogButtons(
                confirmText = if (busy) "Saving..." else "Update",
                loading = busy,
                enabled = form.isValid,
                darkCancel = false,
                confirmColor = Tw.Blue600,
                onCancel = { editForm = null },
                onConfirm = {
                    val verifiedId = approval?.takeIf { it.verified && it.action == "update" }?.request?.approvalId
                    when {
                        user.isSuperAdmin -> saveEdit(form, null)
                        verifiedId != null -> saveEdit(form, verifiedId)
                        else -> requestApproval("update", form)
                    }
                }
            )
        }
    }

    // ---------------- Approval OTP ----------------
    approval?.let { pending ->
        if (!pending.verified) {
            var otp by remember { mutableStateOf("") }
            var error by remember { mutableStateOf<String?>(null) }
            var verifying by remember { mutableStateOf(false) }
            DarkDialog(
                title = "Super Admin approval OTP",
                description = "Ask a Super Admin for the 6-digit OTP for this ${pending.action} action.",
                onDismiss = {
                    approval = null
                    if (pending.action == "update") editForm = null
                }
            ) {
                error?.let { Banner(it) }
                CodeField(otp, { otp = it }, placeholder = "6-digit approval OTP")
                DialogButtons(
                    confirmText = if (verifying) "Processing..." else "Verify OTP",
                    loading = verifying || busy,
                    enabled = otp.length == 6,
                    onCancel = {
                        approval = null
                        if (pending.action == "update") editForm = null
                    },
                    onConfirm = {
                        scope.launch {
                            verifying = true
                            error = null
                            vaultViewModel.verifyApproval(pending.request.approvalId, otp)
                                .onSuccess {
                                    approval = pending.copy(verified = true)
                                    if (pending.action == "update") {
                                        editForm?.let { saveEdit(it, pending.request.approvalId) }
                                    } else {
                                        toast.success("OTP verified. Confirm the deletion.")
                                        deleting = true
                                    }
                                }
                                .onFailure { error = it.toUserMessage("OTP verification failed") }
                            verifying = false
                        }
                    }
                )
            }
        }
    }

    // ---------------- Delete dialog ----------------
    if (deleting) {
        var confirmPassword by remember { mutableStateOf("") }
        val cancel = {
            deleting = false
            approval = null
        }
        HeaderDialog(title = "Confirm deletion", accent = Tw.Red600, icon = VaultIcons.Trash, onDismiss = cancel) {
            dialogError?.let { PageBanner(it) }
            Text(
                "Are you sure you want to delete the account for ${account.platform}? This action requires your password.",
                color = c.textMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            PageTextField("Your password", confirmPassword, { confirmPassword = it }, placeholder = "Enter your password", isPassword = true)
            DialogButtons(
                confirmText = if (busy) "Deleting..." else "Confirm delete",
                confirmColor = Tw.Red600,
                loading = busy,
                enabled = confirmPassword.isNotEmpty(),
                darkCancel = false,
                onCancel = cancel,
                onConfirm = {
                    scope.launch {
                        busy = true
                        dialogError = null
                        val approvalId = approval?.takeIf { it.verified && it.action == "delete" }?.request?.approvalId
                        vaultViewModel.deleteAccount(account, confirmPassword, approvalId)
                            .onSuccess {
                                toast.success("Account deleted")
                                deleting = false
                                approval = null
                            }
                            .onFailure { dialogError = it.toUserMessage("Failed to delete account") }
                        busy = false
                    }
                }
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        color = Tw.Slate500,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun SecretBox(text: String, monospace: Boolean = false, small: Boolean = false) {
    val c = LocalPageColors.current
    Text(
        text,
        color = if (c.isDark) Tw.Slate200 else Tw.Slate800,
        fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
        fontSize = if (small) 12.sp else 14.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (c.isDark) Tw.Slate800 else Tw.Slate100)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** The account fields used by the add screen and the edit dialog. */
@Composable
fun AccountFormFields(form: AccountForm, onChange: (AccountForm) -> Unit, compact: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp)) {
        PageTextField("Platform", form.platform, { onChange(form.copy(platform = it)) }, placeholder = "e.g. Gmail", required = true)
        PageTextField(
            "Username or email",
            form.username,
            { onChange(form.copy(username = it)) },
            placeholder = "name@example.com",
            required = true
        )
        PageTextField(
            "Password",
            form.password,
            { onChange(form.copy(password = it)) },
            placeholder = "Enter account password",
            required = true,
            isPassword = true
        )
        PageTextField("Client name", form.clientName, { onChange(form.copy(clientName = it)) }, placeholder = "e.g. Acme Corp", optional = true)
        PageTextField(
            "Backup codes",
            form.backupCodes,
            { onChange(form.copy(backupCodes = it)) },
            placeholder = "Paste backup codes here",
            optional = true,
            minLines = 3,
            monospace = true
        )
        PageTextField(
            "Additional notes",
            form.notes,
            { onChange(form.copy(notes = it)) },
            placeholder = "Add helpful details about this account",
            optional = true,
            minLines = 3
        )
    }
}
