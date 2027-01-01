package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.platform.PlatformBackHandler
import com.example.resources.Res
import com.example.resources.cd_back_button
import com.example.resources.cd_hint_button
import com.example.resources.cd_restart_button
import com.example.resources.cd_rules_button
import com.example.resources.cd_undo_button
import com.example.ui.cards.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveTableState
import com.example.viewmodel.ParlorUiState
import com.example.viewmodel.ParlorViewModel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveGameTableScreen(
    uiState: ParlorUiState,
    activeTable: ActiveTableState,
    viewModel: ParlorViewModel,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val haptic = LocalHapticFeedback.current
    val settings = uiState.settings

    fun triggerTapHaptic() {
        if (settings.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // Leaving or re-dealing mid-game throws the current deal away, so ask first
    val gameInProgress = activeTable.outcome == GameOutcome.ONGOING && activeTable.moves > 0
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }

    fun requestLeave() {
        if (gameInProgress) confirmLeave = true else viewModel.exitToParlor()
    }

    fun requestRestart() {
        if (gameInProgress) confirmRestart = true else viewModel.restartActiveGame()
    }

    PlatformBackHandler {
        requestLeave()
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave this game?") },
            text = { Text("Your current deal will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        viewModel.exitToParlor()
                    },
                    modifier = Modifier.testTag("confirm_leave_button")
                ) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("Keep playing") }
            }
        )
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Deal a new game?") },
            text = { Text("Your current deal will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRestart = false
                        viewModel.restartActiveGame()
                    },
                    modifier = Modifier.testTag("confirm_restart_button")
                ) { Text("New deal") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestart = false }) { Text("Keep playing") }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = activeTable.gameType.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { requestLeave() },
                        modifier = Modifier.testTag("game_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(Res.string.cd_back_button),
                            tint = WarmIvory
                        )
                    }
                },
                actions = {
                    val canUndo = uiState.undoStack.isNotEmpty()
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.undoMove()
                        },
                        enabled = canUndo,
                        modifier = Modifier.testTag("action_undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(Res.string.cd_undo_button),
                            tint = if (canUndo) WarmIvory else WarmSand.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            requestRestart()
                        },
                        modifier = Modifier.testTag("action_restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(Res.string.cd_restart_button),
                            tint = WarmIvory
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleQuickSetupSheet(true) },
                        modifier = Modifier.testTag("game_setup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Table & mentor setup",
                            tint = WarmIvory
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleRulebookSheet(true) },
                        modifier = Modifier.testTag("game_rules_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = stringResource(Res.string.cd_rules_button),
                            tint = WarmIvory
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ParlorEspresso.copy(alpha = 0.88f)
                )
            )
        }
    ) { innerPadding ->
        val density = LocalDensity.current
        var topChromeHeight by remember(settings.showCompanionSupport) {
            mutableStateOf(if (settings.showCompanionSupport) 118.dp else 44.dp)
        }
        // Keep the bottom status ribbon at a constant 2-line height so switching between 1-line and
        // 2-line status notes never resizes or shifts the playing table.
        val ribbonLineHeight = MaterialTheme.typography.labelLarge.lineHeight
        val fixedRibbonHeight = with(density) {
            (if (ribbonLineHeight.isSp) ribbonLineHeight.toDp() else 20.dp) * 2 + 14.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(tableFinish.feltTop, tableFinish.feltBottom, ParlorEspresso)
                    )
                )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val viewportHeight = maxHeight
                // Outer vertical padding (16dp) + inter-section gaps (18dp) + bottom cushion (6dp)
                val availableTableHeight = (viewportHeight - topChromeHeight - fixedRibbonHeight - 40.dp)
                    .coerceAtLeast(340.dp)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                val measured = with(density) { size.height.toDp() }
                                if (measured > 0.dp) topChromeHeight = measured
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        if (settings.showCompanionSupport) {
                            CompanionSupportPlaque(
                                companion = settings.selectedCompanionId,
                                message = uiState.companionNote,
                                isHintNote = uiState.isHintNote,
                                isComputingHint = uiState.isComputingHint,
                                canAskHint = activeTable.outcome == GameOutcome.ONGOING,
                                onAskHint = {
                                    triggerTapHaptic()
                                    viewModel.requestHint()
                                },
                                onSwitchCompanion = { viewModel.toggleQuickSetupSheet(true) }
                            )
                        }

                        SolitaireTelemetryPlaque(
                            activeTable = activeTable,
                            onAutoComplete = {
                                triggerTapHaptic()
                                viewModel.autoCompleteActiveGame()
                            }
                        )
                    }

                    // Cards glide between piles; a new deal flies out of the deck
                    val cardMotion = rememberCardMotionController()
                    var dealtSerial by rememberSaveable { mutableIntStateOf(-1) }
                    if (dealtSerial != uiState.dealSerial) {
                        // Only animate a genuinely fresh deal (not a game reopened after rotation)
                        if (activeTable.moves == 0) cardMotion.beginDeal(dealOrderFor(activeTable))
                        dealtSerial = uiState.dealSerial
                    }

                    // Interactive Single-Player Card Tabletop with centered Outcome overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CompositionLocalProvider(LocalCardMotion provides cardMotion) {
                            when (activeTable) {
                                is ActiveTableState.Klondike -> KlondikeTableView(
                                    state = activeTable.data,
                                    fourColorDeck = settings.fourColorDeck,
                                    availableTableHeight = availableTableHeight,
                                    onTapStock = {
                                        triggerTapHaptic()
                                        viewModel.onKlondikeTapStock()
                                    },
                                    onTapWaste = {
                                        triggerTapHaptic()
                                        viewModel.onKlondikeTapWaste()
                                    },
                                    onTapFoundation = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onKlondikeTapFoundation(idx)
                                    },
                                    onTapTableau = { col, idx ->
                                        triggerTapHaptic()
                                        viewModel.onKlondikeTapTableau(col, idx)
                                    }
                                )
                                is ActiveTableState.FreeCell -> FreeCellTableView(
                                    state = activeTable.data,
                                    fourColorDeck = settings.fourColorDeck,
                                    availableTableHeight = availableTableHeight,
                                    onTapFreeCell = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onFreeCellTapCell(idx)
                                    },
                                    onTapFoundation = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onFreeCellTapFoundation(idx)
                                    },
                                    onTapTableau = { col, idx ->
                                        triggerTapHaptic()
                                        viewModel.onFreeCellTapTableau(col, idx)
                                    }
                                )
                                is ActiveTableState.Pyramid -> PyramidTableView(
                                    state = activeTable.data,
                                    fourColorDeck = settings.fourColorDeck,
                                    availableTableHeight = availableTableHeight,
                                    onTapPyramidCard = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onPyramidTapCard(idx)
                                    },
                                    onTapStock = {
                                        triggerTapHaptic()
                                        viewModel.onPyramidTapStock()
                                    },
                                    onTapWaste = {
                                        triggerTapHaptic()
                                        viewModel.onPyramidTapWaste()
                                    }
                                )
                                is ActiveTableState.TriPeaks -> TriPeaksTableView(
                                    state = activeTable.data,
                                    fourColorDeck = settings.fourColorDeck,
                                    availableTableHeight = availableTableHeight,
                                    onTapSlot = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onTriPeaksTapSlot(idx)
                                    },
                                    onTapStock = {
                                        triggerTapHaptic()
                                        viewModel.onTriPeaksTapStock()
                                    }
                                )
                                is ActiveTableState.Yukon -> YukonTableView(
                                    state = activeTable.data,
                                    fourColorDeck = settings.fourColorDeck,
                                    availableTableHeight = availableTableHeight,
                                    onTapFoundation = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onYukonTapFoundation(idx)
                                    },
                                    onTapTableau = { col, idx ->
                                        triggerTapHaptic()
                                        viewModel.onYukonTapTableau(col, idx)
                                    }
                                )
                                is ActiveTableState.AcesUp -> AcesUpTableView(
                                    state = activeTable.data,
                                    fourColorDeck = settings.fourColorDeck,
                                    availableTableHeight = availableTableHeight,
                                    onTapPile = { idx ->
                                        triggerTapHaptic()
                                        viewModel.onAcesUpTapPile(idx)
                                    },
                                    onDealFour = {
                                        triggerTapHaptic()
                                        viewModel.onAcesUpDealFour()
                                    }
                                )
                            }
                        }

                        // Victory / Out-of-Moves Outcome Banner overlaid directly over the table
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeTable.outcome != GameOutcome.ONGOING,
                            enter = fadeIn() + scaleIn(initialScale = 0.92f),
                            modifier = Modifier.matchParentSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(ParlorEspresso.copy(alpha = 0.56f))
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                GameOutcomeCard(
                                    outcome = activeTable.outcome,
                                    score = activeTable.score,
                                    moves = activeTable.moves,
                                    companion = settings.selectedCompanionId,
                                    canUndo = uiState.undoStack.isNotEmpty(),
                                    onUndo = { viewModel.undoMove() },
                                    onRematch = { viewModel.restartActiveGame() },
                                    onExit = { viewModel.exitToParlor() }
                                )
                            }
                        }
                    }

                    // Fixed-height status ribbon so 1-line vs 2-line messages never shift the table
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(fixedRibbonHeight),
                        color = ParlorEspresso.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, tableFinish.brassTrim.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeTable.statusNote,
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmIvory,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    if (uiState.showRulebookSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleRulebookSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                RulebookContentCard(book = ParlorRulebooks.forGame(activeTable.gameType))
            }
        }
    }

    if (uiState.showQuickSetupSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleQuickSetupSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            QuickTableSetupSheet(
                uiState = uiState,
                isKlondike = activeTable.gameType == CardGameType.KLONDIKE,
                onSelectCompanion = { viewModel.setSelectedCompanion(it) },
                onSelectKlondikeDrawMode = { viewModel.setKlondikeDrawModeAndRedeal(it) },
                onToggleKlondikeFoundationPull = { viewModel.setKlondikeAllowFoundationPull(it) },
                onToggleMusic = { viewModel.setMusicEnabled(it) },
                onSkipTrack = { viewModel.skipToNextGameplayTrack() },
                onToggleSfx = { viewModel.setSfxEnabled(it) },
                onToggleFourColor = { viewModel.setFourColorDeck(it) },
                onClose = { viewModel.toggleQuickSetupSheet(false) }
            )
        }
    }
}

