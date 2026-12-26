package com.example.engine

import com.example.model.GameOutcome
import kotlin.random.Random

sealed interface FreeCellSelection {
    data class Cell(val index: Int) : FreeCellSelection
    data class Tableau(val col: Int, val cardIndex: Int) : FreeCellSelection
}

data class FreeCellState(
    val freeCells: List<PlayingCard?>,
    val foundations: List<List<PlayingCard>>,
    val tableau: List<List<PlayingCard>>,
    val selected: FreeCellSelection? = null,
    val moves: Int = 0,
    val score: Int = 0,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusNote: String = "All 52 cards open—use the 4 brass Free Cells to build A → K.",
    val hintCardIds: Set<String> = emptySet(),
    val hintTargetCol: Int? = null,
    val hintTargetCell: Int? = null,
    val hintTargetFoundation: Int? = null
) {
    val foundationCount: Int get() = foundations.sumOf { it.size }
    val emptyFreeCells: Int get() = freeCells.count { it == null }
    val emptyColumns: Int get() = tableau.count { it.isEmpty() }

    val canAutoComplete: Boolean
        get() = outcome == GameOutcome.ONGOING &&
            foundationCount < 52 &&
            tableau.all { col ->
                col.zipWithNext().all { (upper, lower) -> upper.rank.pipValue >= lower.rank.pipValue }
            }
}

data class FreeCellStep(
    val state: FreeCellState,
    val moved: Boolean = false,
    val sentToFoundation: Boolean = false
)

object FreeCellEngine {
    fun initialState(random: Random = Random.Default): FreeCellState {
        val deck = DeckFactory.standardDeck(random)
        val columns = List(8) { mutableListOf<PlayingCard>() }
        deck.forEachIndexed { idx, card ->
            columns[idx % 8].add(card)
        }
        return FreeCellState(
            freeCells = List(4) { null },
            foundations = List(4) { emptyList() },
            tableau = columns.map { it.toList() },
            statusNote = "Tap a card or valid run to move. Tap twice to send to a Foundation or Cell."
        ).autoPlayAces(award = false)
    }

    /**
     * Sends every Ace that's free to move (on top of a column or in a Free Cell) straight to an
     * empty Foundation. There's never a reason to keep an Ace back, so FreeCell does it for you.
     */
    internal fun FreeCellState.autoPlayAces(award: Boolean = true): FreeCellState {
        var st = this
        val sent = mutableListOf<PlayingCard>()
        while (true) {
            val cellIdx = st.freeCells.indexOfFirst { it?.rank == Rank.ACE }
            val colIdx = st.tableau.indexOfFirst { it.lastOrNull()?.rank == Rank.ACE }
            val ace = when {
                cellIdx >= 0 -> st.freeCells[cellIdx]!!
                colIdx >= 0 -> st.tableau[colIdx].last()
                else -> break
            }
            val slot = findFoundationSlot(st.foundations, ace) ?: break
            st = st.copy(
                freeCells = if (cellIdx >= 0) st.freeCells.toMutableList().also { it[cellIdx] = null } else st.freeCells,
                tableau = if (cellIdx < 0) st.tableau.toMutableList().also { it[colIdx] = it[colIdx].dropLast(1) } else st.tableau,
                foundations = st.foundations.toMutableList().also { it[slot] = it[slot] + ace },
                score = st.score + if (award) 15 else 0
            )
            sent += ace
        }
        if (sent.isEmpty()) return this
        val note = if (sent.size == 1) "${sent[0].shortLabel} went home automatically."
        else "${sent.joinToString(" & ") { it.shortLabel }} went home automatically."
        return st.copy(statusNote = if (award) "${st.statusNote} $note" else st.statusNote)
    }

    fun isValidAlternatingRun(cards: List<PlayingCard>): Boolean {
        if (cards.isEmpty()) return false
        for (i in 0 until cards.lastIndex) {
            if (!cards[i + 1].canStackBelowDescendingAlternating(cards[i])) return false
        }
        return true
    }

