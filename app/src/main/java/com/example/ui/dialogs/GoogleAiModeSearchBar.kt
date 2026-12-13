package com.example.ui.dialogs

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

private val WHITESPACE_REGEX = Regex("\\s+")
private val GOOGLE_APP_INTERCEPTORS = setOf(
    "com.google.android.googlequicksearchbox",
    "com.google.android.apps.searchlite"
)
private val PREFERRED_BROWSER_PACKAGES = listOf(
    "com.android.chrome",
    "com.chrome.beta",
    "com.chrome.dev",
    "com.sec.android.app.sbrowser",
    "org.mozilla.firefox",
    "com.brave.browser",
    "com.microsoft.emmx",
    "com.opera.browser",
    "com.duckduckgo.mobile.android"
)

internal fun buildGoogleAiModeSearchUrl(query: String): String {
    val normalized = query.replace(WHITESPACE_REGEX, " ").trim()
    val builder = Uri.Builder()
        .scheme("https")
        .authority("www.google.com")
        .path("search")
    if (normalized.isNotEmpty()) {
        builder.appendQueryParameter("q", normalized)
    }
    builder.appendQueryParameter("udm", "50")
    return builder.build().toString()
}

internal fun resolvePreferredBrowserPackage(context: Context): String? {
    val pm = context.packageManager ?: return null
    val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        .addCategory(Intent.CATEGORY_BROWSABLE)

    val defaultResolved = runCatching {
        pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrNull()?.activityInfo?.packageName
    if (isUsableBrowserPackage(defaultResolved)) {
        return defaultResolved
    }

    val candidates = runCatching {
        pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            .ifEmpty { pm.queryIntentActivities(probe, 0) }
    }.getOrDefault(emptyList())
        .mapNotNull { it.activityInfo?.packageName }
        .filter(::isUsableBrowserPackage)
        .distinct()

    if (candidates.isEmpty()) return null
    return PREFERRED_BROWSER_PACKAGES.firstOrNull { it in candidates } ?: candidates.first()
}

private fun isUsableBrowserPackage(packageName: String?): Boolean {
    if (packageName.isNullOrBlank()) return false
    if (packageName == "android") return false
    return packageName !in GOOGLE_APP_INTERCEPTORS
}

internal fun openGoogleAiModeInBrowser(context: Context, query: String): Boolean {
    val targetUri = Uri.parse(buildGoogleAiModeSearchUrl(query))
    val browserPackage = resolvePreferredBrowserPackage(context)

    fun createIntent(targetPackage: String?): Intent {
        return Intent(Intent.ACTION_VIEW, targetUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    var launched = if (browserPackage != null) {
        runCatching { context.startActivity(createIntent(browserPackage)) }.isSuccess
    } else {
        false
    }
    if (!launched) {
        launched = runCatching { context.startActivity(createIntent(null)) }.isSuccess
    }
    if (!launched) {
        Toast.makeText(
            context,
            context.getString(R.string.google_ai_mode_no_browser),
            Toast.LENGTH_SHORT
        ).show()
    }
    return launched
}

@Composable
internal fun GoogleAiModeHeaderPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val launchLabel = stringResource(id = R.string.google_ai_mode_open_label)
    val launchCd = stringResource(id = R.string.google_ai_mode_launch_cd)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = CoffeePrimary,
        border = BorderStroke(1.dp, CoffeePrimary),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("btn_launch_google_ai_mode")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Public,
                contentDescription = null,
                tint = CoffeeOnPrimary,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = launchLabel,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeOnPrimary,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = launchCd,
                tint = CoffeeOnPrimary,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
internal fun GoogleAiModeSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onLaunchGoogleAiMode: (String) -> Unit,
    showLaunchButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val placeholder = stringResource(id = R.string.google_ai_mode_search_placeholder)
    val launchLabel = stringResource(id = R.string.google_ai_mode_open_label)
    val launchCd = stringResource(id = R.string.google_ai_mode_launch_cd)
    val clearCd = stringResource(id = R.string.google_ai_mode_clear_cd)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("row_google_ai_mode_search"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 12.5.sp,
                color = CoffeeText
            ),
            cursorBrush = SolidColor(CoffeePrimary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { onLaunchGoogleAiMode(query) }
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("input_google_ai_mode_search"),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(CoffeeSurface, RoundedCornerShape(12.dp))
                        .border(
                            width = 1.dp,
                            color = if (query.isNotBlank()) CoffeePrimary else CoffeeBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = if (query.isNotBlank()) CoffeePrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = CoffeeTextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                    if (query.isNotBlank()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_clear_google_ai_mode_search")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = clearCd,
                                tint = CoffeeTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        )

        if (showLaunchButton) {
            Button(
                onClick = { onLaunchGoogleAiMode(query) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                border = BorderStroke(1.dp, CoffeePrimary),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_launch_google_ai_mode")
            ) {
                Text(
                    text = launchLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeOnPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = launchCd,
                    tint = CoffeeOnPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
