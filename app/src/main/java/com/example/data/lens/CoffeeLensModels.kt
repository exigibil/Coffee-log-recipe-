package com.example.data.lens

data class RecipeCandidate(
    val orderLabel: String,
    val fieldsOrder: List<BrewParamField>,
    val dose: String,
    val grind: String,
    val yieldMl: String,
    val time: String
)

enum class RuleMatchStatus {
    MATCHED,
    OUT_OF_RANGE,
    MISSING
}

data class ExtractionRuleCheckItem(
    val fieldKey: String,
    val ruleLabel: String,
    val detectedValue: String,
    val status: RuleMatchStatus
)

data class ExtractionRulesVerification(
    val items: List<ExtractionRuleCheckItem>,
    val matchedCount: Int,
    val ignoredCandidates: List<String>
)

data class ParsedLensResult(
    val rawText: String = "",
    val roaster: String = "",
    val name: String = "",
    val originCountry: String = "",
    val originZone: String = "",
    val farm: String = "",
    val altitude: String = "",
    val origin: String = "",
    val process: String = "",
    val variety: String = "",
    val notes: String = "",
    val dose: String = "",
    val yieldMl: String = "",
    val time: String = "",
    val grindSetting: String = "",
    val waterTemp: String = "",
    val passportUrl: String = "",
    val grinder: String = "",
    val grinderType: String = "Original",
    val grinderUpgrade: String = "",
    val machine: String = "",
    val roast: String = "",
    val roastLevel: String = "",
    val recipeNeedsCheck: Boolean = false,
    val recipeAppliedOrder: String = "",
    val recipeAlternatives: List<RecipeCandidate> = emptyList()
) {
    fun hasAnyDetectedData(): Boolean {
        return roaster.isNotBlank() ||
            name.isNotBlank() ||
            originCountry.isNotBlank() ||
            originZone.isNotBlank() ||
            farm.isNotBlank() ||
            altitude.isNotBlank() ||
            process.isNotBlank() ||
            variety.isNotBlank() ||
            notes.isNotBlank() ||
            roast.isNotBlank() ||
            roastLevel.isNotBlank() ||
            dose.isNotBlank() ||
            yieldMl.isNotBlank() ||
            time.isNotBlank() ||
            grindSetting.isNotBlank() ||
            waterTemp.isNotBlank() ||
            passportUrl.isNotBlank()
    }
}

internal data class ExtractedRecipe(
    val dose: String = "",
    val grind: String = "",
    val yield: String = "",
    val time: String = "",
    val needsCheck: Boolean = false,
    val appliedOrder: String = "",
    val alternatives: List<RecipeCandidate> = emptyList()
)

internal data class OriginDetectionResult(
    val country: String,
    val region: String,
    val translatedOriginFallback: String
)
