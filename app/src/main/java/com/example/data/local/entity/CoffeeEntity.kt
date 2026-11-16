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
        s.isNotBlank() && !com.example.util.CoffeeDataScanner.isMetersOrAltitude(s)
    }?.trim()
    val rawCandidate = if (!candidate.isNullOrBlank() && !com.example.util.CoffeeDataScanner.isMetersOrAltitude(candidate)) {
        candidate
    } else {
        val beforeComma = after.substringBefore(",").trim()
        if (!com.example.util.CoffeeDataScanner.isMetersOrAltitude(beforeComma)) beforeComma else ""
    }
    return com.example.util.CoffeeDataScanner.cleanZoneWord(rawCandidate)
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
    val digitalPassportUrl: String = "",
    val roastLevel: String = "",
    val roastDate: String = "",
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
        digitalPassportUrl = "",
        roastLevel = "",
        roastDate = "",
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    @get:Ignore
    val displayCountry: String
        get() = if (originCountry.isNotBlank()) originCountry else extractCountry(origin)

    @get:Ignore
    val displayZone: String
        get() {
            val raw = if (originZone.isNotBlank()) originZone else extractZone(origin)
            val cleaned = com.example.util.CoffeeDataScanner.cleanAltitudeFromText(raw)
            val result = if (cleaned.isNotBlank() && !com.example.util.CoffeeDataScanner.isMetersOrAltitude(cleaned) && !cleaned.equals(displayCountry, ignoreCase = true)) {
                cleaned
            } else {
                ""
            }
            return com.example.util.CoffeeDataScanner.cleanZoneWord(result)
        }

    @get:Ignore
    val displayAltitude: String
        get() {
            if (altitude.isNotBlank()) return altitude
            val altFromOrigin = com.example.util.CoffeeDataScanner.extractAltitude(origin).first
            if (altFromOrigin.isNotBlank()) return altFromOrigin
            return com.example.util.CoffeeDataScanner.extractAltitude(originZone).first
        }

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
    get() = if (originZone.isNotBlank()) originZone else extractZone(origin)

// Top-level property for backwards compatibility with tests importing originCountry
val CoffeeEntity.originCountry: String
    get() = displayCountry
