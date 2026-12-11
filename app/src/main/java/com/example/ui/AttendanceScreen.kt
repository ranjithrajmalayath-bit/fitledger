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
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.CheckInMembershipStatus
import com.example.data.Member
import com.example.data.UiState
import com.example.data.currentDayStartEpochMs
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.util.buildInactiveNudgeWhatsAppUrl
import com.example.util.formatDateShort
import com.example.util.openWhatsAppUrl
import com.example.util.todayDateKey

@Composable
fun AttendanceScreen(
    membersState: UiState<List<Member>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    isSaving: Boolean,
    onMarkPresentClick: (Member) -> Unit,
    onScanQrClick: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }

    when (membersState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(membersState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val allMembers = membersState.data
            val attendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
            val todayKey = todayDateKey()
            val todayMs = currentDayStartEpochMs()

            val todayCheckIns = remember(attendance, todayKey) {
                attendance.filter { it.checkInDate == todayKey }
            }
            val inactive10Plus = remember(allMembers, todayMs) {
                allMembers.filter { it.isInactive10PlusDays(todayMs) }
            }
            val searchResults = remember(allMembers, searchQuery) {
                val q = searchQuery.trim()
                if (q.isEmpty()) {
                    allMembers.take(8)
                } else {
                    allMembers.filter {
                        it.fullName.contains(q, ignoreCase = true) ||
                            it.phone.contains(q, ignoreCase = true) ||
                            it.memberCode.contains(q, ignoreCase = true)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Count Banner + Scan Member QR Button
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "TODAY'S CHECK-INS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "${todayCheckIns.size}",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.testTag("today_checkins_count")
                                )
                                Text(
                                    text = formatDateShort(System.currentTimeMillis()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f)
                                )
                            }
                            Button(
                                onClick = onScanQrClick,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("scan_member_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Scan Member QR")
                            }
                        }
                    }
                }

                // Fast Front-Desk Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Instant Check-In Search") },
                        placeholder = { Text("Type member name, phone, or ID") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attendance_search_input")
                    )
                }

                // Quick Check-in Member Rows
                item {
                    Text(
                        text = if (searchQuery.isBlank()) "Quick Check-In List" else "Search Results (${searchResults.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (searchResults.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (allMembers.isEmpty()) {
                                    "Add members first to log daily attendance."
                                } else {
                                    "No members match \"$searchQuery\"."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(searchResults, key = { "search_${it.id}" }) { member ->
                        val checkedInToday = member.lastCheckInDate == todayKey
                        val isActiveOk = member.isActive(todayMs) && member.pendingBalance <= 0.0
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MemberAvatar(
                                    fullName = member.fullName,
                                    photoBase64 = member.photoBase64,
                                    size = 46.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${member.memberCode} • ${member.phone}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        StatusPill(
                                            text = if (isActiveOk) "Active" else "Expired / Due",
                                            tone = if (isActiveOk) BadgeTone.POSITIVE else BadgeTone.DANGER
                                        )
                                        if (checkedInToday) {
                                            StatusPill(text = "In Today", tone = BadgeTone.NEUTRAL)
                                        }
                                    }
                                }
                                Button(
                                    onClick = { onMarkPresentClick(member) },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("mark_present_${member.id}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Mark Present")
                                }
                            }
                        }
                    }
                }

                // Active Members Who Haven't Visited in 10+ Days
                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.EventBusy, contentDescription = null, tint = AmberWarning)
                        Column {
                            Text(
                                text = "Absent 10+ Days (${inactive10Plus.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Active members who haven't checked in for 10+ days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (inactive10Plus.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Great consistency! No active members are absent for 10+ days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(inactive10Plus, key = { "inactive_${it.id}" }) { member ->
                        val daysSince = member.daysSinceLastVisit()
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MemberAvatar(
                                    fullName = member.fullName,
                                    photoBase64 = member.photoBase64,
                                    size = 44.dp,
                                    borderColor = AmberWarning
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (daysSince != null) {
                                            "Last visit: $daysSince days ago"
                                        } else {
                                            "No check-in logged since ${formatDateShort(member.startDateEpochMs)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberWarning,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ok = openWhatsAppUrl(context, buildInactiveNudgeWhatsAppUrl(member))
                                        if (!ok) onFeedback("Could not open WhatsApp for ${member.phone}")
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.Chat,
                                        contentDescription = "Nudge via WhatsApp",
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Nudge", color = EmeraldPrimary)
                                }
                            }
                        }
                    }
                }

                // Today's Check-In Log Timeline
                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null, tint = CyanAccent)
                        Text(
                            text = "Today's Check-In Log (${todayCheckIns.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                if (todayCheckIns.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No check-ins logged yet today. Search a member or tap Scan Member QR above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(todayCheckIns, key = { it.id }) { log ->
                        val isOk = log.statusEnum() == CheckInMembershipStatus.ACTIVE
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MemberAvatar(
                                    fullName = log.memberName,
                                    photoBase64 = log.photoBase64,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.memberName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${log.checkInTimeLabel} • ${log.methodEnum().label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = if (isOk) "Active" else "Expired / Due",
                                    tone = if (isOk) BadgeTone.POSITIVE else BadgeTone.DANGER
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
