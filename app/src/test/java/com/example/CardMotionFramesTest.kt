package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.engine.KlondikeEngine
import com.example.model.KlondikeDrawMode
import com.example.ui.cards.KlondikeTableView
import com.example.ui.cards.LocalCardMotion
import com.example.ui.cards.rememberCardMotionController
import com.example.ui.theme.ParlorClassicsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/**
 * Renders the Klondike table and saves frames during the deal, a draw and a move, so the card
 * animations can be checked by eye. Frames go to build/card-motion-frames.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h820dp-xhdpi")
class CardMotionFramesTest {

    @get:Rule
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val outDir = File("build/card-motion-frames").apply { mkdirs() }

    private fun capture(name: String) {
        rule.waitForIdle()
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { root.draw(android.graphics.Canvas(bmp)) }
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun klondikeDealDrawAndMove() {
        rule.mainClock.autoAdvance = false
        var state by mutableStateOf(KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(11)))
        var serial by mutableIntStateOf(1)

        rule.setContent {
            ParlorClassicsTheme {
                val motion = rememberCardMotionController()
                remember(serial) {
                    val tab = state.tableau
                    val order = buildList {
                        for (row in 0 until 7) for (col in tab.indices) tab[col].getOrNull(row)?.let { add(it.card.id) }
                    }
                    motion.beginDeal(order)
                }
                CompositionLocalProvider(LocalCardMotion provides motion) {
                    Box(Modifier.padding(4.dp)) {
                        KlondikeTableView(
                            state = state,
                            fourColorDeck = false,
                            availableTableHeight = 760.dp,
                            onTapStock = {},
                            onTapWaste = {},
                            onTapFoundation = {},
                            onTapTableau = { _, _ -> }
                        )
                    }
                }
            }
        }

        // The deal
        for (t in 0..1400 step 40) {
            capture("deal_%04d".format(t))
            rule.mainClock.advanceTimeBy(40)
        }
        rule.mainClock.advanceTimeBy(1000)
        capture("deal_done")

        // Draw from the Stock
        state = KlondikeEngine.tapStock(state).state
        rule.mainClock.advanceTimeByFrame()
        for (t in 0..400 step 40) {
            capture("draw_%04d".format(t))
            rule.mainClock.advanceTimeBy(40)
        }
        rule.mainClock.advanceTimeBy(600)

        // Follow the hint for one tableau move (flies between columns, may flip a card)
        repeat(30) {
            val (hinted, _) = KlondikeEngine.computeHint(state)
            if (hinted.hintStock || hinted.hintCardIds.isEmpty()) {
                state = KlondikeEngine.tapStock(state).state
                rule.mainClock.advanceTimeBy(600)
                return@repeat
            }
            val id = hinted.hintCardIds.first()
            var next = if (state.waste.lastOrNull()?.id == id) KlondikeEngine.tapWaste(state).state else {
                val col = state.tableau.indexOfFirst { c -> c.any { it.card.id == id } }
                KlondikeEngine.tapTableauColumn(state, col, state.tableau[col].indexOfFirst { it.card.id == id }).state
            }
            next = if (hinted.hintTargetFoundation != null) KlondikeEngine.tapFoundation(next, hinted.hintTargetFoundation!!).state
            else KlondikeEngine.tapTableauColumn(next, hinted.hintTargetCol!!).state
            state = next
            rule.mainClock.advanceTimeByFrame()
            for (t in 0..400 step 40) {
                capture("move_%04d".format(t))
                rule.mainClock.advanceTimeBy(40)
            }
            return
        }
    }

    /** Renders a fresh deal of another game and saves a few frames from it. */
    private fun dealFrames(
        name: String,
        order: List<String>,
        table: @androidx.compose.runtime.Composable () -> Unit,
        afterDeal: (() -> Unit)? = null
    ) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ParlorClassicsTheme {
                val motion = rememberCardMotionController()
                remember { motion.beginDeal(order) }
                CompositionLocalProvider(LocalCardMotion provides motion) {
                    Box(Modifier.padding(4.dp)) { table() }
                }
            }
        }
        for (t in listOf(0, 300, 700, 1200)) {
            rule.mainClock.advanceTimeBy(if (t == 0) 16 else if (t == 300) 284 else if (t == 700) 400 else 500)
            capture("${name}_deal_%04d".format(t))
        }
        rule.mainClock.advanceTimeBy(1500)
        capture("${name}_deal_done")
        if (afterDeal != null) {
            afterDeal()
            rule.mainClock.advanceTimeByFrame()
            for (t in 0..240 step 120) {
                capture("${name}_after_%04d".format(t))
                rule.mainClock.advanceTimeBy(120)
            }
        }
    }

    @Test
    fun freeCellDeal() {
        val st = com.example.engine.FreeCellEngine.initialState(Random(4))
        val order = buildList {
            for (row in 0 until 7) for (col in 0 until 8) st.tableau[col].getOrNull(row)?.let { add(it.id) }
        }
        dealFrames("freecell", order, {
            com.example.ui.cards.FreeCellTableView(st, false, 760.dp, {}, {}, { _, _ -> })
        })
    }

    @Test
    fun acesUpDealAndDealFour() {
        var st by mutableStateOf(com.example.engine.AcesUpEngine.initialState(Random(4)))
        dealFrames("acesup", st.piles.flatten().map { it.id }, {
            com.example.ui.cards.AcesUpTableView(st, false, 760.dp, {}, {})
        }) { st = com.example.engine.AcesUpEngine.dealFour(st).state }
    }

    @Test
    fun triPeaksDealAndPlay() {
        var st by mutableStateOf(com.example.engine.TriPeaksEngine.initialState(Random(4)))
        dealFrames("tripeaks", st.slots.mapNotNull { it.card?.id } + st.activeCard.id, {
            com.example.ui.cards.TriPeaksTableView(st, false, 760.dp, {}, {})
        }) {
            val playable = (0 until 28).firstOrNull { com.example.engine.TriPeaksEngine.isPlayable(st, it) }
            st = if (playable != null) com.example.engine.TriPeaksEngine.tapSlot(st, playable).state
            else com.example.engine.TriPeaksEngine.tapStock(st).state
        }
    }

    @Test
    fun klondikeAceToFoundation() {
        // A deal where an Ace went home at the deal and its 2 sits face-up on a column
        fun twoOnTop(k: com.example.engine.KlondikeState): Int = k.tableau.indices.firstOrNull { c ->
            val top = k.tableau[c].lastOrNull() ?: return@firstOrNull false
            top.card.rank == com.example.engine.Rank.TWO && k.foundations.any { f -> f.lastOrNull()?.suit == top.card.suit }
        } ?: -1
        val seed = (0 until 3000).first { twoOnTop(KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(it))) >= 0 }
        var st by mutableStateOf(KlondikeEngine.initialState(KlondikeDrawMode.DRAW_ONE, Random(seed)))
        val col = twoOnTop(st)
        val fIdx = st.foundations.indexOfFirst { f -> f.lastOrNull()?.suit == st.tableau[col].last().card.suit }
        dealFrames("ace", emptyList(), {
            KlondikeTableView(st, false, 760.dp, {}, {}, {}, { _, _ -> })
        }) {
            val selected = KlondikeEngine.tapTableauColumn(st, col, st.tableau[col].lastIndex).state
            st = KlondikeEngine.tapFoundation(selected, fIdx).state
        }
    }

    @Test
    fun klondikeWasteToStockRecycle() {
        var st by mutableStateOf(KlondikeEngine.initialState(KlondikeDrawMode.DRAW_THREE, Random(11)))
        // Drain stock into waste so the next tapStock triggers a recycle
        while (st.stock.isNotEmpty()) {
            st = KlondikeEngine.tapStock(st).state
        }
        dealFrames("recycle", emptyList(), {
            KlondikeTableView(st, false, 760.dp, {}, {}, {}, { _, _ -> })
        }) {
            st = KlondikeEngine.tapStock(st).state
        }
    }

    @Test
    fun pyramidDealThenTap() {
        var st by mutableStateOf(com.example.engine.PyramidEngine.initialState(Random(4)))
        dealFrames("pyramid", st.pyramid.mapNotNull { it?.id } + st.waste.map { it.id }, {
            com.example.ui.cards.PyramidTableView(st, false, 760.dp, {}, {}, {})
        }) {
            st = com.example.engine.PyramidEngine.tapStock(st).state
        }
    }

    @Test
    fun lobbyScreen() {
        val tallies = mapOf(
            com.example.model.CardGameType.KLONDIKE to com.example.model.SessionTally(wins = 0, deals = 2)
        )
        rule.setContent {
            ParlorClassicsTheme {
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    com.example.ui.screens.ParlorCabinetScreen(
                        uiState = com.example.viewmodel.ParlorUiState(sessionTallies = tallies),
                        onPlayGame = {},
                        onOpenCompanions = {},
                        onSelectCompanion = {}
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(500)
        capture("lobby")
    }

    @Test
    fun gameThumbnails() {
        rule.setContent {
            ParlorClassicsTheme {
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Column(Modifier.padding(8.dp)) {
                        com.example.model.CardGameType.entries.chunked(2).forEach { pair ->
                            androidx.compose.foundation.layout.Row {
                                pair.forEach { game ->
                                    Box(Modifier.padding(6.dp).androidx_size()) {
                                        com.example.ui.components.GameCabinetCard(game = game, tally = null, onPlay = {})
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(300)
        capture("thumbnails")
    }
}

private fun Modifier.androidx_size(): Modifier = this.then(Modifier.width(178.dp))
