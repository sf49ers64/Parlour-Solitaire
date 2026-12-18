package com.example.engine

import com.example.model.GameOutcome
import kotlin.random.Random

data class YukonSelection(val col: Int, val cardIndex: Int)

data class YukonState(
    val foundations: List<List<PlayingCard>>,
    val tableau: List<List<TableauCard>>, // 7 columns, all 52 cards dealt
    val selected: YukonSelection? = null,
    val moves: Int = 0,
    val score: Int = 0,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusNote: String = "Lift any face-up card along with every card stacked on top of it!",
    val hintCardIds: Set<String> = emptySet(),
    val hintTargetCol: Int? = null,
    val hintTargetFoundation: Int? = null
) {
    val foundationCount: Int get() = foundations.sumOf { it.size }
    val canAutoComplete: Boolean
        get() = outcome == GameOutcome.ONGOING &&
            foundationCount < 52 &&
            tableau.all { col ->
                col.all { it.faceUp } &&
                    col.zipWithNext().all { (u, l) -> u.card.rank.pipValue >= l.card.rank.pipValue }
            }
}

data class YukonStep(
    val state: YukonState,
    val moved: Boolean = false,
    val sentToFoundation: Boolean = false,
    val revealedHidden: Boolean = false
)

object YukonEngine {
    fun initialState(random: Random = Random.Default): YukonState {
        val deck = DeckFactory.standardDeck(random)
        var cursor = 0
        val tableau = List(7) { col ->
            if (col == 0) {
                listOf(TableauCard(deck[cursor++], faceUp = true))
            } else {
                val faceDownCount = col
                val total = faceDownCount + 5
                List(total) { row ->
                    TableauCard(card = deck[cursor++], faceUp = row >= faceDownCount)
                }
            }
        }
        return YukonState(
            foundations = List(4) { emptyList() },
            tableau = tableau,
            statusNote = "All 52 cards are on the felt! Tap any face-up card to lift its entire group."
        )
    }

    fun tapFoundation(state: YukonState, foundationIndex: Int): YukonStep {
        if (state.outcome != GameOutcome.ONGOING || foundationIndex !in 0..3) return YukonStep(state)
        val sel = state.selected ?: return YukonStep(state)
        return tryMoveToFoundation(state, sel, foundationIndex)
    }

    fun tapTableau(state: YukonState, col: Int, cardIndex: Int? = null): YukonStep {
        if (state.outcome != GameOutcome.ONGOING || col !in 0..6) return YukonStep(state)
        val column = state.tableau[col]
        val sel = state.selected

        if (sel != null && sel.col != col) {
            val moved = tryMoveToTableau(state, sel, col)
            if (moved.moved) return moved
        }

        if (column.isEmpty()) return YukonStep(state.copy(selected = null))

        val targetIdx = (cardIndex ?: column.lastIndex).coerceIn(0, column.lastIndex)
        val tapped = column[targetIdx]
        if (!tapped.faceUp) return YukonStep(state.copy(selected = null))

        // Second tap on same card -> smart auto-move!
        if (sel != null && sel.col == col && sel.cardIndex == targetIdx) {
            return tryAutoMove(state, col, targetIdx)
        }

        val groupSize = column.size - targetIdx
        val desc = if (groupSize > 1) "${tapped.card.shortLabel} (+${groupSize - 1} atop)" else tapped.card.shortLabel
        return YukonStep(
            state.clearHint().copy(
                selected = YukonSelection(col, targetIdx),
                statusNote = "Selected $desc. Tap destination column, Foundation, or tap again to auto-move."
            )
        )
    }

    fun autoCompleteAll(state: YukonState): YukonStep {
        if (!state.canAutoComplete) return YukonStep(state)
        var current = state.clearHint().copy(selected = null)
        var guard = 0
        while (current.outcome == GameOutcome.ONGOING && guard < 60) {
            guard++
            var progressed = false
            for (c in 0..6) {
                val top = current.tableau[c].lastOrNull() ?: continue
                val fIdx = findFoundationSlot(current.foundations, top.card)
                if (fIdx != null) {
                    current = tryMoveToFoundation(current, YukonSelection(c, current.tableau[c].lastIndex), fIdx).state
                    progressed = true
                    break
                }
            }
            if (!progressed) break
        }
        return YukonStep(current, moved = current != state, sentToFoundation = true)
    }

