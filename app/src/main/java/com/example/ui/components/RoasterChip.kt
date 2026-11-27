package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.ui.theme.CoffeeText

@Composable
fun RoasterChip(
    roasterName: String,
    roaster: RoasterEntity?,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val chipColor = parseHexColor(roaster?.chipHex, default = Color(0xFF6B5C3C))
    val textColor = parseHexColor(roaster?.textHex, default = Color(0xFFFAF7F2))

    Box(
        modifier = modifier
            .background(color = chipColor, shape = RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 4.dp
            )
    ) {
        Text(
            text = roasterName,
            color = textColor,
            fontSize = if (compact) 11.5.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun parseHexColor(hex: String?, default: Color): Color {
    if (hex.isNullOrBlank()) return default
    return try {
        val clean = hex.removePrefix("#")
        when (clean.length) {
            6 -> Color(android.graphics.Color.parseColor("#$clean"))
            8 -> Color(android.graphics.Color.parseColor("#$clean"))
            else -> default
        }
    } catch (e: Exception) {
        default
    }
}
