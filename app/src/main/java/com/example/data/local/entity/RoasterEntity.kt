package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "roasters")
data class RoasterEntity(
    @PrimaryKey val name: String,
    val bgHex: String,
    val textHex: String,
    val chipHex: String,
    val orderIndex: Int = 0
)
