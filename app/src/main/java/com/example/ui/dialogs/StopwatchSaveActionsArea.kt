package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.BrewShotHistoryRepository
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeText

@Composable
internal fun StopwatchSaveActionsArea(
    state: BrewStopwatchState,
    selectedSaveMode: StopwatchSaveMode,
    selectedRecipeChoice: StopwatchUpdateTarget?,
    hasSelectedExistingCoffee: Boolean,
    newCoffeeNameBlank: Boolean,
    isSaving: Boolean,
    totalRoundedSec: Int,
    validationError: String? = null,
    onOpenShotHistoryPicker: () -> Unit,
    onCopyLog: () -> Unit,
    onPrimaryApplyExisting: () -> Unit,
    onPrimaryAddRecipeOnCoffee: () -> Unit,
    onPrimaryAddNewCoffee: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!validationError.isNullOrBlank()) {
            Text(
                text = validationError,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeDanger,
                modifier = Modifier.testTag("text_stopwatch_save_error")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onOpenShotHistoryPicker,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1.1f)
                    .heightIn(min = 44.dp)
                    .testTag("btn_add_from_history"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Add from history",
                    color = CoffeeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val historyCount = if (state.brewType.isEspresso) state.shotHistory.size else state.brewHistory.size
                val historyMax = if (state.brewType.isEspresso) {
                    EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT
                } else {
                    BrewShotHistoryRepository.MAX_BREW_HISTORY_COUNT
                }
                if (historyCount > 0) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$historyCount/$historyMax",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }

            OutlinedButton(
                onClick = onCopyLog,
                enabled = state.elapsedMs > 0L || state.pourSplits.isNotEmpty() || state.espressoShots.isNotEmpty(),
                modifier = Modifier
                    .weight(0.8f)
                    .heightIn(min = 44.dp)
                    .testTag("btn_stopwatch_copy"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Copy Log",
                    color = CoffeeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        when (selectedSaveMode) {
            StopwatchSaveMode.UPDATE_EXISTING -> {
                val canUpdateExisting = selectedRecipeChoice != null &&
                    selectedRecipeChoice.hasMatchingTypeRecipe &&
                    selectedRecipeChoice.recipeId.isNotBlank()
                if (canUpdateExisting) {
                    Button(
                        onClick = onPrimaryApplyExisting,
                        enabled = totalRoundedSec > 0 && !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .testTag("btn_stopwatch_apply_recipe")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSaving) "Updating…" else "Update Recipe (${totalRoundedSec}s)",
                            color = CoffeeOnPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> {
                Button(
                    onClick = onPrimaryAddRecipeOnCoffee,
                    enabled = totalRoundedSec > 0 && hasSelectedExistingCoffee && !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("btn_stopwatch_save_new_recipe")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaving) "Saving…" else "Add Recipe (${totalRoundedSec}s)",
                        color = CoffeeOnPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            StopwatchSaveMode.ADD_NEW_COFFEE -> {
                Button(
                    onClick = onPrimaryAddNewCoffee,
                    enabled = totalRoundedSec > 0 && !newCoffeeNameBlank && !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("btn_stopwatch_save_new_coffee")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaving) "Saving…" else "Add Coffee (${totalRoundedSec}s)",
                        color = CoffeeOnPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
