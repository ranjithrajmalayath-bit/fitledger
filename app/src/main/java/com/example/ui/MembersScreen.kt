package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.Member
import com.example.data.PaymentMode
import com.example.data.PlanType
import com.example.data.UiState
import com.example.data.currentDayStartEpochMs
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.util.calculateExpiryEpochMs
import com.example.util.compressImageUriToBase64
import com.example.util.createTempCameraPhotoUri
import com.example.util.formatCurrency
import com.example.util.formatDateShort
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MemberStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    EXPIRED("Expired")
}

@Composable
fun MembersScreen(
    membersState: UiState<List<Member>>,
    onAddMemberClick: () -> Unit,
    onEditMemberClick: (Member) -> Unit,
    onViewIdCardClick: (Member) -> Unit,
    onRenewMemberClick: (Member) -> Unit,
    onDeleteMemberClick: (Member) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(MemberStatusFilter.ALL) }
    var memberPendingDelete by remember { mutableStateOf<Member?>(null) }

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
            val todayMs = currentDayStartEpochMs()

            val filtered = remember(allMembers, searchQuery, statusFilter) {
                allMembers.filter { member ->
                    val matchesStatus = when (statusFilter) {
                        MemberStatusFilter.ALL -> true
                        MemberStatusFilter.ACTIVE -> member.isActive(todayMs)
                        MemberStatusFilter.EXPIRED -> !member.isActive(todayMs)
                    }
                    val q = searchQuery.trim()
                    val matchesQuery = q.isEmpty() ||
                        member.fullName.contains(q, ignoreCase = true) ||
                        member.phone.contains(q, ignoreCase = true) ||
                        member.memberCode.contains(q, ignoreCase = true)
                    matchesStatus && matchesQuery
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Search & Filters Header
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search name, phone, or ID") },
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
                                .weight(1f)
                                .testTag("members_search_input")
                        )
                        Button(
                            onClick = onAddMemberClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("add_member_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MemberStatusFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                MemberStatusFilter.ALL -> allMembers.size
                                MemberStatusFilter.ACTIVE -> allMembers.count { it.isActive(todayMs) }
                                MemberStatusFilter.EXPIRED -> allMembers.count { !it.isActive(todayMs) }
                            }
                            FilterChip(
                                selected = statusFilter == filter,
                                onClick = { statusFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (allMembers.isEmpty()) "No gym members yet" else "No matching members",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (allMembers.isEmpty()) {
                                    "Tap Add to register a member with a photo, plan, and Digital QR ID Card."
                                } else {
                                    "Try adjusting your search query or Active/Expired filter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { member ->
                            MemberCardItem(
                                member = member,
                                onViewIdCard = { onViewIdCardClick(member) },
                                onRenewClick = { onRenewMemberClick(member) },
                                onEditClick = { onEditMemberClick(member) },
                                onDeleteClick = { memberPendingDelete = member }
                            )
                        }
                    }
                }
            }
        }
    }

    if (memberPendingDelete != null) {
        val target = memberPendingDelete!!
        AlertDialog(
            onDismissRequest = { memberPendingDelete = null },
            title = { Text("Remove Member?") },
            text = { Text("Remove ${target.fullName} (${target.memberCode}) from your members directory?") },
            confirmButton = {
                Button(
                    onClick = {
                        memberPendingDelete = null
                        onDeleteMemberClick(target)
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MemberCardItem(
    member: Member,
    onViewIdCard: () -> Unit,
    onRenewClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isActive = member.isActive()
    val hasPending = member.pendingBalance > 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_card_${member.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MemberAvatar(fullName = member.fullName, photoBase64 = member.photoBase64, size = 52.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    Text(
                        text = "${member.planEnum().label} • Exp ${formatDateShort(member.expiryDateEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(
                        text = if (isActive) "Active" else "Expired",
                        tone = if (isActive) BadgeTone.POSITIVE else BadgeTone.DANGER
                    )
                    if (hasPending) {
                        StatusPill(
                            text = "Due ${formatCurrency(member.pendingBalance)}",
                            tone = BadgeTone.WARNING
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onViewIdCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("view_id_card_${member.id}")
                    ) {
                        Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View ID Card")
                    }
                    OutlinedButton(
                        onClick = onRenewClick,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Renew / Fee")
                    }
                }
                Row {
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit ${member.fullName}")
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete ${member.fullName}",
                            tint = CrimsonAlert
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMemberDialog(
    editingMember: Member?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        phone: String,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaid: Double,
        paymentMode: PaymentMode,
        photoBase64: String?,
        notes: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(editingMember) { mutableStateOf(editingMember?.fullName ?: "") }
    var phone by remember(editingMember) { mutableStateOf(editingMember?.phone ?: "") }
    var planType by remember(editingMember) { mutableStateOf(editingMember?.planEnum() ?: PlanType.MONTHLY) }
    var startDateMs by remember(editingMember) {
        mutableStateOf(editingMember?.startDateEpochMs?.takeIf { it > 0L } ?: currentDayStartEpochMs())
    }
    var totalFeeText by remember(editingMember) {
        mutableStateOf(
            if (editingMember != null) editingMember.totalFee.toInt().toString()
            else PlanType.MONTHLY.defaultFee.toInt().toString()
        )
    }
    var amountPaidText by remember(editingMember) {
        mutableStateOf(
            if (editingMember != null) editingMember.amountPaid.toInt().toString()
            else PlanType.MONTHLY.defaultFee.toInt().toString()
        )
    }
    var paymentMode by remember(editingMember) {
        mutableStateOf(editingMember?.paymentModeEnum() ?: PaymentMode.UPI)
    }
    var photoBase64 by remember(editingMember) { mutableStateOf(editingMember?.photoBase64) }
    var notes by remember(editingMember) { mutableStateOf(editingMember?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val totalFeeVal = totalFeeText.toDoubleOrNull() ?: 0.0
    val amountPaidVal = amountPaidText.toDoubleOrNull() ?: 0.0
    val pendingVal = max(0.0, totalFeeVal - amountPaidVal)
    val previewExpiryMs = calculateExpiryEpochMs(startDateMs, planType.days)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    compressImageUriToBase64(context, uri)
                }
                isProcessingPhoto = false
                if (compressed != null) {
                    photoBase64 = compressed
                } else {
                    validationError = "Could not process selected photo."
                }
            }
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            isProcessingPhoto = true
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    compressImageUriToBase64(context, capturedUri)
                }
                isProcessingPhoto = false
                if (compressed != null) {
                    photoBase64 = compressed
                } else {
                    validationError = "Could not process captured camera photo."
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCameraPhotoUri(context)
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } else {
            validationError = "Camera permission is required to capture a member photo."
        }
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
                    Text(
                        text = if (editingMember == null) "Add Gym Member" else "Edit Member",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                // Profile Photo Uploader (File Picker + Camera Capture + Initials Fallback)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            MemberAvatar(
                                fullName = fullName.ifBlank { "New Member" },
                                photoBase64 = photoBase64,
                                size = 64.dp
                            )
                            if (isProcessingPhoto) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Profile Photo (Auto-compressed)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Upload", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            val uri = createTempCameraPhotoUri(context)
                                            pendingCameraUri = uri
                                            cameraCaptureLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Camera", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (photoBase64 != null) {
                                TextButton(
                                    onClick = { photoBase64 = null },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Use initials fallback", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (WhatsApp) *") },
                    placeholder = { Text("+919876543210") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_phone_input")
                )

                Text("Membership Plan", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlanType.entries.take(2).forEach { plan ->
                        FilterChip(
                            selected = planType == plan,
                            onClick = {
                                planType = plan
                                if (editingMember == null) {
                                    totalFeeText = plan.defaultFee.toInt().toString()
                                    amountPaidText = plan.defaultFee.toInt().toString()
                                }
                            },
                            label = { Text(plan.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlanType.entries.drop(2).forEach { plan ->
                        FilterChip(
                            selected = planType == plan,
                            onClick = {
                                planType = plan
                                if (editingMember == null) {
                                    totalFeeText = plan.defaultFee.toInt().toString()
                                    amountPaidText = plan.defaultFee.toInt().toString()
                                }
                            },
                            label = { Text(plan.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Start Date & Auto-Calculated Expiry Date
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
                            Text(
                                text = "Start: ${formatDateShort(startDateMs)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Auto Expiry: ${formatDateShort(previewExpiryMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldPrimary
                            )
                        }
                        OutlinedButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Change")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = totalFeeText,
                        onValueChange = { totalFeeText = it },
                        label = { Text("Total Fee (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = amountPaidText,
                        onValueChange = { amountPaidText = it },
                        label = { Text("Amount Paid (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Pending Balance: ${formatCurrency(pendingVal)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (pendingVal > 0.0) CrimsonAlert else EmeraldPrimary
                )

                Text("Payment Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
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
                            val cleanName = fullName.trim()
                            val cleanPhone = phone.trim()
                            when {
                                cleanName.isEmpty() -> validationError = "Please enter the member's full name."
                                cleanPhone.filter { it.isDigit() }.length < 5 ->
                                    validationError = "Please enter a valid phone number."
                                totalFeeText.toDoubleOrNull() == null || totalFeeVal < 0.0 ->
                                    validationError = "Enter a valid Total Fee."
                                amountPaidText.toDoubleOrNull() == null || amountPaidVal < 0.0 ->
                                    validationError = "Enter a valid Amount Paid."
                                else -> {
                                    validationError = null
                                    onSave(
                                        cleanName,
                                        cleanPhone,
                                        planType,
                                        startDateMs,
                                        totalFeeVal,
                                        amountPaidVal,
                                        paymentMode,
                                        photoBase64,
                                        notes.trim().takeIf { it.isNotEmpty() }
                                    )
                                }
                            }
                        },
                        enabled = !isSaving && !isProcessingPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_member_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(if (editingMember == null) "Save Member" else "Update")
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
