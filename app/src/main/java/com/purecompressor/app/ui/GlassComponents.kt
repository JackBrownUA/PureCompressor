package com.purecompressor.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.R
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.engine.PhotoCompressionMath
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.tanh

@Composable
fun formatLocalizedBytes(bytes: Long): String {
    val absBytes = max(0L, bytes)
    val unitB = stringResource(R.string.unit_b)
    val unitKb = stringResource(R.string.unit_kb)
    val unitMb = stringResource(R.string.unit_mb)
    val unitGb = stringResource(R.string.unit_gb)
    return when {
        absBytes >= 1024L * 1024L * 1024L ->
            "${String.format(Locale.US, "%.2f", absBytes / (1024.0 * 1024.0 * 1024.0))} $unitGb"
        absBytes >= 1024L * 1024L ->
            "${String.format(Locale.US, "%.2f", absBytes / (1024.0 * 1024.0))} $unitMb"
        absBytes >= 1024L ->
            "${String.format(Locale.US, "%.1f", absBytes / 1024.0)} $unitKb"
        else -> "$absBytes $unitB"
    }
}

@Composable
fun GlassHeader(
    palette: GlassPalette,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(13.dp),
                color = palette.green.copy(alpha = if (palette.isLight) 0.16f else 0.22f),
                border = BorderStroke(1.dp, palette.green.copy(alpha = 0.45f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Compress,
                        contentDescription = null,
                        tint = palette.green,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Text(
                text = stringResource(R.string.app_name),
                color = palette.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            )
        }

        TactileGlassPill(
            onClick = onSettingsClick,
            palette = palette,
            cornerRadiusDp = 18,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                tint = palette.text,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun LiquidGlassCard(
    palette: GlassPalette,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 24,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember(cornerRadiusDp) { RoundedCornerShape(cornerRadiusDp.dp) }
    val borderBrush = remember(palette) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (palette.isLight) 0.85f else 0.24f),
                palette.highlightBorder.copy(alpha = 0.72f),
                palette.cardBorder.copy(alpha = 0.65f),
            ),
        )
    }
    val sheen = remember(palette) {
        if (palette.isLight) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.12f),
                    Color(0xFF94A3B8).copy(alpha = 0.06f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.07f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.14f),
                ),
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = palette.cardBg.copy(alpha = if (palette.isLight) 0.88f else 0.78f),
        border = BorderStroke(1.1.dp, borderBrush),
        shadowElevation = if (palette.isLight) 8.dp else 14.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(sheen)
                .padding(16.dp),
            content = content,
        )
    }
}

/**
 * Tactile Apple/Liquid Glass expanding slider:
 * - 44dp hit target height for effortless finger grab
 * - Track smoothly expands/thickens (10dp -> 22dp) with bouncy spring when pressed/dragged
 * - Axis-locked horizontal drag so vertical page scrolling over the slider is never hijacked
 * - 1:1 direct pointer tracking with zero drag lag + haptic ticks on step changes
 */
