package com.example.ui.dialogs

import android.view.Gravity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.local.entity.RoasterEntity
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.components.CompactLabeledField
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun AddCoffeeDialog(
    roasters: List<RoasterEntity>,
    defaultRoaster: String,
    onDismiss: () -> Unit,
    onConfirm: (
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String,
        altitude: String,
        process: String,
        variety: String,
        notes: String
    ) -> Unit,
    onAddNewRoaster: (String) -> Unit,
    onOpenLens: (() -> Unit)? = null,
    onConfirmWithDetails: ((
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String,
        altitude: String,
        process: String,
        variety: String,
        notes: String,
        roastLevel: String
    ) -> Unit)? = null,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null
) {
    var selectedRoaster by remember {
        mutableStateOf(
            if (defaultRoaster != "All" && roasters.any { it.name == defaultRoaster }) {
                defaultRoaster
            } else if (roasters.any { it.name.equals("Unlabeled", ignoreCase = true) }) {
                "Unlabeled"
            } else {
                roasters.firstOrNull()?.name ?: "Unlabeled"
            }
        )
    }
    var coffeeName by remember { mutableStateOf("") }
    var originCountry by remember { mutableStateOf("") }
    var originZone by remember { mutableStateOf("") }
    var farm by remember { mutableStateOf("") }
    var altitude by remember { mutableStateOf("") }
    var process by remember { mutableStateOf("Washed") }
    var variety by remember { mutableStateOf("") }
    var roastLevel by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var roasterDropdownExpanded by remember { mutableStateOf(false) }
    var showNewRoasterInput by remember { mutableStateOf(false) }
    var newRoasterName by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    var showVarietySelector by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setGravity(Gravity.CENTER)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(0.95f)
                    .heightIn(max = 580.dp)
                    .wrapContentHeight()
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
                    .testTag("dialog_add_coffee"),
                shape = RoundedCornerShape(16.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                CompositionLocalProvider(
                    LocalTextStyle provides LocalTextStyle.current.copy(
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Coffee",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onOpenLens != null) {
                            OutlinedButton(
                                onClick = onOpenLens,
                                modifier = Modifier
                                    .heightIn(min = 32.dp)
                                    .testTag("btn_add_coffee_lens_scan"),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CoffeePrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Scan Label",
                                    color = CoffeePrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("btn_close_add_coffee")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = CoffeeTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                        .testTag("add_coffee_form_column"),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AddCoffeeRoasterAndNameRow(
                        roasters = roasters,
                        selectedRoaster = selectedRoaster,
                        onSelectRoaster = { selectedRoaster = it },
                        roasterDropdownExpanded = roasterDropdownExpanded,
                        onRoasterDropdownExpandedChange = { roasterDropdownExpanded = it },
                        showNewRoasterInput = showNewRoasterInput,
                        onShowNewRoasterInputChange = { showNewRoasterInput = it },
                        newRoasterName = newRoasterName,
                        onNewRoasterNameChange = { newRoasterName = it },
                        onAddNewRoaster = onAddNewRoaster,
                        coffeeName = coffeeName,
                        onCoffeeNameChange = {
                            coffeeName = it
                            if (it.isNotBlank()) nameError = false
                        },
                        nameError = nameError
                    )

                    AddCoffeeOriginRow(
                        originCountry = originCountry,
                        originZone = originZone,
                        altitude = altitude,
                        onOriginChange = { finalCountry, nextZone ->
                            originCountry = finalCountry
                            originZone = nextZone
                        },
                        onAltitudeChange = { altitude = it },
                        onCustomRegionAdded = onCustomRegionAdded,
                        onCustomRegionDeleted = onCustomRegionDeleted
                    )

                    AddCoffeeFarmAndRoastRow(
                        farm = farm,
                        onFarmChange = { farm = it },
                        roastLevel = roastLevel,
                        onRoastLevelChange = { roastLevel = it }
                    )

                    AddCoffeeProcessVarietyRow(
                        process = process,
                        onProcessChange = { process = it },
                        variety = variety,
                        onVarietyChange = { variety = it },
                        onOpenVarietySelector = { showVarietySelector = true }
                    )

                    CompactLabeledField(
                        label = "NOTES",
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = "Tasting notes, farmer, washing station…",
                        fieldTestTag = "input_coffee_notes",
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 32.dp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_cancel_add_coffee")
                    ) {
                        Text("Cancel", color = CoffeeTextSecondary, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmedName = coffeeName.trim()
                            if (trimmedName.isEmpty()) {
                                nameError = true
                            } else {
                                val effectiveRoaster = if (showNewRoasterInput && newRoasterName.isNotBlank()) {
                                    val rName = newRoasterName.trim()
                                    onAddNewRoaster(rName)
                                    rName
                                } else {
                                    selectedRoaster.trim().ifBlank { "Unlabeled" }
                                }
                                val stdVariety = CoffeeVarietyManager.standardizeVariety(variety, context)
                                if (onConfirmWithDetails != null) {
                                    onConfirmWithDetails(
                                        effectiveRoaster,
                                        trimmedName,
                                        originCountry.trim(),
                                        originZone.trim(),
                                        farm.trim(),
                                        altitude.trim(),
                                        process.trim(),
                                        stdVariety,
                                        notes.trim(),
                                        roastLevel.trim()
                                    )
                                } else {
                                    onConfirm(
                                        effectiveRoaster,
                                        trimmedName,
                                        originCountry.trim(),
                                        originZone.trim(),
                                        farm.trim(),
                                        altitude.trim(),
                                        process.trim(),
                                        stdVariety,
                                        notes.trim()
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("btn_save_new_coffee"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                    ) {
                        Text("Add Coffee", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    }
                }
            }
        }
    }
    }

    if (showVarietySelector) {
        VarietySelectorDialog(
            initialVariety = variety,
            onDismiss = { showVarietySelector = false },
            onConfirm = { selected ->
                variety = selected
                showVarietySelector = false
            }
        )
    }
}
