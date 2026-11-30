package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.focusDataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_study_prefs")

data class PersistedFocusLock(
    val active: Boolean = false,
    val sessionId: String = "",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val activeVerifiedSeconds: Long = 0L,
    val lastHeartbeatMs: Long = 0L,
    val durationMinutes: Int = 25,
    val subject: String = "Deep Study",
    val strictMode: Boolean = false,
    val blockedPackages: Set<String> = emptySet(),
    val activeUserId: String = "guest_local"
)

class FocusPreferences(private val context: Context) {
    private val dataStore = context.applicationContext.focusDataStore

    private object Keys {
        val FOCUS_ACTIVE = booleanPreferencesKey("focus_active")
        val FOCUS_SESSION_ID = stringPreferencesKey("focus_session_id")
        val FOCUS_START_MS = longPreferencesKey("focus_start_ms")
        val FOCUS_END_MS = longPreferencesKey("focus_end_ms")
        val FOCUS_ACTIVE_VERIFIED_SEC = longPreferencesKey("focus_active_verified_sec")
        val FOCUS_LAST_HEARTBEAT_MS = longPreferencesKey("focus_last_heartbeat_ms")
        val FOCUS_DURATION_MIN = intPreferencesKey("focus_duration_min")
        val FOCUS_SUBJECT = stringPreferencesKey("focus_subject")
        val FOCUS_STRICT = booleanPreferencesKey("focus_strict")
        val BLOCKED_PACKAGES = stringSetPreferencesKey("blocked_packages")
        val FOCUS_USER_ID = stringPreferencesKey("focus_user_id")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val NOTIFIED_KEYS = stringSetPreferencesKey("notified_event_keys")
    }

    val darkModeFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE] ?: true
    }

    val focusLockFlow: Flow<PersistedFocusLock> = dataStore.data.map { prefs ->
        PersistedFocusLock(
            active = prefs[Keys.FOCUS_ACTIVE] ?: false,
            sessionId = prefs[Keys.FOCUS_SESSION_ID] ?: "",
            startTimeMs = prefs[Keys.FOCUS_START_MS] ?: 0L,
            endTimeMs = prefs[Keys.FOCUS_END_MS] ?: 0L,
            activeVerifiedSeconds = prefs[Keys.FOCUS_ACTIVE_VERIFIED_SEC] ?: 0L,
            lastHeartbeatMs = prefs[Keys.FOCUS_LAST_HEARTBEAT_MS] ?: 0L,
            durationMinutes = prefs[Keys.FOCUS_DURATION_MIN] ?: 25,
            subject = prefs[Keys.FOCUS_SUBJECT] ?: "Deep Study",
            strictMode = prefs[Keys.FOCUS_STRICT] ?: false,
            blockedPackages = prefs[Keys.BLOCKED_PACKAGES] ?: emptySet(),
            activeUserId = prefs[Keys.FOCUS_USER_ID] ?: "guest_local"
        )
    }

    suspend fun getFocusLockOnce(): PersistedFocusLock = focusLockFlow.first()

    suspend fun saveBlockedPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.BLOCKED_PACKAGES] = packages
        }
    }

    suspend fun startFocusSession(
        sessionId: String,
        startTimeMs: Long,
        endTimeMs: Long,
        durationMinutes: Int,
        subject: String,
        strictMode: Boolean,
        blockedPackages: Set<String>,
        userId: String
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.FOCUS_ACTIVE] = true
            prefs[Keys.FOCUS_SESSION_ID] = sessionId
            prefs[Keys.FOCUS_START_MS] = startTimeMs
            prefs[Keys.FOCUS_END_MS] = endTimeMs
            prefs[Keys.FOCUS_ACTIVE_VERIFIED_SEC] = 0L
            prefs[Keys.FOCUS_LAST_HEARTBEAT_MS] = startTimeMs
            prefs[Keys.FOCUS_DURATION_MIN] = durationMinutes
            prefs[Keys.FOCUS_SUBJECT] = subject
            prefs[Keys.FOCUS_STRICT] = strictMode
            prefs[Keys.BLOCKED_PACKAGES] = blockedPackages
            prefs[Keys.FOCUS_USER_ID] = userId
        }
    }

    suspend fun updateActiveHeartbeat(activeVerifiedSeconds: Long, heartbeatMs: Long, newEndTimeMs: Long? = null) {
        dataStore.edit { prefs ->
            prefs[Keys.FOCUS_ACTIVE_VERIFIED_SEC] = activeVerifiedSeconds
            prefs[Keys.FOCUS_LAST_HEARTBEAT_MS] = heartbeatMs
            if (newEndTimeMs != null) {
                prefs[Keys.FOCUS_END_MS] = newEndTimeMs
            }
        }
    }

    suspend fun clearFocusSession() {
        dataStore.edit { prefs ->
            prefs[Keys.FOCUS_ACTIVE] = false
            prefs[Keys.FOCUS_SESSION_ID] = ""
            prefs[Keys.FOCUS_START_MS] = 0L
            prefs[Keys.FOCUS_END_MS] = 0L
            prefs[Keys.FOCUS_ACTIVE_VERIFIED_SEC] = 0L
            prefs[Keys.FOCUS_LAST_HEARTBEAT_MS] = 0L
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun getNotifiedEventKeys(): Set<String> = dataStore.data.first()[Keys.NOTIFIED_KEYS] ?: emptySet()

    suspend fun markNotificationSent(key: String) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.NOTIFIED_KEYS] ?: emptySet()).toMutableSet()
            if (current.size > 120) {
                val trimmed = current.toList().takeLast(80).toMutableSet()
                trimmed.add(key)
                prefs[Keys.NOTIFIED_KEYS] = trimmed
            } else {
                current.add(key)
                prefs[Keys.NOTIFIED_KEYS] = current
            }
        }
    }
}
