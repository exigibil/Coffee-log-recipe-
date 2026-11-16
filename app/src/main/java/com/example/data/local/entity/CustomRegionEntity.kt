package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.Normalizer
import java.util.Locale

@Entity(
    tableName = "custom_regions",
    indices = [Index(value = ["countryCanonical", "regionCanonical"], unique = true)]
)
data class CustomRegionEntity(
    @PrimaryKey val id: String,
    val countryCanonical: String,
    val regionCanonical: String,
    val isCustom: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

fun buildCustomRegionId(countryCanonical: String, regionCanonical: String): String {
    fun slug(value: String): String {
        val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }
    return "${slug(countryCanonical)}__${slug(regionCanonical)}"
}
