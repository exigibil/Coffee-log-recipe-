package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object KnowledgeSourceType {
    const val APP_SKILL = "APP_SKILL"
    const val BREW_GUIDE = "BREW_GUIDE"
    const val COFFEE_LOG = "COFFEE_LOG"
    const val EQUIPMENT = "EQUIPMENT"
    const val TIMER_SHOT = "TIMER_SHOT"
    const val LEARNED_MEMORY = "LEARNED_MEMORY"

    val SCANNED_TYPES: List<String> = listOf(
        APP_SKILL,
        BREW_GUIDE,
        COFFEE_LOG,
        EQUIPMENT,
        TIMER_SHOT
    )
}

@Entity(
    tableName = "knowledge_room_entries",
    indices = [
        Index(value = ["userEmail"]),
        Index(value = ["userEmail", "entryKey"], unique = true)
    ]
)
data class KnowledgeRoomEntryEntity(
    @PrimaryKey val id: String,
    val userEmail: String,
    val entryKey: String,
    val sourceType: String,
    val skillCategory: String,
    val title: String,
    val content: String,
    val tags: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
