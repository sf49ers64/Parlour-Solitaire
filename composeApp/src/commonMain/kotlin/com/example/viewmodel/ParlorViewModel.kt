package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ParlorAudioEngine
import com.example.audio.ParlorMusicScene
import com.example.audio.ParlorMusicTrack
import com.example.audio.ParlorSfx
import com.example.data.ParlorSettings
import com.example.data.ParlorSettingsStore
import com.example.engine.*
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ParlorTab { PARLOR, COMPANIONS, RULEBOOK, TABLE }

sealed interface ActiveTableState {
    val gameType: CardGameType
    val outcome: GameOutcome
    val statusNote: String
    val moves: Int
    val score: Int
    val canAutoComplete: Boolean

    data class Klondike(val data: KlondikeState) : ActiveTableState {
        override val gameType = CardGameType.KLONDIKE
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val moves = data.moves
        override val score = data.score
        override val canAutoComplete = data.canAutoComplete
    }

    data class FreeCell(val data: FreeCellState) : ActiveTableState {
        override val gameType = CardGameType.FREECELL
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val moves = data.moves
        override val score = data.score
        override val canAutoComplete = data.canAutoComplete
    }

    data class Pyramid(val data: PyramidState) : ActiveTableState {
        override val gameType = CardGameType.PYRAMID
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val moves = data.moves
        override val score = data.score
        override val canAutoComplete = false
    }

    data class TriPeaks(val data: TriPeaksState) : ActiveTableState {
        override val gameType = CardGameType.TRIPEAKS
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val moves = data.moves
        override val score = data.score
        override val canAutoComplete = false
    }

    data class Yukon(val data: YukonState) : ActiveTableState {
        override val gameType = CardGameType.YUKON
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val moves = data.moves
        override val score = data.score
        override val canAutoComplete = data.canAutoComplete
    }

    data class AcesUp(val data: AcesUpState) : ActiveTableState {
        override val gameType = CardGameType.ACES_UP
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val moves = data.moves
        override val score = data.score
        override val canAutoComplete = false
    }
}

data class ParlorUiState(
    val settings: ParlorSettings = ParlorSettings(),
    val selectedTab: ParlorTab = ParlorTab.PARLOR,
    val selectedRulebookGame: CardGameType = CardGameType.KLONDIKE,
    val activeTable: ActiveTableState? = null,
    val undoStack: List<ActiveTableState> = emptyList(),
    val isComputingHint: Boolean = false,
    val companionNote: String = "",
    val isHintNote: Boolean = false,
    val showRulebookSheet: Boolean = false,
    val showQuickSetupSheet: Boolean = false,
    val sessionTallies: Map<CardGameType, SessionTally> = emptyMap(),
    val winRecordedForDeal: Boolean = false,
    /** Goes up by one for every new deal, so the table knows to play the dealing animation. */
    val dealSerial: Int = 0,
    val nowPlayingTrack: ParlorMusicTrack = ParlorMusicTrack.GRAND_OVERTURE
) {
    val totalTally: SessionTally
        get() = sessionTallies.values.fold(SessionTally()) { acc, t ->
            SessionTally(
                wins = acc.wins + t.wins,
                deals = acc.deals + t.deals,
                bestScore = maxOf(acc.bestScore, t.bestScore)
            )
        }
}

