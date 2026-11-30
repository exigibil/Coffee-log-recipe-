package com.example.data.repository

import com.example.data.lens.CoffeeLensParser
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager

internal object CoffeeOriginAndFieldHelper {

    fun applyCoffeeFieldUpdate(
        current: CoffeeEntity,
        field: String,
        value: String
    ): CoffeeEntity = when (field) {
        "name" -> current.copy(name = value, updatedAt = System.currentTimeMillis())
        "roaster" -> current.copy(roaster = value, updatedAt = System.currentTimeMillis())
        "originCountry" -> {
            val rawCountry = value.trim()
            val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
            val currentZone = current.displayZone
            val resolvedZone = when {
                canonicalCountry.isBlank() -> ""
                currentZone.isBlank() -> ""
                else -> {
                    val inCountry = CoffeeCountries.resolveCanonicalRegionForCountry(canonicalCountry, currentZone)
                    if (inCountry.isNotBlank()) {
                        inCountry
                    } else {
                        val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(currentZone)
                        if (otherMatch != null && !otherMatch.first.canonicalName.equals(canonicalCountry, ignoreCase = true)) {
                            ""
                        } else if (!canonicalCountry.equals(current.displayCountry, ignoreCase = true)) {
                            ""
                        } else {
                            currentZone
                        }
                    }
                }
            }
            val newOrigin = if (canonicalCountry.isNotBlank() && resolvedZone.isNotBlank()) {
                "$canonicalCountry · $resolvedZone"
            } else canonicalCountry.ifBlank { resolvedZone }
            current.copy(
                originCountry = canonicalCountry,
                originZone = resolvedZone,
                origin = newOrigin,
                updatedAt = System.currentTimeMillis()
            )
        }
        "originZone" -> {
            val rawZone = value.trim()
            val currentCountry = current.displayCountry
            var finalCountry = currentCountry
            val finalZone: String = when {
                rawZone.isBlank() -> ""
                currentCountry.isNotBlank() -> {
                    val inCountry = CoffeeCountries.resolveCanonicalRegionForCountry(currentCountry, rawZone)
                    if (inCountry.isNotBlank()) {
                        inCountry
                    } else {
                        val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                        if (otherMatch != null && !otherMatch.first.canonicalName.equals(currentCountry, ignoreCase = true)) {
                            finalCountry = otherMatch.first.canonicalName
                            otherMatch.second
                        } else {
                            rawZone
                        }
                    }
                }
                else -> {
                    val fromAtlas = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                    if (fromAtlas != null) {
                        finalCountry = fromAtlas.first.canonicalName
                        fromAtlas.second
                    } else {
                        rawZone
                    }
                }
            }
            val newOrigin = if (finalCountry.isNotBlank() && finalZone.isNotBlank()) {
                "$finalCountry · $finalZone"
            } else finalCountry.ifBlank { finalZone }
            current.copy(
                originCountry = finalCountry,
                originZone = finalZone,
                origin = newOrigin,
                updatedAt = System.currentTimeMillis()
            )
        }
        "origin" -> {
            val std = CoffeeMergeAndCleanupHelper.standardizeOriginText(value)
            val rawCountry = extractCountry(std)
            val rawZone = extractZone(std)
            val (c, z) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawZone)
            val finalCountry = c.ifBlank { rawCountry }
            val finalZone = if (c.isNotBlank()) z else rawZone
            val cleanOrigin = when {
                finalCountry.isNotBlank() && finalZone.isNotBlank() -> "$finalCountry · $finalZone"
                finalCountry.isNotBlank() -> finalCountry
                else -> finalZone
            }
            current.copy(
                origin = cleanOrigin,
                originCountry = finalCountry,
                originZone = finalZone,
                updatedAt = System.currentTimeMillis()
            )
        }
        "farm" -> current.copy(farm = value.trim(), updatedAt = System.currentTimeMillis())
        "altitude" -> current.copy(altitude = value.trim(), updatedAt = System.currentTimeMillis())
        "process" -> current.copy(process = value, updatedAt = System.currentTimeMillis())
        "variety" -> current.copy(variety = CoffeeVarietyManager.standardizeVariety(value), updatedAt = System.currentTimeMillis())
        "notes" -> current.copy(notes = value, updatedAt = System.currentTimeMillis())
        "digitalPassportUrl" -> current.copy(
            digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(value),
            updatedAt = System.currentTimeMillis()
        )
        "roastLevel" -> current.copy(roastLevel = value.trim(), updatedAt = System.currentTimeMillis())
        else -> current
    }

    fun applyCoffeeOriginUpdate(
        current: CoffeeEntity,
        country: String,
        zone: String
    ): CoffeeEntity {
        val rawCountry = country.trim()
        val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
        val rawZone = zone.trim()
        var finalCountry = canonicalCountry
        val finalZone = when {
            rawZone.isBlank() -> ""
            finalCountry.isNotBlank() -> {
                val inCountry = CoffeeCountries.resolveCanonicalRegionForCountry(finalCountry, rawZone)
                if (inCountry.isNotBlank()) {
                    inCountry
                } else {
                    val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                    if (otherMatch != null && !otherMatch.first.canonicalName.equals(finalCountry, ignoreCase = true)) {
                        finalCountry = otherMatch.first.canonicalName
                        otherMatch.second
                    } else {
                        rawZone
                    }
                }
            }
            else -> {
                val fromAtlas = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                if (fromAtlas != null) {
                    finalCountry = fromAtlas.first.canonicalName
                    fromAtlas.second
                } else {
                    rawZone
                }
            }
        }
        val newOrigin = when {
            finalCountry.isNotBlank() && finalZone.isNotBlank() -> "$finalCountry · $finalZone"
            finalCountry.isNotBlank() -> finalCountry
            else -> finalZone
        }
        return current.copy(
            originCountry = finalCountry,
            originZone = finalZone,
            origin = newOrigin,
            updatedAt = System.currentTimeMillis()
        )
    }
}