    fun maxMovableCount(freeCells: List<PlayingCard?>, tableau: List<List<PlayingCard>>, toEmptyColumn: Boolean): Int {
        val emptyCells = freeCells.count { it == null }
        val emptyCols = (tableau.count { it.isEmpty() } - if (toEmptyColumn) 1 else 0).coerceAtLeast(0)
        return (1 + emptyCells) * (1 shl emptyCols.coerceAtMost(4))
    }

    fun tapFreeCell(state: FreeCellState, cellIndex: Int): FreeCellStep {
        if (state.outcome != GameOutcome.ONGOING || cellIndex !in 0..3) return FreeCellStep(state)
        val sel = state.selected
        val cellCard = state.freeCells[cellIndex]

        // If cell is empty and a single card is selected, park it in this Free Cell
        if (cellCard == null && sel != null) {
            return tryMoveSelectionToFreeCell(state, sel, cellIndex)
        }

        // If already selected this cell, try smart auto-move (Foundation -> Tableau)
        if (sel is FreeCellSelection.Cell && sel.index == cellIndex && cellCard != null) {
            return tryAutoMoveCell(state, cellIndex)
        }

        if (cellCard != null) {
            return FreeCellStep(
                state.clearHint().copy(
                    selected = FreeCellSelection.Cell(cellIndex),
                    statusNote = "Selected ${cellCard.shortLabel} in Free Cell ${cellIndex + 1}."
                )
            )
        }
        return FreeCellStep(state.copy(selected = null))
    }

    fun tapFoundation(state: FreeCellState, foundationIndex: Int): FreeCellStep {
        if (state.outcome != GameOutcome.ONGOING || foundationIndex !in 0..3) return FreeCellStep(state)
        val sel = state.selected ?: return FreeCellStep(state)
        return tryMoveSelectionToFoundation(state, sel, foundationIndex)
    }

    fun tapTableau(state: FreeCellState, col: Int, cardIndex: Int? = null): FreeCellStep {
        if (state.outcome != GameOutcome.ONGOING || col !in 0..7) return FreeCellStep(state)
        val column = state.tableau[col]
        val sel = state.selected

        // If another source is selected, attempt move onto this column first
        if (sel != null) {
            val sameCol = sel is FreeCellSelection.Tableau && sel.col == col
            if (!sameCol) {
                val moved = tryMoveSelectionToTableau(state, sel, col)
                if (moved.moved) return moved
            }
        }

        if (column.isEmpty()) return FreeCellStep(state.copy(selected = null))

        val targetIdx = (cardIndex ?: column.lastIndex).coerceIn(0, column.lastIndex)
        val slice = column.subList(targetIdx, column.size)
        if (!isValidAlternatingRun(slice)) {
            // Fall back to selecting the top card of the column if user tapped a buried non-run card
            val topIdx = column.lastIndex
            return FreeCellStep(
                state.clearHint().copy(
                    selected = FreeCellSelection.Tableau(col, topIdx),
                    statusNote = "Selected ${column[topIdx].shortLabel}. Only alternating runs can lift together."
                )
            )
        }

        // Second tap on same selection -> smart auto-move!
        if (sel is FreeCellSelection.Tableau && sel.col == col && sel.cardIndex == targetIdx) {
            return tryAutoMoveTableau(state, col, targetIdx)
        }

        val label = if (slice.size > 1) "${slice.first().shortLabel} (+${slice.size - 1})" else slice.first().shortLabel
        return FreeCellStep(
            state.clearHint().copy(
                selected = FreeCellSelection.Tableau(col, targetIdx),
                statusNote = "Selected $label. Tap target column, Free Cell, or tap again to auto-move."
            )
        )
    }

