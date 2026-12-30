package com.example.engine

import com.example.model.GameOutcome
import com.example.model.KlondikeDrawMode
import kotlin.random.Random

sealed interface KlondikeSelection {
    data object Waste : KlondikeSelection
    data class Tableau(val col: Int, val cardIndex: Int) : KlondikeSelection
    data class Foundation(val index: Int) : KlondikeSelection
}

data class KlondikeState(
    val stock: List<PlayingCard>,
    val waste: List<PlayingCard>,
    val foundations: List<List<PlayingCard>>,
    val tableau: List<List<TableauCard>>,
    val drawMode: KlondikeDrawMode = KlondikeDrawMode.DRAW_ONE,
    val allowFoundationPull: Boolean = false,
    val selected: KlondikeSelection? = null,
    val moves: Int = 0,
    val score: Int = 0,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val statusNote: String = "Build alternating columns down and foundations A → K.",
    val hintCardIds: Set<String> = emptySet(),
    val hintStock: Boolean = false,
    val hintTargetCol: Int? = null,
    val hintTargetFoundation: Int? = null,
    /**
     * The most cards this deal has ever had on the Foundations. Bringing a card back down and then
     * up again doesn't beat it, so hints can't go round in circles doing that.
     */
    val foundationHighWater: Int = 0
) {
    val foundationCount: Int get() = foundations.sumOf { it.size }
    val canAutoComplete: Boolean
        get() = outcome == GameOutcome.ONGOING &&
            stock.isEmpty() &&
            waste.size <= 1 &&
            tableau.all { col -> col.all { it.faceUp } } &&
            foundationCount < 52
}

data class KlondikeStep(
    val state: KlondikeState,
    val moved: Boolean = false,
    val drewStock: Boolean = false,
    val recycled: Boolean = false,
    val sentToFoundation: Boolean = false,
    val revealedHidden: Boolean = false
)

object KlondikeEngine {
    fun initialState(
        drawMode: KlondikeDrawMode = KlondikeDrawMode.DRAW_ONE,
        random: Random = Random.Default,
        allowFoundationPull: Boolean = false
    ): KlondikeState {
        val deck = DeckFactory.standardDeck(random)
        var cursor = 0
        val tableau = List(7) { col ->
            List(col + 1) { row ->
                val card = deck[cursor++]
                TableauCard(card = card, faceUp = row == col)
            }
        }
        val stock = deck.subList(cursor, deck.size).toList()
        return KlondikeState(
            stock = stock,
            waste = emptyList(),
            foundations = List(4) { emptyList() },
            tableau = tableau,
            drawMode = drawMode,
            allowFoundationPull = allowFoundationPull,
            statusNote = "Tap a card to select, tap again to auto-send, or tap Stock to draw."
        ).let { dealt ->
            // Aces dealt face-up go straight home; the deal itself earns no points
            dealt.autoPlayAces().copy(moves = 0, score = 0, statusNote = dealt.statusNote)
        }
    }

    fun tapStock(state: KlondikeState): KlondikeStep = tapStockImpl(state).withStuckCheck()

    private fun tapStockImpl(state: KlondikeState): KlondikeStep {
        if (state.outcome != GameOutcome.ONGOING) return KlondikeStep(state)
        val cleared = state.clearHintAndSelection()
        if (cleared.stock.isNotEmpty()) {
            val drawCount = minOf(cleared.drawMode.count, cleared.stock.size)
            val drawn = cleared.stock.take(drawCount)
            val remaining = cleared.stock.drop(drawCount)
            val newWaste = cleared.waste + drawn
            val next = cleared.copy(
                stock = remaining,
                waste = newWaste,
                moves = cleared.moves + 1,
                statusNote = "Drew ${drawn.last().shortLabel} from Stock."
            )
            return KlondikeStep(next, moved = true, drewStock = true)
        } else if (cleared.waste.isNotEmpty()) {
            val next = cleared.copy(
                stock = cleared.waste,
                waste = emptyList(),
                moves = cleared.moves + 1,
                score = (cleared.score - 15).coerceAtLeast(0),
                statusNote = "Recycled Waste back into Stock."
            )
            return KlondikeStep(next, moved = true, recycled = true)
        }
        return KlondikeStep(cleared)
    }

