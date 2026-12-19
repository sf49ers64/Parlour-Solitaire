package com.example.ui.cards

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Remembers where every card was last drawn so that, when a card turns up somewhere new
 * (moved to another pile, drawn from the Stock, dealt at the start of a game), it glides there
 * from where it was instead of jumping. Cards that turn face-up also flip over.
 *
 * Positions are in root (screen) coordinates, keyed by card id, so a card can be followed even
 * when it moves between piles that are drawn by different parts of the layout.
 */
class CardMotionController {
    internal val lastPositions = HashMap<String, Offset>()
    internal val faceDownIds = HashSet<String>()

    /** Where the deck sits (the Stock), or the top of the table for games without one. */
    internal var stockOrigin: Offset? = null
    internal var tableOrigin: Offset? = null

    /** Cards waiting to be dealt, with their place in the dealing order. */
    internal val pendingDeal = HashMap<String, Int>()

    /** Becomes true one frame after the table first appears, so reopening a game doesn't replay moves. */
    internal var ready = false

    // Cards that start moving together (within one frame) are staggered slightly, so a moved run cascades
    private var batchStartMs = -1L
    private var batchCount = 0

    internal fun nextStagger(): Int {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - batchStartMs > 16) {
            batchStartMs = now
            batchCount = 0
        }
        return batchCount++
    }

    /** Cards back in the deck: next time they're drawn they should come out of the deck. */
    internal fun forget(ids: Collection<String>) {
        ids.forEach { lastPositions.remove(it) }
    }

    /**
     * Starts a fresh deal: forgets the previous game's card positions and queues the given cards
     * (in dealing order) to fly out from the deck.
     */
    fun beginDeal(dealOrder: List<String>) {
        lastPositions.clear()
        pendingDeal.clear()
        faceDownIds.clear()
        faceDownIds += dealOrder // every dealt card starts face-down in the deck
        dealOrder.forEachIndexed { i, id -> pendingDeal[id] = i }
        dealGeneration++
    }

    internal fun origin(): Offset? = stockOrigin ?: tableOrigin

    /** Bumped on every new deal so every card starts its animation state afresh. */
    internal var dealGeneration by mutableIntStateOf(0)

    /** How many cards are in flight into each pile; a pile with one is drawn above its neighbours. */
    internal val flyingLayers = mutableStateMapOf<String, Int>()

    internal fun acquireLayer(key: String?) {
        if (key != null) flyingLayers[key] = (flyingLayers[key] ?: 0) + 1
    }

    internal fun releaseLayer(key: String?) {
        if (key == null) return
        val n = (flyingLayers[key] ?: 1) - 1
        if (n <= 0) flyingLayers.remove(key) else flyingLayers[key] = n
    }

    companion object {
        const val DEAL_STAGGER_MS = 38L
        const val DEAL_FLIGHT_MS = 340
        const val MOVE_MS = 260
        const val MOVE_STAGGER_MS = 28L
        const val FLIP_MS = 260
    }
}

val LocalCardMotion = compositionLocalOf<CardMotionController?> { null }

/** The pile a card is drawn in, so the pile can be raised while a card flies into it. */
val LocalCardLayer = compositionLocalOf<String?> { null }

/** Puts cards drawn inside [content] into the pile [key]. Pair with [cardLayer] on the pile's own modifier. */
@Composable
fun CardLayer(key: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCardLayer provides key, content = content)
}

/** Raises this pile above its neighbours while a card is flying into it. */
fun Modifier.cardLayer(key: String): Modifier = composed {
    val controller = LocalCardMotion.current
    val raised = controller != null && (controller.flyingLayers[key] ?: 0) > 0
    this.zIndex(if (raised) 5f else 0f)
}

/** Creates the controller for one table and marks it ready after the first frame. */
@Composable
fun rememberCardMotionController(): CardMotionController {
    val controller = remember { CardMotionController() }
    LaunchedEffect(controller) {
        withFrameNanos { }
        withFrameNanos { }
        controller.ready = true
    }
    return controller
}

/**
 * Marks this element as the deck that dealt and drawn cards come from.
 * @param stockIds the cards currently in the deck, so they come out of it when drawn.
 */
fun Modifier.cardStockOrigin(stockIds: List<String> = emptyList()): Modifier = composed {
    val controller = LocalCardMotion.current
    if (controller == null) {
        this
    } else {
        controller.forget(stockIds)
        // Globally positioned: stays right even when the whole table shifts after first layout
        this.onGloballyPositioned { controller.stockOrigin = it.positionInRoot() }
    }
}

