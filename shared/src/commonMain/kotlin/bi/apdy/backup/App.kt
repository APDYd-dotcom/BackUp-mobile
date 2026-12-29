package bi.apdy.backup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import bi.apdy.backup.data.repository.BillingRepository
import bi.apdy.backup.data.repository.SecurityRepository
import bi.apdy.backup.data.repository.VaultRepository
import bi.apdy.backup.ui.*
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.ui.theme.VaultBrush
import bi.apdy.backup.ui.theme.VaultTheme
import bi.apdy.backup.update.AppUpdateController
import bi.apdy.backup.update.UpdateDialog
import bi.apdy.backup.update.rememberAppInstaller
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
    Billing("Plan", VaultIcons.Card),
    Payments("Payments", VaultIcons.Card),
    Teams("Teams", VaultIcons.Users),
    Plans("Plans", VaultIcons.Grid),
    Security("Security", VaultIcons.Lock),
    Profile("Profile", VaultIcons.User)
}

private fun tabsFor(user: User, planActive: Boolean): List<Tab> = when {
    user.isOwner -> listOf(Tab.Payments, Tab.Teams, Tab.Plans, Tab.Security, Tab.Profile)
    // A Super Admin without a plan can only choose and pay for one (the web /billing redirect).
    user.isSuperAdmin && !user.isSuperAdminImpersonation && !planActive -> listOf(Tab.Billing, Tab.Security, Tab.Profile)
    user.isSuperAdmin -> listOf(Tab.Users, Tab.Approvals, Tab.Billing, Tab.Profile)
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
    val billingRepository = remember { BillingRepository(apiClient) }
    val authViewModel = remember { AuthViewModel(authRepository) }
    DisposableEffect(apiClient, authViewModel) {
        apiClient.onSessionExpired = { authViewModel.onSessionExpired() }
        apiClient.onPlanBlocked = { authViewModel.onPlanBlocked(it) }
        onDispose {
            apiClient.onSessionExpired = null
            apiClient.onPlanBlocked = null
        }
    }
    val toast = remember { ToastState() }
    val installer = rememberAppInstaller()
    val updates = remember(installer) { installer?.let { AppUpdateController(apiClient, it) } }
    LaunchedEffect(updates) { updates?.check() }

    val user by authViewModel.session.collectAsState()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    VaultTheme {
        CompositionLocalProvider(LocalToast provides toast, LocalSplashVisible provides showSplash) {
            Box(Modifier.fillMaxSize()) {
                val signedIn = user
                if (signedIn == null) {
                    SignInScreen(authViewModel, billingRepository)
                } else {
                    // Recreate per-session state whenever the signed-in identity changes (login, impersonation).
                    key(signedIn.id, signedIn.role, signedIn.isSuperAdminImpersonation) {
                        SignedInApp(
                            user = signedIn,
                            authViewModel = authViewModel,
                            vaultRepository = vaultRepository,
                            securityRepository = securityRepository,
                            adminRepository = adminRepository,
                            billingRepository = billingRepository
                        )
                    }
                }
                ToastHost(toast, Modifier.align(Alignment.TopCenter).statusBarsPadding())
                if (updates != null && !showSplash) UpdateDialog(updates)
                AnimatedVisibility(
                    visible = showSplash,
                    enter = EnterTransition.None,
                    exit = fadeOut(tween(450)) + scaleOut(tween(450), targetScale = 1.06f)
                ) {
                    VaultSplashScreen(onFinished = { showSplash = false })
                }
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
    adminRepository: AdminRepository,
    billingRepository: BillingRepository
) {
    val toast = LocalToast.current
    val isImpersonating by authViewModel.isImpersonating.collectAsState()
    val plan by authViewModel.plan.collectAsState()
    // Unknown plan state (null) is treated as active; a 402 flips it.
    val planActive = plan?.active != false
    val tabs = remember(user.role, planActive) { tabsFor(user, planActive) }
    var tab by remember(tabs) { mutableStateOf(tabs.first()) }
    var client by remember { mutableStateOf<User?>(null) }

    val vaultViewModel = remember { VaultViewModel(vaultRepository) }
    val securityViewModel = remember { SecurityViewModel(securityRepository, user.hasMasterKey) }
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
                    insetStatusBar = !isImpersonating,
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
                    Tab.Billing -> BillingScreen(billingRepository, onPlanChanged = authViewModel::refreshPlan)
                    Tab.Payments -> OwnerPaymentsScreen(billingRepository)
                    Tab.Teams -> OwnerTeamsScreen(billingRepository)
                    Tab.Plans -> OwnerPlansScreen(billingRepository)
                    Tab.Security -> SecuritySettingsScreen(securityViewModel)
                    Tab.Profile -> ProfileScreen(user, securityViewModel, onProfileChanged = authViewModel::refreshProfile, onLogout = authViewModel::logout)
                }
            }
        }
    }
}

private fun roleLabel(user: User): String = when {
    user.isOwner -> "Owner"
    user.isSuperAdmin -> "Super Admin"
    user.isAdmin -> "Admin"
    else -> "Client"
}

/** Compact navbar: logo, "Vault" with the workspace role, and an avatar that opens the account menu. */
@Composable
private fun VaultTopBar(user: User, onBack: (() -> Unit)?, insetStatusBar: Boolean, onLogout: () -> Unit) {
    val c = LocalPageColors.current
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.background(c.navBar).then(if (insetStatusBar) Modifier.statusBarsPadding() else Modifier)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(VaultIcons.ChevronLeft, "Back", tint = c.text, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(8.dp))
                VaultLogo(size = 34.dp)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (onBack != null) "Client vault" else "Vault",
                    color = c.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${roleLabel(user)} workspace",
                    color = if (c.isDark) Tw.Indigo300 else Tw.Indigo600,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(if (c.isDark) Tw.Slate800 else Tw.Slate100)
                        .clickable { menuOpen = true }
                        .padding(start = 4.dp, top = 4.dp, bottom = 4.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(VaultBrush.Avatar),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(user.initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        user.name.ifBlank { user.email }.substringBefore(' '),
                        color = c.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 96.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(VaultIcons.ChevronDown, null, tint = c.textSubtle, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = c.card,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, c.cardBorder)
                ) {
                    Row(
                        Modifier.widthIn(min = 220.dp, max = 280.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(user.initial, size = 40.dp, corner = 12.dp, fontSize = 15)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f, fill = false)) {
                            Text(
                                user.name.ifBlank { "Signed in" },
                                color = c.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(user.email, color = c.textSubtle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(6.dp))
                            Badge(
                                roleLabel(user),
                                background = Tw.Indigo500.copy(alpha = if (c.isDark) 0.2f else 0.1f),
                                foreground = if (c.isDark) Tw.Indigo300 else Tw.Indigo700
                            )
                        }
                    }
                    HorizontalDivider(color = c.divider, modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = { Text("Sign out", color = Tw.Red500, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(VaultIcons.Logout, null, tint = Tw.Red500, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onLogout() }
                    )
                }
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
                    label = { Text(t.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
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
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(VaultIcons.Eye, null, tint = Tw.Slate300, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "Viewing as ${user.name.ifBlank { user.email }}",
            color = Tw.Slate100,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        OutlineButton(
            "Return",
            onClick = onReturn,
            borderColor = Color.White.copy(alpha = 0.15f),
            contentColor = Tw.Slate100,
            background = Color.White.copy(alpha = 0.1f),
            height = 30.dp
        )
    }
}
