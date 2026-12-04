package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RtxDarkColorScheme =
  darkColorScheme(
    primary = RtxCyan,
    onPrimary = RtxOnCyan,
    primaryContainer = RtxSurfaceElevated,
    onPrimaryContainer = RtxCyan,
    secondary = RtxGold,
    onSecondary = RtxOnGold,
    secondaryContainer = RtxGoldContainer,
    onSecondaryContainer = RtxGold,
    tertiary = RtxEmerald,
    onTertiary = RtxBgObsidian,
    tertiaryContainer = RtxEmeraldContainer,
    onTertiaryContainer = RtxEmerald,
    error = RtxCoral,
    onError = RtxTextPrimary,
    errorContainer = RtxCoralContainer,
    onErrorContainer = RtxCoral,
    background = RtxBgObsidian,
    onBackground = RtxTextPrimary,
    surface = RtxSurfaceDark,
    onSurface = RtxTextPrimary,
    surfaceVariant = RtxSurfaceElevated,
    onSurfaceVariant = RtxTextSecondary,
    outline = RtxSurfaceBorder,
  )

private val RtxShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
  )

@Composable
fun RtxBattleTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = RtxDarkColorScheme,
    typography = Typography,
    shapes = RtxShapes,
    content = content,
  )
}
