package com.example.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DeskOsSettings
import com.example.data.model.WallpaperId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.deskOsDataStore: DataStore<Preferences> by preferencesDataStore(name = "deskostv_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val WALLPAPER_ID = stringPreferencesKey("wallpaper_id")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val HIGH_VIS_FOCUS = booleanPreferencesKey("high_vis_focus")
        val PINNED_SAF_URIS = stringSetPreferencesKey("pinned_saf_uris")
    }

    val settingsFlow: Flow<DeskOsSettings> = context.deskOsDataStore.data.map { prefs ->
        val wp = prefs[Keys.WALLPAPER_ID]
            ?.let { name -> WallpaperId.entries.firstOrNull { it.name == name } }
            ?: WallpaperId.AURORA
        DeskOsSettings(
            profileName = prefs[Keys.PROFILE_NAME].orEmpty().ifBlank { "Local Profile" },
            wallpaperId = wp,
            use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: false,
            highVisibilityFocus = prefs[Keys.HIGH_VIS_FOCUS] ?: true,
            pinnedSafUris = prefs[Keys.PINNED_SAF_URIS]?.toList().orEmpty(),
        )
    }

    suspend fun setProfileName(name: String) {
        context.deskOsDataStore.edit { it[Keys.PROFILE_NAME] = name.trim().ifBlank { "Local Profile" } }
    }

    suspend fun setWallpaper(wallpaperId: WallpaperId) {
        context.deskOsDataStore.edit { it[Keys.WALLPAPER_ID] = wallpaperId.name }
    }

    suspend fun setUse24HourClock(enabled: Boolean) {
        context.deskOsDataStore.edit { it[Keys.USE_24H_CLOCK] = enabled }
    }

    suspend fun setHighVisibilityFocus(enabled: Boolean) {
        context.deskOsDataStore.edit { it[Keys.HIGH_VIS_FOCUS] = enabled }
    }

    suspend fun addPinnedSafUri(uriString: String) {
        context.deskOsDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_SAF_URIS].orEmpty().toMutableSet()
            current.add(uriString)
            prefs[Keys.PINNED_SAF_URIS] = current
        }
    }

    suspend fun removePinnedSafUri(uriString: String) {
        context.deskOsDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_SAF_URIS].orEmpty().toMutableSet()
            current.remove(uriString)
            prefs[Keys.PINNED_SAF_URIS] = current
        }
    }
}
