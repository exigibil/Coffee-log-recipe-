package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText

data class CoffeeActionSnackbarVisuals(
    override val message: String,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = true,
    override val duration: SnackbarDuration = SnackbarDuration.Long,
    val undoLabel: String? = null,
    val onUndo: (() -> Unit)? = null,
    val openLabel: String? = null,
    val onOpen: (() -> Unit)? = null
) : SnackbarVisuals

@Composable
fun CoffeeMultiActionSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    ) { data ->
        val custom = data.visuals as? CoffeeActionSnackbarVisuals
        Snackbar(
            containerColor = CoffeeSurface,
            contentColor = CoffeeText,
            shape = RoundedCornerShape(12.dp),
            action = {
                if (custom != null && (custom.onUndo != null || custom.onOpen != null)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        custom.onUndo?.let { undoAction ->
                            TextButton(
                                onClick = {
                                    undoAction()
                                    data.dismiss()
                                },
                                modifier = Modifier.testTag("btn_snackbar_undo")
                            ) {
                                Text(
                                    text = custom.undoLabel ?: "Undo",
                                    color = CoffeePrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        custom.onOpen?.let { openAction ->
                            TextButton(
                                onClick = {
                                    openAction()
                                    data.dismiss()
                                },
                                modifier = Modifier.testTag("btn_snackbar_open")
                            ) {
                                Text(
                                    text = custom.openLabel ?: "Open",
                                    color = CoffeePrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coffee_action_snackbar")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = data.visuals.message,
                    color = CoffeeText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
        }
    }
}
