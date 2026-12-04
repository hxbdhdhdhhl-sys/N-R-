package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val NurDarkColorScheme =
  darkColorScheme(
    primary = MetallicGold,
    onPrimary = Color(0xFF140F02),
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = ChampagneGold,
    secondary = RadiantEmerald,
    onSecondary = Color(0xFF031F15),
    secondaryContainer = DeepForestEmerald,
    onSecondaryContainer = SoftMint,
    tertiary = ChampagneGold,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = WarmIvory,
    surface = ObsidianEmerald,
    onSurface = WarmIvory,
    surfaceVariant = EmeraldCard,
    onSurfaceVariant = MutedSage,
    surfaceContainerHigh = EmeraldElevated,
    outline = EmeraldBorder,
    outlineVariant = Color(0xFF1A3329),
    error = ErrorCrimson,
    onError = Color.White,
  )

private val NurLightColorScheme =
  lightColorScheme(
    primary = RoyalEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFE3),
    onPrimaryContainer = Color(0xFF052B1D),
    secondary = AntiqueGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E9C3),
    onSecondaryContainer = Color(0xFF3A2A03),
    tertiary = MetallicGold,
    onTertiary = Color(0xFF1B1402),
    background = ParchmentLight,
    onBackground = InkEmerald,
    surface = IvorySurface,
    onSurface = InkEmerald,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedForest,
    surfaceContainerHigh = Color(0xFFE5EEE8),
    outline = LightBorder,
    outlineVariant = Color(0xFFDFEAE3),
    error = ErrorCrimsonLight,
    onError = Color.White,
  )

val NurShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

val LocalAppLanguage = staticCompositionLocalOf { "ar" }
val LocalPerformanceProfile = staticCompositionLocalOf { com.example.core.ResolvedPerformanceProfile() }

@Composable
fun NurTheme(
  themeMode: String = "dark",
  language: String = "ar",
  performanceProfile: com.example.core.ResolvedPerformanceProfile = com.example.core.ResolvedPerformanceProfile(),
  content: @Composable () -> Unit,
) {
  val isDark =
    when (themeMode) {
      "light" -> false
      "system" -> isSystemInDarkTheme()
      else -> true
    }
  val isArabic = language == "ar"
  val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
  val colorScheme = if (isDark) NurDarkColorScheme else NurLightColorScheme

  CompositionLocalProvider(
    LocalLayoutDirection provides layoutDirection,
    LocalAppLanguage provides language,
    LocalPerformanceProfile provides performanceProfile,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = nurTypography(isArabic),
      shapes = NurShapes,
      content = content,
    )
  }
}
