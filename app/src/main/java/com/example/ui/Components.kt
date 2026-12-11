package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CheckInMembershipStatus
import com.example.data.Member
import com.example.data.currentDayStartEpochMs
import com.example.ui.theme.AmberDarkContainer
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldVibrant
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateNavy
import com.example.util.buildWhatsAppReminderUrl
import com.example.util.decodeBase64Bitmap
import com.example.util.downloadOrShareIdCard
import com.example.util.formatCurrency
import com.example.util.formatDateShort
import com.example.util.generateQrBitmap
import com.example.util.openWhatsAppUrl
import com.example.util.printMemberIdCard
import kotlin.math.abs

enum class FitLedgerDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    MEMBERS("members", "Members", Icons.Filled.Group, Icons.Outlined.Group),
    FEES("fees", "Fees & Renewals", Icons.Filled.Payments, Icons.Outlined.Payments),
    ATTENDANCE("attendance", "Attendance", Icons.AutoMirrored.Filled.FactCheck, Icons.AutoMirrored.Outlined.FactCheck)
}

private val AvatarGradients = listOf(
    listOf(Color(0xFF059669), Color(0xFF0D9488)),
    listOf(Color(0xFF0284C7), Color(0xFF2563EB)),
    listOf(Color(0xFFD97706), Color(0xFFEA580C)),
    listOf(Color(0xFF7C3AED), Color(0xFF4F46E5)),
    listOf(Color(0xFFDB2777), Color(0xFFE11D48))
)

@Composable
fun MemberAvatar(
    fullName: String,
    photoBase64: String?,
    size: Dp = 48.dp,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
) {
    val bitmap: Bitmap? = remember(photoBase64) { decodeBase64Bitmap(photoBase64) }
    val initials = remember(fullName) {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.isEmpty() -> "FM"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }
    val gradient = remember(fullName) {
        AvatarGradients[abs(fullName.hashCode()) % AvatarGradients.size]
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, borderColor, CircleShape)
            .background(Brush.linearGradient(gradient)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "$fullName profile photo",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                style = if (size >= 64.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

enum class BadgeTone { POSITIVE, WARNING, DANGER, NEUTRAL }

@Composable
fun StatusPill(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (tone) {
        BadgeTone.POSITIVE -> EmeraldSoft to EmeraldDarkContainer
        BadgeTone.WARNING -> AmberSoft to AmberDarkContainer
        BadgeTone.DANGER -> CrimsonSoft to CrimsonAlert
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpiringMemberCard(
    member: Member,
    onRenewClick: (Member) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayMs = currentDayStartEpochMs()
    val daysLeft = member.daysRemaining(todayMs)
    val isOverdue = daysLeft < 0L
    val urgencyText = when {
        isOverdue -> "Overdue by ${-daysLeft}d"
        daysLeft == 0L -> "Expires today"
        else -> "Expires in ${daysLeft}d"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isOverdue) CrimsonAlert.copy(alpha = 0.35f) else AmberWarning.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MemberAvatar(fullName = member.fullName, photoBase64 = member.photoBase64, size = 46.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${member.memberCode} • ${member.phone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = urgencyText,
                    tone = if (isOverdue) BadgeTone.DANGER else BadgeTone.WARNING
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Expiry: ${formatDateShort(member.expiryDateEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (member.pendingBalance > 0.0) {
                            "Pending Due: ${formatCurrency(member.pendingBalance)}"
                        } else {
                            "No Pending Balance"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (member.pendingBalance > 0.0) CrimsonAlert else EmeraldPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val url = buildWhatsAppReminderUrl(member)
                            val opened = openWhatsAppUrl(context, url)
                            if (!opened) {
                                onFeedback("Could not open WhatsApp or browser for ${member.phone}")
                            }
                        },
                        modifier = Modifier.testTag("whatsapp_reminder_${member.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "Send WhatsApp Reminder",
                            modifier = Modifier.size(16.dp),
                            tint = EmeraldPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", color = EmeraldPrimary)
                    }
                    Button(
                        onClick = { onRenewClick(member) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Renew")
                    }
                }
            }
        }
    }
}

@Composable
fun DigitalIdCardDialog(
    member: Member,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val qrBitmap = remember(member.id) { generateQrBitmap("FITLEDGER:${member.id}", 420) }
    val isActive = member.isActive()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(26.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Digital Member ID Card",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close ID card")
                    }
                }

                // Styled Gym Pass Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SlateInk,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(EmeraldVibrant)
                        )
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FITLEDGER GYM PASS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldVibrant,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    text = if (isActive) "ACTIVE" else "EXPIRED",
                                    tone = if (isActive) BadgeTone.POSITIVE else BadgeTone.DANGER
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                MemberAvatar(
                                    fullName = member.fullName,
                                    photoBase64 = member.photoBase64,
                                    size = 68.dp,
                                    borderColor = EmeraldVibrant
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "ID: ${member.memberCode}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = "${member.planEnum().label} • Exp ${formatDateShort(member.expiryDateEpochMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }

                            // QR Container
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (qrBitmap != null) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "QR code for ${member.fullName}",
                                            modifier = Modifier.size(180.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.QrCode2,
                                            contentDescription = null,
                                            modifier = Modifier.size(120.dp),
                                            tint = SlateInk
                                        )
                                    }
                                    Text(
                                        text = "Scan at front desk • ${member.id.take(12)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateNavy
                                    )
                                }
                            }
                        }
                    }
                }

                // Download & Print Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val resultMsg = downloadOrShareIdCard(context, member)
                            onFeedback(resultMsg)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_id_card_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download ID card",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Download")
                    }
                    Button(
                        onClick = { printMemberIdCard(context, member) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_id_card_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Print,
                            contentDescription = "Print ID card",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Print")
                    }
                }
            }
        }
    }
}

