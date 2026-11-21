package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun EquipmentDropdownBadge(
    options: List<String>,
    currentValue: String,
    preferredValue: String = "",
    onSelect: (String) -> Unit,
    buttonTestTag: String,
    optionTestTagPrefix: String,
    contentDescription: String = "Select saved equipment"
) {
    if (options.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .background(CoffeeSurfaceVariant, RoundedCornerShape(4.dp))
                .border(0.5.dp, CoffeeBorder, RoundedCornerShape(4.dp))
                .clickable { expanded = true }
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .testTag(buttonTestTag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Saved",
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeePrimary,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = contentDescription,
                tint = CoffeePrimary,
                modifier = Modifier.size(12.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            options.forEachIndexed { idx, option ->
                val isSelected = currentValue.trim().equals(option, ignoreCase = true)
                val isDefault = preferredValue.isNotBlank() && preferredValue.equals(option, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else if (isDefault) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Default",
                                    tint = CoffeePrimary.copy(alpha = 0.75f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = option,
                                color = if (isSelected) CoffeePrimary else CoffeeText,
                                fontWeight = if (isSelected || isDefault) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = Modifier.testTag("${optionTestTagPrefix}_$idx")
                )
            }
        }
    }
}

@Composable
fun EquipmentQuickChipsRow(
    options: List<String>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    chipTagPrefix: String,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted
            )
            Spacer(modifier = Modifier.height(3.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, option ->
                val isSelected = selectedValue.trim().equals(option, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .background(
                            color = if (isSelected) CoffeePrimary else CoffeeSurfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) CoffeePrimary else CoffeeBorder,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("${chipTagPrefix}_$idx")
                ) {
                    Text(
                        text = option,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) CoffeeBackground else CoffeeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