    fun computeHint(state: YukonState): Pair<YukonState, String> {
        if (state.outcome == GameOutcome.WON) return state to "All four Yukon Foundations are complete!"
        if (state.outcome == GameOutcome.STUCK) return state to "No legal Yukon moves remain—step back with Undo or cut a fresh deal!"
        val clean = state.clearHint().copy(selected = null)

        // 1. Foundation play
        for (c in 0..6) {
            val top = clean.tableau[c].lastOrNull() ?: continue
            val fIdx = findFoundationSlot(clean.foundations, top.card)
            if (fIdx != null) {
                return clean.copy(
                    hintCardIds = setOf(top.card.id),
                    hintTargetFoundation = fIdx
                ) to "Send ${top.card.shortLabel} from Column ${c + 1} up to its Foundation."
            }
        }

        // 2. Group move that uncovers a face-down card
        for (srcCol in 0..6) {
            val col = clean.tableau[srcCol]
            val firstUp = col.indexOfFirst { it.faceUp }
            if (firstUp <= 0) continue
            val lead = col[firstUp].card
            for (dstCol in 0..6) {
                if (dstCol == srcCol) continue
                val dst = clean.tableau[dstCol]
                val legal = if (dst.isEmpty()) lead.rank == Rank.KING
                else lead.canStackBelowDescendingAlternating(dst.last().card)
                if (legal) {
                    val destDesc = if (dst.isEmpty()) "empty Column ${dstCol + 1}" else "${dst.last().card.shortLabel} in Column ${dstCol + 1}"
                    return clean.copy(
                        hintCardIds = setOf(lead.id),
                        hintTargetCol = dstCol
                    ) to "Lift ${lead.shortLabel} (and its stack) onto $destDesc to flip a hidden card!"
                }
            }
        }

        // 3. Group move that exposes a foundation-ready card right beneath it
        for (srcCol in 0..6) {
            val col = clean.tableau[srcCol]
            for (idx in 1 until col.size) {
                if (!col[idx].faceUp || !col[idx - 1].faceUp) continue
                val underneath = col[idx - 1].card
                if (findFoundationSlot(clean.foundations, underneath) == null) continue
                val lead = col[idx].card
                for (dstCol in 0..6) {
                    if (dstCol == srcCol) continue
                    val dst = clean.tableau[dstCol]
                    val legal = if (dst.isEmpty()) lead.rank == Rank.KING
                    else lead.canStackBelowDescendingAlternating(dst.last().card)
                    if (legal) {
                        return clean.copy(
                            hintCardIds = setOf(lead.id),
                            hintTargetCol = dstCol
                        ) to "Lift ${lead.shortLabel} onto Column ${dstCol + 1} to free ${underneath.shortLabel} for its Foundation!"
                    }
                }
            }
        }

        // 4. Any productive non-oscillating group move (card not already sitting on an alternating parent)
        for (srcCol in 0..6) {
            val col = clean.tableau[srcCol]
            for (idx in col.indices) {
                if (!col[idx].faceUp) continue
                val lead = col[idx].card
                val alreadyWellStacked = idx > 0 && col[idx - 1].faceUp &&
                    lead.canStackBelowDescendingAlternating(col[idx - 1].card)
                if (alreadyWellStacked) continue
                for (dstCol in 0..6) {
                    if (dstCol == srcCol) continue
                    val dst = clean.tableau[dstCol]
                    if (dst.isEmpty() && idx == 0 && lead.rank == Rank.KING) continue // pointless King shuffle
                    val legal = if (dst.isEmpty()) lead.rank == Rank.KING
                    else lead.canStackBelowDescendingAlternating(dst.last().card)
                    if (legal) {
                        val destDesc = if (dst.isEmpty()) "empty Column ${dstCol + 1}" else "${dst.last().card.shortLabel} in Column ${dstCol + 1}"
                        return clean.copy(
                            hintCardIds = setOf(lead.id),
                            hintTargetCol = dstCol
                        ) to "Move ${lead.shortLabel} onto $destDesc to reorganize your stacks."
                    }
                }
            }
        }

        return clean to "No further legal Yukon moves—step back with Undo or cut a fresh deal!"
    }

    private fun tryAutoMove(state: YukonState, col: Int, cardIndex: Int): YukonStep {
        val column = state.tableau[col]
        val card = column[cardIndex].card
        if (cardIndex == column.lastIndex) {
            val fIdx = findFoundationSlot(state.foundations, card)
            if (fIdx != null) {
                return tryMoveToFoundation(state, YukonSelection(col, cardIndex), fIdx)
            }
        }
        val order = (0..6).filter { it != col }.sortedBy { if (state.tableau[it].isEmpty()) 1 else 0 }
        for (dst in order) {
            val step = tryMoveToTableau(state, YukonSelection(col, cardIndex), dst)
            if (step.moved) return step
        }
        return YukonStep(state.copy(selected = null, statusNote = "No open destination for ${card.shortLabel}."))
    }

