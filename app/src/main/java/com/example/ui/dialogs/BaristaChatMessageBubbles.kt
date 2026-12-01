package com.example.ui.dialogs

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.lens.CoffeeLensParser
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BaristaMessageBubble(message: BaristaChatMessage) {
    val isUser = message.role == BaristaChatRole.USER
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = if (isUser) 14.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 14.dp
                    )
                )
                .background(if (isUser) CoffeePrimary else CoffeeSurface)
                .border(
                    1.dp,
                    if (isUser) CoffeePrimary else CoffeeBorder,
                    RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = if (isUser) 14.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 14.dp
                    )
                )
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag(if (isUser) "bubble_barista_user" else "bubble_barista_model")
        ) {
            if (!isUser) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_barista),
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Gemini Agent",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                    if (message.totalTokens > 0) {
                        Text(
                            text = "${message.totalTokens} tok",
                            fontSize = 9.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }
            }
            if (isUser && (message.focusCoffeeLabel != null || message.hasAttachedPhoto)) {
                val meta = listOfNotNull(
                    message.focusCoffeeLabel?.let { "Bean: $it" },
                    if (message.hasAttachedPhoto) "Photo attached" else null
                ).joinToString(" · ")
                Text(
                    text = meta,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeeOnPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Text(
                text = message.text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (isUser) CoffeeOnPrimary else CoffeeText
            )
            if (!isUser && message.groundingSources.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bubble_grounding_sources"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Google Search Sources",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.groundingSources.take(5).forEach { src ->
                            Surface(
                                onClick = {
                                    val safeUrl = CoffeeLensParser.normalizeValidHttpUrl(src.uri)
                                    if (safeUrl != null) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = CoffeeSurfaceVariant,
                                border = BorderStroke(1.dp, CoffeeBorder)
                            ) {
                                Text(
                                    text = src.title,
                                    fontSize = 10.sp,
                                    color = CoffeePrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (!isUser && (message.matchedSkillTitles.isNotEmpty() || !message.learnedNoteTitle.isNullOrBlank())) {
                Spacer(modifier = Modifier.height(6.dp))
                if (!message.learnedNoteTitle.isNullOrBlank()) {
                    Text(
                        text = "Learned & saved: ${message.learnedNoteTitle}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeSuccess
                    )
                }
                if (message.matchedSkillTitles.isNotEmpty()) {
                    Text(
                        text = "Skills: ${message.matchedSkillTitles.joinToString(" · ")}",
                        fontSize = 9.sp,
                        color = CoffeeTextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun BaristaStreamingBubble(
    text: String,
    isWaitingForFirstToken: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp))
                .background(CoffeeSurface)
                .border(
                    1.dp,
                    CoffeePrimary.copy(alpha = 0.55f),
                    RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp)
                )
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag("bubble_barista_streaming")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_gemini_barista),
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Gemini Agent",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    strokeWidth = 1.6.dp,
                    color = CoffeePrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (isWaitingForFirstToken) CoffeeTextMuted else CoffeeText
            )
        }
    }
}

@Composable
internal fun BaristaErrorCard(
    errorMessage: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("card_barista_error"),
        colors = CardDefaults.cardColors(containerColor = CoffeeDanger.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = CoffeeDanger,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = errorMessage,
                fontSize = 12.sp,
                color = CoffeeText,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag("btn_retry_barista_chat")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CoffeePrimary)
            }
        }
    }
}

internal suspend fun decodeBitmapSafely(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 1024) {
                    val scale = 1024f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } catch (_: Exception) {
        null
    }
}