/** Marks the table area; cards are dealt from its top centre when the game has no Stock. */
fun Modifier.cardTableOrigin(): Modifier = composed {
    val controller = LocalCardMotion.current
    if (controller == null) {
        this
    } else {
        this.onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            controller.tableOrigin = Offset(p.x + coords.size.width / 2f - 60f, p.y - 40f)
        }
    }
}

/**
 * Animates a card between the places it is drawn.
 *
 * @param id the card's id; null for card backs that don't stand for a particular card.
 * @param faceUp whether the card is shown face-up here. A card that was last seen face-down flips over.
 */
fun Modifier.cardMotion(id: String?, faceUp: Boolean): Modifier = composed {
    val controller = LocalCardMotion.current
    if (controller == null || id == null) return@composed this

    val scope = rememberCoroutineScope()
    val layer = LocalCardLayer.current
    val generation = controller.dealGeneration
    // State is keyed by card id (and deal): a recycled slot that now shows a different card starts afresh
    val motion = remember(id, generation) {
        CardMotionState(
            onLift = { controller.acquireLayer(layer) },
            onLand = { controller.releaseLayer(layer) }
        ).apply { wasFaceDown = controller.faceDownIds.contains(id) }
    }

    DisposableEffect(id, generation) {
        onDispose {
            // Remember where the card was actually showing, mid-flight included
            motion.restPosition?.let { rest ->
                controller.lastPositions[id] = rest + motion.currentOffset()
            }
            motion.job?.cancel()
            motion.settle()
        }
    }

    // Record which way up the card was last shown
    if (faceUp) controller.faceDownIds.remove(id) else controller.faceDownIds.add(id)

    this
        .onPlaced { coords ->
            val target = coords.positionInRoot()
            val previousRest = motion.restPosition
            motion.restPosition = target

            if (previousRest == null) {
                // First time this card is drawn here
                val dealIndex = controller.pendingDeal.remove(id)
                val known = controller.lastPositions[id]
                when {
                    dealIndex != null -> {
                        // The deck's position may not be known yet on the very first frame, so the
                        // card waits hidden and reads it when its turn comes
                        motion.start(
                            scope = scope,
                            from = null,
                            fromLater = {
                                // Use where the card sits now: the table may have shifted since first layout
                                val rest = motion.restPosition ?: target
                                (controller.origin() ?: Offset(rest.x, rest.y - 900f)) - rest
                            },
                            delayMs = dealIndex * CardMotionController.DEAL_STAGGER_MS,
                            durationMs = CardMotionController.DEAL_FLIGHT_MS,
                            flip = faceUp
                        )
                    }
                    !controller.ready -> Unit // table just opened: show cards where they are
                    known != null && known != target -> {
                        motion.start(
                            scope = scope,
                            from = known - target,
                            delayMs = controller.nextStagger() * CardMotionController.MOVE_STAGGER_MS,
                            durationMs = CardMotionController.MOVE_MS,
                            flip = faceUp && motion.wasFaceDown
                        )
                    }
                    known == null && controller.stockOrigin != null -> {
                        // Never seen before: it came off the Stock
                        motion.start(
                            scope = scope,
                            from = controller.stockOrigin!! - target,
                            delayMs = controller.nextStagger() * CardMotionController.MOVE_STAGGER_MS,
                            durationMs = CardMotionController.MOVE_MS,
                            flip = faceUp
                        )
                    }
                    faceUp && motion.wasFaceDown -> motion.startFlip(scope)
                }
            } else if (previousRest != target && controller.ready) {
                // Same card, same pile, new spot (e.g. a pile re-spacing): slide over
                motion.start(
                    scope = scope,
                    from = previousRest + motion.currentOffset() - target,
                    delayMs = 0,
                    durationMs = CardMotionController.MOVE_MS,
                    flip = false
                )
            }
            controller.lastPositions[id] = target
        }
        .onGloballyPositioned { coords ->
            // The table (or the screen) moved around this card without the card itself moving
            // within its pile: just keep the stored position current, no animation
            if (motion.restPosition != null) {
                val p = coords.positionInRoot()
                motion.restPosition = p
                controller.lastPositions[id] = p
            }
        }
        .zIndex(if (motion.flying) 10f else 0f)
        // Two layers: the outer one carries the card across the table, the inner one turns it
        // over. Keeping them apart stops the turn from mirroring the slide.
        .graphicsLayer {
            alpha = if (motion.hidden) 0f else 1f
            val off = motion.currentOffset()
            translationX = off.x
            translationY = off.y
            if (motion.flying) {
                // Rise slightly off the table mid-flight
                val lift = 1f + 0.06f * motion.liftAmount()
                scaleX = lift
                scaleY = lift
            }
        }
        .graphicsLayer {
            rotationY = motion.flipAngle
            cameraDistance = 12f * density
        }
        .drawWithContent {
            // Past 90 degrees we're looking at the back of the card
            if (motion.flipAngle > 90f) drawCardBack() else drawContent()
        }
}

