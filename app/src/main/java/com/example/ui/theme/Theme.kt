package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HimiloColorScheme =
  darkColorScheme(
    primary = SandstoneGold,
    onPrimary = OceanSlateDark,
    secondary = CoastalTeal,
    onSecondary = OceanSlateDark,
    tertiary = TerracottaCoral,
    background = OceanSlateDark,
    surface = OceanSlateSurface,
    onBackground = CrispIvory,
    onSurface = CrispIvory,
    surfaceVariant = ColorTokens.SurfaceVariant,
    onSurfaceVariant = MutedSlateText,
  )

private object ColorTokens {
  val SurfaceVariant = androidx.compose.ui.graphics.Color(0xFF1A2D3D)
}

@Composable
fun HimiloTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = HimiloColorScheme,
    typography = Typography,
    content = content,
  )
}
