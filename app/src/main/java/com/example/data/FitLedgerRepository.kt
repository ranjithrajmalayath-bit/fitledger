package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class FitLedgerRepository(
    private val dao: FitLedgerDao,
    private val currentUserId: String
) {
    fun observeMembers(): Flow<List<Member>> = dao.observeMembers(currentUserId)

    fun observePayments(): Flow<List<PaymentRecord>> = dao.observePayments(currentUserId)

    fun observeAttendance(): Flow<List<AttendanceRecord>> = dao.observeAttendance(currentUserId)

    suspend fun addMemberWithInitialPayment(
        fullName: String,
        phone: String,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaid: Double,
        paymentMode: PaymentMode,
        photoBase64: String?,
        notes: String?
    ): Result<Member> {
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(24)
            require(cleanName.isNotEmpty()) { "Member name is required" }
            require(cleanPhone.length >= 5) { "Valid phone number is required" }
            require(totalFee >= 0.0 && amountPaid >= 0.0) { "Fee amounts cannot be negative" }

            val nowMs = System.currentTimeMillis()
            val memberId = UUID.randomUUID().toString()
            val memberCode = "FL-${1000 + Random.nextInt(9000)}"
            val pending = max(0.0, totalFee - amountPaid)
            val expiryEpochMs = startDateEpochMs + planType.days * 86_400_000L
            val cleanPhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 45000 }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(200)

            val member = Member(
                id = memberId,
                userId = currentUserId,
                memberCode = memberCode,
                fullName = cleanName,
                phone = cleanPhone,
                planType = planType.name,
                planDays = planType.days,
                startDateEpochMs = startDateEpochMs,
                expiryDateEpochMs = expiryEpochMs,
                totalFee = totalFee,
                amountPaid = amountPaid,
                pendingBalance = pending,
                lastPaymentMode = paymentMode.name,
                photoBase64 = cleanPhoto,
                lastCheckInEpochMs = 0L,
                lastCheckInDate = null,
                notes = cleanNotes,
                createdAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs
            )

            val initialPayment = if (totalFee > 0.0 || amountPaid > 0.0) {
                PaymentRecord(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    memberId = memberId,
                    memberName = cleanName,
                    memberPhone = cleanPhone,
                    planType = planType.name,
                    planDays = planType.days,
                    totalFee = totalFee,
                    amountPaid = amountPaid,
                    pendingBalance = pending,
                    paymentMode = paymentMode.name,
                    newExpiryDateEpochMs = expiryEpochMs,
                    note = "Initial membership registration",
                    createdAtEpochMs = nowMs
                )
            } else {
                null
            }

            dao.insertMemberAndPayment(member, initialPayment)
            Result.success(member)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMemberProfile(
        existing: Member,
        fullName: String,
        phone: String,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaid: Double,
        paymentMode: PaymentMode,
        photoBase64: String?,
        notes: String?
    ): Result<Unit> {
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(24)
            require(cleanName.isNotEmpty()) { "Member name is required" }
            require(cleanPhone.length >= 5) { "Valid phone number is required" }
            require(totalFee >= 0.0 && amountPaid >= 0.0) { "Fee amounts cannot be negative" }

            val pending = max(0.0, totalFee - amountPaid)
            val expiryEpochMs = startDateEpochMs + planType.days * 86_400_000L
            val cleanPhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 45000 }
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(200)

            val updated = existing.copy(
                memberCode = existing.memberCode.ifBlank { "FL-${1000 + Random.nextInt(9000)}" },
                fullName = cleanName,
                phone = cleanPhone,
                planType = planType.name,
                planDays = planType.days,
                startDateEpochMs = startDateEpochMs,
                expiryDateEpochMs = expiryEpochMs,
                totalFee = totalFee,
                amountPaid = amountPaid,
                pendingBalance = pending,
                lastPaymentMode = paymentMode.name,
                photoBase64 = cleanPhoto,
                notes = cleanNotes,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            dao.updateMember(updated)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logRenewalOrBalancePayment(
        member: Member,
        isRenewal: Boolean,
        planType: PlanType,
        startDateEpochMs: Long,
        totalFee: Double,
        amountPaidNow: Double,
        paymentMode: PaymentMode,
        note: String?
    ): Result<Unit> {
        return try {
            require(totalFee >= 0.0 && amountPaidNow >= 0.0) { "Fee values cannot be negative" }

            val nowMs = System.currentTimeMillis()
            val newStart = if (isRenewal) startDateEpochMs else member.startDateEpochMs
            val newPlanType = if (isRenewal) planType.name else member.planType
            val newPlanDays = if (isRenewal) planType.days else member.planDays
            val newExpiry = if (isRenewal) {
                startDateEpochMs + planType.days * 86_400_000L
            } else {
                member.expiryDateEpochMs
            }

            val updatedTotalFee = if (isRenewal) totalFee else member.totalFee
            val updatedAmountPaid = if (isRenewal) amountPaidNow else (member.amountPaid + amountPaidNow)
            val updatedPending = max(0.0, updatedTotalFee - updatedAmountPaid)

            val updatedMember = member.copy(
                planType = newPlanType,
                planDays = newPlanDays,
                startDateEpochMs = newStart,
                expiryDateEpochMs = newExpiry,
                totalFee = updatedTotalFee,
                amountPaid = updatedAmountPaid,
                pendingBalance = updatedPending,
                lastPaymentMode = paymentMode.name,
                updatedAtEpochMs = nowMs
            )

            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val payment = PaymentRecord(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                memberId = member.id,
                memberName = member.fullName,
                memberPhone = member.phone,
                planType = if (isRenewal) planType.name else "BALANCE_CLEAR",
                planDays = if (isRenewal) planType.days else 0L,
                totalFee = updatedTotalFee,
                amountPaid = amountPaidNow,
                pendingBalance = updatedPending,
                paymentMode = paymentMode.name,
                newExpiryDateEpochMs = newExpiry,
                note = cleanNote,
                createdAtEpochMs = nowMs
            )

            dao.updateMemberAndInsertPayment(updatedMember, payment)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logAttendanceCheckIn(
        member: Member,
        method: CheckInMethod
    ): Result<AttendanceRecord> {
        return try {
            val nowMs = System.currentTimeMillis()
            val nowDate = Date(nowMs)
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(nowDate)
            val timeLabel = SimpleDateFormat("hh:mm a", Locale.US).format(nowDate)
            val status = member.checkInStatus()

            val attendance = AttendanceRecord(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                memberId = member.id,
                memberCode = member.memberCode,
                memberName = member.fullName,
                memberPhone = member.phone,
                photoBase64 = member.photoBase64,
                checkInDate = dateKey,
                checkInTimeLabel = timeLabel,
                checkInMethod = method.name,
                membershipStatus = status.name,
                checkInEpochMs = nowMs,
                createdAtEpochMs = nowMs
            )

            val updatedMember = member.copy(
                lastCheckInEpochMs = nowMs,
                lastCheckInDate = dateKey,
                updatedAtEpochMs = nowMs
            )

            dao.recordCheckIn(updatedMember, attendance)
            Result.success(attendance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMember(member: Member): Result<Unit> {
        return try {
            dao.deleteMember(member)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
