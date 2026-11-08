package com.example.data.atlas

import com.example.data.local.dao.CoffeeKnowledgeDao
import com.example.data.local.entity.CoffeeKnowledgeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Knowledge seeder and lookup engine connecting the rewritten Coffee Knowledge Base
 * into the local SQLite 'coffee_knowledge' table.
 */
object CoffeeKnowledgeSeeder {

    suspend fun seedKnowledgeIfNeeded(dao: CoffeeKnowledgeDao) = withContext(Dispatchers.IO) {
        val count = dao.getCount()
        val hasHeirloom = dao.findMatchingVariety("Heirloom") != null
        if (count > 0 && hasHeirloom) return@withContext

        val entities = mutableListOf<CoffeeKnowledgeEntity>()

        // 1. Seed Origins & Terroirs
        WorldAtlasOfCoffeeRepository.ORIGINS.forEach { origin ->
            // Country entity
            entities.add(
                CoffeeKnowledgeEntity(
                    id = "origin_country_${origin.country.lowercase().replace(" ", "_")}",
                    category = "ORIGIN",
                    title = origin.country,
                    subtitle = "${origin.continent} • Altitude: ${origin.typicalAltitude}",
                    details = origin.overview,
                    cupProfile = origin.flavorProfile,
                    country = origin.country,
                    region = origin.regions.joinToString(", ") { it.name },
                    altitude = origin.typicalAltitude,
                    harvestSeason = origin.harvestSeason,
                    lineage = origin.commonVarieties.joinToString(", "),
                    isFavorite = false
                )
            )

            // Individual Region entities
            origin.regions.forEach { reg ->
                entities.add(
                    CoffeeKnowledgeEntity(
                        id = "origin_region_${origin.country.lowercase()}_${reg.name.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                        category = "ORIGIN",
                        title = "${reg.name} (${origin.country})",
                        subtitle = "${origin.country} Terroir • Altitude: ${reg.altitude}",
                        details = "Key growing terroir in ${origin.country}. Harvest window: ${reg.harvest}.",
                        cupProfile = reg.cupCharacteristics.ifBlank { origin.flavorProfile },
                        country = origin.country,
                        region = reg.name,
                        altitude = reg.altitude,
                        harvestSeason = reg.harvest,
                        isFavorite = false
                    )
                )
            }
        }

        // 2. Seed Varieties & Mutations
        WorldAtlasOfCoffeeRepository.VARIETIES.forEach { v ->
            entities.add(
                CoffeeKnowledgeEntity(
                    id = "variety_${v.name.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                    category = "VARIETY",
                    title = v.name,
                    subtitle = "${v.species} • Yield: ${v.yield} • Rust Resistance: ${v.leafRustResistance}",
                    details = "${v.description}\n\nGenetic Origin: ${v.origin}\nLineage: ${v.lineage}",
                    cupProfile = v.cupProfile,
                    lineage = v.lineage,
                    isFavorite = false
                )
            )
        }

        // 3. Seed Processing Methods
        WorldAtlasOfCoffeeRepository.PROCESSING_METHODS.forEach { p ->
            entities.add(
                CoffeeKnowledgeEntity(
                    id = "process_${p.name.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                    category = "PROCESS",
                    title = p.name,
                    subtitle = "Water Usage: ${p.waterUsage} • Defect Risk: ${p.riskLevel}",
                    details = "${p.description}\n\nKey Steps:\n" + p.keySteps.joinToString("\n") { "• $it" },
                    cupProfile = p.flavorProfile,
                    isFavorite = false
                )
            )
        }

        dao.insertAll(entities)
    }
}
