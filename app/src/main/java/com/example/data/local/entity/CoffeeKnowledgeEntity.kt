package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local SQLite entity storing verified coffee knowledge (Origins, Zones/Regions, Varieties, Processing Methods).
 * Synthesized educationally with attribution to The World Atlas of Coffee.
 */
@Entity(tableName = "coffee_knowledge")
data class CoffeeKnowledgeEntity(
    @PrimaryKey
    val id: String,
    val category: String, // "ORIGIN", "VARIETY", "PROCESS"
    val title: String,
    val subtitle: String = "",
    val details: String = "",
    val cupProfile: String = "",
    val country: String = "",
    val region: String = "",
    val altitude: String = "",
    val harvestSeason: String = "",
    val lineage: String = "",
    val isFavorite: Boolean = false
)
