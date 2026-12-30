package com.example.ui.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.engine.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// 1. KLONDIKE SOLITAIRE TABLE — Tailored 7-Lane Adaptive Cascade Table
// ============================================================================

private const val KLONDIKE_RECYCLE_STAGGER_MS = 38f
private const val KLONDIKE_RECYCLE_FLIGHT_MS = 220f
private const val KLONDIKE_RECYCLE_MAX_FLIGHTS = 8

private data class KlondikeRecycleFlight(
    val card: PlayingCard,
    val fanIndex: Int,
    val isInitialVisible: Boolean,
    val startMs: Float,
    val durationMs: Float
) {
    val endMs: Float get() = startMs + durationMs
}

private data class KlondikeRecycleAnim(
    val id: Int,
    val flights: List<KlondikeRecycleFlight>,
    val totalCards: Int
) {
    val totalDurationMs: Float get() = flights.maxOfOrNull { it.endMs } ?: 0f
}

@Composable
fun KlondikeTableView(
    state: KlondikeState,
    fourColorDeck: Boolean,
    availableTableHeight: Dp,
    onTapStock: () -> Unit,
    onTapWaste: () -> Unit,
    onTapFoundation: (Int) -> Unit,
    onTapTableau: (col: Int, cardIndex: Int?) -> Unit
) {
    FeltTableFrame(minHeight = availableTableHeight) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tableWidth = maxWidth
            val innerHeight = (availableTableHeight - 30.dp).coerceAtLeast(320.dp)
            val colGap = 4.dp
            val cardW = ((tableWidth - colGap * 6) / 7f).coerceIn(38.dp, 68.dp)
            val cardH = cardW * 1.44f

            // Reserve header (stock/waste/foundations), brass rail, and bottom draw-mode footer
            val tableauZoneHeight = (innerHeight - cardH - 96.dp).coerceAtLeast(210.dp)

            // Adaptive vertical cascade spacing tailored to Klondike's mixed face-down/face-up stacks
            val idealFaceDown = (cardH * 0.16f).coerceIn(10.dp, 15.dp)
            val idealFaceUp = (cardH * 0.37f).coerceIn(23.dp, 34.dp)

            val tallestIdealStack = state.tableau.maxOfOrNull { col ->
                if (col.isEmpty()) 0.dp
                else {
                    var h = 0.dp
                    for (i in 0 until col.lastIndex) {
                        h += if (col[i].faceUp) idealFaceUp else idealFaceDown
                    }
                    h + cardH + 6.dp
                }
            } ?: cardH

            val stepScale = if (tallestIdealStack > tableauZoneHeight && tallestIdealStack > cardH + 8.dp) {
                ((tableauZoneHeight - cardH - 8.dp) / (tallestIdealStack - cardH - 6.dp)).coerceIn(0.60f, 1f)
            } else {
                1f
            }
            val faceDownStep = (idealFaceDown * stepScale).coerceIn(8.dp, 15.dp)
            val faceUpStep = (idealFaceUp * stepScale).coerceIn(19.dp, 34.dp)
            val hiddenCardsCount = state.tableau.sumOf { col -> col.count { !it.faceUp } }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: Stock + Waste (left) | 4 Suit Foundations (right)
                Row(
                    modifier = Modifier.fillMaxWidth().cardLayer("klondike_top"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    CardLayer("klondike_top") {
                    val visibleWaste = if (state.drawMode.count == 3) state.waste.takeLast(3) else state.waste.takeLast(1)
                    val fanStep = (cardW * 0.28f).coerceAtMost(14.dp)
                    val maxFanSlots = if (state.drawMode.count == 3) 3 else 1
                    val boxW = cardW + fanStep * (maxFanSlots - 1)

                    // Mark buried Waste cards so uncovering them in Draw 3 sits calmly without flying backwards
                    val buriedWasteIds = if (state.waste.size > visibleWaste.size) {
                        state.waste.dropLast(visibleWaste.size).map { it.id }
                    } else {
                        emptyList()
                    }
                    LocalCardMotion.current?.markBuried(buriedWasteIds)

                    // Keep the previous Waste fan visible underneath while newly drawn cards fly over from Stock,
                    // and capture Waste-to-Stock recycles so cards visibly flip and cascade back onto Stock.
                    var previousWasteFan by remember(state.drawMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
                    var lastWasteSnapshot by remember(state.drawMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
                    var lastWasteFull by remember(state.drawMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
                    var lastWasteSize by remember(state.drawMode) { mutableIntStateOf(0) }
                    var lastStockSize by remember(state.drawMode) { mutableIntStateOf(state.stock.size) }
                    var recycleSerial by remember(state.drawMode) { mutableIntStateOf(0) }
                    var activeRecycle by remember(state.drawMode) { mutableStateOf<KlondikeRecycleAnim?>(null) }

                    if (visibleWaste != lastWasteSnapshot || state.waste.size != lastWasteSize || state.stock.size != lastStockSize) {
                        val isRecycle = lastStockSize == 0 &&
                            lastWasteFull.isNotEmpty() &&
                            state.waste.isEmpty() &&
                            state.moves > 0 &&
                            state.stock == lastWasteFull

                        if (isRecycle) {
                            val totalCards = lastWasteFull.size
                            val topFan = lastWasteSnapshot
                            val flights = buildList {
                                // Lift the visible top fan cards from right to left first
                                for (fanIdx in topFan.lastIndex downTo 0) {
                                    val launchIdx = size
                                    add(
                                        KlondikeRecycleFlight(
                                            card = topFan[fanIdx],
                                            fanIndex = fanIdx,
                                            isInitialVisible = true,
                                            startMs = launchIdx * KLONDIKE_RECYCLE_STAGGER_MS,
                                            durationMs = KLONDIKE_RECYCLE_FLIGHT_MS
                                        )
                                    )
                                }
                                // Then cascade representative buried waste cards underneath back onto Stock
                                val remainingCount = (totalCards - topFan.size).coerceAtLeast(0)
                                val extraFlights = minOf(remainingCount, KLONDIKE_RECYCLE_MAX_FLIGHTS - size).coerceAtLeast(0)
                                if (extraFlights > 0) {
                                    val buriedPool = lastWasteFull.dropLast(topFan.size)
                                    for (i in 0 until extraFlights) {
                                        val poolIdx = ((buriedPool.lastIndex) - (i * buriedPool.size / extraFlights))
                                            .coerceIn(0, buriedPool.lastIndex)
                                        val launchIdx = size
                                        add(
                                            KlondikeRecycleFlight(
                                                card = buriedPool[poolIdx],
                                                fanIndex = 0,
                                                isInitialVisible = false,
                                                startMs = launchIdx * KLONDIKE_RECYCLE_STAGGER_MS,
                                                durationMs = KLONDIKE_RECYCLE_FLIGHT_MS
                                            )
                                        )
                                    }
                                }
                            }
                            recycleSerial += 1
                            activeRecycle = KlondikeRecycleAnim(
                                id = recycleSerial,
                                flights = flights,
                                totalCards = totalCards
                            )
                        } else if (state.waste.isNotEmpty() || state.moves == 0) {
                            activeRecycle = null
                        }

                        previousWasteFan = if (visibleWaste.isNotEmpty() && state.waste.size > lastWasteSize) {
                            lastWasteSnapshot
                        } else {
                            emptyList()
                        }
                        lastWasteSnapshot = visibleWaste
                        lastWasteFull = state.waste
                        lastWasteSize = state.waste.size
                        lastStockSize = state.stock.size
                    }

                    val recycleElapsedMs = remember(state.drawMode) { Animatable(0f) }
                    LaunchedEffect(activeRecycle?.id) {
                        val anim = activeRecycle ?: return@LaunchedEffect
                        recycleElapsedMs.snapTo(0f)
                        recycleElapsedMs.animateTo(
                            targetValue = anim.totalDurationMs,
                            animationSpec = tween(
                                durationMillis = anim.totalDurationMs.roundToInt().coerceAtLeast(1),
                                easing = LinearEasing
                            )
                        )
                        if (activeRecycle?.id == anim.id) {
                            activeRecycle = null
                        }
                    }

                    val runningRecycle = activeRecycle
                    val displayedStockCount = if (runningRecycle != null) {
                        val elapsed = recycleElapsedMs.value
                        val landed = runningRecycle.flights.count { elapsed >= it.endMs }
                        ((landed.toFloat() / runningRecycle.flights.size) * runningRecycle.totalCards)
                            .roundToInt()
                            .coerceIn(0, state.stock.size)
                    } else {
                        state.stock.size
                    }

                    Box {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            CardDeckPile(
                                count = displayedStockCount,
                                label = if (state.stock.isEmpty() && state.waste.isNotEmpty()) "Recycle" else "Stock",
                                width = cardW,
                                height = cardH,
                                emptyText = if (state.waste.isNotEmpty() || runningRecycle != null) "↺" else "—",
                                isHinted = state.hintStock,
                                tag = "klondike_stock",
                                stockIds = state.stock.map { it.id },
                                onClick = onTapStock
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(boxW.coerceAtLeast(cardW))
                                        .height(cardH + 6.dp)
                                        .testTag("klondike_waste"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (visibleWaste.isEmpty()) {
                                        EmptyCardSlot(width = cardW, height = cardH, label = "")
                                    } else {
                                        // Static backing fan so neither Draw 1 nor Draw 3 flashes empty felt mid-draw
                                        val visibleIds = visibleWaste.mapTo(HashSet()) { it.id }
                                        previousWasteFan.forEachIndexed { idx, under ->
                                            if (under.id !in visibleIds) {
                                                PlayingCardView(
                                                    card = under,
                                                    fourColorDeck = fourColorDeck,
                                                    width = cardW,
                                                    height = cardH,
                                                    dimWhenUnplayable = false,
                                                    animateMoves = false,
                                                    modifier = Modifier.offset(x = fanStep * idx)
                                                )
                                            }
                                        }
                                        visibleWaste.forEachIndexed { idx, card ->
                                            key(card.id) {
                                                val isTop = idx == visibleWaste.lastIndex
                                                val fanOffsetX by animateDpAsState(
                                                    targetValue = fanStep * idx,
                                                    animationSpec = tween(durationMillis = 160),
                                                    label = "waste_fan_x"
                                                )
                                                PlayingCardView(
                                                    card = card,
                                                    fourColorDeck = fourColorDeck,
                                                    width = cardW,
                                                    height = cardH,
                                                    isPlayable = isTop,
                                                    dimWhenUnplayable = false,
                                                    isSelected = isTop && state.selected == KlondikeSelection.Waste,
                                                    isHinted = isTop && card.id in state.hintCardIds,
                                                    modifier = Modifier.offset(x = fanOffsetX),
                                                    onClick = if (isTop) onTapWaste else null
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Waste",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmSand
                                )
                            }
                        }

                        // Animated overlay showing Waste cards lifting, flipping face-down, and returning to Stock
                        if (runningRecycle != null) {
                            val elapsed = recycleElapsedMs.value
                            val density = LocalDensity.current
                            val stockX = with(density) { 2.dp.toPx() }
                            val baseY = with(density) { 3.dp.toPx() }
                            val wasteBaseX = with(density) { (cardW + 10.dp).toPx() }
                            val fanStepPx = with(density) { fanStep.toPx() }
                            val arcHeightPx = with(density) { 6.dp.toPx() }

                            // Keep one static buried card visible at the Waste base until the final buried card lifts off
                            val nextWaitingBuried = runningRecycle.flights.firstOrNull { !it.isInitialVisible && elapsed < it.startMs }
                            if (nextWaitingBuried != null) {
                                Box(
                                    modifier = Modifier
                                        .zIndex(5f)
                                        .graphicsLayer {
                                            translationX = wasteBaseX
                                            translationY = baseY
                                        }
                                ) {
                                    PlayingCardView(
                                        card = nextWaitingBuried.card,
                                        fourColorDeck = fourColorDeck,
                                        width = cardW,
                                        height = cardH,
                                        dimWhenUnplayable = false,
                                        animateMoves = false
                                    )
                                }
                            }

                            runningRecycle.flights.forEachIndexed { idx, flight ->
                                val isWaitingVisible = flight.isInitialVisible && elapsed < flight.startMs
                                val isFlying = elapsed >= flight.startMs && elapsed < flight.endMs
                                if (isWaitingVisible || isFlying) {
                                    val rawU = if (isFlying) {
                                        ((elapsed - flight.startMs) / flight.durationMs).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    val moveP = FastOutSlowInEasing.transform(rawU)
                                    val startX = wasteBaseX + fanStepPx * flight.fanIndex
                                    val curX = startX + (stockX - startX) * moveP
                                    val arcY = if (isFlying) -arcHeightPx * sin(PI * moveP).toFloat() else 0f
                                    val lift = if (isFlying) 1f + 0.06f * sin(PI * moveP).toFloat() else 1f
                                    val flipRaw = ((rawU - 0.12f) / 0.72f).coerceIn(0f, 1f)
                                    val flipAngle = if (isFlying) 180f * FastOutSlowInEasing.transform(flipRaw) else 0f
                                    val z = if (isFlying) 20f + idx * 0.1f else 10f + flight.fanIndex * 0.1f

                                    Box(
                                        modifier = Modifier
                                            .zIndex(z)
                                            .graphicsLayer {
                                                translationX = curX
                                                translationY = baseY + arcY
                                                scaleX = lift
                                                scaleY = lift
                                            }
                                            .graphicsLayer {
                                                rotationY = flipAngle
                                                cameraDistance = 12f * density.density
                                            }
                                    ) {
                                        if (flipAngle > 90f) {
                                            CardBackView(
                                                width = cardW,
                                                height = cardH
                                            )
                                        } else {
                                            PlayingCardView(
                                                card = flight.card,
                                                fourColorDeck = fourColorDeck,
                                                width = cardW,
                                                height = cardH,
                                                dimWhenUnplayable = false,
                                                animateMoves = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4 Foundations
                    Row(horizontalArrangement = Arrangement.spacedBy(colGap)) {
                        state.foundations.forEachIndexed { fIdx, pile ->
                            val top = pile.lastOrNull()
                            val isHintTarget = state.hintTargetFoundation == fIdx
                            val isSelected = state.selected == KlondikeSelection.Foundation(fIdx)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(cardH + 6.dp)
                                        .testTag("klondike_foundation_$fIdx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (top == null) {
                                        EmptyCardSlot(
                                            width = cardW,
                                            height = cardH,
                                            label = "A",
                                            isHinted = isHintTarget,
                                            onClick = { onTapFoundation(fIdx) }
                                        )
                                    } else {
                                        // The card beneath shows while a new top card flies in
                                        pile.getOrNull(pile.lastIndex - 1)?.let { under ->
                                            PlayingCardView(
                                                card = under,
                                                fourColorDeck = fourColorDeck,
                                                width = cardW,
                                                height = cardH,
                                                dimWhenUnplayable = false,
                                                animateMoves = false
                                            )
                                        }
                                        PlayingCardView(
                                            card = top,
                                            fourColorDeck = fourColorDeck,
                                            width = cardW,
                                            height = cardH,
                                            isSelected = isSelected,
                                            isHinted = isHintTarget || top.id in state.hintCardIds,
                                            onClick = { onTapFoundation(fIdx) }
                                        )
                                    }
                                }
                                Text(
                                    text = "${pile.size}/13",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHintTarget) HintGlow else WarmSand.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                    }
                }

                ParlorBrassDivider()

                // 7 Full-Height Velvet Tableau Lanes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tableauZoneHeight),
                    horizontalArrangement = Arrangement.spacedBy(colGap),
                    verticalAlignment = Alignment.Top
                ) {
                    state.tableau.forEachIndexed { colIdx, column ->
                        val isTargetHint = state.hintTargetCol == colIdx
                        val sel = state.selected
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = tableauZoneHeight)
                                .background(ParlorEspresso.copy(alpha = 0.16f), RoundedCornerShape(10.dp)) // no clip: cards fly in from outside the lane
                                .border(
                                    width = 0.8.dp,
                                    color = if (isTargetHint) HintGlow.copy(alpha = 0.55f) else BrassGold.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(top = 2.dp, bottom = 4.dp)
                                .cardLayer("klondike_col_$colIdx")
                                .testTag("klondike_col_$colIdx"),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CardLayer("klondike_col_$colIdx") {
                            if (column.isEmpty()) {
                                EmptyCardSlot(
                                    width = cardW,
                                    height = cardH,
                                    label = "K",
                                    isHinted = isTargetHint,
                                    onClick = { onTapTableau(colIdx, null) }
                                )
                            } else {
                                var yAcc = 0.dp
                                val offsets = column.mapIndexed { idx, tc ->
                                    val y = yAcc
                                    if (idx < column.lastIndex) {
                                        yAcc += if (tc.faceUp) faceUpStep else faceDownStep
                                    }
                                    y
                                }
                                val totalHeight = yAcc + cardH + 6.dp
                                Box(
                                    modifier = Modifier
                                        .width(cardW)
                                        .height(totalHeight)
                                ) {
                                    column.forEachIndexed { idx, tc ->
                                        val isInSelectedRun = sel is KlondikeSelection.Tableau &&
                                            sel.col == colIdx && idx >= sel.cardIndex
                                        val isCardHinted = tc.faceUp && (
                                            tc.card.id in state.hintCardIds ||
                                                (isTargetHint && idx == column.lastIndex)
                                            )
                                        if (tc.faceUp) {
                                            PlayingCardView(
                                                card = tc.card,
                                                fourColorDeck = fourColorDeck,
                                                width = cardW,
                                                height = cardH,
                                                isSelected = isInSelectedRun,
                                                isHinted = isCardHinted,
                                                modifier = Modifier.offset(y = offsets[idx]),
                                                onClick = { onTapTableau(colIdx, idx) }
                                            )
                                        } else {
                                            CardBackView(
                                                width = cardW,
                                                height = cardH,
                                                motionId = tc.card.id,
                                                modifier = Modifier.offset(y = offsets[idx])
                                            )
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                // Tailored Klondike Bottom Felt Strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ParlorEspresso.copy(alpha = 0.52f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.drawMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hidden: $hiddenCardsCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmIvory
                        )
                        Text(
                            text = "Stock ${state.stock.size} · Waste ${state.waste.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmSand
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. FREECELL SOLITAIRE TABLE — Tailored 8-Lane Open Board & Supermove Bar
// ============================================================================

@Composable
fun FreeCellTableView(
    state: FreeCellState,
    fourColorDeck: Boolean,
    availableTableHeight: Dp,
    onTapFreeCell: (Int) -> Unit,
    onTapFoundation: (Int) -> Unit,
    onTapTableau: (col: Int, cardIndex: Int?) -> Unit
) {
    FeltTableFrame(minHeight = availableTableHeight) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tableWidth = maxWidth
            val innerHeight = (availableTableHeight - 30.dp).coerceAtLeast(320.dp)
            val colGap = 3.dp
            val cardW = ((tableWidth - colGap * 7) / 8f).coerceIn(36.dp, 62.dp)
            val cardH = cardW * 1.44f

            // Reserve top Cells/Foundations bay, brass divider, and bottom Supermove Strategy bar
            val tableauZoneHeight = (innerHeight - cardH - 104.dp).coerceAtLeast(210.dp)
            val maxColumnSize = (state.tableau.maxOfOrNull { it.size } ?: 7).coerceAtLeast(1)

            // Generous open-face step tailored for 8 narrow all-face-up cascades
            val idealStep = (cardH * 0.40f).coerceIn(24.dp, 36.dp)
            val cardStep = if (maxColumnSize > 1) {
                ((tableauZoneHeight - cardH - 12.dp) / (maxColumnSize - 1)).coerceIn(19.dp, idealStep)
            } else {
                idealStep
            }
            val supermoveCapacity = FreeCellEngine.maxMovableCount(
                freeCells = state.freeCells,
                tableau = state.tableau,
                toEmptyColumn = false
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: 4 Free Cells (left) + 4 Foundations (right)
                Row(
                    modifier = Modifier.fillMaxWidth().cardLayer("freecell_top"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardLayer("freecell_top") {
                    // 4 Free Cells
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(colGap)) {
                            state.freeCells.forEachIndexed { idx, card ->
                                val isSel = state.selected == FreeCellSelection.Cell(idx)
                                val isHint = state.hintTargetCell == idx || (card != null && card.id in state.hintCardIds)
                                Box(modifier = Modifier.testTag("freecell_cell_$idx")) {
                                    if (card == null) {
                                        EmptyCardSlot(
                                            width = cardW,
                                            height = cardH,
                                            label = "◇",
                                            isHinted = isHint,
                                            onClick = { onTapFreeCell(idx) }
                                        )
                                    } else {
                                        PlayingCardView(
                                            card = card,
                                            fourColorDeck = fourColorDeck,
                                            width = cardW,
                                            height = cardH,
                                            isSelected = isSel,
                                            isHinted = isHint,
                                            onClick = { onTapFreeCell(idx) }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Free Cells (${state.emptyFreeCells} open)",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmSand
                        )
                    }

                    // 4 Foundations
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(colGap)) {
                            state.foundations.forEachIndexed { fIdx, pile ->
                                val top = pile.lastOrNull()
                                val isHint = state.hintTargetFoundation == fIdx
                                Box(modifier = Modifier.testTag("freecell_foundation_$fIdx")) {
                                    if (top == null) {
                                        EmptyCardSlot(
                                            width = cardW,
                                            height = cardH,
                                            label = "A",
                                            isHinted = isHint,
                                            onClick = { onTapFoundation(fIdx) }
                                        )
                                    } else {
                                        // The card beneath shows while a new top card flies in
                                        pile.getOrNull(pile.lastIndex - 1)?.let { under ->
                                            PlayingCardView(
                                                card = under,
                                                fourColorDeck = fourColorDeck,
                                                width = cardW,
                                                height = cardH,
                                                dimWhenUnplayable = false
                                            )
                                        }
                                        PlayingCardView(
                                            card = top,
                                            fourColorDeck = fourColorDeck,
                                            width = cardW,
                                            height = cardH,
                                            isHinted = isHint,
                                            onClick = { onTapFoundation(fIdx) }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Foundations (${state.foundationCount}/52)",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright
                        )
                    }
                    }
                }

                ParlorBrassDivider()

                // 8 Full-Height Open Tableau Lanes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tableauZoneHeight),
                    horizontalArrangement = Arrangement.spacedBy(colGap),
                    verticalAlignment = Alignment.Top
                ) {
                    state.tableau.forEachIndexed { colIdx, column ->
                        val isTargetHint = state.hintTargetCol == colIdx
                        val sel = state.selected
                        val laneAlpha = if (colIdx % 2 == 0) 0.20f else 0.12f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = tableauZoneHeight)
                                .background(ParlorEspresso.copy(alpha = laneAlpha), RoundedCornerShape(8.dp)) // no clip: cards fly in from outside the lane
                                .border(
                                    width = 0.7.dp,
                                    color = if (isTargetHint) HintGlow.copy(alpha = 0.55f) else BrassGold.copy(alpha = 0.11f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(top = 2.dp, bottom = 4.dp)
                                .cardLayer("freecell_col_$colIdx")
                                .testTag("freecell_col_$colIdx"),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CardLayer("freecell_col_$colIdx") {
                            if (column.isEmpty()) {
                                EmptyCardSlot(
                                    width = cardW,
                                    height = cardH,
                                    label = "",
                                    isHinted = isTargetHint,
                                    onClick = { onTapTableau(colIdx, null) }
                                )
                            } else {
                                val totalH = cardStep * (column.size - 1) + cardH + 6.dp
                                Box(
                                    modifier = Modifier
                                        .width(cardW)
                                        .height(totalH)
                                ) {
                                    column.forEachIndexed { idx, card ->
                                        val isInSelectedRun = sel is FreeCellSelection.Tableau &&
                                            sel.col == colIdx && idx >= sel.cardIndex
                                        val isHinted = card.id in state.hintCardIds ||
                                            (isTargetHint && idx == column.lastIndex)
                                        PlayingCardView(
                                            card = card,
                                            fourColorDeck = fourColorDeck,
                                            width = cardW,
                                            height = cardH,
                                            isSelected = isInSelectedRun,
                                            isHinted = isHinted,
                                            modifier = Modifier.offset(y = cardStep * idx),
                                            onClick = { onTapTableau(colIdx, idx) }
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                // Tailored FreeCell Supermove & Open-Capacity Strategy Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FreeCellStatChip(
                        label = "Supermove",
                        value = "Up to $supermoveCapacity",
                        accent = BrassGoldBright,
                        modifier = Modifier.weight(1.2f)
                    )
                    FreeCellStatChip(
                        label = "Free Cells",
                        value = "${state.emptyFreeCells} / 4",
                        accent = WarmIvory,
                        modifier = Modifier.weight(1f)
                    )
                    FreeCellStatChip(
                        label = "Open Lanes",
                        value = "${state.emptyColumns} / 8",
                        accent = EmeraldBaizeLight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeCellStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = ParlorEspresso.copy(alpha = 0.56f),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmSand.copy(alpha = 0.85f),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

// ============================================================================
// 3. PYRAMID SOLITAIRE TABLE — Expanded 7-Row Pyramid & Sum-to-13 Pairing Deck
// ============================================================================

@Composable
fun PyramidTableView(
    state: PyramidState,
    fourColorDeck: Boolean,
    availableTableHeight: Dp,
    onTapPyramidCard: (Int) -> Unit,
    onTapStock: () -> Unit,
    onTapWaste: () -> Unit
) {
    FeltTableFrame(minHeight = availableTableHeight) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tableWidth = maxWidth
            val innerHeight = (availableTableHeight - 30.dp).coerceAtLeast(320.dp)
            val hGap = 3.dp
            val cardW = ((tableWidth - hGap * 6) / 7f).coerceIn(39.dp, 64.dp)
            val cardH = cardW * 1.44f

            val trayW = (cardW * 1.24f).coerceIn(58.dp, 76.dp)
            val trayH = trayW * 1.42f

            // Allocate generous vertical budget to open up the 7 overlapping pyramid tiers
            val pairingBarAndGaps = 94.dp
            val pyramidBudget = (innerHeight - trayH - pairingBarAndGaps).coerceAtLeast(220.dp)
            val maxRowStep = (cardH * 0.62f).coerceAtLeast(30.dp)
            val rowStep = ((pyramidBudget - cardH - 6.dp) / 6f).coerceIn(25.dp, maxRowStep)
            val pyramidHeight = rowStep * 6 + cardH + 6.dp

            val selectedCard: PlayingCard? = when (val sel = state.selected) {
                is PyramidSlot.Pyramid -> state.pyramid.getOrNull(sel.index)
                PyramidSlot.Waste -> state.waste.lastOrNull()
                null -> null
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 7-Row Overlapping Pyramid with subtle golden pyramid frame on the felt
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pyramidHeight),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val apex = Offset(size.width / 2f, 6.dp.toPx())
                        val leftBase = Offset(6.dp.toPx(), size.height - 6.dp.toPx())
                        val rightBase = Offset(size.width - 6.dp.toPx(), size.height - 6.dp.toPx())
                        val triangle = Path().apply {
                            moveTo(apex.x, apex.y)
                            lineTo(rightBase.x, rightBase.y)
                            lineTo(leftBase.x, leftBase.y)
                            close()
                        }
                        drawPath(
                            path = triangle,
                            color = BrassGold.copy(alpha = 0.06f)
                        )
                        drawPath(
                            path = triangle,
                            color = BrassGold.copy(alpha = 0.22f),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    for (row in 0..6) {
                        val rowCount = row + 1
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = rowStep * row),
                            horizontalArrangement = Arrangement.spacedBy(hGap)
                        ) {
                            for (col in 0 until rowCount) {
                                val idx = PyramidEngine.indexOf(row, col)
                                val card = state.pyramid[idx]
                                if (card == null) {
                                    Spacer(Modifier.size(width = cardW, height = cardH))
                                } else {
                                    val exposed = PyramidEngine.isExposed(state.pyramid, idx)
                                    val isSel = state.selected == PyramidSlot.Pyramid(idx)
                                    val isHint = card.id in state.hintCardIds
                                    val isValidPairTarget = selectedCard != null &&
                                        exposed &&
                                        !isSel &&
                                        selectedCard.rank.pipValue + card.rank.pipValue == 13
                                    PlayingCardView(
                                        card = card,
                                        fourColorDeck = fourColorDeck,
                                        width = cardW,
                                        height = cardH,
                                        isPlayable = exposed,
                                        isSelected = isSel,
                                        isHinted = isHint,
                                        isHighlighted = (exposed && card.rank == Rank.KING) || isValidPairTarget,
                                        badgeColor = when {
                                            exposed && card.rank == Rank.KING -> LegalMoveGlow
                                            isValidPairTarget -> BrassGoldBright
                                            else -> null
                                        },
                                        badgeText = when {
                                            exposed && card.rank == Rank.KING -> "13"
                                            isValidPairTarget -> "+${selectedCard?.rank?.pipValue}=13"
                                            else -> null
                                        },
                                        onClick = { onTapPyramidCard(idx) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Tailored Lower Pairing Guide + Generous Stock/Waste Tray
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ParlorBrassDivider()

                    // Live Sum-to-13 Pairing Helper Strip
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (selectedCard != null) BrassGoldContainer.copy(alpha = 0.85f) else ParlorEspresso.copy(alpha = 0.54f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selectedCard != null) BrassGoldBright else BrassGold.copy(alpha = 0.30f)
                        )
                    ) {
                        val helperText = if (selectedCard != null) {
                            if (selectedCard.rank == Rank.KING) {
                                "Selected ${selectedCard.shortLabel} (13) — Tap again to clear solo"
                            } else {
                                val needed = 13 - selectedCard.rank.pipValue
                                val neededLabel = when (needed) {
                                    1 -> "Ace (1)"
                                    11 -> "Jack (11)"
                                    12 -> "Queen (12)"
                                    else -> "$needed"
                                }
                                "Selected ${selectedCard.shortLabel} — Pair with any $neededLabel to make 13"
                            }
                        } else {
                            "Pairs to 13:  K = 13  ·  Q+A  ·  J+2  ·  10+3  ·  9+4  ·  8+5  ·  7+6"
                        }
                        Text(
                            text = helperText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedCard != null) BrassGoldBright else WarmSand,
                            fontWeight = if (selectedCard != null) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    // Bottom Stock + Waste + Progress Plaque
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardDeckPile(
                            count = state.stock.size,
                            label = if (state.stock.isEmpty()) "Recycle (${state.recyclesLeft})" else "Stock",
                            width = trayW,
                            height = trayH,
                            emptyText = if (state.recyclesLeft > 0) "↺" else "Empty",
                            isHinted = state.hintStock,
                            enabled = state.stock.isNotEmpty() || (state.waste.isNotEmpty() && state.recyclesLeft > 0),
                            tag = "pyramid_stock",
                            stockIds = state.stock.map { it.id },
                            onClick = onTapStock
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val wasteTop = state.waste.lastOrNull()
                            val isWastePairMatch = wasteTop != null &&
                                selectedCard != null &&
                                state.selected != PyramidSlot.Waste &&
                                selectedCard.rank.pipValue + wasteTop.rank.pipValue == 13
                            Box(modifier = Modifier.testTag("pyramid_waste")) {
                                if (wasteTop == null) {
                                    EmptyCardSlot(width = trayW, height = trayH, label = "Waste")
                                } else {
                                    // The card beneath shows while a new one is drawn onto it
                                    state.waste.getOrNull(state.waste.lastIndex - 1)?.let { under ->
                                        PlayingCardView(
                                            card = under,
                                            fourColorDeck = fourColorDeck,
                                            width = trayW,
                                            height = trayH,
                                            dimWhenUnplayable = false
                                        )
                                    }
                                    PlayingCardView(
                                        card = wasteTop,
                                        fourColorDeck = fourColorDeck,
                                        width = trayW,
                                        height = trayH,
                                        isSelected = state.selected == PyramidSlot.Waste,
                                        isHinted = wasteTop.id in state.hintCardIds,
                                        isHighlighted = wasteTop.rank == Rank.KING || isWastePairMatch,
                                        badgeColor = when {
                                            wasteTop.rank == Rank.KING -> LegalMoveGlow
                                            isWastePairMatch -> BrassGoldBright
                                            else -> null
                                        },
                                        badgeText = when {
                                            wasteTop.rank == Rank.KING -> "13"
                                            isWastePairMatch -> "PAIR"
                                            else -> null
                                        },
                                        onClick = onTapWaste
                                    )
                                }
                            }
                            Text(
                                text = "Waste (${state.waste.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmSand
                            )
                        }

                        Surface(
                            color = ParlorEspresso.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${28 - state.pyramidRemaining}/28",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = BrassGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pyramid Cleared",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmSand
                                )
                                Text(
                                    text = "Recycles: ${state.recyclesLeft}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmIvory.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
