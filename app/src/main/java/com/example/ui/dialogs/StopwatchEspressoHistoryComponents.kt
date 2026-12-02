package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.ui.EspressoShotRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatStopwatchCoffeeDisplayName(roaster: String, name: String): String {
    return listOf(roaster.trim(), name.trim())
        .filter { it.isNotBlank() }
        .joinToString(" – ")
}

@Composable
internal fun StopwatchSessionShotLogSection(
    shots: List<EspressoShotRecord>,
    onResetEspressoShots: () -> Unit,
    onDeleteEspressoShot: (Long, Int) -> Unit,
    onEditEspressoShot: (EspressoShotRecord) -> Unit = {},
    onExportShotSession: () -> Unit,
    onShareShotSession: () -> Unit
) {
    if (shots.isEmpty()) return
    val shotTimeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Spacer(modifier = Modifier.height(6.dp))
    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = "SESSION SHOT LOG (${shots.size}/${EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT})",
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .testTag("row_shot_log_actions"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onExportShotSession,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 36.dp)
                .testTag("btn_export_shot_session")
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Export shot session text",
                tint = CoffeePrimary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Export Text",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onShareShotSession,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, CoffeeBorder),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 36.dp)
                .testTag("btn_share_shot_session")
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = "Share shot session log",
                tint = CoffeeText,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Share Log",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onResetEspressoShots,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.55f)),
            modifier = Modifier
                .weight(0.85f)
                .heightIn(min = 36.dp)
                .testTag("btn_stopwatch_reset_shots")
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Reset session shot log",
                tint = CoffeeDanger,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Reset",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeDanger,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    Spacer(modifier = Modifier.height(2.dp))
    shots.forEachIndexed { idx, shot ->
        EspressoShotLogRow(
            index = idx,
            shot = shot,
            clockTxt = shotTimeFmt.format(Date(shot.timestamp)),
            onTapEdit = { onEditEspressoShot(shot) },
            onDelete = { onDeleteEspressoShot(shot.id, shot.shotNumber) }
        )
    }
}

@Composable
private fun EspressoShotLogRow(
    index: Int,
    shot: EspressoShotRecord,
    clockTxt: String,
    onTapEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val preTxt = shot.firstDripMs?.let { " · Pre ${formatStopwatchSecondsDecimal(it)}" } ?: ""
    val qtyTxt = if (shot.doseGrams.isNotBlank() && shot.yieldGrams.isNotBlank()) {
        " · ${shot.doseGrams}g→${shot.yieldGrams}g"
    } else ""
    val ratioTxt = if (shot.ratio.isNotBlank()) " · ${shot.ratio}" else ""
    val grindTxt = if (shot.grindSize.isNotBlank()) " · G:${shot.grindSize}" else ""
    val grinderInline = if (shot.grinder.isNotBlank()) " · ${shot.grinder}" else ""
    val varietyAndProcess = listOf(shot.coffeeVariety.trim(), shot.coffeeProcess.trim())
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.5.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(CoffeeSurfaceVariant, RoundedCornerShape(7.dp))
            .clickable(onClick = onTapEdit)
            .padding(start = 8.dp, end = 2.dp, top = 3.dp, bottom = 3.dp)
            .testTag("espresso_shot_row_${shot.shotNumber}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shot #${shot.shotNumber}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    softWrap = false
                )
                if (shot.coffeeName.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag("espresso_shot_name_${shot.shotNumber}")
                    ) {
                        Text(
                            text = shot.coffeeName,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = clockTxt,
                    fontSize = 9.5.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
                if (shot.excludedFromLearning) {
                    Box(
                        modifier = Modifier
                            .background(CoffeeBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .testTag("badge_shot_excluded_${shot.shotNumber}")
                    ) {
                        Text(
                            text = "Excluded",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeTextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
            if (shot.coffeeOrigin.isNotBlank() || varietyAndProcess.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (shot.coffeeOrigin.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("espresso_shot_origin_${shot.shotNumber}")
                        ) {
                            Text(
                                text = shot.coffeeOrigin,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (varietyAndProcess.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .background(CoffeePrimary.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .testTag("espresso_shot_meta_${shot.shotNumber}")
                        ) {
                            Text(
                                text = varietyAndProcess,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Text(
                text = "${formatStopwatchSecondsDecimal(shot.totalMs)}$preTxt$qtyTxt$ratioTxt$grindTxt$grinderInline",
                fontSize = 10.sp,
                color = CoffeePrimary,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_delete_espresso_shot_$index")
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete shot ${shot.shotNumber}",
                tint = CoffeeTextMuted,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
