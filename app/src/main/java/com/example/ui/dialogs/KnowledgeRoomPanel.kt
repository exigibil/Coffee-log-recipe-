package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.DEFAULT_DAILY_USER_TOKEN_QUOTA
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
import java.util.Locale

private enum class KnowledgeFilter(val label: String) {
    ALL("All"),
    SKILLS("App Skills"),
    COFFEES("My Coffees"),
    GEAR_TIMER("Gear & Timer"),
    LEARNED("Learned")
}

@Composable
fun KnowledgeRoomPanel(
    userEmail: String,
    entries: List<KnowledgeRoomEntryEntity>,
    tokenAccount: UserTokenAccountEntity?,
    isScanning: Boolean,
    onScanApp: () -> Unit,
    onAddLearnedNote: (title: String, content: String) -> Unit,
    onDeleteEntry: (entryId: String) -> Unit,
    onAskAboutEntry: (KnowledgeRoomEntryEntity) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(KnowledgeFilter.ALL) }
    var showAddComposer by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }

    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
            KnowledgeFilter.ALL -> entries
            KnowledgeFilter.SKILLS -> entries.filter {
                it.sourceType == KnowledgeSourceType.APP_SKILL || it.sourceType == KnowledgeSourceType.BREW_GUIDE
            }
            KnowledgeFilter.COFFEES -> entries.filter { it.sourceType == KnowledgeSourceType.COFFEE_LOG }
            KnowledgeFilter.GEAR_TIMER -> entries.filter {
                it.sourceType == KnowledgeSourceType.EQUIPMENT || it.sourceType == KnowledgeSourceType.TIMER_SHOT
            }
            KnowledgeFilter.LEARNED -> entries.filter { it.sourceType == KnowledgeSourceType.LEARNED_MEMORY }
        }
    }

    val numFormat = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val quota = tokenAccount?.dailyTokenQuota ?: DEFAULT_DAILY_USER_TOKEN_QUOTA
    val usedToday = tokenAccount?.todayTotalTokens ?: 0L
    val remaining = (quota - usedToday).coerceAtLeast(0L)
    val progress = if (quota > 0L) (usedToday.toFloat() / quota.toFloat()).coerceIn(0f, 1f) else 1f
    val progressColor = when {
        progress >= 0.9f -> CoffeeDanger
        progress >= 0.7f -> CoffeeWarning
        else -> CoffeePrimary
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_knowledge_room_entries"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item(key = "token_account") {
            // Per-User Token Ledger Card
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

        item(key = "actions_row") {
            // Scan App + Teach Memory Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onScanApp,
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_scan_app_knowledge")
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = CoffeeOnPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isScanning) "Scanning App…" else "Scan App (${entries.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeOnPrimary,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { showAddComposer = !showAddComposer },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_add_knowledge_note")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Teach",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }
        }

        if (showAddComposer) {
            item(key = "teach_composer") {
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
                            onValueChange = { noteTitle = it },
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
                            onValueChange = { noteContent = it },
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
                            TextButton(onClick = { showAddComposer = false }) {
                                Text("Cancel", color = CoffeeTextSecondary, fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    if (noteTitle.isNotBlank() && noteContent.isNotBlank()) {
                                        onAddLearnedNote(noteTitle.trim(), noteContent.trim())
                                        noteTitle = ""
                                        noteContent = ""
                                        showAddComposer = false
                                    }
                                },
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
        }

        item(key = "filter_chips") {
            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KnowledgeFilter.values().forEach { filter ->
                    val selected = selectedFilter == filter
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) CoffeePrimary else CoffeeSurface)
                            .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                            .clickable { selectedFilter = filter }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("chip_knowledge_filter_${filter.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) CoffeeOnPrimary else CoffeeText
                        )
                    }
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item(key = "empty_state") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "No Knowledge Room entries in this filter yet.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText
                        )
                        Text(
                            text = "Tap Scan App to index Coffee Log skills, brew guides, beans, recipes, and timer shots.",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary
                        )
                    }
                }
            }
        } else {
            itemsIndexed(filteredEntries, key = { _, item -> item.id }) { idx, entry ->
                KnowledgeEntryCard(
                    entry = entry,
                    index = idx,
                    onAskAbout = { onAskAboutEntry(entry) },
                    onDelete = if (entry.sourceType == KnowledgeSourceType.LEARNED_MEMORY) {
                        { onDeleteEntry(entry.id) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun KnowledgeEntryCard(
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
