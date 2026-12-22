package com.example.ui

import android.graphics.Bitmap
import com.example.data.ai.AppKnowledgeSkillCatalog
import com.example.data.ai.BaristaChatContextBuilder
import com.example.data.ai.BaristaChatHistoryStore
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.ai.BaristaChatService
import com.example.data.ai.BaristaChatUiState
import com.example.data.ai.KnowledgeRoomRepository
import com.example.data.ai.KnowledgeRoomRetriever
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.UserTokenAccountEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class CoffeeBaristaController(
    private val env: CoffeeVmEnv,
    val knowledgeRoomRepository: KnowledgeRoomRepository,
    private val learnedGrinderProfiles: StateFlow<Map<String, LearnedGrinderProfile>>
) {
    private val _activeAgentEmail = MutableStateFlow<String?>(null)
    val activeAgentEmail: StateFlow<String?> = _activeAgentEmail.asStateFlow()

    private var activeAgentUid: String = ""
    private var activeAgentDisplayName: String = ""

    private val _isScanningKnowledge = MutableStateFlow(false)
    val isScanningKnowledge: StateFlow<Boolean> = _isScanningKnowledge.asStateFlow()

    private val _knowledgeEntriesState = MutableStateFlow<List<KnowledgeRoomEntryEntity>>(emptyList())
    private val _userTokenAccountState = MutableStateFlow<UserTokenAccountEntity?>(null)
    val knowledgeRoomList: StateFlow<List<KnowledgeRoomEntryEntity>> = _knowledgeEntriesState.asStateFlow()
    val userTokenAccount: StateFlow<UserTokenAccountEntity?> = _userTokenAccountState.asStateFlow()

    private var knowledgeObserveJob: Job? = null
    private var tokenObserveJob: Job? = null

    private val _baristaMessages = MutableStateFlow<List<BaristaChatMessage>>(emptyList())
    val baristaMessages: StateFlow<List<BaristaChatMessage>> = _baristaMessages.asStateFlow()

    private val _baristaUiState = MutableStateFlow<BaristaChatUiState>(BaristaChatUiState.Idle)
    val baristaUiState: StateFlow<BaristaChatUiState> = _baristaUiState.asStateFlow()

    private val _baristaFocusedCoffeeId = MutableStateFlow<String?>(null)
    val baristaFocusedCoffeeId: StateFlow<String?> = _baristaFocusedCoffeeId.asStateFlow()

    private val _baristaUseGoogleSearch = MutableStateFlow(false)
    val baristaUseGoogleSearch: StateFlow<Boolean> = _baristaUseGoogleSearch.asStateFlow()

    private var baristaChatJob: Job? = null
    private var lastBaristaPrompt: String? = null
    private var lastBaristaBitmap: Bitmap? = null

    fun setActiveAgentUser(email: String?, uid: String?, displayName: String?) {
        val normEmail = AppKnowledgeSkillCatalog.normalizeEmail(email).takeIf { it.isNotBlank() }
        val prevEmail = _activeAgentEmail.value
        activeAgentUid = uid.orEmpty()
        activeAgentDisplayName = displayName.orEmpty()

        if (prevEmail == normEmail) {
            if (normEmail != null) {
                env.scope.launch(Dispatchers.IO) {
                    knowledgeRoomRepository.ensureTokenAccount(normEmail, activeAgentUid, activeAgentDisplayName)
                }
            }
            return
        }

        _activeAgentEmail.value = normEmail
        knowledgeObserveJob?.cancel()
        tokenObserveJob?.cancel()
        baristaChatJob?.cancel()
        _baristaMessages.value = if (normEmail != null) {
            BaristaChatHistoryStore.load(env.prefs, normEmail)
        } else {
            emptyList()
        }
        _baristaUiState.value = BaristaChatUiState.Idle

        if (normEmail == null) {
            _knowledgeEntriesState.value = emptyList()
            _userTokenAccountState.value = null
            return
        }

        knowledgeObserveJob = env.scope.launch {
            knowledgeRoomRepository.observeEntries(normEmail).collect { entries ->
                _knowledgeEntriesState.value = entries
            }
        }
        tokenObserveJob = env.scope.launch {
            knowledgeRoomRepository.observeTokenAccount(normEmail).collect { account ->
                _userTokenAccountState.value = account
            }
        }
        env.scope.launch(Dispatchers.IO) {
            val account = knowledgeRoomRepository.ensureTokenAccount(
                userEmail = normEmail,
                userUid = activeAgentUid,
                displayName = activeAgentDisplayName
            )
            if (account.lastScanAt == 0L || knowledgeRoomRepository.getEntriesForEmail(normEmail).isEmpty()) {
                performKnowledgeScan(normEmail)
            } else {
                knowledgeRoomRepository.refreshTimerEntry(normEmail, env.stopwatchState.value)
            }
        }
    }

    fun scanAppKnowledgeNow() {
        val email = _activeAgentEmail.value ?: return
        env.scope.launch(Dispatchers.IO) { performKnowledgeScan(email) }
    }

    private suspend fun performKnowledgeScan(email: String): Int {
        _isScanningKnowledge.value = true
        return try {
            val coffees = env.allCoffees.value.ifEmpty {
                withContext(Dispatchers.IO) { env.database.coffeeDao().getAllCoffeesList() }
            }
            val roasters = env.allRoasters.value.ifEmpty {
                withContext(Dispatchers.IO) { env.database.roasterDao().getRoastersList() }
            }
            val regions = env.allCustomRegions.value.ifEmpty {
                withContext(Dispatchers.IO) { env.database.customRegionDao().getAllCustomRegions() }
            }
            knowledgeRoomRepository.scanAppIntoKnowledgeRoom(
                userEmail = email,
                userUid = activeAgentUid,
                displayName = activeAgentDisplayName,
                allCoffees = coffees,
                roasters = roasters,
                customRegions = regions,
                equipment = env.equipmentState.value,
                stopwatch = env.stopwatchState.value,
                learnedGrinders = learnedGrinderProfiles.value
            )
        } finally {
            _isScanningKnowledge.value = false
        }
    }

    fun addCustomLearnedNote(title: String, content: String) {
        val email = _activeAgentEmail.value ?: return
        env.scope.launch(Dispatchers.IO) {
            knowledgeRoomRepository.saveLearnedMemory(
                userEmail = email,
                title = title,
                content = content,
                tags = "user note custom skill"
            )
        }
    }

    fun deleteKnowledgeEntry(entryId: String) {
        val email = _activeAgentEmail.value ?: return
        env.scope.launch(Dispatchers.IO) {
            knowledgeRoomRepository.deleteEntry(email, entryId)
        }
    }

    fun setBaristaFocusedCoffee(coffeeId: String?) {
        _baristaFocusedCoffeeId.value = coffeeId
    }

    fun setBaristaUseGoogleSearch(enabled: Boolean) {
        _baristaUseGoogleSearch.value = enabled
    }

    fun clearBaristaChat() {
        baristaChatJob?.cancel()
        baristaChatJob = null
        lastBaristaPrompt = null
        lastBaristaBitmap = null
        _baristaMessages.value = emptyList()
        _baristaUiState.value = BaristaChatUiState.Idle
        BaristaChatHistoryStore.clear(env.prefs, _activeAgentEmail.value)
    }

    fun sendBaristaMessage(prompt: String, attachedImage: Bitmap? = null) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank() && attachedImage == null) return

        val focusId = _baristaFocusedCoffeeId.value
        val focusCoffeeLabel = focusId?.let { id ->
            env.allCoffees.value.firstOrNull { it.coffee.id == id }?.let { cwr ->
                listOf(cwr.coffee.roaster, cwr.coffee.name).filter { it.isNotBlank() }.joinToString(" · ")
            }
        }

        val priorHistory = BaristaChatHistoryStore.trimToMaxInteractions(_baristaMessages.value)
        val userMessage = BaristaChatMessage(
            role = BaristaChatRole.USER,
            text = trimmed,
            focusCoffeeLabel = focusCoffeeLabel?.takeIf { it.isNotBlank() },
            hasAttachedPhoto = attachedImage != null
        )
        val updatedWithUser = BaristaChatHistoryStore.trimToMaxInteractions(priorHistory + userMessage)
        _baristaMessages.value = updatedWithUser
        BaristaChatHistoryStore.save(env.prefs, _activeAgentEmail.value, updatedWithUser)
        lastBaristaPrompt = trimmed
        lastBaristaBitmap = attachedImage
        launchBaristaStream(priorHistory = priorHistory, prompt = trimmed, attachedImage = attachedImage)
    }

    fun retryLastBaristaMessage() {
        val prompt = lastBaristaPrompt ?: return
        val current = _baristaMessages.value
        val priorHistory = if (current.lastOrNull()?.role == BaristaChatRole.USER) {
            current.dropLast(1)
        } else {
            current
        }
        launchBaristaStream(priorHistory = priorHistory, prompt = prompt, attachedImage = lastBaristaBitmap)
    }

    private fun launchBaristaStream(
        priorHistory: List<BaristaChatMessage>,
        prompt: String,
        attachedImage: Bitmap?
    ) {
        baristaChatJob?.cancel()
        baristaChatJob = env.scope.launch {
            val email = _activeAgentEmail.value
            if (email.isNullOrBlank()) {
                _baristaUiState.value = BaristaChatUiState.Error(
                    "Please sign in with Google to access your Knowledge Room and personal Gemini token quota."
                )
                return@launch
            }

            _baristaUiState.value = BaristaChatUiState.Loading
            val hasQuota = withContext(Dispatchers.IO) {
                knowledgeRoomRepository.hasRemainingDailyTokens(email)
            }
            if (!hasQuota) {
                _baristaUiState.value = BaristaChatUiState.Error(
                    "Daily Gemini token quota reached for $email. Your tokens reset tomorrow."
                )
                return@launch
            }

            var currentEntries = withContext(Dispatchers.IO) {
                knowledgeRoomRepository.getEntriesForEmail(email)
            }
            if (currentEntries.isEmpty()) {
                withContext(Dispatchers.IO) {
                    performKnowledgeScan(email)
                    currentEntries = knowledgeRoomRepository.getEntriesForEmail(email)
                }
            } else {
                withContext(Dispatchers.IO) {
                    knowledgeRoomRepository.refreshTimerEntry(email, env.stopwatchState.value)
                    currentEntries = knowledgeRoomRepository.getEntriesForEmail(email)
                }
            }

            val retrieval = KnowledgeRoomRetriever.retrieveForQuery(
                entries = currentEntries,
                userQuery = prompt,
                focusedCoffeeId = _baristaFocusedCoffeeId.value
            )

            val contextSummary = BaristaChatContextBuilder.buildContextSummary(
                allCoffees = env.allCoffees.value,
                focusedCoffeeId = _baristaFocusedCoffeeId.value,
                equipment = env.equipmentState.value,
                stopwatch = env.stopwatchState.value,
                userQuery = prompt,
                knowledgeRoomContext = retrieval.formattedKnowledgeContext
            )

            try {
                val result = BaristaChatService.streamAgentReply(
                    userEmail = email,
                    history = priorHistory,
                    userPrompt = prompt,
                    contextSummary = contextSummary,
                    attachedImage = attachedImage,
                    useGoogleSearch = false,
                    onChunk = { accumulated ->
                        _baristaUiState.value = BaristaChatUiState.Streaming(accumulated)
                    }
                )

                withContext(Dispatchers.IO) {
                    result.learnedFacts.forEach { fact ->
                        knowledgeRoomRepository.saveLearnedMemory(
                            userEmail = email,
                            title = fact.title,
                            content = fact.content
                        )
                    }
                    knowledgeRoomRepository.recordTokenUsage(
                        userEmail = email,
                        promptTokens = result.promptTokens,
                        completionTokens = result.completionTokens,
                        totalTokens = result.totalTokens
                    )
                }

                val updatedWithReply = BaristaChatHistoryStore.trimToMaxInteractions(
                    _baristaMessages.value + BaristaChatMessage(
                        role = BaristaChatRole.MODEL,
                        text = result.visibleText,
                        promptTokens = result.promptTokens,
                        completionTokens = result.completionTokens,
                        totalTokens = result.totalTokens,
                        matchedSkillTitles = retrieval.matchedSkillTitles,
                        learnedNoteTitle = result.learnedFacts.firstOrNull()?.title,
                        groundingSources = result.groundingSources,
                        modelUsed = result.modelUsed
                    )
                )
                _baristaMessages.value = updatedWithReply
                BaristaChatHistoryStore.save(env.prefs, email, updatedWithReply)
                _baristaUiState.value = BaristaChatUiState.Idle
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Failed to get a response from Gemini Knowledge Agent."
                _baristaUiState.value = BaristaChatUiState.Error(msg)
            }
        }
    }

    fun cancel() {
        baristaChatJob?.cancel()
        knowledgeObserveJob?.cancel()
        tokenObserveJob?.cancel()
    }
}
