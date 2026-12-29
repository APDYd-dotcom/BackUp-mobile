package bi.apdy.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.backhandler.BackHandler
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.data.remote.VaultApiClient
import bi.apdy.backup.data.repository.AdminRepository
import bi.apdy.backup.data.repository.AuthRepository
import bi.apdy.backup.data.repository.SecurityRepository
import bi.apdy.backup.data.repository.VaultRepository
import bi.apdy.backup.ui.*
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.ui.theme.VaultBrush
import bi.apdy.backup.ui.theme.VaultTheme
import bi.apdy.backup.viewmodel.AdminViewModel
import bi.apdy.backup.viewmodel.AuthViewModel
import bi.apdy.backup.viewmodel.SecurityViewModel
import bi.apdy.backup.viewmodel.VaultViewModel

/** Bottom-navigation destinations; which ones appear depends on the role, like the web navbar links. */
private enum class Tab(val label: String, val icon: ImageVector) {
    Vault("Vault", VaultIcons.Grid),
    Add("Add", VaultIcons.Plus),
    Users("Users", VaultIcons.Users),
    Approvals("Approvals", VaultIcons.Shield),
    Security("Security", VaultIcons.Lock),
    Profile("Profile", VaultIcons.User)
}

private fun tabsFor(user: User): List<Tab> = when {
    user.isSuperAdmin -> listOf(Tab.Users, Tab.Approvals, Tab.Security, Tab.Profile)
    user.isAdmin -> listOf(Tab.Users, Tab.Security, Tab.Profile)
    else -> listOf(Tab.Vault, Tab.Add, Tab.Security)
}

