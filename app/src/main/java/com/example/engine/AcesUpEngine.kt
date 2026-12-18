package com.example.engine

import com.example.model.GameOutcome
import kotlin.random.Random

data class AcesUpState(
    val stock: List<PlayingCard>,
    val piles: List<List<PlayingCard>>, // 4 tableau piles
    val discardedCount: Int = 0,
    val selectedPile: Int? = null,
    val moves: Int = 0,
    val score: Int = 0,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusNote: String = "Tap any lower top card sharing a suit with another pile to discard it (Aces high!).",
    val hintPileIndex: Int? = null,
    val hintTargetEmptyPile: Int? = null,
    val hintStock: Boolean = false
) {
    val dealsRemaining: Int get() = stock.size / 4
}

data class AcesUpStep(
    val state: AcesUpState,
    val discarded: Boolean = false,
    val movedToEmpty: Boolean = false,
    val dealtFour: Boolean = false
)

object AcesUpEngine {
    fun initialState(random: Random = Random.Default): AcesUpState {
        val deck = DeckFactory.standardDeck(random)
        val piles = List(4) { i -> listOf(deck[i]) }
        val stock = deck.drop(4)
        return AcesUpState(
            stock = stock,
            piles = piles,
            statusNote = "Aces are highest! Discard lower cards of matching suits, or tap Stock to deal 4."
        )
    }

    fun isTopDiscardable(piles: List<List<PlayingCard>>, pileIndex: Int): Boolean {
        val top = piles.getOrNull(pileIndex)?.lastOrNull() ?: return false
        return piles.indices.any { other ->
            if (other == pileIndex) return@any false
            val otherTop = piles[other].lastOrNull() ?: return@any false
            otherTop.suit == top.suit && otherTop.rank.aceHighValue > top.rank.aceHighValue
        }
    }

    fun tapPile(state: AcesUpState, pileIndex: Int): AcesUpStep {
        if (state.outcome != GameOutcome.ONGOING || pileIndex !in 0..3) return AcesUpStep(state)
        val clean = state.copy(hintPileIndex = null, hintTargetEmptyPile = null, hintStock = false)
        val targetPile = clean.piles[pileIndex]
        val sel = clean.selectedPile

        // 1. Tapping an empty pile
        if (targetPile.isEmpty()) {
            // A card is already picked up -> drop it here
            if (sel != null && sel != pileIndex && clean.piles[sel].isNotEmpty()) {
                return moveTopToEmpty(clean, sel, pileIndex)
            }
            // Tapping the same empty pile again cancels
            if (sel == pileIndex) {
                return AcesUpStep(clean.copy(selectedPile = null, statusNote = "Selection cleared."))
            }
            // Otherwise pick this empty pile as the destination; the next card tapped moves here
            return AcesUpStep(
                clean.copy(
                    selectedPile = pileIndex,
                    statusNote = "Pile ${pileIndex + 1} is open—tap any top card to move it here."
                )
            )
        }

        // 2. An empty pile was chosen first -> move this top card there (even if it could be discarded)
        if (sel != null && clean.piles[sel].isEmpty()) {
            return moveTopToEmpty(clean, pileIndex, sel)
        }

        // 3. If this pile's top card is discardable, discard immediately!
        if (isTopDiscardable(clean.piles, pileIndex)) {
            val discardedCard = targetPile.last()
            val mutable = clean.piles.toMutableList()
            mutable[pileIndex] = targetPile.dropLast(1)
            val next = clean.copy(
                piles = mutable,
                discardedCount = clean.discardedCount + 1,
                selectedPile = null,
                moves = clean.moves + 1,
                score = clean.score + 20,
                statusNote = "Discarded ${discardedCard.shortLabel}!"
            ).evaluateOutcome()
            return AcesUpStep(next, discarded = true)
        }

        // 4. Otherwise use an empty pile if there is one
        val emptyPiles = clean.piles.indices.filter { clean.piles[it].isEmpty() }
        if (emptyPiles.isNotEmpty()) {
            // Only one open pile and this card is covering others: one tap moves it straight there
            if (emptyPiles.size == 1 && targetPile.size >= 2) {
                return moveTopToEmpty(clean, pileIndex, emptyPiles.first())
            }
            // Second tap on the same selected pile moves it into the first open pile
            if (sel == pileIndex) {
                return moveTopToEmpty(clean, pileIndex, emptyPiles.first())
            }
            return AcesUpStep(
                clean.copy(
                    selectedPile = pileIndex,
                    statusNote = "Selected ${targetPile.last().shortLabel}. Tap an open pile (or tap again) to shift it."
                )
            )
        }

        return AcesUpStep(
            clean.copy(
                selectedPile = null,
                statusNote = "${targetPile.last().shortLabel} has no higher matching suit—tap Stock to deal 4."
            )
        )
    }

    fun dealFour(state: AcesUpState): AcesUpStep {
        if (state.outcome != GameOutcome.ONGOING || state.stock.size < 4) return AcesUpStep(state)
        val dealt = state.stock.take(4)
        val mutable = state.piles.toMutableList()
        for (i in 0..3) {
            mutable[i] = mutable[i] + dealt[i]
        }
        val next = state.copy(
            stock = state.stock.drop(4),
            piles = mutable,
            selectedPile = null,
            moves = state.moves + 1,
            hintPileIndex = null,
            hintTargetEmptyPile = null,
            hintStock = false,
            statusNote = "Dealt 4 fresh cards (${(state.stock.size - 4) / 4} deals remaining)."
        ).evaluateOutcome()
        return AcesUpStep(next, dealtFour = true)
    }

