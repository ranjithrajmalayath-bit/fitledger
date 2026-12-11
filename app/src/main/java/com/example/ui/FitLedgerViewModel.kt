package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.CheckInMethod
import com.example.data.FitLedgerRepository
import com.example.data.Member
import com.example.data.PaymentMode
import com.example.data.PaymentRecord
import com.example.data.PlanType
import com.example.data.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CheckInConfirmation(
    val member: Member,
    val record: AttendanceRecord
)

class FitLedgerViewModel(
    private val repository: FitLedgerRepository
) : ViewModel() {

    val membersState: StateFlow<UiState<List<Member>>> = repository.observeMembers()
        .map<List<Member>, UiState<List<Member>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing members", error)
            emit(UiState.Error(error.message ?: "Failed to load members"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> = repository.observePayments()
        .map<List<PaymentRecord>, UiState<List<PaymentRecord>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing payments", error)
            emit(UiState.Error(error.message ?: "Failed to load payments"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> = repository.observeAttendance()
        .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing attendance", error)
            emit(UiState.Error(error.message ?: "Failed to load attendance"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _checkInConfirmation = MutableStateFlow<CheckInConfirmation?>(null)
    val checkInConfirmation: StateFlow<CheckInConfirmation?> = _checkInConfirmation.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun dismissCheckInConfirmation() {
        _checkInConfirmation.value = null
    }

    fun saveMember(
        editingMember: Member?,
        fullName: String,
        phone: String,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaid: Double,
        paymentMode: PaymentMode,
        photoBase64: String?,
        notes: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editingMember == null) {
                repository.addMemberWithInitialPayment(
                    fullName = fullName,
                    phone = phone,
                    planType = planType,
                    startDateEpochMs = startDateEpochMs,
                    totalFee = totalFee,
                    amountPaid = amountPaid,
                    paymentMode = paymentMode,
                    photoBase64 = photoBase64,
                    notes = notes
                ).map { Unit }
            } else {
                repository.updateMemberProfile(
                    existing = editingMember,
                    fullName = fullName,
                    phone = phone,
                    planType = planType,
                    startDateEpochMs = startDateEpochMs,
                    totalFee = totalFee,
                    amountPaid = amountPaid,
                    paymentMode = paymentMode,
                    photoBase64 = photoBase64,
                    notes = notes
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (editingMember == null) {
                    "Added $fullName to FitLedger"
                } else {
                    "Updated $fullName"
                }
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to save member"
            }
        }
    }

    fun logRenewalOrPayment(
        member: Member,
        isRenewal: Boolean,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaidNow: Double,
        paymentMode: PaymentMode,
        note: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.logRenewalOrBalancePayment(
                member = member,
                isRenewal = isRenewal,
                planType = planType,
                startDateEpochMs = startDateEpochMs,
                totalFee = totalFee,
                amountPaidNow = amountPaidNow,
                paymentMode = paymentMode,
                note = note
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (isRenewal) {
                    "Renewed ${member.fullName} (${planType.label})"
                } else {
                    "Logged payment for ${member.fullName}"
                }
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to record payment"
            }
        }
    }

    fun checkInMember(member: Member, method: CheckInMethod) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.logAttendanceCheckIn(member, method)
            _isSaving.value = false
            result.onSuccess { record ->
                _checkInConfirmation.value = CheckInConfirmation(member = member, record = record)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Check-in failed"
            }
        }
    }

    fun checkInByQrCode(rawQrValue: String) {
        val currentMembers = (membersState.value as? UiState.Success)?.data ?: emptyList()
        val trimmed = rawQrValue.trim()
        val extractedId = trimmed.removePrefix("FITLEDGER:").trim()
        val matched = currentMembers.firstOrNull { member ->
            member.id.equals(extractedId, ignoreCase = true) ||
                member.memberCode.equals(extractedId, ignoreCase = true) ||
                member.id.equals(trimmed, ignoreCase = true)
        }
        if (matched != null) {
            checkInMember(matched, CheckInMethod.QR_SCAN)
        } else {
            _feedbackMessage.value = "No member found matching QR code: $extractedId"
        }
    }

    fun deleteMember(member: Member) {
        viewModelScope.launch {
            repository.deleteMember(member)
                .onSuccess { _feedbackMessage.value = "Removed ${member.fullName}" }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to remove member"
                }
        }
    }

    private companion object {
        const val TAG = "FitLedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
