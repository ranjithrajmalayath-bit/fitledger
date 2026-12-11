package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.Member
import com.example.data.currentDayStartEpochMs
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCurrency(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(
        Locale.Builder().setLanguage("en").setRegion("IN").build()
    ).apply {
        maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = 0
    }
    return "₹${formatter.format(amount)}"
}

fun formatDateShort(epochMs: Long): String {
    if (epochMs <= 0L) return "Not set"
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMs))
}

fun formatDateInput(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))
}

fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun calculateExpiryEpochMs(startDateEpochMs: Long, planDays: Long): Long =
    startDateEpochMs + planDays * 86_400_000L

fun sanitizePhoneForWhatsApp(rawPhone: String): String {
    val digits = rawPhone.filter { it.isDigit() }
    return when {
        digits.length == 10 -> "91$digits"
        digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
        else -> digits
    }
}

fun buildWhatsAppReminderUrl(member: Member): String {
    val phoneDigits = sanitizePhoneForWhatsApp(member.phone)
    val expiryStr = formatDateShort(member.expiryDateEpochMs)
    val balanceStr = formatCurrency(member.pendingBalance)
    val todayMs = currentDayStartEpochMs()
    val statusPhrase = if (member.isActive(todayMs)) {
        "is expiring soon on $expiryStr"
    } else {
        "expired on $expiryStr"
    }
    val message = buildString {
        append("Hi ${member.fullName}, ")
        append("this is a friendly reminder from FitLedger Gym that your membership (${member.memberCode}) $statusPhrase. ")
        if (member.pendingBalance > 0.0) {
            append("Pending balance: $balanceStr. ")
        } else {
            append("Pending balance: ₹0. ")
        }
        append("Please renew at the front desk or via UPI to keep your access uninterrupted!")
    }
    val encodedText = Uri.encode(message)
    return "https://wa.me/$phoneDigits?text=$encodedText"
}

fun buildInactiveNudgeWhatsAppUrl(member: Member): String {
    val phoneDigits = sanitizePhoneForWhatsApp(member.phone)
    val days = member.daysSinceLastVisit()
    val visitText = if (days != null) "It has been $days days since your last check-in." else "We haven't seen you check in recently."
    val message = "Hi ${member.fullName}, we miss seeing you at FitLedger Gym! $visitText Your ${member.planEnum().label} pass is active until ${formatDateShort(member.expiryDateEpochMs)}. Drop in for a session today!"
    return "https://wa.me/$phoneDigits?text=${Uri.encode(message)}"
}

fun openWhatsAppUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
