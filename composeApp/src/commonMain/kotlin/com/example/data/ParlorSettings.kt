package com.example.data

import com.example.model.CompanionId
import com.example.model.KlondikeDrawMode
import kotlinx.coroutines.flow.Flow

data class ParlorSettings(
    val darkParlorMode: Boolean = true,
    val tableFinishId: String = "emerald",
    val selectedCompanionId: CompanionId = CompanionId.DUCHESS,
    val klondikeDrawMode: KlondikeDrawMode = KlondikeDrawMode.DRAW_ONE,
    val klondikeAllowFoundationPull: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.45f,
    val fourColorDeck: Boolean = false,
    val showCompanionSupport: Boolean = true
)

interface ParlorSettingsStore {
    val settingsFlow: Flow<ParlorSettings>

    suspend fun setDarkParlorMode(enabled: Boolean)
    suspend fun setTableFinish(finishId: String)
    suspend fun setSelectedCompanion(companion: CompanionId)
    suspend fun setKlondikeDrawMode(mode: KlondikeDrawMode)
    suspend fun setKlondikeAllowFoundationPull(enabled: Boolean)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setSfxEnabled(enabled: Boolean)
    suspend fun setMusicEnabled(enabled: Boolean)
    suspend fun setMusicVolume(volume: Float)
    suspend fun setFourColorDeck(enabled: Boolean)
    suspend fun setShowCompanionSupport(enabled: Boolean)
}
