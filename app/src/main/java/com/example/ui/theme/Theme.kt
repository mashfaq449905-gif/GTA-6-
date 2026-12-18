package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GrandCityDarkColorScheme =
  darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = OnDarkPrimary,
    primaryContainer = CrimsonDark,
    onPrimaryContainer = OnDarkPrimary,
    secondary = AmberAccent,
    onSecondary = ObsidianBg,
    secondaryContainer = NavySurfaceElevated,
    onSecondaryContainer = AmberSoft,
    tertiary = SkyCyan,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = OnDarkPrimary,
    surface = NavySurface,
    onSurface = OnDarkPrimary,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = OnDarkSecondary,
    outline = GlassBorder,
  )

private val GrandCityLightColorScheme =
  lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = OnDarkPrimary,
    secondary = AmberAccent,
    onSecondary = ObsidianBg,
    tertiary = SkyBlue,
    background = LightBg,
    onBackground = OnLightPrimary,
    surface = LightSurface,
    onSurface = OnLightPrimary,
    onSurfaceVariant = OnLightSecondary,
  )

val GrandCityShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun GrandCityTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) GrandCityDarkColorScheme else GrandCityLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = GrandCityTypography,
    shapes = GrandCityShapes,
    content = content,
  )
}