@Composable
fun LiquidExpandingSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    palette: GlassPalette,
    modifier: Modifier = Modifier,
    accentColor: Color = palette.green,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentRange by rememberUpdatedState(valueRange)
    val currentSteps by rememberUpdatedState(steps)

    var isPressed by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val trackHeight by animateDpAsState(
        targetValue = if (isPressed && enabled) 22.dp else 10.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "sliderTrackHeight",
    )
    val pressSpring by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "sliderPress",
    )

    fun mapXToValue(xPx: Float): Float {
        val norm = (xPx / trackWidthPx).coerceIn(0f, 1f)
        val range = currentRange
        val raw = range.start + norm * (range.endInclusive - range.start)
        return if (currentSteps > 0) {
            val stepCount = currentSteps + 1
            val bucket = (norm * stepCount).roundToInt().coerceIn(0, stepCount)
            if (bucket != lastHapticBucket) {
                lastHapticBucket = bucket
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            range.start + (bucket.toFloat() / stepCount.toFloat()) * (range.endInclusive - range.start)
        } else {
            val bucket = (norm * 20f).roundToInt()
            if (bucket != lastHapticBucket) {
                lastHapticBucket = bucket
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            raw
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .graphicsLayer {
                val scale = 1f + 0.018f * pressSpring
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled) return@awaitEachGesture
                    val startPos = down.position
                    val lockSlop = 6.dp.toPx()
                    var axisLockedHorizontal = false
                    var axisLockedVertical = false
                    lastHapticBucket = -1
                    isPressed = true

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                // Clean tap without vertical scroll -> jump to tapped value
                                if (!axisLockedVertical && !axisLockedHorizontal && !change.isConsumed) {
                                    currentOnValueChange(mapXToValue(change.position.x))
                                }
                                break
                            }
                            if (!axisLockedHorizontal && !axisLockedVertical) {
                                val dx = abs(change.position.x - startPos.x)
                                val dy = abs(change.position.y - startPos.y)
                                if (dx > lockSlop || dy > lockSlop) {
                                    if (dx >= dy) {
                                        axisLockedHorizontal = true
                                    } else {
                                        axisLockedVertical = true
                                        isPressed = false
                                        break
                                    }
                                }
                            }
                            if (axisLockedHorizontal) {
                                change.consume()
                                currentOnValueChange(mapXToValue(change.position.x))
                            }
                        }
                    } finally {
                        isPressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(palette.track.copy(alpha = if (palette.isLight) 0.72f else 0.85f))
                .drawWithContent {
                    drawContent()
                    val fillW = (size.width * fraction).coerceIn(size.height * 0.45f, size.width)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                accentColor.copy(alpha = 0.84f),
                                accentColor,
                            ),
                        ),
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.34f + 0.22f * pressSpring),
                                Color.White.copy(alpha = 0.08f),
                            ),
                        ),
                        start = Offset(size.height * 0.4f, 1.dp.toPx()),
                        end = Offset(size.width - size.height * 0.4f, 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                    val knobRadius = (size.height * 0.34f).coerceAtLeast(3.dp.toPx())
                    val knobX = (fillW - size.height * 0.5f).coerceIn(
                        size.height * 0.5f,
                        (size.width - size.height * 0.5f).coerceAtLeast(size.height * 0.5f),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.90f),
                        radius = knobRadius,
                        center = Offset(knobX, size.height / 2f),
                    )
                },
        )
    }
}

