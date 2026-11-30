package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.KnowledgeSourceType
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.text.NumberFormat

@Composable
internal fun KnowledgeTokenLedgerCard(
    userEmail: String,
    tokenAccount: UserTokenAccountEntity?,
    quota: Long,
    usedToday: Long,
    remaining: Long,
    progress: Float,
    progressColor: Color,
    numFormat: NumberFormat
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_knowledge_token_account")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Account Tokens · $userEmail",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${numFormat.format(remaining)} remaining today (${numFormat.format(usedToday)} / ${numFormat.format(quota)})",
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary
                    )
                }
                Surface(
                    color = CoffeePrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "${tokenAccount?.requestsToday ?: 0} reqs",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = progressColor,
                trackColor = CoffeeSurfaceVariant
            )

            Text(
                text = "In: ${numFormat.format(tokenAccount?.todayPromptTokens ?: 0L)} · Out: ${numFormat.format(tokenAccount?.todayCompletionTokens ?: 0L)} · Lifetime: ${numFormat.format(tokenAccount?.lifetimeTotalTokens ?: 0L)} tok",
                fontSize = 10.sp,
                color = CoffeeTextMuted
            )
        }
    }
}

@Composable
internal fun TeachKnowledgeNoteCard(
    userEmail: String,
    noteTitle: String,
    noteContent: String,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Teach Personal Skill / Note for $userEmail",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )
            OutlinedTextField(
                value = noteTitle,
                onValueChange = onTitleChange,
                singleLine = true,
                placeholder = { Text("Title (e.g., Niche Zero Offset)", fontSize = 11.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CoffeePrimary,
                    unfocusedBorderColor = CoffeeBorder,
                    focusedTextColor = CoffeeText,
                    unfocusedTextColor = CoffeeText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_knowledge_note_title")
            )
            OutlinedTextField(
                value = noteContent,
                onValueChange = onContentChange,
                maxLines = 3,
                placeholder = { Text("What should Gemini remember for your account?", fontSize = 11.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CoffeePrimary,
                    unfocusedBorderColor = CoffeeBorder,
                    focusedTextColor = CoffeeText,
                    unfocusedTextColor = CoffeeText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_knowledge_note_content")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = CoffeeTextSecondary, fontSize = 11.sp)
                }
                Button(
                    onClick = onSave,
                    enabled = noteTitle.isNotBlank() && noteContent.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    modifier = Modifier.testTag("btn_save_knowledge_note")
                ) {
                    Text("Save to Room", color = CoffeeOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun KnowledgeEntryCard(
    entry: KnowledgeRoomEntryEntity,
    index: Int,
    onAskAbout: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val badgeColor = when (entry.sourceType) {
        KnowledgeSourceType.LEARNED_MEMORY -> CoffeeSuccess
        KnowledgeSourceType.COFFEE_LOG -> CoffeePrimary
        KnowledgeSourceType.BREW_GUIDE -> CoffeeWarning
        else -> CoffeeTextSecondary
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CoffeeBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_knowledge_entry_$index")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .background(badgeColor.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = entry.skillCategory,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.title,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onAskAbout,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("btn_ask_knowledge_$index")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Ask Agent about ${entry.title}",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_delete_knowledge_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete learned memory ${entry.title}",
                                tint = CoffeeDanger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = entry.content,
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
