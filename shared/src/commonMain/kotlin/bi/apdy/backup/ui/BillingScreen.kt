package bi.apdy.backup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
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

/**
 * Super Admin "Plan & billing" (web /billing): current plan, the plans table, the Lumicash
 * payment form with the receipt photo, and payment history.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(repository: BillingRepository, onPlanChanged: () -> Unit) {
    val loader = rememberLoader(repository) { repository.status() }
    val status = loader.value
    var cycle by remember { mutableStateOf(BillingCycle.Monthly) }
    var chosen by remember { mutableStateOf<Plan?>(null) }

    // Tell the shell when the Owner has activated the plan, so the full navigation comes back.
    var lastActive by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(status?.active) {
        val active = status?.active ?: return@LaunchedEffect
        if (lastActive != null && lastActive != active) onPlanChanged()
        if (lastActive == null && active) onPlanChanged()
        lastActive = active
    }

    PageBackground {
        PullToRefreshBox(isRefreshing = loader.loading && status != null, onRefresh = { loader.reload() }) {
            LazyColumn(
                Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    PageHeader(
                        eyebrow = "Plan & billing",
                        title = if (status?.active == true) "Your plan is active" else "Choose a plan to start",
                        subtitle = if (status?.active == true) {
                            "Renew before it ends to keep your team signed in."
                        } else {
                            "Pay with Lumicash and send the receipt photo. Your team can sign in once the Owner confirms the payment."
                        }
                    )
                }

                loader.error?.let { item { PageBanner(it) } }

                when {
                    status == null && loader.loading -> item { LoadingCard("Loading your plan...") }
                    status == null -> item { EmptyCard("Plan details could not be loaded", "Pull down to try again.", VaultIcons.Card) }
                    else -> {
                        item { CurrentPlanCard(status) }
                        status.pendingPaymentId?.let { id ->
                            item {
                                PageBanner(
                                    "Payment #$id is waiting for the Owner's review. You'll get a notification when it's approved.",
                                    BannerKind.Warning
                                )
                            }
                        }

                        val form = chosen
                        if (form != null) {
                            item {
                                PaymentForm(
                                    repository = repository,
                                    plan = form,
                                    cycle = cycle,
                                    settings = status.paymentSettings,
                                    onCancel = { chosen = null },
                                    onSent = {
                                        chosen = null
                                        loader.reload(quiet = true)
                                    }
                                )
                            }
                        } else {
                            item {
                                Column {
                                    Text("Plans", color = LocalPageColors.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(10.dp))
                                    CycleToggle(cycle, { cycle = it }, Modifier.fillMaxWidth())
                                }
                            }
                            val currentPlanId = status.subscription?.plan?.id.takeIf { status.active }
                            items(status.plans, key = { it.id }) { plan ->
                                PlanCard(
                                    plan = plan,
                                    cycle = cycle,
                                    current = plan.id == currentPlanId,
                                    selected = plan.id == currentPlanId,
                                    actionLabel = when {
                                        status.pendingPaymentId != null -> null
                                        plan.id == currentPlanId -> "Renew ${cycle.label.lowercase()}"
                                        else -> "Choose ${plan.name}"
                                    },
                                    onAction = { chosen = plan }
                                )
                            }
                        }

                        if (status.payments.isNotEmpty()) {
                            item {
                                Text("Payment history", color = LocalPageColors.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            items(status.payments, key = { "p${it.id}" }) { PaymentHistoryCard(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentPlanCard(status: BillingStatus) {
    val c = LocalPageColors.current
    val sub = status.subscription
    VaultCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                VaultIcons.Card,
                background = if (status.active) Tw.Emerald400.copy(alpha = 0.15f) else Tw.Amber500.copy(alpha = 0.15f),
                tint = if (status.active) Tw.Emerald600 else Tw.Amber500
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        status.active && sub != null -> "${sub.plan?.name ?: "Plan"} · ${BillingCycle.from(sub.billingCycle).label}"
                        sub != null -> "${sub.plan?.name ?: "Your plan"} ended"
                        else -> "No active plan"
                    },
                    color = c.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    when {
                        status.active && sub != null -> "Ends ${formatServerDate(sub.expiresAt)} · ${sub.daysLeft} day${if (sub.daysLeft == 1) "" else "s"} left"
                        sub != null -> "Ended ${formatServerDate(sub.expiresAt)}. Your Admins and users can't sign in."
                        else -> "Choose a plan below to unlock your workspace."
                    },
                    color = c.textSubtle,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
        if (status.active) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val plan = sub?.plan
                CountTile("${status.usage.admins}/${plan?.maxAdmins ?: "∞"}", "Admins", Modifier.weight(1f))
                CountTile("${status.usage.users}", "Users", Modifier.weight(1f))
                CountTile("${plan?.maxAccountsPerUser ?: 5}", "Accounts/user", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PaymentForm(
    repository: BillingRepository,
    plan: Plan,
    cycle: BillingCycle,
    settings: PaymentSettings,
    onCancel: () -> Unit,
    onSent: () -> Unit
) {
    val c = LocalPageColors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val pickPhoto = rememberImagePicker(
        onPicked = { if (it != null) { photo = it; error = null } },
        onError = { error = it }
    )

    VaultCard {
        Eyebrow("Pay with Lumicash", c.accent)
        Spacer(Modifier.height(4.dp))
        Text("${plan.name} · ${cycle.label}", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(formatMoney(plan.price(cycle), plan.currency), color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(14.dp))

        Text("1. Send the amount to", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        if (settings.lumicashNumber.isBlank() && settings.lumicashAgentNumber.isBlank()) {
            PageBanner("The Owner has not added a Lumicash number yet. Contact them before paying.", BannerKind.Warning)
        }
        if (settings.lumicashNumber.isNotBlank()) {
            CopyRow("Lumicash number", settings.lumicashNumber, settings.lumicashAccountName.takeIf { it.isNotBlank() })
        }
        if (settings.lumicashAgentNumber.isNotBlank()) {
            CopyRow("Lumicash agent number", settings.lumicashAgentNumber, null)
        }
        if (settings.contactEmail.isNotBlank()) {
            CopyRow("Owner's email", settings.contactEmail, null)
        }
        if (settings.paymentInstructions.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(settings.paymentInstructions, color = c.textMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }

        Spacer(Modifier.height(16.dp))
        Text("2. Tell us about the payment", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        error?.let { PageBanner(it); Spacer(Modifier.height(10.dp)) }
        PageTextField(
            "Phone number you paid from",
            phone,
            { phone = it.filter { ch -> ch.isDigit() || ch in "+ -" }.take(20) },
            placeholder = "+257 79 000 000",
            required = true,
            keyboardType = KeyboardType.Phone
        )
        Spacer(Modifier.height(12.dp))
        PageTextField("Transaction ID", reference, { reference = it.take(80) }, placeholder = "From the Lumicash SMS", optional = true)

        Spacer(Modifier.height(16.dp))
        Text("3. Photo of the payment", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        val current = photo
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, if (current != null) Tw.Indigo500 else c.cardBorder, RoundedCornerShape(14.dp))
                .background(if (c.isDark) Tw.Slate900 else Tw.Slate50)
                .clickable(onClick = pickPhoto),
            contentAlignment = Alignment.Center
        ) {
            if (current != null) {
                DataUrlImage(current, "Payment photo", Modifier.fillMaxWidth().heightIn(max = 280.dp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                    Icon(VaultIcons.Photo, null, tint = c.textSubtle, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (imagePickerSupported) "Tap to choose the screenshot or photo" else "Photo upload is not available on this device",
                        color = c.textSubtle,
                        fontSize = 13.sp
                    )
                }
            }
        }
        if (current != null) {
            Spacer(Modifier.height(6.dp))
            TextLink("Choose another photo", onClick = pickPhoto, color = c.accent)
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SolidButton(
                if (sending) "Sending..." else "Send payment",
                onClick = {
                    val image = photo
                    when {
                        phone.count { it.isDigit() } < 6 -> error = "Enter the phone number you paid from."
                        image == null -> error = "Add a photo of the payment."
                        else -> scope.launch {
                            sending = true
                            error = null
                            try {
                                val result = repository.submitPayment(
                                    SubmitPaymentRequest(plan.id, cycle.apiValue, phone.trim(), reference.trim().ifBlank { null }, image)
                                )
                                toast.success(result.message.ifBlank { "Payment sent for review" })
                                onSent()
                            } catch (e: Exception) {
                                error = e.toUserMessage("The payment could not be sent. Try again.")
                            } finally {
                                sending = false
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                loading = sending
            )
            OutlineButton("Back", onCancel, modifier = Modifier.weight(1f), borderColor = c.cardBorder, contentColor = c.textMuted)
        }
    }
}

@Composable
private fun CopyRow(label: String, value: String, hint: String?) {
    val c = LocalPageColors.current
    val clipboard = LocalClipboardManager.current
    val toast = LocalToast.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Tw.Slate800 else Tw.Indigo50)
            .clickable {
                clipboard.setText(AnnotatedString(value))
                toast.success("$label copied")
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = c.textSubtle, fontSize = 11.sp)
            Text(value, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            if (hint != null) Text(hint, color = c.textSubtle, fontSize = 11.sp)
        }
        Icon(VaultIcons.Copy, "Copy", tint = c.accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PaymentHistoryCard(payment: PlanPayment) {
    val c = LocalPageColors.current
    VaultCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${payment.planName} · ${BillingCycle.from(payment.billingCycle).label}",
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(formatMoney(payment.amount, payment.currency), color = c.textMuted, fontSize = 13.sp)
            }
            PaymentStatusBadge(payment.status)
        }
        Spacer(Modifier.height(6.dp))
        InfoLine("Sent", formatServerDate(payment.createdAt))
        payment.transactionRef?.let { InfoLine("Transaction", it) }
        payment.ownerNote?.takeIf { it.isNotBlank() }?.let { InfoLine("Owner's note", it) }
    }
}
