package com.example.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "alrukn_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_ACCOUNT_ID = longPreferencesKey("last_account_id")
        val LAST_CURRENCY_CODE = stringPreferencesKey("last_currency_code")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.LIGHT)
    }

    val lastAccountId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_ACCOUNT_ID]
    }

    val lastCurrencyCode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_CURRENCY_CODE] ?: "SDG"
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLastUsedAccountAndCurrency(accountId: Long, currencyCode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_ACCOUNT_ID] = accountId
            prefs[Keys.LAST_CURRENCY_CODE] = currencyCode
        }
    }
}
