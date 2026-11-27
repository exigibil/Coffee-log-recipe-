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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    contentDescription: String = "Select saved equipment",
    onRemove: ((String) -> Unit)? = null,
    includeNoneOption: Boolean = false
) {
    if (options.isEmpty() && !(includeNoneOption && currentValue.isNotBlank())) return
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(CoffeeSurfaceVariant, RoundedCornerShape(5.dp))
                .border(0.5.dp, CoffeeBorder, RoundedCornerShape(5.dp))
                .clickable { expanded = true }
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag(buttonTestTag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Saved",
                fontSize = 9.sp,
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
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isDefault) {
                                Text(
                                    text = "Default",
                                    color = CoffeePrimary.copy(alpha = 0.8f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    },
                    trailingIcon = if (onRemove != null) {
                        {
                            IconButton(
                                onClick = {
                                    if (options.size <= 1) expanded = false
                                    onRemove(option)
                                },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("btn_remove_${optionTestTagPrefix}_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove suggested $option",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = Modifier.testTag("${optionTestTagPrefix}_$idx")
                )
            }
            if (includeNoneOption) {
                val isNoneSelected = currentValue.trim().isEmpty()
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isNoneSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "None",
                                color = if (isNoneSelected) CoffeePrimary else CoffeeTextSecondary,
                                fontWeight = if (isNoneSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect("")
                    },
                    modifier = Modifier.testTag("${optionTestTagPrefix}_none")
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
    modifier: Modifier = Modifier,
    onRemove: ((String) -> Unit)? = null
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
                EquipmentQuickChipPill(
                    option = option,
                    isSelected = selectedValue.trim().equals(option, ignoreCase = true),
                    onSelect = { onSelect(option) },
                    chipTag = "${chipTagPrefix}_$idx",
                    onRemove = if (onRemove != null) { { onRemove(option) } } else null
                )
            }
        }
    }
}

@Composable
fun EquipmentCombinedQuickChipsRow(
    grinderOptions: List<String>,
    selectedGrinder: String,
    onSelectGrinder: (String) -> Unit,
    grinderChipTagPrefix: String,
    machineOptions: List<String>,
    selectedMachine: String,
    onSelectMachine: (String) -> Unit,
    machineChipTagPrefix: String,
    modifier: Modifier = Modifier,
    onRemoveGrinder: ((String) -> Unit)? = null,
    onRemoveMachine: ((String) -> Unit)? = null
) {
    if (grinderOptions.isEmpty() && machineOptions.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        grinderOptions.forEachIndexed { idx, option ->
            EquipmentQuickChipPill(
                option = option,
                isSelected = selectedGrinder.trim().equals(option, ignoreCase = true),
                onSelect = { onSelectGrinder(option) },
                chipTag = "${grinderChipTagPrefix}_$idx",
                onRemove = if (onRemoveGrinder != null) { { onRemoveGrinder(option) } } else null
            )
        }
        if (grinderOptions.isNotEmpty() && machineOptions.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(CoffeeBorder)
            )
        }
        machineOptions.forEachIndexed { idx, option ->
            EquipmentQuickChipPill(
                option = option,
                isSelected = selectedMachine.trim().equals(option, ignoreCase = true),
                onSelect = { onSelectMachine(option) },
                chipTag = "${machineChipTagPrefix}_$idx",
                onRemove = if (onRemoveMachine != null) { { onRemoveMachine(option) } } else null
            )
        }
    }
}

@Composable
private fun EquipmentQuickChipPill(
    option: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    chipTag: String,
    onRemove: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                color = if (isSelected) CoffeePrimary else CoffeeSurfaceVariant,
                shape = RoundedCornerShape(999.dp)
            )
            .border(
                width = 1.dp,
                color = if (isSelected) CoffeePrimary else CoffeeBorder,
                shape = RoundedCornerShape(999.dp)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clickable(onClick = onSelect)
                .padding(
                    start = 9.dp,
                    end = if (onRemove != null) 4.dp else 9.dp,
                    top = 4.dp,
                    bottom = 4.dp
                )
                .testTag(chipTag)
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
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) CoffeeBackground.copy(alpha = 0.16f)
                        else CoffeeBackground.copy(alpha = 0.45f)
                    )
                    .clickable(onClick = onRemove)
                    .testTag("btn_remove_$chipTag"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove suggested $option",
                    tint = if (isSelected) CoffeeBackground else CoffeeTextMuted,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
fun ModalSavedEquipmentPickerRow(
    title: String,
    options: List<String>,
    currentValue: String,
    preferredValue: String = "",
    onSelect: (String) -> Unit,
    buttonTestTag: String,
    optionTestTagPrefix: String,
    contentDescription: String = "Select saved equipment",
    onRemove: ((String) -> Unit)? = null
) {
    if (options.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextSecondary
        )
        EquipmentDropdownBadge(
            options = options,
            currentValue = currentValue,
            preferredValue = preferredValue,
            onSelect = onSelect,
            buttonTestTag = buttonTestTag,
            optionTestTagPrefix = optionTestTagPrefix,
            contentDescription = contentDescription,
            onRemove = onRemove
        )
    }
}

