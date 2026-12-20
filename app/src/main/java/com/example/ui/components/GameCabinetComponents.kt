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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CardGameType
import com.example.model.CompanionId
import com.example.model.SessionTally
import com.example.ui.theme.*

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
                painter = painterResource(id = R.drawable.img_parlor_cards_hero_1797225250444),
                contentDescription = stringResource(R.string.cd_hero_banner),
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

            // Title and mentor line sit at the bottom of the banner, over the darkest part of the image
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmIvory
                )
                Text(
                    text = "Hints & encouragement by ${selectedCompanion.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmSand
                )
            }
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
                    .background(
                        Brush.linearGradient(
                            listOf(tableFinish.feltTop, tableFinish.feltBottom)
                        )
                    )
                    .border(
                        1.5.dp,
                        tableFinish.brassTrim.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                MiniCardGameEmblemCanvas(
                    game = game,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 7.dp)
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
 * Draws a miniature card table for a game's thumbnail: real ranks and suits, card backs that match
 * the ones used in play, empty pile outlines and a little lamp-light on the felt.
 */
private class MiniTablePainter(private val scope: DrawScope, private val textMeasurer: TextMeasurer) {
    private val w = scope.size.width
    private val h = scope.size.height
    private val corner get() = CornerRadius(cardW * 0.14f, cardW * 0.14f)

    /** Card width; every layout sets it from the space available. */
    var cardW = 30f
    val cardH get() = cardW * 1.4f

    init {
        // Lamp-light pooling in the middle of the felt
        scope.drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.35f),
                radius = maxOf(w, h) * 0.75f
            )
        )
    }

    private fun shadow(x: Float, y: Float, lifted: Boolean = false) = with(scope) {
        val d = if (lifted) cardW * 0.16f else cardW * 0.06f
        drawRoundRect(
            color = Color.Black.copy(alpha = if (lifted) 0.38f else 0.30f),
            topLeft = Offset(x + d * 0.6f, y + d),
            size = Size(cardW, cardH),
            cornerRadius = corner
        )
    }

    fun face(x: Float, y: Float, card: Mini, glow: Color? = null, lifted: Boolean = false, angle: Float = 0f) = with(scope) {
        rotate(angle, pivot = Offset(x + cardW / 2, y + cardH / 2)) {
            shadow(x, y, lifted)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFFFBF1), Color(0xFFF0E4CC)), startY = y, endY = y + cardH),
                topLeft = Offset(x, y),
                size = Size(cardW, cardH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = glow ?: Color(0xFFCBBBA0),
                topLeft = Offset(x, y),
                size = Size(cardW, cardH),
                cornerRadius = corner,
                style = Stroke(width = if (glow != null) cardW * 0.07f else cardW * 0.035f)
            )
            val ink = if (card.red) MiniCardRed else MiniCardBlack
            // Corner index: rank over a small suit
            label(card.rank, x + cardW * 0.10f, y + cardH * 0.04f, cardH * 0.25f, ink, bold = true)
            label(card.suit, x + cardW * 0.11f, y + cardH * 0.27f, cardH * 0.17f, ink)
            // Big suit in the middle (lower right, so the index stays clear when cards overlap)
            labelCentered(card.suit, x + cardW * 0.58f, y + cardH * 0.62f, cardH * 0.42f, ink)
        }
    }

    fun back(x: Float, y: Float, lifted: Boolean = false) = with(scope) {
        shadow(x, y, lifted)
        drawRoundRect(color = Color(0xFFF6ECD7), topLeft = Offset(x, y), size = Size(cardW, cardH), cornerRadius = corner)
        val inset = cardW * 0.09f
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
                drawLine(BrassGold.copy(alpha = 0.22f), Offset(ix + t, iy), Offset(ix + t + ih, iy + ih), strokeWidth = cardW * 0.025f)
                drawLine(BrassGold.copy(alpha = 0.22f), Offset(ix + t + ih, iy), Offset(ix + t, iy + ih), strokeWidth = cardW * 0.025f)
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
        drawOval(
            color = BrassGoldBright,
            topLeft = Offset(x + cardW * 0.32f, y + cardH * 0.36f),
            size = Size(cardW * 0.36f, cardH * 0.28f),
            style = Stroke(width = cardW * 0.04f)
        )
        drawCircle(BrassGoldBright, radius = cardW * 0.06f, center = Offset(x + cardW / 2, y + cardH / 2))
    }

    /** An empty pile: brass outline with an optional faint letter (A for a Foundation). */
    fun slot(x: Float, y: Float, letter: String? = null) = with(scope) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(x, y),
            size = Size(cardW, cardH),
            cornerRadius = corner
        )
        drawRoundRect(
            color = BrassGold.copy(alpha = 0.55f),
            topLeft = Offset(x, y),
            size = Size(cardW, cardH),
            cornerRadius = corner,
            style = Stroke(
                width = cardW * 0.035f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cardW * 0.12f, cardW * 0.08f))
            )
        )
        if (letter != null) labelCentered(letter, x + cardW / 2, y + cardH / 2, cardH * 0.32f, BrassGold.copy(alpha = 0.55f))
    }

    /** A face-down pile with a little depth, like the Stock. */
    fun deck(x: Float, y: Float, depth: Int = 3) {
        for (i in depth - 1 downTo 0) back(x - i * cardW * 0.05f, y - i * cardW * 0.05f)
    }

    private fun label(text: String, x: Float, y: Float, heightPx: Float, color: Color, bold: Boolean = false) = with(scope) {
        val layout = textMeasurer.measure(
            text,
            TextStyle(
                color = color,
                fontSize = (heightPx * 0.82f).toSp(),
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                fontFamily = if (bold) PlayfairDisplayFont else null,
                lineHeight = (heightPx * 0.9f).toSp()
            )
        )
        drawText(layout, topLeft = Offset(x, y))
    }

    private fun labelCentered(text: String, cx: Float, cy: Float, heightPx: Float, color: Color) = with(scope) {
        val layout = textMeasurer.measure(
            text,
            TextStyle(color = color, fontSize = (heightPx * 0.82f).toSp(), lineHeight = (heightPx * 0.9f).toSp())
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

    /** Draws [content] laid out from y = 0, moved down so it sits in the middle of the felt. */
    private fun centred(contentH: Float, content: () -> Unit) {
        scope.translate(top = ((h - contentH) / 2f).coerceAtLeast(0f)) { content() }
    }

    // ---- The six tables ----

    fun klondike() {
        // Six columns rather than seven, so the cards are big enough to read
        val hiddenStepR = 0.13f
        val faceStepR = 0.30f
        val heightInCards = 1.16f + 2 * hiddenStepR + faceStepR + 1f
        cardW = minOf(w / 7.1f, h / (heightInCards * 1.4f))
        val xs = row(6, 0.18f)
        centred(cardH * heightInCards) {
            deck(xs[0], 0f)
            face(xs[1], 0f, mini("7♣"))
            face(xs[3], 0f, mini("A♥"), glow = HintGlow)
            face(xs[4], 0f, mini("2♠"))
            slot(xs[5], 0f, "A")
            val tabTop = cardH * 1.16f
            val runs = listOf(listOf("K♠", "Q♥"), listOf("9♦"), listOf("J♣", "10♥"), listOf("6♠"), listOf("8♥", "7♠"), listOf("5♣", "4♥"))
            val hidden = listOf(0, 1, 2, 2, 1, 2)
            for (c in 0..5) {
                var y = tabTop
                repeat(hidden[c]) { back(xs[c], y); y += cardH * hiddenStepR }
                runs[c].forEach { code -> face(xs[c], y, mini(code)); y += cardH * faceStepR }
            }
        }
    }

    fun freeCell() {
        val stepR = 0.30f
        val heightInCards = 1.16f + 3 * stepR + 1f
        cardW = minOf(w / 9.3f, h / (heightInCards * 1.4f))
        val xs = row(8, 0.16f)
        centred(cardH * heightInCards) {
            // Four Free Cells (one in use), four Foundations
            slot(xs[0], 0f)
            face(xs[1], 0f, mini("7♦"))
            slot(xs[2], 0f)
            slot(xs[3], 0f)
            face(xs[4], 0f, mini("A♠"))
            face(xs[5], 0f, mini("2♥"), glow = HintGlow)
            slot(xs[6], 0f, "A")
            slot(xs[7], 0f, "A")
            // All 52 face-up: deep open cascades
            val tabTop = cardH * 1.16f
            val cols = listOf(
                listOf("9♣", "K♥", "8♦", "Q♣"), listOf("4♠", "J♦", "10♣", "6♦"), listOf("Q♠", "3♦", "6♥", "5♠"),
                listOf("5♣", "9♥", "8♠", "J♥"), listOf("2♣", "Q♥", "J♠", "10♦"), listOf("7♥", "4♦", "3♣", "K♠"),
                listOf("10♠", "6♠", "5♥", "4♣"), listOf("K♣", "8♥", "7♣", "9♦")
            )
            cols.forEachIndexed { c, cards -> cards.forEachIndexed { i, code -> face(xs[c], tabTop + i * cardH * stepR, mini(code)) } }
        }
    }

    fun pyramid() {
        val rowStepR = 0.47f
        val heightInCards = 4 * rowStepR + 1f
        cardW = minOf(w / 7.6f, h / (heightInCards * 1.4f))
        val rows = listOf(
            listOf("6♣"),
            listOf("9♥", "K♠"),
            listOf("2♦", "J♣", "4♥"),
            listOf("Q♠", "8♦", "3♣", "10♥"),
            listOf("5♠", "7♦", "A♣", "6♥", "9♠")
        )
        val pyramidCx = w * 0.40f
        centred(cardH * heightInCards) {
            rows.forEachIndexed { r, cards ->
                val xs = row(cards.size, 0.12f, pyramidCx)
                cards.forEachIndexed { c, code ->
                    // A 7 and a 6 on the open base row add up to 13: shown as the pair to play
                    val glow = if (r == 4 && (code == "7♦" || code == "6♥")) HintGlow else null
                    face(xs[c], r * cardH * rowStepR, mini(code), glow = glow)
                }
            }
            // Stock and Waste off to the side
            val sideX = w * 0.87f - cardW / 2
            deck(sideX, cardH * 0.1f)
            face(sideX, cardH * 1.3f, mini("K♦"))
        }
    }

    fun triPeaks() {
        val rowStepR = 0.42f
        val heightInCards = 3 * rowStepR + 1f + 0.12f + 1f
        cardW = minOf(w / 10.4f, h / (heightInCards * 1.4f))
        val step = cardW * 1.0f
        val baseCards = listOf("4♣", "9♦", "J♠", "3♥", "8♣", "Q♦", "6♠", "10♥", "2♣", "7♦")
        val rowsX = listOf(
            listOf(1.5f, 4.5f, 7.5f),
            listOf(1f, 2f, 4f, 5f, 7f, 8f),
            listOf(0.5f, 1.5f, 2.5f, 3.5f, 4.5f, 5.5f, 6.5f, 7.5f, 8.5f)
        )
        fun xAt(p: Float) = w / 2 + (p - 4.5f) * step - cardW / 2
        centred(cardH * heightInCards) {
            // Three peaks of face-down cards on a face-up bottom row
            rowsX.forEachIndexed { r, positions -> positions.forEach { p -> back(xAt(p), r * cardH * rowStepR) } }
            baseCards.forEachIndexed { i, code ->
                // 8 and 10 are one away from the Active 9: playable, so they glow
                val glow = if (code == "8♣" || code == "10♥") HintGlow else null
                face(xAt(i.toFloat()), 3 * cardH * rowStepR, mini(code), glow = glow)
            }
            // Stock and the Active Card below
            val belowY = 3 * cardH * rowStepR + cardH * 1.12f
            deck(w / 2 - cardW * 1.8f, belowY)
            face(w / 2 + cardW * 0.5f, belowY, mini("9♠"), glow = BrassGoldBright)
        }
    }

    fun yukon() {
        val hiddenStepR = 0.12f
        val faceStepR = 0.27f
        val heightInCards = 3 * hiddenStepR + 3 * faceStepR + 1f + 0.15f
        cardW = minOf(w / 7.1f, h / (heightInCards * 1.4f))
        val xs = row(6, 0.18f)
        val cols = listOf(
            0 to listOf("K♥", "Q♣"), 1 to listOf("9♣", "8♥", "4♠"), 2 to listOf("J♦", "10♠", "6♣"),
            3 to listOf("Q♣", "J♥", "10♣"), 2 to listOf("7♦", "3♠", "2♥"), 3 to listOf("8♠", "5♦", "Q♠")
        )
        centred(cardH * heightInCards) {
            cols.forEachIndexed { c, (hidden, cards) ->
                var y = 0f
                repeat(hidden) { back(xs[c], y); y += cardH * hiddenStepR }
                cards.forEach { code -> face(xs[c], y, mini(code)); y += cardH * faceStepR }
            }
            // A whole group lifted at once (Yukon's trick): 9♦ with everything on it, mid-flight
            val lx = (xs[2] + xs[3]) / 2 + cardW * 0.15f
            val ly = cardH * 0.55f
            listOf("9♦", "8♣", "7♥").forEachIndexed { i, code ->
                face(lx, ly + i * cardH * faceStepR, mini(code), glow = if (i == 0) HintGlow else null, lifted = true, angle = -7f)
            }
        }
    }

    fun acesUp() {
        val stepR = 0.27f
        val heightInCards = 2 * stepR + 1f
        cardW = minOf(w / 6.9f, h / (heightInCards * 1.4f))
        val xs = row(4, 0.28f, w * 0.40f)
        val piles = listOf(listOf("A♠"), listOf("9♥", "A♥"), listOf("A♦"), listOf("Q♣", "5♣", "A♣"))
        centred(cardH * heightInCards) {
            piles.forEachIndexed { p, cards ->
                cards.forEachIndexed { i, code ->
                    face(xs[p], i * cardH * stepR, mini(code), glow = if (i == cards.lastIndex) BrassGoldBright else null)
                }
            }
            // The Stock waiting to deal four more
            deck(w * 0.89f - cardW / 2, cardH * 0.25f, depth = 4)
        }
    }
}
