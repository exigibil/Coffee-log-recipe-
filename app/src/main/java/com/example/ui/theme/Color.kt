package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CoffeeColorPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val primary: Color,
    val primaryDark: Color,
    val primaryContainer: Color,
    val onPrimary: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val dangerContainer: Color,
    val success: Color,
    val warning: Color,
    val brewSurface: Color,
    val brewSurfaceVariant: Color,
    val brewBorder: Color,
    val brewAccent: Color
)

val DarkCoffeePalette = CoffeeColorPalette(
    background = Color(0xFF171007),
    surface = Color(0xFF22180E),
    surfaceVariant = Color(0xFF302318),
    border = Color(0xFF4A3828),
    primary = Color(0xFFD99B4E),
    primaryDark = Color(0xFFB98548),
    primaryContainer = Color(0xFF3A2714),
    onPrimary = Color(0xFF171007),
    text = Color(0xFFF7EFDF),
    textSecondary = Color(0xFFD5C7B2),
    textMuted = Color(0xFF9C8D79),
    danger = Color(0xFFE5484D),
    dangerContainer = Color(0xFF3C181A),
    success = Color(0xFF30A46C),
    warning = Color(0xFFE5A93C),
    brewSurface = Color(0xFF2D2011),
    brewSurfaceVariant = Color(0xFF392816),
    brewBorder = Color(0xFF8E6334),
    brewAccent = Color(0xFFE6AC5E)
)

val LightCoffeePalette = CoffeeColorPalette(
    background = Color(0xFFF7EFDF),
    surface = Color(0xFFFFFCF6),
    surfaceVariant = Color(0xFFEDE2CE),
    border = Color(0xFFD5C4AA),
    primary = Color(0xFF9E621E),
    primaryDark = Color(0xFF7B4A12),
    primaryContainer = Color(0xFFF6E3C6),
    onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFF1B130B),
    textSecondary = Color(0xFF524436),
    textMuted = Color(0xFF7B6D5E),
    danger = Color(0xFFC62828),
    dangerContainer = Color(0xFFFCE8E8),
    success = Color(0xFF1E7E4E),
    warning = Color(0xFFB4690E),
    brewSurface = Color(0xFFF3E2C7),
    brewSurfaceVariant = Color(0xFFEAD2AE),
    brewBorder = Color(0xFFB68348),
    brewAccent = Color(0xFF8C5114)
)

val LocalCoffeeColors = staticCompositionLocalOf { DarkCoffeePalette }
val LocalIsDarkTheme = staticCompositionLocalOf { true }

val CoffeeBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.background

val CoffeeSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.surface

val CoffeeSurfaceVariant: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.surfaceVariant

val CoffeeBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.border

val CoffeePrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.primary

val CoffeePrimaryDark: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.primaryDark

val CoffeePrimaryContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.primaryContainer

val CoffeeOnPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.onPrimary

val CoffeeText: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.text

val CoffeeTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.textSecondary

val CoffeeTextMuted: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.textMuted

val CoffeeDanger: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.danger

val CoffeeDangerContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.dangerContainer

val CoffeeSuccess: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.success

val CoffeeWarning: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.warning

val CoffeeBrewSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.brewSurface

val CoffeeBrewSurfaceVariant: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.brewSurfaceVariant

val CoffeeBrewBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.brewBorder

val CoffeeBrewAccent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalCoffeeColors.current.brewAccent