    fun autoCompleteAll(state: FreeCellState): FreeCellStep {
        if (!state.canAutoComplete) return FreeCellStep(state)
        var current = state.clearHint().copy(selected = null)
        var guard = 0
        while (current.outcome == GameOutcome.ONGOING && guard < 60) {
            guard++
            var progressed = false
            for (i in 0..3) {
                val c = current.freeCells[i] ?: continue
                val fIdx = findFoundationSlot(current.foundations, c)
                if (fIdx != null) {
                    current = tryMoveSelectionToFoundation(current, FreeCellSelection.Cell(i), fIdx).state
                    progressed = true
                    break
                }
            }
            if (!progressed) {
                for (col in 0..7) {
                    val top = current.tableau[col].lastOrNull() ?: continue
                    val fIdx = findFoundationSlot(current.foundations, top)
                    if (fIdx != null) {
                        current = tryMoveSelectionToFoundation(
                            current,
                            FreeCellSelection.Tableau(col, current.tableau[col].lastIndex),
                            fIdx
                        ).state
                        progressed = true
                        break
                    }
                }
            }
            if (!progressed) break
        }
        return FreeCellStep(current, moved = current != state, sentToFoundation = true)
    }

    fun computeHint(state: FreeCellState): Pair<FreeCellState, String> {
        if (state.outcome == GameOutcome.WON) return state to "Every card is home in the Foundations!"
        if (state.outcome == GameOutcome.STUCK) return state to "No legal moves remain—step back with Undo or deal a fresh hand!"
        val clean = state.clearHint().copy(selected = null)

        // 1. Foundation build from free cell or tableau top
        for (i in 0..3) {
            val card = clean.freeCells[i] ?: continue
            val fIdx = findFoundationSlot(clean.foundations, card)
            if (fIdx != null) {
                return clean.copy(
                    hintCardIds = setOf(card.id),
                    hintTargetFoundation = fIdx
                ) to "Send ${card.shortLabel} from Free Cell ${i + 1} straight to the Foundation."
            }
        }
        for (col in 0..7) {
            val top = clean.tableau[col].lastOrNull() ?: continue
            val fIdx = findFoundationSlot(clean.foundations, top)
            if (fIdx != null) {
                return clean.copy(
                    hintCardIds = setOf(top.id),
                    hintTargetFoundation = fIdx
                ) to "Build ${top.shortLabel} from Column ${col + 1} onto its Foundation."
            }
        }

        // 2. Move FreeCell card onto a matching non-empty tableau column
        for (i in 0..3) {
            val card = clean.freeCells[i] ?: continue
            for (dstCol in 0..7) {
                val dstTop = clean.tableau[dstCol].lastOrNull() ?: continue
                if (card.canStackBelowDescendingAlternating(dstTop)) {
                    return clean.copy(
                        hintCardIds = setOf(card.id),
                        hintTargetCol = dstCol
                    ) to "Free up a cell by placing ${card.shortLabel} onto ${dstTop.shortLabel} in Column ${dstCol + 1}."
                }
            }
        }

        // 3. Tableau-to-tableau build onto a non-empty column (preferring uncovering lower ranks)
        for (srcCol in 0..7) {
            val col = clean.tableau[srcCol]
            if (col.isEmpty()) continue
            // Find longest movable alternating run from the bottom
            var startIdx = col.lastIndex
            while (startIdx > 0 && col[startIdx].canStackBelowDescendingAlternating(col[startIdx - 1])) {
                startIdx--
            }
            val run = col.subList(startIdx, col.size)
            val maxMove = maxMovableCount(clean.freeCells, clean.tableau, toEmptyColumn = false)
            if (run.size <= maxMove) {
                val lead = run.first()
                for (dstCol in 0..7) {
                    if (dstCol == srcCol) continue
                    val dstTop = clean.tableau[dstCol].lastOrNull() ?: continue
                    if (lead.canStackBelowDescendingAlternating(dstTop)) {
                        return clean.copy(
                            hintCardIds = setOf(lead.id),
                            hintTargetCol = dstCol
                        ) to "Stack ${lead.shortLabel} onto ${dstTop.shortLabel} in Column ${dstCol + 1}."
                    }
                }
            }
        }

        // 4. Move a card blocking a foundation-ready card into an empty column or free cell
        val emptyCol = clean.tableau.indexOfFirst { it.isEmpty() }
        val emptyCell = clean.freeCells.indexOfFirst { it == null }
        for (srcCol in 0..7) {
            val col = clean.tableau[srcCol]
            if (col.size < 2) continue
            val underneath = col[col.lastIndex - 1]
            if (findFoundationSlot(clean.foundations, underneath) != null) {
                val blocker = col.last()
                if (emptyCol >= 0) {
                    return clean.copy(
                        hintCardIds = setOf(blocker.id),
                        hintTargetCol = emptyCol
                    ) to "Shift ${blocker.shortLabel} to empty Column ${emptyCol + 1} to uncover ${underneath.shortLabel}!"
                }
                if (emptyCell >= 0) {
                    return clean.copy(
                        hintCardIds = setOf(blocker.id),
                        hintTargetCell = emptyCell
                    ) to "Park ${blocker.shortLabel} in Free Cell ${emptyCell + 1} to free ${underneath.shortLabel}!"
                }
            }
        }

        // 5. Park a card in an open FreeCell or empty column
        fun topIsLoose(col: List<PlayingCard>): Boolean =
            col.size >= 2 && !col.last().canStackBelowDescendingAlternating(col[col.lastIndex - 1])
        if (emptyCell >= 0) {
            val bestCol = (0..7).filter { topIsLoose(clean.tableau[it]) }
                .minByOrNull { clean.tableau[it][clean.tableau[it].lastIndex - 1].rank.pipValue }
            if (bestCol != null) {
                val card = clean.tableau[bestCol].last()
                return clean.copy(
                    hintCardIds = setOf(card.id),
                    hintTargetCell = emptyCell
                ) to "Park ${card.shortLabel} in Free Cell ${emptyCell + 1} to expose ${clean.tableau[bestCol][clean.tableau[bestCol].lastIndex - 1].shortLabel}."
            }
        }
        if (emptyCol >= 0) {
            val bestCol = (0..7).filter { topIsLoose(clean.tableau[it]) }.maxByOrNull { clean.tableau[it].size }
            if (bestCol != null) {
                val card = clean.tableau[bestCol].last()
                return clean.copy(
                    hintCardIds = setOf(card.id),
                    hintTargetCol = emptyCol
                ) to "Move ${card.shortLabel} into open Column ${emptyCol + 1} to untangle Column ${bestCol + 1}."
            }
        }

        return clean to "The board is locked up—step back with Undo or deal a fresh FreeCell hand!"
    }

