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
    totalTally: SessionTally,
    onQuickPlaySignature: () -> Unit,
    onOpenCompanions: () -> Unit,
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

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = tableFinish.feltBottom.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, tableFinish.brassTrim.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BrassGoldBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "6-IN-1 SOLO CARD PACK",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmIvory,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (totalTally.deals > 0) {
                        Surface(
                            color = Color(0xCC241914),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${totalTally.wins} Cleared · ${totalTally.deals} Deals",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onQuickPlaySignature,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("hero_quick_play_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = ParlorEspresso
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Deal ${selectedCompanion.signatureGame.title}", style = MaterialTheme.typography.labelLarge)
                        }

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenCompanions)
                                .testTag("hero_change_companion_chip"),
                            color = Color(0xCC241914),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WarmIvory.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(selectedCompanion.portraitRes),
                                    contentDescription = stringResource(R.string.cd_companion_portrait),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, BrassGold, CircleShape)
                                )
                                Text(
                                    text = "Mentors",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WarmIvory
                                )
                            }
                        }
                    }
                }
            }
        }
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
                    .height(92.dp)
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
                        .padding(10.dp)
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
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        fun drawMiniCard(
            x: Float,
            y: Float,
            cw: Float,
            ch: Float,
            angle: Float = 0f,
            isBack: Boolean = false,
            accent: Color = BrassGold,
            pipColor: Color? = null
        ) {
            rotate(degrees = angle, pivot = Offset(x + cw / 2f, y + ch / 2f)) {
                drawRoundRect(
                    color = Color(0x44000000),
                    topLeft = Offset(x + 1.5f, y + 2.5f),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = if (isBack) Color(0xFF7B1B22) else PieceIvory,
                    topLeft = Offset(x, y),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(x, y),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(5f, 5f),
                    style = Stroke(width = 1.4f)
                )
                if (isBack) {
                    drawRoundRect(
                        color = BrassGold.copy(alpha = 0.6f),
                        topLeft = Offset(x + 3f, y + 3f),
                        size = Size((cw - 6f).coerceAtLeast(2f), (ch - 6f).coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(3f, 3f),
                        style = Stroke(width = 1f)
                    )
                } else if (pipColor != null) {
                    drawCircle(pipColor, radius = minOf(cw, ch) * 0.17f, center = Offset(x + cw / 2f, y + ch / 2f))
                }
            }
        }

        when (game) {
            CardGameType.KLONDIKE -> {
                // Classic staircase of 5 ascending Klondike columns
                val cw = (w * 0.16f).coerceAtMost(h * 0.36f)
                val ch = cw * 1.4f
                val gap = cw * 0.24f
                val totalW = cw * 5 + gap * 4
                val sx = cx - totalW / 2f
                val sy = cy - h * 0.40f
                for (col in 0..4) {
                    val x = sx + col * (cw + gap)
                    for (r in 0..col) {
                        val y = sy + r * (ch * 0.28f)
                        val isTop = r == col
                        drawMiniCard(
                            x, y, cw, ch,
                            isBack = !isTop,
                            accent = if (isTop) BrassGoldBright else BrassGold,
                            pipColor = if (isTop) (if (col % 2 == 0) PieceCrimson else PieceObsidian) else null
                        )
                    }
                }
            }
            CardGameType.FREECELL -> {
                // 4 brass FreeCell frames atop 4 open alternating columns
                val cw = (w * 0.17f).coerceAtMost(h * 0.34f)
                val ch = cw * 1.35f
                val gap = cw * 0.32f
                val totalW = cw * 4 + gap * 3
                val sx = cx - totalW / 2f
                val topY = cy - h * 0.44f
                for (i in 0..3) {
                    val x = sx + i * (cw + gap)
                    drawRoundRect(
                        color = BrassGold.copy(alpha = 0.7f),
                        topLeft = Offset(x, topY),
                        size = Size(cw, ch * 0.56f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1.4f)
                    )
                    if (i == 1) {
                        drawMiniCard(x, topY, cw, ch * 0.56f, accent = LegalMoveGlow, pipColor = PieceCrimson)
                    }
                    // Two open cascade cards below
                    val by = topY + ch * 0.72f
                    drawMiniCard(x, by, cw, ch, pipColor = if (i % 2 == 0) PieceObsidian else PieceCrimson)
                    drawMiniCard(x, by + ch * 0.36f, cw, ch, accent = BrassGoldBright, pipColor = if (i % 2 == 0) PieceCrimson else PieceObsidian)
                }
            }
            CardGameType.PYRAMID -> {
                // Crisp 4-row triangular pyramid of cards
                val cw = (w * 0.16f).coerceAtMost(h * 0.32f)
                val ch = cw * 1.32f
                val gap = cw * 0.16f
                val rowStep = ch * 0.44f
                val totalH = rowStep * 3 + ch
                val sy = cy - totalH / 2f
                for (row in 0..3) {
                    val count = row + 1
                    val rowW = count * cw + (count - 1) * gap
                    val rx = cx - rowW / 2f
                    for (c in 0 until count) {
                        val isBase = row == 3
                        drawMiniCard(
                            rx + c * (cw + gap),
                            sy + row * rowStep,
                            cw,
                            ch,
                            accent = if (isBase && (c == 1 || c == 2)) HintGlow else BrassGold,
                            pipColor = if ((row + c) % 2 == 0) PieceCrimson else PieceObsidian
                        )
                    }
                }
            }
            CardGameType.TRIPEAKS -> {
                // Three miniature emerald peaks + glowing streak base
                val cw = (w * 0.14f).coerceAtMost(h * 0.30f)
                val ch = cw * 1.32f
                val peakCenters = listOf(cx - cw * 2.15f, cx, cx + cw * 2.15f)
                val topY = cy - h * 0.38f
                peakCenters.forEachIndexed { pIdx, px ->
                    drawMiniCard(px - cw / 2f, topY, cw, ch, isBack = pIdx != 1, accent = BrassGoldBright, pipColor = PieceCrimson)
                    drawMiniCard(px - cw * 1.02f, topY + ch * 0.56f, cw, ch, isBack = false, accent = LegalMoveGlow, pipColor = PieceObsidian)
                    drawMiniCard(px + cw * 0.02f, topY + ch * 0.56f, cw, ch, isBack = false, accent = LegalMoveGlow, pipColor = PieceCrimson)
                }
            }
            CardGameType.YUKON -> {
                // Lifted glowing multi-card group arching from one stack onto another
                val cw = (w * 0.20f).coerceAtMost(h * 0.44f)
                val ch = cw * 1.38f
                // Left base stack
                drawMiniCard(cx - cw * 1.55f, cy - ch * 0.45f, cw, ch, isBack = true)
                drawMiniCard(cx - cw * 1.55f, cy - ch * 0.15f, cw, ch, pipColor = PieceObsidian)
                // Right lifted angled group of 3 cards
                drawMiniCard(cx + cw * 0.15f, cy - ch * 0.55f, cw, ch, angle = 8f, accent = BrassGoldBright, pipColor = PieceCrimson)
                drawMiniCard(cx + cw * 0.30f, cy - ch * 0.25f, cw, ch, angle = 8f, accent = BrassGoldBright, pipColor = PieceObsidian)
                drawMiniCard(cx + cw * 0.45f, cy + ch * 0.05f, cw, ch, angle = 8f, accent = HintGlow, pipColor = PieceCrimson)
            }
            CardGameType.ACES_UP -> {
                // Four shining Aces fanned side-by-side in victory
                val cw = (w * 0.19f).coerceAtMost(h * 0.48f)
                val ch = cw * 1.4f
                val gap = cw * 0.22f
                val totalW = cw * 4 + gap * 3
                val sx = cx - totalW / 2f
                val sy = cy - ch / 2f
                val colors = listOf(PieceObsidian, PieceCrimson, PieceObsidian, PieceCrimson)
                for (i in 0..3) {
                    drawMiniCard(
                        sx + i * (cw + gap),
                        sy + (if (i % 2 == 0) -3f else 3f),
                        cw,
                        ch,
                        angle = (i - 1.5f) * 4f,
                        accent = BrassGoldBright,
                        pipColor = colors[i]
                    )
                }
            }
        }
    }
}