    fun tapWaste(state: KlondikeState): KlondikeStep = tapWasteImpl(state).withStuckCheck()

    private fun tapWasteImpl(state: KlondikeState): KlondikeStep {
        if (state.outcome != GameOutcome.ONGOING || state.waste.isEmpty()) return KlondikeStep(state)
        if (state.selected == KlondikeSelection.Waste) {
            // Second tap on Waste: smart auto-move to foundation or tableau
            return tryAutoMoveWaste(state)
        }
        return KlondikeStep(
            state.copy(
                selected = KlondikeSelection.Waste,
                hintCardIds = emptySet(),
                hintStock = false,
                hintTargetCol = null,
                hintTargetFoundation = null,
                statusNote = "Selected ${state.waste.last().shortLabel}. Tap destination or tap again to auto-move."
            )
        )
    }

    fun tapFoundation(state: KlondikeState, foundationIndex: Int): KlondikeStep = tapFoundationImpl(state, foundationIndex).withStuckCheck()

    private fun tapFoundationImpl(state: KlondikeState, foundationIndex: Int): KlondikeStep {
        if (state.outcome != GameOutcome.ONGOING || foundationIndex !in 0..3) return KlondikeStep(state)
        val sel = state.selected
        if (sel != null && sel !is KlondikeSelection.Foundation) {
            val moved = tryMoveSelectionToFoundation(state, sel, foundationIndex)
            if (moved.moved) return moved
        }
        if (sel is KlondikeSelection.Foundation && sel.index == foundationIndex) {
            return KlondikeStep(state.copy(selected = null, statusNote = "Selection cleared."))
        }
        if (!state.allowFoundationPull) {
            return KlondikeStep(if (sel != null) state.copy(selected = null) else state)
        }
        val pile = state.foundations[foundationIndex]
        if (pile.isNotEmpty()) {
            return KlondikeStep(
                state.copy(
                    selected = KlondikeSelection.Foundation(foundationIndex),
                    statusNote = "Selected ${pile.last().shortLabel} from Foundation."
                )
            )
        }
        return KlondikeStep(state.copy(selected = null))
    }

    fun tapTableauColumn(state: KlondikeState, col: Int, cardIndex: Int? = null): KlondikeStep = tapTableauColumnImpl(state, col, cardIndex).withStuckCheck()

    private fun tapTableauColumnImpl(state: KlondikeState, col: Int, cardIndex: Int?): KlondikeStep {
        if (state.outcome != GameOutcome.ONGOING || col !in 0..6) return KlondikeStep(state)
        val column = state.tableau[col]
        val sel = state.selected

        // If something is already selected from a different column/source, try moving it onto this column first
        if (sel != null) {
            val isSameCol = sel is KlondikeSelection.Tableau && sel.col == col
            if (!isSameCol) {
                val moved = tryMoveSelectionToTableau(state, sel, col)
                if (moved.moved) return moved
            }
        }

        if (column.isEmpty()) {
            return KlondikeStep(state.copy(selected = null))
        }

        val targetIdx = (cardIndex ?: column.lastIndex).coerceIn(0, column.lastIndex)
        val tappedCard = column[targetIdx]
        if (!tappedCard.faceUp) {
            return KlondikeStep(state.copy(selected = null))
        }

        // Second tap on same selected card -> smart auto-move!
        if (sel is KlondikeSelection.Tableau && sel.col == col && sel.cardIndex == targetIdx) {
            return tryAutoMoveTableau(state, col, targetIdx)
        }

        return KlondikeStep(
            state.copy(
                selected = KlondikeSelection.Tableau(col, targetIdx),
                hintCardIds = emptySet(),
                hintStock = false,
                hintTargetCol = null,
                hintTargetFoundation = null,
                statusNote = "Selected ${tappedCard.card.shortLabel}. Tap destination or tap again to auto-move."
            )
        )
    }

