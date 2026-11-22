package com.example.ui.dialogs

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import com.example.ui.LensSideScanState
import com.example.ui.LensSideStatus
import com.example.ui.components.CameraScannerOverlay
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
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
                .padding(vertical = 8.dp)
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
                .padding(vertical = 8.dp)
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
                    .padding(horizontal = 12.dp, vertical = 10.dp)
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
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                    Text(
                        text = activeSelectedCoffee?.let {
                            "Current: ${it.coffee.displayOrigin.ifBlank { "No origin" }} · ${it.recipes.size} existing recipe(s)"
                        } ?: "Tap to search and select from ${allCoffees.size} coffees",
                        color = if (activeSelectedCoffee != null) CoffeeTextSecondary else CoffeePrimary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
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
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Search", fontSize = 11.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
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

    Spacer(modifier = Modifier.height(8.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeBackground, RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Info, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Recipe Rule: If scanned parameters (grams, yield, time, grind) match an existing recipe for this coffee, the recipe is not updated. If parameters are different, a new recipe will be posted in this coffee container.",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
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
            .padding(10.dp)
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
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Active Label Extraction Rules",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 2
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
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("badge_rules_verification_summary")
                    ) {
                        Text(
                            text = "Matched ${verification.matchedCount}/${verification.items.size} rules",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            verification.items.forEach { item ->
                LensExtractionRuleRow(item = item, showStatus = showVerification)
            }
            if (showVerification && verification.ignoredCandidates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ignored (outside rules): ${verification.ignoredCandidates.joinToString(", ")}",
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_rules_ignored_candidates")
                )
            }
        }
    }
}