@Composable
fun CheckInConfirmationDialog(
    confirmation: CheckInConfirmation,
    onDismiss: () -> Unit,
    onRenewMember: (Member) -> Unit
) {
    val member = confirmation.member
    val record = confirmation.record
    val isActiveOk = record.statusEnum() == CheckInMembershipStatus.ACTIVE
    val isExpired = !member.isActive()
    val hasFeeDue = member.pendingBalance > 0.0

    val alertMessage = when {
        isExpired && hasFeeDue -> "Expired on ${formatDateShort(member.expiryDateEpochMs)} • Balance Due: ${formatCurrency(member.pendingBalance)}"
        isExpired -> "Membership expired on ${formatDateShort(member.expiryDateEpochMs)}"
        hasFeeDue -> "Pending Fee Due: ${formatCurrency(member.pendingBalance)}"
        else -> "Valid until ${formatDateShort(member.expiryDateEpochMs)}"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkin_confirmation_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MemberAvatar(
                    fullName = member.fullName,
                    photoBase64 = member.photoBase64,
                    size = 84.dp,
                    borderColor = if (isActiveOk) EmeraldVibrant else CrimsonAlert
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = member.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${member.memberCode} • Checked in at ${record.checkInTimeLabel} (${record.methodEnum().label})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Green Active Badge or Red Expired / Fee Due Alert
                Surface(
                    color = if (isActiveOk) EmeraldSoft else CrimsonSoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isActiveOk) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (isActiveOk) EmeraldPrimary else CrimsonAlert,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isActiveOk) "Active Membership" else "Expired / Fee Due",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isActiveOk) EmeraldDarkContainer else CrimsonAlert,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = alertMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isActiveOk) EmeraldDarkContainer else CrimsonAlert
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isActiveOk) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onRenewMember(member)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Renew / Pay")
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActiveOk) EmeraldPrimary else MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
fun SidebarDrawerContent(
    currentDestination: FitLedgerDestination,
    userEmail: String?,
    onSelectDestination: (FitLedgerDestination) -> Unit,
    onSignOut: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.width(290.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_fitledger_emblem_1796916282973),
                        contentDescription = "FitLedger emblem",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text(
                            text = "FitLedger",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gym Operations & Fees",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                FitLedgerDestination.entries.forEach { dest ->
                    val selected = dest == currentDestination
                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.titleSmall
                            )
                        },
                        selected = selected,
                        onClick = { onSelectDestination(dest) },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label
                            )
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("sidebar_nav_${dest.route}"),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                if (!userEmail.isNullOrBlank()) {
                    Text(
                        text = "Signed in as",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                }
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign out",
                        tint = CrimsonAlert
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", color = CrimsonAlert)
                }
            }
        }
    }
}

@Composable
fun FitLedgerNavigationRail(
    currentDestination: FitLedgerDestination,
    onSelectDestination: (FitLedgerDestination) -> Unit,
    onSignOut: () -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Image(
                painter = painterResource(id = R.drawable.ic_fitledger_emblem_1796916282973),
                contentDescription = "FitLedger",
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
        }
    ) {
        Spacer(Modifier.height(8.dp))
        FitLedgerDestination.entries.forEach { dest ->
            val selected = dest == currentDestination
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectDestination(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = { Text(dest.label.split(" ").first(), maxLines = 1) }
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onSignOut,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = "Sign Out",
                tint = CrimsonAlert
            )
        }
    }
}
