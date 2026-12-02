package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import kotlinx.coroutines.delay

data class CoffeeActionSnackbarVisuals(
    override val message: String,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = true,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    val undoLabel: String? = null,
    val onUndo: (() -> Unit)? = null,
    val openLabel: String? = null,
    val onOpen: (() -> Unit)? = null,
    val autoDismissMillis: Long? = null
) : SnackbarVisuals

@Composable
fun CoffeeMultiActionSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.fillMaxWidth()
    ) { data ->
        val custom = data.visuals as? CoffeeActionSnackbarVisuals
        LaunchedEffect(data) {
            val autoMs = custom?.autoDismissMillis
            if (autoMs != null && autoMs > 0L) {
                delay(autoMs)
                data.dismiss()
            }
        }
        Surface(
            color = CoffeeSurfaceVariant,
            contentColor = CoffeeText,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.55f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("coffee_action_snackbar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = data.visuals.message,
                    color = CoffeeText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                custom?.onUndo?.let { undoAction ->
                    TextButton(
                        onClick = {
                            undoAction()
                            data.dismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .testTag("btn_snackbar_undo")
                    ) {
                        Text(
                            text = custom.undoLabel ?: "Undo",
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                custom?.onOpen?.let { openAction ->
                    TextButton(
                        onClick = {
                            openAction()
                            data.dismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = CoffeePrimary.copy(alpha = 0.16f),
                            contentColor = CoffeePrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .testTag("btn_snackbar_open")
                    ) {
                        Text(
                            text = custom.openLabel ?: "Open",
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (custom?.onUndo == null) {
                    IconButton(
                        onClick = { data.dismiss() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_snackbar_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification",
                            tint = CoffeeTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
