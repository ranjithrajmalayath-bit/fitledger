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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Member
import com.example.data.PaymentMode
import com.example.data.PaymentRecord
import com.example.data.PlanType
import com.example.data.UiState
import com.example.data.currentDayStartEpochMs
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.util.calculateExpiryEpochMs
import com.example.util.formatCurrency
import com.example.util.formatDateShort
import kotlin.math.max

private enum class FeesTab(val label: String) {
    EXPIRING_AND_DUES("Expiring & Dues"),
    LEDGER_HISTORY("Payment Ledger")
}

@Composable
fun FeesScreen(
    membersState: UiState<List<Member>>,
    paymentsState: UiState<List<PaymentRecord>>,
    onRenewOrPayMember: (Member) -> Unit,
    onFeedback: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(FeesTab.EXPIRING_AND_DUES) }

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
            val members = membersState.data
            val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
            val todayMs = currentDayStartEpochMs()

            val totalCollected = payments.sumOf { it.amountPaid }
            val totalPending = members.sumOf { it.pendingBalance }
            val actionRequiredMembers = remember(members, todayMs) {
                members.filter { it.isExpiringSoonOrOverdue(todayMs) || it.pendingBalance > 0.0 }
                    .sortedBy { it.expiryDateEpochMs }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Total Collected",
                            value = formatCurrency(totalCollected),
                            subtitle = "${payments.size} logged payments",
                            icon = Icons.Filled.Payments,
                            accentColor = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Pending Balance",
                            value = formatCurrency(totalPending),
                            subtitle = "${members.count { it.pendingBalance > 0.0 }} members due",
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = if (totalPending > 0.0) CrimsonAlert else EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FeesTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                label = {
                                    val count = if (tab == FeesTab.EXPIRING_AND_DUES) {
                                        actionRequiredMembers.size
                                    } else {
                                        payments.size
                                    }
                                    Text("${tab.label} ($count)")
                                }
                            )
                        }
                    }
                }

                if (selectedTab == FeesTab.EXPIRING_AND_DUES) {
                    if (actionRequiredMembers.isEmpty()) {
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
                                        imageVector = Icons.Filled.Payments,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text("No renewals or pending balances", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Memberships expiring within 7 days, overdue accounts, and pending balances appear here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(actionRequiredMembers, key = { it.id }) { member ->
                            ExpiringMemberCard(
                                member = member,
                                onRenewClick = onRenewOrPayMember,
                                onFeedback = onFeedback
                            )
                        }
                    }
                } else {
                    if (payments.isEmpty()) {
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
                                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text("No payments logged yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "All UPI, Cash, and Card fee entries will be recorded here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(payments, key = { it.id }) { payment ->
                            PaymentLedgerCard(payment = payment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentLedgerCard(payment: PaymentRecord) {
    val planLabel = if (payment.planType == "BALANCE_CLEAR") {
        "Balance Payment"
    } else {
        PlanType.fromRaw(payment.planType).label
    }
    val dateLabel = formatDateShort(payment.createdAtEpochMs)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = payment.memberName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$planLabel • $dateLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!payment.note.isNullOrBlank()) {
                    Text(
                        text = payment.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "+${formatCurrency(payment.amountPaid)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(text = payment.paymentModeEnum().label, tone = BadgeTone.NEUTRAL)
                    if (payment.pendingBalance > 0.0) {
                        StatusPill(text = "Due ${formatCurrency(payment.pendingBalance)}", tone = BadgeTone.WARNING)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenewOrPaymentDialog(
    member: Member,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        isRenewal: Boolean,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaidNow: Double,
        paymentMode: PaymentMode,
        note: String?
    ) -> Unit
) {
    var isRenewal by remember(member) { mutableStateOf(member.pendingBalance <= 0.0 || !member.isActive()) }
    var planType by remember(member) { mutableStateOf(member.planEnum()) }
    var startDateMs by remember(member) {
        mutableStateOf(
            if (member.isActive()) member.expiryDateEpochMs else currentDayStartEpochMs()
        )
    }
    var totalFeeText by remember(member, isRenewal) {
        mutableStateOf(
            if (isRenewal) planType.defaultFee.toInt().toString()
            else member.totalFee.toInt().toString()
        )
    }
    var amountPaidText by remember(member, isRenewal) {
        mutableStateOf(
            if (isRenewal) planType.defaultFee.toInt().toString()
            else member.pendingBalance.toInt().toString()
        )
    }
    var paymentMode by remember(member) { mutableStateOf(member.paymentModeEnum()) }
    var note by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val totalFeeVal = totalFeeText.toDoubleOrNull() ?: 0.0
    val amountPaidNowVal = amountPaidText.toDoubleOrNull() ?: 0.0
    val resultingPending = if (isRenewal) {
        max(0.0, totalFeeVal - amountPaidNowVal)
    } else {
        max(0.0, member.pendingBalance - amountPaidNowVal)
    }
    val resultingExpiry = if (isRenewal) {
        calculateExpiryEpochMs(startDateMs, planType.days)
    } else {
        member.expiryDateEpochMs
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Fees & Renewal", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${member.fullName} (${member.memberCode})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                // Mode toggle: Renew Membership vs Clear Pending Balance
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isRenewal,
                        onClick = {
                            isRenewal = true
                            totalFeeText = planType.defaultFee.toInt().toString()
                            amountPaidText = planType.defaultFee.toInt().toString()
                        },
                        label = { Text("Renew Plan") },
                        modifier = Modifier.weight(1f)
                    )
                    if (member.pendingBalance > 0.0) {
                        FilterChip(
                            selected = !isRenewal,
                            onClick = {
                                isRenewal = false
                                totalFeeText = member.totalFee.toInt().toString()
                                amountPaidText = member.pendingBalance.toInt().toString()
                            },
                            label = { Text("Pay Pending (${formatCurrency(member.pendingBalance)})") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (isRenewal) {
                    Text("Select Plan Duration", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlanType.entries.take(2).forEach { plan ->
                            FilterChip(
                                selected = planType == plan,
                                onClick = {
                                    planType = plan
                                    totalFeeText = plan.defaultFee.toInt().toString()
                                    amountPaidText = plan.defaultFee.toInt().toString()
                                },
                                label = { Text(plan.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlanType.entries.drop(2).forEach { plan ->
                            FilterChip(
                                selected = planType == plan,
                                onClick = {
                                    planType = plan
                                    totalFeeText = plan.defaultFee.toInt().toString()
                                    amountPaidText = plan.defaultFee.toInt().toString()
                                },
                                label = { Text(plan.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Renewal Start: ${formatDateShort(startDateMs)}", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "New Expiry: ${formatDateShort(resultingExpiry)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldPrimary
                                )
                            }
                            OutlinedButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Date")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isRenewal) {
                        OutlinedTextField(
                            value = totalFeeText,
                            onValueChange = { totalFeeText = it },
                            label = { Text("Total Fee (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = amountPaidText,
                        onValueChange = { amountPaidText = it },
                        label = { Text("Amount Paid Now (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Resulting Pending Balance: ${formatCurrency(resultingPending)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (resultingPending > 0.0) CrimsonAlert else EmeraldPrimary
                )

                Text("Payment Mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reference / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            when {
                                isRenewal && (totalFeeText.toDoubleOrNull() == null || totalFeeVal < 0.0) ->
                                    errorText = "Enter a valid Total Fee."
                                amountPaidText.toDoubleOrNull() == null || amountPaidNowVal < 0.0 ->
                                    errorText = "Enter a valid Amount Paid."
                                else -> {
                                    errorText = null
                                    onSubmit(
                                        isRenewal,
                                        planType,
                                        startDateMs,
                                        totalFeeVal,
                                        amountPaidNowVal,
                                        paymentMode,
                                        note.trim().takeIf { it.isNotEmpty() }
                                    )
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("confirm_payment_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Record Payment")
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = startDateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { startDateMs = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
