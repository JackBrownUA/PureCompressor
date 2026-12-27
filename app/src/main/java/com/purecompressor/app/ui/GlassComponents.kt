package com.purecompressor.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecompressor.app.R
import com.purecompressor.app.data.BatchProgress
import com.purecompressor.app.engine.PhotoCompressionMath
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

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
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    color = palette.text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.green,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.header_subtitle),
                        color = palette.subtext,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(32.dp),
        color = palette.cardBg.copy(alpha = if (palette.isLight) 0.90f else 0.84f),
        border = BorderStroke(
            1.2.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (palette.isLight) 0.90f else 0.26f),
                    palette.highlightBorder.copy(alpha = 0.78f),
                    palette.cardBorder.copy(alpha = 0.65f),
                ),
            ),
        ),
        shadowElevation = 18.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val tabWidthPx = totalWidthPx / tabs.size
            val tabWidthDp = maxWidth / tabs.size

            val springX by animateFloatAsState(
                targetValue = selectedIndex * tabWidthPx,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "navPillX",
            )

            // Active glass lens indicator
            Surface(
                modifier = Modifier
                    .offset { IntOffset(springX.roundToInt(), 0) }
                    .width(tabWidthDp)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(27.dp),
                color = palette.green.copy(alpha = if (palette.isLight) 0.16f else 0.22f),
                border = BorderStroke(1.dp, palette.green.copy(alpha = 0.50f)),
                shadowElevation = 0.dp,
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint = if (isSelected) palette.green else palette.subtext
                    val tabLabel = stringResource(tab.labelRes)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(27.dp))
                            .clickable {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(tab)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tabLabel,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tabLabel,
                            color = if (isSelected) palette.text else palette.subtext,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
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

    LiquidGlassCard(palette = palette, cornerRadiusDp = 22) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (progress.isFinished && !progress.cancelled) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.green,
                        modifier = Modifier.size(20.dp),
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
            Spacer(Modifier.height(4.dp))
            Text(
                text = progress.currentName,
                color = palette.subtext,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
            color = if (progress.cancelled) palette.amber else palette.green,
            trackColor = palette.track,
            strokeCap = StrokeCap.Round,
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
                    PhotoCompressionMath.formatBytes(progress.savedBytes),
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
            Text(
                text = outputFolderLabel,
                color = palette.subtext,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (progress.failed > 0) {
            Spacer(Modifier.height(6.dp))
            val baseError = pluralStringResource(
                R.plurals.progress_skipped_errors,
                progress.failed,
                progress.failed,
            )
            val fullError = progress.errorMessage?.let {
                stringResource(R.string.progress_skipped_with_reason, baseError, it)
            } ?: baseError
            Text(
                text = fullError,
                color = palette.amber,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
