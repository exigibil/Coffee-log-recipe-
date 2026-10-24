package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = CoffeePrimary,
    onPrimary = CoffeeOnPrimary,
    primaryContainer = CoffeePrimaryContainer,
    onPrimaryContainer = CoffeeText,
    secondary = CoffeePrimaryDark,
    onSecondary = CoffeeText,
    background = CoffeeBackground,
    onBackground = CoffeeText,
    surface = CoffeeSurface,
    onSurface = CoffeeText,
    surfaceVariant = CoffeeSurfaceVariant,
    onSurfaceVariant = CoffeeTextSecondary,
    outline = CoffeeBorder,
    error = CoffeeDanger,
    errorContainer = CoffeeDangerContainer,
    onError = CoffeeText
)

@Composable
fun CoffeeLogTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
