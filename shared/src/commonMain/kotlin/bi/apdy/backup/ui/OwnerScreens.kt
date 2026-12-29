package bi.apdy.backup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.*
import bi.apdy.backup.data.repository.BillingRepository
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import kotlinx.coroutines.launch

/** Shared scaffold of the Owner tabs: page background, pull to refresh and a header. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerPage(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    PageBackground {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh) {
            LazyColumn(
                Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Payments
// ---------------------------------------------------------------------------

/** Owner console, Payments tab: counters, notifications, and payment review with the receipt photo. */
@Composable
fun OwnerPaymentsScreen(repository: BillingRepository) {
    var filter by remember { mutableStateOf("pending") }
    val overview = rememberLoader(repository) { repository.overview() }
    val payments = rememberLoader(repository, filter) { repository.payments(filter.takeIf { it != "all" }) }
    val notifications = rememberLoader(repository) { repository.ownerNotifications() }
    var reviewing by remember { mutableStateOf<PlanPayment?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    val refreshAll = {
        overview.reload(quiet = true)
        payments.reload(quiet = true)
        notifications.reload(quiet = true)
    }

    OwnerPage(refreshing = payments.loading && payments.value != null, onRefresh = refreshAll) {
        item {
            PageHeader("Owner console", "Payments", "Check each Lumicash receipt, then approve it to activate the plan.") {
                val o = overview.value
                if (o != null) {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CountTile("${o.pendingPayments}", "To review", Modifier.weight(1f))
                        CountTile("${o.activeSubscriptions}", "Active plans", Modifier.weight(1f))
                        CountTile("${o.superAdmins}", "Super Admins", Modifier.weight(1f))
                    }
                }
            }
        }

        item { NotificationsCard(repository, notifications, showNotifications) { showNotifications = !showNotifications } }

        item {
            ChipRow(
                listOf("pending" to "To review", "approved" to "Approved", "rejected" to "Rejected", "all" to "All"),
                filter
            ) { filter = it }
        }

        payments.error?.let { item { PageBanner(it) } }
        val list = payments.value
        when {
            list == null && payments.loading -> item { LoadingCard("Loading payments...") }
            list.isNullOrEmpty() -> item {
                EmptyCard(
                    if (filter == "pending") "Nothing to review" else "No payments here",
                    "New Lumicash payments appear here and you also get a notification.",
                    VaultIcons.Card
                )
            }
            else -> items(list, key = { it.id }) { payment ->
                OwnerPaymentCard(payment, onOpen = { reviewing = payment })
            }
        }
    }

    reviewing?.let { payment ->
        ReviewDialog(repository, payment, onDismiss = { reviewing = null }, onDone = {
            reviewing = null
            refreshAll()
        })
    }
}

@Composable
private fun OwnerPaymentCard(payment: PlanPayment, onOpen: () -> Unit) {
    val c = LocalPageColors.current
    VaultCard(Modifier.clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(payment.superAdmin?.name?.firstOrNull()?.uppercase() ?: "?", size = 40.dp, corner = 12.dp, fontSize = 15)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(payment.superAdmin?.name ?: "Super Admin", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(payment.superAdmin?.email ?: "", color = c.textSubtle, fontSize = 12.sp)
            }
            PaymentStatusBadge(payment.status)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "${payment.planName} · ${BillingCycle.from(payment.billingCycle).label} · ${formatMoney(payment.amount, payment.currency)}",
            color = c.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        InfoLine("Paid from", payment.payerPhone)
        payment.transactionRef?.let { InfoLine("Transaction", it) }
        InfoLine("Sent", formatServerDate(payment.createdAt))
        Spacer(Modifier.height(6.dp))
        TextLink(if (payment.status == "pending") "View photo and review" else "View photo", onClick = onOpen, color = c.accent)
    }
}

