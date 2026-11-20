package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.lens.ParsedLensResult
import java.util.UUID

@Entity(tableName = "coffee_beans")
data class CoffeeBean(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val roaster: String,
    val roastLevel: String = "",
    val origin: String = "",
    val processingMethod: String = "",
    val variety: String = "",
    val altitude: String = "",
    val notes: String = "",
    val coffeeId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toCoffeeEntity(targetCoffeeId: String = coffeeId.ifBlank { UUID.randomUUID().toString() }): CoffeeEntity {
        val country = extractCountry(origin)
        val zone = extractZone(origin)
        return CoffeeEntity(
            id = targetCoffeeId,
            roaster = roaster.ifBlank { "Unlabeled" },
            name = name.ifBlank { "Unnamed Bean" },
            originCountry = country,
            originZone = zone,
            farm = "",
            altitude = altitude,
            origin = origin,
            process = processingMethod,
            variety = variety,
            notes = notes,
            roastLevel = roastLevel,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    companion object {
        fun fromCoffeeEntity(entity: CoffeeEntity, beanId: Long = 0L): CoffeeBean {
            return CoffeeBean(
                id = beanId,
                name = entity.name,
                roaster = entity.roaster,
                roastLevel = entity.roastLevel,
                origin = entity.displayOrigin.ifBlank { entity.origin },
                processingMethod = entity.process,
                variety = entity.variety,
                altitude = entity.displayAltitude,
                notes = entity.notes,
                coffeeId = entity.id,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt
            )
        }

        fun fromParsedLensResult(parsed: ParsedLensResult, coffeeId: String = ""): CoffeeBean {
            val formattedOrigin = listOf(parsed.originCountry.trim(), parsed.originZone.trim())
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { parsed.origin.trim() }
            return CoffeeBean(
                name = parsed.name.trim(),
                roaster = parsed.roaster.trim(),
                roastLevel = parsed.roastLevel.trim(),
                origin = formattedOrigin,
                processingMethod = parsed.process.trim(),
                variety = parsed.variety.trim(),
                altitude = parsed.altitude.trim(),
                notes = parsed.notes.trim(),
                coffeeId = coffeeId
            )
        }
    }
}
