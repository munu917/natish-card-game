package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.model.CardSuit
import com.example.data.model.PlayingCard
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.TrumpOption
import com.example.ui.components.PlayingCardBack
import com.example.ui.components.PlayingCardFront
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldFelt
import com.example.ui.theme.GoldAntique
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class CardLayoutSnapshot(
    val centerInRoot: Offset,
    val widthPx: Float,
    val heightPx: Float,
    val widthDp: Dp,
    val heightDp: Dp
)

@Composable
internal fun PlayableBottomHandTray(
    myCards: List<PlayingCard>,
    selectedCardId: String?,
    illegalCardIds: Set<String> = emptySet(),
    hiddenFlyingCardId: String? = null,
    shakeCardId: String? = null,
    shakePulse: Int = 0,
    onSelectCard: (String) -> Unit,
    onEnsureSelected: (String) -> Unit = { if (selectedCardId != it) onSelectCard(it) },
    onAttemptPlayCard: (PlayingCard, Offset, Float) -> Boolean = { _, _, _ -> false },
    onReportCardLayout: (String, CardLayoutSnapshot) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val playThresholdPx = with(density) { 40.dp.toPx() }
    val flickVelocityThresholdPx = with(density) { 550.dp.toPx() }

    var lastTapCardId by remember { mutableStateOf<String?>(null) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }

    val latestSelectedCardId by rememberUpdatedState(selectedCardId)
    val latestHiddenFlyingCardId by rememberUpdatedState(hiddenFlyingCardId)
    val latestOnSelectCard by rememberUpdatedState(onSelectCard)
    val latestOnEnsureSelected by rememberUpdatedState(onEnsureSelected)
    val latestOnAttemptPlayCard by rememberUpdatedState(onAttemptPlayCard)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        if (myCards.isEmpty()) {
            Text(
                text = "All cards played this hand",
                style = MaterialTheme.typography.labelMedium,
                color = MutedSage,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            val cardH = (maxHeight - 12.dp).coerceIn(74.dp, 104.dp)
            val cardW = (cardH * 0.71f).coerceIn(52.dp, 74.dp)
            val cardCount = myCards.size
            val usableW = (maxWidth - 20.dp).coerceAtLeast(180.dp)
            val minOverlapGap = -(cardW * 0.36f)
            val gapDp = if (cardCount <= 1) {
                0.dp
            } else {
                val rawGap = (usableW - (cardW * cardCount)) / (cardCount - 1)
                rawGap.coerceIn(minOverlapGap, 6.dp)
            }
            val centerIndex = (cardCount - 1) / 2f

            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 16.dp, bottom = 2.dp, start = 10.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(gapDp),
                verticalAlignment = Alignment.Bottom
            ) {
                myCards.forEachIndexed { idx, card ->
                    key(card.id) {
                        val offsetFromCenter = idx - centerIndex
                        val normOffset = if (centerIndex > 0f) offsetFromCenter / centerIndex else 0f
                        val maxFanDeg = if (cardCount >= 6) 10.5f else 6.5f
                        val fanAngle = (normOffset * maxFanDeg).coerceIn(-12f, 12f)
                        val archDropDp = (normOffset * normOffset * 7.5f).dp

                        val dealProgress = remember(card.id) { Animatable(0f) }
                        LaunchedEffect(card.id) {
                            delay((idx.coerceAtMost(8) * 28L))
                            dealProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }

                        val dragOffsetX = remember(card.id) { Animatable(0f) }
                        val dragOffsetY = remember(card.id) { Animatable(0f) }
                        val rawDragX = remember(card.id) { androidx.compose.runtime.mutableFloatStateOf(0f) }
                        val rawDragY = remember(card.id) { androidx.compose.runtime.mutableFloatStateOf(0f) }
                        val shakeOffsetX = remember(card.id) { Animatable(0f) }
                        val velocityTracker = remember(card.id) { VelocityTracker() }
                        var isDragging by remember(card.id) { mutableStateOf(false) }
                        var isPressed by remember(card.id) { mutableStateOf(false) }
                        var isHovered by remember(card.id) { mutableStateOf(false) }

                        val isShakingCard = shakeCardId == card.id
                        LaunchedEffect(isShakingCard, shakePulse) {
                            if (isShakingCard && shakePulse > 0) {
                                val stepPx = with(density) { 9.dp.toPx() }
                                val steps = listOf(-stepPx, stepPx, -stepPx * 0.65f, stepPx * 0.65f, -stepPx * 0.3f, 0f)
                                for (target in steps) {
                                    shakeOffsetX.animateTo(
                                        targetValue = target,
                                        animationSpec = tween(durationMillis = 42, easing = FastOutSlowInEasing)
                                    )
                                }
                            } else if (shakeOffsetX.value != 0f) {
                                shakeOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing)
                                )
                            }
                        }

                        val isSelected = card.id == latestSelectedCardId
                        val isIllegalCard = card.id in illegalCardIds
                        val isHiddenForFlight = card.id == latestHiddenFlyingCardId
                        val isDragReady by remember(card.id, isIllegalCard, playThresholdPx) {
                            androidx.compose.runtime.derivedStateOf {
                                isDragging && (rawDragY.floatValue + dragOffsetY.value) <= -playThresholdPx && !isIllegalCard
                            }
                        }
                        val dealSlideFactorPx = with(density) { 26.dp.toPx() }
                        val archDropPx = with(density) { archDropDp.toPx() }
                        var lastReportedCenter by remember(card.id) { mutableStateOf<Offset?>(null) }

                        Box(
                            modifier = Modifier
                                .zIndex(
                                    when {
                                        isDragging -> 20f
                                        isSelected -> 12f
                                        isHovered -> 10f
                                        else -> idx.toFloat() * 0.05f
                                    }
                                )
                                .graphicsLayer {
                                    val dealVal = dealProgress.value
                                    val dealSlideYPx = (1f - dealVal) * dealSlideFactorPx
                                    translationX = rawDragX.floatValue + dragOffsetX.value + shakeOffsetX.value
                                    translationY = archDropPx + rawDragY.floatValue + dragOffsetY.value + dealSlideYPx
                                    alpha = if (isHiddenForFlight) 0f else dealVal
                                }
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    val center = pos + Offset(coords.size.width / 2f, coords.size.height / 2f)
                                    val prev = lastReportedCenter
                                    if (prev == null ||
                                        abs(prev.x - center.x) > 0.5f ||
                                        abs(prev.y - center.y) > 0.5f
                                    ) {
                                        lastReportedCenter = center
                                        onReportCardLayout(
                                            card.id,
                                            CardLayoutSnapshot(
                                                centerInRoot = center,
                                                widthPx = coords.size.width.toFloat(),
                                                heightPx = coords.size.height.toFloat(),
                                                widthDp = cardW,
                                                heightDp = cardH
                                            )
                                        )
                                    }
                                }
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    contentDescription = if (card.joker) {
                                        "Joker card"
                                    } else {
                                        "${card.rank} of ${card.cardSuit().label}"
                                    }
                                    onClick {
                                        latestOnSelectCard(card.id)
                                        true
                                    }
                                }
                                .pointerInput(card.id) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            when (event.type) {
                                                PointerEventType.Enter -> isHovered = true
                                                PointerEventType.Exit -> isHovered = false
                                            }
                                        }
                                    }
                                }
                                .pointerInput(card.id) {
                                    val touchSlop = viewConfiguration.touchSlop
                                    val doubleTapTimeoutMs = 340L
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (latestHiddenFlyingCardId == card.id) return@awaitEachGesture
                                        isPressed = true
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                                        var totalDx = 0f
                                        var totalDy = 0f
                                        var dragMode = 0 // 0=undecided, 1=vertical card drag, -1=horizontal scroll
                                        var gestureHandled = false

                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: event.changes.firstOrNull()
                                                if (change == null || !change.pressed) {
                                                    if (dragMode == 1) {
                                                        val velocityY = velocityTracker.calculateVelocity().y
                                                        val currentDy = rawDragY.floatValue + dragOffsetY.value
                                                        val currentDx = rawDragX.floatValue + dragOffsetX.value
                                                        val crossedDistance = currentDy <= -playThresholdPx
                                                        val isUpwardFlick = velocityY <= -flickVelocityThresholdPx &&
                                                            currentDy <= -(playThresholdPx * 0.35f)
                                                        isDragging = false
                                                        if (!gestureHandled && (crossedDistance || isUpwardFlick)) {
                                                            gestureHandled = true
                                                            val triggeredPlay = latestOnAttemptPlayCard(
                                                                card,
                                                                Offset(currentDx, currentDy),
                                                                0f
                                                            )
                                                            rawDragX.floatValue = 0f
                                                            rawDragY.floatValue = 0f
                                                            if (triggeredPlay) {
                                                                coroutineScope.launch {
                                                                    dragOffsetX.snapTo(0f)
                                                                    dragOffsetY.snapTo(0f)
                                                                }
                                                            } else {
                                                                coroutineScope.launch {
                                                                    dragOffsetX.snapTo(currentDx)
                                                                    dragOffsetX.animateTo(
                                                                        0f,
                                                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                                                    )
                                                                }
                                                                coroutineScope.launch {
                                                                    dragOffsetY.snapTo(currentDy)
                                                                    dragOffsetY.animateTo(
                                                                        0f,
                                                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            rawDragX.floatValue = 0f
                                                            rawDragY.floatValue = 0f
                                                            coroutineScope.launch {
                                                                dragOffsetX.snapTo(currentDx)
                                                                dragOffsetX.animateTo(
                                                                    0f,
                                                                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                                )
                                                            }
                                                            coroutineScope.launch {
                                                                dragOffsetY.snapTo(currentDy)
                                                                dragOffsetY.animateTo(
                                                                    0f,
                                                                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                                )
                                                            }
                                                        }
                                                    } else if (dragMode == 0 && !gestureHandled && change != null && !change.isConsumed) {
                                                        gestureHandled = true
                                                        change.consume()
                                                        val now = android.os.SystemClock.uptimeMillis()
                                                        val isDoubleTap = lastTapCardId == card.id &&
                                                            (now - lastTapTimeMs) <= doubleTapTimeoutMs
                                                        if (isDoubleTap) {
                                                            lastTapTimeMs = 0L
                                                            lastTapCardId = null
                                                            latestOnAttemptPlayCard(card, Offset.Zero, fanAngle)
                                                        } else {
                                                            lastTapCardId = card.id
                                                            lastTapTimeMs = now
                                                            latestOnSelectCard(card.id)
                                                        }
                                                    }
                                                    break
                                                }

                                                if (change.isConsumed && dragMode == 0) {
                                                    dragMode = -1
                                                    break
                                                }

                                                val delta = change.position - change.previousPosition
                                                totalDx += delta.x
                                                totalDy += delta.y
                                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                                if (dragMode == 0) {
                                                    val distSq = totalDx * totalDx + totalDy * totalDy
                                                    if (distSq > touchSlop * touchSlop) {
                                                        if (abs(totalDy) > abs(totalDx) * 1.05f && totalDy < 0f) {
                                                            dragMode = 1
                                                            isDragging = true
                                                            change.consume()
                                                            latestOnEnsureSelected(card.id)
                                                            rawDragY.floatValue = totalDy.coerceAtMost(0f)
                                                            rawDragX.floatValue = (totalDx * 0.22f).coerceIn(-60f, 60f)
                                                        } else {
                                                            dragMode = -1
                                                            break
                                                        }
                                                    }
                                                } else if (dragMode == 1) {
                                                    change.consume()
                                                    rawDragY.floatValue = (rawDragY.floatValue + delta.y).coerceAtMost(18f)
                                                    rawDragX.floatValue = (rawDragX.floatValue + delta.x * 0.22f).coerceIn(-60f, 60f)
                                                }
                                            }
                                        } finally {
                                            isPressed = false
                                            if (isDragging) {
                                                isDragging = false
                                                val currentDx = rawDragX.floatValue + dragOffsetX.value
                                                val currentDy = rawDragY.floatValue + dragOffsetY.value
                                                rawDragX.floatValue = 0f
                                                rawDragY.floatValue = 0f
                                                if (currentDy != 0f || currentDx != 0f) {
                                                    coroutineScope.launch {
                                                        dragOffsetX.snapTo(currentDx)
                                                        dragOffsetX.animateTo(
                                                            0f,
                                                            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                        )
                                                    }
                                                    coroutineScope.launch {
                                                        dragOffsetY.snapTo(currentDy)
                                                        dragOffsetY.animateTo(
                                                            0f,
                                                            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                .testTag("hand_card_${card.id}")
                        ) {
                            PlayingCardFront(
                                card = card,
                                width = cardW,
                                height = cardH,
                                selected = isSelected || isDragging,
                                liftAmount = (-15).dp,
                                fanRotation = if (isDragging) 0f else fanAngle,
                                isHovered = isHovered,
                                isPressed = isPressed,
                                isDragReadyToPlay = isDragReady,
                                isIllegalPlay = isIllegalCard,
                                isIllegalFeedback = isShakingCard,
                                onClick = null
                            )
                        }
                    }
                }
            }
        }
    }
}
