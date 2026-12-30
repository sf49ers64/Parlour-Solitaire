package com.example

import com.example.engine.*
import com.example.model.GameOutcome
import com.example.model.KlondikeDrawMode
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CardGameEnginesTest {

    @Test
    fun klondikeDealStockMoveAndFoundationHint() {
        val state = KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(42))
        assertEquals(24, state.stock.size)
        assertEquals(28, state.tableau.sumOf { it.size })
        assertTrue(state.tableau.all { it.last().faceUp })

        val drew = KlondikeEngine.tapStock(state)
        assertTrue(drew.drewStock)
        assertEquals(23, drew.state.stock.size)
        assertEquals(1, drew.state.waste.size)

        // Seed an Ace on waste and verify hint + foundation placement
        val aceSpades = PlayingCard(Suit.SPADES, Rank.ACE)
        val seeded = state.copy(waste = listOf(aceSpades))
        val (hinted, msg) = KlondikeEngine.computeHint(seeded)
        assertTrue(aceSpades.id in hinted.hintCardIds)
        assertNotNull(hinted.hintTargetFoundation)
        assertTrue(msg.contains("A♠"))

        val sel = KlondikeEngine.tapWaste(seeded).state
        val sent = KlondikeEngine.tapFoundation(sel, 0)
        assertTrue(sent.sentToFoundation)
        assertEquals(1, sent.state.foundationCount)
    }

    @Test
    fun freeCellDealSupermoveAndHint() {
        val state = FreeCellEngine.initialState(Random(17))
        assertEquals(52, state.tableau.sumOf { it.size })
        assertEquals(4, state.emptyFreeCells)
        assertEquals(5, FreeCellEngine.maxMovableCount(state.freeCells, state.tableau, toEmptyColumn = false))

        // Build a valid 2-card alternating run and move it onto a matching target
        val seeded = FreeCellState(
            freeCells = List(4) { null },
            foundations = List(4) { emptyList() },
            tableau = listOf(
                listOf(PlayingCard(Suit.CLUBS, Rank.EIGHT), PlayingCard(Suit.HEARTS, Rank.SEVEN)),
                listOf(PlayingCard(Suit.DIAMONDS, Rank.NINE)),
                emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
            )
        )
        val sel = FreeCellEngine.tapTableau(seeded, 0, 0).state
        val moved = FreeCellEngine.tapTableau(sel, 1, 0)
        assertTrue(moved.moved)
        assertEquals(3, moved.state.tableau[1].size)
        assertTrue(moved.state.tableau[0].isEmpty())
    }

    @Test
    fun pyramidClearsKingsAndPairsSummingToThirteen() {
        val init = PyramidEngine.initialState(Random(9))
        assertEquals(28, init.pyramidRemaining)
        assertEquals(24, init.stock.size)

        // Construct a pyramid with only the bottom row populated: K♠, 9♥, 4♣
        val sparse = MutableList<PlayingCard?>(28) { null }
        val kIdx = PyramidEngine.indexOf(6, 0)
        val nineIdx = PyramidEngine.indexOf(6, 1)
        val fourIdx = PyramidEngine.indexOf(6, 2)
        sparse[kIdx] = PlayingCard(Suit.SPADES, Rank.KING)
        sparse[nineIdx] = PlayingCard(Suit.HEARTS, Rank.NINE)
        sparse[fourIdx] = PlayingCard(Suit.CLUBS, Rank.FOUR)

        val state = PyramidState(pyramid = sparse, stock = emptyList(), waste = emptyList())
        val afterKing = PyramidEngine.tapPyramidCard(state, kIdx)
        assertTrue(afterKing.clearedKing)
        assertNull(afterKing.state.pyramid[kIdx])

        val selNine = PyramidEngine.tapPyramidCard(afterKing.state, nineIdx).state
        val paired = PyramidEngine.tapPyramidCard(selNine, fourIdx)
        assertTrue(paired.clearedCards)
        assertEquals(GameOutcome.WON, paired.state.outcome)
    }

    @Test
    fun triPeaksWrapsKingToAceAndBuildsStreaks() {
        val init = TriPeaksEngine.initialState(Random(23))
        assertEquals(28, init.cardsRemaining)
        assertEquals(23, init.stock.size)

        // Place Ace and Queen on base row with King active -> Ace wraps to King, then Queen? No: K -> A -> 2
        val slots = MutableList(28) { TriPeaksSlot(null, true) }
        slots[18] = TriPeaksSlot(PlayingCard(Suit.HEARTS, Rank.ACE), faceUp = true)
        slots[19] = TriPeaksSlot(PlayingCard(Suit.CLUBS, Rank.TWO), faceUp = true)
        val seeded = TriPeaksState(
            slots = slots,
            stock = listOf(PlayingCard(Suit.SPADES, Rank.FIVE)),
            activeCard = PlayingCard(Suit.DIAMONDS, Rank.KING)
        )
        assertTrue(TriPeaksEngine.isPlayable(seeded, 18))
        val (hinted, msg) = TriPeaksEngine.computeHint(seeded)
        assertTrue("A_HEARTS" in hinted.hintCardIds)
        assertTrue(msg.contains("streak") || msg.contains("A♥"))

        val s1 = TriPeaksEngine.tapSlot(seeded, 18)
        assertTrue(s1.sweptCard)
        assertEquals(1, s1.state.streak)

        val s2 = TriPeaksEngine.tapSlot(s1.state, 19)
        assertEquals(2, s2.state.streak)
        assertEquals(GameOutcome.WON, s2.state.outcome)
    }

    @Test
    fun yukonDealsAll52CardsAndLiftsArbitraryFaceUpGroups() {
        val init = YukonEngine.initialState(Random(55))
        assertEquals(52, init.tableau.sumOf { it.size })
        assertEquals(1, init.tableau[0].size)
        assertEquals(11, init.tableau[6].size)

        // Non-sequential group [7♠, K♦, 2♣] lifted together onto 8♥!
        val seeded = YukonState(
            foundations = List(4) { emptyList() },
            tableau = listOf(
                listOf(
                    TableauCard(PlayingCard(Suit.CLUBS, Rank.THREE), faceUp = false),
                    TableauCard(PlayingCard(Suit.SPADES, Rank.SEVEN), faceUp = true),
                    TableauCard(PlayingCard(Suit.DIAMONDS, Rank.KING), faceUp = true),
                    TableauCard(PlayingCard(Suit.CLUBS, Rank.TWO), faceUp = true)
                ),
                listOf(TableauCard(PlayingCard(Suit.HEARTS, Rank.EIGHT), faceUp = true)),
                emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
            )
        )
        val sel = YukonEngine.tapTableau(seeded, 0, 1).state
        val moved = YukonEngine.tapTableau(sel, 1, 0)
        assertTrue(moved.moved)
        assertTrue(moved.revealedHidden)
        assertTrue(moved.state.tableau[0].single().faceUp)
        assertEquals(4, moved.state.tableau[1].size)
    }

    @Test
    fun acesUpDiscardsLowerMatchingSuitsAndDetectsFourAcesWin() {
        val init = AcesUpEngine.initialState(Random(11))
        assertEquals(48, init.stock.size)
        assertEquals(4, init.piles.sumOf { it.size })

        val seeded = AcesUpState(
            stock = emptyList(),
            piles = listOf(
                listOf(PlayingCard(Suit.SPADES, Rank.ACE)),
                listOf(PlayingCard(Suit.HEARTS, Rank.ACE), PlayingCard(Suit.SPADES, Rank.KING)),
                listOf(PlayingCard(Suit.CLUBS, Rank.ACE)),
                listOf(PlayingCard(Suit.DIAMONDS, Rank.ACE))
            ),
            discardedCount = 47
        )
        assertTrue(AcesUpEngine.isTopDiscardable(seeded.piles, 1))
        assertFalse(AcesUpEngine.isTopDiscardable(seeded.piles, 0))

        val (hinted, _) = AcesUpEngine.computeHint(seeded)
        assertEquals(1, hinted.hintPileIndex)

        val step = AcesUpEngine.tapPile(seeded, 1)
        assertTrue(step.discarded)
        assertEquals(GameOutcome.WON, step.state.outcome)
    }

    @Test
    fun freeCellShufflingCardsBackAndForthEarnsNothing() {
        var s = FreeCellState(
            freeCells = List(4) { null },
            foundations = List(4) { emptyList() },
            tableau = listOf(
                listOf(PlayingCard(Suit.DIAMONDS, Rank.NINE)),
                listOf(PlayingCard(Suit.CLUBS, Rank.EIGHT))
            ) + List(6) { emptyList() }
        )
        repeat(10) {
            s = FreeCellEngine.tapTableau(s, 1).state
            s = FreeCellEngine.tapTableau(s, 0).state
            s = FreeCellEngine.tapTableau(s, 0).state
            s = FreeCellEngine.tapTableau(s, 1).state
        }
        assertEquals(0, s.score)
    }

    @Test
    fun freeCellFollowingHintsNeverRevisitsAPosition() {
        for (seed in 0 until 40) {
            var s = FreeCellEngine.initialState(Random(seed))
            val seen = HashSet<Any>()
            for (step in 0 until 300) {
                if (s.outcome != GameOutcome.ONGOING) break
                assertTrue("seed $seed looped", seen.add(Triple(s.freeCells, s.foundations, s.tableau)))
                val (h, _) = FreeCellEngine.computeHint(s)
                val id = h.hintCardIds.firstOrNull() ?: break
                val col = s.tableau.indexOfFirst { c -> c.any { it.id == id } }
                val cell = s.freeCells.indexOfFirst { it?.id == id }
                var st = if (col >= 0) FreeCellEngine.tapTableau(s, col, s.tableau[col].indexOfFirst { it.id == id }).state
                else FreeCellEngine.tapFreeCell(s, cell).state
                st = when {
                    h.hintTargetFoundation != null -> FreeCellEngine.tapFoundation(st, h.hintTargetFoundation!!).state
                    h.hintTargetCell != null -> FreeCellEngine.tapFreeCell(st, h.hintTargetCell!!).state
                    else -> FreeCellEngine.tapTableau(st, h.hintTargetCol!!).state
                }
                s = st
            }
        }
    }

    @Test
    fun klondikeDeclaresADeadDealStuck() {
        // Only move left would be cycling a Stock that holds nothing playable
        val k = KlondikeState(
            stock = listOf(PlayingCard(Suit.HEARTS, Rank.FIVE)),
            waste = emptyList(),
            foundations = List(4) { emptyList() },
            tableau = listOf(
                listOf(TableauCard(PlayingCard(Suit.SPADES, Rank.ACE), false), TableauCard(PlayingCard(Suit.CLUBS, Rank.TWO))),
                listOf(TableauCard(PlayingCard(Suit.DIAMONDS, Rank.NINE)))
            ) + listOf(
                PlayingCard(Suit.SPADES, Rank.KING),
                PlayingCard(Suit.CLUBS, Rank.KING),
                PlayingCard(Suit.HEARTS, Rank.KING),
                PlayingCard(Suit.DIAMONDS, Rank.KING),
                PlayingCard(Suit.SPADES, Rank.QUEEN)
            ).map { listOf(TableauCard(it)) }
        )
        val step = KlondikeEngine.tapStock(k)
        assertEquals(GameOutcome.STUCK, step.state.outcome)
    }

    @Test
    fun acesUpOpenPileFirstThenCardMovesEvenADiscardableCard() {
        val s = AcesUpState(
            stock = emptyList(),
            piles = listOf(
                listOf(PlayingCard(Suit.SPADES, Rank.TWO), PlayingCard(Suit.HEARTS, Rank.FIVE)),
                listOf(PlayingCard(Suit.HEARTS, Rank.KING)),
                emptyList(),
                listOf(PlayingCard(Suit.CLUBS, Rank.ACE))
            )
        )
        val picked = AcesUpEngine.tapPile(s, 2).state
        val moved = AcesUpEngine.tapPile(picked, 0)
        assertTrue(moved.movedToEmpty)
        assertEquals(listOf(PlayingCard(Suit.HEARTS, Rank.FIVE)), moved.state.piles[2])
    }

    @Test
    fun freeCellSendsFreeAcesHomeAutomatically() {
        repeat(30) { seed ->
            val s = FreeCellEngine.initialState(Random(seed))
            assertTrue(s.freeCells.none { it?.rank == Rank.ACE })
            assertTrue(s.tableau.none { it.lastOrNull()?.rank == Rank.ACE })
            assertEquals(52, s.freeCells.count { it != null } + s.foundations.sumOf { it.size } + s.tableau.sumOf { it.size })
        }
    }

    @Test
    fun klondikeFollowingHintsNeverGoesRoundInCircles() {
        for (seed in 0 until 25) {
            var k = KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(seed))
            val seen = HashSet<Any>()
            for (step in 0 until 1500) {
                if (k.outcome != GameOutcome.ONGOING) break
                assertTrue(
                    "seed $seed repeated a position",
                    seen.add(listOf(k.stock, k.waste, k.foundations, k.tableau, k.foundationHighWater))
                )
                val (h, msg) = KlondikeEngine.computeHint(k)
                if (h.outcome == GameOutcome.STUCK || msg.startsWith("I can't see")) break
                if (h.hintStock) {
                    k = KlondikeEngine.tapStock(k).state
                    continue
                }
                val id = h.hintCardIds.first()
                var st = when {
                    k.waste.lastOrNull()?.id == id -> KlondikeEngine.tapWaste(k).state
                    k.foundations.any { it.lastOrNull()?.id == id } ->
                        KlondikeEngine.tapFoundation(k, k.foundations.indexOfFirst { it.lastOrNull()?.id == id }).state
                    else -> {
                        val col = k.tableau.indexOfFirst { c -> c.any { it.card.id == id } }
                        KlondikeEngine.tapTableauColumn(k, col, k.tableau[col].indexOfFirst { it.card.id == id }).state
                    }
                }
                st = if (h.hintTargetFoundation != null) KlondikeEngine.tapFoundation(st, h.hintTargetFoundation!!).state
                else KlondikeEngine.tapTableauColumn(st, h.hintTargetCol!!).state
                assertTrue("seed $seed: hint couldn't be played: $msg", st.moves > k.moves)
                k = st
            }
        }
    }

    @Test
    fun klondikeSendsFreeAcesHomeAutomatically() {
        repeat(40) { seed ->
            var k = KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(seed))
            // The deal never leaves an Ace face-up on a column, and costs no moves or points
            assertTrue(k.tableau.none { c -> c.lastOrNull()?.let { it.faceUp && it.card.rank == Rank.ACE } == true })
            assertEquals(0, k.moves)
            assertEquals(0, k.score)
            // Drawing through the whole Stock never leaves an Ace on top of the Waste
            repeat(30) {
                k = KlondikeEngine.tapStock(k).state
                assertTrue("seed $seed", k.waste.lastOrNull()?.rank != Rank.ACE)
            }
        }
    }

    @Test
    fun klondikeBlocksFoundationPullByDefaultAndAllowsWhenEnabled() {
        val defaultDeal = KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(7))
        assertFalse(defaultDeal.allowFoundationPull)

        val baseState = KlondikeState(
            stock = emptyList(),
            waste = emptyList(),
            foundations = listOf(
                listOf(PlayingCard(Suit.SPADES, Rank.ACE), PlayingCard(Suit.SPADES, Rank.TWO)),
                emptyList(),
                emptyList(),
                emptyList()
            ),
            tableau = listOf(
                listOf(TableauCard(PlayingCard(Suit.HEARTS, Rank.THREE), faceUp = true)),
                emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
            )
        )

        // Default (allowFoundationPull = false): tapping foundation does not select or move card
        val blockedTap = KlondikeEngine.tapFoundation(baseState, 0)
        assertNull(blockedTap.state.selected)
        assertEquals(2, blockedTap.state.foundations[0].size)

        // Opt-in (allowFoundationPull = true): foundation card can be pulled back onto tableau
        val enabledState = baseState.copy(allowFoundationPull = true)
        val selected = KlondikeEngine.tapFoundation(enabledState, 0).state
        assertEquals(KlondikeSelection.Foundation(0), selected.selected)

        val pulled = KlondikeEngine.tapTableauColumn(selected, 0)
        assertTrue(pulled.moved)
        assertEquals(1, pulled.state.foundations[0].size)
        assertEquals(PlayingCard(Suit.SPADES, Rank.TWO), pulled.state.tableau[0].last().card)
    }

    @Test
    fun klondikeHintsAndStuckRespectAllowFoundationPull() {
        // Pulling 3♠ from Foundation onto 4♥ lets 2♥ move onto 3♠ and uncover the hidden 7♣.
        val trappedUnlessPull = KlondikeState(
            stock = emptyList(),
            waste = emptyList(),
            foundations = listOf(
                listOf(
                    PlayingCard(Suit.SPADES, Rank.ACE),
                    PlayingCard(Suit.SPADES, Rank.TWO),
                    PlayingCard(Suit.SPADES, Rank.THREE)
                ),
                emptyList(),
                emptyList(),
                emptyList()
            ),
            tableau = listOf(
                listOf(TableauCard(PlayingCard(Suit.HEARTS, Rank.FOUR), faceUp = true)),
                listOf(
                    TableauCard(PlayingCard(Suit.CLUBS, Rank.SEVEN), faceUp = false),
                    TableauCard(PlayingCard(Suit.HEARTS, Rank.TWO), faceUp = true)
                ),
                listOf(TableauCard(PlayingCard(Suit.CLUBS, Rank.KING), faceUp = true)),
                listOf(TableauCard(PlayingCard(Suit.SPADES, Rank.KING), faceUp = true)),
                listOf(TableauCard(PlayingCard(Suit.HEARTS, Rank.KING), faceUp = true)),
                listOf(TableauCard(PlayingCard(Suit.DIAMONDS, Rank.KING), faceUp = true)),
                listOf(TableauCard(PlayingCard(Suit.DIAMONDS, Rank.TEN), faceUp = true))
            ),
            allowFoundationPull = false
        )

        // When foundation pulls are disabled, computeHint declares the deal stuck
        val (blockedHint, _) = KlondikeEngine.computeHint(trappedUnlessPull)
        assertEquals(GameOutcome.STUCK, blockedHint.outcome)

        // When foundation pulls are enabled, the hint suggests bringing 3♠ back down
        val pullEnabled = trappedUnlessPull.copy(allowFoundationPull = true)
        val (hinted, msg) = KlondikeEngine.computeHint(pullEnabled)
        assertEquals(GameOutcome.ONGOING, hinted.outcome)
        assertTrue("Expected foundation pull hint, got: $msg", msg.contains("3♠") && msg.contains("Foundation"))
    }
}
