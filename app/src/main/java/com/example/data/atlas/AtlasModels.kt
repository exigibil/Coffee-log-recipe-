package com.example.data.atlas

/**
 * Knowledge model for Specialty Coffee Varieties from James Hoffmann's World Atlas of Coffee.
 */
data class AtlasVariety(
    val name: String,
    val species: String = "Coffea arabica",
    val origin: String,
    val lineage: String,
    val description: String,
    val cupProfile: String,
    val leafRustResistance: String,
    val yield: String,
    val cherryColor: String = "Red"
)

/**
 * Knowledge model for Post-Harvest Processing methods from the World Atlas of Coffee.
 */
data class AtlasProcessingMethod(
    val name: String,
    val alternativeNames: List<String>,
    val description: String,
    val keySteps: List<String>,
    val flavorProfile: String,
    val waterUsage: String,
    val riskLevel: String
)

/**
 * Knowledge model for Coffee Origin Countries from the World Atlas of Coffee.
 */
data class AtlasOriginCountry(
    val country: String,
    val continent: String,
    val harvestSeason: String,
    val typicalAltitude: String,
    val commonVarieties: List<String>,
    val commonProcesses: List<String>,
    val flavorProfile: String,
    val overview: String,
    val regions: List<AtlasRegion>
)

data class AtlasRegion(
    val name: String,
    val altitude: String,
    val harvest: String,
    val cupCharacteristics: String = ""
)

/**
 * Knowledge model for Brewing & Dial-in Science from the World Atlas of Coffee.
 */
data class AtlasBrewGuide(
    val method: String,
    val brewRatio: String,
    val grindSize: String,
    val waterTemp: String,
    val brewTime: String,
    val keySteps: List<String>,
    val proTips: String
)
