package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import com.example.data.variety.CoffeeVarietyManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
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
    onOpenLens: (() -> Unit)? = null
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

                // Roaster Selector
                Text(
                    text = "ROASTER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))

                if (showNewRoasterInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newRoasterName,
                            onValueChange = { newRoasterName = it },
                            placeholder = { Text("Roaster name", color = CoffeeTextMuted) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                val trimmed = newRoasterName.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddNewRoaster(trimmed)
                                    selectedRoaster = trimmed
                                    showNewRoasterInput = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                        ) {
                            Text("Add", color = CoffeeBackground)
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(color = CoffeeBackground, shape = RoundedCornerShape(8.dp))
                                .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(8.dp))
                                .clickable { roasterDropdownExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = selectedRoaster, color = CoffeeText, fontSize = 14.sp)
                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary)
                        }

                        DropdownMenu(
                            expanded = roasterDropdownExpanded,
                            onDismissRequest = { roasterDropdownExpanded = false },
                            modifier = Modifier
                                .background(CoffeeSurface)
                                .heightIn(max = 300.dp)
                        ) {
                            roasters.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text(r.name, color = CoffeeText) },
                                    onClick = {
                                        selectedRoaster = r.name
                                        roasterDropdownExpanded = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("+ Add new roaster…", color = CoffeePrimary, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    roasterDropdownExpanded = false
                                    showNewRoasterInput = true
                                }
                            )
                        }
                    }
                }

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

                // Origin split into Origin Country, Region, and Altitude on the same line
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "COUNTRY",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = originCountry,
                            onValueChange = { originCountry = it },
                            placeholder = { Text("Ethiopia", color = CoffeeTextMuted, fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth().testTag("input_origin_country"),
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "REGION",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = originZone,
                            onValueChange = { originZone = it },
                            placeholder = { Text("Sidamo", color = CoffeeTextMuted, fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth().testTag("input_origin_zone"),
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text(
                            text = "ALTITUDE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = altitude,
                            onValueChange = { altitude = it },
                            placeholder = { Text("1800m", color = CoffeeTextMuted, fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth().testTag("input_origin_altitude"),
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                // Origin Quick-Fill Chips from World of Coffee Knowledge
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Ethiopia", "Colombia", "Kenya", "Costa Rica", "Guatemala", "Panama", "Brazil").forEach { cName ->
                        Box(
                            modifier = Modifier
                                .background(
                                    if (originCountry.equals(cName, ignoreCase = true)) CoffeePrimary.copy(alpha = 0.2f) else CoffeeBackground,
                                    RoundedCornerShape(999.dp)
                                )
                                .border(1.dp, if (originCountry.equals(cName, ignoreCase = true)) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                                .clickable {
                                    originCountry = cName
                                    if (originCountry.equals("Ethiopia", true) && altitude.isBlank()) altitude = "1800–2200m"
                                    if (originCountry.equals("Kenya", true) && altitude.isBlank()) altitude = "1600–1900m"
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(text = cName, fontSize = 10.sp, color = if (originCountry.equals(cName, true)) CoffeePrimary else CoffeeTextSecondary)
                        }
                    }
                }

                // Dynamic Region Chips based on selected Country
                val regionSuggestions = when {
                    originCountry.contains("Ethiopia", true) -> listOf("Yirgacheffe" to "1750–2200m", "Sidamo" to "1500–2200m", "Guji" to "1800–2300m", "Limu" to "1400–1900m")
                    originCountry.contains("Colombia", true) -> listOf("Huila" to "1250–2000m", "Nariño" to "1500–2300m", "Antioquia" to "1300–1900m", "Tolima" to "1400–2100m")
                    originCountry.contains("Kenya", true) -> listOf("Nyeri" to "1600–2000m", "Kirinyaga" to "1500–1900m", "Kiambu" to "1500–1800m")
                    originCountry.contains("Costa", true) -> listOf("Tarrazu" to "1200–1900m", "West Valley" to "1200–1700m", "Central Valley" to "1000–1400m")
                    originCountry.contains("Guatemala", true) -> listOf("Antigua" to "1500–1700m", "Huehuetenango" to "1500–2000m", "Cobán" to "1300–1500m")
                    originCountry.contains("Panama", true) -> listOf("Boquete" to "1200–1800m", "Volcán" to "1200–1800m")
                    else -> emptyList()
                }

                if (regionSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        regionSuggestions.forEach { (reg, alt) ->
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (originZone.equals(reg, true)) CoffeePrimary.copy(alpha = 0.2f) else CoffeeBackground,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .border(1.dp, if (originZone.equals(reg, true)) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                                    .clickable {
                                        originZone = reg
                                        if (altitude.isBlank()) altitude = alt
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(text = reg, fontSize = 10.sp, color = if (originZone.equals(reg, true)) CoffeePrimary else CoffeeTextSecondary)
                            }
                        }
                    }
                }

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

                // Process & Variety
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PROCESS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = process,
                            onValueChange = { process = it },
                            placeholder = { Text("Washed", color = CoffeeTextMuted) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            listOf("Washed", "Natural", "Honey", "Anaerobic").forEach { pName ->
                                Box(
                                    modifier = Modifier
                                        .background(if (process.equals(pName, true)) CoffeePrimary.copy(alpha = 0.2f) else CoffeeBackground, RoundedCornerShape(999.dp))
                                        .border(1.dp, if (process.equals(pName, true)) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                                        .clickable { process = pName }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(text = pName, fontSize = 9.sp, color = if (process.equals(pName, true)) CoffeePrimary else CoffeeTextSecondary)
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "VARIETY",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "Select",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                modifier = Modifier
                                    .clickable { showVarietySelector = true }
                                    .testTag("btn_open_variety_picker")
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = variety,
                            onValueChange = { variety = it },
                            placeholder = { Text("e.g. Caturra, Catuai", color = CoffeeTextMuted) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showVarietySelector = true },
                                    modifier = Modifier.size(24.dp).testTag("btn_select_variety_icon")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Select Varieties",
                                        tint = CoffeePrimary
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("input_coffee_variety"),
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            listOf("Heirloom", "Geisha", "Bourbon", "Caturra", "Catuai", "SL28", "Pacamara").forEach { vName ->
                                Box(
                                    modifier = Modifier
                                        .background(if (variety.contains(vName, true)) CoffeePrimary.copy(alpha = 0.2f) else CoffeeBackground, RoundedCornerShape(999.dp))
                                        .border(1.dp, if (variety.contains(vName, true)) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                                        .clickable {
                                            variety = if (variety.isBlank()) vName else "$variety, $vName"
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(text = vName, fontSize = 9.sp, color = if (variety.contains(vName, true)) CoffeePrimary else CoffeeTextSecondary)
                                }
                            }
                        }
                    }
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
                        onConfirm(effectiveRoaster, trimmedName, originCountry.trim(), originZone.trim(), farm.trim(), altitude.trim(), process.trim(), stdVariety, notes.trim())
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
