package com.example.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity

data class CoffeeWithRecipes(
    @Embedded val coffee: CoffeeEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "coffeeId"
    )
    val recipes: List<RecipeEntity>
)