@Composable
fun TactileGlassPill(
    onClick: () -> Unit,
    palette: GlassPalette,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    cornerRadiusDp: Int = 18,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val currentOnClick by rememberUpdatedState(onClick)
    val currentEnabled by rememberUpdatedState(enabled)
    var pressed by remember { mutableStateOf(false) }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }

    val pressSpring by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pillPress",
    )

    val shape = remember(cornerRadiusDp) { RoundedCornerShape(cornerRadiusDp.dp) }
    val fillColor = when {
        !enabled -> palette.pillBg.copy(alpha = 0.45f)
        accentColor != null && selected -> accentColor.copy(alpha = if (palette.isLight) 0.20f else 0.26f)
        accentColor != null -> accentColor.copy(alpha = if (palette.isLight) 0.10f else 0.14f)
        selected -> palette.pillActive
        else -> palette.pillBg.copy(alpha = if (palette.isLight) 0.84f else 0.74f)
    }
    val topColor = when {
        accentColor != null && (selected || pressed) -> accentColor.copy(alpha = 0.90f)
        accentColor != null -> accentColor.copy(alpha = 0.50f)
        else -> Color.White.copy(alpha = if (palette.isLight) 0.82f else if (pressed) 0.36f else 0.22f)
    }
    val bottomColor = if (accentColor != null && selected) {
        accentColor.copy(alpha = 0.50f)
    } else {
        palette.cardBorder.copy(alpha = 0.70f)
    }

    val scale = 1f + 0.032f * pressSpring

    Surface(
        modifier = modifier
            .onSizeChanged { pillSize = it }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.selected = selected
                if (enabled) {
                    onClick {
                        currentOnClick()
                        true
                    }
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.52f
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slopPx = 18.dp.toPx()
                    pressed = true
                    var cancelled = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) cancelled = true
                            if (!change.pressed) {
                                val p = change.position
                                val inside = p.x in -slopPx..(pillSize.width + slopPx) &&
                                    p.y in -slopPx..(pillSize.height + slopPx)
                                if (!cancelled && inside && currentEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnClick()
                                }
                                break
                            }
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        shape = shape,
        color = fillColor,
        border = BorderStroke(1.dp, Brush.verticalGradient(listOf(topColor, bottomColor))),
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (palette.isLight) 0.40f else 0.08f),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (palette.isLight) 0.03f else 0.12f),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
fun AppleTactileButton(
    onClick: () -> Unit,
    containerColor: Color,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val currentOnClick by rememberUpdatedState(onClick)
    val currentEnabled by rememberUpdatedState(enabled)
    var pressed by remember { mutableStateOf(false) }
    var btnSize by remember { mutableStateOf(IntSize.Zero) }
    var touchPos by remember { mutableStateOf(Offset.Zero) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }

    val pressSpring by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "appleBtnPress",
    )
    val txSpring by animateFloatAsState(
        targetValue = if (pressed && enabled) dragDelta.x else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "appleBtnTx",
    )
    val tySpring by animateFloatAsState(
        targetValue = if (pressed && enabled) dragDelta.y else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "appleBtnTy",
    )

    val grow = 1f + 0.045f * pressSpring
    val stretchFactor = (1f + (abs(txSpring) - abs(tySpring)) * 0.002f).coerceIn(0.95f, 1.05f)

    Box(
        modifier = modifier
            .onSizeChanged { btnSize = it }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (enabled) {
                    onClick {
                        currentOnClick()
                        true
                    }
                }
            }
            .graphicsLayer {
                translationX = txSpring
                translationY = tySpring
                scaleX = grow * stretchFactor
                scaleY = grow / stretchFactor
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(RoundedCornerShape(22.dp))
            .background(containerColor)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.16f),
                    ),
                ),
            )
            .drawWithContent {
                drawContent()
                val rimStroke = 0.85.dp.toPx()
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.60f),
                            Color.White.copy(alpha = 0.08f),
                        ),
                    ),
                    start = Offset(size.height * 0.35f, rimStroke * 0.5f),
                    end = Offset(size.width - size.height * 0.35f, rimStroke * 0.5f),
                    strokeWidth = rimStroke,
                )
                if (pressSpring > 0.01f && size.width > 0f && size.height > 0f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.25f * pressSpring),
                                Color.Transparent,
                            ),
                            center = touchPos,
                            radius = maxOf(size.width, size.height) * 0.85f,
                        ),
                    )
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = down.position
                    touchPos = start
                    dragDelta = Offset.Zero
                    pressed = true
                    var cancelled = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val p = change.position
                                val pad = 42f
                                val inside = p.x in -pad..(btnSize.width + pad) && p.y in -pad..(btnSize.height + pad)
                                if (!cancelled && inside && currentEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnClick()
                                }
                                break
                            }
                            if (change.isConsumed) cancelled = true
                            val pos = change.position
                            touchPos = pos
                            dragDelta = Offset(
                                x = (12f * tanh(((pos.x - start.x) / 90f).toDouble())).toFloat(),
                                y = (8f * tanh(((pos.y - start.y) / 90f).toDouble())).toFloat(),
                            )
                        }
                    } finally {
                        pressed = false
                        dragDelta = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor,
        ) {
            content()
        }
    }
}

enum class MainTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    PHOTO(R.string.tab_photos, Icons.Rounded.PhotoSizeSelectLarge),
    VIDEO(R.string.tab_video, Icons.Rounded.VideoSettings),
    CONVERT(R.string.tab_convert, Icons.Rounded.Transform),
}

/**
 * AirShare PC-inspired Liquid Glass floating bottom navigation bar:
 * - Full 1:1 horizontal swipe/drag gesture across the glass lens
 * - Progressive rubber-band damping at bar edges
 * - Magnifying glass lens spring expansion + specular sheen while dragging
 * - Velocity-aware release snap with bouncy spring physics & haptic ticks
 */
