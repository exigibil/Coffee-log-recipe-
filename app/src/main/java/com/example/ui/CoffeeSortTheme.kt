package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Spa
import androidx.compose.ui.graphics.Color
import com.example.data.local.entity.RoasterEntity
import com.example.ui.components.parseHexColor

internal fun sortCriterionIcon(sortOption: CoffeeSortOption) = when (sortOption) {
    CoffeeSortOption.ORIGIN_COUNTRY -> Icons.Default.Public
    CoffeeSortOption.REGION -> Icons.Default.Place
    CoffeeSortOption.VARIETY -> Icons.Default.Spa
    CoffeeSortOption.PROCESS -> Icons.Default.Science
    CoffeeSortOption.ROASTER_DEFAULT -> Icons.Default.Sort
}

data class SortOptionTheme(
    val backgroundColor: Color,
    val borderColor: Color,
    val textColor: Color,
    val label: String
)

fun getSortOptionTheme(
    option: CoffeeSortOption,
    roasterObj: RoasterEntity? = null,
    isDarkMode: Boolean = true
): SortOptionTheme {
    return when (option) {
        CoffeeSortOption.ROASTER_DEFAULT -> {
            if (isDarkMode || roasterObj != null) {
                val chip = parseHexColor(
                    roasterObj?.chipHex,
                    default = if (isDarkMode) Color(0xFFD4A373).copy(alpha = 0.25f) else Color(0xFFEEE2D3)
                )
                val text = parseHexColor(
                    roasterObj?.textHex,
                    default = if (isDarkMode) Color(0xFFFFD180) else Color(0xFF6B3E07)
                )
                SortOptionTheme(
                    backgroundColor = chip,
                    borderColor = text.copy(alpha = 0.5f),
                    textColor = text,
                    label = "Roasters"
                )
            } else {
                SortOptionTheme(
                    backgroundColor = Color(0xFFF3E4D2),
                    borderColor = Color(0xFFB3742C),
                    textColor = Color(0xFF6E3C05),
                    label = "Roasters"
                )
            }
        }
        CoffeeSortOption.ORIGIN_COUNTRY -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF003844).copy(alpha = 0.85f),
                borderColor = Color(0xFF00A896),
                textColor = Color(0xFF02C39A),
                label = "Origin Country"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFDDF3F0),
                borderColor = Color(0xFF0F766E),
                textColor = Color(0xFF0B524C),
                label = "Origin Country"
            )
        }
        CoffeeSortOption.REGION -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF2E1065).copy(alpha = 0.85f),
                borderColor = Color(0xFF8338EC),
                textColor = Color(0xFFD8B4FE),
                label = "Region"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFEDE4FA),
                borderColor = Color(0xFF7C3AED),
                textColor = Color(0xFF4C1D95),
                label = "Region"
            )
        }
        CoffeeSortOption.VARIETY -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF132A13).copy(alpha = 0.85f),
                borderColor = Color(0xFF2D6A4F),
                textColor = Color(0xFF74C69D),
                label = "Variety"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFE0F2E9),
                borderColor = Color(0xFF2D6A4F),
                textColor = Color(0xFF1B4332),
                label = "Variety"
            )
        }
        CoffeeSortOption.PROCESS -> if (isDarkMode) {
            SortOptionTheme(
                backgroundColor = Color(0xFF3F000F).copy(alpha = 0.85f),
                borderColor = Color(0xFFE63946),
                textColor = Color(0xFFFF758F),
                label = "Process"
            )
        } else {
            SortOptionTheme(
                backgroundColor = Color(0xFFFBE4E8),
                borderColor = Color(0xFFBE123C),
                textColor = Color(0xFF881337),
                label = "Process"
            )
        }
    }
}
