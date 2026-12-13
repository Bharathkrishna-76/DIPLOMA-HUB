package com.diplomastudyhub.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "diploma_hub_prefs")

class PreferencesDataStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val accentKey = stringPreferencesKey("accent_palette")
    private val lastSignedInUidKey = stringPreferencesKey("last_signed_in_uid")
    private val lastSignedInNameKey = stringPreferencesKey("last_signed_in_name")
    private val lastSignedInRoleKey = stringPreferencesKey("last_signed_in_role")

    private fun readDocKeysKey(uid: String) =
        stringSetPreferencesKey("read_update_doc_keys_${uid.ifBlank { "default" }}")

    private fun readNotificationIdsKey(uid: String) =
        stringSetPreferencesKey("read_notification_ids_${uid.ifBlank { "default" }}")

    val themePreferenceFlow: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        ThemePreference.fromRaw(prefs[themeKey])
    }

    val accentPaletteFlow: Flow<AccentPalette> = context.dataStore.data.map { prefs ->
        AccentPalette.fromRaw(prefs[accentKey])
    }

    fun cachedWelcomeInfoFlow(uid: String?): Flow<Pair<String, String>> = context.dataStore.data.map { prefs ->
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isBlank()) {
            "" to ""
        } else {
            val storedUid = prefs[lastSignedInUidKey].orEmpty()
            if (storedUid == cleanUid) {
                prefs[lastSignedInNameKey].orEmpty() to prefs[lastSignedInRoleKey].orEmpty()
            } else {
                "" to ""
            }
        }
    }

    fun readDocumentUpdateKeysFlow(uid: String): Flow<Set<String>> =
        context.dataStore.data.map { prefs -> prefs[readDocKeysKey(uid)].orEmpty() }

    fun readNotificationIdsFlow(uid: String): Flow<Set<String>> =
        context.dataStore.data.map { prefs -> prefs[readNotificationIdsKey(uid)].orEmpty() }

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

    suspend fun saveLastSignedInUser(uid: String, displayName: String, roleLabel: String) {
        val cleanUid = uid.trim()
        val cleanName = displayName.trim()
        if (cleanUid.isBlank() || cleanName.isBlank()) return
        context.dataStore.edit { prefs ->
            prefs[lastSignedInUidKey] = cleanUid
            prefs[lastSignedInNameKey] = cleanName.take(80)
            prefs[lastSignedInRoleKey] = roleLabel.trim().take(40)
        }
    }

    suspend fun clearLastSignedInUser() {
        context.dataStore.edit { prefs ->
            prefs.remove(lastSignedInUidKey)
            prefs.remove(lastSignedInNameKey)
            prefs.remove(lastSignedInRoleKey)
        }
    }

    suspend fun markDocumentUpdateRead(uid: String, docUpdateKey: String) {
        if (docUpdateKey.isBlank()) return
        val key = readDocKeysKey(uid)
        context.dataStore.edit { prefs ->
            val updated = (prefs[key].orEmpty() + docUpdateKey).toList().takeLast(MAX_STORED_READ_KEYS).toSet()
            prefs[key] = updated
        }
    }

    suspend fun markAllDocumentUpdatesRead(uid: String, docUpdateKeys: Collection<String>) {
        val valid = docUpdateKeys.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        val key = readDocKeysKey(uid)
        context.dataStore.edit { prefs ->
            val updated = (prefs[key].orEmpty() + valid).toList().takeLast(MAX_STORED_READ_KEYS).toSet()
            prefs[key] = updated
        }
    }

    suspend fun markNotificationRead(uid: String, notificationId: String) {
        if (notificationId.isBlank()) return
        val key = readNotificationIdsKey(uid)
        context.dataStore.edit { prefs ->
            val updated = (prefs[key].orEmpty() + notificationId).toList().takeLast(MAX_STORED_READ_KEYS).toSet()
            prefs[key] = updated
        }
    }

    suspend fun markAllUpdatesRead(
        uid: String,
        docUpdateKeys: Collection<String>,
        notificationIds: Collection<String>,
    ) {
        val validDocs = docUpdateKeys.filter { it.isNotBlank() }
        val validNotifs = notificationIds.filter { it.isNotBlank() }
        val docKey = readDocKeysKey(uid)
        val notifKey = readNotificationIdsKey(uid)
        context.dataStore.edit { prefs ->
            if (validDocs.isNotEmpty()) {
                prefs[docKey] = (prefs[docKey].orEmpty() + validDocs).toList().takeLast(MAX_STORED_READ_KEYS).toSet()
            }
            if (validNotifs.isNotEmpty()) {
                prefs[notifKey] = (prefs[notifKey].orEmpty() + validNotifs).toList().takeLast(MAX_STORED_READ_KEYS).toSet()
            }
        }
    }

    companion object {
        private const val MAX_STORED_READ_KEYS = 300
    }
}