private class CardMotionState(
    private val onLift: () -> Unit,
    private val onLand: () -> Unit
) {
    var restPosition: Offset? = null
    var from by mutableStateOf(Offset.Zero)
    var progress by mutableFloatStateOf(1f)
    var flipAngle by mutableFloatStateOf(0f)
    var flying by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var wasFaceDown = false
    var job: Job? = null
    private var generation = 0
    private var holdingLayer = false

    fun currentOffset(): Offset = from * (1f - progress)

    /** 0 at either end of the flight, 1 in the middle: used to lift the card off the table. */
    fun liftAmount(): Float = (1f - kotlin.math.abs(progress * 2f - 1f))

    /**
     * @param from where the card starts, relative to where it belongs; or null with [fromLater]
     *   to keep it hidden and work out the start point when the flight begins.
     */
    fun start(
        scope: kotlinx.coroutines.CoroutineScope,
        from: Offset?,
        delayMs: Long,
        durationMs: Int,
        flip: Boolean,
        fromLater: (() -> Offset)? = null
    ) {
        val gen = ++generation
        job?.cancel()
        // Set synchronously so the card never shows at its destination before taking off
        if (from != null) this.from = from else hidden = true
        progress = 0f
        flying = true
        if (flip) flipAngle = 180f
        if (!holdingLayer) {
            holdingLayer = true
            onLift()
        }
        job = scope.launch {
            try {
                if (delayMs > 0) delay(delayMs)
                if (fromLater != null) {
                    withFrameNanos { } // let the table finish laying out
                    this@CardMotionState.from = fromLater()
                    hidden = false
                }
                if (flip) {
                    launch {
                        // Turn over during the second half of the flight
                        delay((durationMs * 0.35f).toLong())
                        animate(180f, 0f, animationSpec = tween(CardMotionController.FLIP_MS, easing = FastOutSlowInEasing)) { v, _ ->
                            flipAngle = v
                        }
                    }
                }
                animate(0f, 1f, animationSpec = tween(durationMs, easing = FastOutSlowInEasing)) { v, _ ->
                    progress = v
                }
            } finally {
                // Only the newest animation tidies up; a replaced one leaves the new flight alone
                if (gen == generation) settle()
            }
        }
    }

    fun startFlip(scope: kotlinx.coroutines.CoroutineScope) {
        val gen = ++generation
        job?.cancel()
        flipAngle = 180f
        job = scope.launch {
            try {
                animate(180f, 0f, animationSpec = tween(CardMotionController.FLIP_MS, easing = FastOutSlowInEasing)) { v, _ ->
                    flipAngle = v
                }
            } finally {
                if (gen == generation) settle()
            }
        }
    }

    /** Lands the card where it belongs (also used when the animation is cut short). */
    fun settle() {
        hidden = false
        progress = 1f
        flipAngle = 0f
        flying = false
        if (holdingLayer) {
            holdingLayer = false
            onLand()
        }
    }
}

/** A simplified card back (matches CardBackView) shown while a card is turning over. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCardBack() {
    val outer = (size.width * 0.14f).coerceIn(6f * density, 11f * density)
    drawRoundRect(color = Color(0xFFF6ECD7), cornerRadius = CornerRadius(outer, outer))
    drawRoundRect(
        color = Color(0xFFCBBBA0),
        cornerRadius = CornerRadius(outer, outer),
        style = Stroke(width = 1f * density)
    )
    val inset = 3f * density
    val inner = Size(size.width - inset * 2, size.height - inset * 2)
    val cr = CornerRadius(5f, 5f)
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF8C1E26), Color(0xFF5D1117))),
        topLeft = Offset(inset, inset),
        size = inner,
        cornerRadius = cr
    )
    drawRoundRect(
        color = BrassGold.copy(alpha = 0.85f),
        topLeft = Offset(inset, inset),
        size = inner,
        cornerRadius = cr,
        style = Stroke(width = 2f)
    )
    val cx = size.width / 2f
    val cy = size.height / 2f
    val rx = inner.width * 0.28f
    val ry = inner.height * 0.22f
    drawOval(
        color = BrassGoldBright.copy(alpha = 0.85f),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2, ry * 2),
        style = Stroke(width = 1.4f)
    )
    drawCircle(color = BrassGoldBright, radius = minOf(inner.width, inner.height) * 0.08f, center = Offset(cx, cy))
}