@Composable
private fun ReviewDialog(repository: BillingRepository, payment: PlanPayment, onDismiss: () -> Unit, onDone: () -> Unit) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val proof = rememberLoader(payment.id) { repository.paymentProof(payment.id) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun review(approve: Boolean) {
        if (!approve && note.isBlank()) {
            error = "Tell the Super Admin why the payment was rejected."
            return
        }
        scope.launch {
            busy = true
            error = null
            try {
                if (approve) {
                    val result = repository.approve(payment.id, note.trim())
                    toast.success("Plan active until ${formatServerDate(result.expiresAt)}")
                } else {
                    repository.reject(payment.id, note.trim())
                    toast.success("Payment rejected")
                }
                onDone()
            } catch (e: Exception) {
                error = e.toUserMessage("Could not save the review. Try again.")
            } finally {
                busy = false
            }
        }
    }

    HeaderDialog("Payment #${payment.id}", onDismiss = onDismiss, icon = VaultIcons.Card) {
        Text(
            "${payment.superAdmin?.name ?: "Super Admin"} · ${payment.planName} ${BillingCycle.from(payment.billingCycle).label.lowercase()}",
            color = c.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
        Text(formatMoney(payment.amount, payment.currency) + " from " + payment.payerPhone, color = c.textMuted, fontSize = 13.sp)
        when {
            proof.value != null -> DataUrlImage(proof.value!!, "Payment photo", Modifier.fillMaxWidth().heightIn(max = 420.dp))
            proof.loading -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Tw.Indigo500)
            }
            else -> PageBanner(proof.error ?: "The photo could not be loaded.")
        }
        error?.let { PageBanner(it) }
        if (payment.status == "pending") {
            PageTextField("Note", note, { note = it.take(500) }, placeholder = "Required when rejecting", optional = true, minLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SolidButton("Approve", { review(true) }, Modifier.weight(1f), color = Tw.Emerald600, loading = busy)
                SolidButton("Reject", { review(false) }, Modifier.weight(1f), color = Tw.Red600, enabled = !busy)
            }
        } else {
            payment.ownerNote?.takeIf { it.isNotBlank() }?.let { InfoLine("Note", it) }
            payment.reviewedAt?.let { InfoLine("Reviewed", formatServerDate(it)) }
        }
    }
}

