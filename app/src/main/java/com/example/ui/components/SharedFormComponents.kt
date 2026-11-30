package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.origin.CoffeeCountries
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit

@Composable
fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    inputTestTag: String,
    modifier: Modifier = Modifier,
    clearContentDescription: String = "Clear filter",
    clearTestTag: String? = null,
    searchContentDescription: String? = null,
    heightMin: Dp = 30.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = heightMin)
            .clip(RoundedCornerShape(8.dp))
            .background(CoffeeSurface)
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = searchContentDescription,
            tint = CoffeeTextMuted,
            modifier = Modifier.size(13.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 11.sp, color = CoffeeText),
                cursorBrush = SolidColor(CoffeePrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = clearContentDescription,
                tint = CoffeeTextMuted,
                modifier = Modifier
                    .size(14.dp)
                    .clickable { onQueryChange("") }
                    .then(if (clearTestTag != null) Modifier.testTag(clearTestTag) else Modifier)
            )
        }
    }
}

@Composable
fun <T> SearchableSelectorDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<T>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isItemSelected: (T) -> Boolean,
    itemTitle: (T) -> String,
    itemSubtitle: (T) -> String? = { null },
    onSelectItem: (T) -> Unit,
    emptyText: String,
    searchPlaceholder: String,
    searchInputTestTag: String,
    listTestTag: String,
    menuModifier: Modifier = Modifier,
    listMaxHeight: Dp = 165.dp,
    showSearchBar: Boolean = true,
    searchBarModifier: Modifier = Modifier,
    clearSearchTestTag: String? = null,
    itemTestTag: ((T) -> String)? = null
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = menuModifier.background(CoffeeSurfaceVariant)
    ) {
        if (showSearchBar) {
            CompactSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = searchPlaceholder,
                inputTestTag = searchInputTestTag,
                clearTestTag = clearSearchTestTag,
                modifier = searchBarModifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = listMaxHeight)
                .verticalScroll(rememberScrollState())
                .testTag(listTestTag)
        ) {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = emptyText,
                        fontSize = 11.sp,
                        color = CoffeeTextMuted
                    )
                }
            } else {
                items.forEachIndexed { idx, item ->
                    val selected = isItemSelected(item)
                    val subtitle = itemSubtitle(item)
                    if (idx > 0 && subtitle != null) {
                        HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.4f))
                    }
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = itemTitle(item),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) CoffeePrimary else CoffeeText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!subtitle.isNullOrBlank()) {
                                        Text(
                                            text = subtitle,
                                            fontSize = 10.sp,
                                            color = CoffeeTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (selected && subtitle != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = CoffeePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        },
                        onClick = { onSelectItem(item) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .background(
                                if (selected) CoffeePrimary.copy(alpha = 0.12f)
                                else Color.Transparent
                            )
                            .heightIn(min = if (subtitle != null) 40.dp else 32.dp)
                            .then(
                                itemTestTag?.invoke(item)?.let { Modifier.testTag(it) } ?: Modifier
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun CompactInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fieldTestTag: String? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = CoffeeBackground,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    minHeight: Dp = 34.dp,
    fontSize: TextUnit = 11.5.sp,
    verticalPadding: Dp = 6.dp,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(containerColor, RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = verticalPadding),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    textStyle = TextStyle(
                        fontSize = fontSize,
                        color = CoffeeText,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(CoffeePrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}

@Composable
fun CompactLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null,
    containerColor: Color = CoffeeBackground,
    labelFontSize: TextUnit = 9.sp,
    minHeight: Dp = 34.dp,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = labelFontSize,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        CompactInputBox(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            fieldTestTag = fieldTestTag,
            containerColor = containerColor,
            minHeight = minHeight,
            trailingContent = trailingContent
        )
    }
}

@Composable
fun SavedEquipmentPairRow(
    grinder: String,
    machine: String,
    rememberedGrinders: List<String>,
    rememberedMachines: List<String>,
    preferredGrinder: String,
    preferredMachine: String,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
    grinderLabel: String = "GRINDER",
    machineLabel: String = "MACHINE",
    grinderPlaceholder: String = "e.g. DF64 Gen 2",
    machinePlaceholder: String = "e.g. Bianca V3",
    grinderFieldTag: String,
    machineFieldTag: String,
    tagPrefix: String,
    machineContentDescription: String = "Select saved machine or none",
    containerColor: Color = CoffeeBackground,
    labelFontSize: TextUnit = 9.sp,
    minHeight: Dp = 34.dp
) {
    val grinderOptions = remember(preferredGrinder, rememberedGrinders) {
        mergeEquipmentChoices(preferredGrinder, rememberedGrinders)
    }
    val machineOptions = remember(preferredMachine, rememberedMachines) {
        mergeEquipmentChoices(preferredMachine, rememberedMachines)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactLabeledField(
            label = grinderLabel,
            value = grinder,
            onValueChange = onGrinderChange,
            placeholder = grinderPlaceholder,
            fieldTestTag = grinderFieldTag,
            containerColor = containerColor,
            labelFontSize = labelFontSize,
            minHeight = minHeight,
            modifier = Modifier.weight(1f),
            trailingContent = if (grinderOptions.isNotEmpty() || grinder.isNotBlank()) {
                {
                    EquipmentDropdownBadge(
                        options = grinderOptions,
                        currentValue = grinder,
                        preferredValue = preferredGrinder,
                        onSelect = onGrinderChange,
                        buttonTestTag = "btn_pick_${tagPrefix}_grinder",
                        optionTestTagPrefix = "option_${tagPrefix}_grinder",
                        contentDescription = "Select saved grinder or none",
                        onRemove = null,
                        includeNoneOption = true
                    )
                }
            } else null
        )
        CompactLabeledField(
            label = machineLabel,
            value = machine,
            onValueChange = onMachineChange,
            placeholder = machinePlaceholder,
            fieldTestTag = machineFieldTag,
            containerColor = containerColor,
            labelFontSize = labelFontSize,
            minHeight = minHeight,
            modifier = Modifier.weight(1f),
            trailingContent = if (machineOptions.isNotEmpty() || machine.isNotBlank()) {
                {
                    EquipmentDropdownBadge(
                        options = machineOptions,
                        currentValue = machine,
                        preferredValue = preferredMachine,
                        onSelect = onMachineChange,
                        buttonTestTag = "btn_pick_${tagPrefix}_machine",
                        optionTestTagPrefix = "option_${tagPrefix}_machine",
                        contentDescription = machineContentDescription,
                        onRemove = null,
                        includeNoneOption = true
                    )
                }
            } else null
        )
    }
}

private fun mergeEquipmentChoices(preferred: String, remembered: List<String>): List<String> =
    buildList {
        val pref = preferred.trim()
        if (pref.isNotBlank()) add(pref)
        remembered.forEach { item ->
            val clean = item.trim()
            if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                add(clean)
            }
        }
    }

@Composable
fun TempUnitTogglePill(
    selectedUnit: TempDisplayUnit,
    onSelectUnit: (TempDisplayUnit) -> Unit,
    containerTestTag: String,
    unitTestTag: (TempDisplayUnit) -> String
) {
    Row(
        modifier = Modifier
            .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
            .border(0.5.dp, CoffeeBorder, RoundedCornerShape(6.dp))
            .padding(2.dp)
            .testTag(containerTestTag),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TempDisplayUnit.entries.forEach { unitOption ->
            val isActive = selectedUnit == unitOption
            Box(
                modifier = Modifier
                    .size(width = 24.dp, height = 22.dp)
                    .background(
                        color = if (isActive) CoffeePrimary else Color.Transparent,
                        shape = RoundedCornerShape(4.dp)
                    )
                    .clickable { onSelectUnit(unitOption) }
                    .testTag(unitTestTag(unitOption)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = unitOption.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) CoffeeBackground else CoffeeTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Resolves updated country/region pair with bidirectional atlas matching:
 * - Selecting a country canonicalizes any existing region inside that country.
 * - Selecting a region across the atlas automatically populates the matching country if empty or different.
 */
fun resolveOriginCountryChange(newCountry: String, currentRegion: String): Pair<String, String> {
    val nextZone = if (newCountry.isBlank()) {
        ""
    } else if (currentRegion.isNotBlank()) {
        CoffeeCountries.resolveCanonicalRegionForCountry(newCountry, currentRegion)
    } else {
        ""
    }
    return newCountry to nextZone
}

fun resolveOriginRegionChange(currentCountry: String, newZone: String): Pair<String, String> {
    if (newZone.isBlank()) return currentCountry to ""
    val inCurrent = if (currentCountry.isNotBlank()) {
        CoffeeCountries.resolveCanonicalRegionForCountry(currentCountry, newZone)
    } else ""
    val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(newZone)
    return when {
        inCurrent.isNotBlank() -> currentCountry to inCurrent
        otherMatch != null && (currentCountry.isBlank() || !otherMatch.first.canonicalName.equals(currentCountry, ignoreCase = true)) ->
            otherMatch.first.canonicalName to otherMatch.second
        else -> currentCountry to newZone
    }
}
