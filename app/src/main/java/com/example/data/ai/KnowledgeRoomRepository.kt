package com.example.data.ai

import com.example.data.equipment.EquipmentMemoryState
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.dao.KnowledgeRoomDao
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.DEFAULT_DAILY_USER_TOKEN_QUOTA
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.KnowledgeSourceType
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class KnowledgeRoomRepository(
    private val dao: KnowledgeRoomDao,
    private val todayProvider: () -> String = { currentLocalDateKey() }
) {

    fun observeEntries(userEmail: String?): Flow<List<KnowledgeRoomEntryEntity>> {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        return if (norm.isBlank()) flowOf(emptyList()) else dao.observeEntriesForEmail(norm)
    }

    fun observeTokenAccount(userEmail: String?): Flow<UserTokenAccountEntity?> {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        return if (norm.isBlank()) flowOf(null) else dao.observeTokenAccount(norm)
    }

    suspend fun getEntriesForEmail(userEmail: String): List<KnowledgeRoomEntryEntity> {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        if (norm.isBlank()) return emptyList()
        return dao.getEntriesForEmail(norm)
    }

    suspend fun ensureTokenAccount(
        userEmail: String,
        userUid: String = "",
        displayName: String = ""
    ): UserTokenAccountEntity {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        val today = todayProvider()
        val now = System.currentTimeMillis()
        val existing = dao.getTokenAccount(norm)
        val upgradedQuota = maxOf(existing?.dailyTokenQuota ?: 0L, DEFAULT_DAILY_USER_TOKEN_QUOTA)
        val updated = when {
            existing == null -> UserTokenAccountEntity(
                userEmail = norm,
                userUid = userUid,
                displayName = displayName,
                dailyTokenQuota = DEFAULT_DAILY_USER_TOKEN_QUOTA,
                todayDateKey = today,
                updatedAt = now
            )
            existing.todayDateKey != today -> existing.copy(
                userUid = userUid.ifBlank { existing.userUid },
                displayName = displayName.ifBlank { existing.displayName },
                dailyTokenQuota = upgradedQuota,
                todayDateKey = today,
                todayPromptTokens = 0L,
                todayCompletionTokens = 0L,
                todayTotalTokens = 0L,
                requestsToday = 0,
                updatedAt = now
            )
            existing.dailyTokenQuota < DEFAULT_DAILY_USER_TOKEN_QUOTA ||
                (userUid.isNotBlank() && existing.userUid != userUid) ||
                (displayName.isNotBlank() && existing.displayName != displayName) -> existing.copy(
                userUid = userUid.ifBlank { existing.userUid },
                displayName = displayName.ifBlank { existing.displayName },
                dailyTokenQuota = upgradedQuota,
                updatedAt = now
            )
            else -> return existing
        }
        dao.upsertTokenAccount(updated)
        return updated
    }

    suspend fun hasRemainingDailyTokens(userEmail: String): Boolean {
        val account = ensureTokenAccount(userEmail)
        return account.remainingTodayTokens() > 0L
    }

    suspend fun recordTokenUsage(
        userEmail: String,
        promptTokens: Int,
        completionTokens: Int,
        totalTokens: Int
    ): UserTokenAccountEntity {
        val account = ensureTokenAccount(userEmail)
        val safePrompt = promptTokens.coerceAtLeast(0).toLong()
        val safeCompletion = completionTokens.coerceAtLeast(0).toLong()
        val safeTotal = totalTokens.coerceAtLeast((safePrompt + safeCompletion).toInt()).toLong()
        val now = System.currentTimeMillis()
        val next = account.copy(
            todayPromptTokens = account.todayPromptTokens + safePrompt,
            todayCompletionTokens = account.todayCompletionTokens + safeCompletion,
            todayTotalTokens = account.todayTotalTokens + safeTotal,
            lifetimePromptTokens = account.lifetimePromptTokens + safePrompt,
            lifetimeCompletionTokens = account.lifetimeCompletionTokens + safeCompletion,
            lifetimeTotalTokens = account.lifetimeTotalTokens + safeTotal,
            requestsToday = account.requestsToday + 1,
            lifetimeRequests = account.lifetimeRequests + 1,
            updatedAt = now
        )
        dao.upsertTokenAccount(next)
        return next
    }

    suspend fun scanAppIntoKnowledgeRoom(
        userEmail: String,
        userUid: String = "",
        displayName: String = "",
        allCoffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>,
        customRegions: List<CustomRegionEntity>,
        equipment: EquipmentMemoryState,
        stopwatch: BrewStopwatchState,
        learnedGrinders: Map<String, LearnedGrinderProfile>
    ): Int {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        if (norm.isBlank()) return 0
        val now = System.currentTimeMillis()
        val freshEntries = AppKnowledgeScanner.buildScannedEntries(
            userEmail = norm,
            allCoffees = allCoffees,
            roasters = roasters,
            customRegions = customRegions,
            equipment = equipment,
            stopwatch = stopwatch,
            learnedGrinders = learnedGrinders,
            nowMs = now
        )
        dao.replaceScannedEntries(
            userEmail = norm,
            scannedSourceTypes = KnowledgeSourceType.SCANNED_TYPES,
            freshEntries = freshEntries
        )
        val account = ensureTokenAccount(norm, userUid, displayName)
        dao.upsertTokenAccount(account.copy(lastScanAt = now, updatedAt = now))
        return freshEntries.size
    }

    suspend fun refreshTimerEntry(userEmail: String, stopwatch: BrewStopwatchState) {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        if (norm.isBlank()) return
        dao.upsertEntry(AppKnowledgeScanner.buildTimerKnowledgeEntry(norm, stopwatch))
    }

    suspend fun saveLearnedMemory(
        userEmail: String,
        title: String,
        content: String,
        tags: String = "learned personal preference"
    ): KnowledgeRoomEntryEntity? {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        val cleanTitle = title.trim().take(80)
        val cleanContent = content.trim().take(500)
        if (norm.isBlank() || cleanTitle.isBlank() || cleanContent.isBlank()) return null

        val slug = cleanTitle.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { UUID.randomUUID().toString().take(8) }
        val entryKey = "learned:$slug"
        val entry = KnowledgeRoomEntryEntity(
            id = "$norm::$entryKey",
            userEmail = norm,
            entryKey = entryKey,
            sourceType = KnowledgeSourceType.LEARNED_MEMORY,
            skillCategory = "Learned Insight",
            title = cleanTitle,
            content = cleanContent,
            tags = tags.trim().take(160),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertEntry(entry)
        return entry
    }

    suspend fun deleteEntry(userEmail: String, entryId: String) {
        val norm = AppKnowledgeSkillCatalog.normalizeEmail(userEmail)
        if (norm.isBlank()) return
        dao.deleteEntryById(entryId, norm)
    }

    companion object {
        fun currentLocalDateKey(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
    }
}