    private fun tryAutoMoveCell(state: FreeCellState, cellIndex: Int): FreeCellStep {
        val card = state.freeCells[cellIndex] ?: return FreeCellStep(state.copy(selected = null))
        val fIdx = findFoundationSlot(state.foundations, card)
        if (fIdx != null) {
            return tryMoveSelectionToFoundation(state, FreeCellSelection.Cell(cellIndex), fIdx)
        }
        val order = (0..7).sortedBy { if (state.tableau[it].isEmpty()) 1 else 0 }
        for (dst in order) {
            val step = tryMoveSelectionToTableau(state, FreeCellSelection.Cell(cellIndex), dst)
            if (step.moved) return step
        }
        return FreeCellStep(state.copy(selected = null, statusNote = "No open spot for ${card.shortLabel}."))
    }

    private fun tryAutoMoveTableau(state: FreeCellState, col: Int, cardIndex: Int): FreeCellStep {
        val column = state.tableau[col]
        val isSingle = cardIndex == column.lastIndex
        val card = column[cardIndex]
        if (isSingle) {
            val fIdx = findFoundationSlot(state.foundations, card)
            if (fIdx != null) {
                return tryMoveSelectionToFoundation(state, FreeCellSelection.Tableau(col, cardIndex), fIdx)
            }
        }
        // Try non-empty matching tableau column first
        for (dst in 0..7) {
            if (dst == col || state.tableau[dst].isEmpty()) continue
            val step = tryMoveSelectionToTableau(state, FreeCellSelection.Tableau(col, cardIndex), dst)
            if (step.moved) return step
        }
        // Try empty FreeCell if single card
        if (isSingle) {
            val emptyCell = state.freeCells.indexOfFirst { it == null }
            if (emptyCell >= 0) {
                return tryMoveSelectionToFreeCell(state, FreeCellSelection.Tableau(col, cardIndex), emptyCell)
            }
        }
        // Try empty column
        val emptyCol = state.tableau.indexOfFirst { it.isEmpty() }
        if (emptyCol >= 0 && emptyCol != col) {
            val step = tryMoveSelectionToTableau(state, FreeCellSelection.Tableau(col, cardIndex), emptyCol)
            if (step.moved) return step
        }
        return FreeCellStep(state.copy(selected = null, statusNote = "No legal destination for ${card.shortLabel}."))
    }

