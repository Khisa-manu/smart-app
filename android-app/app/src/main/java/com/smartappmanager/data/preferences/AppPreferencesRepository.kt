package com.smartappmanager.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_app_manager_prefs")

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

@Singleton
class AppPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ROOT_MODE_AUTHORIZED = booleanPreferencesKey("root_mode_authorized")
        val ADB_MODE_ENABLED = booleanPreferencesKey("adb_mode_enabled")
        val LAUNCHER_HIDDEN_PACKAGES = stringSetPreferencesKey("launcher_hidden_packages")
        val LAST_RECONCILIATION_MS = longPreferencesKey("last_reconciliation_ms")
    }

    val themePreference: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        runCatching {
            ThemePreference.valueOf(prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name)
        }.getOrDefault(ThemePreference.SYSTEM)
    }

    val isMonitoringEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.MONITORING_ENABLED] ?: true }
    val isOnboardingCompleted: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDING_COMPLETED] ?: false }
    val isRootAuthorized: Flow<Boolean> = context.dataStore.data.map { it[Keys.ROOT_MODE_AUTHORIZED] ?: false }
    val isAdbModeEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.ADB_MODE_ENABLED] ?: false }
    val launcherHiddenPackages: Flow<Set<String>> = context.dataStore.data.map { it[Keys.LAUNCHER_HIDDEN_PACKAGES] ?: emptySet() }

    suspend fun setTheme(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setRootAuthorized(authorized: Boolean) {
        context.dataStore.edit { it[Keys.ROOT_MODE_AUTHORIZED] = authorized }
    }

    suspend fun setAdbModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ADB_MODE_ENABLED] = enabled }
    }

    suspend fun addLauncherHiddenPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.LAUNCHER_HIDDEN_PACKAGES] ?: emptySet()
            prefs[Keys.LAUNCHER_HIDDEN_PACKAGES] = current + packageName
        }
    }

    suspend fun removeLauncherHiddenPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.LAUNCHER_HIDDEN_PACKAGES] ?: emptySet()
            prefs[Keys.LAUNCHER_HIDDEN_PACKAGES] = current - packageName
        }
    }

    suspend fun updateLastReconciliation(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_RECONCILIATION_MS] = timestampMs }
    }
}
