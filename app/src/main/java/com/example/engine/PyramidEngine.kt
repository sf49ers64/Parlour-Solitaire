package com.example.engine

import com.example.model.GameOutcome
import kotlin.random.Random

sealed interface PyramidSlot {
    data class Pyramid(val index: Int) : PyramidSlot
    data object Waste : PyramidSlot
}

data class PyramidState(
    val pyramid: List<PlayingCard?>, // 28 cards across 7 rows (1+2+3+4+5+6+7)
    val stock: List<PlayingCard>,
    val waste: List<PlayingCard>,
    val recyclesLeft: Int = 2,
    val selected: PyramidSlot? = null,
    val clearedCount: Int = 0,
    val moves: Int = 0,
    val score: Int = 0,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusNote: String = "Tap Kings to clear solo, or pair two exposed cards summing to 13.",
    val hintCardIds: Set<String> = emptySet(),
    val hintStock: Boolean = false
) {
    val pyramidRemaining: Int get() = pyramid.count { it != null }
}

data class PyramidStep(
    val state: PyramidState,
    val clearedCards: Boolean = false,
    val clearedKing: Boolean = false,
    val drewStock: Boolean = false,
    val recycled: Boolean = false
)

object PyramidEngine {
    fun indexOf(row: Int, col: Int): Int = row * (row + 1) / 2 + col

    fun rowColOf(index: Int): Pair<Int, Int> {
        var r = 0
        var start = 0
        while (start + r + 1 <= index) {
            start += r + 1
            r++
        }
        return r to (index - start)
    }

    fun isExposed(pyramid: List<PlayingCard?>, index: Int): Boolean {
        if (index !in pyramid.indices || pyramid[index] == null) return false
        val (r, c) = rowColOf(index)
        if (r == 6) return true
        val leftChild = indexOf(r + 1, c)
        val rightChild = indexOf(r + 1, c + 1)
        return pyramid[leftChild] == null && pyramid[rightChild] == null
    }

    fun initialState(random: Random = Random.Default): PyramidState {
        val deck = DeckFactory.standardDeck(random)
        val pyramid = deck.take(28).map { it as PlayingCard? }
        val stock = deck.drop(28)
        return PyramidState(
            pyramid = pyramid,
            stock = stock,
            waste = emptyList(),
            recyclesLeft = 2,
            statusNote = "Match any two exposed cards totaling 13 (A=1, J=11, Q=12, K=13)."
        )
    }

    fun tapStock(state: PyramidState): PyramidStep {
        if (state.outcome != GameOutcome.ONGOING) return PyramidStep(state)
        val clean = state.copy(selected = null, hintCardIds = emptySet(), hintStock = false)
        if (clean.stock.isNotEmpty()) {
            val drawn = clean.stock.first()
            val next = clean.copy(
                stock = clean.stock.drop(1),
                waste = clean.waste + drawn,
                moves = clean.moves + 1,
                statusNote = "Turned ${drawn.shortLabel} onto the Waste pile."
            ).evaluateOutcome()
            return PyramidStep(next, drewStock = true)
        }
        if (clean.waste.isNotEmpty() && clean.recyclesLeft > 0) {
            val next = clean.copy(
                stock = clean.waste,
                waste = emptyList(),
                recyclesLeft = clean.recyclesLeft - 1,
                moves = clean.moves + 1,
                statusNote = "Recycled Waste into Stock (${clean.recyclesLeft - 1} recycles left)."
            ).evaluateOutcome()
            return PyramidStep(next, recycled = true)
        }
        return PyramidStep(clean.evaluateOutcome())
    }

