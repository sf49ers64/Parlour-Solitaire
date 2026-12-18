package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.ParlorMusicTrack
import com.example.model.CompanionId
import com.example.model.KlondikeDrawMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.parlorDataStore: DataStore<Preferences> by preferencesDataStore(name = "parlor_settings")

data class ParlorSettings(
    val darkParlorMode: Boolean = true,
    val tableFinishId: String = "emerald",
    val selectedCompanionId: CompanionId = CompanionId.DUCHESS,
    val klondikeDrawMode: KlondikeDrawMode = KlondikeDrawMode.DRAW_ONE,
    val hapticsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicShuffleEnabled: Boolean = true,
    val musicTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ,
    val musicVolume: Float = 0.45f,
    val fourColorDeck: Boolean = false,
    val showCompanionSupport: Boolean = true
)

class ParlorPreferencesRepository(private val context: Context) {
    private object Keys {
        val DARK_PARLOR = booleanPreferencesKey("dark_parlor_mode")
        val TABLE_FINISH = stringPreferencesKey("table_finish_id")
        val SELECTED_COMPANION = stringPreferencesKey("selected_rival_id")
        val KLONDIKE_DRAW_MODE = stringPreferencesKey("klondike_draw_mode")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_SHUFFLE = booleanPreferencesKey("music_shuffle_enabled")
        val MUSIC_TRACK = stringPreferencesKey("music_track")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val FOUR_COLOR_DECK = booleanPreferencesKey("four_color_deck")
        val SHOW_COMPANION_SUPPORT = booleanPreferencesKey("show_banter")
    }

    val settingsFlow: Flow<ParlorSettings> = context.parlorDataStore.data.map { prefs ->
        ParlorSettings(
            darkParlorMode = prefs[Keys.DARK_PARLOR] ?: true,
            tableFinishId = prefs[Keys.TABLE_FINISH] ?: "emerald",
            selectedCompanionId = CompanionId.fromId(prefs[Keys.SELECTED_COMPANION] ?: CompanionId.DUCHESS.id),
            klondikeDrawMode = runCatching {
                KlondikeDrawMode.valueOf(prefs[Keys.KLONDIKE_DRAW_MODE] ?: KlondikeDrawMode.DRAW_ONE.name)
            }.getOrDefault(KlondikeDrawMode.DRAW_ONE),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicShuffleEnabled = prefs[Keys.MUSIC_SHUFFLE] ?: true,
            musicTrack = ParlorMusicTrack.fromId(prefs[Keys.MUSIC_TRACK] ?: ParlorMusicTrack.EVENING_WALTZ.id),
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            fourColorDeck = prefs[Keys.FOUR_COLOR_DECK] ?: false,
            showCompanionSupport = prefs[Keys.SHOW_COMPANION_SUPPORT] ?: true
        )
    }

    suspend fun setDarkParlorMode(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.DARK_PARLOR] = enabled }
    }

    suspend fun setTableFinish(finishId: String) {
        context.parlorDataStore.edit { it[Keys.TABLE_FINISH] = finishId }
    }

    suspend fun setSelectedCompanion(companion: CompanionId) {
        context.parlorDataStore.edit { it[Keys.SELECTED_COMPANION] = companion.id }
    }

    suspend fun setKlondikeDrawMode(mode: KlondikeDrawMode) {
        context.parlorDataStore.edit { it[Keys.KLONDIKE_DRAW_MODE] = mode.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setMusicShuffleEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.MUSIC_SHUFFLE] = enabled }
    }

    suspend fun setMusicTrack(track: ParlorMusicTrack) {
        context.parlorDataStore.edit {
            it[Keys.MUSIC_TRACK] = track.id
            it[Keys.MUSIC_SHUFFLE] = false
        }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.parlorDataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setFourColorDeck(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.FOUR_COLOR_DECK] = enabled }
    }

    suspend fun setShowCompanionSupport(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SHOW_COMPANION_SUPPORT] = enabled }
    }
}
