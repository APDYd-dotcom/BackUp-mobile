package bi.apdy.backup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.*
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Result of a screen's load: the value, whether it is loading, and a friendly error. */
class Loader<T>(private val scope: CoroutineScope, private val fetch: suspend () -> T) {
    var value by mutableStateOf<T?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun reload(quiet: Boolean = false) {
        scope.launch {
            if (!quiet) loading = true
            try {
                value = fetch()
                error = null
            } catch (e: Exception) {
                error = e.toUserMessage("Could not load this page. Pull down to try again.")
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun <T> rememberLoader(vararg keys: Any?, fetch: suspend () -> T): Loader<T> {
    val scope = rememberCoroutineScope()
    val loader = remember(*keys) { Loader(scope, fetch) }
    LaunchedEffect(loader) { loader.reload() }
    return loader
}

/** Monthly / Yearly segmented switch. */
@Composable
fun CycleToggle(cycle: BillingCycle, onChange: (BillingCycle) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalPageColors.current
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Tw.Slate800 else Tw.Slate100)
            .padding(4.dp)
    ) {
        BillingCycle.entries.forEach { option ->
            val selected = option == cycle
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) (if (c.isDark) Tw.Indigo600 else Color.White) else Color.Transparent)
                    .clickable { onChange(option) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option.label,
                    color = when {
                        selected && c.isDark -> Color.White
                        selected -> Tw.Indigo700
                        else -> c.textSubtle
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** One plan with its limits and price, like a column of the web plans table. */
@Composable
fun PlanCard(
    plan: Plan,
    cycle: BillingCycle,
    current: Boolean,
    selected: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val c = LocalPageColors.current
    val price = plan.price(cycle)
    val border = if (selected) Tw.Indigo500 else c.cardBorder
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(plan.name, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (current) {
                Badge("Current", Tw.Emerald400.copy(alpha = 0.15f), if (c.isDark) Tw.Emerald300 else Tw.Emerald700)
            }
        }
        if (plan.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(plan.description, color = c.textSubtle, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(12.dp))
        if (price > 0) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(formatMoney(price, plan.currency), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(6.dp))
                Text(cycle.period, color = c.textSubtle, fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
        } else {
            Text("Price coming soon", color = c.textSubtle, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
        LimitRow(VaultIcons.Shield, limitLabel(plan.maxAdmins, "admin"))
        LimitRow(VaultIcons.Users, limitLabel(plan.maxUsersPerAdmin, "user") + " per admin")
        LimitRow(VaultIcons.Key, limitLabel(plan.maxAccountsPerUser, "account") + " per user")
        if (actionLabel != null) {
            Spacer(Modifier.height(14.dp))
            SolidButton(
                actionLabel,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
                color = if (selected) Tw.Indigo600 else if (c.isDark) Tw.Slate700 else Tw.Slate800,
                enabled = price > 0
            )
        }
    }
}

@Composable
private fun LimitRow(icon: ImageVector, text: String) {
    val c = LocalPageColors.current
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (c.isDark) Tw.Indigo300 else Tw.Indigo600, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = c.textMuted, fontSize = 13.sp)
    }
}

@Composable
fun PaymentStatusBadge(status: String) {
    val c = LocalPageColors.current
    val (label, bg, fg) = when (status) {
        "approved" -> Triple("Approved", Tw.Emerald400.copy(alpha = 0.15f), if (c.isDark) Tw.Emerald300 else Tw.Emerald700)
        "rejected" -> Triple("Rejected", Tw.Red500.copy(alpha = 0.12f), if (c.isDark) Tw.Red300 else Tw.Red700)
        else -> Triple("Waiting for review", Tw.Amber500.copy(alpha = 0.15f), if (c.isDark) Tw.Amber200 else Color(0xFFB45309))
    }
    Badge(label, bg, fg)
}

/** Small "label: value" line used in payment and team cards. */
@Composable
fun InfoLine(label: String, value: String) {
    val c = LocalPageColors.current
    Row(Modifier.padding(vertical = 2.dp)) {
        Text("$label  ", color = c.textSubtle, fontSize = 12.sp)
        Text(value, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Two-tone count tile for the console headers. */
@Composable
fun CountTile(value: String, label: String, modifier: Modifier = Modifier) {
    val c = LocalPageColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (c.isDark) Tw.Slate900.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.8f))
            .border(1.dp, c.headerBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(value, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = c.textSubtle, fontSize = 11.sp, maxLines = 1)
    }
}

/** Row of selectable chips (status filters, console sections). */
@Composable
fun ChipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val c = LocalPageColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                color = if (on) Color.White else c.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Tw.Indigo600 else if (c.isDark) Tw.Slate800 else Tw.Slate100)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
