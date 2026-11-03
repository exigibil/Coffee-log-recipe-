package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey

fun extractCountry(rawOrigin: String): String {
    val raw = rawOrigin.trim()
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

fun extractZone(rawOrigin: String): String {
    val raw = rawOrigin.trim()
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

@Entity(tableName = "coffees")
data class CoffeeEntity(
    @PrimaryKey val id: String,
    val roaster: String,
    val name: String,
    val originCountry: String = "",
    val originZone: String = "",
    val farm: String = "",
    val altitude: String = "",
    val origin: String = "",
    val process: String,
    val variety: String,
    val notes: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    @Ignore
    constructor(
        id: String,
        roaster: String,
        name: String,
        origin: String,
        process: String,
        variety: String,
        notes: String
    ) : this(
        id = id,
        roaster = roaster,
        name = name,
        originCountry = extractCountry(origin),
        originZone = extractZone(origin),
        farm = "",
        altitude = "",
        origin = origin,
        process = process,
        variety = variety,
        notes = notes,
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    @get:Ignore
    val displayCountry: String
        get() = if (originCountry.isNotBlank()) originCountry else extractCountry(origin)

    @get:Ignore
    val displayZone: String
        get() = if (originZone.isNotBlank()) originZone else extractZone(origin)

    @get:Ignore
    val displayOrigin: String
        get() {
            val c = displayCountry
            val z = displayZone
            return when {
                c.isNotBlank() && z.isNotBlank() -> "$c · $z"
                c.isNotBlank() -> c
                z.isNotBlank() -> z
                else -> origin
            }
        }
}

val CoffeeEntity.region: String
    get() = displayZone

// Top-level property for backwards compatibility with tests importing originCountry
val CoffeeEntity.originCountry: String
    get() = displayCountry
