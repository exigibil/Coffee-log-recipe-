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

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CoffeeEntity::class, RecipeEntity::class, RoasterEntity::class],
    version = 6,
    exportSchema = false
)
abstract class CoffeeDatabase : RoomDatabase() {
    abstract fun coffeeDao(): CoffeeDao
    abstract fun roasterDao(): RoasterDao

    companion object {
        @Volatile
        private var INSTANCE: CoffeeDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE coffees ADD COLUMN altitude TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): CoffeeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CoffeeDatabase::class.java,
                    "coffee_log.db"
                ).addMigrations(MIGRATION_5_6)
                .fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
