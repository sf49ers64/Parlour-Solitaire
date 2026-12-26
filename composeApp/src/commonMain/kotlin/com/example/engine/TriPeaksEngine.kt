package com.example.engine

import com.example.model.GameOutcome
import kotlin.random.Random

data class TriPeaksSlot(
    val card: PlayingCard?,
    val faceUp: Boolean
)

data class TriPeaksState(
    val slots: List<TriPeaksSlot>, // 28 cards: Row0(0..2), Row1(3..8), Row2(9..17), Row3(18..27)
    val stock: List<PlayingCard>,  // 23 remaining cards
    val activeCard: PlayingCard,   // Current waste/foundation card
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val peaksCleared: Int = 0,
    val moves: Int = 0,
    val score: Int = 0,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusNote: String = "Tap any exposed card 1 rank higher or lower (K wraps to A!).",
    val hintCardIds: Set<String> = emptySet(),
    val hintStock: Boolean = false
) {
    val cardsRemaining: Int get() = slots.count { it.card != null }
}

data class TriPeaksStep(
    val state: TriPeaksState,
    val sweptCard: Boolean = false,
    val clearedPeak: Boolean = false,
    val drewStock: Boolean = false,
    val streakCount: Int = 0
)

object TriPeaksEngine {
    // Exact child indices covering each slot in rows 0..2
    private val coveredBy: Map<Int, Pair<Int, Int>> = buildMap {
        // Row 0 (3 peak tips)
        put(0, 3 to 4)
        put(1, 5 to 6)
        put(2, 7 to 8)
        // Row 1 (6 mid-upper cards)
        put(3, 9 to 10)
        put(4, 10 to 11)
        put(5, 12 to 13)
        put(6, 13 to 14)
        put(7, 15 to 16)
        put(8, 16 to 17)
        // Row 2 (9 mid-lower cards)
        for (k in 0..8) {
            put(9 + k, (18 + k) to (19 + k))
        }
    }

    // Half-card horizontal coordinates (0..18 across 20 total half-units) for exact visual alignment
    val slotGridPosition: List<Pair<Int, Int>> = listOf(
        // Row 0 (y = 0)
        0 to 3, 0 to 9, 0 to 15,
        // Row 1 (y = 1)
        1 to 2, 1 to 4, 1 to 8, 1 to 10, 1 to 14, 1 to 16,
        // Row 2 (y = 2)
        2 to 1, 2 to 3, 2 to 5, 2 to 7, 2 to 9, 2 to 11, 2 to 13, 2 to 15, 2 to 17,
        // Row 3 (y = 3)
        3 to 0, 3 to 2, 3 to 4, 3 to 6, 3 to 8, 3 to 10, 3 to 12, 3 to 14, 3 to 16, 3 to 18
    )

    fun isExposed(slots: List<TriPeaksSlot>, index: Int): Boolean {
        if (index !in slots.indices || slots[index].card == null) return false
        val children = coveredBy[index] ?: return true
        return slots[children.first].card == null && slots[children.second].card == null
    }

    fun isPlayable(state: TriPeaksState, index: Int): Boolean {
        if (state.outcome != GameOutcome.ONGOING) return false
        val slot = state.slots.getOrNull(index) ?: return false
        val card = slot.card ?: return false
        return slot.faceUp && isExposed(state.slots, index) && card.isAdjacentRankWrapping(state.activeCard)
    }

    fun initialState(random: Random = Random.Default): TriPeaksState {
        val deck = DeckFactory.standardDeck(random)
        val slots = List(28) { idx ->
            TriPeaksSlot(card = deck[idx], faceUp = idx >= 18)
        }
        val activeCard = deck[28]
        val stock = deck.drop(29)
        return TriPeaksState(
            slots = slots,
            stock = stock,
            activeCard = activeCard,
            statusNote = "Play any card 1 rank up or down from ${activeCard.shortLabel} to build a streak!"
        )
    }

