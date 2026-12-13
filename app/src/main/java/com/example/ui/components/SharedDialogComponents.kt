package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun CoffeeModalDialog(
    onDismissRequest: () -> Unit,
    dialogTestTag: String,
    widthFraction: Float = 0.95f,
    heightFraction: Float = 0.92f,
    containerColor: Color = CoffeeBackground,
    cornerRadius: Dp = 16.dp,
    surfaceModifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        val activityWindow = context.findActivity()?.window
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
                        onClick = onDismissRequest
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(safeAreaPadding)
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = surfaceModifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth(widthFraction)
                        .fillMaxHeight(heightFraction)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .testTag(dialogTestTag),
                    shape = RoundedCornerShape(cornerRadius),
                    color = containerColor,
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun CoffeeModalHeader(
    title: String,
    onDismiss: () -> Unit,
    closeTestTag: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleFontSize: TextUnit = 16.sp,
    subtitleFontSize: TextUnit = 11.sp,
    titleBadge: String? = null,
    icon: ImageVector? = null,
    iconBgAlpha: Float = 0.16f,
    onBack: (() -> Unit)? = null,
    backTestTag: String = "btn_back_to_info",
    backContentDescription: String = "Back to Info Menu",
    closeContentDescription: String = "Close",
    closeButtonSize: Dp = 48.dp,
    trailingActions: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(backTestTag)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDescription,
                        tint = CoffeeText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            } else if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(CoffeePrimary.copy(alpha = iconBgAlpha)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = titleFontSize,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!titleBadge.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = titleBadge,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = subtitleFontSize,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trailingActions != null) {
                trailingActions()
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(closeButtonSize)
                    .testTag(closeTestTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = closeContentDescription,
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SingleFieldInputDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    inputTestTag: String,
    confirmTestTag: String? = null,
    helperText: String? = null,
    useOutlinedCancel: Boolean = false
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Text(
                text = title,
                color = CoffeeText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = { Text(placeholder, color = CoffeeTextMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTestTag),
                    colors = coffeeTextFieldColors(containerColor = Color.Transparent)
                )
                if (!helperText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = helperText,
                        color = CoffeeTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = if (confirmTestTag != null) Modifier.testTag(confirmTestTag) else Modifier
            ) {
                Text(confirmLabel, color = CoffeeBackground, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (useOutlinedCancel) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, CoffeeBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary)
                ) {
                    Text("Cancel")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = CoffeeTextSecondary)
                }
            }
        }
    )
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun ConfigureEdgeToEdgeDialogWindow(dialogWindow: Window?) {
    DisposableEffect(dialogWindow) {
        dialogWindow?.let { w ->
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.addFlags(
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
            )
            w.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            @Suppress("DEPRECATION")
            run {
                w.statusBarColor = android.graphics.Color.TRANSPARENT
                w.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                w.attributes = w.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            w.setGravity(Gravity.CENTER)
            @Suppress("DEPRECATION")
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            ViewCompat.requestApplyInsets(w.decorView)
        }
        onDispose { }
    }
}

@Composable
internal fun rememberDialogSafeAreaPadding(
    dialogView: View,
    activityWindow: Window?
): PaddingValues {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var insetTick by remember(dialogView, activityWindow) { mutableIntStateOf(0) }

    DisposableEffect(dialogView, activityWindow) {
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            insetTick++
        }
        val globalLayoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            insetTick++
        }
        ViewCompat.setOnApplyWindowInsetsListener(dialogView) { view, insets ->
            insetTick++
            ViewCompat.onApplyWindowInsets(view, insets)
        }
        dialogView.addOnLayoutChangeListener(layoutListener)
        dialogView.viewTreeObserver.addOnGlobalLayoutListener(globalLayoutListener)
        val decorView = activityWindow?.decorView
        decorView?.addOnLayoutChangeListener(layoutListener)
        decorView?.viewTreeObserver?.addOnGlobalLayoutListener(globalLayoutListener)
        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(dialogView, null)
            dialogView.removeOnLayoutChangeListener(layoutListener)
            if (dialogView.viewTreeObserver.isAlive) {
                dialogView.viewTreeObserver.removeOnGlobalLayoutListener(globalLayoutListener)
            }
            decorView?.removeOnLayoutChangeListener(layoutListener)
            if (decorView != null && decorView.viewTreeObserver.isAlive) {
                decorView.viewTreeObserver.removeOnGlobalLayoutListener(globalLayoutListener)
            }
        }
    }

    val composeSafePadding = WindowInsets.safeDrawing.asPaddingValues()
    val mask = WindowInsetsCompat.Type.systemBars() or
        WindowInsetsCompat.Type.displayCutout() or
        WindowInsetsCompat.Type.ime()
    val activityRootInsets = remember(insetTick, activityWindow) {
        activityWindow?.decorView?.let { decor ->
            ViewCompat.getRootWindowInsets(decor)?.getInsets(mask)
        }
    }
    val dialogRootInsets = remember(insetTick, dialogView) {
        ViewCompat.getRootWindowInsets(dialogView)?.getInsets(mask)
    }

    val activityStartDp = with(density) {
        val actPx = if (layoutDirection == LayoutDirection.Ltr) activityRootInsets?.left ?: 0 else activityRootInsets?.right ?: 0
        val dlgPx = if (layoutDirection == LayoutDirection.Ltr) dialogRootInsets?.left ?: 0 else dialogRootInsets?.right ?: 0
        maxOf(actPx, dlgPx).toDp()
    }
    val activityEndDp = with(density) {
        val actPx = if (layoutDirection == LayoutDirection.Ltr) activityRootInsets?.right ?: 0 else activityRootInsets?.left ?: 0
        val dlgPx = if (layoutDirection == LayoutDirection.Ltr) dialogRootInsets?.right ?: 0 else dialogRootInsets?.left ?: 0
        maxOf(actPx, dlgPx).toDp()
    }
    val activityTopDp = with(density) {
        maxOf(activityRootInsets?.top ?: 0, dialogRootInsets?.top ?: 0).toDp()
    }
    val activityBottomDp = with(density) {
        maxOf(activityRootInsets?.bottom ?: 0, dialogRootInsets?.bottom ?: 0).toDp()
    }

    return PaddingValues(
        start = maxOf(composeSafePadding.calculateStartPadding(layoutDirection), activityStartDp),
        top = maxOf(composeSafePadding.calculateTopPadding(), activityTopDp),
        end = maxOf(composeSafePadding.calculateEndPadding(layoutDirection), activityEndDp),
        bottom = maxOf(composeSafePadding.calculateBottomPadding(), activityBottomDp)
    )
}
