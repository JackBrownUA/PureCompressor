package com.purecompressor.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Liquid Glass palette inspired directly by JackBrownUA/AirSharePC-.
 */
data class GlassPalette(
    val bg: Color,
    val heroBg: Color,
    val heroGlow: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val highlightBorder: Color,
    val sheetBg: Color,
    val sheetCard: Color,
    val sheetBorder: Color,
    val text: Color,
    val subtext: Color,
    val pillBg: Color,
    val pillActive: Color,
    val green: Color,
    val blue: Color,
    val amber: Color,
    val red: Color,
    val track: Color,
    val isLight: Boolean,
)

object GlassPalettes {
    val Dark = GlassPalette(
        bg = Color(0xFF16181B),
        heroBg = Color(0xDE2A2D33),
        heroGlow = Color(0x2633C775),
        cardBg = Color(0xDE24272C),
        cardBorder = Color(0xB84A5059),
        highlightBorder = Color(0x33FFFFFF),
        sheetBg = Color(0xEE1F2328),
        sheetCard = Color(0xBF31363E),
        sheetBorder = Color(0x94666E7A),
        text = Color(0xFFF5F7FA),
        subtext = Color(0xFF9EA6B3),
        pillBg = Color(0xD9363B43),
        pillActive = Color(0xFF4A525C),
        green = Color(0xFF33C775),
        blue = Color(0xFF61B8FA),
        amber = Color(0xFFE09C38),
        red = Color(0xFFE0474D),
        track = Color(0xFF383C42),
        isLight = false,
    )

    val Light = GlassPalette(
        bg = Color(0xFFEDEFF5),
        heroBg = Color(0xE6DBE0EA),
        heroGlow = Color(0x55FFFFFF),
        cardBg = Color(0xE8FCFCFF),
        cardBorder = Color(0xC8C4CAD6),
        highlightBorder = Color(0xB3FFFFFF),
        sheetBg = Color(0xF2F2F5FA),
        sheetCard = Color(0xCCE3E8F2),
        sheetBorder = Color(0xB8BDC4D1),
        text = Color(0xFF1C1F24),
        subtext = Color(0xFF6C7482),
        pillBg = Color(0xDED4D9E3),
        pillActive = Color(0xFFB8C2D1),
        green = Color(0xFF29B86B),
        blue = Color(0xFF3D9EF0),
        amber = Color(0xFFD68A24),
        red = Color(0xFFD63D42),
        track = Color(0xFFCCD1DB),
        isLight = true,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = GlassPalettes.Dark.green,
    onPrimary = Color.White,
    secondary = GlassPalettes.Dark.blue,
    background = GlassPalettes.Dark.bg,
    onBackground = GlassPalettes.Dark.text,
    surface = GlassPalettes.Dark.cardBg,
    onSurface = GlassPalettes.Dark.text,
    surfaceVariant = GlassPalettes.Dark.heroBg,
    onSurfaceVariant = GlassPalettes.Dark.subtext,
    outline = GlassPalettes.Dark.cardBorder,
    error = GlassPalettes.Dark.red,
)

private val LightColorScheme = lightColorScheme(
    primary = GlassPalettes.Light.green,
    onPrimary = Color.White,
    secondary = GlassPalettes.Light.blue,
    background = GlassPalettes.Light.bg,
    onBackground = GlassPalettes.Light.text,
    surface = GlassPalettes.Light.cardBg,
    onSurface = GlassPalettes.Light.text,
    surfaceVariant = GlassPalettes.Light.heroBg,
    onSurfaceVariant = GlassPalettes.Light.subtext,
    outline = GlassPalettes.Light.cardBorder,
    error = GlassPalettes.Light.red,
)

@Composable
fun PureCompressorTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content,
    )
}