    fun autoCompleteAll(state: KlondikeState): KlondikeStep = autoCompleteAllImpl(state).withStuckCheck()

    private fun autoCompleteAllImpl(state: KlondikeState): KlondikeStep {
        if (!state.canAutoComplete) return KlondikeStep(state)
        var current = state.clearHintAndSelection()
        var guard = 0
        while (current.outcome == GameOutcome.ONGOING && guard < 60) {
            guard++
            var progressed = false
            // Try waste first
            val wasteTop = current.waste.lastOrNull()
            if (wasteTop != null) {
                val fIdx = findFoundationSlot(current.foundations, wasteTop)
                if (fIdx != null) {
                    current = tryMoveSelectionToFoundation(current, KlondikeSelection.Waste, fIdx).state
                    progressed = true
                }
            }
            if (!progressed) {
                for (c in 0..6) {
                    val top = current.tableau[c].lastOrNull() ?: continue
                    val fIdx = findFoundationSlot(current.foundations, top.card)
                    if (fIdx != null) {
                        current = tryMoveSelectionToFoundation(
                            current,
                            KlondikeSelection.Tableau(c, current.tableau[c].lastIndex),
                            fIdx
                        ).state
                        progressed = true
                        break
                    }
                }
            }
            if (!progressed) break
        }
        return KlondikeStep(current, moved = current != state, sentToFoundation = true)
    }

