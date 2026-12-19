package com.example.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.*
import com.example.ui.theme.*

// ============================================================================
// 4. TRIPEAKS SOLITAIRE TABLE — Alpine Peaks + Centerpiece Active-Card Arena
// ============================================================================

@Composable
fun TriPeaksTableView(
    state: TriPeaksState,
    fourColorDeck: Boolean,
    availableTableHeight: Dp,
    onTapSlot: (Int) -> Unit,
    onTapStock: () -> Unit
) {
    FeltTableFrame(minHeight = availableTableHeight) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tableWidth = maxWidth
            val innerHeight = (availableTableHeight - 30.dp).coerceAtLeast(320.dp)

            // 10 cards across bottom row; slight overlap keeps cards generous & legible on phones
            val unitW = tableWidth / 20f
            val cardW = (unitW * 2.18f).coerceIn(34.dp, 56.dp)
            val cardH = cardW * 1.42f
            val totalGridWidth = unitW * 18 + cardW
            val startOffset = ((tableWidth - totalGridWidth) / 2f).coerceAtLeast(0.dp)

            // Generous centerpiece Stock & Active Card sizes for the lower arena
            val trayW = (cardW * 1.56f).coerceIn(60.dp, 82.dp)
            val trayH = trayW * 1.42f

            // Open up vertical stagger of the 3 peaks to take full advantage of extra height
            val peaksBudget = (innerHeight - trayH - 148.dp).coerceAtLeast(180.dp)
            val maxRowStep = (cardH * 0.78f).coerceAtLeast(38.dp)
            val rowStep = ((peaksBudget - cardH - 8.dp) / 3f).coerceIn(28.dp, maxRowStep)
            val boardHeight = rowStep * 3 + cardH + 10.dp

            // Compute adjacent wrapping target ranks for the Active Card callout pills
            val activePip = state.activeCard.rank.pipValue
            val prevRankLabel = rankLabelFromPip(if (activePip == 1) 13 else activePip - 1)
            val nextRankLabel = rankLabelFromPip(if (activePip == 13) 1 else activePip + 1)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top 3-Peak Summit Crest Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val peakTitles = listOf("Peak I", "Peak II", "Peak III")
                    peakTitles.forEachIndexed { peakIdx, title ->
                        val cleared = state.slots.getOrNull(peakIdx)?.card == null
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = if (cleared) BrassGoldContainer.copy(alpha = 0.85f) else ParlorEspresso.copy(alpha = 0.52f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (cleared) BrassGoldBright else BrassGold.copy(alpha = 0.28f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (cleared) Icons.Rounded.CheckCircle else Icons.Rounded.Terrain,
                                    contentDescription = null,
                                    tint = if (cleared) BrassGoldBright else EmeraldBaizeLight,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cleared) BrassGoldBright else WarmSand,
                                    fontWeight = if (cleared) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Three Emerald Peaks Tableau (28 cards) with faint alpine ridge backdrop
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(boardHeight)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val peakCenters = listOf(0.20f, 0.50f, 0.80f)
                        val baseY = size.height - 6.dp.toPx()
                        val topY = 8.dp.toPx()
                        val halfBase = size.width * 0.19f
                        peakCenters.forEach { frac ->
                            val cx = size.width * frac
                            val ridge = Path().apply {
                                moveTo(cx, topY)
                                lineTo((cx + halfBase).coerceAtMost(size.width - 4f), baseY)
                                lineTo((cx - halfBase).coerceAtLeast(4f), baseY)
                                close()
                            }
                            drawPath(ridge, color = BrassGold.copy(alpha = 0.055f))
                            drawPath(
                                ridge,
                                color = BrassGold.copy(alpha = 0.20f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    state.slots.forEachIndexed { idx, slot ->
                        val card = slot.card ?: return@forEachIndexed
                        val (row, halfX) = TriPeaksEngine.slotGridPosition[idx]
                        val xPos = startOffset + unitW * halfX
                        val yPos = rowStep * row
                        val playable = TriPeaksEngine.isPlayable(state, idx)
                        val isHinted = card.id in state.hintCardIds

                        if (slot.faceUp) {
                            PlayingCardView(
                                card = card,
                                fourColorDeck = fourColorDeck,
                                width = cardW,
                                height = cardH,
                                isPlayable = playable,
                                dimWhenUnplayable = !TriPeaksEngine.isExposed(state.slots, idx),
                                isHinted = isHinted,
                                isHighlighted = playable,
                                modifier = Modifier.offset(x = xPos, y = yPos),
                                onClick = if (playable) { { onTapSlot(idx) } } else null
                            )
                        } else {
                            CardBackView(
                                width = cardW,
                                height = cardH,
                                motionId = card.id,
                                modifier = Modifier.offset(x = xPos, y = yPos)
                            )
                        }
                    }
                }

                // Expanded Lower Active-Card Arena + Streak Multiplier Track
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ParlorBrassDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardDeckPile(
                            count = state.stock.size,
                            label = "Stock (${state.stock.size})",
                            width = trayW,
                            height = trayH,
                            emptyText = "Empty",
                            isHinted = state.hintStock,
                            enabled = state.stock.isNotEmpty(),
                            tag = "tripeaks_stock",
                            stockIds = state.stock.map { it.id },
                            onClick = onTapStock
                        )

                        // Centerpiece Active Card flanked by live -1 / +1 wrapping rank pills
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdjacentRankBadge(label = "← $prevRankLabel")
                                // Keep the previous Active Card showing underneath while the new one flies in
                                var shownActive by remember { mutableStateOf(state.activeCard) }
                                var previousActive by remember { mutableStateOf<PlayingCard?>(null) }
                                if (shownActive != state.activeCard) {
                                    previousActive = shownActive
                                    shownActive = state.activeCard
                                }
                                Box {
                                    previousActive?.takeIf { it != state.activeCard }?.let { under ->
                                        PlayingCardView(
                                            card = under,
                                            fourColorDeck = fourColorDeck,
                                            width = trayW,
                                            height = trayH,
                                            animateMoves = false
                                        )
                                    }
                                    PlayingCardView(
                                        card = state.activeCard,
                                        fourColorDeck = fourColorDeck,
                                        width = trayW,
                                        height = trayH,
                                        isSelected = false,
                                        isHighlighted = true
                                    )
                                }
                                AdjacentRankBadge(label = "$nextRankLabel →")
                            }
                            Text(
                                text = "Active Card · Play $prevRankLabel or $nextRankLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Full-Width Streak Multiplier & Best Streak Track
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (state.streak >= 2) BrassGoldContainer.copy(alpha = 0.88f) else ParlorEspresso.copy(alpha = 0.56f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (state.streak >= 2) BrassGoldBright else BrassGold.copy(alpha = 0.32f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (state.streak >= 2) BrassGoldBright else WarmSand,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Streak ×${state.streak}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (state.streak >= 2) BrassGoldBright else WarmIvory,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // 5 visual streak heat pips
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                for (pip in 1..5) {
                                    val lit = state.streak >= pip
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (lit) BrassGoldBright else WarmSand.copy(alpha = 0.22f))
                                    )
                                }
                            }

                            Text(
                                text = "Best ×${state.bestStreak}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmSand,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdjacentRankBadge(label: String) {
    Surface(
        color = ParlorEspresso.copy(alpha = 0.74f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, LegalMoveGlow.copy(alpha = 0.65f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LegalMoveGlow,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
        )
    }
}

private fun rankLabelFromPip(pip: Int): String = when (pip) {
    1 -> "A"
    11 -> "J"
    12 -> "Q"
    13 -> "K"
    else -> "$pip"
}

// ============================================================================
// 5. YUKON SOLITAIRE TABLE — Tall-Stack 7-Lane Frontier Board & Lift Indicator
// ============================================================================

@Composable
fun YukonTableView(
    state: YukonState,
    fourColorDeck: Boolean,
    availableTableHeight: Dp,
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

            // Reserve top foundations row, brass divider, and bottom free-lift telemetry bar
            val tableauZoneHeight = (innerHeight - cardH - 96.dp).coerceAtLeast(220.dp)

            // Tailored adaptive step sizing for Yukon's deep 11+ card face-up stacks
            val idealFaceDown = (cardH * 0.16f).coerceIn(10.dp, 15.dp)
            val idealFaceUp = (cardH * 0.35f).coerceIn(22.dp, 33.dp)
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
                ((tableauZoneHeight - cardH - 8.dp) / (tallestIdealStack - cardH - 6.dp)).coerceIn(0.58f, 1f)
            } else {
                1f
            }
            val faceDownStep = (idealFaceDown * stepScale).coerceIn(8.dp, 15.dp)
            val faceUpStep = (idealFaceUp * stepScale).coerceIn(19.dp, 33.dp)

            val hiddenCardsCount = state.tableau.sumOf { col -> col.count { !it.faceUp } }
            val activeSelection = state.selected
            val liftedSummary: String? = activeSelection?.let { sel ->
                val col = state.tableau.getOrNull(sel.col)
                val head = col?.getOrNull(sel.cardIndex)?.card
                if (col != null && head != null) {
                    val count = (col.size - sel.cardIndex).coerceAtLeast(1)
                    if (count == 1) {
                        "Selected ${head.shortLabel} — tap opposite-color rank above or Foundation"
                    } else {
                        "Free-lifting $count cards led by ${head.shortLabel} — tap a destination column"
                    }
                } else null
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: Yukon Free-Lift Badge (left) + 4 Foundations (right)
                Row(
                    modifier = Modifier.fillMaxWidth().cardLayer("yukon_top"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardLayer("yukon_top") {
                    Surface(
                        color = ParlorEspresso.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f)),
                        modifier = Modifier.widthIn(max = tableWidth * 0.40f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "YUKON · ALL 52 DEALT",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Lift any face-up card & stack",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmSand
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(colGap)) {
                        state.foundations.forEachIndexed { fIdx, pile ->
                            val top = pile.lastOrNull()
                            val isHint = state.hintTargetFoundation == fIdx
                            Box(modifier = Modifier.testTag("yukon_foundation_$fIdx")) {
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
                    }
                }

                ParlorBrassDivider()

                // 7 Full-Height Frontier Tableau Lanes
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
                                .cardLayer("yukon_col_$colIdx")
                                .testTag("yukon_col_$colIdx"),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CardLayer("yukon_col_$colIdx") {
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
                                val totalH = yAcc + cardH + 6.dp
                                Box(
                                    modifier = Modifier
                                        .width(cardW)
                                        .height(totalH)
                                ) {
                                    column.forEachIndexed { idx, tc ->
                                        val isInSelectedGroup = sel != null && sel.col == colIdx && idx >= sel.cardIndex
                                        val isHinted = tc.faceUp && (
                                            tc.card.id in state.hintCardIds ||
                                                (isTargetHint && idx == column.lastIndex)
                                            )
                                        if (tc.faceUp) {
                                            PlayingCardView(
                                                card = tc.card,
                                                fourColorDeck = fourColorDeck,
                                                width = cardW,
                                                height = cardH,
                                                isSelected = isInSelectedGroup,
                                                isHinted = isHinted,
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

                // Tailored Yukon Free-Lift & Buried Cards Strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (liftedSummary != null) BrassGoldContainer.copy(alpha = 0.85f) else ParlorEspresso.copy(alpha = 0.54f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (liftedSummary != null) BrassGoldBright else BrassGold.copy(alpha = 0.28f)
                    )
                ) {
                    if (liftedSummary != null) {
                        Text(
                            text = liftedSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Buried Face-Down: $hiddenCardsCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmIvory,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Foundations ${state.foundationCount}/52",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 6. ACES UP SOLITAIRE TABLE — Ace Crown + 4 Expansive Lanes + Bottom Deal Console
// ============================================================================

@Composable
fun AcesUpTableView(
    state: AcesUpState,
    fourColorDeck: Boolean,
    availableTableHeight: Dp,
    onTapPile: (Int) -> Unit,
    onDealFour: () -> Unit
) {
    FeltTableFrame(minHeight = availableTableHeight) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tableWidth = maxWidth
            val innerHeight = (availableTableHeight - 30.dp).coerceAtLeast(320.dp)
            val colGap = 8.dp
            val laneInnerW = (tableWidth - colGap * 3) / 4f - 8.dp
            val cardW = laneInnerW.coerceIn(54.dp, 82.dp)
            val cardH = cardW * 1.42f

            val dealCardW = (cardW * 0.86f).coerceIn(54.dp, 72.dp)
            val dealCardH = dealCardW * 1.42f

            // Reserve Top Ace-Sanctuary Crown (~54dp) + Bottom Deal-4 Console (~dealCardH + 34dp) + dividers
            val tableauZoneHeight = (innerHeight - dealCardH - 124.dp).coerceAtLeast(180.dp)
            val maxPileSize = (state.piles.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)

            // Generous step sizing so buried cards under each pile stay legible for empty-pile strategy
            val idealStep = (cardH * 0.34f).coerceIn(26.dp, 38.dp)
            val cardStep = if (maxPileSize > 1) {
                ((tableauZoneHeight - cardH - 34.dp) / (maxPileSize - 1)).coerceIn(20.dp, idealStep)
            } else {
                idealStep
            }

            val discardableCount = state.piles.indices.count { AcesUpEngine.isTopDiscardable(state.piles, it) }
            val openPileCount = state.piles.count { it.isEmpty() }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = innerHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Crown: 4-Suit Ace Sanctuary Tracker + Discarded Tally
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ParlorEspresso.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.36f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Suit.entries.forEach { suit ->
                                val aceSecured = state.piles.any { pile ->
                                    pile.size == 1 && pile.first().rank == Rank.ACE && pile.first().suit == suit
                                }
                                val aceVisible = state.piles.any { pile ->
                                    pile.any { it.rank == Rank.ACE && it.suit == suit }
                                }
                                Surface(
                                    color = when {
                                        aceSecured -> BrassGoldContainer
                                        aceVisible -> ParlorMahogany.copy(alpha = 0.9f)
                                        else -> ParlorEspresso.copy(alpha = 0.6f)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            aceSecured -> LegalMoveGlow
                                            aceVisible -> BrassGoldBright
                                            else -> WarmSand.copy(alpha = 0.25f)
                                        }
                                    )
                                ) {
                                    Text(
                                        text = "A${suit.symbol}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            aceSecured -> LegalMoveGlow
                                            aceVisible -> BrassGoldBright
                                            else -> WarmSand.copy(alpha = 0.45f)
                                        },
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${state.discardedCount} / 48",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrassGoldBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Discarded",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmSand
                            )
                        }
                    }
                }

                // Middle Expansive 4-Lane Parlor Tableau
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tableauZoneHeight),
                    horizontalArrangement = Arrangement.spacedBy(colGap),
                    verticalAlignment = Alignment.Top
                ) {
                    state.piles.forEachIndexed { pileIdx, pile ->
                        val isDiscardable = AcesUpEngine.isTopDiscardable(state.piles, pileIdx)
                        val isSelected = state.selectedPile == pileIdx
                        val isHintSource = state.hintPileIndex == pileIdx
                        val isHintEmpty = state.hintTargetEmptyPile == pileIdx

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = tableauZoneHeight)
                                .background(ParlorEspresso.copy(alpha = 0.18f), RoundedCornerShape(14.dp)) // no clip: cards fly in from outside the lane
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isHintSource || isHintEmpty -> HintGlow.copy(alpha = 0.65f)
                                        isDiscardable -> LegalMoveGlow.copy(alpha = 0.45f)
                                        else -> BrassGold.copy(alpha = 0.16f)
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .cardLayer("aces_up_pile_$pileIdx")
                                .testTag("aces_up_pile_$pileIdx"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CardLayer("aces_up_pile_$pileIdx") {
                            Text(
                                text = if (pile.isEmpty()) "Open Lane" else "Pile ${pileIdx + 1} · ${pile.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isDiscardable -> LegalMoveGlow
                                    isHintSource || isHintEmpty -> HintGlow
                                    else -> WarmSand
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )

                            if (pile.isEmpty()) {
                                EmptyCardSlot(
                                    width = cardW,
                                    height = cardH,
                                    label = "OPEN",
                                    isHinted = isHintEmpty,
                                    isHighlighted = state.selectedPile != null,
                                    onClick = { onTapPile(pileIdx) }
                                )
                            } else {
                                val totalH = cardStep * (pile.size - 1) + cardH + 6.dp
                                Box(
                                    modifier = Modifier
                                        .width(cardW)
                                        .height(totalH)
                                ) {
                                    pile.forEachIndexed { idx, card ->
                                        val isTop = idx == pile.lastIndex
                                        PlayingCardView(
                                            card = card,
                                            fourColorDeck = fourColorDeck,
                                            width = cardW,
                                            height = cardH,
                                            isPlayable = isTop,
                                            dimWhenUnplayable = false,
                                            isSelected = isTop && isSelected,
                                            isHinted = isTop && isHintSource,
                                            isHighlighted = isTop && isDiscardable,
                                            badgeColor = when {
                                                isTop && isDiscardable -> LegalMoveGlow
                                                isTop && card.rank == Rank.ACE -> BrassGoldBright
                                                else -> null
                                            },
                                            badgeText = when {
                                                isTop && isDiscardable -> "DISCARD"
                                                isTop && card.rank == Rank.ACE -> "ACE"
                                                else -> null
                                            },
                                            modifier = Modifier.offset(y = cardStep * idx),
                                            onClick = if (isTop) { { onTapPile(pileIdx) } } else null
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                // Bottom Thumb-Ergonomic Deal-4 Deck & Tactical Console
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ParlorBrassDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardDeckPile(
                            count = state.stock.size,
                            label = if (state.dealsRemaining > 0) "Deal 4 (${state.dealsRemaining})" else "Empty",
                            width = dealCardW,
                            height = dealCardH,
                            emptyText = "Done",
                            isHinted = state.hintStock,
                            enabled = state.stock.size >= 4,
                            tag = "aces_up_stock",
                            stockIds = state.stock.map { it.id },
                            onClick = onDealFour
                        )

                        Surface(
                            modifier = Modifier.weight(1f),
                            color = ParlorEspresso.copy(alpha = 0.66f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (discardableCount > 0) LegalMoveGlow.copy(alpha = 0.55f) else BrassGold.copy(alpha = 0.36f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val actionHeadline = when {
                                    discardableCount == 1 -> "1 top card ready to discard"
                                    discardableCount > 1 -> "$discardableCount top cards ready to discard"
                                    openPileCount > 0 -> "$openPileCount open lane — move any top card"
                                    state.dealsRemaining > 0 -> "No discards left — tap Stock to deal 4"
                                    else -> "Final piles — arrange the 4 Aces"
                                }
                                Text(
                                    text = actionHeadline,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (discardableCount > 0) LegalMoveGlow else BrassGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Aces are highest. Tap a lower top card sharing a suit with another pile to clear it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmSand
                                )
                                Text(
                                    text = "Deals left: ${state.dealsRemaining} · Goal: 4 Aces only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBaizeLight
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
