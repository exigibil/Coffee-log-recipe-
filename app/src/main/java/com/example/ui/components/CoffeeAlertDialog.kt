package com.example.ui.components

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeSurface

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoffeeAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = CoffeeSurface,
    shape: Shape = RoundedCornerShape(20.dp),
    widthFraction: Float = 0.92f,
    maxWidth: Dp = 560.dp,
    maxHeight: Dp = 760.dp,
    fillHeightFraction: Float? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    outerPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        val activityWindow = (context as? Activity)?.window
        ConfigureEdgeToEdgeDialogWindow(dialogWindow)
        val safeAreaPadding = rememberDialogSafeAreaPadding(
            dialogView = dialogView,
            activityWindow = activityWindow
        )

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = dismissOnClickOutside,
                        onClick = onDismissRequest
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(safeAreaPadding)
                    .padding(outerPadding),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth(widthFraction)
                        .then(
                            if (fillHeightFraction != null) {
                                Modifier.fillMaxHeight(fillHeightFraction)
                            } else {
                                Modifier.heightIn(max = maxHeight)
                            }
                        )
                        .pointerInput(Unit) { detectTapGestures { } },
                    shape = shape,
                    color = containerColor,
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (fillHeightFraction != null) Modifier.fillMaxHeight() else Modifier
                            )
                            .padding(contentPadding)
                    ) {
                        if (title != null) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                title()
                            }
                            if (text != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                        if (text != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = fillHeightFraction != null)
                            ) {
                                text()
                            }
                        }
                        if (dismissButton != null || confirmButton != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                dismissButton?.invoke()
                                confirmButton?.invoke()
                            }
                        }
                    }
                }
            }
        }
    }
}