    fun computeHint(state: KlondikeState): Pair<KlondikeState, String> {
        if (state.outcome != GameOutcome.ONGOING) {
            return state to if (state.outcome == GameOutcome.WON) {
                "The table is already settled—ready for a new deal!"
            } else {
                "No useful moves remain on this deal—try Undo or deal a fresh shuffle!"
            }
        }
        val clean = state.clearHintAndSelection()
        // A card going home only counts as progress if it beats the best this deal has done;
        // otherwise it may just undo a card we brought down on purpose (and the hints would loop)
        val homeIsProgress = clean.foundationCount + 1 > clean.foundationHighWater

        // 1. Foundation move from tableau top
        for (c in 0..6) {
            val col = clean.tableau[c]
            val top = col.lastOrNull() ?: continue
            val revealsHidden = col.size >= 2 && !col[col.lastIndex - 1].faceUp
            if (!homeIsProgress && !revealsHidden) continue
            val fIdx = findFoundationSlot(clean.foundations, top.card)
            if (fIdx != null) {
                return clean.copy(
                    hintCardIds = setOf(top.card.id),
                    hintTargetFoundation = fIdx
                ) to "Send ${top.card.shortLabel} from Column ${c + 1} up to its Foundation."
            }
        }

        // 2. Foundation move from waste
        clean.waste.lastOrNull()?.let { wCard ->
            val fIdx = findFoundationSlot(clean.foundations, wCard)
            if (fIdx != null) {
                return clean.copy(
                    hintCardIds = setOf(wCard.id),
                    hintTargetFoundation = fIdx
                ) to "Send ${wCard.shortLabel} from the Waste straight to its Foundation."
            }
        }

        // 3. Move a face-up tableau run that uncovers a face-down card or frees an empty column for a waiting King
        val hasWaitingKingWithHidden = clean.tableau.any { col ->
            val firstUp = col.indexOfFirst { it.faceUp }
            firstUp > 0 && col[firstUp].card.rank == Rank.KING
        } || clean.waste.lastOrNull()?.rank == Rank.KING

        for (srcCol in 0..6) {
            val col = clean.tableau[srcCol]
            val firstUp = col.indexOfFirst { it.faceUp }
            if (firstUp < 0) continue
            val leadCard = col[firstUp].card
            val revealsHidden = firstUp > 0

            for (dstCol in 0..6) {
                if (srcCol == dstCol) continue
                val dst = clean.tableau[dstCol]
                if (dst.isEmpty()) {
                    if (leadCard.rank == Rank.KING && revealsHidden) {
                        return clean.copy(
                            hintCardIds = setOf(leadCard.id),
                            hintTargetCol = dstCol
                        ) to "Move ${leadCard.shortLabel} to empty Column ${dstCol + 1} to uncover a hidden card."
                    }
                } else {
                    val dstTop = dst.last().card
                    if (leadCard.canStackBelowDescendingAlternating(dstTop) && (revealsHidden || hasWaitingKingWithHidden)) {
                        return clean.copy(
                            hintCardIds = setOf(leadCard.id),
                            hintTargetCol = dstCol
                        ) to "Move ${leadCard.shortLabel} onto ${dstTop.shortLabel} in Column ${dstCol + 1}."
                    }
                }
            }
        }

        // 4. Partial split move if it exposes a foundation-ready card right beneath it
        for (srcCol in 0..6) {
            val col = clean.tableau[srcCol]
            for (idx in col.indices) {
                if (!col[idx].faceUp || idx == 0) continue
                val below = col[idx - 1]
                if (!below.faceUp) continue
                if (!homeIsProgress) continue
                if (findFoundationSlot(clean.foundations, below.card) == null) continue
                val leadCard = col[idx].card
                for (dstCol in 0..6) {
                    if (dstCol == srcCol) continue
                    val dst = clean.tableau[dstCol]
                    val legal = if (dst.isEmpty()) leadCard.rank == Rank.KING
                    else leadCard.canStackBelowDescendingAlternating(dst.last().card)
                    if (legal) {
                        return clean.copy(
                            hintCardIds = setOf(leadCard.id),
                            hintTargetCol = dstCol
                        ) to "Shift ${leadCard.shortLabel} to Column ${dstCol + 1} to free ${below.card.shortLabel} for the Foundation."
                    }
                }
            }
        }

        // 5. Nothing obvious: search for the shortest series of moves that gets somewhere, and
        //    suggest its first step. (Before, this just said "Tap the Stock" even when drawing
        //    couldn't help, so the hint went round in circles.)
        return when (val result = searchForProgress(clean, budget = HINT_SEARCH_BUDGET)) {
            is SearchResult.Progress -> hintFor(clean, result.firstMove)
            SearchResult.Dead -> clean.copy(
                outcome = GameOutcome.STUCK,
                statusNote = "No useful moves remain—try Undo or deal a fresh shuffle."
            ) to "I've checked every line of play: no move can free another card on this deal. Try Undo or a fresh shuffle!"
            SearchResult.Unknown -> clean to "I can't see a clear way forward from here—try Undo or deal a fresh shuffle."
        }
    }

    /** Hints run in the background, so they can afford a much deeper search than the per-move check. */
    private const val HINT_SEARCH_BUDGET = 40_000

    private fun tryAutoMoveWaste(state: KlondikeState): KlondikeStep {
        val card = state.waste.lastOrNull() ?: return KlondikeStep(state.copy(selected = null))
        val fIdx = findFoundationSlot(state.foundations, card)
        if (fIdx != null) {
            return tryMoveSelectionToFoundation(state, KlondikeSelection.Waste, fIdx)
        }
        for (dstCol in 0..6) {
            val moved = tryMoveSelectionToTableau(state, KlondikeSelection.Waste, dstCol)
            if (moved.moved) return moved
        }
        return KlondikeStep(state.copy(selected = null, statusNote = "No open destination for ${card.shortLabel}."))
    }

