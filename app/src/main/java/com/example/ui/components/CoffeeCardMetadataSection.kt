package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeEntity
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun CoffeeCardMetadataSection(
    coffee: CoffeeEntity,
    validPassportUrl: String,
    onUpdateCoffeeField: (coffeeId: String, field: String, value: String) -> Unit,
    onOpenOriginEditor: () -> Unit,
    onOpenVarietySelector: () -> Unit
) {
    val context = LocalContext.current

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
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp))
                    .background(color = CoffeeBackground.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenOriginEditor)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("cell_Country"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = coffee.displayCountry.ifBlank { "Country" },
                    fontSize = 11.sp,
                    fontWeight = if (coffee.displayCountry.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (coffee.displayCountry.isNotBlank()) CoffeeText else CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Select country",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "REGION",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp))
                    .background(color = CoffeeBackground.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenOriginEditor)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("cell_Region"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = coffee.displayZone.ifBlank { "Region" },
                    fontSize = 11.sp,
                    color = if (coffee.displayZone.isNotBlank()) CoffeeTextSecondary else CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Select region",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(0.9f)) {
            Text(
                text = "ALTITUDE",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            EditableTextCell(
                value = if (coffee.altitude.isNotBlank()) coffee.altitude else coffee.displayAltitude,
                label = "Altitude",
                placeholder = "e.g. 1800m",
                onValueChange = { onUpdateCoffeeField(coffee.id, "altitude", it) },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontSize = 11.sp, color = CoffeeTextSecondary)
            )
        }
    }

    Spacer(modifier = Modifier.height(3.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val processActions = LocalCoffeeProcessActions.current
            val processList by processActions.processesFlow.collectAsState()
            var showProcessDropdown by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PROCESS",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box {
                    Text(
                        text = "Select",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeePrimary,
                        modifier = Modifier
                            .clickable { showProcessDropdown = true }
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .testTag("select_process_btn_${coffee.id}")
                    )
                    ProcessSelectorDropdownMenu(
                        expanded = showProcessDropdown,
                        onDismissRequest = { showProcessDropdown = false },
                        selectedValue = coffee.process,
                        onValueSelected = { onUpdateCoffeeField(coffee.id, "process", it) },
                        processes = processList,
                        onAddProcess = processActions.onAddProcess,
                        onDeleteProcess = processActions.onDeleteProcess,
                        testTagPrefix = "card_process_${coffee.id}"
                    )
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
            EditableTextCell(
                value = coffee.process,
                label = "Process",
                onValueChange = { onUpdateCoffeeField(coffee.id, "process", it) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VARIETY",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "Select",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeePrimary,
                    modifier = Modifier
                        .clickable(onClick = onOpenVarietySelector)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("select_variety_btn_${coffee.id}")
                )
            }
            Spacer(modifier = Modifier.height(1.dp))
            EditableTextCell(
                value = coffee.variety,
                label = "Variety",
                onValueChange = { onUpdateCoffeeField(coffee.id, "variety", it) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Spacer(modifier = Modifier.height(3.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("row_farm_roast_${coffee.id}"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (coffee.farm.isNotBlank()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FARM / ESTATE",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                EditableTextCell(
                    value = coffee.farm,
                    label = "Farm / Estate",
                    onValueChange = { onUpdateCoffeeField(coffee.id, "farm", it) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoffeePrimary)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ROAST LEVEL",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            EditableTextCell(
                value = coffee.roastLevel,
                label = "Roast Level",
                placeholder = "Light / Medium / Dark",
                onValueChange = { onUpdateCoffeeField(coffee.id, "roastLevel", it) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Spacer(modifier = Modifier.height(3.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "NOTES",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            softWrap = false
        )
        EditableTextCell(
            value = coffee.notes,
            label = "Notes",
            onValueChange = { onUpdateCoffeeField(coffee.id, "notes", it) },
            modifier = Modifier
                .weight(1f)
                .testTag("coffee_notes_${coffee.id}"),
            singleLine = false,
            displayMaxLines = 2
        )
    }

    if (validPassportUrl.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(validPassportUrl))
                    context.startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(context, "Cannot open Digital Passport link", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("btn_digital_passport_${coffee.id}"),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeePrimary),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = "Open Digital Passport",
                tint = CoffeePrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Digital Passport",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )
        }
    }
}
