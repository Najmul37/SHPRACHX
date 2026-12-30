package com.example.ui.theme

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch

import androidx.compose.ui.unit.dp

/**
 * Applies a highly responsive, immediate Material 3 scale-down animation when pressed.
 * Animation duration: 80ms (optimized from 100ms for snappier feedback).
 * Uses pointerInput to trigger instantly on down event, bypassing scroll/drag delay.
 */
fun Modifier.pressScaleEffect(scaleFactor: Float = 0.97f): Modifier = composed {
    val isPressed = remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed.value) scaleFactor else 1f,
        animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
        label = "PressScaleEffect"
    )
    
    this
        .graphicsLayer(scaleX = scale, scaleY = scale)
        .pointerInput(scaleFactor) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                isPressed.value = true
                
                val up = waitForUpOrCancellation()
                isPressed.value = false
            }
        }
}

/**
 * Applies a smooth card scale-down animation (98% scale) when pressed.
 */
fun Modifier.cardPressScaleEffect(): Modifier = pressScaleEffect(0.98f)

/**
 * Animates standard clickable interactions with both press-scale and ripple feedback immediately.
 * Bypasses standard click event delay in scrollable containers to ensure visual press and ripple start instantly.
 */
fun Modifier.animateClickable(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    scaleFactor: Float = 0.97f,
    onClick: () -> Unit
): Modifier = composed {
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed = remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed.value && enabled) scaleFactor else 1f,
        animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
        label = "AnimateClickableScale"
    )
    
    var pressInteraction: PressInteraction.Press? by remember { mutableStateOf(null) }
    val coroutineScope = rememberCoroutineScope()
    
    this
        .graphicsLayer(scaleX = scale, scaleY = scale)
        .pointerInput(actualInteractionSource, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                isPressed.value = true
                
                val press = PressInteraction.Press(down.position)
                pressInteraction = press
                coroutineScope.launch {
                    actualInteractionSource.emit(press)
                }
                
                val up = waitForUpOrCancellation()
                isPressed.value = false
                if (up != null) {
                    coroutineScope.launch {
                        pressInteraction?.let {
                            actualInteractionSource.emit(PressInteraction.Release(it))
                        }
                    }
                } else {
                    coroutineScope.launch {
                        pressInteraction?.let {
                            actualInteractionSource.emit(PressInteraction.Cancel(it))
                        }
                    }
                }
            }
        }
        .clickable(
            interactionSource = actualInteractionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * An alternative combined-clickable modifier with support for both click and long-press interactions,
 * triggering press-scale and Material 3 ripple immediately on touch down while ensuring highly reliable long press.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.animateCombinedClickable(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    scaleFactor: Float = 0.97f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed = remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed.value && enabled) scaleFactor else 1f,
        animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
        label = "AnimateCombinedClickableScale"
    )
    
    var pressInteraction: PressInteraction.Press? by remember { mutableStateOf(null) }
    val coroutineScope = rememberCoroutineScope()
    
    this
        .graphicsLayer(scaleX = scale, scaleY = scale)
        .pointerInput(actualInteractionSource, enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                isPressed.value = true
                
                val press = PressInteraction.Press(down.position)
                pressInteraction = press
                coroutineScope.launch {
                    actualInteractionSource.emit(press)
                }
                
                val up = waitForUpOrCancellation()
                isPressed.value = false
                if (up != null) {
                    coroutineScope.launch {
                        pressInteraction?.let {
                            actualInteractionSource.emit(PressInteraction.Release(it))
                        }
                    }
                } else {
                    coroutineScope.launch {
                        pressInteraction?.let {
                            actualInteractionSource.emit(PressInteraction.Cancel(it))
                        }
                    }
                }
            }
        }
        .combinedClickable(
            interactionSource = actualInteractionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick
        )
}

/**
 * Animate entry of views smoothly (fade in + slight slide up).
 * Animates only once when first appearing. Does not replay on scroll or recomposition.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AnimateEntry(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    initialOffsetY = { with(density) { 8.dp.roundToPx() } },
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                ),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Animated counter that smoothly increments/decrements numbers.
 * Duration: 350ms (strictly under 400ms target).
 */
@Composable
fun AnimatedCounterText(
    value: Int,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    prefix: String = "",
    suffix: String = ""
) {
    val animatedValue by animateIntAsState(
        targetValue = value,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "CounterAnimation"
    )
    Text(
        text = "$prefix$animatedValue$suffix",
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight
    )
}

/**
 * Wraps dialog contents to fade in and scale from 95% to 100% smoothly on launch.
 * Duration: 200ms.
 */
@Composable
fun DialogFadeScaleContent(
    content: @Composable () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }
    val scale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.95f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "DialogScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "DialogAlpha"
    )
    Box(
        modifier = Modifier.graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            alpha = alpha
        )
    ) {
        content()
    }
}

/**
 * Applies a smooth fade-in and 95% -> 100% scale transition on launch.
 * Ideal for dialogs and modal components.
 */
fun Modifier.dialogFadeScale(): Modifier = composed {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }
    val scale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.95f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "DialogScaleModifier"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "DialogAlphaModifier"
    )
    this.graphicsLayer(scaleX = scale, scaleY = scale, alpha = alpha)
}

/**
 * Static CompositionLocal holding set of keys of list items that have already been animated.
 * Prevents repeating animations when items scroll out of view and back.
 */
val LocalAnimatedItemKeys = staticCompositionLocalOf {
    mutableSetOf<Any>()
}

/**
 * Animate only the first appearance of visible list items.
 * Uses a smooth Fade In (alpha 0f -> 1f) and a small Translate Up (8dp offset -> 0dp).
 * Duration: 200ms (within 180-220ms requirement).
 * Never replays during scroll or recomposition.
 */
fun Modifier.animateItemAppearance(
    key: Any
): Modifier = composed {
    val animatedKeys = LocalAnimatedItemKeys.current
    val shouldAnimate = remember(key) {
        if (animatedKeys.contains(key)) {
            false
        } else {
            animatedKeys.add(key)
            true
        }
    }

    if (shouldAnimate) {
        val animatableAlpha = remember { Animatable(0f) }
        val animatableOffsetY = remember { Animatable(8f) } // Translate up from 8dp (6-10dp range)

        LaunchedEffect(key) {
            launch {
                animatableAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                )
            }
            launch {
                animatableOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                )
            }
        }

        this.graphicsLayer {
            alpha = animatableAlpha.value
            translationY = animatableOffsetY.value * density
        }
    } else {
        this
    }
}