    private fun tryMoveToFoundation(state: YukonState, sel: YukonSelection, foundationIndex: Int): YukonStep {
        val clean = state.clearHint().copy(selected = null)
        val col = clean.tableau[sel.col]
        if (sel.cardIndex != col.lastIndex || col.isEmpty() || !col.last().faceUp) return YukonStep(state)
        val card = col.last().card
        if (!card.canBuildOnFoundation(clean.foundations[foundationIndex].lastOrNull())) return YukonStep(state)

        val mutableTab = clean.tableau.toMutableList()
        val updatedCol = col.dropLast(1).toMutableList()
        var revealed = false
        if (updatedCol.isNotEmpty() && !updatedCol.last().faceUp) {
            updatedCol[updatedCol.lastIndex] = updatedCol.last().copy(faceUp = true)
            revealed = true
        }
        mutableTab[sel.col] = updatedCol

        val mutableFound = clean.foundations.toMutableList().apply {
            this[foundationIndex] = this[foundationIndex] + card
        }
        val won = mutableFound.sumOf { it.size } == 52
        val next = clean.copy(
            foundations = mutableFound,
            tableau = mutableTab,
            moves = clean.moves + 1,
            score = clean.score + if (revealed) 20 else 15,
            outcome = if (won) GameOutcome.WON else GameOutcome.ONGOING,
            statusNote = if (won) "Yukon conquered—all 52 cards built home!" else "Sent ${card.shortLabel} to Foundation."
        ).evaluateStuck()
        return YukonStep(next, moved = true, sentToFoundation = true, revealedHidden = revealed)
    }

    private fun tryMoveToTableau(state: YukonState, sel: YukonSelection, dstCol: Int): YukonStep {
        val clean = state.clearHint().copy(selected = null)
        val src = clean.tableau[sel.col]
        if (sel.cardIndex !in src.indices || !src[sel.cardIndex].faceUp) return YukonStep(state)
        val moving = src.subList(sel.cardIndex, src.size)
        val lead = moving.first().card
        val dst = clean.tableau[dstCol]

        val legal = if (dst.isEmpty()) lead.rank == Rank.KING
        else lead.canStackBelowDescendingAlternating(dst.last().card)
        if (!legal) return YukonStep(state)

        val mutableTab = clean.tableau.toMutableList()
        val remainder = src.subList(0, sel.cardIndex).toMutableList()
        var revealed = false
        if (remainder.isNotEmpty() && !remainder.last().faceUp) {
            remainder[remainder.lastIndex] = remainder.last().copy(faceUp = true)
            revealed = true
        }
        mutableTab[sel.col] = remainder
        mutableTab[dstCol] = dst + moving

        val next = clean.copy(
            tableau = mutableTab,
            moves = clean.moves + 1,
            score = clean.score + if (revealed) 10 else 0,
            statusNote = if (revealed) "Lifted ${lead.shortLabel} group & uncovered a hidden card!"
            else "Moved ${lead.shortLabel} (${moving.size} card${if (moving.size > 1) "s" else ""}) to Column ${dstCol + 1}."
        ).evaluateStuck()
        return YukonStep(next, moved = true, revealedHidden = revealed)
    }

    /** True when no top card can go home and no face-up group can land anywhere (Kings already heading a column don't count). */
    internal fun hasNoLegalMoves(state: YukonState): Boolean {
        for (src in state.tableau.indices) {
            val col = state.tableau[src]
            val top = col.lastOrNull() ?: continue
            if (top.faceUp && findFoundationSlot(state.foundations, top.card) != null) return false
            for (i in col.indices) {
                if (!col[i].faceUp) continue
                val lead = col[i].card
                for (d in state.tableau.indices) {
                    if (d == src) continue
                    val dst = state.tableau[d]
                    val legal = if (dst.isEmpty()) lead.rank == Rank.KING && i > 0
                    else lead.canStackBelowDescendingAlternating(dst.last().card)
                    if (legal) return false
                }
            }
        }
        return true
    }

    private fun YukonState.evaluateStuck(): YukonState {
        if (outcome != GameOutcome.ONGOING || !hasNoLegalMoves(this)) return this
        return copy(outcome = GameOutcome.STUCK, statusNote = "No legal moves remain—try Undo or cut a fresh deal.")
    }

    private fun findFoundationSlot(foundations: List<List<PlayingCard>>, card: PlayingCard): Int? {
        for (i in 0..3) {
            if (card.canBuildOnFoundation(foundations[i].lastOrNull())) return i
        }
        return null
    }

    private fun YukonState.clearHint(): YukonState = copy(
        hintCardIds = emptySet(),
        hintTargetCol = null,
        hintTargetFoundation = null
    )
}