@Composable
private fun NotificationsCard(
    repository: BillingRepository,
    loader: Loader<List<VaultNotification>>,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val c = LocalPageColors.current
    val scope = rememberCoroutineScope()
    val list = loader.value.orEmpty()
    val unread = list.count { it.readAt == null }
    VaultCard {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
            IconTile(VaultIcons.Bell, background = Tw.Indigo500.copy(alpha = 0.12f), tint = c.accent, size = 38.dp, corner = 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Notifications", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(if (unread > 0) "$unread unread" else "All caught up", color = c.textSubtle, fontSize = 12.sp)
            }
            Text(if (expanded) "Hide" else "Show", color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            if (list.isEmpty()) {
                Text("No notifications yet.", color = c.textSubtle, fontSize = 13.sp)
            }
            list.take(30).forEach { n ->
                HorizontalDivider(color = c.divider, modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = n.readAt == null) {
                        scope.launch {
                            runCatching { repository.markOwnerNotificationRead(n.id) }
                            loader.reload(quiet = true)
                        }
                    },
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape)
                            .background(if (n.readAt == null) Tw.Indigo500 else c.divider)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(n.title ?: "Notification", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        n.message?.let { Text(it, color = c.textMuted, fontSize = 12.sp, lineHeight = 17.sp) }
                        Text(formatServerDate(n.createdAt), color = c.textSubtle, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Teams (Super Admins)
// ---------------------------------------------------------------------------

/** Owner console, Teams tab: every Super Admin with plan, end date and team size. */
@Composable
fun OwnerTeamsScreen(repository: BillingRepository) {
    val teams = rememberLoader(repository) { repository.superAdmins() }
    val plans = rememberLoader(repository) { repository.ownerPlans() }
    var managing by remember { mutableStateOf<SuperAdminSummary?>(null) }

    OwnerPage(refreshing = teams.loading && teams.value != null, onRefresh = { teams.reload(quiet = true) }) {
        item {
            val list = teams.value.orEmpty()
            PageHeader("Owner console", "Super Admins", "Activate, extend or end a Super Admin's plan.") {
                if (list.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CountTile("${list.size}", "Super Admins", Modifier.weight(1f))
                        CountTile("${list.count { it.active }}", "Active", Modifier.weight(1f))
                        CountTile("${list.count { !it.active }}", "Locked", Modifier.weight(1f))
                    }
                }
            }
        }
        teams.error?.let { item { PageBanner(it) } }
        val list = teams.value
        when {
            list == null && teams.loading -> item { LoadingCard("Loading Super Admins...") }
            list.isNullOrEmpty() -> item {
                EmptyCard("No Super Admins yet", "People who sign up appear here.", VaultIcons.Users)
            }
            else -> items(list, key = { it.id }) { sa -> TeamCard(sa) { managing = sa } }
        }
    }

    managing?.let { sa ->
        ManagePlanDialog(repository, sa, plans.value.orEmpty(), onDismiss = { managing = null }, onDone = {
            managing = null
            teams.reload(quiet = true)
        })
    }
}

@Composable
private fun TeamCard(sa: SuperAdminSummary, onManage: () -> Unit) {
    val c = LocalPageColors.current
    VaultCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(sa.name.firstOrNull()?.uppercase() ?: "?", size = 40.dp, corner = 12.dp, fontSize = 15)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(sa.name, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(sa.email, color = c.textSubtle, fontSize = 12.sp)
            }
            StatusBadge(sa.active)
        }
        Spacer(Modifier.height(10.dp))
        InfoLine("Plan", sa.plan?.let { "${it.name} · ${BillingCycle.from(sa.billingCycle).label}" } ?: "None")
        InfoLine(if (sa.active) "Ends" else "Ended", formatServerDate(sa.expiresAt))
        InfoLine("Team", "${sa.usage.admins} admin${if (sa.usage.admins == 1) "" else "s"}, ${sa.usage.users} user${if (sa.usage.users == 1) "" else "s"}")
        Spacer(Modifier.height(10.dp))
        SolidButton("Manage plan", onManage, Modifier.fillMaxWidth(), color = if (c.isDark) Tw.Slate700 else Tw.Slate800, height = 40.dp)
    }
}

@Composable
private fun StatusBadge(active: Boolean) {
    val c = LocalPageColors.current
    if (active) Badge("Active", Tw.Emerald400.copy(alpha = 0.15f), if (c.isDark) Tw.Emerald300 else Tw.Emerald700)
    else Badge("Locked", Tw.Red500.copy(alpha = 0.12f), if (c.isDark) Tw.Red300 else Tw.Red700)
}

@Composable
private fun ManagePlanDialog(
    repository: BillingRepository,
    sa: SuperAdminSummary,
    plans: List<Plan>,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var planId by remember { mutableStateOf(sa.plan?.id ?: plans.firstOrNull()?.id) }
    var cycle by remember { mutableStateOf(BillingCycle.from(sa.billingCycle)) }
    var confirmEnd by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun act(block: suspend () -> String) {
        scope.launch {
            busy = true
            error = null
            try {
                toast.success(block())
                onDone()
            } catch (e: Exception) {
                error = e.toUserMessage("Could not change the plan. Try again.")
            } finally {
                busy = false
            }
        }
    }

    HeaderDialog(sa.name, onDismiss = onDismiss, icon = VaultIcons.Users) {
        Text(
            "Activating the same plan adds a period after the current one. Another plan replaces it from today.",
            color = c.textMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        error?.let { PageBanner(it) }
        ChipRow(plans.map { "${it.id}" to it.name }, "$planId") { planId = it.toIntOrNull() }
        CycleToggle(cycle, { cycle = it }, Modifier.fillMaxWidth())
        SolidButton(
            if (sa.active && sa.plan?.id == planId) "Extend by one ${if (cycle == BillingCycle.Yearly) "year" else "month"}" else "Activate plan",
            onClick = {
                val id = planId ?: return@SolidButton
                act {
                    repository.grant(sa.id, id, cycle)
                    "Plan updated for ${sa.name}"
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = busy,
            enabled = planId != null
        )
        if (sa.active) {
            if (confirmEnd) {
                PageBanner("${sa.name}'s Admins and users will be signed out and can't sign in until a plan is active again.", BannerKind.Warning)
                DialogButtons(
                    "End plan now",
                    onConfirm = { act { repository.deactivate(sa.id); "Plan ended for ${sa.name}" } },
                    onCancel = { confirmEnd = false },
                    confirmColor = Tw.Red600,
                    loading = busy,
                    darkCancel = c.isDark
                )
            } else {
                OutlineButton(
                    "End plan",
                    { confirmEnd = true },
                    Modifier.fillMaxWidth(),
                    borderColor = Tw.Red500.copy(alpha = 0.4f),
                    contentColor = Tw.Red500
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Plans, prices and Lumicash details
// ---------------------------------------------------------------------------

/** Owner console, Plans tab: plan prices and limits, then the Lumicash numbers Super Admins pay to. */
@Composable
fun OwnerPlansScreen(repository: BillingRepository) {
    val plans = rememberLoader(repository) { repository.ownerPlans() }
    val settings = rememberLoader(repository) { repository.paymentSettings() }

    OwnerPage(refreshing = plans.loading && plans.value != null, onRefresh = {
        plans.reload(quiet = true)
        settings.reload(quiet = true)
    }) {
        item {
            PageHeader("Owner console", "Plans & payment details", "Set the monthly and yearly prices, and where Super Admins send Lumicash payments.")
        }
        item {
            val s = settings.value
            when {
                s != null -> LumicashSettingsCard(repository, s) { settings.reload(quiet = true) }
                settings.loading -> LoadingCard("Loading payment details...")
                else -> PageBanner(settings.error ?: "Payment details could not be loaded.")
            }
        }
        plans.error?.let { item { PageBanner(it) } }
        val list = plans.value
        when {
            list == null && plans.loading -> item { LoadingCard("Loading plans...") }
            list != null -> items(list, key = { it.id }) { plan ->
                PlanEditorCard(repository, plan) { plans.reload(quiet = true) }
            }
        }
    }
}

@Composable
private fun PlanEditorCard(repository: BillingRepository, plan: Plan, onSaved: () -> Unit) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var name by remember(plan) { mutableStateOf(plan.name) }
    var monthly by remember(plan) { mutableStateOf(plan.monthlyPrice.toString()) }
    var yearly by remember(plan) { mutableStateOf(plan.yearlyPrice.toString()) }
    var currency by remember(plan) { mutableStateOf(plan.currency) }
    var admins by remember(plan) { mutableStateOf(plan.maxAdmins?.toString() ?: "") }
    var users by remember(plan) { mutableStateOf(plan.maxUsersPerAdmin?.toString() ?: "") }
    var accounts by remember(plan) { mutableStateOf(plan.maxAccountsPerUser.toString()) }
    var active by remember(plan) { mutableStateOf(plan.isActive) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val digits = { v: String -> v.filter(Char::isDigit).take(9) }

    VaultCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(plan.name, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(if (active) "Offered" else "Hidden", color = c.textSubtle, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = active,
                onCheckedChange = { active = it },
                colors = SwitchDefaults.colors(checkedTrackColor = Tw.Indigo600)
            )
        }
        Spacer(Modifier.height(10.dp))
        error?.let { PageBanner(it); Spacer(Modifier.height(10.dp)) }
        PageTextField("Name", name, { name = it.take(40) }, required = true)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PageTextField("Monthly price", monthly, { monthly = digits(it) }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            PageTextField("Yearly price", yearly, { yearly = digits(it) }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        PageTextField("Currency", currency, { currency = it.uppercase().filter(Char::isLetter).take(3) })
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PageTextField("Admins", admins, { admins = digits(it) }, placeholder = "Unlimited", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            PageTextField("Users/admin", users, { users = digits(it) }, placeholder = "Unlimited", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            PageTextField("Accounts/user", accounts, { accounts = digits(it) }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
        Text("Leave Admins or Users empty for unlimited.", color = c.textSubtle, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        SolidButton(
            if (saving) "Saving..." else "Save ${plan.name}",
            onClick = {
                scope.launch {
                    saving = true
                    error = null
                    try {
                        repository.updatePlan(
                            plan.id,
                            PlanUpdate(
                                name = name.trim(),
                                monthlyPrice = monthly.toLongOrNull() ?: 0,
                                yearlyPrice = yearly.toLongOrNull() ?: 0,
                                currency = currency,
                                maxAdmins = admins.toIntOrNull(),
                                maxUsersPerAdmin = users.toIntOrNull(),
                                maxAccountsPerUser = accounts.toIntOrNull() ?: 5,
                                isActive = active
                            )
                        )
                        toast.success("${name.trim()} saved")
                        onSaved()
                    } catch (e: Exception) {
                        error = e.toUserMessage("Could not save the plan.")
                    } finally {
                        saving = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = saving
        )
    }
}

@Composable
private fun LumicashSettingsCard(repository: BillingRepository, initial: PaymentSettings, onSaved: () -> Unit) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var number by remember(initial) { mutableStateOf(initial.lumicashNumber) }
    var agent by remember(initial) { mutableStateOf(initial.lumicashAgentNumber) }
    var accountName by remember(initial) { mutableStateOf(initial.lumicashAccountName) }
    var email by remember(initial) { mutableStateOf(initial.contactEmail) }
    var instructions by remember(initial) { mutableStateOf(initial.paymentInstructions) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val phone = { v: String -> v.filter { it.isDigit() || it in "+ -" }.take(20) }

    VaultCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(VaultIcons.Phone, background = Tw.Indigo500.copy(alpha = 0.12f), tint = c.accent, size = 38.dp, corner = 12.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Lumicash payment details", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Shown to Super Admins when they pay.", color = c.textSubtle, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        error?.let { PageBanner(it); Spacer(Modifier.height(10.dp)) }
        PageTextField("Lumicash number", number, { number = phone(it) }, placeholder = "+257 79 000 000", keyboardType = KeyboardType.Phone)
        Spacer(Modifier.height(10.dp))
        PageTextField("Agent number", agent, { agent = phone(it) }, placeholder = "Lumicash agent code", optional = true, keyboardType = KeyboardType.Phone)
        Spacer(Modifier.height(10.dp))
        PageTextField("Account name", accountName, { accountName = it.take(80) }, placeholder = "Name shown in Lumicash", optional = true)
        Spacer(Modifier.height(10.dp))
        PageTextField("Contact email", email, { email = it.trim().take(120) }, placeholder = "Where payment emails go", keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(10.dp))
        PageTextField("Instructions", instructions, { instructions = it.take(500) }, placeholder = "Anything to know before paying", optional = true, minLines = 2)
        Spacer(Modifier.height(12.dp))
        SolidButton(
            if (saving) "Saving..." else "Save payment details",
            onClick = {
                scope.launch {
                    saving = true
                    error = null
                    try {
                        repository.savePaymentSettings(
                            PaymentSettings(number.trim(), agent.trim(), accountName.trim(), email.trim(), instructions.trim())
                        )
                        toast.success("Payment details saved")
                        onSaved()
                    } catch (e: Exception) {
                        error = e.toUserMessage("Could not save the payment details.")
                    } finally {
                        saving = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = saving
        )
    }
}