@Composable
private fun CompanionSupportPlaque(
    companion: CompanionId,
    message: String,
    isHintNote: Boolean,
    isComputingHint: Boolean,
    canAskHint: Boolean,
    onAskHint: () -> Unit,
    onSwitchCompanion: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = canAskHint, onClick = onAskHint)
            .testTag("companion_support_plaque"),
        color = if (isHintNote) BrassGoldContainer.copy(alpha = 0.92f) else ParlorMahogany.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isHintNote) 1.6.dp else 1.dp,
            color = if (isHintNote) HintGlow else BrassGold.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onSwitchCompanion),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(companion.portraitRes),
                    contentDescription = companion.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .border(2.dp, if (isHintNote) HintGlow else BrassGold, CircleShape)
                )
                if (isComputingHint) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(52.dp),
                        strokeWidth = 2.dp,
                        color = BrassGoldBright
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = companion.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isHintNote) HintGlow else BrassGoldBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHintNote) "· Hint" else "· Mentor",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmSand.copy(alpha = 0.85f)
                    )
                }
                Text(
                    text = if (message.isNotBlank()) "“$message”" else "Tap Hint anytime for a parlour suggestion.",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = if (isHintNote) FontStyle.Normal else FontStyle.Italic,
                    color = WarmIvory,
                    // Always take three lines so a longer hint doesn't shrink the table and shift the cards
                    minLines = 3,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                modifier = Modifier.alpha(if (canAskHint) 1f else 0.35f),
                color = BrassGold.copy(alpha = 0.22f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = if (canAskHint) stringResource(Res.string.cd_hint_button) else null,
                    tint = BrassGoldBright,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SolitaireTelemetryPlaque(
    activeTable: ActiveTableState,
    onAutoComplete: () -> Unit
) {
    val progressLabel = when (activeTable) {
        is ActiveTableState.Klondike -> "Foundations ${activeTable.data.foundationCount}/52"
        is ActiveTableState.FreeCell -> "Foundations ${activeTable.data.foundationCount}/52"
        is ActiveTableState.Pyramid -> "Pyramid ${activeTable.data.pyramidRemaining} left"
        is ActiveTableState.TriPeaks -> "Cards ${activeTable.data.cardsRemaining} left"
        is ActiveTableState.Yukon -> "Foundations ${activeTable.data.foundationCount}/52"
        is ActiveTableState.AcesUp -> "Cleared ${activeTable.data.discardedCount}/48"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryPill("Score ${activeTable.score}", BrassGoldBright, Modifier.weight(1f))
            TelemetryPill("Moves ${activeTable.moves}", WarmIvory, Modifier.weight(1f))
            TelemetryPill(progressLabel, EmeraldBaizeLight, Modifier.weight(1.25f))
        }

        AnimatedVisibility(visible = activeTable.canAutoComplete) {
            Button(
                onClick = onAutoComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("auto_complete_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrassGold,
                    contentColor = ParlorEspresso
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Auto-Finish Foundations", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TelemetryPill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = ParlorEspresso.copy(alpha = 0.68f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, WarmIvory.copy(alpha = 0.16f))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GameOutcomeCard(
    outcome: GameOutcome,
    score: Int,
    moves: Int,
    companion: CompanionId,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onExit: () -> Unit
) {
    val isWin = outcome == GameOutcome.WON
    val headline = if (isWin) "Table Cleared!" else "No More Moves"
    val sub = if (isWin) {
        "Final score $score in $moves moves — ${companion.displayName} raises a toast!"
    } else {
        "Score $score after $moves moves. Step back with Undo or deal a fresh shuffle!"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("match_outcome_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ParlorMahogany.copy(alpha = 0.97f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        border = BorderStroke(2.dp, if (isWin) BrassGoldBright else BrassGold)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isWin) Icons.Rounded.EmojiEvents else Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = BrassGoldBright
                )
                Text(headline, style = MaterialTheme.typography.headlineSmall, color = WarmIvory)
            }
            Text(
                text = sub,
                style = MaterialTheme.typography.bodyMedium,
                color = WarmSand,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isWin && canUndo) {
                    OutlinedButton(
                        onClick = onUndo,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("outcome_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = WarmIvory, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Undo", color = WarmIvory)
                    }
                } else {
                    OutlinedButton(
                        onClick = onExit,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("outcome_parlor_button")
                    ) {
                        Text("Parlour Hall", color = WarmIvory)
                    }
                }
                Button(
                    onClick = onRematch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("outcome_rematch_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso)
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Deal Again")
                }
            }
        }
    }
}



@Composable
private fun QuickTableSetupSheet(
    uiState: ParlorUiState,
    isKlondike: Boolean,
    onSelectCompanion: (CompanionId) -> Unit,
    onSelectKlondikeDrawMode: (KlondikeDrawMode) -> Unit,
    onToggleKlondikeFoundationPull: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onSkipTrack: () -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onToggleFourColor: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val settings = uiState.settings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Card Table & Mentor Setup", style = MaterialTheme.typography.headlineSmall)

        Text("Parlour Mentor (Hints & Support)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompanionId.entries.forEach { companion ->
                val selected = settings.selectedCompanionId == companion
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCompanion(companion) },
                    modifier = Modifier.weight(1f),
                    colors = goldFilterChipColors(),
                    border = goldFilterChipBorder(selected = selected),
                    label = {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = companion.displayName.substringAfter(" "),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                )
            }
        }

        if (isKlondike) {
            Text("Klondike Stock Draw (deals fresh hand)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KlondikeDrawMode.entries.forEach { mode ->
                    val selected = settings.klondikeDrawMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectKlondikeDrawMode(mode) },
                        modifier = Modifier.weight(1f),
                        colors = goldFilterChipColors(),
                        border = goldFilterChipBorder(selected = selected),
                        label = { Text(mode.label) }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleKlondikeFoundationPull(!settings.klondikeAllowFoundationPull) }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Pull Cards From Foundations",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Allow moving top cards back down to the tableau",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.klondikeAllowFoundationPull,
                    onCheckedChange = onToggleKlondikeFoundationPull
                )
            }
        }

        Text("Audio & Deck Comforts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.musicEnabled,
                onClick = { onToggleMusic(!settings.musicEnabled) },
                modifier = Modifier.weight(1f),
                colors = goldFilterChipColors(),
                border = goldFilterChipBorder(selected = settings.musicEnabled),
                label = { Text("Music") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            FilterChip(
                selected = settings.sfxEnabled,
                onClick = { onToggleSfx(!settings.sfxEnabled) },
                modifier = Modifier.weight(1f),
                colors = goldFilterChipColors(),
                border = goldFilterChipBorder(selected = settings.sfxEnabled),
                label = { Text("SFX") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.sfxEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            FilterChip(
                selected = settings.fourColorDeck,
                onClick = { onToggleFourColor(!settings.fourColorDeck) },
                modifier = Modifier.weight(1f),
                colors = goldFilterChipColors(),
                border = goldFilterChipBorder(selected = settings.fourColorDeck),
                label = { Text("4-Color") }
            )
        }

        if (settings.musicEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Now Playing",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.nowPlayingTrack.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onSkipTrack,
                        modifier = Modifier.testTag("quick_setup_next_track_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next randomized song",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Back to Table")
        }
        Spacer(Modifier.height(6.dp))
    }
}


/** The order cards land on the table when a game is dealt (row by row, as a dealer would). */
private fun dealOrderFor(table: ActiveTableState): List<String> = when (table) {
    is ActiveTableState.Klondike -> buildList {
        val tab = table.data.tableau
        for (row in 0 until (tab.maxOfOrNull { it.size } ?: 0)) {
            for (col in tab.indices) tab[col].getOrNull(row)?.let { add(it.card.id) }
        }
        // Aces that went straight home are dealt last, onto their Foundations
        table.data.foundations.flatten().forEach { add(it.id) }
    }
    is ActiveTableState.FreeCell -> buildList {
        val tab = table.data.tableau
        for (row in 0 until (tab.maxOfOrNull { it.size } ?: 0)) {
            for (col in tab.indices) tab[col].getOrNull(row)?.let { add(it.id) }
        }
        // Aces that went straight home are dealt last, onto their Foundations
        table.data.foundations.flatten().forEach { add(it.id) }
    }
    is ActiveTableState.Yukon -> buildList {
        val tab = table.data.tableau
        for (row in 0 until (tab.maxOfOrNull { it.size } ?: 0)) {
            for (col in tab.indices) tab[col].getOrNull(row)?.let { add(it.card.id) }
        }
    }
    is ActiveTableState.Pyramid -> table.data.pyramid.mapNotNull { it?.id } + table.data.waste.map { it.id }
    is ActiveTableState.TriPeaks -> table.data.slots.mapNotNull { it.card?.id } + table.data.activeCard.id
    is ActiveTableState.AcesUp -> table.data.piles.flatten().map { it.id }
}
