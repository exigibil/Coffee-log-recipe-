package com.example.ui.dialogs

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.SearchUtils

private const val VARIETY_TREE_ASSET_URL = "file:///android_asset/coffee-variety-tree.html"
private const val JS_BRIDGE_NAME = "AndroidBridge"

private class VarietyTreeClipboardBridge(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun copyJson(json: String) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Coffee Variety Tree JSON", json))
            mainHandler.post {
                Toast.makeText(context.applicationContext, "Variety tree JSON copied", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Throwable) {
        }
    }
}

private fun cleanupVarietyWebView(webView: WebView?) {
    if (webView == null) return
    try {
        webView.stopLoading()
        webView.removeJavascriptInterface(JS_BRIDGE_NAME)
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeAllViews()
        webView.destroy()
    } catch (_: Throwable) {
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CoffeeVarietyTreeDialog(
    isDarkMode: Boolean = true,
    onBackToInfo: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    var webViewReloadKey by remember { mutableIntStateOf(0) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var showNativeFallback by remember { mutableStateOf(false) }
    var lastAppliedDarkMode by remember { mutableStateOf<Boolean?>(null) }

    BackHandler {
        val webView = webViewRef[0]
        if (!showNativeFallback && webView != null && webView.canGoBack()) {
            webView.goBack()
        } else {
            onBackToInfo?.invoke() ?: onDismiss()
        }
    }

    DisposableEffect(webViewReloadKey) {
        onDispose {
            cleanupVarietyWebView(webViewRef[0])
            webViewRef[0] = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .testTag("dialog_coffee_variety_tree"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onBackToInfo != null) {
                            IconButton(
                                onClick = onBackToInfo,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_back_to_info")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Info Menu",
                                    tint = CoffeeText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(CoffeePrimary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountTree,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column {
                            Text(
                                text = "Coffee Variety Family Tree",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text(
                                text = "Interactive lineage, A–Z & origins",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_close_variety_tree")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Variety Tree",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.7f))

                if (showNativeFallback) {
                    NativeVarietyTreeFallback(
                        onRetryWebView = {
                            useSoftwareLayer = true
                            showNativeFallback = false
                            lastAppliedDarkMode = null
                            webViewReloadKey += 1
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    key(webViewReloadKey) {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                                .testTag("webview_coffee_variety_tree"),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    if (useSoftwareLayer) {
                                        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                                    }
                                    setBackgroundColor(
                                        android.graphics.Color.parseColor(if (isDarkMode) "#16140F" else "#F2F4EF")
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.useWideViewPort = false
                                    settings.loadWithOverviewMode = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    @Suppress("DEPRECATION")
                                    settings.allowFileAccessFromFileURLs = false
                                    @Suppress("DEPRECATION")
                                    settings.allowUniversalAccessFromFileURLs = false
                                    settings.domStorageEnabled = false
                                    @Suppress("DEPRECATION")
                                    settings.saveFormData = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false

                                    addJavascriptInterface(VarietyTreeClipboardBridge(ctx), JS_BRIDGE_NAME)
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            val mode = if (isDarkMode) "dark" else "light"
                                            lastAppliedDarkMode = isDarkMode
                                            view?.evaluateJavascript(
                                                "document.documentElement.setAttribute('data-theme', '$mode');",
                                                null
                                            )
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val url = request?.url ?: return true
                                            if (url.toString() == VARIETY_TREE_ASSET_URL) {
                                                return false
                                            }
                                            if (url.scheme.equals("https", ignoreCase = true)) {
                                                try {
                                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, url))
                                                } catch (_: Throwable) {
                                                }
                                            }
                                            return true
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            val target = view ?: webViewRef[0]
                                            webViewRef[0] = null
                                            cleanupVarietyWebView(target)
                                            if (!useSoftwareLayer) {
                                                useSoftwareLayer = true
                                                lastAppliedDarkMode = null
                                                webViewReloadKey += 1
                                            } else {
                                                showNativeFallback = true
                                            }
                                            return true
                                        }
                                    }
                                    loadUrl(VARIETY_TREE_ASSET_URL)
                                    webViewRef[0] = this
                                }
                            },
                            update = { webView ->
                                if (lastAppliedDarkMode != isDarkMode) {
                                    lastAppliedDarkMode = isDarkMode
                                    val mode = if (isDarkMode) "dark" else "light"
                                    webView.setBackgroundColor(
                                        android.graphics.Color.parseColor(if (isDarkMode) "#16140F" else "#F2F4EF")
                                    )
                                    webView.evaluateJavascript(
                                        "document.documentElement.setAttribute('data-theme', '$mode');",
                                        null
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NativeVarietyTreeFallback(
    onRetryWebView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val allVarieties = remember(context) {
        CoffeeVarietyManager.getAllVarieties(context)
    }
    val filtered = remember(allVarieties, query) {
        if (query.isBlank()) allVarieties else allVarieties.filter { SearchUtils.matches(it, query) }
    }

    Column(
        modifier = modifier
            .padding(14.dp)
            .testTag("variety_tree_native_fallback")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Variety Directory (Safe Mode)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Button(
                onClick = onRetryWebView,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_retry_variety_tree_webview")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Retry interactive view",
                    tint = CoffeeBackground,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Retry", color = CoffeeBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search varieties…", color = CoffeeTextMuted, fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CoffeeSurfaceVariant,
                unfocusedContainerColor = CoffeeSurfaceVariant,
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it }) { item ->
                Text(
                    text = "• $item",
                    fontSize = 13.sp,
                    color = CoffeeText,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