    fun computeHint(state: AcesUpState): Pair<AcesUpState, String> {
        if (state.outcome != GameOutcome.ONGOING) return state to "This Aces Up deal is finished!"
        val clean = state.copy(selectedPile = null, hintPileIndex = null, hintTargetEmptyPile = null, hintStock = false)

        // 1. Any discardable top card (prefer lowest rank or deepest pile)
        val discardable = (0..3).filter { isTopDiscardable(clean.piles, it) }
            .sortedByDescending { clean.piles[it].size }
        if (discardable.isNotEmpty()) {
            val idx = discardable.first()
            val card = clean.piles[idx].last()
            val higher = (0..3).first {
                it != idx && clean.piles[it].lastOrNull()?.suit == card.suit &&
                    clean.piles[it].last().rank.aceHighValue > card.rank.aceHighValue
            }
            val higherCard = clean.piles[higher].last()
            return clean.copy(hintPileIndex = idx) to "Tap ${card.shortLabel} in Pile ${idx + 1} to discard it—${higherCard.shortLabel} outranks it!"
        }

        // 2. Move a card into an empty column if doing so exposes a discardable card or frees a deep stack
        val emptyIdx = clean.piles.indexOfFirst { it.isEmpty() }
        if (emptyIdx >= 0) {
            // Look for a pile of size >= 2 whose buried second-from-top card becomes immediately discardable (or outranks another)
            for (src in 0..3) {
                val p = clean.piles[src]
                if (p.size < 2) continue
                val sim = clean.piles.toMutableList()
                sim[emptyIdx] = listOf(p.last())
                sim[src] = p.dropLast(1)
                val createsDiscard = (0..3).any { isTopDiscardable(sim, it) }
                if (createsDiscard) {
                    return clean.copy(
                        hintPileIndex = src,
                        hintTargetEmptyPile = emptyIdx
                    ) to "Shift ${p.last().shortLabel} into empty Pile ${emptyIdx + 1} to unlock an immediate discard!"
                }
            }
            // Otherwise prefer moving an Ace off a stack of size >= 2 so it settles cleanly as a base
            val aceOnStack = (0..3).firstOrNull { clean.piles[it].size >= 2 && clean.piles[it].last().rank == Rank.ACE }
            if (aceOnStack != null) {
                val card = clean.piles[aceOnStack].last()
                return clean.copy(
                    hintPileIndex = aceOnStack,
                    hintTargetEmptyPile = emptyIdx
                ) to "Park ${card.shortLabel} in empty Pile ${emptyIdx + 1} to dig into Pile ${aceOnStack + 1}."
            }
            // Or move the top card of the tallest stack (size >= 2)
            val tallest = (0..3).filter { clean.piles[it].size >= 2 }.maxByOrNull { clean.piles[it].size }
            if (tallest != null) {
                val card = clean.piles[tallest].last()
                return clean.copy(
                    hintPileIndex = tallest,
                    hintTargetEmptyPile = emptyIdx
                ) to "Move ${card.shortLabel} into empty Pile ${emptyIdx + 1} to uncover buried cards."
            }
        }

        // 3. Deal 4 from stock
        if (clean.stock.size >= 4) {
            return clean.copy(hintStock = true) to "No discards available—tap the Stock to deal 4 new cards."
        }

        return clean to "No further discards remain—try Undo or cut a fresh deck!"
    }

    private fun moveTopToEmpty(state: AcesUpState, fromIndex: Int, emptyIndex: Int): AcesUpStep {
        val src = state.piles[fromIndex]
        if (src.isEmpty() || state.piles[emptyIndex].isNotEmpty()) return AcesUpStep(state)
        val moved = src.last()
        val mutable = state.piles.toMutableList()
        mutable[fromIndex] = src.dropLast(1)
        mutable[emptyIndex] = listOf(moved)
        val next = state.copy(
            piles = mutable,
            selectedPile = null,
            moves = state.moves + 1,
            statusNote = "Moved ${moved.shortLabel} into Pile ${emptyIndex + 1}."
        ).evaluateOutcome()
        return AcesUpStep(next, movedToEmpty = true)
    }

    private fun AcesUpState.evaluateOutcome(): AcesUpState {
        val won = stock.isEmpty() && piles.all { it.size == 1 && it.first().rank == Rank.ACE }
        if (won) {
            return copy(
                outcome = GameOutcome.WON,
                score = score + 300,
                statusNote = "Aces Up Victory! Only the four Aces stand!"
            )
        }
        if (stock.size >= 4) return this
        val canDiscard = (0..3).any { isTopDiscardable(piles, it) }
        if (canDiscard) return this
        val hasEmpty = piles.any { it.isEmpty() }
        val hasMultiStack = piles.any { it.size >= 2 }
        if (hasEmpty && hasMultiStack) return this
        return copy(
            outcome = GameOutcome.STUCK,
            statusNote = "Stock empty with ${48 - discardedCount} non-Ace cards left. Try Undo or deal again!"
        )
    }
}
