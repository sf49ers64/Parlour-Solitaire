package com.example.ui.cards

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PlayingCard
import com.example.engine.Rank
import com.example.engine.Suit
import com.example.ui.theme.*

fun suitInkColor(suit: Suit, fourColorDeck: Boolean): Color = when {
    !fourColorDeck -> if (suit.isRed) Color(0xFFB5222A) else Color(0xFF1D1815)
    suit == Suit.HEARTS -> Color(0xFFB5222A)
    suit == Suit.DIAMONDS -> Color(0xFF1A549C)
    suit == Suit.CLUBS -> Color(0xFF186E42)
    else -> Color(0xFF1D1815)
}

@Composable
fun FeltTableFrame(
    modifier: Modifier = Modifier,
    minHeight: Dp = Dp.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val finish = LocalTableFinish.current
    val heightMod = if (minHeight != Dp.Unspecified) Modifier.heightIn(min = minHeight) else Modifier
    val innerFeltMinHeight = if (minHeight != Dp.Unspecified) (minHeight - 10.dp).coerceAtLeast(0.dp) else Dp.Unspecified
    val innerHeightMod = if (innerFeltMinHeight != Dp.Unspecified) Modifier.heightIn(min = innerFeltMinHeight) else Modifier

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .then(heightMod)
            .cardTableOrigin(),
        shape = RoundedCornerShape(24.dp),
        color = finish.frameOuter,
        border = BorderStroke(2.dp, finish.brassTrim.copy(alpha = 0.72f)),
        shadowElevation = 10.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp)
                .then(innerHeightMod)
                .clip(RoundedCornerShape(19.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(finish.feltTop, finish.feltBottom)
                    )
                )
                .border(1.2.dp, finish.brassTrim.copy(alpha = 0.35f), RoundedCornerShape(19.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
fun ParlorBrassDivider(
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        finish.brassTrim.copy(alpha = 0.55f),
                        finish.brassTrim.copy(alpha = 0.55f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
fun PlayingCardView(
    card: PlayingCard,
    fourColorDeck: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 80.dp,
    isPlayable: Boolean = true,
    isSelected: Boolean = false,
    isHinted: Boolean = false,
    isHighlighted: Boolean = false,
    dimWhenUnplayable: Boolean = true,
    badgeColor: Color? = null,
    badgeText: String? = null,
    animateMoves: Boolean = true, // false for decorative copies, e.g. the card left showing under a new one
    onClick: (() -> Unit)? = null
) {
    val inkColor = suitInkColor(card.suit, fourColorDeck)
    val lift by animateDpAsState(
        targetValue = when {
            isSelected -> (-6).dp
            isHinted -> (-4).dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 460f),
        label = "card_lift"
    )
    val borderColor = when {
        isHinted -> HintGlow
        isSelected -> BrassGoldBright
        isHighlighted -> LegalMoveGlow
        badgeColor != null -> badgeColor
        else -> Color(0xFFCBBBA0)
    }
    val borderWidth = if (isSelected || isHinted || isHighlighted || badgeColor != null) 2.2.dp else 1.dp
    val isDimmed = !(isPlayable || isSelected || isHinted || !dimWhenUnplayable)
    val cornerRadius = (width.value * 0.14f).dp.coerceIn(6.dp, 11.dp)
    val ultraCompact = width < 52.dp
    val compact = width < 62.dp

    Box(
        modifier = modifier
            .cardMotion(if (animateMoves) card.id else null, faceUp = true)
            .offset(y = lift)
            .size(width = width, height = height)
            .shadow(elevation = if (isSelected || isHinted) 8.dp else 3.dp, shape = RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            // Cards that can't be played yet are shaded but stay solid (see-through cards let the
            // felt and the cards behind show through)
            .drawWithContent {
                drawContent()
                if (isDimmed) drawRect(Color(0xFF1B120C).copy(alpha = 0.38f))
            }
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFBF1), Color(0xFFF3E8D2))
                )
            )
            .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
            .then(
                if (onClick != null) Modifier.clickable(enabled = isPlayable || isSelected, onClick = onClick)
                else Modifier
            )
            .testTag("card_${card.id}")
    ) {
        // Subtle antique inner hairline frame
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .border(0.6.dp, Color(0x33B09A76), RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp)))
        )

        if (ultraCompact) {
            // Crisp single-line header strip so overlapping solitaire cascades stay 100% legible
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.rank.label,
                    color = inkColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 12.sp
                )
                Text(
                    text = card.suit.symbol,
                    color = inkColor,
                    fontSize = 11.sp,
                    lineHeight = 12.sp
                )
            }

            // Center emblem
            Text(
                text = if (card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)) "${card.rank.label}${card.suit.symbol}" else card.suit.symbol,
                color = inkColor,
                fontSize = if (card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)) 14.sp else 18.sp,
                fontWeight = if (card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)) FontWeight.Bold else FontWeight.Normal,
                fontFamily = if (card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)) PlayfairDisplayFont else PlusJakartaSansFont,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 8.dp)
            )
        } else {
            val rankSp = if (compact) 12.sp else 14.sp
            val pipSp = if (compact) 11.sp else 13.sp
            val centerSp = when {
                compact -> 20.sp
                card.rank == Rank.ACE -> 28.sp
                else -> 24.sp
            }

            // Top strip: rank left, suit right (clear even when vertically stacked!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 5.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.rank.label,
                    color = inkColor,
                    fontSize = rankSp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = rankSp
                )
                Text(
                    text = card.suit.symbol,
                    color = inkColor,
                    fontSize = pipSp,
                    lineHeight = pipSp
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)) {
                    Surface(
                        color = inkColor.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.8.dp, BrassGold.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = card.rank.label,
                                color = inkColor,
                                fontSize = if (compact) 14.sp else 17.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = PlayfairDisplayFont
                            )
                            Text(
                                text = card.suit.symbol,
                                color = inkColor,
                                fontSize = if (compact) 11.sp else 13.sp
                            )
                        }
                    }
                } else {
                    Text(
                        text = card.suit.symbol,
                        color = inkColor,
                        fontSize = centerSp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (!compact) {
                Text(
                    text = "${card.rank.label}${card.suit.symbol}",
                    color = inkColor.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 5.dp, bottom = 3.dp)
                )
            }
        }

        if (badgeText != null && badgeColor != null) {
            Surface(
                color = badgeColor,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    color = ParlorEspresso,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 80.dp,
    isHinted: Boolean = false,
    motionId: String? = null, // the hidden card's id, so it can be dealt and later flip over
    onClick: (() -> Unit)? = null
) {
    val cornerRadius = (width.value * 0.14f).dp.coerceIn(6.dp, 11.dp)
    Box(
        modifier = modifier
            .cardMotion(motionId, faceUp = false)
            .size(width = width, height = height)
            .shadow(elevation = if (isHinted) 8.dp else 3.dp, shape = RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFFF6ECD7))
            .border(
                width = if (isHinted) 2.2.dp else 1.dp,
                color = if (isHinted) HintGlow else Color(0xFFCBBBA0),
                shape = RoundedCornerShape(cornerRadius)
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            val cr = CornerRadius(5f, 5f)
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFF8C1E26), Color(0xFF5D1117))),
                cornerRadius = cr
            )
            drawRoundRect(
                color = BrassGold.copy(alpha = 0.85f),
                cornerRadius = cr,
                style = Stroke(width = 2f)
            )
            val step = (size.width / 3.8f).coerceAtLeast(9f)
            var y = step
            while (y < size.height - 4f) {
                drawLine(
                    color = BrassGold.copy(alpha = 0.24f),
                    start = Offset(4f, y),
                    end = Offset(size.width - 4f, y),
                    strokeWidth = 1f
                )
                y += step
            }
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rx = size.width * 0.28f
            val ry = size.height * 0.22f
            drawOval(
                color = BrassGold.copy(alpha = 0.35f),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2, ry * 2)
            )
            drawOval(
                color = BrassGoldBright.copy(alpha = 0.85f),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2, ry * 2),
                style = Stroke(width = 1.4f)
            )
            drawCircle(
                color = BrassGoldBright,
                radius = minOf(size.width, size.height) * 0.08f,
                center = Offset(cx, cy)
            )
        }
    }
}

