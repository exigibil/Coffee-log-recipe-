package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.CoffeeKnowledgeDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CoffeeKnowledgeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CoffeeEntity::class, RecipeEntity::class, RoasterEntity::class, CoffeeKnowledgeEntity::class],
    version = 8,
    exportSchema = false
)
abstract class CoffeeDatabase : RoomDatabase() {
    abstract fun coffeeDao(): CoffeeDao
    abstract fun roasterDao(): RoasterDao
    abstract fun coffeeKnowledgeDao(): CoffeeKnowledgeDao

    companion object {
        @Volatile
        private var INSTANCE: CoffeeDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE coffees ADD COLUMN altitude TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN waterTemp TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS coffee_knowledge (
                        id TEXT NOT NULL PRIMARY KEY,
                        category TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL DEFAULT '',
                        details TEXT NOT NULL DEFAULT '',
                        cupProfile TEXT NOT NULL DEFAULT '',
                        country TEXT NOT NULL DEFAULT '',
                        region TEXT NOT NULL DEFAULT '',
                        altitude TEXT NOT NULL DEFAULT '',
                        harvestSeason TEXT NOT NULL DEFAULT '',
                        lineage TEXT NOT NULL DEFAULT '',
                        isFavorite INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
            }
        }

        fun getDatabase(context: Context): CoffeeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CoffeeDatabase::class.java,
                    "coffee_log.db"
                ).addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
