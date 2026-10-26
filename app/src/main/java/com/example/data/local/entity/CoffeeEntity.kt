package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "coffees")
data class CoffeeEntity(
    @PrimaryKey val id: String,
    val roaster: String,
    val name: String,
    val origin: String,
    val process: String,
    val variety: String,
    val notes: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

val CoffeeEntity.originCountry: String
    get() {
        val raw = origin.trim()
        if (raw.isBlank()) return ""
        val separator = when {
            raw.contains("·") -> "·"
            raw.contains(" - ") -> " - "
            raw.contains("-") -> "-"
            raw.contains(",") -> ","
            else -> null
        }
        return if (separator != null) raw.substringBefore(separator).trim() else raw
    }

val CoffeeEntity.region: String
    get() {
        val raw = origin.trim()
        if (raw.isBlank()) return ""
        val separator = when {
            raw.contains("·") -> "·"
            raw.contains(" - ") -> " - "
            raw.contains("-") -> "-"
            raw.contains(",") -> ","
            else -> null
        } ?: return ""
        val after = raw.substringAfter(separator).trim()
        if (after.isBlank()) return ""
        val candidate = after.split(",").firstOrNull { segment ->
            val s = segment.trim()
            s.isNotBlank() && !s.matches(Regex(".*\\d+\\s*m.*"))
        }?.trim()
        return if (!candidate.isNullOrBlank()) candidate else after.substringBefore(",").trim()
    }

