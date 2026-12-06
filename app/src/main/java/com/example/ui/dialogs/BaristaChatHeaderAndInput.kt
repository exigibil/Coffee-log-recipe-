package com.example.ui.dialogs

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.DEFAULT_DAILY_USER_TOKEN_QUOTA
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun AgentDialogHeader(
    signedInUserEmail: String?,
    tokenAccount: UserTokenAccountEntity?,
    hasMessages: Boolean,
    isScanning: Boolean,
    useGoogleSearch: Boolean,
    showSecondaryPills: Boolean,
    onToggleGoogleSearch: (Boolean) -> Unit,
    onScanApp: () -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val numFormat = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val remaining = tokenAccount?.remainingTodayTokens() ?: DEFAULT_DAILY_USER_TOKEN_QUOTA
    val quota = tokenAccount?.dailyTokenQuota ?: DEFAULT_DAILY_USER_TOKEN_QUOTA

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CoffeePrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gemini_barista),
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(id = R.string.barista_chat_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText
                    )
                    Text(
                        text = signedInUserEmail?.takeIf { it.isNotBlank() }
                            ?: "Google Sign-In required · Per-user tokens",
                        fontSize = 11.sp,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!signedInUserEmail.isNullOrBlank()) {
                    IconButton(
                        onClick = onScanApp,
                        enabled = !isScanning,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_header_scan_app")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CoffeePrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Scan app into Knowledge Room",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (hasMessages) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_clear_barista_chat")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear conversation",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_close_barista_chat")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Knowledge Agent",
                        tint = CoffeeTextSecondary
                    )
                }
            }
        }

        if (!signedInUserEmail.isNullOrBlank() && showSecondaryPills) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = CoffeeSurface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier.testTag("pill_barista_tokens")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${numFormat.format(remaining)} / ${numFormat.format(quota)} tokens left today",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeTextSecondary
                        )
                    }
                }

                Surface(
                    onClick = { onToggleGoogleSearch(!useGoogleSearch) },
                    color = if (useGoogleSearch) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (useGoogleSearch) CoffeePrimary else CoffeeBorder),
                    modifier = Modifier.testTag("chip_barista_google_search")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = "Toggle Google Search grounding",
                            tint = if (useGoogleSearch) CoffeePrimary else CoffeeTextMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (useGoogleSearch) "Google Web: ON" else "Fast · Local",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (useGoogleSearch) CoffeePrimary else CoffeeTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AttachedPhotoBanner(
    bitmap: Bitmap,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Attached photo preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Photo attached (puck / brew / bag)",
                fontSize = 11.sp,
                color = CoffeeText,
                fontWeight = FontWeight.Medium
            )
        }
        IconButton(
            onClick = onClear,
            modifier = Modifier
                .size(36.dp)
                .testTag("btn_barista_clear_photo")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove attached photo",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun AgentChatInputRow(
    inputText: String,
    hasPhoto: Boolean,
    isBusy: Boolean,
    onInputChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onOpenQaRoom: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("row_barista_input"),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onPickPhoto,
            enabled = !isBusy,
            modifier = Modifier
                .size(48.dp)
                .background(CoffeeSurface, RoundedCornerShape(12.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(12.dp))
                .testTag("btn_barista_attach_photo")
        ) {
            Icon(
                imageVector = Icons.Default.AddPhotoAlternate,
                contentDescription = "Attach puck or bag photo",
                tint = CoffeePrimary,
                modifier = Modifier.size(20.dp)
            )
        }

        Surface(
            onClick = onOpenQaRoom,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            color = CoffeeSurface,
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.65f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_barista_qa")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Open Q&A Room presets",
                    tint = CoffeePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Q&A",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary
                )
            }
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = onInputChange,
            placeholder = {
                Text(
                    text = "Ask AI Barista…",
                    fontSize = 12.sp,
                    color = CoffeeTextMuted
                )
            },
            maxLines = 4,
            enabled = !isBusy,
            colors = coffeeTextFieldColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("input_barista_chat_message")
        )

        val canSend = !isBusy && (inputText.isNotBlank() || hasPhoto)
        Button(
            onClick = onSend,
            enabled = canSend,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CoffeePrimary,
                disabledContainerColor = CoffeeSurfaceVariant
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_barista_send")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send message",
                tint = if (canSend) CoffeeOnPrimary else CoffeeTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
