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
    val warning: Color
)

val DarkCoffeePalette = CoffeeColorPalette(
    background = Color(0xFF111015),
    surface = Color(0xFF1B1922),
    surfaceVariant = Color(0xFF272430),
    border = Color(0xFF3E394B),
    primary = Color(0xFFEFA23F),
    primaryDark = Color(0xFFC97D24),
    primaryContainer = Color(0xFF352413),
    onPrimary = Color(0xFF170D03),
    text = Color(0xFFFAF7F2),
    textSecondary = Color(0xFFC8C1D2),
    textMuted = Color(0xFF8E869B),
    danger = Color(0xFFE5484D),
    dangerContainer = Color(0xFF3C181A),
    success = Color(0xFF30A46C),
    warning = Color(0xFFE5A93C)
)

val LightCoffeePalette = CoffeeColorPalette(
    background = Color(0xFFF7F4EE),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEDE7DC),
    border = Color(0xFFD5CCBE),
    primary = Color(0xFF9E5206),
    primaryDark = Color(0xFF7B3E03),
    primaryContainer = Color(0xFFFBE8D0),
    onPrimary = Color(0xFFFFFFFF),
    text = Color(0xFF1D1916),
    textSecondary = Color(0xFF4F4842),
    textMuted = Color(0xFF766E66),
    danger = Color(0xFFC62828),
    dangerContainer = Color(0xFFFCE8E8),
    success = Color(0xFF1E7E4E),
    warning = Color(0xFFB4690E)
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
