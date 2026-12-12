package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun EditableTextCell(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    textStyle: TextStyle = TextStyle(fontSize = 13.sp, color = CoffeeText),
    singleLine: Boolean = true,
    displayMaxLines: Int = if (singleLine) 1 else 3,
    dialogExtraContent: (@Composable (draft: String, onDraftChange: (String) -> Unit) -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    var showDialog by remember { mutableStateOf(false) }
    var tempText by remember(value) { mutableStateOf(value) }

    Box(
        modifier = modifier
            .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp))
            .background(color = CoffeeBackground.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp))
            .clickable {
                tempText = value
                showDialog = true
            }
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .testTag("cell_$label")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isBlank()) {
                    Text(
                        text = placeholder ?: "—",
                        style = textStyle.copy(color = CoffeeTextMuted),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = value,
                        style = textStyle,
                        maxLines = displayMaxLines,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }

    if (showDialog) {
        CoffeeAlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = CoffeeSurface,
            title = {
                Text(
                    text = "Edit $label",
                    color = CoffeeText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = tempText,
                        onValueChange = { tempText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_input_$label"),
                        singleLine = singleLine,
                        colors = coffeeTextFieldColors(containerColor = Color.Transparent)
                    )
                    if (dialogExtraContent != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        dialogExtraContent(tempText) { updated -> tempText = updated }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDialog = false
                        if (tempText != value) {
                            onValueChange(tempText)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                ) {
                    Text("Save", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = CoffeeTextSecondary)
                }
            }
        )
    }
}
