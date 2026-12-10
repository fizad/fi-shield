package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.dns.BlockResponseMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "netshield_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

data class UserPreferences(
    val selectedProviderId: String = "adguard_dns",
    val isAdFilteringEnabled: Boolean = true,
    val useDoh: Boolean = true,
    val blockResponseMode: BlockResponseMode = BlockResponseMode.ZERO_IP,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SELECTED_PROVIDER_ID = stringPreferencesKey("selected_provider_id")
        val AD_FILTERING_ENABLED = booleanPreferencesKey("ad_filtering_enabled")
        val USE_DOH = booleanPreferencesKey("use_doh")
        val BLOCK_RESPONSE_MODE = stringPreferencesKey("block_response_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.BLOCK_RESPONSE_MODE] ?: BlockResponseMode.ZERO_IP.name
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        UserPreferences(
            selectedProviderId = prefs[Keys.SELECTED_PROVIDER_ID] ?: "adguard_dns",
            isAdFilteringEnabled = prefs[Keys.AD_FILTERING_ENABLED] ?: true,
            useDoh = prefs[Keys.USE_DOH] ?: true,
            blockResponseMode = runCatching { BlockResponseMode.valueOf(modeName) }
                .getOrDefault(BlockResponseMode.ZERO_IP),
            themeMode = runCatching { ThemeMode.valueOf(themeName) }
                .getOrDefault(ThemeMode.SYSTEM)
        )
    }

    suspend fun setSelectedProvider(providerId: String) {
        context.dataStore.edit { it[Keys.SELECTED_PROVIDER_ID] = providerId }
    }

    suspend fun setAdFilteringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AD_FILTERING_ENABLED] = enabled }
    }

    suspend fun setUseDoh(useDoh: Boolean) {
        context.dataStore.edit { it[Keys.USE_DOH] = useDoh }
    }

    suspend fun setBlockResponseMode(mode: BlockResponseMode) {
        context.dataStore.edit { it[Keys.BLOCK_RESPONSE_MODE] = mode.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
