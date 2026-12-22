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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.text.NumberFormat
import java.util.Locale

private enum class KnowledgeFilter(val label: String) {
    SKILLS("Skills"),
    COFFEES("Coffees"),
    GEAR_TIMER("Gear"),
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
    onAskAboutEntry: (KnowledgeRoomEntryEntity) -> Unit,
    onAskPreset: (String) -> Unit = {}
) {
    var selectedFilter by remember { mutableStateOf(KnowledgeFilter.SKILLS) }
    var showAddComposer by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }

    val filterCounts = remember(entries) {
        mapOf(
            KnowledgeFilter.SKILLS to entries.count {
                it.sourceType == KnowledgeSourceType.APP_SKILL || it.sourceType == KnowledgeSourceType.BREW_GUIDE
            },
            KnowledgeFilter.COFFEES to entries.count { it.sourceType == KnowledgeSourceType.COFFEE_LOG },
            KnowledgeFilter.GEAR_TIMER to entries.count {
                it.sourceType == KnowledgeSourceType.EQUIPMENT || it.sourceType == KnowledgeSourceType.TIMER_SHOT
            },
            KnowledgeFilter.LEARNED to entries.count { it.sourceType == KnowledgeSourceType.LEARNED_MEMORY }
        )
    }

    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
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
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 6.dp)
    ) {
        item(key = "token_account") {
            KnowledgeTokenLedgerCard(
                userEmail = userEmail,
                tokenAccount = tokenAccount,
                quota = quota,
                usedToday = usedToday,
                remaining = remaining,
                progress = progress,
                progressColor = progressColor,
                numFormat = numFormat
            )
        }

        item(key = "actions_row") {
            // Compact Scan App + Teach Memory Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onScanApp,
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .testTag("btn_scan_app_knowledge")
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = CoffeeOnPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isScanning) "Scanning App…" else "Scan App (${entries.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeOnPrimary,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { showAddComposer = !showAddComposer },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("btn_add_knowledge_note")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Teach",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }
        }

        if (showAddComposer) {
            item(key = "teach_composer") {
                TeachKnowledgeNoteCard(
                    userEmail = userEmail,
                    noteTitle = noteTitle,
                    noteContent = noteContent,
                    onTitleChange = { noteTitle = it },
                    onContentChange = { noteContent = it },
                    onCancel = { showAddComposer = false },
                    onSave = {
                        if (noteTitle.isNotBlank() && noteContent.isNotBlank()) {
                            onAddLearnedNote(noteTitle.trim(), noteContent.trim())
                            noteTitle = ""
                            noteContent = ""
                            showAddComposer = false
                        }
                    }
                )
            }
        }

        item(key = "quick_presets_row") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Quick questions",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextSecondary,
                    letterSpacing = 0.4.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    KNOWLEDGE_ROOM_QUICK_CHIPS.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(CoffeePrimary.copy(alpha = 0.12f))
                                .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .clickable { onAskPreset(preset.prompt) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag(preset.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.label,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeePrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item(key = "filter_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                KnowledgeFilter.values().forEach { filter ->
                    val selected = selectedFilter == filter
                    val count = filterCounts[filter] ?: 0
                    Box(
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) CoffeePrimary else CoffeeSurface)
                            .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                            .clickable { selectedFilter = filter }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("chip_knowledge_filter_${filter.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${filter.label} ($count)",
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) CoffeeOnPrimary else CoffeeText,
                            maxLines = 1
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
