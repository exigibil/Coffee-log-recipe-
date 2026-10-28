package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity

@Database(
    entities = [CoffeeEntity::class, RecipeEntity::class, RoasterEntity::class],
    version = 4,
    exportSchema = false
)
abstract class CoffeeDatabase : RoomDatabase() {
    abstract fun coffeeDao(): CoffeeDao
    abstract fun roasterDao(): RoasterDao

    companion object {
        @Volatile
        private var INSTANCE: CoffeeDatabase? = null

        fun getDatabase(context: Context): CoffeeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CoffeeDatabase::class.java,
                    "coffee_log.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