    fun tapPyramidCard(state: PyramidState, index: Int): PyramidStep {
        if (state.outcome != GameOutcome.ONGOING) return PyramidStep(state)
        if (!isExposed(state.pyramid, index)) return PyramidStep(state)
        val card = state.pyramid[index] ?: return PyramidStep(state)
        val clean = state.copy(hintCardIds = emptySet(), hintStock = false)

        // Kings clear immediately!
        if (card.rank == Rank.KING) {
            val mutable = clean.pyramid.toMutableList()
            mutable[index] = null
            val (row, _) = rowColOf(index)
            val bonus = 25 + (6 - row) * 10
            val next = clean.copy(
                pyramid = mutable,
                selected = null,
                clearedCount = clean.clearedCount + 1,
                moves = clean.moves + 1,
                score = clean.score + bonus,
                statusNote = "Cleared ${card.shortLabel} solo for +$bonus pts!"
            ).evaluateOutcome()
            return PyramidStep(next, clearedCards = true, clearedKing = true)
        }

        val currentSel = clean.selected
        if (currentSel == null) {
            return PyramidStep(
                clean.copy(
                    selected = PyramidSlot.Pyramid(index),
                    statusNote = "Selected ${card.shortLabel} (needs ${13 - card.rank.pipValue} to make 13)."
                )
            )
        }
        if (currentSel == PyramidSlot.Pyramid(index)) {
            return PyramidStep(clean.copy(selected = null, statusNote = "Selection cleared."))
        }

        val selectedCard = cardForSlot(clean, currentSel)
        if (selectedCard != null && selectedCard.rank.pipValue + card.rank.pipValue == 13) {
            val mutable = clean.pyramid.toMutableList()
            var newWaste = clean.waste
            mutable[index] = null
            when (currentSel) {
                is PyramidSlot.Pyramid -> mutable[currentSel.index] = null
                PyramidSlot.Waste -> newWaste = clean.waste.dropLast(1)
            }
            val clearedInPyramid = if (currentSel is PyramidSlot.Pyramid) 2 else 1
            val pts = if (clearedInPyramid == 2) 45 else 30
            val next = clean.copy(
                pyramid = mutable,
                waste = newWaste,
                selected = null,
                clearedCount = clean.clearedCount + clearedInPyramid,
                moves = clean.moves + 1,
                score = clean.score + pts,
                statusNote = "Paired ${selectedCard.shortLabel} + ${card.shortLabel} = 13 (+$pts pts)!"
            ).evaluateOutcome()
            return PyramidStep(next, clearedCards = true)
        }

        // Switch selection to the newly tapped exposed card
        return PyramidStep(
            clean.copy(
                selected = PyramidSlot.Pyramid(index),
                statusNote = "Selected ${card.shortLabel} (needs ${13 - card.rank.pipValue} to make 13)."
            )
        )
    }

    fun tapWaste(state: PyramidState): PyramidStep {
        if (state.outcome != GameOutcome.ONGOING || state.waste.isEmpty()) return PyramidStep(state)
        val top = state.waste.last()
        val clean = state.copy(hintCardIds = emptySet(), hintStock = false)

        if (top.rank == Rank.KING) {
            val next = clean.copy(
                waste = clean.waste.dropLast(1),
                selected = null,
                moves = clean.moves + 1,
                score = clean.score + 15,
                statusNote = "Cleared ${top.shortLabel} from Waste!"
            ).evaluateOutcome()
            return PyramidStep(next, clearedCards = true, clearedKing = true)
        }

        val currentSel = clean.selected
        if (currentSel == PyramidSlot.Waste) {
            return PyramidStep(clean.copy(selected = null, statusNote = "Selection cleared."))
        }
        if (currentSel is PyramidSlot.Pyramid) {
            val pCard = clean.pyramid[currentSel.index]
            if (pCard != null && pCard.rank.pipValue + top.rank.pipValue == 13) {
                val mutable = clean.pyramid.toMutableList()
                mutable[currentSel.index] = null
                val next = clean.copy(
                    pyramid = mutable,
                    waste = clean.waste.dropLast(1),
                    selected = null,
                    clearedCount = clean.clearedCount + 1,
                    moves = clean.moves + 1,
                    score = clean.score + 30,
                    statusNote = "Paired ${pCard.shortLabel} + ${top.shortLabel} = 13!"
                ).evaluateOutcome()
                return PyramidStep(next, clearedCards = true)
            }
        }

        return PyramidStep(
            clean.copy(
                selected = PyramidSlot.Waste,
                statusNote = "Selected Waste ${top.shortLabel} (needs ${13 - top.rank.pipValue} to make 13)."
            )
        )
    }

