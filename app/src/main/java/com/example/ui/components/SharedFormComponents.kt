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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun coffeeTextFieldColors(
    containerColor: Color = CoffeeBackground,
    focusedBorderColor: Color = CoffeePrimary,
    unfocusedBorderColor: Color = CoffeeBorder
) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorderColor,
    unfocusedBorderColor = unfocusedBorderColor,
    focusedTextColor = CoffeeText,
    unfocusedTextColor = CoffeeText,
    cursorColor = CoffeePrimary,
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor
)

@Composable
fun CoffeeSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    inputTestTag: String,
    modifier: Modifier = Modifier,
    containerColor: Color = CoffeeSurface,
    height: Dp = 44.dp,
    centeredPlaceholder: Boolean = false,
    placeholderFontSize: TextUnit = 12.sp,
    textFontSize: TextUnit = 13.sp,
    searchIconTint: Color? = null,
    clearContentDescription: String = "Clear search",
    clearTestTag: String? = null
) {
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(
            fontSize = textFontSize,
            color = CoffeeText,
            textAlign = if (centeredPlaceholder) TextAlign.Center else TextAlign.Start
        ),
        cursorBrush = SolidColor(CoffeePrimary),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .testTag(inputTestTag),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(containerColor, RoundedCornerShape(10.dp))
                    .border(
                        width = 1.dp,
                        color = if (query.isNotBlank()) CoffeePrimary else CoffeeBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = searchIconTint ?: if (query.isNotBlank()) CoffeePrimary else CoffeeTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (centeredPlaceholder) Alignment.Center else Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = CoffeeTextMuted,
                            fontSize = placeholderFontSize,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (centeredPlaceholder) TextAlign.Center else TextAlign.Start,
                            modifier = if (centeredPlaceholder) Modifier.fillMaxWidth() else Modifier
                        )
                    }
                    innerTextField()
                }
                if (query.isNotBlank()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier
                            .size(26.dp)
                            .then(if (clearTestTag != null) Modifier.testTag(clearTestTag) else Modifier)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = clearContentDescription,
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    )
}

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
    itemTestTag: ((T) -> String)? = null,
    headerContent: (@Composable () -> Unit)? = null,
    itemTrailingContent: (@Composable (T) -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null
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
        if (headerContent != null) {
            headerContent()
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
                                if (itemTrailingContent != null) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    itemTrailingContent(item)
                                } else if (selected && subtitle != null) {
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
        if (footerContent != null) {
            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
            footerContent()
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
    fontWeight: FontWeight = FontWeight.Medium,
    placeholderFontSize: TextUnit = 11.sp,
    verticalPadding: Dp = 6.dp,
    horizontalPadding: Dp = 8.dp,
    textAlign: TextAlign = TextAlign.Start,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val boxAlignment = when {
        !singleLine -> Alignment.TopStart
        textAlign == TextAlign.Center -> Alignment.Center
        else -> Alignment.CenterStart
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(containerColor, RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = boxAlignment
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = boxAlignment
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = placeholderFontSize,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = textAlign,
                        modifier = if (textAlign == TextAlign.Center) Modifier.fillMaxWidth() else Modifier
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    keyboardOptions = keyboardOptions,
                    textStyle = TextStyle(
                        fontSize = fontSize,
                        color = CoffeeText,
                        fontWeight = fontWeight,
                        textAlign = textAlign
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
    fontSize: TextUnit = 11.5.sp,
    fontWeight: FontWeight = FontWeight.Medium,
    placeholderFontSize: TextUnit = 11.sp,
    horizontalPadding: Dp = 8.dp,
    verticalPadding: Dp = 6.dp,
    textAlign: TextAlign = TextAlign.Start,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (textAlign == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start
    ) {
        Text(
            text = label,
            fontSize = labelFontSize,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            modifier = if (textAlign == TextAlign.Center) Modifier.fillMaxWidth() else Modifier
        )
        Spacer(modifier = Modifier.height(2.dp))
        CompactInputBox(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            fieldTestTag = fieldTestTag,
            containerColor = containerColor,
            minHeight = minHeight,
            fontSize = fontSize,
            fontWeight = fontWeight,
            placeholderFontSize = placeholderFontSize,
            horizontalPadding = horizontalPadding,
            verticalPadding = verticalPadding,
            textAlign = textAlign,
            keyboardOptions = keyboardOptions,
            trailingContent = trailingContent
        )
    }
}
