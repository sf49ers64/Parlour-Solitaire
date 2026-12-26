package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CardGameType
import com.example.model.CompanionId
import com.example.model.SessionTally
import com.example.resources.Res
import com.example.resources.app_name
import com.example.resources.cd_hero_banner
import com.example.resources.img_parlor_cards_hero_1797225250444
import com.example.ui.theme.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ParlorHeroBanner(
    selectedCompanion: CompanionId,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parlor_hero_banner"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, tableFinish.brassTrim.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) {
            Image(
                painter = painterResource(Res.drawable.img_parlor_cards_hero_1797225250444),
                contentDescription = stringResource(Res.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xAA140E0B),
                                Color(0x66140E0B),
                                Color(0xEB150F0C)
                            )
                        )
                    )
            )

            // Title sits cleanly at the bottom of the banner over the darkest part of the image
            Text(
                text = stringResource(Res.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = WarmIvory,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            )
        }
    }
}

/** "Cleared · Deals" running total for the session, sized to sit beside a section heading. */
@Composable
fun SessionTallyPill(
    totalTally: SessionTally,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("session_tally_pill"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TallyFigure(value = totalTally.wins, label = "Cleared")
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(BrassGold.copy(alpha = 0.45f))
            )
            TallyFigure(value = totalTally.deals, label = if (totalTally.deals == 1) "Deal" else "Deals")
        }
    }
}

