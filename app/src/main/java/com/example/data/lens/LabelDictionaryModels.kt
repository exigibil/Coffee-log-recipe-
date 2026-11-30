package com.example.data.lens

enum class CanonicalField {
    NAME,
    ROASTER,
    ORIGIN,
    COUNTRY,
    REGION,
    ALTITUDE,
    PRODUCER,
    FARM,
    PROCESS,
    VARIETY,
    NOTES,
    ROAST_PROFILE,
    ROAST_LEVEL,
    ROAST_DATE,
    DOSE,
    YIELD,
    TIME,
    GRIND,
    WATER_TEMP,
    RECIPE
}

data class OcrLineBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val angle: Float = 0f
) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class OcrScanPage(
    val text: String,
    val lines: List<OcrLineBox> = emptyList(),
    val barcodeUrl: String = "",
    val width: Int = 0,
    val height: Int = 0
)

data class LanguagePack(
    val code: String,
    val name: String,
    val headers: Map<CanonicalField, List<String>>,
    val processTranslations: Map<String, String> = emptyMap(),
    val roastTranslations: Map<String, String> = emptyMap(),
    val flavorTranslations: Map<String, String> = emptyMap(),
    val varietyTranslations: Map<String, String> = emptyMap(),
    val recipeUnits: Map<String, String> = emptyMap()
)
