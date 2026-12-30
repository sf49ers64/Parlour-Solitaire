package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CompanionId
import com.example.model.KlondikeDrawMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.parlorDataStore: DataStore<Preferences> by preferencesDataStore(name = "parlor_settings")

class ParlorPreferencesRepository(private val context: Context) : ParlorSettingsStore {
    private object Keys {
        val DARK_PARLOR = booleanPreferencesKey("dark_parlor_mode")
        val TABLE_FINISH = stringPreferencesKey("table_finish_id")
        val SELECTED_COMPANION = stringPreferencesKey("selected_rival_id")
        val KLONDIKE_DRAW_MODE = stringPreferencesKey("klondike_draw_mode")
        val KLONDIKE_ALLOW_FOUNDATION_PULL = booleanPreferencesKey("klondike_allow_foundation_pull")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val FOUR_COLOR_DECK = booleanPreferencesKey("four_color_deck")
        val SHOW_COMPANION_SUPPORT = booleanPreferencesKey("show_banter")
    }

    override val settingsFlow: Flow<ParlorSettings> = context.parlorDataStore.data.map { prefs ->
        ParlorSettings(
            darkParlorMode = prefs[Keys.DARK_PARLOR] ?: true,
            tableFinishId = prefs[Keys.TABLE_FINISH] ?: "emerald",
            selectedCompanionId = CompanionId.fromId(prefs[Keys.SELECTED_COMPANION] ?: CompanionId.DUCHESS.id),
            klondikeDrawMode = runCatching {
                KlondikeDrawMode.valueOf(prefs[Keys.KLONDIKE_DRAW_MODE] ?: KlondikeDrawMode.DRAW_ONE.name)
            }.getOrDefault(KlondikeDrawMode.DRAW_ONE),
            klondikeAllowFoundationPull = prefs[Keys.KLONDIKE_ALLOW_FOUNDATION_PULL] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            fourColorDeck = prefs[Keys.FOUR_COLOR_DECK] ?: false,
            showCompanionSupport = prefs[Keys.SHOW_COMPANION_SUPPORT] ?: true
        )
    }

    override suspend fun setDarkParlorMode(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.DARK_PARLOR] = enabled }
    }

    override suspend fun setTableFinish(finishId: String) {
        context.parlorDataStore.edit { it[Keys.TABLE_FINISH] = finishId }
    }

    override suspend fun setSelectedCompanion(companion: CompanionId) {
        context.parlorDataStore.edit { it[Keys.SELECTED_COMPANION] = companion.id }
    }

    override suspend fun setKlondikeDrawMode(mode: KlondikeDrawMode) {
        context.parlorDataStore.edit { it[Keys.KLONDIKE_DRAW_MODE] = mode.name }
    }

    override suspend fun setKlondikeAllowFoundationPull(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.KLONDIKE_ALLOW_FOUNDATION_PULL] = enabled }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    override suspend fun setSfxEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    override suspend fun setMusicEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    override suspend fun setMusicVolume(volume: Float) {
        context.parlorDataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    override suspend fun setFourColorDeck(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.FOUR_COLOR_DECK] = enabled }
    }

    override suspend fun setShowCompanionSupport(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SHOW_COMPANION_SUPPORT] = enabled }
    }
}
