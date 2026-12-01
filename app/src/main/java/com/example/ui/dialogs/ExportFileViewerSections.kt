package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun ExportFileViewerHeader(
    customTitle: String?,
    customContent: String?,
    selectedFormat: String,
    onSelectFormat: (String) -> Unit,
    currentFileName: String,
    formattedSize: String,
    linesCount: Int,
    coffeesCount: Int,
    onDismiss: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = customTitle ?: "Exported File Preview",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp).testTag("btn_close_file_viewer")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = CoffeeTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (customContent == null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFormat == "JSON",
                    onClick = { onSelectFormat("JSON") },
                    label = { Text("JSON Document (.json)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoffeePrimary,
                        selectedLabelColor = CoffeeBackground,
                        containerColor = CoffeeSurfaceVariant,
                        labelColor = CoffeeText
                    ),
                    modifier = Modifier.testTag("chip_format_json")
                )

                FilterChip(
                    selected = selectedFormat == "CSV",
                    onClick = { onSelectFormat("CSV") },
                    label = { Text("CSV Spreadsheet (.csv)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoffeePrimary,
                        selectedLabelColor = CoffeeBackground,
                        containerColor = CoffeeSurfaceVariant,
                        labelColor = CoffeeText
                    ),
                    modifier = Modifier.testTag("chip_format_csv")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentFileName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "$formattedSize  •  $linesCount lines  •  $coffeesCount coffees",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted
                )
            }

            Box(
                modifier = Modifier
                    .background(CoffeeSurfaceVariant, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = selectedFormat,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary
                )
            }
        }
    }
}

@Composable
internal fun ExportFileSearchAndContentViewer(
    fileSearchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isLoading: Boolean,
    lines: List<String>,
    filteredLineIndices: Set<Int>?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp)
    ) {
        BasicTextField(
            value = fileSearchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 13.sp,
                color = CoffeeText
            ),
            cursorBrush = SolidColor(CoffeePrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("input_search_file_content"),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CoffeeBackground, RoundedCornerShape(8.dp))
                        .border(1.dp, if (fileSearchQuery.isNotEmpty()) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = if (fileSearchQuery.isNotEmpty()) CoffeePrimary else CoffeeTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (fileSearchQuery.isEmpty()) {
                            Text(
                                text = "Find in file…",
                                color = CoffeeTextMuted,
                                fontSize = 13.sp
                            )
                        }
                        innerTextField()
                    }
                    if (fileSearchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = CoffeeTextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        val horizontalScrollState = rememberScrollState()
        val listState = rememberLazyListState()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Generating file preview...", color = CoffeeTextMuted, fontSize = 13.sp)
                }
            } else if (lines.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("File is empty", color = CoffeeTextMuted, fontSize = 13.sp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxHeight()
                            .testTag("list_file_lines")
                    ) {
                        itemsIndexed(lines) { index, line ->
                            val isMatch = filteredLineIndices == null || filteredLineIndices.contains(index)
                            val lineBackground = if (filteredLineIndices != null && isMatch) {
                                CoffeePrimary.copy(alpha = 0.15f)
                            } else {
                                Color.Transparent
                            }

                            Row(
                                modifier = Modifier
                                    .background(lineBackground)
                                    .padding(vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "%3d".format(index + 1),
                                    color = if (isMatch) CoffeeTextMuted else CoffeeTextMuted.copy(alpha = 0.4f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(32.dp)
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = line,
                                    color = if (isMatch) CoffeeText else CoffeeTextMuted.copy(alpha = 0.4f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExportFileViewerConfirmButtons(
    copiedToClipboard: Boolean,
    onSaveAsFile: () -> Unit,
    onShareFile: () -> Unit,
    onCopyText: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSaveAsFile,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_save_file_to_device")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = CoffeeBackground,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Save as File",
                    color = CoffeeBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = onShareFile,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_share_export_file")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Share File",
                    color = CoffeeText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCopyText,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary),
                modifier = Modifier.testTag("btn_copy_file_content")
            ) {
                Icon(
                    imageVector = if (copiedToClipboard) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = if (copiedToClipboard) CoffeeSuccess else CoffeeTextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (copiedToClipboard) "Copied ✓" else "Copy Text",
                    fontSize = 11.sp
                )
            }

            TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_done_file_viewer")) {
                Text("Done", color = CoffeeTextSecondary, fontSize = 13.sp)
            }
        }
    }
}