    fun computeHint(state: PyramidState): Pair<PyramidState, String> {
        if (state.outcome != GameOutcome.ONGOING) return state to "This pyramid deal is finished!"
        val clean = state.copy(selected = null, hintCardIds = emptySet(), hintStock = false)
        val exposed = clean.pyramid.indices.filter { isExposed(clean.pyramid, it) }

        // 1. Pyramid King (preferring highest row)
        val kingIdx = exposed.firstOrNull { clean.pyramid[it]?.rank == Rank.KING }
        if (kingIdx != null) {
            val k = clean.pyramid[kingIdx]!!
            return clean.copy(hintCardIds = setOf(k.id)) to "Tap ${k.shortLabel} in the Pyramid—Kings clear solo!"
        }

        // 2. Pyramid + Pyramid pair (preferring smaller row indices to climb higher)
        for (i in exposed.indices) {
            val a = clean.pyramid[exposed[i]]!!
            for (j in i + 1 until exposed.size) {
                val b = clean.pyramid[exposed[j]]!!
                if (a.rank.pipValue + b.rank.pipValue == 13) {
                    return clean.copy(hintCardIds = setOf(a.id, b.id)) to "Pair ${a.shortLabel} with ${b.shortLabel} in the Pyramid to make 13!"
                }
            }
        }

        // 3. Pyramid + Waste pair
        val wasteTop = clean.waste.lastOrNull()
        if (wasteTop != null) {
            if (wasteTop.rank == Rank.KING) {
                return clean.copy(hintCardIds = setOf(wasteTop.id)) to "Clear ${wasteTop.shortLabel} from the Waste pile to reveal the card beneath."
            }
            for (idx in exposed) {
                val p = clean.pyramid[idx]!!
                if (p.rank.pipValue + wasteTop.rank.pipValue == 13) {
                    return clean.copy(hintCardIds = setOf(p.id, wasteTop.id)) to "Pair Pyramid ${p.shortLabel} with Waste ${wasteTop.shortLabel} to make 13!"
                }
            }
        }

        // 4. Draw from stock or recycle
        if (clean.stock.isNotEmpty()) {
            return clean.copy(hintStock = true) to "Tap the Stock pile to turn a fresh card."
        }
        if (clean.waste.isNotEmpty() && clean.recyclesLeft > 0) {
            return clean.copy(hintStock = true) to "Tap the empty Stock slot to recycle the Waste pile."
        }

        return clean to "No 13-pairs remain—try Undo to branch differently, or cut a fresh deck!"
    }

    private fun cardForSlot(state: PyramidState, slot: PyramidSlot): PlayingCard? = when (slot) {
        is PyramidSlot.Pyramid -> state.pyramid[slot.index]
        PyramidSlot.Waste -> state.waste.lastOrNull()
    }

    private fun PyramidState.evaluateOutcome(): PyramidState {
        if (pyramid.all { it == null }) {
            return copy(
                outcome = GameOutcome.WON,
                score = score + 250,
                statusNote = "Tomb cleared! All 28 Pyramid cards removed!"
            )
        }
        if (stock.isNotEmpty() || (waste.isNotEmpty() && recyclesLeft > 0)) return this

        // Check if any immediate play exists
        val exposedCards = pyramid.indices.filter { isExposed(pyramid, it) }.mapNotNull { pyramid[it] }
        val wasteTop = waste.lastOrNull()
        val hasKing = exposedCards.any { it.rank == Rank.KING } || wasteTop?.rank == Rank.KING
        if (hasKing) return this
        for (i in exposedCards.indices) {
            for (j in i + 1 until exposedCards.size) {
                if (exposedCards[i].rank.pipValue + exposedCards[j].rank.pipValue == 13) return this
            }
            if (wasteTop != null && exposedCards[i].rank.pipValue + wasteTop.rank.pipValue == 13) return this
        }
        return copy(
            outcome = GameOutcome.STUCK,
            statusNote = "No remaining pairs sum to 13. Use Undo or deal again!"
        )
    }
}