@Composable
private fun TallyFigure(value: Int, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = BrassGoldBright,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun GameCabinetCard(
    game: CardGameType,
    tally: SessionTally?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("game_card_${game.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ParlorEspresso)
                    .border(
                        1.5.dp,
                        tableFinish.brassTrim.copy(alpha = 0.65f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(game.thumbnailRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                if (tally != null && tally.wins > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        color = ParlorEspresso.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${tally.wins}★",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = game.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = game.deckDescriptor,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MiniCardGameEmblemCanvas(
    game: CardGameType,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        val painter = MiniTablePainter(this, textMeasurer)
        when (game) {
            CardGameType.KLONDIKE -> painter.klondike()
            CardGameType.FREECELL -> painter.freeCell()
            CardGameType.PYRAMID -> painter.pyramid()
            CardGameType.TRIPEAKS -> painter.triPeaks()
            CardGameType.YUKON -> painter.yukon()
            CardGameType.ACES_UP -> painter.acesUp()
        }
    }
}

private val MiniCardRed = Color(0xFFB3202A)
private val MiniCardBlack = Color(0xFF221C19)
private val MiniBackTop = Color(0xFF8C1E26)
private val MiniBackBottom = Color(0xFF5D1117)

/** A card in a thumbnail: rank label (e.g. "K") and suit symbol. */
private data class Mini(val rank: String, val suit: String) {
    val red: Boolean get() = suit == "♥" || suit == "♦"
}

private fun mini(code: String): Mini = Mini(code.dropLast(1), code.takeLast(1))

/**
 * Draws a bold, zoomed-in miniature card-table vignette for each game's cabinet thumbnail:
 * warm brass-lamp lighting and vignette over the active table felt, soft layered card shadows,
 * crisp readable ranks & suits, and each game's signature layout.
 */
private class MiniTablePainter(private val scope: DrawScope, private val textMeasurer: TextMeasurer) {
    private val w = scope.size.width
    private val h = scope.size.height
    private val safeW = w * 0.86f
    private val safeH = h * 0.82f
    private val corner get() = CornerRadius(cardW * 0.14f, cardW * 0.14f)

    /** Card width; each vignette sizes it generously from the available space. */
    var cardW = 36f
    val cardH get() = cardW * 1.38f

    init {
        // Warm overhead brass-lamp glow pooling from upper right
        scope.drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x30FFE6A8), Color(0x10FFE094), Color.Transparent),
                center = Offset(w * 0.72f, h * 0.18f),
                radius = maxOf(w, h) * 0.82f
            )
        )
        // Subtle dark table-edge vignette so cards pop cleanly on every felt finish
        scope.drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = maxOf(w, h) * 0.78f
            )
        )
        // Fine parlour brass inner hairline frame
        val inset = minOf(w, h) * 0.045f
        scope.drawRoundRect(
            color = BrassGold.copy(alpha = 0.28f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2, h - inset * 2),
            cornerRadius = CornerRadius(inset * 1.8f, inset * 1.8f),
            style = Stroke(width = 1.2f)
        )
    }

    private fun shadow(x: Float, y: Float, lifted: Boolean = false) = with(scope) {
        val d = if (lifted) cardW * 0.14f else cardW * 0.055f
        val spread = if (lifted) cardW * 0.055f else cardW * 0.025f
        // Soft outer penumbra
        drawRoundRect(
            color = Color.Black.copy(alpha = if (lifted) 0.20f else 0.16f),
            topLeft = Offset(x + d * 0.5f - spread, y + d - spread * 0.3f),
            size = Size(cardW + spread * 2, cardH + spread * 2),
            cornerRadius = CornerRadius(cardW * 0.16f, cardW * 0.16f)
        )
        // Tighter contact shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = if (lifted) 0.34f else 0.28f),
            topLeft = Offset(x + d * 0.45f, y + d * 0.85f),
            size = Size(cardW, cardH),
            cornerRadius = corner
        )
    }

    fun face(x: Float, y: Float, card: Mini, glow: Color? = null, lifted: Boolean = false, angle: Float = 0f) = with(scope) {
        rotate(angle, pivot = Offset(x + cardW / 2, y + cardH / 2)) {
            shadow(x, y, lifted)
            if (glow != null) {
                val aura = cardW * 0.05f
                drawRoundRect(
                    color = glow.copy(alpha = 0.32f),
                    topLeft = Offset(x - aura, y - aura),
                    size = Size(cardW + aura * 2, cardH + aura * 2),
                    cornerRadius = CornerRadius(cardW * 0.17f, cardW * 0.17f)
                )
            }
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFFFDF6), Color(0xFFEFE3C8)), startY = y, endY = y + cardH),
                topLeft = Offset(x, y),
                size = Size(cardW, cardH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = glow ?: Color(0xFFBFA97F),
                topLeft = Offset(x, y),
                size = Size(cardW, cardH),
                cornerRadius = corner,
                style = Stroke(width = if (glow != null) cardW * 0.075f else cardW * 0.036f)
            )
            val ink = if (card.red) MiniCardRed else MiniCardBlack
            // Clean top header strip: rank on top-left, small suit on top-right (legible in cascades)
            label(card.rank, x + cardW * 0.10f, y + cardH * 0.05f, cardH * 0.27f, ink, bold = true)
            labelRight(card.suit, x + cardW * 0.90f, y + cardH * 0.06f, cardH * 0.23f, ink)
            // Bold central suit pip in lower body
            labelCentered(card.suit, x + cardW * 0.50f, y + cardH * 0.64f, cardH * 0.45f, ink)
        }
    }

    fun back(x: Float, y: Float, lifted: Boolean = false) = with(scope) {
        shadow(x, y, lifted)
        drawRoundRect(color = Color(0xFFF6ECD7), topLeft = Offset(x, y), size = Size(cardW, cardH), cornerRadius = corner)
        drawRoundRect(
            color = Color(0xFFBFA97F),
            topLeft = Offset(x, y),
            size = Size(cardW, cardH),
            cornerRadius = corner,
            style = Stroke(width = cardW * 0.032f)
        )
        val inset = cardW * 0.095f
        val ix = x + inset
        val iy = y + inset
        val iw = cardW - inset * 2
        val ih = cardH - inset * 2
        drawRoundRect(
            brush = Brush.linearGradient(listOf(MiniBackTop, MiniBackBottom), start = Offset(ix, iy), end = Offset(ix + iw, iy + ih)),
            topLeft = Offset(ix, iy),
            size = Size(iw, ih),
            cornerRadius = CornerRadius(cardW * 0.08f, cardW * 0.08f)
        )
        // Diamond lattice
        clipRect(ix, iy, ix + iw, iy + ih) {
            val step = cardW * 0.22f
            var t = -ih
            while (t < iw + ih) {
                drawLine(BrassGold.copy(alpha = 0.24f), Offset(ix + t, iy), Offset(ix + t + ih, iy + ih), strokeWidth = cardW * 0.025f)
                drawLine(BrassGold.copy(alpha = 0.24f), Offset(ix + t + ih, iy), Offset(ix + t, iy + ih), strokeWidth = cardW * 0.025f)
                t += step
            }
        }
        drawRoundRect(
            color = BrassGold.copy(alpha = 0.85f),
            topLeft = Offset(ix, iy),
            size = Size(iw, ih),
            cornerRadius = CornerRadius(cardW * 0.08f, cardW * 0.08f),
            style = Stroke(width = cardW * 0.035f)
        )
        val medR = minOf(iw, ih) * 0.24f
        drawCircle(
            color = BrassGoldBright,
            radius = medR,
            center = Offset(x + cardW / 2, y + cardH / 2),
            style = Stroke(width = cardW * 0.042f)
        )
        drawCircle(BrassGoldBright, radius = medR * 0.38f, center = Offset(x + cardW / 2, y + cardH / 2))
    }

    /** An empty pile: recessed brass outline with an optional letter (A for a Foundation). */
    fun slot(x: Float, y: Float, letter: String? = null) = with(scope) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(x, y),
            size = Size(cardW, cardH),
            cornerRadius = corner
        )
        drawRoundRect(
            color = BrassGold.copy(alpha = 0.68f),
            topLeft = Offset(x, y),
            size = Size(cardW, cardH),
            cornerRadius = corner,
            style = Stroke(
                width = cardW * 0.042f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cardW * 0.14f, cardW * 0.09f))
            )
        )
        if (letter != null) labelCentered(letter, x + cardW / 2, y + cardH / 2, cardH * 0.34f, BrassGoldBright.copy(alpha = 0.72f))
    }

    /** A face-down pile with stacked card depth, like the Stock. */
    fun deck(x: Float, y: Float, depth: Int = 3) {
        for (i in depth - 1 downTo 0) back(x - i * cardW * 0.045f, y - i * cardW * 0.045f)
    }

    private fun label(text: String, x: Float, y: Float, heightPx: Float, color: Color, bold: Boolean = false) = with(scope) {
        val layout = textMeasurer.measure(
            text,
            TextStyle(
                color = color,
                fontSize = (heightPx * 0.84f).toSp(),
                fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
                fontFamily = if (bold) androidx.compose.ui.text.font.FontFamily.Serif else null,
                lineHeight = (heightPx * 0.92f).toSp()
            )
        )
        drawText(layout, topLeft = Offset(x, y))
    }

    private fun labelRight(text: String, rightX: Float, y: Float, heightPx: Float, color: Color) = with(scope) {
        val layout = textMeasurer.measure(
            text,
            TextStyle(color = color, fontSize = (heightPx * 0.84f).toSp(), lineHeight = (heightPx * 0.92f).toSp())
        )
        drawText(layout, topLeft = Offset(rightX - layout.size.width, y))
    }

    private fun labelCentered(text: String, cx: Float, cy: Float, heightPx: Float, color: Color) = with(scope) {
        val layout = textMeasurer.measure(
            text,
            TextStyle(color = color, fontSize = (heightPx * 0.86f).toSp(), lineHeight = (heightPx * 0.92f).toSp())
        )
        drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
    }

    /** Lays [count] items of width [cardW] with [gapRatio] gaps, centred; returns their x positions. */
    private fun row(count: Int, gapRatio: Float, centerX: Float = w / 2): List<Float> {
        val gap = cardW * gapRatio
        val total = count * cardW + (count - 1) * gap
        val start = centerX - total / 2
        return List(count) { start + it * (cardW + gap) }
    }

    /** Draws [content] laid out from y = 0, moved down so it sits vertically centered in the felt. */
    private fun centred(contentH: Float, content: () -> Unit) {
        scope.translate(top = ((h - contentH) / 2f).coerceAtLeast(h * 0.06f)) { content() }
    }

    // ---- The six zoomed-in vignettes ----

    fun klondike() {
        // Bold launcher-icon-inspired vignette: Stock + glowing Ace on left, 3-column Klondike staircase on right
        val hiddenStepR = 0.16f
        val faceStepR = 0.36f
        val totalWInCards = 4.66f
        val totalHInCards = 2.12f
        cardW = minOf(safeW / totalWInCards, safeH / (totalHInCards * 1.38f))
        val startX = (w - cardW * totalWInCards) / 2f
        val col0 = startX
        val col1 = startX + cardW * 1.34f
        val col2 = col1 + cardW * 1.16f
        val col3 = col2 + cardW * 1.16f
        centred(cardH * totalHInCards) {
            deck(col0, 0f, depth = 3)
            face(col0, cardH * 1.12f, mini("A♥"), glow = BrassGoldBright)

            val tabOffset = cardH * 0.20f
            // Col 1: K♠ → Q♥
            face(col1, tabOffset, mini("K♠"))
            face(col1, tabOffset + cardH * faceStepR, mini("Q♥"))
            // Col 2: 1 hidden + J♣ → 10♦
            back(col2, tabOffset)
            face(col2, tabOffset + cardH * hiddenStepR, mini("J♣"))
            face(col2, tabOffset + cardH * (hiddenStepR + faceStepR), mini("10♦"))
            // Col 3: 2 hidden + 9♠ → 8♥
            back(col3, tabOffset)
            back(col3, tabOffset + cardH * hiddenStepR)
            face(col3, tabOffset + cardH * (2 * hiddenStepR), mini("9♠"))
            face(col3, tabOffset + cardH * (2 * hiddenStepR + faceStepR), mini("8♥"))
        }
    }

    fun freeCell() {
        // 2 Free Cells (1 occupied, 1 open brass) + 2 Foundations on top; 4 bold open face-up cascades below
        val stepR = 0.34f
        val totalWInCards = 4.54f
        val totalHInCards = 2.46f
        cardW = minOf(safeW / totalWInCards, safeH / (totalHInCards * 1.38f))
        val xs = row(4, 0.18f)
        centred(cardH * totalHInCards) {
            slot(xs[0], 0f)
            face(xs[1], 0f, mini("7♦"))
            face(xs[2], 0f, mini("A♠"))
            face(xs[3], 0f, mini("2♥"), glow = BrassGoldBright)

            val tabTop = cardH * 1.12f
            val cols = listOf(
                listOf("K♣", "Q♦"),
                listOf("J♠", "10♥"),
                listOf("9♣", "8♦"),
                listOf("Q♠", "J♥")
            )
            cols.forEachIndexed { c, cards ->
                cards.forEachIndexed { i, code ->
                    face(xs[c], tabTop + i * cardH * stepR, mini(code))
                }
            }
        }
    }

    fun pyramid() {
        // Bold 3-row overlapping pyramid (6 large readable cards) with glowing 7+6=13 pair + Stock/Waste on right
        val rowStepR = 0.48f
        val totalWInCards = 4.62f
        val totalHInCards = 2.10f
        cardW = minOf(safeW / totalWInCards, safeH / (totalHInCards * 1.38f))
        val startX = (w - cardW * totalWInCards) / 2f
        val pyrCx = startX + cardW * 1.64f
        val rows = listOf(
            listOf("K♠"),
            listOf("Q♥", "J♣"),
            listOf("7♦", "A♠", "6♥")
        )
        centred(cardH * totalHInCards) {
            rows.forEachIndexed { r, cards ->
                val xs = row(cards.size, 0.14f, pyrCx)
                cards.forEachIndexed { c, code ->
                    val glow = if (r == 2 && (code == "7♦" || code == "6♥")) HintGlow else null
                    face(xs[c], cardH * 0.07f + r * cardH * rowStepR, mini(code), glow = glow)
                }
            }
            val sideX = startX + cardW * 3.62f
            deck(sideX, 0f, depth = 3)
            face(sideX, cardH * 1.10f, mini("9♦"))
        }
    }

    fun triPeaks() {
        // Three bold triangular peaks resting on 6 large face-up base cards, with Stock & glowing 9♠ active card below
        val rowStepR = 0.44f
        val stepRatio = 0.92f
        val totalWInCards = 5 * stepRatio + 1f
        val totalHInCards = rowStepR + 1f + 0.14f + 1f
        cardW = minOf(safeW / totalWInCards, safeH / (totalHInCards * 1.38f))
        val step = cardW * stepRatio
        val startX = (w - cardW * totalWInCards) / 2f
        fun xAt(slot: Float) = startX + slot * step

        val baseCards = listOf("4♣", "8♠", "Q♦", "10♥", "3♣", "7♦")
        centred(cardH * totalHInCards) {
            // Three face-down peak apex cards
            listOf(0.5f, 2.5f, 4.5f).forEach { p -> back(xAt(p), 0f) }
            // Six readable base cards (8♠ and 10♥ glow as ±1 matches to the Active 9♠)
            baseCards.forEachIndexed { i, code ->
                val glow = if (code == "8♠" || code == "10♥") HintGlow else null
                face(xAt(i.toFloat()), cardH * rowStepR, mini(code), glow = glow)
            }
            val belowY = cardH * (rowStepR + 1.14f)
            deck(w / 2f - cardW * 1.35f, belowY, depth = 3)
            face(w / 2f + cardW * 0.35f, belowY, mini("9♠"), glow = BrassGoldBright)
        }
    }

    fun yukon() {
        // Mixed hidden/open tableau columns with Yukon's signature lifted 3-card fan tilted mid-move
        val hiddenStepR = 0.16f
        val faceStepR = 0.35f
        val totalWInCards = 4.54f
        val totalHInCards = 2.02f
        cardW = minOf(safeW / totalWInCards, safeH / (totalHInCards * 1.38f))
        val xs = row(4, 0.18f)
        val cols = listOf(
            0 to listOf("K♥", "Q♣"),
            1 to listOf("J♦", "10♠"),
            2 to listOf("8♠", "5♦"),
            2 to listOf("Q♠", "J♥")
        )
        centred(cardH * totalHInCards) {
            cols.forEachIndexed { c, (hidden, cards) ->
                var y = 0f
                repeat(hidden) { back(xs[c], y); y += cardH * hiddenStepR }
                cards.forEach { code -> face(xs[c], y, mini(code)); y += cardH * faceStepR }
            }
            // Lifted 3-card stack angled mid-flight across the center-right
            val lx = (xs[1] + xs[2]) / 2f + cardW * 0.16f
            val ly = cardH * 0.24f
            listOf("9♦", "8♣", "7♥").forEachIndexed { i, code ->
                face(
                    x = lx,
                    y = ly + i * cardH * 0.32f,
                    card = mini(code),
                    glow = if (i == 0) HintGlow else null,
                    lifted = true,
                    angle = -7f
                )
            }
        }
    }

    fun acesUp() {
        // Four bold piles crowned with the four triumphant glowing Aces + Stock waiting on the right
        val stepR = 0.34f
        val totalWInCards = 5.66f
        val totalHInCards = 2 * stepR + 1f
        cardW = minOf(safeW / totalWInCards, safeH / (totalHInCards * 1.38f))
        val startX = (w - cardW * totalWInCards) / 2f
        val piles = listOf(
            listOf("A♠"),
            listOf("9♥", "A♥"),
            listOf("A♦"),
            listOf("Q♣", "5♣", "A♣")
        )
        centred(cardH * totalHInCards) {
            piles.forEachIndexed { p, cards ->
                val px = startX + p * cardW * 1.12f
                cards.forEachIndexed { i, code ->
                    val isAce = i == cards.lastIndex
                    face(px, i * cardH * stepR, mini(code), glow = if (isAce) BrassGoldBright else null)
                }
            }
            val stockX = startX + cardW * 4.66f
            deck(stockX, cardH * 0.34f, depth = 4)
        }
    }
}
