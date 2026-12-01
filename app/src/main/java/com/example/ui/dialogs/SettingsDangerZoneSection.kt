package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary

private enum class LocalDbActionConfirm { NONE, CLEAR_FRESH, RESET_SEED }

@Composable
internal fun SettingsDangerZoneSection(
    onClearLocalDatabase: () -> Unit,
    onResetDatabase: () -> Unit,
    onDismiss: () -> Unit
) {
    var pendingConfirm by remember { mutableStateOf(LocalDbActionConfirm.NONE) }

    Text(
        text = "LOCAL DATABASE",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeDanger,
        letterSpacing = 0.8.sp
    )
    Spacer(modifier = Modifier.height(4.dp))

    when (pendingConfirm) {
        LocalDbActionConfirm.CLEAR_FRESH -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CoffeeDanger.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CoffeeDanger)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Clear all local coffees, recipes, roasters, and shot history so you can start with a blank database?",
                        fontSize = 12.sp,
                        color = CoffeeText,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onClearLocalDatabase()
                                pendingConfirm = LocalDbActionConfirm.NONE
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_clear_local_database")
                        ) {
                            Text("Yes, Start Fresh", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = { pendingConfirm = LocalDbActionConfirm.NONE },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = CoffeeTextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        LocalDbActionConfirm.RESET_SEED -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CoffeeDanger.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CoffeeDanger)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Replace all local coffees and roasters with the built-in sample database?",
                        fontSize = 12.sp,
                        color = CoffeeText,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onResetDatabase()
                                pendingConfirm = LocalDbActionConfirm.NONE
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_reset_database")
                        ) {
                            Text("Yes, Restore", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = { pendingConfirm = LocalDbActionConfirm.NONE },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = CoffeeTextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        LocalDbActionConfirm.NONE -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pendingConfirm = LocalDbActionConfirm.CLEAR_FRESH },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_clear_local_database"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeeDanger)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Clean Local DB", color = CoffeeDanger, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { pendingConfirm = LocalDbActionConfirm.RESET_SEED },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_reset_database_settings"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeeBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeeTextSecondary)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Restore Samples", color = CoffeeTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}
