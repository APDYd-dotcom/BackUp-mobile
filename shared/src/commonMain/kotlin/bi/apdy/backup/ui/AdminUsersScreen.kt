package bi.apdy.backup.ui

import bi.apdy.backup.data.remote.toUserMessage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

/** "User management" (web AdminDashboard). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    viewer: User,
    adminViewModel: AdminViewModel,
    onManageAccounts: (User) -> Unit,
    onImpersonate: suspend (User) -> Result<User>
) {
    val state by adminViewModel.users.collectAsState()
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()

    var showForm by remember { mutableStateOf(false) }
    var revealFor by remember { mutableStateOf<User?>(null) }
    var deleteFor by remember { mutableStateOf<User?>(null) }
    var updateFor by remember { mutableStateOf<User?>(null) }

    LaunchedEffect(viewer.id, viewer.role) { adminViewModel.loadUsers() }

    PageBackground {
        PullToRefreshBox(isRefreshing = state.loading && state.users.isNotEmpty(), onRefresh = adminViewModel::loadUsers) {
            LazyColumn(
                Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    PageHeader(
                        eyebrow = "Administrator workspace",
                        title = "User management",
                        subtitle = "Manage clients, assigned accounts, and administrator access."
                    ) {
                        Spacer(Modifier.height(16.dp))
                        SolidButton(
                            if (showForm) "Close form" else "Create user",
                            onClick = { showForm = !showForm },
                            icon = if (showForm) VaultIcons.Close else VaultIcons.Plus,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!state.loading) {
                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = c.headerBorder)
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile(state.users.size, "Total users", Modifier.weight(1f))
                                StatTile(state.users.count { it.role == "user" }, "Clients", Modifier.weight(1f))
                                StatTile(state.users.count { it.role == "admin" }, "Admins", Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (showForm) {
                    item {
                        CreateUserForm(viewer, onCreate = { name, email, password, role ->
                            adminViewModel.createUser(name, email, password, role).onSuccess {
                                toast.success("User created")
                                showForm = false
                            }
                        }, onCancel = { showForm = false })
                    }
                }

                state.error?.let { item { PageBanner(it) } }

                when {
                    state.loading && state.users.isEmpty() -> item { LoadingCard("Loading users...") }
                    state.error != null && state.users.isEmpty() -> item {
                        EmptyCard("Users could not be loaded", "Pull down to try again.", VaultIcons.Users)
                    }
                    state.users.isEmpty() -> item {
                        EmptyCard("No users yet", "Create your first user to get started.", VaultIcons.Users)
                    }
                    else -> items(state.users, key = { it.id }) { u ->
                        UserCard(
                            user = u,
                            revealedPassword = state.revealedPasswords[u.id],
                            onReveal = { revealFor = u },
                            onHide = { adminViewModel.hidePassword(u.id) },
                            onManage = { onManageAccounts(u) },
                            onImpersonate = {
                                scope.launch {
                                    onImpersonate(u).onFailure { toast.error(it.toUserMessage("Failed to impersonate")) }
                                }
                            },
                            onUpdatePassword = { updateFor = u },
                            onDelete = { deleteFor = u }
                        )
                    }
                }
            }
        }
    }

    revealFor?.let { target ->
        SecretPromptDialog(
            title = "Reveal Admin password",
            description = "Enter your Super Admin master key to reveal ${target.name}'s password.",
            placeholder = "Super Admin master key",
            confirmText = "Verify and reveal",
            accent = Tw.Indigo600,
            onDismiss = { revealFor = null },
            onConfirm = { key -> adminViewModel.revealAdminPassword(target, key).onSuccess { revealFor = null } }
        )
    }

    updateFor?.let { target ->
        SecretPromptDialog(
            title = "Update password",
            description = "Set a new password for Admin: ${target.name}",
            label = "New password",
            placeholder = "Enter new strong password",
            confirmText = "Update password",
            accent = Tw.Indigo600,
            onDismiss = { updateFor = null },
            onConfirm = { password ->
                adminViewModel.updateAdminPassword(target, password).onSuccess {
                    toast.success("Password updated successfully!")
                    updateFor = null
                }
            }
        )
    }

    deleteFor?.let { target ->
        SecretPromptDialog(
            title = "Confirm deletion",
            description = "Are you sure you want to delete ${target.name}? This action requires your password.",
            label = "Your password",
            placeholder = "Enter your password",
            confirmText = "Confirm delete",
            accent = Tw.Red600,
            icon = VaultIcons.Trash,
            onDismiss = { deleteFor = null },
            onConfirm = { password ->
                adminViewModel.deleteUser(target, password).onSuccess {
                    toast.success("User deleted successfully")
                    deleteFor = null
                }
            }
        )
    }
}

@Composable
private fun StatTile(value: Int, label: String, modifier: Modifier) {
    val c = LocalPageColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Tw.Slate950.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.7f))
            .padding(12.dp)
    ) {
        Text(value.toString(), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = c.textSubtle, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun UserCard(
    user: User,
    revealedPassword: String?,
    onReveal: () -> Unit,
    onHide: () -> Unit,
    onManage: () -> Unit,
    onImpersonate: () -> Unit,
    onUpdatePassword: () -> Unit,
    onDelete: () -> Unit
) {
    val c = LocalPageColors.current
    VaultCard {
        Row(verticalAlignment = Alignment.Top) {
            Avatar(user.initial)
            Spacer(Modifier.weight(1f))
            val isAdmin = user.role == "admin"
            Badge(
                user.role,
                background = if (isAdmin) {
                    if (c.isDark) Tw.Violet600.copy(alpha = 0.1f) else Color(0xFFEDE9FE)
                } else {
                    if (c.isDark) Tw.Emerald400.copy(alpha = 0.1f) else Color(0xFFD1FAE5)
                },
                foreground = if (isAdmin) {
                    if (c.isDark) Color(0xFFDDD6FE) else Color(0xFF5B21B6)
                } else {
                    if (c.isDark) Color(0xFFA7F3D0) else Color(0xFF065F46)
                }
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(user.name, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(user.email, color = c.textSubtle, fontSize = 13.sp)

        if (user.hasStoredPassword) {
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (c.isDark) Tw.Slate950.copy(alpha = 0.5f) else Tw.Slate50)
                    .border(1.dp, if (c.isDark) Tw.Slate700 else Tw.Slate200, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "ADMIN PASSWORD",
                        color = Tw.Slate500,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = if (revealedPassword != null) onHide else onReveal, modifier = Modifier.size(28.dp)) {
                        Icon(
                            if (revealedPassword != null) VaultIcons.EyeOff else VaultIcons.Eye,
                            contentDescription = if (revealedPassword != null) "Hide Admin password" else "Reveal Admin password",
                            tint = Tw.Slate400,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (revealedPassword != null) {
                    Text(revealedPassword, color = c.text, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                } else {
                    Text(
                        "Verify master key to reveal",
                        color = c.accent,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(onClick = onReveal)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = c.divider)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (user.role != "admin") {
                SolidButton(
                    "Manage accounts",
                    onClick = onManage,
                    modifier = Modifier.weight(1f),
                    color = if (c.isDark) Tw.Blue600.copy(alpha = 0.2f) else Color(0xFFDBEAFE),
                    contentColor = if (c.isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
                )
            } else {
                SolidButton(
                    "Login as Admin",
                    onClick = onImpersonate,
                    icon = VaultIcons.Eye,
                    modifier = Modifier.weight(1f),
                    color = if (c.isDark) Tw.Indigo500.copy(alpha = 0.2f) else Tw.Indigo50,
                    contentColor = if (c.isDark) Tw.Indigo300 else Tw.Indigo700
                )
                SolidButton(
                    "Update pwd",
                    onClick = onUpdatePassword,
                    modifier = Modifier.weight(0.8f),
                    color = if (c.isDark) Tw.Slate700 else Tw.Slate100,
                    contentColor = if (c.isDark) Tw.Slate300 else Tw.Slate700
                )
            }
            TintedIconButton(VaultIcons.Trash, Tw.Red600, "Delete user", onClick = onDelete, size = 44.dp)
        }
    }
}

@Composable
private fun CreateUserForm(
    viewer: User,
    onCreate: suspend (name: String, email: String, password: String, role: String) -> Result<User>,
    onCancel: () -> Unit
) {
    val c = LocalPageColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("user") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    VaultCard {
        Text("Create user", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            if (viewer.isSuperAdmin) "Create a client or an Admin. Public registration is disabled."
            else "Create a client account managed by you.",
            color = c.textSubtle,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))
        error?.let { PageBanner(it); Spacer(Modifier.height(12.dp)) }
        PageTextField("Full name", name, { name = it }, placeholder = "Jane Doe", required = true)
        Spacer(Modifier.height(12.dp))
        PageTextField("Email", email, { email = it.trim() }, placeholder = "jane@example.com", required = true, keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        PageTextField(
            "Password",
            password,
            { password = it },
            placeholder = "At least 12 characters",
            required = viewer.isSuperAdmin,
            optional = !viewer.isSuperAdmin,
            isPassword = true
        )
        if (viewer.isSuperAdmin) {
            Spacer(Modifier.height(12.dp))
            Text("Role", color = if (c.isDark) Tw.Slate300 else Tw.Slate700, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("user" to "Client", "admin" to "Admin").forEach { (value, label) ->
                    val selected = role == value
                    OutlineButton(
                        label,
                        onClick = { role = value },
                        modifier = Modifier.weight(1f),
                        borderColor = if (selected) Tw.Indigo500 else c.cardBorder,
                        contentColor = if (selected) c.accent else c.textMuted,
                        background = if (selected) Tw.Indigo500.copy(alpha = 0.1f) else Color.Transparent
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SolidButton(
                if (saving) "Creating..." else "Create user",
                loading = saving,
                enabled = name.isNotBlank() && email.isNotBlank() && (!viewer.isSuperAdmin || password.isNotEmpty()),
                modifier = Modifier.weight(1f),
                onClick = {
                    scope.launch {
                        saving = true
                        error = null
                        onCreate(name, email, password, if (viewer.isSuperAdmin) role else "user")
                            .onFailure { error = it.toUserMessage("Could not create user") }
                        saving = false
                    }
                }
            )
            OutlineButton("Cancel", onClick = onCancel, modifier = Modifier.weight(1f), borderColor = c.cardBorder, contentColor = c.textMuted)
        }
    }
}

/** A light header dialog asking for one secret value (password or master key). */
@Composable
fun SecretPromptDialog(
    title: String,
    description: String,
    placeholder: String,
    confirmText: String,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: suspend (String) -> Result<*>,
    label: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector = VaultIcons.Lock
) {
    val c = LocalPageColors.current
    val scope = rememberCoroutineScope()
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    HeaderDialog(title = title, accent = accent, icon = icon, onDismiss = onDismiss) {
        Text(description, color = c.textMuted, fontSize = 13.sp, lineHeight = 18.sp)
        error?.let { PageBanner(it) }
        PageTextField(label ?: placeholder, value, { value = it.take(72) }, placeholder = placeholder, isPassword = true)
        DialogButtons(
            confirmText = confirmText,
            confirmColor = accent,
            loading = busy,
            enabled = value.isNotEmpty(),
            darkCancel = false,
            onCancel = onDismiss,
            onConfirm = {
                scope.launch {
                    busy = true
                    error = null
                    onConfirm(value).onFailure { error = it.toUserMessage("Verification failed") }
                    busy = false
                }
            }
        )
    }
}
