package com.example.ui.dialogs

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
internal fun LensPhotoUploadSection(
    isAnySideLoaded: Boolean,
    loadedCount: Int,
    isScanningAny: Boolean,
    hasFailedScan: Boolean,
    onPickMultiPhotos: () -> Unit,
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
                            isScanningAny -> "Scanning photo(s) (${loadedCount.coerceAtLeast(1)})…"
                            loadedCount == 1 -> "1 Photo Loaded (OCR Ready)"
                            loadedCount >= 2 -> "2 Photos Loaded (OCR Ready)"
                            else -> "Upload Label Photo(s)"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAnySideLoaded) CoffeePrimary else CoffeeText
                    )
                    Text(
                        text = if (isAnySideLoaded) {
                            "Tap Change to replace photo(s) • Survives rotation"
                        } else {
                            "Pick 1 or 2 photos (front & back)"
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
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isScanningAny -> "Scanning ${loadedCount.coerceAtLeast(1)} photo(s)…"
                        hasFailedScan -> "Scan had an error — tap Re-scan"
                        else -> "$loadedCount photo(s) scanned"
                    },
                    fontSize = 11.sp,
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
                        Text("Retry", fontSize = 11.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .background(CoffeePrimary, RoundedCornerShape(8.dp))
                    .clickable { onRescanLoaded() }
                    .padding(horizontal = 10.dp, vertical = 9.dp)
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
                    .padding(horizontal = 9.dp, vertical = 9.dp)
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
