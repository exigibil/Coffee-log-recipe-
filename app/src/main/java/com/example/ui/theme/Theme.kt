package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val DarkColorScheme = darkColorScheme(
    primary = DarkCoffeePalette.primary,
    onPrimary = DarkCoffeePalette.onPrimary,
    primaryContainer = DarkCoffeePalette.primaryContainer,
    onPrimaryContainer = DarkCoffeePalette.text,
    secondary = DarkCoffeePalette.primaryDark,
    onSecondary = DarkCoffeePalette.text,
    background = DarkCoffeePalette.background,
    onBackground = DarkCoffeePalette.text,
    surface = DarkCoffeePalette.surface,
    onSurface = DarkCoffeePalette.text,
    surfaceVariant = DarkCoffeePalette.surfaceVariant,
    onSurfaceVariant = DarkCoffeePalette.textSecondary,
    outline = DarkCoffeePalette.border,
    error = DarkCoffeePalette.danger,
    errorContainer = DarkCoffeePalette.dangerContainer,
    onError = DarkCoffeePalette.text
)

private val LightColorScheme = lightColorScheme(
    primary = LightCoffeePalette.primary,
    onPrimary = LightCoffeePalette.onPrimary,
    primaryContainer = LightCoffeePalette.primaryContainer,
    onPrimaryContainer = LightCoffeePalette.text,
    secondary = LightCoffeePalette.primaryDark,
    onSecondary = LightCoffeePalette.onPrimary,
    background = LightCoffeePalette.background,
    onBackground = LightCoffeePalette.text,
    surface = LightCoffeePalette.surface,
    onSurface = LightCoffeePalette.text,
    surfaceVariant = LightCoffeePalette.surfaceVariant,
    onSurfaceVariant = LightCoffeePalette.textSecondary,
    outline = LightCoffeePalette.border,
    error = LightCoffeePalette.danger,
    errorContainer = LightCoffeePalette.dangerContainer,
    onError = LightCoffeePalette.onPrimary
)

@Composable
fun CoffeeLogTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkCoffeePalette else LightCoffeePalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalCoffeeColors provides palette,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