    private fun tryMoveSelectionToFreeCell(
        state: FreeCellState,
        sel: FreeCellSelection,
        cellIndex: Int
    ): FreeCellStep {
        if (state.freeCells[cellIndex] != null) return FreeCellStep(state)
        val clean = state.clearHint().copy(selected = null)
        val mutableCells = clean.freeCells.toMutableList()
        val mutableTab = clean.tableau.toMutableList()

        val card = when (sel) {
            is FreeCellSelection.Cell -> {
                val c = mutableCells[sel.index] ?: return FreeCellStep(state)
                mutableCells[sel.index] = null
                c
            }
            is FreeCellSelection.Tableau -> {
                val src = mutableTab[sel.col]
                if (sel.cardIndex != src.lastIndex || src.isEmpty()) return FreeCellStep(state)
                mutableTab[sel.col] = src.dropLast(1)
                src.last()
            }
        }
        mutableCells[cellIndex] = card
        val next = clean.copy(
            freeCells = mutableCells,
            tableau = mutableTab,
            moves = clean.moves + 1,
            score = if (sel is FreeCellSelection.Tableau) (clean.score - 5).coerceAtLeast(0) else clean.score,
            statusNote = "Parked ${card.shortLabel} in Free Cell ${cellIndex + 1}."
        ).autoPlayAces().evaluateStuck()
        return FreeCellStep(next, moved = true)
    }

    private fun tryMoveSelectionToFoundation(
        state: FreeCellState,
        sel: FreeCellSelection,
        foundationIndex: Int
    ): FreeCellStep {
        val clean = state.clearHint().copy(selected = null)
        val fTop = clean.foundations[foundationIndex].lastOrNull()
        val mutableCells = clean.freeCells.toMutableList()
        val mutableTab = clean.tableau.toMutableList()

        val card = when (sel) {
            is FreeCellSelection.Cell -> mutableCells[sel.index]
            is FreeCellSelection.Tableau -> {
                val src = mutableTab[sel.col]
                if (sel.cardIndex == src.lastIndex && src.isNotEmpty()) src.last() else null
            }
        } ?: return FreeCellStep(state)

        if (!card.canBuildOnFoundation(fTop)) return FreeCellStep(state)

        when (sel) {
            is FreeCellSelection.Cell -> mutableCells[sel.index] = null
            is FreeCellSelection.Tableau -> mutableTab[sel.col] = mutableTab[sel.col].dropLast(1)
        }
        val mutableFound = clean.foundations.toMutableList().apply {
            this[foundationIndex] = this[foundationIndex] + card
        }
        val won = mutableFound.sumOf { it.size } == 52
        val next = clean.copy(
            freeCells = mutableCells,
            foundations = mutableFound,
            tableau = mutableTab,
            moves = clean.moves + 1,
            score = clean.score + 15,
            outcome = if (won) GameOutcome.WON else GameOutcome.ONGOING,
            statusNote = if (won) "Flawless FreeCell victory!" else "Built ${card.shortLabel} onto Foundation."
        ).autoPlayAces().evaluateStuck()
        return FreeCellStep(next, moved = true, sentToFoundation = true)
    }

