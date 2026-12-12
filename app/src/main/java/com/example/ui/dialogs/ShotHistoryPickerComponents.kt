package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.EspressoShotRecord
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun ConfirmClearShotHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_confirm_clear_shot_history"),
        title = {
            Text(
                text = "Clear Shot History?",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Text(
                text = "Clearing history also clears the learned grinder calibration for all grinders. Continue?",
                fontSize = 13.sp,
                color = CoffeeTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_clear_shot_history")
            ) {
                Text("Clear history", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_cancel_clear_shot_history")
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
internal fun ShotHistoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) CoffeePrimary else CoffeeSurfaceVariant)
            .border(
                1.dp,
                if (selected) CoffeePrimary else CoffeeBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) CoffeeOnPrimary else CoffeeTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ShotHistoryPickerRow(
    index: Int,
    shot: EspressoShotRecord,
    formattedTimestamp: String,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    EspressoShotSummaryCard(
        shot = shot,
        formattedTimestamp = formattedTimestamp,
        cardTestTag = "shot_history_item_$index",
        editButtonTestTag = "btn_history_picker_edit_$index",
        deleteButtonTestTag = "btn_history_picker_delete_$index",
        nameTag = "shot_history_name_$index",
        originTag = "shot_history_origin_$index",
        metaTag = "shot_history_meta_$index",
        paramsTag = "shot_history_params_$index",
        grinderTag = "shot_history_grinder_$index",
        onCardClick = onSelect,
        onEdit = onEdit,
        onDelete = onDelete
    )
}
