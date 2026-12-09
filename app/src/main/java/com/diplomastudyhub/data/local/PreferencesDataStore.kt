package com.diplomastudyhub.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "diploma_hub_prefs")

class PreferencesDataStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val accentKey = stringPreferencesKey("accent_palette")

    val themePreferenceFlow: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        ThemePreference.fromRaw(prefs[themeKey])
    }

    val accentPaletteFlow: Flow<AccentPalette> = context.dataStore.data.map { prefs ->
        AccentPalette.fromRaw(prefs[accentKey])
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[themeKey] = preference.name
        }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.dataStore.edit { prefs ->
            prefs[accentKey] = palette.name
        }
    }
}