@Composable
fun LiquidFloatingBottomNav(
    palette: GlassPalette,
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = MainTab.entries
    val selectedIndex = tabs.indexOf(selectedTab)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)

    var isDragging by remember { mutableStateOf(false) }
    var dragLensX by remember { mutableFloatStateOf(0f) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }

    val lensLiftSpring by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "navLensLift",
    )

    val barScale = 1f + 0.014f * lensLiftSpring

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .graphicsLayer {
                scaleX = barScale
                scaleY = barScale
            },
        shape = RoundedCornerShape(33.dp),
        color = palette.cardBg.copy(alpha = if (palette.isLight) 0.92f else 0.84f),
        border = BorderStroke(
            1.2.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (palette.isLight) 0.92f else 0.28f),
                    palette.highlightBorder.copy(alpha = 0.80f),
                    palette.cardBorder.copy(alpha = 0.65f),
                ),
            ),
        ),
        shadowElevation = 20.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (palette.isLight) 0.42f else 0.07f),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (palette.isLight) 0.04f else 0.16f),
                        ),
                    ),
                )
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val tabWidthPx = totalWidthPx / tabs.size
            val tabWidthDp = maxWidth / tabs.size
            val maxLensX = (tabs.size - 1) * tabWidthPx

            val springX by animateFloatAsState(
                targetValue = selectedIndex * tabWidthPx,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "navPillX",
            )

            val activeLensX = if (isDragging) dragLensX else springX
            val visualActiveIndex = if (isDragging) hoveredIndex else selectedIndex

            // Active magnifying Liquid Glass lens
            Surface(
                modifier = Modifier
                    .offset { IntOffset(activeLensX.roundToInt(), 0) }
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = 1f + 0.06f * lensLiftSpring
                        scaleY = 1f + 0.08f * lensLiftSpring
                    },
                shape = RoundedCornerShape(28.dp),
                color = palette.green.copy(
                    alpha = if (palette.isLight) {
                        0.16f + 0.08f * lensLiftSpring
                    } else {
                        0.22f + 0.10f * lensLiftSpring
                    },
                ),
                border = BorderStroke(
                    width = (1f + 0.5f * lensLiftSpring).dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.45f + 0.30f * lensLiftSpring),
                            palette.green.copy(alpha = 0.65f),
                            palette.green.copy(alpha = 0.25f),
                        ),
                    ),
                ),
                shadowElevation = 0.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (palette.isLight) 0.45f else 0.16f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (palette.isLight) 0.02f else 0.12f),
                                ),
                            ),
                        ),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(tabWidthPx, maxLensX) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            val startX = down.position.x
                            val downTabIdx = (startX / tabWidthPx).toInt().coerceIn(0, tabs.lastIndex)
                            var hasDragged = false
                            val touchSlop = 8.dp.toPx()

                            fun dampedLensX(pointerX: Float): Float {
                                val raw = pointerX - tabWidthPx * 0.5f
                                return when {
                                    raw < 0f -> (-22f * tanh(((-raw) / 60f).toDouble())).toFloat()
                                    raw > maxLensX -> maxLensX + (22f * tanh(((raw - maxLensX) / 60f).toDouble())).toFloat()
                                    else -> raw
                                }
                            }

                            hoveredIndex = downTabIdx
                            dragLensX = dampedLensX(startX)

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    tracker.addPosition(change.uptimeMillis, change.position)

                                    if (!change.pressed) {
                                        val finalIdx = if (hasDragged) {
                                            val vx = tracker.calculateVelocity().x
                                            val rawIdx = (dragLensX / tabWidthPx).roundToInt()
                                            when {
                                                vx > 380f -> (currentSelectedIndex + 1).coerceAtMost(tabs.lastIndex)
                                                vx < -380f -> (currentSelectedIndex - 1).coerceAtLeast(0)
                                                else -> rawIdx.coerceIn(0, tabs.lastIndex)
                                            }
                                        } else {
                                            downTabIdx
                                        }
                                        if (finalIdx != currentSelectedIndex) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            currentOnSelect(tabs[finalIdx])
                                        }
                                        break
                                    }

                                    if (!hasDragged && abs(change.position.x - startX) > touchSlop) {
                                        hasDragged = true
                                        isDragging = true
                                    }

                                    if (hasDragged) {
                                        change.consume()
                                        dragLensX = dampedLensX(change.position.x)
                                        val nextHover = (dragLensX / tabWidthPx).roundToInt().coerceIn(0, tabs.lastIndex)
                                        if (nextHover != hoveredIndex) {
                                            hoveredIndex = nextHover
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            } finally {
                                isDragging = false
                            }
                        }
                    },
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val isActive = idx == visualActiveIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (isActive) 1.10f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "navIconScale_$idx",
                    )
                    val tint = if (isActive) palette.green else palette.subtext
                    val tabLabel = stringResource(tab.labelRes)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .semantics {
                                role = Role.Tab
                                selected = isActive
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tabLabel,
                            tint = tint,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tabLabel,
                            color = if (isActive) palette.text else palette.subtext,
                            fontSize = 11.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Custom animated compression badge mirroring the PureCompressor A2 icon:
 * Emerald (left) & Cyan (right) arrows rhythmically squeeze a mini pearl photo card inward.
 */
@Composable
private fun CompressingBadgeAnimation(
    palette: GlassPalette,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "compressAnim")
    val squeeze by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "compressSqueeze",
    )

    Surface(
        modifier = modifier.size(34.dp),
        shape = RoundedCornerShape(11.dp),
        color = palette.green.copy(alpha = if (palette.isLight) 0.12f else 0.16f),
        border = BorderStroke(1.dp, palette.green.copy(alpha = 0.35f + 0.25f * squeeze)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            val cy = h / 2f

            // Center mini photo card gently squeezing horizontally
            val cardW = w * (0.40f - 0.09f * squeeze)
            val cardH = h * (0.64f + 0.04f * squeeze)
            val cardLeft = (w - cardW) / 2f
            val cardTop = (h - cardH) / 2f

            drawRoundRect(
                color = if (palette.isLight) palette.text else Color(0xFFF2F5F9),
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            // Inner dark recessed frame
            val pad = 2.dp.toPx()
            drawRoundRect(
                color = Color(0xFF334B59),
                topLeft = Offset(cardLeft + pad, cardTop + pad),
                size = Size((cardW - pad * 2f).coerceAtLeast(1f), (cardH * 0.56f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )

            // Left emerald arrow pushing right
            val arrowShift = w * 0.09f * squeeze
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val leftTipX = cardLeft - 2.dp.toPx() + arrowShift * 0.35f
            val leftPath = Path().apply {
                moveTo(1.5.dp.toPx() + arrowShift, cy)
                lineTo(leftTipX, cy)
                moveTo(leftTipX - 3.dp.toPx(), cy - 3.dp.toPx())
                lineTo(leftTipX, cy)
                lineTo(leftTipX - 3.dp.toPx(), cy + 3.dp.toPx())
            }
            drawPath(path = leftPath, color = palette.green, style = stroke)

            // Right cyan arrow pushing left
            val rightTipX = cardLeft + cardW + 2.dp.toPx() - arrowShift * 0.35f
            val rightPath = Path().apply {
                moveTo(w - 1.5.dp.toPx() - arrowShift, cy)
                lineTo(rightTipX, cy)
                moveTo(rightTipX + 3.dp.toPx(), cy - 3.dp.toPx())
                lineTo(rightTipX, cy)
                lineTo(rightTipX + 3.dp.toPx(), cy + 3.dp.toPx())
            }
            drawPath(path = rightPath, color = palette.blue, style = stroke)
        }
    }
}

@Composable
private fun LiquidShimmerProgressBar(
    fraction: Float,
    isRunning: Boolean,
    barColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val smoothFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "progressFill",
    )
    val infinite = rememberInfiniteTransition(label = "progressShimmer")
    val shimmerX by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerOffset",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(CircleShape),
    ) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = trackColor, size = size, cornerRadius = radius)

        val fillW = (size.width * smoothFraction).coerceAtLeast(if (isRunning) size.height else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(barColor.copy(alpha = 0.85f), barColor),
                ),
                size = Size(fillW, size.height),
                cornerRadius = radius,
            )
            if (isRunning) {
                val bandW = size.width * 0.28f
                val cx = size.width * shimmerX
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                        startX = cx - bandW / 2f,
                        endX = cx + bandW / 2f,
                    ),
                    size = Size(fillW, size.height),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
