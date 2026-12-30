package com.example.data

import com.example.model.CompanionId
import com.example.model.KlondikeDrawMode
import kotlinx.browser.window
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BrowserSettingsStore : ParlorSettingsStore {
    private object Keys {
        const val DARK_PARLOR = "parlour_dark_mode"
        const val TABLE_FINISH = "parlour_table_finish"
        const val SELECTED_COMPANION = "parlour_selected_companion"
        const val KLONDIKE_DRAW_MODE = "parlour_klondike_draw_mode"
        const val KLONDIKE_ALLOW_FOUNDATION_PULL = "parlour_klondike_allow_foundation_pull"
        const val HAPTICS = "parlour_haptics_enabled"
        const val SFX_ENABLED = "parlour_sfx_enabled"
        const val MUSIC_ENABLED = "parlour_music_enabled"
        const val MUSIC_VOLUME = "parlour_music_volume"
        const val FOUR_COLOR_DECK = "parlour_four_color_deck"
        const val SHOW_COMPANION_SUPPORT = "parlour_show_companion_support"
    }

    private val _settings = MutableStateFlow(loadInitial())
    override val settingsFlow: Flow<ParlorSettings> = _settings.asStateFlow()

    private fun readString(key: String): String? =
        runCatching { window.localStorage.getItem(key) }.getOrNull()

    private fun writeString(key: String, value: String) {
        runCatching { window.localStorage.setItem(key, value) }
    }

    private fun loadInitial(): ParlorSettings = ParlorSettings(
        darkParlorMode = readString(Keys.DARK_PARLOR)?.toBooleanStrictOrNull() ?: true,
        tableFinishId = readString(Keys.TABLE_FINISH) ?: "emerald",
        selectedCompanionId = CompanionId.fromId(readString(Keys.SELECTED_COMPANION) ?: CompanionId.DUCHESS.id),
        klondikeDrawMode = runCatching {
            KlondikeDrawMode.valueOf(readString(Keys.KLONDIKE_DRAW_MODE) ?: KlondikeDrawMode.DRAW_ONE.name)
        }.getOrDefault(KlondikeDrawMode.DRAW_ONE),
        klondikeAllowFoundationPull = readString(Keys.KLONDIKE_ALLOW_FOUNDATION_PULL)?.toBooleanStrictOrNull() ?: false,
        hapticsEnabled = readString(Keys.HAPTICS)?.toBooleanStrictOrNull() ?: true,
        sfxEnabled = readString(Keys.SFX_ENABLED)?.toBooleanStrictOrNull() ?: true,
        musicEnabled = readString(Keys.MUSIC_ENABLED)?.toBooleanStrictOrNull() ?: true,
        musicVolume = readString(Keys.MUSIC_VOLUME)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.45f,
        fourColorDeck = readString(Keys.FOUR_COLOR_DECK)?.toBooleanStrictOrNull() ?: false,
        showCompanionSupport = readString(Keys.SHOW_COMPANION_SUPPORT)?.toBooleanStrictOrNull() ?: true
    )

    override suspend fun setDarkParlorMode(enabled: Boolean) {
        writeString(Keys.DARK_PARLOR, enabled.toString())
        _settings.update { it.copy(darkParlorMode = enabled) }
    }

    override suspend fun setTableFinish(finishId: String) {
        writeString(Keys.TABLE_FINISH, finishId)
        _settings.update { it.copy(tableFinishId = finishId) }
    }

    override suspend fun setSelectedCompanion(companion: CompanionId) {
        writeString(Keys.SELECTED_COMPANION, companion.id)
        _settings.update { it.copy(selectedCompanionId = companion) }
    }

    override suspend fun setKlondikeDrawMode(mode: KlondikeDrawMode) {
        writeString(Keys.KLONDIKE_DRAW_MODE, mode.name)
        _settings.update { it.copy(klondikeDrawMode = mode) }
    }

    override suspend fun setKlondikeAllowFoundationPull(enabled: Boolean) {
        writeString(Keys.KLONDIKE_ALLOW_FOUNDATION_PULL, enabled.toString())
        _settings.update { it.copy(klondikeAllowFoundationPull = enabled) }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        writeString(Keys.HAPTICS, enabled.toString())
        _settings.update { it.copy(hapticsEnabled = enabled) }
    }

    override suspend fun setSfxEnabled(enabled: Boolean) {
        writeString(Keys.SFX_ENABLED, enabled.toString())
        _settings.update { it.copy(sfxEnabled = enabled) }
    }

    override suspend fun setMusicEnabled(enabled: Boolean) {
        writeString(Keys.MUSIC_ENABLED, enabled.toString())
        _settings.update { it.copy(musicEnabled = enabled) }
    }

    override suspend fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        writeString(Keys.MUSIC_VOLUME, clamped.toString())
        _settings.update { it.copy(musicVolume = clamped) }
    }

    override suspend fun setFourColorDeck(enabled: Boolean) {
        writeString(Keys.FOUR_COLOR_DECK, enabled.toString())
        _settings.update { it.copy(fourColorDeck = enabled) }
    }

    override suspend fun setShowCompanionSupport(enabled: Boolean) {
        writeString(Keys.SHOW_COMPANION_SUPPORT, enabled.toString())
        _settings.update { it.copy(showCompanionSupport = enabled) }
    }
}
