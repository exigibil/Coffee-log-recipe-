package com.example.ui.dialogs

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ExtractionRuleCheckItem
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.RuleMatchStatus
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CameraScannerOverlay
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import com.example.util.CameraHelper

@Composable
internal fun LensModeToggleRow(
    lensMode: LensMode,
    onSelectAddNew: () -> Unit,
    onSelectUpdateExisting: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .background(
                    if (lensMode == LensMode.ADD_NEW) CoffeePrimary else Color.Transparent,
                    RoundedCornerShape(6.dp)
                )
                .clickable { onSelectAddNew() }
                .padding(vertical = 6.dp)
                .testTag("tab_lens_add_new"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+ Add New",
                color = if (lensMode == LensMode.ADD_NEW) CoffeeBackground else CoffeeText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .background(
                    if (lensMode == LensMode.UPDATE_EXISTING) CoffeePrimary else Color.Transparent,
                    RoundedCornerShape(6.dp)
                )
                .clickable { onSelectUpdateExisting() }
                .padding(vertical = 6.dp)
                .testTag("tab_lens_update_existing"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↻ Update Existing",
                color = if (lensMode == LensMode.UPDATE_EXISTING) CoffeeBackground else CoffeeText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun LensUpdateExistingSection(
    allCoffees: List<CoffeeWithRecipes>,
    selectedCoffeeId: String?,
    activeSelectedCoffee: CoffeeWithRecipes?,
    isSelectCoffeePickerOpen: Boolean,
    onOpenPicker: () -> Unit,
    onDismissPicker: () -> Unit,
    onSelectCoffee: (String) -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text(
                text = "SELECT COFFEE TO UPDATE",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeBackground, RoundedCornerShape(8.dp))
                    .border(1.dp, CoffeePrimary, RoundedCornerShape(8.dp))
                    .clickable { onOpenPicker() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("dropdown_select_coffee_to_update"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeSelectedCoffee?.let { "${it.coffee.roaster} - ${it.coffee.name}" }
                            ?: "Select coffee to update…",
                        color = CoffeeText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1
                    )
                    Text(
                        text = activeSelectedCoffee?.let {
                            "Current: ${it.coffee.displayOrigin.ifBlank { "No origin" }} · ${it.recipes.size} existing recipe(s)"
                        } ?: "Tap to search from ${allCoffees.size} coffees",
                        color = if (activeSelectedCoffee != null) CoffeeTextSecondary else CoffeePrimary,
                        fontSize = 10.5.sp,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search coffees",
                        tint = CoffeePrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Search", fontSize = 10.5.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (isSelectCoffeePickerOpen) {
        SelectCoffeeToUpdateDialog(
            allCoffees = allCoffees,
            selectedCoffeeId = selectedCoffeeId ?: activeSelectedCoffee?.coffee?.id,
            onSelectCoffee = onSelectCoffee,
            onDismiss = onDismissPicker
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeBackground, RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Info, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Matching parameters keep existing recipes; changed parameters post a new recipe.",
                fontSize = 10.5.sp,
                color = CoffeeTextSecondary,
                lineHeight = 14.sp
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
internal fun LensExtractionRulesCard(
    rawText: String = "",
    parsedResult: ParsedLensResult = ParsedLensResult()
) {
    val showVerification = rawText.isNotBlank() ||
        parsedResult.dose.isNotBlank() ||
        parsedResult.yieldMl.isNotBlank() ||
        parsedResult.time.isNotBlank() ||
        parsedResult.grindSetting.isNotBlank()
    val verification = remember(rawText, parsedResult) {
        CoffeeLensParser.verifyActiveExtractionRules(rawText, parsedResult)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = CoffeeSurfaceVariant, shape = RoundedCornerShape(8.dp))
            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("card_lens_extraction_rules")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Active Extraction Rules",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showVerification) {
                    Spacer(modifier = Modifier.width(6.dp))
                    val allMatched = verification.matchedCount == verification.items.size
                    val badgeColor = if (allMatched) CoffeeSuccess else CoffeePrimary
                    Box(
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .background(badgeColor.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .border(0.5.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                            .testTag("badge_rules_verification_summary")
                    ) {
                        Text(
                            text = "Matched ${verification.matchedCount}/${verification.items.size} rules",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            verification.items.chunked(2).forEachIndexed { rowIndex, pair ->
                if (rowIndex > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    pair.forEach { item ->
                        LensExtractionRuleChip(
                            item = item,
                            showStatus = showVerification,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            if (showVerification && verification.ignoredCandidates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ignored: ${verification.ignoredCandidates.joinToString(", ")}",
                    fontSize = 9.5.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_rules_ignored_candidates")
                )
            }
        }
    }
}

private fun compactRuleLabel(item: ExtractionRuleCheckItem): String = when (item.fieldKey) {
    "dose" -> "Dose 17–20g"
    "yield" -> "Yield 35–40ml"
    "time" -> "Time 22–40s"
    "grind" -> "Grind 0.1–30"
    else -> item.ruleLabel
}

@Composable
private fun LensExtractionRuleChip(
    item: ExtractionRuleCheckItem,
    showStatus: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(CoffeeBackground.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = compactRuleLabel(item),
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = CoffeeTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (showStatus) {
            Spacer(modifier = Modifier.width(4.dp))
            val (badgeText, badgeColor) = when (item.status) {
                RuleMatchStatus.MATCHED -> "✓ ${item.detectedValue}" to CoffeeSuccess
                RuleMatchStatus.OUT_OF_RANGE -> "! ${item.detectedValue} out of range" to CoffeeWarning
                RuleMatchStatus.MISSING -> "—" to CoffeeTextMuted
            }
            Text(
                text = badgeText,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = if (item.status == RuleMatchStatus.MISSING) FontWeight.Normal else FontWeight.Bold,
                color = badgeColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("rule_status_${item.fieldKey}")
            )
        }
    }
}

@Composable
internal fun LensLiveCameraPreview(
    isLiveCameraActive: Boolean,
    isTorchEnabled: Boolean,
    context: Context,
    lifecycleOwner: LifecycleOwner,
    cameraHelper: CameraHelper,
    parsedResult: ParsedLensResult,
    rawText: String,
    onTextRecognized: (String) -> Unit,
    onPageRecognized: (OcrScanPage) -> Unit,
    onCameraError: (Throwable) -> Unit,
    onToggleTorch: () -> Unit,
    onSaveToLog: () -> Unit,
    onStopCameraUi: () -> Unit
) {
    AnimatedVisibility(visible = isLiveCameraActive) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(Color.Black, RoundedCornerShape(12.dp))
                .border(1.dp, CoffeePrimary, RoundedCornerShape(12.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }.also { previewView ->
                        try {
                            cameraHelper.startCamera(
                                lifecycleOwner = lifecycleOwner,
                                previewView = previewView,
                                onTextRecognized = onTextRecognized,
                                onError = { err ->
                                    Log.e("CoffeeLens", "Camera error", err)
                                    onCameraError(err)
                                    Toast.makeText(
                                        context,
                                        "Live camera unavailable — upload label photo(s) instead",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onPageRecognized = onPageRecognized
                            )
                        } catch (t: Throwable) {
                            Log.e("CoffeeLens", "PreviewView / Camera init failed", t)
                            onCameraError(t)
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            CameraScannerOverlay(
                parsedResult = parsedResult,
                isTorchEnabled = isTorchEnabled,
                onToggleTorch = onToggleTorch,
                onSaveToLog = onSaveToLog,
                onOpenDetails = onStopCameraUi,
                onCloseCamera = onStopCameraUi,
                rawOcrText = rawText,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (isLiveCameraActive) {
        Spacer(modifier = Modifier.height(8.dp))
    }
}
