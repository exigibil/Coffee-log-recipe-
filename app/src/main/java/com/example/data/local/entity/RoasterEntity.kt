package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Locale

@Entity(tableName = "roasters")
data class RoasterEntity(
    @PrimaryKey val name: String,
    val bgHex: String,
    val textHex: String,
    val chipHex: String,
    val orderIndex: Int = 0
)

fun List<RoasterEntity>.sortedUnlabeledFirst(): List<RoasterEntity> =
    sortedWith(
        compareBy<RoasterEntity>(
            { if (it.name.trim().equals("Unlabeled", ignoreCase = true)) 0 else 1 },
            { it.name.trim().lowercase(Locale.ROOT) },
            { it.name.trim() }
        )
    )

fun List<String>.sortedRoasterNamesUnlabeledFirst(): List<String> =
    sortedWith(
        compareBy<String>(
            { if (it.trim().equals("Unlabeled", ignoreCase = true)) 0 else 1 },
            { it.trim().lowercase(Locale.ROOT) },
            { it.trim() }
        )
    )
