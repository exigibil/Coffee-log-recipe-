package com.example.ui.dialogs

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.R
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.DEFAULT_DAILY_USER_TOKEN_QUOTA
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBackground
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private enum class GeminiAgentTab {
    CHAT,
    KNOWLEDGE_ROOM
}

private val DEFAULT_AGENT_PROMPTS = listOf(
    "Dial in my last espresso shot",
    "Suggest missing Espresso/Brew grind sizes (same grinder)",
    "Scan my beans & suggest a brew",
    "Explain the SNAP 029 pour & wait recipe"
)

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
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(GeminiAgentTab.CHAT) }
    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState()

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        if (!dialogView.isInEditMode) {
            SideEffect {
                val window = (dialogView.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                    @Suppress("DEPRECATION")
                    window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.96f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                    .testTag("dialog_barista_chat"),
                shape = RoundedCornerShape(16.dp),
                color = CoffeeBackground,
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                AgentDialogHeader(
                    signedInUserEmail = signedInUserEmail,
                    tokenAccount = tokenAccount,
                    hasMessages = messages.isNotEmpty(),
                    isScanning = isScanningKnowledge,
                    useGoogleSearch = useGoogleSearch,
                    showSecondaryPills = !isImeVisible,
                    onToggleGoogleSearch = onToggleGoogleSearch,
                    onScanApp = onScanAppKnowledge,
                    onClearChat = onClearChat,
                    onDismiss = onDismiss
                )

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(6.dp))

                if (!isSignedIn) {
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
                                }
                            )
                        }
                    } else {
                        if (!isImeVisible) {
                            BaristaFocusCoffeeStrip(
                                allCoffees = allCoffees,
                                focusedCoffeeId = focusedCoffeeId,
                                onSelectFocusedCoffee = onSelectFocusedCoffee
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            if (messages.isEmpty() && uiState is BaristaChatUiState.Idle) {
                                BaristaChatEmptyState(
                                    userEmail = signedInUserEmail.orEmpty(),
                                    knowledgeCount = knowledgeEntries.size,
                                    equipment = equipment,
                                    stopwatch = stopwatch,
                                    focusedCoffee = allCoffees.firstOrNull { it.coffee.id == focusedCoffeeId },
                                    onOpenKnowledgeRoom = { activeTab = GeminiAgentTab.KNOWLEDGE_ROOM },
                                    onSelectQuickPrompt = { prompt ->
                                        onSendMessage(prompt, null)
                                    }
                                )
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
        }
    }
}

@Composable
private fun AgentDialogHeader(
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
private fun GoogleSignInAgentGate(
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onSignInWithGoogle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_barista_google_signin_gate")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CoffeePrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gemini_barista),
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = "Sign in with Google for Gemini Agent",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )

                Text(
                    text = "Each Google account gets its own Knowledge Room (indexed from Coffee Log skills, brew guides, beans, recipes & shots), personal AI memory tied to your email, and its own daily token quota.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 17.sp
                )

                if (!authErrorMessage.isNullOrBlank()) {
                    Text(
                        text = authErrorMessage,
                        fontSize = 11.sp,
                        color = CoffeeDanger
                    )
                }

                Button(
                    onClick = onSignInWithGoogle,
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_barista_google_signin")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CoffeeOnPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Signing in…", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Login,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign in with Google",
                            color = CoffeeOnPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentModeTabsBar(
    activeTab: GeminiAgentTab,
    knowledgeCount: Int,
    onSelectTab: (GeminiAgentTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CoffeeSurface,
        border = BorderStroke(1.dp, CoffeeBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val chatSelected = activeTab == GeminiAgentTab.CHAT
            val roomSelected = activeTab == GeminiAgentTab.KNOWLEDGE_ROOM

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (chatSelected) CoffeePrimary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(GeminiAgentTab.CHAT) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("tab_barista_chat"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Agent Chat",
                    fontSize = 12.sp,
                    fontWeight = if (chatSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (chatSelected) CoffeePrimary else CoffeeTextMuted
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (roomSelected) CoffeePrimary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(GeminiAgentTab.KNOWLEDGE_ROOM) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("tab_barista_knowledge_room"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = if (roomSelected) CoffeePrimary else CoffeeTextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Knowledge Room ($knowledgeCount)",
                        fontSize = 12.sp,
                        fontWeight = if (roomSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (roomSelected) CoffeePrimary else CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BaristaFocusCoffeeStrip(
    allCoffees: List<CoffeeWithRecipes>,
    focusedCoffeeId: String?,
    onSelectFocusedCoffee: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val allSelected = focusedCoffeeId == null
        Box(
            modifier = Modifier
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (allSelected) CoffeePrimary else CoffeeSurface)
                .border(1.dp, if (allSelected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                .clickable { onSelectFocusedCoffee(null) }
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("chip_barista_focus_all"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "All Beans & Skills",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (allSelected) CoffeeOnPrimary else CoffeeText
            )
        }

        allCoffees.take(12).forEachIndexed { idx, cwr ->
            val selected = focusedCoffeeId == cwr.coffee.id
            val label = listOf(cwr.coffee.roaster, cwr.coffee.name)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { "Coffee #${idx + 1}" }
            Box(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) CoffeePrimary else CoffeeSurface)
                    .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                    .clickable { onSelectFocusedCoffee(cwr.coffee.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("chip_barista_focus_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) CoffeeOnPrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BaristaChatEmptyState(
    userEmail: String,
    knowledgeCount: Int,
    equipment: EquipmentMemoryState,
    stopwatch: BrewStopwatchState,
    focusedCoffee: CoffeeWithRecipes?,
    onOpenKnowledgeRoom: () -> Unit,
    onSelectQuickPrompt: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CoffeeBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_barista),
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "App Knowledge Agent",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                    }
                    TextButton(
                        onClick = onOpenKnowledgeRoom,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "Room ($knowledgeCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                }
                Text(
                    text = buildString {
                        append("Signed in as $userEmail. Ask anything about Coffee Log screens, Espresso Compass, brew guides, water TDS, or your saved beans—plus tell me preferences to learn.")
                        if (focusedCoffee != null) {
                            append("\nFocused on: ${focusedCoffee.coffee.roaster} — ${focusedCoffee.coffee.name}")
                        }
                        if (equipment.preferredGrinder.isNotBlank() || equipment.preferredMachine.isNotBlank()) {
                            val gear = listOf(equipment.preferredGrinder, equipment.preferredMachine)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            append("\nEquipment: $gear")
                        }
                        if (stopwatch.espressoShots.isNotEmpty()) {
                            val last = stopwatch.espressoShots.first()
                            append("\nLatest Timer Shot #${last.shotNumber}: ${last.doseGrams}g → ${last.yieldGrams}g in ${String.format(Locale.US, "%.1fs", last.totalMs / 1000.0)}")
                        }
                    },
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 17.sp
                )
            }
        }

        Text(
            text = "TRY AN APP SKILL PROMPT",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted
        )

        DEFAULT_AGENT_PROMPTS.forEachIndexed { idx, prompt ->
            Surface(
                onClick = { onSelectQuickPrompt(prompt) },
                shape = RoundedCornerShape(10.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("chip_barista_prompt_$idx")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = prompt,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeeText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BaristaMessageBubble(message: BaristaChatMessage) {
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
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(src.uri))
                                        )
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
private fun BaristaStreamingBubble(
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
private fun BaristaErrorCard(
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

@Composable
private fun AttachedPhotoBanner(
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
private fun AgentChatInputRow(
    inputText: String,
    hasPhoto: Boolean,
    isBusy: Boolean,
    onInputChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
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

        OutlinedTextField(
            value = inputText,
            onValueChange = onInputChange,
            placeholder = {
                Text(
                    text = "Ask about app skills, recipes, TDS, or teach me…",
                    fontSize = 12.sp,
                    color = CoffeeTextMuted
                )
            },
            maxLines = 4,
            enabled = !isBusy,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedContainerColor = CoffeeSurface,
                unfocusedContainerColor = CoffeeSurface,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText
            ),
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

private suspend fun decodeBitmapSafely(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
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