@Composable
private fun LensExtractionRuleRow(
    item: ExtractionRuleCheckItem,
    showStatus: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "• ${item.ruleLabel}",
            fontSize = 11.sp,
            color = CoffeeTextSecondary,
            modifier = Modifier.weight(1f)
        )
        if (showStatus) {
            Spacer(modifier = Modifier.width(6.dp))
            val (badgeText, badgeColor) = when (item.status) {
                RuleMatchStatus.MATCHED -> "✓ ${item.detectedValue}" to CoffeeSuccess
                RuleMatchStatus.OUT_OF_RANGE -> "! ${item.detectedValue} out of range" to CoffeeWarning
                RuleMatchStatus.MISSING -> "—" to CoffeeTextMuted
            }
            Text(
                text = badgeText,
                fontSize = 10.sp,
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
internal fun LensLiveCameraSection(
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
    onStopCameraUi: () -> Unit,
    onToggleCameraClick: () -> Unit
) {
    AnimatedVisibility(visible = isLiveCameraActive) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(350.dp)
                .background(Color.Black, RoundedCornerShape(14.dp))
                .border(1.dp, CoffeePrimary, RoundedCornerShape(14.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        // TextureView (COMPATIBLE) avoids SurfaceView window/Z-order crashes inside Compose Dialogs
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
        Spacer(modifier = Modifier.height(12.dp))
    }

    Button(
        onClick = onToggleCameraClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("btn_lens_live_camera"),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isLiveCameraActive) CoffeeSurfaceVariant else CoffeePrimary
        )
    ) {
        Icon(
            Icons.Default.CameraAlt,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isLiveCameraActive) "Stop Camera" else "Live Camera Scan",
            color = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
internal fun LensPhotoUploadSection(
    isAnySideLoaded: Boolean,
    loadedCount: Int,
    isScanningAny: Boolean,
    side1State: LensSideScanState,
    side2State: LensSideScanState,
    onPickMultiPhotos: () -> Unit,
    onPickSide1: () -> Unit,
    onRetrySide1: () -> Unit,
    onClearSide1: () -> Unit,
    onPickSide2: () -> Unit,
    onRetrySide2: () -> Unit,
    onClearSide2: () -> Unit,
    onRescanLoaded: () -> Unit,
    onClearAllPhotos: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isAnySideLoaded) CoffeePrimary.copy(alpha = 0.12f) else CoffeeSurfaceVariant,
                RoundedCornerShape(10.dp)
            )
            .border(
                1.dp,
                if (isAnySideLoaded) CoffeePrimary else CoffeeBorder,
                RoundedCornerShape(10.dp)
            )
            .clickable { onPickMultiPhotos() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("btn_lens_pick_photos")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            if (isAnySideLoaded) CoffeePrimary else CoffeeBackground,
                            RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isScanningAny) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CoffeePrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (isAnySideLoaded) Icons.Default.Check else Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isAnySideLoaded) CoffeeBackground else CoffeePrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = when {
                            isScanningAny -> "Background scanning (${loadedCount.coerceAtLeast(1)} side)…"
                            loadedCount == 1 -> "1 Bag Side Loaded (OCR Ready)"
                            loadedCount >= 2 -> "2 Bag Sides Loaded (OCR Ready)"
                            else -> "Upload Label Photo(s)"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAnySideLoaded) CoffeePrimary else CoffeeText
                    )
                    Text(
                        text = if (isAnySideLoaded) {
                            "Pick Side 1 or Side 2 anytime • Survives rotation"
                        } else {
                            "Select 1 photo (full info) or 2 photos (both sides)"
                        },
                        fontSize = 11.sp,
                        color = CoffeeTextMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .background(CoffeeBackground.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isAnySideLoaded) "Change" else "Browse",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isAnySideLoaded) CoffeePrimary else CoffeeTextSecondary
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SidePickerCard(
            sideLabel = "Side 1 (Front)",
            sideState = side1State,
            buttonTestTag = "btn_lens_pick_side1",
            retryTestTag = "btn_retry_side1",
            clearTestTag = "btn_clear_side1",
            onPick = onPickSide1,
            onRetry = onRetrySide1,
            onClear = onClearSide1,
            modifier = Modifier.weight(1f)
        )

        SidePickerCard(
            sideLabel = "Side 2 (Back)",
            sideState = side2State,
            buttonTestTag = "btn_lens_pick_side2",
            retryTestTag = "btn_retry_side2",
            clearTestTag = "btn_clear_side2",
            onPick = onPickSide2,
            onRetry = onRetrySide2,
            onClear = onClearSide2,
            modifier = Modifier.weight(1f)
        )

        if (isAnySideLoaded) {
            Box(
                modifier = Modifier
                    .background(CoffeePrimary, RoundedCornerShape(8.dp))
                    .clickable { onRescanLoaded() }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("btn_lens_rescan"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = "Re-scan loaded photos",
                    tint = CoffeeBackground,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .clickable { onClearAllPhotos() }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("btn_lens_clear_photos"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Clear photos",
                    tint = CoffeeTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun LensScanStatusBanner(
    scanStatusMessage: String?,
    scanErrorDetail: String?
) {
    if (scanStatusMessage != null || scanErrorDetail != null) {
        Spacer(modifier = Modifier.height(8.dp))
        val isErr = scanErrorDetail != null
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isErr) CoffeeDanger.copy(alpha = 0.12f) else CoffeePrimary.copy(alpha = 0.12f),
                    RoundedCornerShape(8.dp)
                )
                .border(
                    1.dp,
                    if (isErr) CoffeeDanger else CoffeePrimary.copy(alpha = 0.6f),
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("lens_scan_status_banner")
        ) {
            Text(
                text = scanErrorDetail ?: scanStatusMessage.orEmpty(),
                fontSize = 11.sp,
                color = if (isErr) CoffeeDanger else CoffeePrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun LensSamplePresetsAndRawTextSection(
    rawText: String,
    onSelectPresetText: (String) -> Unit,
    onRawTextChanged: (String) -> Unit
) {
    Text(
        text = "SAMPLE LABEL PRESETS",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp
    )
    Spacer(modifier = Modifier.height(4.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SamplePresetChip("Guido Kenya (18.2g, 40ml, 27s, 1.2)") {
            onSelectPresetText("Guido Coffee Roasters\nKenya Kagumo\nOrigin: Kenya · Kirinyaga 1600–1800m\nProcess: Washed · Variety: SL28, SL34\nNotes: Almond, blackberry, pomegranate\nDose: 18.2g Yield: 40ml Time: 27s Grind: 1.2")
        }
        SamplePresetChip("Mabo Condor (18.2g, 40ml, 35s, 1.1)") {
            onSelectPresetText("Mabo Condor Project\nColombia · Tolima/Huila 1700m\nProcess: Washed\nVariety: Caturra, Castillo\nNotes: Vanilla, caramel, orange, mandarin\n18.2g, 40ml, 35s, grind 1.1")
        }
        SamplePresetChip("Upgraded Diego (18.2g, 6.5 SSP burrs)") {
            onSelectPresetText("Guido Diego Bermudez\nColombia Cauca 1800m\nProcess: Thermal Shock\nVariety: Castillo\nNotes: Raspberry, grenadine\nUpgraded SSP burrs\n18.2g, 40ml, 6.5 grind")
        }
        SamplePresetChip("Arusha Rwanda (18.2g, 23s, 6 grind)") {
            onSelectPresetText("Arusha Roastery\nRwanda Musozi 1900m\nNatural\nVariety: Red Bourbon\nStrawberry, pomelo\n18.2g, 40ml, 23s, 6 grind")
        }
        SamplePresetChip(
            text = "Handwritten Pen (18,2/6,5/3O/4O)",
            modifier = Modifier.testTag("chip_preset_handwritten_rules")
        ) {
            onSelectPresetText("18,2 / 6,5 / 3O / 4O\n250g · 14s · 20.09.2026")
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "SCANNED LABEL TEXT",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp
    )
    Spacer(modifier = Modifier.height(4.dp))
    OutlinedTextField(
        value = rawText,
        onValueChange = onRawTextChanged,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("input_lens_text"),
        minLines = 3,
        maxLines = 5,
        colors = coffeeTextFieldColors()
    )
}

@Composable
internal fun SidePickerCard(
    sideLabel: String,
    sideState: LensSideScanState,
    buttonTestTag: String,
    retryTestTag: String,
    clearTestTag: String,
    onPick: () -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLoaded = sideState.uri != null
    val statusText = when (sideState.status) {
        LensSideStatus.IDLE -> "+ $sideLabel"
        LensSideStatus.QUEUED -> "$sideLabel · Queued"
        LensSideStatus.ANALYZING -> "$sideLabel · Scanning…"
        LensSideStatus.DONE -> "✓ $sideLabel"
        LensSideStatus.FAILED -> "$sideLabel · Failed"
    }
    val borderColor = when (sideState.status) {
        LensSideStatus.FAILED -> CoffeeDanger
        LensSideStatus.DONE -> CoffeeSuccess
        LensSideStatus.QUEUED, LensSideStatus.ANALYZING -> CoffeePrimary
        LensSideStatus.IDLE -> CoffeeBorder
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .clickable(enabled = true) { onPick() }
                .padding(horizontal = 8.dp, vertical = 7.dp)
                .testTag(buttonTestTag),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (sideState.status == LensSideStatus.ANALYZING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = CoffeePrimary
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = statusText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (sideState.status) {
                    LensSideStatus.FAILED -> CoffeeDanger
                    LensSideStatus.DONE -> CoffeeSuccess
                    LensSideStatus.QUEUED, LensSideStatus.ANALYZING -> CoffeePrimary
                    LensSideStatus.IDLE -> CoffeeTextSecondary
                },
                maxLines = 1
            )
        }

        if (isLoaded && (sideState.status == LensSideStatus.FAILED || sideState.status == LensSideStatus.DONE)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (sideState.status == LensSideStatus.FAILED) {
                    Row(
                        modifier = Modifier
                            .clickable { onRetry() }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag(retryTestTag),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry scan",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Retry", fontSize = 10.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Text(
                    text = "Remove",
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    modifier = Modifier
                        .clickable { onClear() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag(clearTestTag)
                )
            }
        }
    }
}