@Composable
fun EmptyCardSlot(
    width: Dp,
    height: Dp,
    label: String = "",
    isHinted: Boolean = false,
    isHighlighted: Boolean = false,
    tag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val cornerRadius = (width.value * 0.14f).dp.coerceIn(6.dp, 11.dp)
    val borderColor = when {
        isHinted -> HintGlow
        isHighlighted -> BrassGoldBright
        else -> BrassGold.copy(alpha = 0.38f)
    }
    Surface(
        modifier = Modifier
            .size(width = width, height = height)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(cornerRadius),
        color = if (isHinted || isHighlighted) BrassGoldContainer.copy(alpha = 0.45f) else ParlorEspresso.copy(alpha = 0.32f),
        border = BorderStroke(if (isHinted || isHighlighted) 2.dp else 1.2.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isHinted) HintGlow else BrassGold.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun CardDeckPile(
    count: Int,
    label: String,
    width: Dp = 56.dp,
    height: Dp = 80.dp,
    emptyText: String = "↺",
    isHinted: Boolean = false,
    enabled: Boolean = true,
    tag: String = "deck_pile",
    stockIds: List<String> = emptyList(), // cards in this deck, so they come out of it when drawn
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = width + 4.dp, height = height + 6.dp)
                .cardStockOrigin(stockIds)
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            if (count > 0) {
                if (count > 8) {
                    Box(
                        modifier = Modifier
                            .offset(x = 3.dp, y = 3.dp)
                            .size(width = width, height = height)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFD5C6A8))
                    )
                }
                if (count > 2) {
                    Box(
                        modifier = Modifier
                            .offset(x = 1.5.dp, y = 1.5.dp)
                            .size(width = width, height = height)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE7DAC0))
                    )
                }
                CardBackView(
                    width = width,
                    height = height,
                    isHinted = isHinted,
                    onClick = if (enabled) onClick else null
                )
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (isHinted) HintGlow else BrassGold.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 2.dp)
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassGoldBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                    )
                }
            } else {
                EmptyCardSlot(
                    width = width,
                    height = height,
                    label = emptyText,
                    isHinted = isHinted,
                    onClick = if (enabled) onClick else null
                )
            }
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isHinted) HintGlow else WarmSand
            )
        }
    }
}