    fun tapSlot(state: TriPeaksState, index: Int): TriPeaksStep {
        if (!isPlayable(state, index)) return TriPeaksStep(state)
        val card = state.slots[index].card!!
        val mutable = state.slots.toMutableList()
        mutable[index] = TriPeaksSlot(card = null, faceUp = true)

        // Flip any newly uncovered face-down cards in rows 0..2
        var newlyUncovered = 0
        for (i in 0..17) {
            val s = mutable[i]
            if (s.card != null && !s.faceUp && isExposed(mutable, i)) {
                mutable[i] = s.copy(faceUp = true)
                newlyUncovered++
            }
        }

        val nextStreak = state.streak + 1
        val isPeakTip = index in 0..2
        val nextPeaksCleared = state.peaksCleared + if (isPeakTip) 1 else 0
        val streakPoints = nextStreak * 15
        val peakBonus = if (isPeakTip) 150 else 0
        val totalGain = streakPoints + peakBonus
        val allCleared = mutable.all { it.card == null }
        val stockClearBonus = if (allCleared) state.stock.size * 25 else 0

        val note = when {
            allCleared -> "All three peaks conquered! +${stockClearBonus} Stock Bonus!"
            isPeakTip -> "Peak conquered with ${card.shortLabel}! +$totalGain pts (Streak ×$nextStreak)"
            newlyUncovered > 0 -> "Swept ${card.shortLabel} (Streak ×$nextStreak) & flipped $newlyUncovered peak card!"
            else -> "Swept ${card.shortLabel}! Streak ×$nextStreak (+$totalGain pts)"
        }

        val next = state.copy(
            slots = mutable,
            activeCard = card,
            streak = nextStreak,
            bestStreak = maxOf(state.bestStreak, nextStreak),
            peaksCleared = nextPeaksCleared,
            moves = state.moves + 1,
            score = state.score + totalGain + stockClearBonus,
            hintCardIds = emptySet(),
            hintStock = false,
            statusNote = note
        ).evaluateOutcome()

        return TriPeaksStep(
            state = next,
            sweptCard = true,
            clearedPeak = isPeakTip,
            streakCount = nextStreak
        )
    }

    fun tapStock(state: TriPeaksState): TriPeaksStep {
        if (state.outcome != GameOutcome.ONGOING || state.stock.isEmpty()) return TriPeaksStep(state)
        val drawn = state.stock.first()
        val next = state.copy(
            stock = state.stock.drop(1),
            activeCard = drawn,
            streak = 0,
            moves = state.moves + 1,
            hintCardIds = emptySet(),
            hintStock = false,
            statusNote = "Drew ${drawn.shortLabel} from Stock. Build a new streak!"
        ).evaluateOutcome()
        return TriPeaksStep(next, drewStock = true)
    }

    fun computeHint(state: TriPeaksState): Pair<TriPeaksState, String> {
        if (state.outcome != GameOutcome.ONGOING) return state to "This TriPeaks table is complete!"
        val clean = state.copy(hintCardIds = emptySet(), hintStock = false)
        val playableIndices = clean.slots.indices.filter { isPlayable(clean, it) }

        if (playableIndices.isEmpty()) {
            return if (clean.stock.isNotEmpty()) {
                clean.copy(hintStock = true) to "No adjacent card is exposed—tap the Stock to turn a fresh card."
            } else {
                clean to "No streaks left and Stock is empty—step back with Undo or deal again!"
            }
        }

        // Lookahead search to pick the playable card starting the longest visible streak
        var bestIdx = playableIndices.first()
        var bestValue = -1
        for (idx in playableIndices) {
            val chainScore = evaluateChain(clean.slots, idx, depth = 0)
            val bonus = (if (idx in 0..2) 20 else 0) + (if (idx < 18) 5 else 0)
            val total = chainScore * 10 + bonus
            if (total > bestValue) {
                bestValue = total
                bestIdx = idx
            }
        }

        val card = clean.slots[bestIdx].card!!
        val chainLen = evaluateChain(clean.slots, bestIdx, depth = 0)
        val desc = if (chainLen > 1) {
            "Sweep ${card.shortLabel} to launch a $chainLen-card visible streak!"
        } else if (bestIdx in 0..2) {
            "Sweep ${card.shortLabel} to claim the Peak Bonus!"
        } else {
            "Play ${card.shortLabel} onto ${clean.activeCard.shortLabel}."
        }
        return clean.copy(hintCardIds = setOf(card.id)) to desc
    }

    private fun evaluateChain(slots: List<TriPeaksSlot>, playIdx: Int, depth: Int): Int {
        if (depth >= 7) return 1
        val played = slots[playIdx].card ?: return 0
        val nextSlots = slots.toMutableList()
        nextSlots[playIdx] = TriPeaksSlot(null, true)
        var bestFollow = 0
        for (i in nextSlots.indices) {
            val s = nextSlots[i]
            val c = s.card ?: continue
            // Only chain onto cards that are already known (face-up) and exposed
            if (s.faceUp && isExposed(nextSlots, i) && c.isAdjacentRankWrapping(played)) {
                val len = evaluateChain(nextSlots, i, depth + 1)
                if (len > bestFollow) bestFollow = len
            }
        }
        return 1 + bestFollow
    }

    private fun TriPeaksState.evaluateOutcome(): TriPeaksState {
        if (slots.all { it.card == null }) {
            return copy(outcome = GameOutcome.WON)
        }
        if (stock.isNotEmpty()) return this
        val hasPlay = slots.indices.any { isPlayable(this, it) }
        if (hasPlay) return this
        return copy(
            outcome = GameOutcome.STUCK,
            statusNote = "Out of Stock and no adjacent peak cards remain. Try Undo or deal again!"
        )
    }
}