    private fun tryMoveSelectionToTableau(
        state: FreeCellState,
        sel: FreeCellSelection,
        dstCol: Int
    ): FreeCellStep {
        val clean = state.clearHint().copy(selected = null)
        val dst = clean.tableau[dstCol]
        val mutableCells = clean.freeCells.toMutableList()
        val mutableTab = clean.tableau.toMutableList()

        val moving: List<PlayingCard> = when (sel) {
            is FreeCellSelection.Cell -> {
                val c = mutableCells[sel.index] ?: return FreeCellStep(state)
                listOf(c)
            }
            is FreeCellSelection.Tableau -> {
                val src = mutableTab[sel.col]
                if (sel.cardIndex !in src.indices) return FreeCellStep(state)
                val slice = src.subList(sel.cardIndex, src.size)
                if (!isValidAlternatingRun(slice)) return FreeCellStep(state)
                slice
            }
        }

        val maxAllowed = maxMovableCount(clean.freeCells, clean.tableau, toEmptyColumn = dst.isEmpty())
        if (moving.size > maxAllowed) {
            return FreeCellStep(
                state.copy(
                    statusNote = "Need more open Free Cells or empty columns to lift ${moving.size} cards (max $maxAllowed)."
                )
            )
        }

        val lead = moving.first()
        if (dst.isNotEmpty() && !lead.canStackBelowDescendingAlternating(dst.last())) {
            return FreeCellStep(state)
        }

        when (sel) {
            is FreeCellSelection.Cell -> mutableCells[sel.index] = null
            is FreeCellSelection.Tableau -> mutableTab[sel.col] = mutableTab[sel.col].subList(0, sel.cardIndex)
        }
        mutableTab[dstCol] = mutableTab[dstCol] + moving

        val next = clean.copy(
            freeCells = mutableCells,
            tableau = mutableTab,
            moves = clean.moves + 1,
            score = if (sel is FreeCellSelection.Cell) clean.score + 5 else clean.score,
            statusNote = if (moving.size > 1) "Supermoved ${moving.size} cards starting with ${lead.shortLabel}." else "Placed ${lead.shortLabel} on Column ${dstCol + 1}."
        ).autoPlayAces().evaluateStuck()
        return FreeCellStep(next, moved = true)
    }

    /** True when there is no legal move at all: no foundation play, no open cell or column, no run that can land. */
    internal fun hasNoLegalMoves(state: FreeCellState): Boolean {
        if (state.freeCells.any { it == null } || state.tableau.any { it.isEmpty() }) return false
        for (c in state.freeCells.filterNotNull()) {
            if (findFoundationSlot(state.foundations, c) != null) return false
            if (state.tableau.any { col -> c.canStackBelowDescendingAlternating(col.last()) }) return false
        }
        val maxMove = maxMovableCount(state.freeCells, state.tableau, toEmptyColumn = false)
        for (src in state.tableau.indices) {
            val col = state.tableau[src]
            if (findFoundationSlot(state.foundations, col.last()) != null) return false
            var i = col.lastIndex
            while (true) {
                if (col.size - i <= maxMove) {
                    val lead = col[i]
                    if (state.tableau.indices.any { d -> d != src && lead.canStackBelowDescendingAlternating(state.tableau[d].last()) }) return false
                }
                if (i == 0 || !col[i].canStackBelowDescendingAlternating(col[i - 1])) break
                i--
            }
        }
        return true
    }

    private fun FreeCellState.evaluateStuck(): FreeCellState {
        if (outcome != GameOutcome.ONGOING || !hasNoLegalMoves(this)) return this
        return copy(outcome = GameOutcome.STUCK, statusNote = "No legal moves remain—try Undo or deal a fresh hand.")
    }

    private fun findFoundationSlot(foundations: List<List<PlayingCard>>, card: PlayingCard): Int? {
        for (i in 0..3) {
            if (card.canBuildOnFoundation(foundations[i].lastOrNull())) return i
        }
        return null
    }

    private fun FreeCellState.clearHint(): FreeCellState = copy(
        hintCardIds = emptySet(),
        hintTargetCol = null,
        hintTargetCell = null,
        hintTargetFoundation = null
    )
}
