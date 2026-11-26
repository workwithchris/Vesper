package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AccentOption
import com.example.model.AdaptiveIconShape
import com.example.model.ThemeMode

val LocalAccentOption = staticCompositionLocalOf { AccentOption.EMERALD }
val LocalAdaptiveIconShape = staticCompositionLocalOf { AdaptiveIconShape.SYSTEM }
val LocalRespectIndividualShapes = staticCompositionLocalOf { true }
val LocalLauncherIsDark = staticCompositionLocalOf { true }
val LocalWindDownActive = staticCompositionLocalOf { false }

// Low-stimulation Evening Wind-Down Sanctuary palette (warm dusk charcoal + muted sand)
private val WindDownBackground = Color(0xFF0A090B)
private val WindDownSurface = Color(0xFF131114)
private val WindDownSurfaceElevated = Color(0xFF1B181C)
private val WindDownPrimary = Color(0xFFCBB89D)
private val WindDownTextPrimary = Color(0xFFE0D9D0)
private val WindDownTextSecondary = Color(0xFF9C948B)
private val WindDownOutline = Color(0xFF2B262C)

// Vercel / Geist sharper architectural corner geometry
private val LauncherShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp),
  )

fun colorSchemeForAccent(
  accentOption: AccentOption,
  isDark: Boolean = true,
  windDownActive: Boolean = false,
): ColorScheme {
  if (windDownActive) {
    return darkColorScheme(
      primary = WindDownPrimary,
      onPrimary = WindDownBackground,
      primaryContainer = WindDownPrimary.copy(alpha = 0.14f),
      onPrimaryContainer = WindDownTextPrimary,
      secondary = WindDownPrimary,
      onSecondary = WindDownBackground,
      background = WindDownBackground,
      onBackground = WindDownTextPrimary,
      surface = WindDownSurface,
      onSurface = WindDownTextPrimary,
      surfaceVariant = WindDownSurfaceElevated,
      onSurfaceVariant = WindDownTextSecondary,
      outline = WindDownOutline,
      outlineVariant = WindDownOutline,
      error = Color(0xFFD17A7A),
      onError = WindDownBackground,
    )
  }
  val primary = accentOption.resolvedPrimary(isDark)
  return if (isDark) {
    darkColorScheme(
      primary = primary,
      onPrimary = DarkBackground,
      primaryContainer = primary.copy(alpha = 0.14f),
      onPrimaryContainer = DarkTextPrimary,
      secondary = primary,
      onSecondary = DarkBackground,
      background = DarkBackground,
      onBackground = DarkTextPrimary,
      surface = DarkSurface,
      onSurface = DarkTextPrimary,
      surfaceVariant = DarkSurfaceElevated,
      onSurfaceVariant = DarkTextSecondary,
      outline = DarkDivider,
      outlineVariant = DarkBorderStrong,
      error = DangerRed,
      onError = Color.White,
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = Color.White,
      primaryContainer = primary.copy(alpha = 0.12f),
      onPrimaryContainer = LightTextPrimary,
      secondary = primary,
      onSecondary = Color.White,
      background = LightBackground,
      onBackground = LightTextPrimary,
      surface = LightSurface,
      onSurface = LightTextPrimary,
      surfaceVariant = LightSurfaceElevated,
      onSurfaceVariant = LightTextSecondary,
      outline = LightDivider,
      outlineVariant = LightBorderStrong,
      error = DangerRed,
      onError = Color.White,
    )
  }
}

@Composable
fun NeonSunsetTheme(
  accentOption: AccentOption = AccentOption.EMERALD,
  themeMode: ThemeMode = ThemeMode.DARK,
  iconShape: AdaptiveIconShape = AdaptiveIconShape.SYSTEM,
  respectIndividualIconShapes: Boolean = true,
  windDownActive: Boolean = false,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val isDark =
    if (windDownActive) {
      true
    } else {
      when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
      }
    }
  val colorScheme =
    colorSchemeForAccent(
      accentOption = accentOption,
      isDark = isDark,
      windDownActive = windDownActive,
    )
  CompositionLocalProvider(
    LocalAccentOption provides accentOption,
    LocalAdaptiveIconShape provides iconShape,
    LocalRespectIndividualShapes provides respectIndividualIconShapes,
    LocalLauncherIsDark provides isDark,
    LocalWindDownActive provides windDownActive,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = LauncherShapes,
      content = content,
    )
  }
}