    private fun tryAutoMoveTableau(state: KlondikeState, col: Int, cardIndex: Int): KlondikeStep {
        val column = state.tableau[col]
        val card = column[cardIndex].card
        // If it's the top card, try foundation first
        if (cardIndex == column.lastIndex) {
            val fIdx = findFoundationSlot(state.foundations, card)
            if (fIdx != null) {
                return tryMoveSelectionToFoundation(state, KlondikeSelection.Tableau(col, cardIndex), fIdx)
            }
        }
        // Prefer non-empty columns first, then empty column for Kings
        val order = (0..6).filter { it != col }.sortedBy { if (state.tableau[it].isEmpty()) 1 else 0 }
        for (dstCol in order) {
            val moved = tryMoveSelectionToTableau(state, KlondikeSelection.Tableau(col, cardIndex), dstCol)
            if (moved.moved) return moved
        }
        return KlondikeStep(state.copy(selected = null, statusNote = "No legal landing spot for ${card.shortLabel}."))
    }

    private fun tryMoveSelectionToFoundation(
        state: KlondikeState,
        sel: KlondikeSelection,
        foundationIndex: Int
    ): KlondikeStep {
        val clean = state.clearHintAndSelection()
        val fTop = clean.foundations[foundationIndex].lastOrNull()
        val card = when (sel) {
            KlondikeSelection.Waste -> clean.waste.lastOrNull()
            is KlondikeSelection.Tableau -> {
                val col = clean.tableau[sel.col]
                if (sel.cardIndex == col.lastIndex && col.isNotEmpty() && col.last().faceUp) col.last().card else null
            }
            is KlondikeSelection.Foundation -> null
        } ?: return KlondikeStep(state)

        if (!card.canBuildOnFoundation(fTop)) return KlondikeStep(state)

        val newFoundations = clean.foundations.toMutableList().apply {
            this[foundationIndex] = this[foundationIndex] + card
        }
        var newWaste = clean.waste
        var newTableau = clean.tableau
        var revealed = false

        when (sel) {
            KlondikeSelection.Waste -> newWaste = clean.waste.dropLast(1)
            is KlondikeSelection.Tableau -> {
                val mutable = clean.tableau.toMutableList()
                val updatedCol = mutable[sel.col].dropLast(1).toMutableList()
                if (updatedCol.isNotEmpty() && !updatedCol.last().faceUp) {
                    updatedCol[updatedCol.lastIndex] = updatedCol.last().copy(faceUp = true)
                    revealed = true
                }
                mutable[sel.col] = updatedCol
                newTableau = mutable
            }
            is KlondikeSelection.Foundation -> Unit
        }

        val won = newFoundations.sumOf { it.size } == 52
        val bonus = if (revealed) 15 else 10
        val next = clean.copy(
            waste = newWaste,
            foundations = newFoundations,
            foundationHighWater = maxOf(clean.foundationHighWater, newFoundations.sumOf { it.size }),
            tableau = newTableau,
            moves = clean.moves + 1,
            score = clean.score + bonus,
            outcome = if (won) GameOutcome.WON else GameOutcome.ONGOING,
            statusNote = if (won) "All 52 cards home in the Foundations!" else "Built ${card.shortLabel} onto Foundation."
        )
        return KlondikeStep(next, moved = true, sentToFoundation = true, revealedHidden = revealed)
    }

