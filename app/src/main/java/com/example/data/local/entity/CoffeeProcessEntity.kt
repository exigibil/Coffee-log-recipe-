package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.SearchUtils

@Entity(
    tableName = "coffee_processes",
    indices = [Index(value = ["canonicalName"], unique = true)]
)
data class CoffeeProcessEntity(
    @PrimaryKey val processKey: String,
    val canonicalName: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        val DEFAULT_NAMES = listOf("Anaerobic", "Honey", "Natural", "Washed")

        fun normalizeKey(raw: String): String =
            SearchUtils.normalize(raw.trim())
                .replace(Regex("\\s+"), " ")
                .trim()

        fun cleanDisplayName(raw: String): String {
            val collapsed = raw.trim().replace(Regex("\\s+"), " ")
            if (collapsed.isBlank()) return ""
            return collapsed.split(" ").joinToString(" ") { word ->
                if (word.all { it.isDigit() }) word
                else word.replaceFirstChar { ch -> ch.uppercaseChar() }
            }
        }

        fun defaultEntities(): List<CoffeeProcessEntity> =
            DEFAULT_NAMES.mapIndexed { idx, name ->
                CoffeeProcessEntity(
                    processKey = normalizeKey(name),
                    canonicalName = name,
                    isDefault = true,
                    createdAt = idx.toLong()
                )
            }
    }
}
