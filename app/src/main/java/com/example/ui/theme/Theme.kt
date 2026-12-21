package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AngleLightColorScheme = lightColorScheme(
  primary = PressCrimson,
  onPrimary = PaperSurface,
  primaryContainer = PressCrimsonContainer,
  onPrimaryContainer = PressCrimsonOnContainer,
  secondary = VerifiedTeal,
  onSecondary = PaperSurface,
  secondaryContainer = VerifiedTealContainer,
  onSecondaryContainer = VerifiedTealOnContainer,
  tertiary = CautionAmber,
  onTertiary = PaperSurface,
  tertiaryContainer = CautionAmberContainer,
  onTertiaryContainer = CautionAmberOnContainer,
  background = PaperBackground,
  onBackground = InkPrimary,
  surface = PaperSurface,
  onSurface = InkPrimary,
  surfaceVariant = PaperSurfaceWarm,
  onSurfaceVariant = InkSecondary,
  outline = PaperBorder,
  outlineVariant = PaperBorder,
  error = PressCrimson,
  onError = PaperSurface,
  errorContainer = PressCrimsonContainer,
  onErrorContainer = PressCrimsonOnContainer,
)

private val AngleDarkColorScheme = darkColorScheme(
  primary = DarkPressCrimson,
  onPrimary = DarkPaperBackground,
  primaryContainer = DarkPressCrimsonContainer,
  onPrimaryContainer = DarkPressCrimsonOnContainer,
  secondary = DarkVerifiedTeal,
  onSecondary = DarkPaperBackground,
  secondaryContainer = DarkVerifiedTealContainer,
  onSecondaryContainer = DarkVerifiedTealOnContainer,
  tertiary = DarkCautionAmber,
  onTertiary = DarkPaperBackground,
  tertiaryContainer = DarkCautionAmberContainer,
  onTertiaryContainer = DarkCautionAmberOnContainer,
  background = DarkPaperBackground,
  onBackground = DarkInkPrimary,
  surface = DarkPaperSurface,
  onSurface = DarkInkPrimary,
  surfaceVariant = DarkPaperSurfaceWarm,
  onSurfaceVariant = DarkInkSecondary,
  outline = DarkPaperBorder,
  outlineVariant = DarkPaperBorder,
  error = DarkPressCrimson,
  onError = DarkPaperBackground,
  errorContainer = DarkPressCrimsonContainer,
  onErrorContainer = DarkPressCrimsonOnContainer,
)

val AngleShapes = Shapes(
  small = RoundedCornerShape(6.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AngleTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) AngleDarkColorScheme else AngleLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = AngleTypography,
    shapes = AngleShapes,
    content = content,
  )
}