    private fun tryMoveSelectionToTableau(
        state: KlondikeState,
        sel: KlondikeSelection,
        dstCol: Int
    ): KlondikeStep {
        val clean = state.clearHintAndSelection()
        val dst = clean.tableau[dstCol]
        val movingCards: List<TableauCard> = when (sel) {
            KlondikeSelection.Waste -> {
                val c = clean.waste.lastOrNull() ?: return KlondikeStep(state)
                listOf(TableauCard(c, faceUp = true))
            }
            is KlondikeSelection.Foundation -> {
                if (!clean.allowFoundationPull) return KlondikeStep(state)
                val c = clean.foundations[sel.index].lastOrNull() ?: return KlondikeStep(state)
                listOf(TableauCard(c, faceUp = true))
            }
            is KlondikeSelection.Tableau -> {
                val src = clean.tableau[sel.col]
                if (sel.cardIndex !in src.indices || !src[sel.cardIndex].faceUp) return KlondikeStep(state)
                src.subList(sel.cardIndex, src.size)
            }
        }
        val lead = movingCards.first().card
        val legal = if (dst.isEmpty()) {
            lead.rank == Rank.KING
        } else {
            lead.canStackBelowDescendingAlternating(dst.last().card)
        }
        if (!legal) return KlondikeStep(state)

        var newWaste = clean.waste
        var newFoundations = clean.foundations
        val mutableTableau = clean.tableau.toMutableList()
        var revealed = false

        when (sel) {
            KlondikeSelection.Waste -> newWaste = clean.waste.dropLast(1)
            is KlondikeSelection.Foundation -> {
                val mf = clean.foundations.toMutableList()
                mf[sel.index] = mf[sel.index].dropLast(1)
                newFoundations = mf
            }
            is KlondikeSelection.Tableau -> {
                val remainder = mutableTableau[sel.col].subList(0, sel.cardIndex).toMutableList()
                if (remainder.isNotEmpty() && !remainder.last().faceUp) {
                    remainder[remainder.lastIndex] = remainder.last().copy(faceUp = true)
                    revealed = true
                }
                mutableTableau[sel.col] = remainder
            }
        }
        mutableTableau[dstCol] = mutableTableau[dstCol] + movingCards

        val deltaScore = when {
            sel is KlondikeSelection.Foundation -> -10
            sel is KlondikeSelection.Waste -> 5
            revealed -> 5
            else -> 0
        }
        val next = clean.copy(
            waste = newWaste,
            foundations = newFoundations,
            tableau = mutableTableau,
            moves = clean.moves + 1,
            score = (clean.score + deltaScore).coerceAtLeast(0),
            statusNote = if (revealed) "Moved ${lead.shortLabel} & uncovered a hidden card!" else "Placed ${lead.shortLabel} on Column ${dstCol + 1}."
        )
        return KlondikeStep(next, moved = true, revealedHidden = revealed)
    }

    private fun hiddenCount(state: KlondikeState): Int = state.tableau.sumOf { col -> col.count { !it.faceUp } }

    private fun positionKey(state: KlondikeState): Any =
        listOf(state.stock, state.waste, state.foundations, state.tableau)

    /** One move the search can make, so a hint can name it. */
    private sealed interface SearchMove {
        data object Stock : SearchMove
        data class WasteToFoundation(val f: Int) : SearchMove
        data class WasteToTableau(val col: Int) : SearchMove
        data class TableauToFoundation(val src: Int, val f: Int) : SearchMove
        data class TableauToTableau(val src: Int, val index: Int, val dst: Int) : SearchMove
        data class FoundationToTableau(val f: Int, val col: Int) : SearchMove
    }

    /** Every position one legal move away (Stock taps, Waste plays, Tableau moves, Foundation cards sent back down). */
    private fun successors(state: KlondikeState): List<Pair<KlondikeState, SearchMove>> {
        val out = ArrayList<Pair<KlondikeState, SearchMove>>()
        tapStockImpl(state).let { if (it.moved) out += it.state to SearchMove.Stock }
        if (state.waste.isNotEmpty()) {
            for (f in 0..3) tryMoveSelectionToFoundation(state, KlondikeSelection.Waste, f).let {
                if (it.moved) out += it.state to SearchMove.WasteToFoundation(f)
            }
            for (c in 0..6) tryMoveSelectionToTableau(state, KlondikeSelection.Waste, c).let {
                if (it.moved) out += it.state to SearchMove.WasteToTableau(c)
            }
        }
        for (src in 0..6) {
            val col = state.tableau[src]
            for (i in col.indices) {
                if (!col[i].faceUp) continue
                if (i == 0 && col[i].card.rank == Rank.KING) continue // a King already heading a column has nowhere better to go
                val sel = KlondikeSelection.Tableau(src, i)
                if (i == col.lastIndex) {
                    for (f in 0..3) tryMoveSelectionToFoundation(state, sel, f).let {
                        if (it.moved) out += it.state to SearchMove.TableauToFoundation(src, f)
                    }
                }
                for (c in 0..6) if (c != src) tryMoveSelectionToTableau(state, sel, c).let {
                    if (it.moved) out += it.state to SearchMove.TableauToTableau(src, i, c)
                }
            }
        }
        if (state.allowFoundationPull) {
            for (f in 0..3) {
                if (state.foundations[f].isEmpty()) continue
                for (c in 0..6) tryMoveSelectionToTableau(state, KlondikeSelection.Foundation(f), c).let {
                    if (it.moved) out += it.state to SearchMove.FoundationToTableau(f, c)
                }
            }
        }
        return out
    }

