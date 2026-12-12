package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeProcessEntity
import com.example.data.process.CoffeeProcessManager
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeTextMuted
import com.example.util.SearchUtils
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class CoffeeProcessActions(
    val processesFlow: StateFlow<List<CoffeeProcessEntity>> = CoffeeProcessManager.processesFlow,
    val onAddProcess: (String) -> Unit = { CoffeeProcessManager.addProcessLocal(it) },
    val onDeleteProcess: (CoffeeProcessEntity) -> Unit = { CoffeeProcessManager.deleteProcessLocal(it.processKey) }
)

val LocalCoffeeProcessActions = staticCompositionLocalOf { CoffeeProcessActions() }

@Composable
fun ProcessSelectorField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = "PROCESS",
    placeholder: String = "Washed / Natural",
    fieldTestTag: String = "input_coffee_process",
    dropdownButtonTestTag: String = "${fieldTestTag}_dropdown",
    containerColor: Color = CoffeeBackground,
    labelFontSize: TextUnit = 9.sp,
    minHeight: Dp = 32.dp,
    fontSize: TextUnit = 11.5.sp,
    placeholderFontSize: TextUnit = 11.sp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    processes: List<CoffeeProcessEntity>? = null,
    onAddProcess: ((String) -> Unit)? = null,
    onDeleteProcess: ((CoffeeProcessEntity) -> Unit)? = null
) {
    val actions = LocalCoffeeProcessActions.current
    val flowProcesses by actions.processesFlow.collectAsState()
    val resolvedProcesses = processes ?: flowProcesses
    val resolveAdd: (String) -> Unit = onAddProcess ?: actions.onAddProcess
    val resolveDelete: (CoffeeProcessEntity) -> Unit = onDeleteProcess ?: actions.onDeleteProcess

    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = labelFontSize,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            CompactInputBox(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                fieldTestTag = fieldTestTag,
                containerColor = containerColor,
                minHeight = minHeight,
                fontSize = fontSize,
                placeholderFontSize = placeholderFontSize,
                keyboardOptions = keyboardOptions,
                modifier = Modifier.fillMaxWidth(),
                trailingContent = {
                    FieldSelectButton(
                        onClick = { expanded = true },
                        contentDescription = "Select process",
                        testTag = dropdownButtonTestTag
                    )
                }
            )

            ProcessSelectorDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                selectedValue = value,
                onValueSelected = onValueChange,
                processes = resolvedProcesses,
                onAddProcess = resolveAdd,
                onDeleteProcess = resolveDelete,
                testTagPrefix = fieldTestTag
            )
        }
    }
}

@Composable
fun FieldSelectButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier
            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 5.dp else 6.dp,
                vertical = if (compact) 1.dp else 2.dp
            )
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)
    ) {
        Text(
            text = "Select",
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            maxLines = 1,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = contentDescription,
            tint = CoffeePrimary,
            modifier = Modifier.size(if (compact) 13.dp else 14.dp)
        )
    }
}

@Composable
fun ProcessSelectorDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    selectedValue: String,
    onValueSelected: (String) -> Unit,
    processes: List<CoffeeProcessEntity>,
    onAddProcess: (String) -> Unit,
    onDeleteProcess: (CoffeeProcessEntity) -> Unit,
    testTagPrefix: String = "process"
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddProcessDialog by remember { mutableStateOf(false) }
    var newProcessText by remember { mutableStateOf("") }

    val sortedProcesses = remember(processes) {
        processes.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.canonicalName })
    }
    val filteredProcesses = remember(sortedProcesses, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) sortedProcesses
        else sortedProcesses.filter { SearchUtils.matches(it.canonicalName, q) }
    }

    SearchableSelectorDropdownMenu(
        expanded = expanded,
        onDismissRequest = {
            searchQuery = ""
            onDismissRequest()
        },
        items = filteredProcesses,
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        isItemSelected = { it.canonicalName.equals(selectedValue.trim(), ignoreCase = true) },
        itemTitle = { it.canonicalName },
        onSelectItem = { item ->
            searchQuery = ""
            onDismissRequest()
            onValueSelected(item.canonicalName)
        },
        emptyText = "No processes listed",
        searchPlaceholder = "Search process...",
        searchInputTestTag = "${testTagPrefix}_search",
        listTestTag = "${testTagPrefix}_dropdown_list",
        menuModifier = Modifier.width(220.dp),
        listMaxHeight = 200.dp,
        showSearchBar = true,
        searchBarModifier = Modifier.testTag("${testTagPrefix}_search_bar"),
        clearSearchTestTag = "${testTagPrefix}_clear_search",
        itemTestTag = { "process_option_${it.processKey.replace(" ", "_")}" },
        headerContent = if (selectedValue.isNotBlank()) {
            {
                DropdownMenuItem(
                    text = { Text("Clear process", color = CoffeeTextMuted, fontSize = 11.5.sp) },
                    onClick = {
                        searchQuery = ""
                        onDismissRequest()
                        onValueSelected("")
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("process_option_clear")
                )
                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
            }
        } else null,
        itemTrailingContent = { item ->
            val slug = item.processKey.replace(" ", "_")
            IconButton(
                onClick = {
                    onDeleteProcess(item)
                    if (selectedValue.trim().equals(item.canonicalName, ignoreCase = true)) {
                        onValueSelected("")
                    }
                },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("btn_delete_process_$slug")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete process ${item.canonicalName}",
                    tint = CoffeeDanger,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        footerContent = {
            val queryTrimmed = searchQuery.trim()
            val hasExactMatch = sortedProcesses.any { it.canonicalName.equals(queryTrimmed, ignoreCase = true) }
            DropdownMenuItem(
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (queryTrimmed.isNotEmpty() && !hasExactMatch) {
                                "Add \"$queryTrimmed\""
                            } else {
                                "Add process…"
                            },
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                onClick = {
                    if (queryTrimmed.isNotEmpty() && !hasExactMatch) {
                        val cleaned = CoffeeProcessEntity.cleanDisplayName(queryTrimmed)
                        onAddProcess(cleaned)
                        onValueSelected(cleaned)
                        searchQuery = ""
                        onDismissRequest()
                    } else {
                        newProcessText = ""
                        searchQuery = ""
                        onDismissRequest()
                        showAddProcessDialog = true
                    }
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .testTag("process_option_add")
            )
        }
    )

    if (showAddProcessDialog) {
        SingleFieldInputDialog(
            title = "Add Process",
            value = newProcessText,
            onValueChange = { newProcessText = it },
            placeholder = "e.g. Honey, Carbonic Maceration",
            confirmLabel = "Add",
            onConfirm = {
                val cleaned = CoffeeProcessEntity.cleanDisplayName(newProcessText)
                showAddProcessDialog = false
                if (cleaned.isNotBlank()) {
                    onAddProcess(cleaned)
                    onValueSelected(cleaned)
                }
            },
            onDismiss = { showAddProcessDialog = false },
            inputTestTag = "input_custom_process",
            confirmTestTag = "btn_confirm_custom_process"
        )
    }
}
