package com.example.ui.dialogs

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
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
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

private const val VARIETY_TREE_ASSET_URL = "file:///android_asset/coffee-variety-tree.html"

private class VarietyTreeClipboardBridge(private val context: Context) {
    @JavascriptInterface
    fun copyJson(json: String) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Coffee Variety Tree JSON", json))
            Toast.makeText(context, "Variety tree JSON copied", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CoffeeVarietyTreeDialog(
    isDarkMode: Boolean = true,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val webViewRef = remember { arrayOfNulls<WebView>(1) }

    BackHandler {
        val webView = webViewRef[0]
        if (webView != null && webView.canGoBack()) {
            webView.goBack()
        } else {
            onDismiss()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef[0]?.let { webView ->
                try {
                    webView.stopLoading()
                    webView.removeJavascriptInterface("AndroidBridge")
                    webView.removeAllViews()
                    webView.destroy()
                } catch (_: Throwable) {
                }
            }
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

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                        .testTag("webview_coffee_variety_tree"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = android.view.ViewGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.parseColor(if (isDarkMode) "#16140F" else "#F2F4EF"))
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

                            addJavascriptInterface(VarietyTreeClipboardBridge(ctx), "AndroidBridge")
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val mode = if (isDarkMode) "dark" else "light"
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
                                    val urlString = url.toString()
                                    if (urlString == VARIETY_TREE_ASSET_URL) {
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
                            }
                            loadUrl(VARIETY_TREE_ASSET_URL)
                            webViewRef[0] = this
                        }
                    },
                    update = { webView ->
                        val mode = if (isDarkMode) "dark" else "light"
                        webView.setBackgroundColor(android.graphics.Color.parseColor(if (isDarkMode) "#16140F" else "#F2F4EF"))
                        webView.evaluateJavascript(
                            "document.documentElement.setAttribute('data-theme', '$mode');",
                            null
                        )
                    }
                )
            }
        }
    }
}
