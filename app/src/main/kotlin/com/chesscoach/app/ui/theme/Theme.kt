package com.chesscoach.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.chesscoach.core.data.settings.BoardThemeId
import com.chesscoach.core.data.settings.ThemeMode
import com.chesscoach.core.review.MoveQuality

private val DarkColors = darkColorScheme(
    primary = Color(0xFF22C55E),
    onPrimary = Color(0xFF04210F),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFBBF7D0),
    secondary = Color(0xFFF59E0B),
    onSecondary = Color(0xFF1F1300),
    background = Color(0xFF0F1419),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF161D26),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF212B38),
    onSurfaceVariant = Color(0xFF9FB0C3),
    error = Color(0xFFEF4444),
    outline = Color(0xFF334155)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF15803D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCFCE7),
    onPrimaryContainer = Color(0xFF052E16),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFDC2626),
    outline = Color(0xFFCBD5E1)
)

@Immutable
data class BoardPalette(
    val id: BoardThemeId,
    val label: String,
    val light: Color,
    val dark: Color,
    val highlight: Color,
    val selected: Color
)

val BoardPalettes = listOf(
    BoardPalette(BoardThemeId.EMERALD, "Emerald", Color(0xFFEEEED2), Color(0xFF769656), Color(0x66F6F669), Color(0x8822C55E)),
    BoardPalette(BoardThemeId.WALNUT, "Walnut", Color(0xFFF0D9B5), Color(0xFFB58863), Color(0x66CDD26A), Color(0x88F59E0B)),
    BoardPalette(BoardThemeId.SLATE, "Slate", Color(0xFFDEE3E6), Color(0xFF788A94), Color(0x66FDE047), Color(0x8838BDF8)),
    BoardPalette(BoardThemeId.OCEAN, "Ocean", Color(0xFFE0F2FE), Color(0xFF3B82A6), Color(0x66FCD34D), Color(0x880EA5E9)),
    BoardPalette(BoardThemeId.TOURNAMENT, "Classic", Color(0xFFE8ECE2), Color(0xFF4E7855), Color(0x66FACC15), Color(0x884ADE80)),
    BoardPalette(BoardThemeId.MIDNIGHT, "Midnight", Color(0xFFB8C4D4), Color(0xFF3E4C5E), Color(0x66F59E0B), Color(0x8822C55E))
)

fun paletteFor(id: BoardThemeId): BoardPalette =
    BoardPalettes.firstOrNull { it.id == id } ?: BoardPalettes.first()

fun qualityColor(quality: MoveQuality): Color = when (quality) {
    MoveQuality.BOOK -> Color(0xFFA88B68)
    MoveQuality.BRILLIANT -> Color(0xFF14B8A6)
    MoveQuality.GREAT -> Color(0xFF3B82F6)
    MoveQuality.BEST -> Color(0xFF22C55E)
    MoveQuality.EXCELLENT -> Color(0xFF4ADE80)
    MoveQuality.GOOD -> Color(0xFF86EFAC)
    MoveQuality.INACCURACY -> Color(0xFFFACC15)
    MoveQuality.MISTAKE -> Color(0xFFF97316)
    MoveQuality.MISS -> Color(0xFFE11D48)
    MoveQuality.BLUNDER -> Color(0xFFEF4444)
}

@Composable
fun ChessCoachTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        content = content
    )
}
