package com.personal.workbench.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.settingsDataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val reminderEnabled: Boolean = true,
    val patternId: String = "two_short_one_long",
    val customPattern: String = "",
    val showBackupReminder: Boolean = true,
    val completionHaptic: Boolean = true,
    val lastBackupAt: Long = 0L,
    /** 响铃模式：off / normal / forced，见 domain/RingPolicy */
    val ringMode: String = "off"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val PATTERN_ID = stringPreferencesKey("pattern_id")
        val CUSTOM_PATTERN = stringPreferencesKey("custom_pattern")
        val SHOW_BACKUP_REMINDER = booleanPreferencesKey("show_backup_reminder")
        val COMPLETION_HAPTIC = booleanPreferencesKey("completion_haptic")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val RING_MODE = stringPreferencesKey("ring_mode")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { it.toAppSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setReminderEnabled(value: Boolean) = edit { it[Keys.REMINDER_ENABLED] = value }
    suspend fun setPattern(id: String, custom: String) = edit {
        it[Keys.PATTERN_ID] = id
        it[Keys.CUSTOM_PATTERN] = custom
    }
    suspend fun setShowBackupReminder(value: Boolean) = edit { it[Keys.SHOW_BACKUP_REMINDER] = value }
    suspend fun setCompletionHaptic(value: Boolean) = edit { it[Keys.COMPLETION_HAPTIC] = value }
    suspend fun setLastBackupAt(value: Long) = edit { it[Keys.LAST_BACKUP_AT] = value }
    suspend fun setRingMode(value: String) = edit { it[Keys.RING_MODE] = value }

    /** 恢复备份时整体覆盖偏好 */
    suspend fun replaceAll(value: AppSettings) = edit { prefs ->
        prefs[Keys.REMINDER_ENABLED] = value.reminderEnabled
        prefs[Keys.PATTERN_ID] = value.patternId
        prefs[Keys.CUSTOM_PATTERN] = value.customPattern
        prefs[Keys.SHOW_BACKUP_REMINDER] = value.showBackupReminder
        prefs[Keys.COMPLETION_HAPTIC] = value.completionHaptic
        prefs[Keys.LAST_BACKUP_AT] = value.lastBackupAt
        // 旧备份（schemaVersion 1）不含 ring_mode，Gson 反序列化后可能为 null，这里兜底
        prefs[Keys.RING_MODE] = value.ringMode ?: "off"
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { prefs -> block(prefs) }
    }

    private fun Preferences.toAppSettings() = AppSettings(
        reminderEnabled = this[Keys.REMINDER_ENABLED] ?: true,
        patternId = this[Keys.PATTERN_ID] ?: "two_short_one_long",
        customPattern = this[Keys.CUSTOM_PATTERN] ?: "",
        showBackupReminder = this[Keys.SHOW_BACKUP_REMINDER] ?: true,
        completionHaptic = this[Keys.COMPLETION_HAPTIC] ?: true,
        lastBackupAt = this[Keys.LAST_BACKUP_AT] ?: 0L,
        ringMode = this[Keys.RING_MODE] ?: "off"
    )
}
