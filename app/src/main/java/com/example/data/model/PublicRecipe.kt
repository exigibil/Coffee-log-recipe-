package com.example.data.model

data class PublicRecipe(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val coffeeName: String = "",
    val roaster: String = "",
    val origin: String = "",
    val process: String = "",
    val variety: String = "",
    val tastingNotes: String = "",
    val grinder: String = "",
    val grinderType: String = "Original",
    val grinderUpgrade: String = "",
    val machine: String = "",
    val dose: String = "",
    val yieldMl: String = "40",
    val time: String = "",
    val grindSetting: String = "",
    val roast: String = "Espresso",
    val notes: String = "",
    val isPublic: Boolean = true,
    val starCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