    private sealed interface SearchResult {
        /** A sequence of moves leads to progress; [firstMove] starts it. */
        data class Progress(val firstMove: SearchMove) : SearchResult
        /** Every reachable position was checked and none makes progress: the deal is lost. */
        data object Dead : SearchResult
        /** Ran out of budget before finding either. */
        data object Unknown : SearchResult
    }

    /**
     * Breadth-first search for the shortest sequence of moves that sends another card to a
     * Foundation or turns over a hidden card (the only things that bring a win closer).
     */
    private fun searchForProgress(state: KlondikeState, budget: Int): SearchResult {
        // Progress means beating the best this deal has done, not just undoing a step back
        val startFoundation = maxOf(state.foundationCount, state.foundationHighWater)
        val startHidden = hiddenCount(state)
        val start = state.copy(outcome = GameOutcome.ONGOING, selected = null)
        // For each position: the first move of the path that reached it
        val firstMoves = HashMap<Any, SearchMove?>()
        val queue = ArrayDeque<KlondikeState>()
        firstMoves[positionKey(start)] = null
        queue.addLast(start)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val firstOfCurrent = firstMoves[positionKey(current)]
            for ((next, move) in successors(current)) {
                val first = firstOfCurrent ?: move
                if (next.foundationCount > startFoundation || hiddenCount(next) < startHidden) {
                    return SearchResult.Progress(first)
                }
                val key = positionKey(next)
                if (!firstMoves.containsKey(key)) {
                    if (firstMoves.size >= budget) return SearchResult.Unknown
                    firstMoves[key] = first
                    queue.addLast(next)
                }
            }
        }
        return SearchResult.Dead
    }

    /**
     * True when no sequence of moves can ever send another card to a Foundation or turn over a
     * hidden card, so the deal can't be won. Searches a bounded number of positions; if the search
     * runs out of budget it assumes the game is still alive.
     */
    internal fun hasNoUsefulMoves(state: KlondikeState, budget: Int = 2500): Boolean =
        searchForProgress(state, budget) == SearchResult.Dead

    /** Turns the first move of a winning path into a hint the table can show. */
    private fun hintFor(clean: KlondikeState, move: SearchMove): Pair<KlondikeState, String> = when (move) {
        SearchMove.Stock ->
            if (clean.stock.isNotEmpty()) clean.copy(hintStock = true) to "Tap the Stock pile to turn fresh cards."
            else clean.copy(hintStock = true) to "Tap the empty Stock slot to recycle the Waste pile."
        is SearchMove.WasteToFoundation -> {
            val card = clean.waste.last()
            clean.copy(hintCardIds = setOf(card.id), hintTargetFoundation = move.f) to
                "Send ${card.shortLabel} from the Waste straight to its Foundation."
        }
        is SearchMove.WasteToTableau -> {
            val card = clean.waste.last()
            val dst = clean.tableau[move.col]
            val destDesc = if (dst.isEmpty()) "empty Column ${move.col + 1}" else "${dst.last().card.shortLabel} in Column ${move.col + 1}"
            clean.copy(hintCardIds = setOf(card.id), hintTargetCol = move.col) to "Play ${card.shortLabel} from Waste onto $destDesc."
        }
        is SearchMove.TableauToFoundation -> {
            val card = clean.tableau[move.src].last().card
            clean.copy(hintCardIds = setOf(card.id), hintTargetFoundation = move.f) to
                "Send ${card.shortLabel} from Column ${move.src + 1} up to its Foundation."
        }
        is SearchMove.TableauToTableau -> {
            val card = clean.tableau[move.src][move.index].card
            val dst = clean.tableau[move.dst]
            val destDesc = if (dst.isEmpty()) "empty Column ${move.dst + 1}" else "${dst.last().card.shortLabel} in Column ${move.dst + 1}"
            clean.copy(hintCardIds = setOf(card.id), hintTargetCol = move.dst) to "Move ${card.shortLabel} onto $destDesc."
        }
        is SearchMove.FoundationToTableau -> {
            val card = clean.foundations[move.f].last()
            val dst = clean.tableau[move.col]
            val destDesc = if (dst.isEmpty()) "empty Column ${move.col + 1}" else "${dst.last().card.shortLabel} in Column ${move.col + 1}"
            clean.copy(hintCardIds = setOf(card.id), hintTargetCol = move.col) to
                "Bring ${card.shortLabel} back down from its Foundation onto $destDesc—it opens up a play."
        }
    }

    private fun KlondikeStep.withStuckCheck(): KlondikeStep {
        if (!moved) return this
        val afterAces = state.autoPlayAces()
        val acesWent = afterAces.foundationCount > state.foundationCount
        return copy(
            state = afterAces.evaluateStuck(),
            sentToFoundation = sentToFoundation || acesWent,
            revealedHidden = revealedHidden || afterAces.hiddenTotal() < state.hiddenTotal()
        )
    }

    private fun KlondikeState.hiddenTotal(): Int = tableau.sumOf { col -> col.count { !it.faceUp } }

    /**
     * Sends every Ace that's free to move (top of the Waste, or face-up on top of a column) straight
     * to an empty Foundation. There's never a reason to keep an Ace back, so Klondike does it for you.
     * It scores and turns over the card beneath exactly as if you'd moved it yourself, but doesn't add
     * to the move count.
     */
    internal fun KlondikeState.autoPlayAces(): KlondikeState {
        if (outcome != GameOutcome.ONGOING) return this
        var st = this
        val sent = mutableListOf<PlayingCard>()
        while (sent.size < 4) {
            val wasteAce = st.waste.lastOrNull()?.takeIf { it.rank == Rank.ACE }
            val colIdx = if (wasteAce != null) -1 else st.tableau.indexOfFirst { col ->
                col.lastOrNull()?.let { it.faceUp && it.card.rank == Rank.ACE } == true
            }
            if (wasteAce == null && colIdx < 0) break
            val card = wasteAce ?: st.tableau[colIdx].last().card
            val sel = if (wasteAce != null) KlondikeSelection.Waste else KlondikeSelection.Tableau(colIdx, st.tableau[colIdx].lastIndex)
            val slot = findFoundationSlot(st.foundations, card) ?: break
            val step = tryMoveSelectionToFoundation(st, sel, slot)
            if (!step.moved) break
            st = step.state
            sent += card
        }
        if (sent.isEmpty()) return this
        val note = "${sent.joinToString(" & ") { it.shortLabel }} went home automatically."
        return st.copy(
            moves = moves,
            selected = null,
            statusNote = if (statusNote.isBlank()) note else "$statusNote $note"
        )
    }

    private fun KlondikeState.evaluateStuck(): KlondikeState {
        if (outcome != GameOutcome.ONGOING) return this
        if (!hasNoUsefulMoves(this)) return this
        return copy(
            outcome = GameOutcome.STUCK,
            statusNote = "No useful moves remain—try Undo or deal a fresh shuffle."
        )
    }

    private fun findFoundationSlot(foundations: List<List<PlayingCard>>, card: PlayingCard): Int? {
        for (i in 0..3) {
            if (card.canBuildOnFoundation(foundations[i].lastOrNull())) return i
        }
        return null
    }

    private fun KlondikeState.clearHintAndSelection(): KlondikeState = copy(
        selected = null,
        hintCardIds = emptySet(),
        hintStock = false,
        hintTargetCol = null,
        hintTargetFoundation = null
    )
}
