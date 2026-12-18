package com.example.data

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

private val Context.dailyThumbDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "dailythumb_settings")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.dailyThumbDataStore

    val settingsFlow: Flow<DailyThumbSettings> =
        dataStore.data.map { prefs -> mapPreferencesToSettings(prefs) }

    suspend fun getSettings(): DailyThumbSettings = settingsFlow.first()

    suspend fun updatePhoneNumber(phoneNumber: String) {
        dataStore.edit { it[KEY_PHONE_NUMBER] = phoneNumber }
    }

    suspend fun updateMessageText(messageText: String) {
        dataStore.edit { it[KEY_MESSAGE_TEXT] = messageText }
    }

    suspend fun updateTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[KEY_HOUR] = hour.coerceIn(0, 23)
            it[KEY_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_IS_ENABLED] = enabled }
    }

    suspend fun updateEnabledDays(days: Set<Weekday>) {
        dataStore.edit { it[KEY_ENABLED_DAYS] = days.map { day -> day.name }.toSet() }
    }

    suspend fun updateUseWhatsAppBusiness(useBusiness: Boolean) {
        dataStore.edit { it[KEY_USE_WHATSAPP_BUSINESS] = useBusiness }
    }

    suspend fun updateDarkMode(darkMode: Boolean) {
        dataStore.edit { it[KEY_DARK_MODE] = darkMode }
    }

    suspend fun updateNextScheduledMillis(millis: Long) {
        dataStore.edit { it[KEY_NEXT_SCHEDULED_MILLIS] = millis }
    }

    suspend fun recordResult(
        status: SendResultStatus,
        timestampMillis: Long = System.currentTimeMillis(),
        detail: String = "",
    ) {
        dataStore.edit {
            it[KEY_LAST_STATUS] = status.name
            it[KEY_LAST_TIMESTAMP] = timestampMillis
            it[KEY_LAST_DETAIL] = detail
        }
    }

    suspend fun setPendingAutoSend(pending: PendingAutoSend) {
        dataStore.edit {
            it[KEY_PENDING_ATTEMPT_ID] = pending.attemptId
            it[KEY_PENDING_EXPIRES_AT] = pending.expiresAtMillis
            it[KEY_PENDING_PHONE] = pending.phoneNumber
            it[KEY_PENDING_MESSAGE] = pending.messageText
            it[KEY_PENDING_PACKAGE] = pending.targetPackage
        }
    }

    suspend fun clearPendingAutoSend() {
        dataStore.edit {
            it.remove(KEY_PENDING_ATTEMPT_ID)
            it.remove(KEY_PENDING_EXPIRES_AT)
            it.remove(KEY_PENDING_PHONE)
            it.remove(KEY_PENDING_MESSAGE)
            it.remove(KEY_PENDING_PACKAGE)
        }
    }

    suspend fun getPendingAutoSend(): PendingAutoSend? {
        val prefs = dataStore.data.first()
        val attemptId = prefs[KEY_PENDING_ATTEMPT_ID] ?: return null
        val expiresAt = prefs[KEY_PENDING_EXPIRES_AT] ?: return null
        val phone = prefs[KEY_PENDING_PHONE] ?: return null
        val message = prefs[KEY_PENDING_MESSAGE] ?: DailyThumbSettings.DEFAULT_MESSAGE
        val pkg = prefs[KEY_PENDING_PACKAGE] ?: DailyThumbSettings.PACKAGE_WHATSAPP
        return PendingAutoSend(
            attemptId = attemptId,
            expiresAtMillis = expiresAt,
            phoneNumber = phone,
            messageText = message,
            targetPackage = pkg,
        )
    }

    private fun mapPreferencesToSettings(prefs: Preferences): DailyThumbSettings {
        val storedDays = prefs[KEY_ENABLED_DAYS]
        val parsedDays =
            if (storedDays == null) {
                Weekday.DEFAULT_ENABLED
            } else {
                storedDays.mapNotNull { name -> runCatching { Weekday.valueOf(name) }.getOrNull() }.toSet()
            }

        val statusName = prefs[KEY_LAST_STATUS]
        val status =
            if (statusName != null) {
                runCatching { SendResultStatus.valueOf(statusName) }.getOrDefault(SendResultStatus.NONE)
            } else {
                SendResultStatus.NONE
            }

        return DailyThumbSettings(
            phoneNumber = prefs[KEY_PHONE_NUMBER] ?: "",
            messageText = prefs[KEY_MESSAGE_TEXT] ?: DailyThumbSettings.DEFAULT_MESSAGE,
            hour = prefs[KEY_HOUR] ?: DailyThumbSettings.DEFAULT_HOUR,
            minute = prefs[KEY_MINUTE] ?: DailyThumbSettings.DEFAULT_MINUTE,
            isEnabled = prefs[KEY_IS_ENABLED] ?: false,
            enabledDays = parsedDays,
            useWhatsAppBusiness = prefs[KEY_USE_WHATSAPP_BUSINESS] ?: false,
            darkMode = prefs[KEY_DARK_MODE] ?: true,
            lastResult =
                SendResult(
                    status = status,
                    timestampMillis = prefs[KEY_LAST_TIMESTAMP] ?: 0L,
                    detail = prefs[KEY_LAST_DETAIL] ?: "",
                ),
            nextScheduledMillis = prefs[KEY_NEXT_SCHEDULED_MILLIS] ?: 0L,
        )
    }

    companion object {
        private val KEY_PHONE_NUMBER = stringPreferencesKey("phone_number")
        private val KEY_MESSAGE_TEXT = stringPreferencesKey("message_text")
        private val KEY_HOUR = intPreferencesKey("send_hour")
        private val KEY_MINUTE = intPreferencesKey("send_minute")
        private val KEY_IS_ENABLED = booleanPreferencesKey("is_enabled")
        private val KEY_ENABLED_DAYS = stringSetPreferencesKey("enabled_days")
        private val KEY_USE_WHATSAPP_BUSINESS = booleanPreferencesKey("use_whatsapp_business")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_LAST_STATUS = stringPreferencesKey("last_status")
        private val KEY_LAST_TIMESTAMP = longPreferencesKey("last_timestamp")
        private val KEY_LAST_DETAIL = stringPreferencesKey("last_detail")
        private val KEY_NEXT_SCHEDULED_MILLIS = longPreferencesKey("next_scheduled_millis")

        private val KEY_PENDING_ATTEMPT_ID = longPreferencesKey("pending_attempt_id")
        private val KEY_PENDING_EXPIRES_AT = longPreferencesKey("pending_expires_at")
        private val KEY_PENDING_PHONE = stringPreferencesKey("pending_phone")
        private val KEY_PENDING_MESSAGE = stringPreferencesKey("pending_message")
        private val KEY_PENDING_PACKAGE = stringPreferencesKey("pending_package")
    }
}
