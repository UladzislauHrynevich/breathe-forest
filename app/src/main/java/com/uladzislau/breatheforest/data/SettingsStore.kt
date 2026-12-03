package com.uladzislau.breatheforest.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val onboarded: Boolean,
    val name: String,
    /** ISO 4217 code. Fixed after onboarding: change only via full reset. */
    val currency: String,
    /** N sticks per tree. Fixed after onboarding: change only via full reset. */
    val sticksPerTree: Int,
    val theme: ThemeMode,
    val notifications: Boolean,
    /** When the forest screen was last opened: changes after this are animated once. */
    val forestSeenAt: Long,
)

/** Simple settings. Everything with history (prices, attempts...) lives in Room. */
class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val name = stringPreferencesKey("name")
        val currency = stringPreferencesKey("currency")
        val sticksPerTree = intPreferencesKey("sticks_per_tree")
        val theme = stringPreferencesKey("theme")
        val notifications = booleanPreferencesKey("notifications")
        val forestSeenAt = longPreferencesKey("forest_seen_at")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = Settings(
        onboarded = this[Keys.onboarded] ?: false,
        name = this[Keys.name] ?: "",
        currency = this[Keys.currency] ?: "EUR",
        sticksPerTree = this[Keys.sticksPerTree] ?: 50,
        theme = this[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        notifications = this[Keys.notifications] ?: true,
        forestSeenAt = this[Keys.forestSeenAt] ?: 0L,
    )

    suspend fun setName(name: String) = context.dataStore.edit { it[Keys.name] = name }

    suspend fun setTheme(theme: ThemeMode) = context.dataStore.edit { it[Keys.theme] = theme.name }

    suspend fun setNotifications(on: Boolean) = context.dataStore.edit { it[Keys.notifications] = on }

    /** Full reset: back to onboarding. */
    suspend fun clear() = context.dataStore.edit { it.clear() }

    /** Import: settings from a backup; the app counts as onboarded. */
    suspend fun restore(name: String, currency: String, sticksPerTree: Int, theme: ThemeMode, notifications: Boolean) {
        context.dataStore.edit {
            it[Keys.name] = name
            it[Keys.currency] = currency
            it[Keys.sticksPerTree] = sticksPerTree
            it[Keys.theme] = theme.name
            it[Keys.notifications] = notifications
            it[Keys.onboarded] = true
        }
    }

    suspend fun markForestSeen(at: Long) {
        context.dataStore.edit { it[Keys.forestSeenAt] = at }
    }

    suspend fun completeOnboarding(name: String, currency: String, sticksPerTree: Int) {
        context.dataStore.edit {
            it[Keys.name] = name
            it[Keys.currency] = currency
            it[Keys.sticksPerTree] = sticksPerTree
            it[Keys.onboarded] = true
        }
    }
}
