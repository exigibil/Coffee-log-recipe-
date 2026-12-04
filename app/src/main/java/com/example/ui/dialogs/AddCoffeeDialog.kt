package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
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
            } else if (roasters.any { it.name == "Unlabeled" }) {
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

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Text(
                text = "Add Coffee",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                if (onOpenLens != null) {
                    OutlinedButton(
                        onClick = onOpenLens,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_add_coffee_lens_scan"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CoffeePrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scan Label with Lens (Auto-Fill)",
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    text = "Fill in what you know now — grinder and brewing recipe details can be added once created.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                AddCoffeeRoasterSection(
                    roasters = roasters,
                    selectedRoaster = selectedRoaster,
                    onSelectRoaster = { selectedRoaster = it },
                    roasterDropdownExpanded = roasterDropdownExpanded,
                    onRoasterDropdownExpandedChange = { roasterDropdownExpanded = it },
                    showNewRoasterInput = showNewRoasterInput,
                    onShowNewRoasterInputChange = { showNewRoasterInput = it },
                    newRoasterName = newRoasterName,
                    onNewRoasterNameChange = { newRoasterName = it },
                    onAddNewRoaster = onAddNewRoaster
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Coffee Name
                Text(
                    text = "COFFEE NAME *",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = coffeeName,
                    onValueChange = {
                        coffeeName = it
                        if (it.isNotBlank()) nameError = false
                    },
                    placeholder = { Text("e.g. Kenya Kagumo", color = CoffeeTextMuted) },
                    isError = nameError,
                    supportingText = if (nameError) { { Text("Coffee name is required", color = CoffeePrimary) } } else null,
                    modifier = Modifier.fillMaxWidth().testTag("input_coffee_name"),
                    singleLine = true,
                    colors = coffeeTextFieldColors()
                )

                Spacer(modifier = Modifier.height(10.dp))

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

                Spacer(modifier = Modifier.height(10.dp))

                // Farm / Estate / Producer
                Text(
                    text = "FARM / ESTATE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = farm,
                    onValueChange = { farm = it },
                    placeholder = { Text("e.g. Finca El Paraiso, Hacienda La Esmeralda", color = CoffeeTextMuted) },
                    modifier = Modifier.fillMaxWidth().testTag("input_coffee_farm"),
                    singleLine = true,
                    colors = coffeeTextFieldColors()
                )

                Spacer(modifier = Modifier.height(10.dp))

                AddCoffeeProcessVarietyRow(
                    process = process,
                    onProcessChange = { process = it },
                    variety = variety,
                    onVarietyChange = { variety = it },
                    onOpenVarietySelector = { showVarietySelector = true }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Roast Level
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ROAST LEVEL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = roastLevel,
                        onValueChange = { roastLevel = it },
                        placeholder = { Text("e.g. Medium", color = CoffeeTextMuted) },
                        modifier = Modifier.fillMaxWidth().testTag("input_roast_level"),
                        singleLine = true,
                        colors = coffeeTextFieldColors()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Notes
                Text(
                    text = "NOTES",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Tasting notes, farmer, washing station…", color = CoffeeTextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    colors = coffeeTextFieldColors()
                )
            }
        },
        confirmButton = {
            val context = LocalContext.current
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
                            onConfirm(effectiveRoaster, trimmedName, originCountry.trim(), originZone.trim(), farm.trim(), altitude.trim(), process.trim(), stdVariety, notes.trim())
                        }
                    }
                },
                modifier = Modifier.testTag("btn_save_new_coffee"),
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
            ) {
                Text("Add Coffee", color = CoffeeBackground, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )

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

@Composable
fun coffeeTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CoffeePrimary,
    unfocusedBorderColor = CoffeeBorder,
    focusedTextColor = CoffeeText,
    unfocusedTextColor = CoffeeText,
    cursorColor = CoffeePrimary,
    focusedContainerColor = CoffeeBackground,
    unfocusedContainerColor = CoffeeBackground
)
