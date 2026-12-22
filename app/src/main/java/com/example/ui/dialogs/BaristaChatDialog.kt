package com.example.ui.dialogs

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.ai.BaristaChatHistoryStore
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeTextMuted
import kotlinx.coroutines.launch

@Composable
fun BaristaChatDialog(
    messages: List<BaristaChatMessage>,
    uiState: BaristaChatUiState,
    allCoffees: List<CoffeeWithRecipes>,
    focusedCoffeeId: String?,
    equipment: EquipmentMemoryState,
    stopwatch: BrewStopwatchState,
    signedInUserEmail: String? = null,
    isSigningIn: Boolean = false,
    authErrorMessage: String? = null,
    knowledgeEntries: List<KnowledgeRoomEntryEntity> = emptyList(),
    tokenAccount: UserTokenAccountEntity? = null,
    isScanningKnowledge: Boolean = false,
    useGoogleSearch: Boolean = false,
    onToggleGoogleSearch: (Boolean) -> Unit = {},
    onSignInWithGoogle: () -> Unit = {},
    onScanAppKnowledge: () -> Unit = {},
    onAddLearnedNote: (String, String) -> Unit = { _, _ -> },
    onDeleteKnowledgeEntry: (String) -> Unit = {},
    onSelectFocusedCoffee: (String?) -> Unit,
    onSendMessage: (String, Bitmap?) -> Unit,
    onRetryLast: () -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit,
    onLaunchGoogleAiMode: ((String) -> Unit)? = null
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(GeminiAgentTab.CHAT) }
    var inputText by remember { mutableStateOf("") }
    var googleAiModeQuery by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showQaRoom by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val launchGoogleAiMode: (String) -> Unit = { query ->
        val handler = onLaunchGoogleAiMode
        if (handler != null) {
            handler(query)
        } else {
            openGoogleAiModeInBrowser(context, query)
        }
    }

    val isSignedIn = !signedInUserEmail.isNullOrBlank()
    val isBusy = uiState is BaristaChatUiState.Loading || uiState is BaristaChatUiState.Streaming

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = decodeBitmapSafely(context, uri)
                if (bmp != null) {
                    attachedBitmap = bmp
                }
            }
        }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val hasTrailingStatusItem = uiState !is BaristaChatUiState.Idle
    val totalListItems = messages.size + if (hasTrailingStatusItem) 1 else 0
    LaunchedEffect(totalListItems, (uiState as? BaristaChatUiState.Streaming)?.partialText?.length, isImeVisible) {
        if (totalListItems > 0) {
            listState.animateScrollToItem(totalListItems - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        // Sibling touch absorber behind Surface so stray taps do not hit Scaffold underneath,
        // without intercepting pointer events inside Surface's buttons, chips, or inputs.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        )

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dialog_barista_chat"),
            color = CoffeeBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val effectiveGoogleQuery = googleAiModeQuery.trim().ifBlank { inputText.trim() }
                AgentDialogHeader(
                    signedInUserEmail = signedInUserEmail,
                    tokenAccount = tokenAccount,
                    hasMessages = messages.isNotEmpty(),
                    isScanning = isScanningKnowledge,
                    useGoogleSearch = useGoogleSearch,
                    showSecondaryPills = true,
                    onToggleGoogleSearch = onToggleGoogleSearch,
                    onScanApp = onScanAppKnowledge,
                    onClearChat = onClearChat,
                    onDismiss = onDismiss,
                    onLaunchGoogleAiMode = { launchGoogleAiMode(effectiveGoogleQuery) }
                )

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(6.dp))

                if (!isSignedIn) {
                    GoogleAiModeSearchBar(
                        query = googleAiModeQuery,
                        onQueryChange = { googleAiModeQuery = it },
                        onLaunchGoogleAiMode = launchGoogleAiMode,
                        showLaunchButton = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GoogleSignInAgentGate(
                        isSigningIn = isSigningIn,
                        authErrorMessage = authErrorMessage,
                        onSignInWithGoogle = onSignInWithGoogle,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    AgentModeTabsBar(
                        activeTab = activeTab,
                        knowledgeCount = knowledgeEntries.size,
                        onSelectTab = { activeTab = it }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (activeTab == GeminiAgentTab.KNOWLEDGE_ROOM) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            KnowledgeRoomPanel(
                                userEmail = signedInUserEmail.orEmpty(),
                                entries = knowledgeEntries,
                                tokenAccount = tokenAccount,
                                isScanning = isScanningKnowledge,
                                onScanApp = onScanAppKnowledge,
                                onAddLearnedNote = onAddLearnedNote,
                                onDeleteEntry = onDeleteKnowledgeEntry,
                                onAskAboutEntry = { entry ->
                                    activeTab = GeminiAgentTab.CHAT
                                    onSendMessage(
                                        "Using the Knowledge Room entry '${entry.title}', explain or apply this to my coffee setup.",
                                        null
                                    )
                                },
                                onAskPreset = { prompt ->
                                    activeTab = GeminiAgentTab.CHAT
                                    onSendMessage(prompt, null)
                                }
                            )
                        }
                    } else {
                        GoogleAiModeSearchBar(
                            query = googleAiModeQuery,
                            onQueryChange = { googleAiModeQuery = it },
                            onLaunchGoogleAiMode = { query ->
                                launchGoogleAiMode(query.trim().ifBlank { inputText.trim() })
                            },
                            showLaunchButton = false
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (messages.isNotEmpty()) {
                            val interactionCount = BaristaChatHistoryStore.countInteractions(messages)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp)
                                    .testTag("text_barista_history_count"),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Saved history: $interactionCount / ${BaristaChatHistoryStore.MAX_INTERACTIONS} interactions",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CoffeeTextMuted
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            if (messages.isEmpty() && uiState is BaristaChatUiState.Idle) {
                                BaristaChatEmptyState()
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("list_barista_messages"),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(messages, key = { it.id }) { msg ->
                                        BaristaMessageBubble(message = msg)
                                    }

                                    when (uiState) {
                                        is BaristaChatUiState.Loading -> {
                                            item(key = "streaming_loading") {
                                                BaristaStreamingBubble(
                                                    text = "Scanning Knowledge Room & Skills…",
                                                    isWaitingForFirstToken = true
                                                )
                                            }
                                        }
                                        is BaristaChatUiState.Streaming -> {
                                            item(key = "streaming_reply") {
                                                BaristaStreamingBubble(
                                                    text = uiState.partialText.ifBlank { "Thinking…" },
                                                    isWaitingForFirstToken = false
                                                )
                                            }
                                        }
                                        is BaristaChatUiState.Error -> {
                                            item(key = "error_banner") {
                                                BaristaErrorCard(
                                                    errorMessage = uiState.message,
                                                    onRetry = onRetryLast
                                                )
                                            }
                                        }
                                        is BaristaChatUiState.Idle -> Unit
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        attachedBitmap?.let { bmp ->
                            AttachedPhotoBanner(
                                bitmap = bmp,
                                onClear = { attachedBitmap = null }
                            )
                        }

                        AgentChatInputRow(
                            inputText = inputText,
                            hasPhoto = attachedBitmap != null,
                            isBusy = isBusy,
                            onInputChange = { inputText = it },
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onOpenQaRoom = { showQaRoom = true },
                            onSend = {
                                val prompt = inputText.trim().ifBlank {
                                    "Please diagnose this coffee/puck photo using my app skills and recipes."
                                }
                                val photo = attachedBitmap
                                inputText = ""
                                attachedBitmap = null
                                onSendMessage(prompt, photo)
                            }
                        )
                    }
                }
            }
        }

        if (showQaRoom) {
            BaristaQaRoomDialog(
                onSelectPrompt = { prompt ->
                    showQaRoom = false
                    onSendMessage(prompt, null)
                },
                onDismiss = { showQaRoom = false }
            )
        }
    }
}
