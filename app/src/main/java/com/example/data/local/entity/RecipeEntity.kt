package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recipes",
    foreignKeys = [
        ForeignKey(
            entity = CoffeeEntity::class,
            parentColumns = ["id"],
            childColumns = ["coffeeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["coffeeId"])]
)
data class RecipeEntity(
    @PrimaryKey val id: String,
    val coffeeId: String,
    val grinder: String,
    val grinderType: String = "Original", // "Original" | "Upgrade"
    val grinderUpgrade: String = "",
    val machine: String = "",
    val dose: String = "",
    val yieldMl: String = "",
    val time: String = "",
    val grindSetting: String = "",
    val waterTemp: String = "",
    val roast: String = "Espresso",
    val notes: String = "",
    val isPublic: Boolean = false,
    val orderIndex: Int = 0
)
