package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Calendar
import java.util.concurrent.TimeUnit

enum class PlanType(val label: String, val days: Long, val defaultFee: Double) {
    MONTHLY("Monthly (30 days)", 30L, 1500.0),
    QUARTERLY("Quarterly (90 days)", 90L, 4000.0),
    HALF_YEARLY("Half-Yearly (180 days)", 180L, 7500.0),
    ANNUAL("Annual (365 days)", 365L, 13500.0);

    companion object {
        fun fromRaw(raw: String?): PlanType =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class PaymentMode(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    CARD("Card");

    companion object {
        fun fromRaw(raw: String?): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class CheckInMethod(val label: String) {
    SEARCH("Front Desk"),
    QR_SCAN("QR Scan");

    companion object {
        fun fromRaw(raw: String?): CheckInMethod =
            entries.firstOrNull { it.name == raw } ?: SEARCH
    }
}

enum class CheckInMembershipStatus(val label: String) {
    ACTIVE("Active"),
    EXPIRED("Expired"),
    FEE_DUE("Expired / Fee Due");

    companion object {
        fun fromRaw(raw: String?): CheckInMembershipStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Entity(tableName = "members")
data class Member(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val memberCode: String = "",
    val fullName: String = "",
    val phone: String = "",
    val planType: String = PlanType.MONTHLY.name,
    val planDays: Long = 30L,
    val startDateEpochMs: Long = 0L,
    val expiryDateEpochMs: Long = 0L,
    val totalFee: Double = 0.0,
    val amountPaid: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val lastPaymentMode: String = PaymentMode.UPI.name,
    val photoBase64: String? = null,
    val lastCheckInEpochMs: Long = 0L,
    val lastCheckInDate: String? = null,
    val notes: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun planEnum(): PlanType = PlanType.fromRaw(planType)
    fun paymentModeEnum(): PaymentMode = PaymentMode.fromRaw(lastPaymentMode)

    fun isActive(todayStartMs: Long = currentDayStartEpochMs()): Boolean =
        expiryDateEpochMs >= todayStartMs

    fun daysRemaining(todayStartMs: Long = currentDayStartEpochMs()): Long {
        val diff = expiryDateEpochMs - todayStartMs
        return TimeUnit.MILLISECONDS.toDays(diff)
    }

    fun isExpiringSoonOrOverdue(todayStartMs: Long = currentDayStartEpochMs()): Boolean {
        val sevenDaysAheadMs = todayStartMs + TimeUnit.DAYS.toMillis(7L)
        return expiryDateEpochMs <= sevenDaysAheadMs
    }

    fun isInactive10PlusDays(todayStartMs: Long = currentDayStartEpochMs()): Boolean {
        if (!isActive(todayStartMs)) return false
        val tenDaysAgoMs = todayStartMs - TimeUnit.DAYS.toMillis(10L)
        return if (lastCheckInEpochMs > 0L) {
            lastCheckInEpochMs < tenDaysAgoMs
        } else {
            startDateEpochMs in 1L..tenDaysAgoMs
        }
    }

    fun daysSinceLastVisit(nowMs: Long = System.currentTimeMillis()): Int? {
        if (lastCheckInEpochMs <= 0L) return null
        val diff = (nowMs - lastCheckInEpochMs).coerceAtLeast(0L)
        return TimeUnit.MILLISECONDS.toDays(diff).toInt()
    }

    fun initials(): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "FM"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    fun checkInStatus(todayStartMs: Long = currentDayStartEpochMs()): CheckInMembershipStatus {
        val active = isActive(todayStartMs)
        return when {
            !active -> CheckInMembershipStatus.FEE_DUE
            pendingBalance > 0.0 -> CheckInMembershipStatus.FEE_DUE
            else -> CheckInMembershipStatus.ACTIVE
        }
    }
}

@Entity(tableName = "payments")
data class PaymentRecord(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberPhone: String = "",
    val planType: String = PlanType.MONTHLY.name,
    val planDays: Long = 30L,
    val totalFee: Double = 0.0,
    val amountPaid: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val paymentMode: String = PaymentMode.UPI.name,
    val newExpiryDateEpochMs: Long = 0L,
    val note: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    fun paymentModeEnum(): PaymentMode = PaymentMode.fromRaw(paymentMode)
}

@Entity(tableName = "attendance")
data class AttendanceRecord(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberPhone: String = "",
    val photoBase64: String? = null,
    val checkInDate: String = "",
    val checkInTimeLabel: String = "",
    val checkInMethod: String = CheckInMethod.SEARCH.name,
    val membershipStatus: String = CheckInMembershipStatus.ACTIVE.name,
    val checkInEpochMs: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    fun methodEnum(): CheckInMethod = CheckInMethod.fromRaw(checkInMethod)
    fun statusEnum(): CheckInMembershipStatus = CheckInMembershipStatus.fromRaw(membershipStatus)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun currentDayStartEpochMs(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