fun BatchProgressCard(
    progress: BatchProgress,
    palette: GlassPalette,
    outputFolderLabel: String,
    showItemPercent: Boolean = false,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!progress.isRunning && !progress.isFinished) return

    val fraction = if (progress.total > 0) {
        if (showItemPercent && progress.isRunning) {
            ((progress.current + progress.currentItemPercent / 100f) / progress.total.toFloat()).coerceIn(0f, 1f)
        } else {
            (progress.current.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
        }
    } else 0f

    val savedPct = PhotoCompressionMath.savedPercent(
        progress.originalTotalBytes,
        progress.outputTotalBytes,
    )
    val allFailed = progress.isFinished && !progress.cancelled && progress.succeeded == 0 && progress.failed > 0

    val doneBadgeScale by animateFloatAsState(
        targetValue = if (progress.isFinished) 1f else 0.5f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "doneBadgeScale",
    )

    LiquidGlassCard(palette = palette, cornerRadiusDp = 22) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                if (progress.isRunning) {
                    CompressingBadgeAnimation(palette = palette)
                    Spacer(Modifier.width(10.dp))
                } else if (progress.isFinished && !progress.cancelled) {
                    Icon(
                        imageVector = if (allFailed) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (allFailed) palette.amber else palette.green,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = doneBadgeScale
                                scaleY = doneBadgeScale
                            },
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = when {
                        progress.isRunning && showItemPercent ->
                            stringResource(
                                R.string.progress_item_percent,
                                progress.current + 1,
                                progress.total,
                                progress.currentItemPercent,
                            )
                        progress.isRunning ->
                            stringResource(
                                R.string.progress_processing,
                                progress.current,
                                progress.total,
                            )
                        progress.cancelled ->
                            stringResource(R.string.progress_cancelled, progress.succeeded)
                        else ->
                            stringResource(
                                R.string.progress_done,
                                progress.succeeded,
                                progress.total,
                            )
                    },
                    color = palette.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (progress.isRunning) {
                TactileGlassPill(
                    onClick = onCancel,
                    palette = palette,
                    accentColor = palette.red,
                    cornerRadiusDp = 12,
                    modifier = Modifier.height(30.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_cancel),
                            tint = palette.red,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = palette.red,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.action_dismiss),
                    color = palette.blue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        if (progress.currentName.isNotBlank() && progress.isRunning) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = progress.currentName,
                color = palette.subtext,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(10.dp))

        LiquidShimmerProgressBar(
            fraction = fraction,
            isRunning = progress.isRunning,
            barColor = if (progress.cancelled || allFailed) palette.amber else palette.green,
            trackColor = palette.track,
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val savedLabel = if (progress.savedBytes > 0L) {
                stringResource(
                    R.string.progress_saved,
                    formatLocalizedBytes(progress.savedBytes),
                    savedPct,
                )
            } else {
                stringResource(R.string.progress_saved_zero)
            }
            Text(
                text = savedLabel,
                color = palette.green,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = outputFolderLabel,
                color = palette.subtext,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (progress.failed > 0) {
            Spacer(Modifier.height(8.dp))
            val baseError = pluralStringResource(
                R.plurals.progress_skipped_errors,
                progress.failed,
                progress.failed,
            )
            Text(
                text = baseError,
                color = palette.amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (progress.failedItems.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                val shown = progress.failedItems.take(4)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    shown.forEach { item ->
                        Text(
                            text = "• ${item.displayName}: ${item.reason}",
                            color = palette.amber.copy(alpha = 0.90f),
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val remaining = progress.failedItems.size - shown.size
                    if (remaining > 0) {
                        Text(
                            text = stringResource(R.string.progress_failed_more, remaining),
                            color = palette.subtext,
                            fontSize = 11.sp,
                        )
                    }
                }
            } else if (!progress.errorMessage.isNullOrBlank()) {
                Text(
                    text = progress.errorMessage,
                    color = palette.amber.copy(alpha = 0.90f),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
