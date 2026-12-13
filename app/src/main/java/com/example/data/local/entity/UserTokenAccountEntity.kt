package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

const val DEFAULT_DAILY_USER_TOKEN_QUOTA = 500_000L

@Entity(tableName = "user_token_accounts")
data class UserTokenAccountEntity(
    @PrimaryKey val userEmail: String,
    val userUid: String = "",
    val displayName: String = "",
    val dailyTokenQuota: Long = DEFAULT_DAILY_USER_TOKEN_QUOTA,
    val todayDateKey: String = "",
    val todayPromptTokens: Long = 0L,
    val todayCompletionTokens: Long = 0L,
    val todayTotalTokens: Long = 0L,
    val lifetimePromptTokens: Long = 0L,
    val lifetimeCompletionTokens: Long = 0L,
    val lifetimeTotalTokens: Long = 0L,
    val requestsToday: Int = 0,
    val lifetimeRequests: Int = 0,
    val lastScanAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun remainingTodayTokens(): Long = (dailyTokenQuota - todayTotalTokens).coerceAtLeast(0L)
}
