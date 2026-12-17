package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.ecoTreadDataStore by preferencesDataStore(name = "ecotread_prefs")

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class HudAccentTheme(val label: String) {
    EMERALD_HUD("Emerald HUD"),
    CYAN_PULSE("Cyan Pulse"),
    AMBER_SPORT("Amber Sport"),
    COBALT_EV("Cobalt EV");

    companion object {
        fun fromRaw(raw: String?): HudAccentTheme =
            entries.firstOrNull { it.name == raw } ?: EMERALD_HUD
    }
}

data class SavedAccountEntry(
    val uid: String,
    val displayName: String,
    val identifier: String,
    val providerLabel: String,
    val lastUsedMs: Long
)

data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: HudAccentTheme = HudAccentTheme.EMERALD_HUD,
    val selectedVehicleId: String = "tata_nexon_petrol",
    val savedAccounts: List<SavedAccountEntry> = emptyList()
)

class AppPreferencesStore(private val context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val SELECTED_VEHICLE_ID = stringPreferencesKey("selected_vehicle_id")
        val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")
    }

    val preferencesFlow: Flow<AppPreferencesState> = appContext.ecoTreadDataStore.data.map { prefs ->
        AppPreferencesState(
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            accentTheme = HudAccentTheme.fromRaw(prefs[Keys.ACCENT_THEME]),
            selectedVehicleId = prefs[Keys.SELECTED_VEHICLE_ID] ?: "tata_nexon_petrol",
            savedAccounts = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setAccentTheme(accent: HudAccentTheme) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = accent.name
        }
    }

    suspend fun setSelectedVehicleId(vehicleId: String) {
        appContext.ecoTreadDataStore.edit { prefs ->
            prefs[Keys.SELECTED_VEHICLE_ID] = vehicleId
        }
    }

    suspend fun upsertSavedAccount(entry: SavedAccountEntry) {
        appContext.ecoTreadDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON]).toMutableList()
            current.removeAll { it.uid == entry.uid }
            current.add(0, entry)
            prefs[Keys.SAVED_ACCOUNTS_JSON] = encodeAccounts(current.take(6))
        }
    }

    suspend fun removeSavedAccount(uid: String) {
        appContext.ecoTreadDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[Keys.SAVED_ACCOUNTS_JSON])
                .filterNot { it.uid == uid }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = encodeAccounts(current)
        }
    }

    private fun decodeAccounts(raw: String?): List<SavedAccountEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val uid = obj.optString("uid")
                if (uid.isBlank()) return@mapNotNull null
                SavedAccountEntry(
                    uid = uid,
                    displayName = obj.optString("displayName", "Driver"),
                    identifier = obj.optString("identifier", ""),
                    providerLabel = obj.optString("providerLabel", "Google"),
                    lastUsedMs = obj.optLong("lastUsedMs", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeAccounts(list: List<SavedAccountEntry>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("uid", item.uid)
                    put("displayName", item.displayName)
                    put("identifier", item.identifier)
                    put("providerLabel", item.providerLabel)
                    put("lastUsedMs", item.lastUsedMs)
                }
            )
        }
        return array.toString()
    }
}
