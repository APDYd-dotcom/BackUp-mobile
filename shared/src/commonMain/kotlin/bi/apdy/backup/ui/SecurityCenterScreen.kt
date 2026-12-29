package bi.apdy.backup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.AuditEvent
import bi.apdy.backup.data.remote.PendingLoginApproval
import bi.apdy.backup.data.remote.VaultNotification
import bi.apdy.backup.ui.components.*
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.viewmodel.AdminViewModel
import kotlinx.coroutines.delay

/** "Security center" (web SecurityAdmin): login approvals, notifications and the audit log. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(adminViewModel: AdminViewModel) {
    val state by adminViewModel.center.collectAsState()

    LaunchedEffect(Unit) {
        adminViewModel.loadSecurityCenter()
        // Approvals expire after 3 minutes, so keep the list fresh while the screen is open.
        while (true) {
            delay(10_000)
            adminViewModel.loadSecurityCenter(quiet = true)
        }
    }

    Box(Modifier.fillMaxSize().background(Tw.Slate950)) {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { adminViewModel.loadSecurityCenter(quiet = true) }) {
            LazyColumn(
                Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    DarkPageHeader(
                        eyebrow = "Super Admin",
                        title = "Security center",
                        subtitle = "Approve sign-ins, review alerts, and search the audit trail.",
                        icon = VaultIcons.Shield
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryCard(VaultIcons.Clock, "Pending", state.approvals.size, Tw.Amber500, Modifier.weight(1f))
                        SummaryCard(VaultIcons.Bell, "Unread", state.unreadCount, Tw.Indigo400, Modifier.weight(1f))
                        SummaryCard(VaultIcons.Refresh, "Events", state.audit.size, Tw.Emerald400, Modifier.weight(1f))
                    }
                }
                state.error?.let { item { Banner(it) } }
                state.message?.let { item { Banner(it, BannerKind.Success) } }

                item { SectionHeading("Login approvals", "Compare the number with the person signing in.") }
                when {
                    state.loading -> item { DarkLoading() }
                    state.approvals.isEmpty() -> item {
                        DarkCard(border = Tw.Slate800) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                IconTile(VaultIcons.Check, Tw.Emerald400.copy(alpha = 0.1f), Tw.Emerald300)
                                Spacer(Modifier.height(12.dp))
                                Text("You’re all caught up", color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("No sign-ins are waiting for approval.", color = Tw.Slate400, fontSize = 13.sp)
                            }
                        }
                    }
                    else -> items(state.approvals, key = { "approval-${it.id}" }) { approval ->
                        ApprovalCard(
                            approval,
                            deciding = state.decidingId == approval.id,
                            onApprove = { adminViewModel.decide(approval, it, deny = false) },
                            onDeny = { adminViewModel.decide(approval, null, deny = true) }
                        )
                    }
                }

                item { SectionHeading("Notifications", "${state.unreadCount} unread") }
                if (!state.loading && state.notifications.isEmpty()) {
                    item { Text("No notifications yet.", color = Tw.Slate400, fontSize = 13.sp) }
                }
                items(state.notifications.take(30), key = { "notification-${it.id}" }) { n ->
                    NotificationRow(n) { adminViewModel.markRead(n) }
                }

                item {
                    SectionHeading("Audit log", "Filter by action, e.g. login or account.")
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DarkTextField(
                            state.auditFilter,
                            adminViewModel::setAuditFilter,
                            placeholder = "Filter by action",
                            leadingIcon = VaultIcons.Search,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        SolidButton("Search", onClick = adminViewModel::searchAudit, height = 52.dp)
                    }
                }
                if (!state.loading && state.audit.isEmpty()) {
                    item { Text("No matching audit events.", color = Tw.Slate400, fontSize = 13.sp) }
                }
                items(state.audit.take(100), key = { "audit-${it.id}" }) { AuditRow(it) }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun SummaryCard(icon: ImageVector, label: String, value: Int, accent: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Tw.Slate900.copy(alpha = 0.8f))
            .border(1.dp, Tw.Slate800, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        IconTile(icon, accent.copy(alpha = 0.12f), accent, size = 36.dp, corner = 10.dp)
        Spacer(Modifier.height(10.dp))
        Text(value.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Tw.Slate400, fontSize = 12.sp)
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Tw.Slate400, fontSize = 12.sp)
    }
}

@Composable
private fun DarkLoading() {
    DarkCard(border = Tw.Slate800) {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(color = Tw.Indigo500)
        }
    }
}

@Composable
private fun ApprovalCard(
    approval: PendingLoginApproval,
    deciding: Boolean,
    onApprove: (Int) -> Unit,
    onDeny: () -> Unit
) {
    DarkCard(border = Tw.Slate800, background = Tw.Slate900.copy(alpha = 0.8f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(approval.userName?.firstOrNull()?.uppercase() ?: "?", size = 40.dp, corner = 12.dp, fontSize = 16)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(approval.userName ?: "Unknown user", color = Color.White, fontWeight = FontWeight.Bold)
                Text(approval.userEmail.orEmpty(), color = Tw.Slate400, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        DetailLine("Requested", formatTimestamp(approval.createdAt))
        DetailLine("IP address", approval.ipAddress ?: "Not available")
        approval.location?.let { DetailLine("Location", it) }
        approval.userAgent?.let { DetailLine("Device", it, maxLines = 2) }
        Spacer(Modifier.height(14.dp))
        Text("Select the number shown on their screen", color = Tw.Slate300, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            approval.numbers.forEach { number ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Tw.Indigo500.copy(alpha = 0.1f))
                        .border(1.dp, Tw.Indigo400.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .clickable(enabled = !deciding) { onApprove(number) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(number.toString(), color = Tw.Indigo300, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlineButton(
            if (deciding) "Recording decision..." else "Deny login",
            onClick = onDeny,
            enabled = !deciding,
            modifier = Modifier.fillMaxWidth(),
            borderColor = Tw.Red500.copy(alpha = 0.4f),
            contentColor = Tw.Red300
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String, maxLines: Int = 1) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(label, color = Tw.Slate500, fontSize = 11.sp, modifier = Modifier.width(88.dp))
        Text(value, color = Tw.Slate300, fontSize = 11.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NotificationRow(notification: VaultNotification, onRead: () -> Unit) {
    val unread = notification.readAt == null
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (unread) Tw.Indigo500.copy(alpha = 0.08f) else Tw.Slate900)
            .border(1.dp, if (unread) Tw.Indigo400.copy(alpha = 0.25f) else Tw.Slate800, RoundedCornerShape(14.dp))
            .clickable(enabled = unread, onClick = onRead)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape)
                .background(if (unread) Tw.Indigo400 else Tw.Slate700)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(notification.title ?: notification.type ?: "Notification", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            notification.message?.let { Text(it, color = Tw.Slate400, fontSize = 12.sp, lineHeight = 17.sp) }
            Spacer(Modifier.height(4.dp))
            Text(
                formatTimestamp(notification.createdAt) + if (unread) " · Tap to mark read" else "",
                color = Tw.Slate500,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun AuditRow(event: AuditEvent) {
    val success = event.result == "success"
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Tw.Slate900)
            .border(1.dp, Tw.Slate800, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                event.action,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            event.result?.let {
                Badge(
                    it,
                    background = if (success) Tw.Emerald400.copy(alpha = 0.1f) else Tw.Amber500.copy(alpha = 0.1f),
                    foreground = if (success) Tw.Emerald300 else Tw.Amber200
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            listOfNotNull(event.userName ?: event.userEmail, event.resourceType?.let { "$it ${event.resourceId.orEmpty()}" })
                .joinToString(" · ").ifBlank { "System" },
            color = Tw.Slate400,
            fontSize = 11.sp
        )
        Text(formatTimestamp(event.createdAt), color = Tw.Slate500, fontSize = 10.sp)
    }
}
