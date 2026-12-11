package com.example.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "fitledger_session")

class SessionStore(private val context: Context) {
    private val activePhoneKey = stringPreferencesKey("active_mobile_number")
    private val savedPhonesKey = stringSetPreferencesKey("saved_mobile_numbers")

    val activePhoneFlow: Flow<String?> = context.sessionDataStore.data.map { prefs ->
        prefs[activePhoneKey]
    }

    val savedPhonesFlow: Flow<List<String>> = context.sessionDataStore.data.map { prefs ->
        (prefs[savedPhonesKey] ?: emptySet()).sorted()
    }

    suspend fun signInWithMobileNumber(rawPhone: String): String {
        val normalized = normalizePhoneNumber(rawPhone)
        context.sessionDataStore.edit { prefs ->
            prefs[activePhoneKey] = normalized
            val currentSaved = prefs[savedPhonesKey] ?: emptySet()
            prefs[savedPhonesKey] = currentSaved + normalized
        }
        return normalized
    }

    suspend fun signOut() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(activePhoneKey)
        }
    }

    companion object {
        fun normalizePhoneNumber(rawPhone: String): String {
            val trimmed = rawPhone.trim()
            val hasPlus = trimmed.startsWith("+")
            val digits = trimmed.filter { it.isDigit() }
            return if (hasPlus) "+$digits" else digits
        }
    }
}
