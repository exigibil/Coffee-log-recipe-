package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun LensCaptureActionsRow(
    isLiveCameraActive: Boolean,
    isAnySideLoaded: Boolean,
    loadedCount: Int,
    isScanningAny: Boolean,
    hasFailedScan: Boolean,
    onToggleCameraClick: () -> Unit,
    onPickMultiPhotos: () -> Unit,
    onRescanLoaded: () -> Unit,
    onClearAllPhotos: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("row_lens_capture_actions"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onToggleCameraClick,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("btn_lens_live_camera"),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isLiveCameraActive) CoffeeSurfaceVariant else CoffeePrimary
            )
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (isLiveCameraActive) "Stop Camera" else "Live Camera",
                color = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isAnySideLoaded) CoffeePrimary.copy(alpha = 0.14f) else CoffeeSurfaceVariant,
                    RoundedCornerShape(10.dp)
                )
                .border(
                    1.dp,
                    if (isAnySideLoaded) CoffeePrimary else CoffeeBorder,
                    RoundedCornerShape(10.dp)
                )
                .clickable { onPickMultiPhotos() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("btn_lens_pick_photos"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isScanningAny) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = CoffeePrimary
                )
            } else {
                Icon(
                    imageVector = if (isAnySideLoaded) Icons.Default.Check else Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = CoffeePrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    isScanningAny -> "Scanning (${loadedCount.coerceAtLeast(1)})…"
                    loadedCount == 1 -> "1 Photo · Change"
                    loadedCount >= 2 -> "2 Photos · Change"
                    else -> "Upload Photos"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isAnySideLoaded) CoffeePrimary else CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (isAnySideLoaded) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .background(CoffeeBackground, RoundedCornerShape(8.dp))
                    .border(
                        1.dp,
                        if (hasFailedScan) CoffeeDanger else CoffeeBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isScanningAny -> "Scanning ${loadedCount.coerceAtLeast(1)} photo(s)…"
                        hasFailedScan -> "Scan error — tap Re-scan"
                        else -> "$loadedCount photo(s) scanned"
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasFailedScan) CoffeeDanger else CoffeeTextSecondary
                )
                if (hasFailedScan) {
                    Row(
                        modifier = Modifier
                            .clickable { onRescanLoaded() }
                            .padding(start = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry scan",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Retry", fontSize = 10.5.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .background(CoffeePrimary, RoundedCornerShape(8.dp))
                    .clickable { onRescanLoaded() }
                    .padding(horizontal = 9.dp, vertical = 7.dp)
                    .testTag("btn_lens_rescan"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = "Re-scan loaded photos",
                    tint = CoffeeBackground,
                    modifier = Modifier.size(15.dp)
                )
            }

            Box(
                modifier = Modifier
                    .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .clickable { onClearAllPhotos() }
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .testTag("btn_lens_clear_photos"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Clear photos",
                    tint = CoffeeTextMuted,
                    modifier = Modifier.size(15.dp)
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
        Spacer(modifier = Modifier.height(6.dp))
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
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("lens_scan_status_banner")
        ) {
            Text(
                text = scanErrorDetail ?: scanStatusMessage.orEmpty(),
                fontSize = 10.5.sp,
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
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp
    )
    Spacer(modifier = Modifier.height(3.dp))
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

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "SCANNED LABEL TEXT",
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp
    )
    Spacer(modifier = Modifier.height(3.dp))
    OutlinedTextField(
        value = rawText,
        onValueChange = onRawTextChanged,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("input_lens_text"),
        minLines = 2,
        maxLines = 4,
        colors = coffeeTextFieldColors()
    )
}
