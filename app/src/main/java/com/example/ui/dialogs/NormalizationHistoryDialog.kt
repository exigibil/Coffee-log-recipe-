package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.NormalizationSnapshot
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun NormalizationHistoryDialog(
    history: List<NormalizationSnapshot>,
    onRevertItem: (String) -> Unit,
    onRevertAll: () -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        shape = RoundedCornerShape(14.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Field Cleanup & Undo Log",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp).testTag("btn_close_normalization_history")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = CoffeeTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
            ) {
                Text(
                    text = "Review automated field cleanups (altitude meters, farm names, region names) — separate from Espresso Shot History. Revert any entry back to its original label value.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (history.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = CoffeePrimary.copy(alpha = 0.6f),
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "All coffees are in sync.",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = CoffeeText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "No recent field relocations or alterations.",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history, key = { it.id }) { snapshot ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = snapshot.coffeeName.ifBlank { "Untitled Coffee" },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CoffeeText
                                            )
                                            if (snapshot.roaster.isNotBlank()) {
                                                Text(
                                                    text = snapshot.roaster,
                                                    fontSize = 11.sp,
                                                    color = CoffeePrimary
                                                )
                                            }
                                        }

                                        if (snapshot.isReverted) {
                                            Box(
                                                modifier = Modifier
                                                    .background(CoffeeBackground, RoundedCornerShape(4.dp))
                                                    .border(1.dp, CoffeeBorder, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "Reverted ✓",
                                                    fontSize = 11.sp,
                                                    color = CoffeeTextMuted,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onRevertItem(snapshot.id) },
                                                modifier = Modifier.testTag("btn_revert_${snapshot.id}"),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = CoffeePrimary
                                                ),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeePrimary),
                                                shape = RoundedCornerShape(6.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Undo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = snapshot.changesSummary,
                                        fontSize = 11.sp,
                                        color = CoffeeTextSecondary,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }

                    val hasActiveSnapshots = history.any { !it.isReverted }
                    if (hasActiveSnapshots) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRevertAll,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_revert_all_normalizations"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Undo All Normalizations (${history.count { !it.isReverted }})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_done_normalization_history")
            ) {
                Text("Done", color = CoffeePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}