@Composable
fun App() {
    val apiClient = remember { VaultApiClient() }
    val authRepository = remember { AuthRepository(apiClient) }
    val vaultRepository = remember { VaultRepository(apiClient) }
    val securityRepository = remember { SecurityRepository(apiClient) }
    val adminRepository = remember { AdminRepository(apiClient) }
    val authViewModel = remember { AuthViewModel(authRepository) }
    val toast = remember { ToastState() }

    val user by authViewModel.session.collectAsState()

    VaultTheme {
        CompositionLocalProvider(LocalToast provides toast) {
            Box(Modifier.fillMaxSize()) {
                val signedIn = user
                if (signedIn == null) {
                    SignInScreen(authViewModel)
                } else {
                    // Recreate per-session state whenever the signed-in identity changes (login, impersonation).
                    key(signedIn.id, signedIn.role, signedIn.isSuperAdminImpersonation) {
                        SignedInApp(
                            user = signedIn,
                            authViewModel = authViewModel,
                            vaultRepository = vaultRepository,
                            securityRepository = securityRepository,
                            adminRepository = adminRepository
                        )
                    }
                }
                ToastHost(toast, Modifier.align(Alignment.TopCenter).statusBarsPadding())
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SignedInApp(
    user: User,
    authViewModel: AuthViewModel,
    vaultRepository: VaultRepository,
    securityRepository: SecurityRepository,
    adminRepository: AdminRepository
) {
    val toast = LocalToast.current
    val isImpersonating by authViewModel.isImpersonating.collectAsState()
    val tabs = remember(user.role) { tabsFor(user) }
    var tab by remember { mutableStateOf(tabs.first()) }
    var client by remember { mutableStateOf<User?>(null) }

    val vaultViewModel = remember { VaultViewModel(vaultRepository) }
    val securityViewModel = remember { SecurityViewModel(securityRepository, user.isSuperAdmin) }
    val adminViewModel = remember { AdminViewModel(adminRepository) }
    val clientViewModel = remember(client?.id) { client?.let { VaultViewModel(vaultRepository, ownerId = it.id) } }

    SystemBarIcons(darkBackground = LocalPageColors.current.isDark || isImpersonating)

    BackHandler(enabled = client != null || tab != tabs.first()) {
        if (client != null) client = null else tab = tabs.first()
    }

    Scaffold(
        containerColor = LocalPageColors.current.navBar,
        topBar = {
            Column {
                if (isImpersonating) {
                    ImpersonationBanner(user) {
                        authViewModel.stopImpersonating { toast.error(it) }
                    }
                }
                VaultTopBar(
                    user = user,
                    onBack = client?.let { { client = null } },
                    onLogout = authViewModel::logout
                )
            }
        },
        bottomBar = {
            if (client == null) {
                VaultBottomBar(tabs, tab, onSelect = { tab = it })
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val currentClient = client
            if (currentClient != null && clientViewModel != null) {
                ClientAccountsScreen(currentClient, user, clientViewModel)
            } else {
                when (tab) {
                    Tab.Vault -> VaultDashboardScreen(vaultViewModel, user)
                    Tab.Add -> AddAccountScreen(vaultViewModel, onSaved = { tab = Tab.Vault })
                    Tab.Users -> AdminUsersScreen(
                        viewer = user,
                        adminViewModel = adminViewModel,
                        onManageAccounts = { client = it },
                        onImpersonate = { target -> authViewModel.impersonate(target.id) }
                    )
                    Tab.Approvals -> SecurityCenterScreen(adminViewModel)
                    Tab.Security -> SecuritySettingsScreen(securityViewModel)
                    Tab.Profile -> ProfileScreen(user, securityViewModel, onLogout = authViewModel::logout)
                }
            }
        }
    }
}

/** Sticky navbar: gradient logo tile, "Vault", user name/role, avatar and sign-out. */
@Composable
private fun VaultTopBar(user: User, onBack: (() -> Unit)?, onLogout: () -> Unit) {
    val c = LocalPageColors.current
    Column(Modifier.background(c.navBar).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(VaultIcons.ChevronLeft, "Back", tint = c.text, modifier = Modifier.size(22.dp))
                }
            } else {
                Spacer(Modifier.width(4.dp))
                IconTile(VaultIcons.Lock, VaultBrush.NavLogo, size = 32.dp, corner = 8.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text("Vault", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 150.dp)) {
                Text(
                    user.name.ifBlank { user.email },
                    color = c.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    user.role.uppercase(),
                    color = if (c.isDark) Tw.Indigo400 else Tw.Indigo600,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (c.isDark) Tw.Indigo950 else Tw.Indigo100)
                    .border(1.dp, if (c.isDark) Tw.Indigo700 else Tw.Indigo200, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(user.initial, color = if (c.isDark) Tw.Indigo300 else Tw.Indigo700, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onLogout) {
                Icon(VaultIcons.Logout, "Sign out", tint = Tw.Slate400, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = if (c.isDark) Tw.Slate800 else Tw.Slate200)
    }
}

@Composable
private fun VaultBottomBar(tabs: List<Tab>, selected: Tab, onSelect: (Tab) -> Unit) {
    val c = LocalPageColors.current
    Column(Modifier.background(c.navBar)) {
        HorizontalDivider(color = if (c.isDark) Tw.Slate800 else Tw.Slate200)
        NavigationBar(containerColor = c.navBar, tonalElevation = 0.dp) {
            tabs.forEach { t ->
                NavigationBarItem(
                    selected = t == selected,
                    onClick = { onSelect(t) },
                    icon = { Icon(t.icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
                    label = { Text(t.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = if (c.isDark) Tw.Indigo300 else Tw.Indigo600,
                        selectedTextColor = if (c.isDark) Tw.Indigo300 else Tw.Indigo600,
                        indicatorColor = Tw.Indigo500.copy(alpha = if (c.isDark) 0.2f else 0.1f),
                        unselectedIconColor = Tw.Slate400,
                        unselectedTextColor = if (c.isDark) Tw.Slate400 else Tw.Slate500
                    )
                )
            }
        }
    }
}

/** "You are currently viewing as …" bar shown during a Super Admin impersonation session. */
@Composable
private fun ImpersonationBanner(user: User, onReturn: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF181E2C))
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(VaultIcons.Eye, null, tint = Tw.Slate300, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "Viewing as ${user.name}",
            color = Tw.Slate100,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        OutlineButton(
            "Return to Super Admin",
            onClick = onReturn,
            borderColor = Color.White.copy(alpha = 0.15f),
            contentColor = Tw.Slate100,
            background = Color.White.copy(alpha = 0.1f),
            height = 32.dp
        )
    }
}
