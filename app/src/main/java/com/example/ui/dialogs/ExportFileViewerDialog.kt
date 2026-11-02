package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeRepository
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExportFileViewerDialog(
    coffees: List<CoffeeWithRecipes>,
    roasters: List<RoasterEntity>,
    repository: CoffeeRepository,
    initialFormat: String = "JSON",
    customContent: String? = null,
    customTitle: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(initialFormat) } // "JSON" or "CSV"
    var fileContent by remember { mutableStateOf(customContent ?: "") }
    var isLoading by remember { mutableStateOf(customContent == null) }
    var copiedToClipboard by remember { mutableStateOf(false) }
    var fileSearchQuery by remember { mutableStateOf("") }

    val dateStamp = remember {
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
    }

    val currentFileName by remember(selectedFormat, customTitle) {
        derivedStateOf {
            if (customTitle != null) {
                customTitle
            } else if (selectedFormat == "CSV") {
                "coffee_recipes_$dateStamp.csv"
            } else {
                "coffee_recipes_$dateStamp.json"
            }
        }
    }

    val currentMimeType by remember(selectedFormat) {
        derivedStateOf {
            if (selectedFormat == "CSV") "text/csv" else "application/json"
        }
    }

    // Generate export content when format changes (if not customContent)
    LaunchedEffect(selectedFormat, coffees, roasters) {
        if (customContent == null) {
            isLoading = true
            withContext(Dispatchers.IO) {
                fileContent = if (selectedFormat == "CSV") {
                    repository.exportToCSV(coffees)
                } else {
                    repository.exportToJSON(coffees, roasters)
                }
            }
            isLoading = false
            copiedToClipboard = false
        }
    }

    // Storage Access Framework CreateDocument launcher for real file saving
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(currentMimeType)
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(fileContent.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Saved file directly to device ✓", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val lines = remember(fileContent) {
        if (fileContent.isEmpty()) emptyList() else fileContent.lines()
    }

    val filteredLineIndices = remember(lines, fileSearchQuery) {
        if (fileSearchQuery.isBlank()) {
            null
        } else {
            val q = fileSearchQuery.trim().lowercase()
            lines.mapIndexedNotNull { idx, line ->
                if (line.lowercase().contains(q)) idx else null
            }.toSet()
        }
    }

    val byteCount = remember(fileContent) { fileContent.toByteArray(Charsets.UTF_8).size }
    val formattedSize = remember(byteCount) {
        if (byteCount < 1024) "$byteCount B" else "%.1f KB".format(byteCount / 1024f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .fillMaxHeight(0.92f)
            .testTag("dialog_export_file_viewer"),
        containerColor = CoffeeSurface,
        title = {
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

                // Format selector (JSON vs CSV) if not viewing custom external content
                if (customContent == null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFormat == "JSON",
                            onClick = { selectedFormat = "JSON" },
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
                            onClick = { selectedFormat = "CSV" },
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

                // File metadata strip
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
                            text = "$formattedSize  •  ${lines.size} lines  •  ${coffees.size} coffees",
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
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp)
            ) {
                // In-file search input (clean, vertically centered, non-clipped placeholder)
                BasicTextField(
                    value = fileSearchQuery,
                    onValueChange = { fileSearchQuery = it },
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
                                    onClick = { fileSearchQuery = "" },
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

                // The actual File Content Viewer with line numbers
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
                                        // Line number gutter
                                        Text(
                                            text = "%3d".format(index + 1),
                                            color = if (isMatch) CoffeeTextMuted else CoffeeTextMuted.copy(alpha = 0.4f),
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(32.dp)
                                        )

                                        Spacer(modifier = Modifier.width(8.dp))

                                        // Line content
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
        },
        confirmButton = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Primary File Actions: Save as File & Share File
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. SAVE FILE TO DEVICE
                    Button(
                        onClick = {
                            saveFileLauncher.launch(currentFileName)
                        },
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

                    // 2. SHARE FILE (Intent chooser with actual file attachment or text)
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    val cacheFile = File(context.cacheDir, currentFileName)
                                    cacheFile.writeText(fileContent, Charsets.UTF_8)
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        cacheFile
                                    )

                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = currentMimeType
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "Coffee Log Export - $currentFileName")
                                        putExtra(Intent.EXTRA_TEXT, fileContent)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share $currentFileName"))
                                } catch (e: Exception) {
                                    // Fallback to text send intent
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Coffee Log Export - $currentFileName")
                                        putExtra(Intent.EXTRA_TEXT, fileContent)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share $currentFileName"))
                                }
                            }
                        },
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

                // Secondary row: Copy text & Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Coffee Export", fileContent)
                            clipboard.setPrimaryClip(clip)
                            copiedToClipboard = true
                            Toast.makeText(context, "Copied file content to clipboard ✓", Toast.LENGTH_SHORT).show()
                        },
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
    )
}