class ParlorViewModel(
    private val preferencesRepository: ParlorSettingsStore,
    private val soundEngine: ParlorAudioEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(ParlorUiState())
    val uiState: StateFlow<ParlorUiState> = _uiState.asStateFlow()

    private var hintJob: Job? = null
    private var dealSfxJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.settingsFlow.collect { settings ->
                _uiState.update { state ->
                    val syncedTable = when (val active = state.activeTable) {
                        is ActiveTableState.Klondike -> ActiveTableState.Klondike(
                            active.data.copy(
                                allowFoundationPull = settings.klondikeAllowFoundationPull,
                                selected = if (!settings.klondikeAllowFoundationPull && active.data.selected is KlondikeSelection.Foundation) {
                                    null
                                } else {
                                    active.data.selected
                                }
                            )
                        )
                        else -> active
                    }
                    state.copy(settings = settings, activeTable = syncedTable)
                }
                soundEngine.updateSettings(
                    sfxEnabled = settings.sfxEnabled,
                    musicEnabled = settings.musicEnabled,
                    volume = settings.musicVolume
                )
            }
        }
        viewModelScope.launch {
            soundEngine.nowPlayingTrack.collect { track ->
                _uiState.update { it.copy(nowPlayingTrack = track) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        soundEngine.onForegroundChanged(inForeground)
    }

    fun selectTab(tab: ParlorTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectRulebookGame(game: CardGameType) {
        _uiState.update { it.copy(selectedRulebookGame = game) }
    }

    fun setDarkParlorMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkParlorMode(enabled) }
    }

    fun setTableFinish(finishId: String) {
        viewModelScope.launch { preferencesRepository.setTableFinish(finishId) }
    }

    fun setSelectedCompanion(companion: CompanionId) {
        viewModelScope.launch { preferencesRepository.setSelectedCompanion(companion) }
        _uiState.update { state ->
            if (state.activeTable != null) {
                state.copy(
                    companionNote = companion.greetings.random(),
                    isHintNote = false
                )
            } else state
        }
    }

    fun setKlondikeDrawMode(mode: KlondikeDrawMode) {
        viewModelScope.launch { preferencesRepository.setKlondikeDrawMode(mode) }
    }

    fun setKlondikeAllowFoundationPull(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKlondikeAllowFoundationPull(enabled) }
        _uiState.update { state ->
            val updatedTable = when (val active = state.activeTable) {
                is ActiveTableState.Klondike -> ActiveTableState.Klondike(
                    active.data.copy(
                        allowFoundationPull = enabled,
                        selected = if (!enabled && active.data.selected is KlondikeSelection.Foundation) null else active.data.selected
                    )
                )
                else -> active
            }
            state.copy(
                settings = state.settings.copy(klondikeAllowFoundationPull = enabled),
                activeTable = updatedTable
            )
        }
    }

    /**
     * Saves the new draw mode and re-deals Klondike with it. The saved setting arrives
     * asynchronously, so the mode is passed straight to the new deal instead of being read back.
     */
    fun setKlondikeDrawModeAndRedeal(mode: KlondikeDrawMode) {
        val current = _uiState.value.activeTable as? ActiveTableState.Klondike
        if (current != null && current.data.drawMode == mode) return // already dealt this way
        setKlondikeDrawMode(mode)
        _uiState.update { it.copy(settings = it.settings.copy(klondikeDrawMode = mode)) }
        if (_uiState.value.activeTable?.gameType == CardGameType.KLONDIKE) {
            startGame(CardGameType.KLONDIKE, drawModeOverride = mode)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSfxEnabled(enabled)
            if (enabled) soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMusicEnabled(enabled) }
    }

    fun skipToNextGameplayTrack() {
        soundEngine.skipToNextGameplayTrack()
    }

    fun setMusicVolume(volume: Float) {
        viewModelScope.launch { preferencesRepository.setMusicVolume(volume) }
    }

    fun toggleAllAudioQuick() {
        val current = _uiState.value.settings
        val anyOn = current.musicEnabled || current.sfxEnabled
        viewModelScope.launch {
            preferencesRepository.setMusicEnabled(!anyOn)
            preferencesRepository.setSfxEnabled(!anyOn)
        }
    }

    fun setFourColorDeck(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFourColorDeck(enabled) }
    }

    fun setShowCompanionSupport(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowCompanionSupport(enabled) }
    }

    fun toggleRulebookSheet(show: Boolean) {
        _uiState.update { it.copy(showRulebookSheet = show) }
    }

    fun toggleQuickSetupSheet(show: Boolean) {
        _uiState.update { it.copy(showQuickSetupSheet = show) }
    }

    fun startGame(game: CardGameType, drawModeOverride: KlondikeDrawMode? = null) {
        hintJob?.cancel()
        dealSfxJob?.cancel()
        val settings = _uiState.value.settings
        val initial = createInitialTable(
            game = game,
            drawMode = drawModeOverride ?: settings.klondikeDrawMode,
            allowFoundationPull = settings.klondikeAllowFoundationPull
        )
        val companion = settings.selectedCompanionId
        soundEngine.setScene(ParlorMusicScene.GAMEPLAY, pickFreshGameplayTrack = true)
        // Wait for the table transition and first layout frame so the riffle matches the cards flying out
        dealSfxJob = viewModelScope.launch {
            kotlinx.coroutines.delay(90L)
            soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE)
        }
        _uiState.update { state ->
            val prev = state.sessionTallies[game] ?: SessionTally()
            val updatedTallies = state.sessionTallies + (game to prev.copy(deals = prev.deals + 1))
            state.copy(
                activeTable = initial,
                undoStack = emptyList(),
                isComputingHint = false,
                companionNote = companion.greetings.random(),
                isHintNote = false,
                showRulebookSheet = false,
                showQuickSetupSheet = false,
                sessionTallies = updatedTallies,
                winRecordedForDeal = false,
                dealSerial = state.dealSerial + 1
            )
        }
    }

    fun restartActiveGame() {
        val current = _uiState.value.activeTable ?: return
        val mode = (current as? ActiveTableState.Klondike)?.data?.drawMode
        startGame(current.gameType, drawModeOverride = mode)
    }

    fun exitToParlor() {
        hintJob?.cancel()
        dealSfxJob?.cancel()
        soundEngine.setScene(ParlorMusicScene.MAIN_MENU)
        _uiState.update {
            it.copy(
                activeTable = null,
                undoStack = emptyList(),
                isComputingHint = false,
                isHintNote = false,
                showRulebookSheet = false,
                showQuickSetupSheet = false
            )
        }
    }

    fun undoMove() {
        val state = _uiState.value
        if (state.undoStack.isEmpty()) return
        hintJob?.cancel()
        val previous = state.undoStack.last()
        val restored = when (val cleaned = clearHintAndSelection(previous)) {
            is ActiveTableState.Klondike -> ActiveTableState.Klondike(
                cleaned.data.copy(allowFoundationPull = state.settings.klondikeAllowFoundationPull)
            )
            else -> cleaned
        }
        val remaining = state.undoStack.dropLast(1)
        val companion = state.settings.selectedCompanionId
        soundEngine.playSfx(ParlorSfx.UNDO_TAP)
        _uiState.update {
            it.copy(
                activeTable = restored,
                undoStack = remaining,
                isComputingHint = false,
                companionNote = companion.undoQuips.random(),
                isHintNote = false
            )
        }
    }

    fun requestHint() {
        val state = _uiState.value
        val active = state.activeTable ?: return
        if (state.isComputingHint) return

        hintJob?.cancel()
        _uiState.update { it.copy(isComputingHint = true) }

        hintJob = viewModelScope.launch {
            val (hintedTable, detail) = withContext(Dispatchers.Default) {
                when (active) {
                    is ActiveTableState.Klondike -> {
                        val (s, msg) = KlondikeEngine.computeHint(active.data)
                        ActiveTableState.Klondike(s) to msg
                    }
                    is ActiveTableState.FreeCell -> {
                        val (s, msg) = FreeCellEngine.computeHint(active.data)
                        ActiveTableState.FreeCell(s) to msg
                    }
                    is ActiveTableState.Pyramid -> {
                        val (s, msg) = PyramidEngine.computeHint(active.data)
                        ActiveTableState.Pyramid(s) to msg
                    }
                    is ActiveTableState.TriPeaks -> {
                        val (s, msg) = TriPeaksEngine.computeHint(active.data)
                        ActiveTableState.TriPeaks(s) to msg
                    }
                    is ActiveTableState.Yukon -> {
                        val (s, msg) = YukonEngine.computeHint(active.data)
                        ActiveTableState.Yukon(s) to msg
                    }
                    is ActiveTableState.AcesUp -> {
                        val (s, msg) = AcesUpEngine.computeHint(active.data)
                        ActiveTableState.AcesUp(s) to msg
                    }
                }
            }
            // The player may have moved while the hint was being worked out. A hint for an old
            // board would overwrite that move, so drop it.
            if (_uiState.value.activeTable !== active) {
                _uiState.update { it.copy(isComputingHint = false) }
                return@launch
            }
            // The hint search proved the deal can't be won: end it like any other dead game
            if (hintedTable.outcome == GameOutcome.STUCK && active.outcome == GameOutcome.ONGOING) {
                commitState(
                    previous = active,
                    next = hintedTable,
                    recordUndo = false,
                    moveSfx = ParlorSfx.HINT_CHIME,
                    cheerWorthy = false
                )
                return@launch
            }
            val companion = _uiState.value.settings.selectedCompanionId
            soundEngine.playSfx(ParlorSfx.HINT_CHIME)
            _uiState.update {
                if (it.activeTable !== active) {
                    it.copy(isComputingHint = false)
                } else {
                    it.copy(
                        activeTable = hintedTable,
                        isComputingHint = false,
                        companionNote = companion.formatHint(detail),
                        isHintNote = true
                    )
                }
            }
        }
    }

    fun autoCompleteActiveGame() {
        val active = _uiState.value.activeTable ?: return
        if (!active.canAutoComplete) return
        val next: ActiveTableState = when (active) {
            is ActiveTableState.Klondike -> ActiveTableState.Klondike(KlondikeEngine.autoCompleteAll(active.data).state)
            is ActiveTableState.FreeCell -> ActiveTableState.FreeCell(FreeCellEngine.autoCompleteAll(active.data).state)
            is ActiveTableState.Yukon -> ActiveTableState.Yukon(YukonEngine.autoCompleteAll(active.data).state)
            else -> return
        }
        commitState(
            previous = active,
            next = next,
            recordUndo = true,
            moveSfx = ParlorSfx.WILD_OR_BONUS,
            cheerWorthy = true
        )
    }

    // --- KLONDIKE INTERACTIONS ---
    fun onKlondikeTapStock() {
        val active = _uiState.value.activeTable as? ActiveTableState.Klondike ?: return
        val step = KlondikeEngine.tapStock(active.data)
        if (!step.moved) return
        val sfx = if (step.recycled) ParlorSfx.STOCK_RECYCLE else ParlorSfx.CARD_DEAL
        commitState(active, ActiveTableState.Klondike(step.state), recordUndo = true, moveSfx = sfx, cheerWorthy = false)
    }

    fun onKlondikeTapWaste() {
        val active = _uiState.value.activeTable as? ActiveTableState.Klondike ?: return
        val step = KlondikeEngine.tapWaste(active.data)
        if (step.state == active.data) return
        val sfx = when {
            step.sentToFoundation -> ParlorSfx.BOOK_OR_TRICK
            step.moved -> ParlorSfx.CARD_SNAP
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(
            previous = active,
            next = ActiveTableState.Klondike(step.state),
            recordUndo = step.moved,
            moveSfx = sfx,
            cheerWorthy = step.sentToFoundation || step.revealedHidden
        )
    }

    fun onKlondikeTapFoundation(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Klondike ?: return
        val step = KlondikeEngine.tapFoundation(active.data, index)
        if (step.state == active.data) return
        val sfx = if (step.sentToFoundation) ParlorSfx.BOOK_OR_TRICK else ParlorSfx.CARD_FLIP
        commitState(
            previous = active,
            next = ActiveTableState.Klondike(step.state),
            recordUndo = step.moved,
            moveSfx = sfx,
            cheerWorthy = step.sentToFoundation
        )
    }

    fun onKlondikeTapTableau(col: Int, cardIndex: Int? = null) {
        val active = _uiState.value.activeTable as? ActiveTableState.Klondike ?: return
        val step = KlondikeEngine.tapTableauColumn(active.data, col, cardIndex)
        if (step.state == active.data) return
        val sfx = when {
            step.sentToFoundation -> ParlorSfx.BOOK_OR_TRICK
            step.revealedHidden -> ParlorSfx.WILD_OR_BONUS
            step.moved -> ParlorSfx.CARD_SNAP
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(
            previous = active,
            next = ActiveTableState.Klondike(step.state),
            recordUndo = step.moved,
            moveSfx = sfx,
            cheerWorthy = step.sentToFoundation || step.revealedHidden
        )
    }

    // --- FREECELL INTERACTIONS ---
    fun onFreeCellTapCell(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.FreeCell ?: return
        val step = FreeCellEngine.tapFreeCell(active.data, index)
        if (step.state == active.data) return
        val sfx = when {
            step.sentToFoundation -> ParlorSfx.BOOK_OR_TRICK
            step.moved -> ParlorSfx.CARD_SNAP
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(active, ActiveTableState.FreeCell(step.state), recordUndo = step.moved, moveSfx = sfx, cheerWorthy = step.sentToFoundation)
    }

    fun onFreeCellTapFoundation(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.FreeCell ?: return
        val step = FreeCellEngine.tapFoundation(active.data, index)
        if (step.state == active.data) return
        commitState(
            active,
            ActiveTableState.FreeCell(step.state),
            recordUndo = step.moved,
            moveSfx = ParlorSfx.BOOK_OR_TRICK,
            cheerWorthy = step.sentToFoundation
        )
    }

    fun onFreeCellTapTableau(col: Int, cardIndex: Int? = null) {
        val active = _uiState.value.activeTable as? ActiveTableState.FreeCell ?: return
        val step = FreeCellEngine.tapTableau(active.data, col, cardIndex)
        if (step.state == active.data) return
        val sfx = when {
            step.sentToFoundation -> ParlorSfx.BOOK_OR_TRICK
            step.moved -> ParlorSfx.CARD_SNAP
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(active, ActiveTableState.FreeCell(step.state), recordUndo = step.moved, moveSfx = sfx, cheerWorthy = step.sentToFoundation)
    }

    // --- PYRAMID INTERACTIONS ---
    fun onPyramidTapStock() {
        val active = _uiState.value.activeTable as? ActiveTableState.Pyramid ?: return
        val step = PyramidEngine.tapStock(active.data)
        if (step.state == active.data) return
        val sfx = if (step.recycled) ParlorSfx.STOCK_RECYCLE else ParlorSfx.CARD_DEAL
        commitState(active, ActiveTableState.Pyramid(step.state), recordUndo = true, moveSfx = sfx, cheerWorthy = false)
    }

    fun onPyramidTapCard(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Pyramid ?: return
        val step = PyramidEngine.tapPyramidCard(active.data, index)
        if (step.state == active.data) return
        val sfx = when {
            step.clearedKing -> ParlorSfx.WILD_OR_BONUS
            step.clearedCards -> ParlorSfx.BOOK_OR_TRICK
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(
            previous = active,
            next = ActiveTableState.Pyramid(step.state),
            recordUndo = step.clearedCards,
            moveSfx = sfx,
            cheerWorthy = step.clearedCards
        )
    }

    fun onPyramidTapWaste() {
        val active = _uiState.value.activeTable as? ActiveTableState.Pyramid ?: return
        val step = PyramidEngine.tapWaste(active.data)
        if (step.state == active.data) return
        val sfx = when {
            step.clearedKing -> ParlorSfx.WILD_OR_BONUS
            step.clearedCards -> ParlorSfx.BOOK_OR_TRICK
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(
            previous = active,
            next = ActiveTableState.Pyramid(step.state),
            recordUndo = step.clearedCards,
            moveSfx = sfx,
            cheerWorthy = step.clearedCards
        )
    }

    // --- TRIPEAKS INTERACTIONS ---
    fun onTriPeaksTapSlot(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.TriPeaks ?: return
        val step = TriPeaksEngine.tapSlot(active.data, index)
        if (!step.sweptCard) return
        val sfx = when {
            step.clearedPeak -> ParlorSfx.WILD_OR_BONUS
            step.streakCount >= 3 -> ParlorSfx.BOOK_OR_TRICK
            else -> ParlorSfx.CARD_SNAP
        }
        commitState(
            previous = active,
            next = ActiveTableState.TriPeaks(step.state),
            recordUndo = true,
            moveSfx = sfx,
            cheerWorthy = step.clearedPeak || step.streakCount >= 3
        )
    }

    fun onTriPeaksTapStock() {
        val active = _uiState.value.activeTable as? ActiveTableState.TriPeaks ?: return
        val step = TriPeaksEngine.tapStock(active.data)
        if (!step.drewStock) return
        commitState(active, ActiveTableState.TriPeaks(step.state), recordUndo = true, moveSfx = ParlorSfx.CARD_DEAL, cheerWorthy = false)
    }

    // --- YUKON INTERACTIONS ---
    fun onYukonTapFoundation(index: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.Yukon ?: return
        val step = YukonEngine.tapFoundation(active.data, index)
        if (step.state == active.data) return
        commitState(
            active,
            ActiveTableState.Yukon(step.state),
            recordUndo = step.moved,
            moveSfx = ParlorSfx.BOOK_OR_TRICK,
            cheerWorthy = step.sentToFoundation
        )
    }

    fun onYukonTapTableau(col: Int, cardIndex: Int? = null) {
        val active = _uiState.value.activeTable as? ActiveTableState.Yukon ?: return
        val step = YukonEngine.tapTableau(active.data, col, cardIndex)
        if (step.state == active.data) return
        val sfx = when {
            step.sentToFoundation -> ParlorSfx.BOOK_OR_TRICK
            step.revealedHidden -> ParlorSfx.WILD_OR_BONUS
            step.moved -> ParlorSfx.CARD_SNAP
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(
            active,
            ActiveTableState.Yukon(step.state),
            recordUndo = step.moved,
            moveSfx = sfx,
            cheerWorthy = step.sentToFoundation || step.revealedHidden
        )
    }

    // --- ACES UP INTERACTIONS ---
    fun onAcesUpTapPile(pileIndex: Int) {
        val active = _uiState.value.activeTable as? ActiveTableState.AcesUp ?: return
        val step = AcesUpEngine.tapPile(active.data, pileIndex)
        if (step.state == active.data) return
        val sfx = when {
            step.discarded -> ParlorSfx.BOOK_OR_TRICK
            step.movedToEmpty -> ParlorSfx.CARD_SNAP
            else -> ParlorSfx.CARD_FLIP
        }
        commitState(
            active,
            ActiveTableState.AcesUp(step.state),
            recordUndo = step.discarded || step.movedToEmpty,
            moveSfx = sfx,
            cheerWorthy = step.discarded
        )
    }

    fun onAcesUpDealFour() {
        val active = _uiState.value.activeTable as? ActiveTableState.AcesUp ?: return
        val step = AcesUpEngine.dealFour(active.data)
        if (!step.dealtFour) return
        commitState(active, ActiveTableState.AcesUp(step.state), recordUndo = true, moveSfx = ParlorSfx.CARD_DEAL, cheerWorthy = false)
    }

    // --- CORE STATE COMMIT & SUPPORT FEEDBACK ---

    private fun commitState(
        previous: ActiveTableState,
        next: ActiveTableState,
        recordUndo: Boolean,
        moveSfx: ParlorSfx,
        cheerWorthy: Boolean
    ) {
        // A move makes any hint still being worked out stale
        hintJob?.cancel()
        when (next.outcome) {
            GameOutcome.WON -> soundEngine.playSfx(ParlorSfx.VICTORY_FANFARE)
            GameOutcome.STUCK -> soundEngine.playSfx(ParlorSfx.DEFEAT_CADENCE)
            GameOutcome.ONGOING -> soundEngine.playSfx(moveSfx)
        }

        _uiState.update { state ->
            val companion = state.settings.selectedCompanionId
            val updatedUndo = if (recordUndo) {
                (state.undoStack + clearHintAndSelection(previous)).takeLast(50)
            } else state.undoStack

            val (newNote, newIsHint) = when (next.outcome) {
                GameOutcome.WON -> companion.victoryQuips.random() to false
                GameOutcome.STUCK -> companion.stuckQuips.random() to false
                GameOutcome.ONGOING -> when {
                    cheerWorthy -> companion.cheerQuips.random() to false
                    recordUndo && state.isHintNote -> companion.greetings.random() to false
                    else -> state.companionNote to state.isHintNote
                }
            }

            var updatedTallies = state.sessionTallies
            var recorded = state.winRecordedForDeal
            val prevTally = updatedTallies[next.gameType] ?: SessionTally()
            val bestScore = maxOf(prevTally.bestScore, next.score)
            if (next.outcome == GameOutcome.WON && !recorded) {
                updatedTallies = updatedTallies + (
                    next.gameType to prevTally.copy(wins = prevTally.wins + 1, bestScore = bestScore)
                )
                recorded = true
            } else if (bestScore > prevTally.bestScore) {
                updatedTallies = updatedTallies + (next.gameType to prevTally.copy(bestScore = bestScore))
            }

            state.copy(
                activeTable = next,
                undoStack = updatedUndo,
                companionNote = newNote,
                isHintNote = newIsHint,
                sessionTallies = updatedTallies,
                winRecordedForDeal = recorded,
                isComputingHint = false
            )
        }
    }

    private fun clearHintAndSelection(table: ActiveTableState): ActiveTableState = when (table) {
        is ActiveTableState.Klondike -> ActiveTableState.Klondike(
            table.data.copy(selected = null, hintCardIds = emptySet(), hintStock = false, hintTargetCol = null, hintTargetFoundation = null)
        )
        is ActiveTableState.FreeCell -> ActiveTableState.FreeCell(
            table.data.copy(selected = null, hintCardIds = emptySet(), hintTargetCol = null, hintTargetCell = null, hintTargetFoundation = null)
        )
        is ActiveTableState.Pyramid -> ActiveTableState.Pyramid(
            table.data.copy(selected = null, hintCardIds = emptySet(), hintStock = false)
        )
        is ActiveTableState.TriPeaks -> ActiveTableState.TriPeaks(
            table.data.copy(hintCardIds = emptySet(), hintStock = false)
        )
        is ActiveTableState.Yukon -> ActiveTableState.Yukon(
            table.data.copy(selected = null, hintCardIds = emptySet(), hintTargetCol = null, hintTargetFoundation = null)
        )
        is ActiveTableState.AcesUp -> ActiveTableState.AcesUp(
            table.data.copy(selectedPile = null, hintPileIndex = null, hintTargetEmptyPile = null, hintStock = false)
        )
    }

    private fun createInitialTable(
        game: CardGameType,
        drawMode: KlondikeDrawMode,
        allowFoundationPull: Boolean
    ): ActiveTableState = when (game) {
        CardGameType.KLONDIKE -> ActiveTableState.Klondike(
            KlondikeEngine.initialState(drawMode = drawMode, allowFoundationPull = allowFoundationPull)
        )
        CardGameType.FREECELL -> ActiveTableState.FreeCell(FreeCellEngine.initialState())
        CardGameType.PYRAMID -> ActiveTableState.Pyramid(PyramidEngine.initialState())
        CardGameType.TRIPEAKS -> ActiveTableState.TriPeaks(TriPeaksEngine.initialState())
        CardGameType.YUKON -> ActiveTableState.Yukon(YukonEngine.initialState())
        CardGameType.ACES_UP -> ActiveTableState.AcesUp(AcesUpEngine.initialState())
    }
}
