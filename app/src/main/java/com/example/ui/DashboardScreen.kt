package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.Member
import com.example.data.UiState
import com.example.data.currentDayStartEpochMs
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.util.formatCurrency
import com.example.util.todayDateKey

@Composable
fun DashboardScreen(
    membersState: UiState<List<Member>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    onNavigate: (FitLedgerDestination) -> Unit,
    onAddMemberClick: () -> Unit,
    onScanQrClick: () -> Unit,
    onRenewMemberClick: (Member) -> Unit,
    onFeedback: (String) -> Unit
) {
    when (membersState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = membersState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        is UiState.Success -> {
            val members = membersState.data
            val attendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
            val todayKey = todayDateKey()
            val todayMs = currentDayStartEpochMs()

            val activeMembers = members.filter { it.isActive(todayMs) }
            val expiringSoonList = members
                .filter { it.isExpiringSoonOrOverdue(todayMs) }
                .sortedBy { it.expiryDateEpochMs }
            val totalPending = members.sumOf { it.pendingBalance }
            val todayCheckIns = attendance.filter { it.checkInDate == todayKey }
            val inactive10Plus = members.filter { it.isInactive10PlusDays(todayMs) }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quick Actions Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Quick Front-Desk Actions",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickActionTile(
                                label = "Add Member",
                                icon = Icons.Filled.PersonAdd,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f).testTag("dash_add_member_btn"),
                                onClick = onAddMemberClick
                            )
                            QuickActionTile(
                                label = "Scan QR",
                                icon = Icons.Filled.QrCodeScanner,
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.weight(1f).testTag("dash_scan_qr_btn"),
                                onClick = onScanQrClick
                            )
                            QuickActionTile(
                                label = "Log Fee",
                                icon = Icons.Filled.Payments,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).testTag("dash_fees_btn"),
                                onClick = { onNavigate(FitLedgerDestination.FEES) }
                            )
                        }
                    }
                }

                // KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricCard(
                                title = "Active Members",
                                value = "${activeMembers.size}",
                                subtitle = "${members.size} total registered",
                                icon = Icons.Filled.Group,
                                accentColor = EmeraldPrimary,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(FitLedgerDestination.MEMBERS) }
                            )
                            KpiMetricCard(
                                title = "Today's Check-ins",
                                value = "${todayCheckIns.size}",
                                subtitle = "${inactive10Plus.size} absent 10+ days",
                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                accentColor = CyanAccent,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(FitLedgerDestination.ATTENDANCE) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricCard(
                                title = "Expiring / Overdue",
                                value = "${expiringSoonList.size}",
                                subtitle = "Within 7 days or past due",
                                icon = Icons.Filled.NotificationsActive,
                                accentColor = AmberWarning,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(FitLedgerDestination.FEES) }
                            )
                            KpiMetricCard(
                                title = "Pending Balances",
                                value = formatCurrency(totalPending),
                                subtitle = "${members.count { it.pendingBalance > 0.0 }} members with due",
                                icon = Icons.Filled.AccountBalanceWallet,
                                accentColor = if (totalPending > 0.0) CrimsonAlert else EmeraldPrimary,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(FitLedgerDestination.FEES) }
                            )
                        }
                    }
                }

                // Expiring Soon & Overdue Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Expiring Soon & Overdue",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Within 7 days or already expired • 1-tap WhatsApp reminder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (expiringSoonList.isNotEmpty()) {
                            TextButton(onClick = { onNavigate(FitLedgerDestination.FEES) }) {
                                Text("See all")
                            }
                        }
                    }
                }

                if (expiringSoonList.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (members.isEmpty()) "No members yet" else "All memberships are healthy",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (members.isEmpty()) {
                                        "Add your first gym member to start tracking fees, QR passes, and daily attendance."
                                    } else {
                                        "No memberships are expiring in the next 7 days or overdue."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (members.isEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Button(onClick = onAddMemberClick) {
                                        Text("Add First Member")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(expiringSoonList.take(5), key = { it.id }) { member ->
                        ExpiringMemberCard(
                            member = member,
                            onRenewClick = onRenewMemberClick,
                            onFeedback = onFeedback
                        )
                    }
                }

                // Inactive 10+ Days Alert Strip
                if (inactive10Plus.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EventBusy,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${inactive10Plus.size} Active Members Absent 10+ Days",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = inactive10Plus.take(3).joinToString(", ") { it.fullName },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = { onNavigate(FitLedgerDestination.ATTENDANCE) }) {
                                    Text("View")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(78.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
