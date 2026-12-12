package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.BrewShotHistoryDao
import com.example.data.local.dao.CoffeeBeanDao
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.CoffeeProcessDao
import com.example.data.local.dao.CustomRegionDao
import com.example.data.local.dao.EspressoShotHistoryDao
import com.example.data.local.dao.GrinderLearningDao
import com.example.data.local.dao.KnowledgeRoomDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.dao.UserGrinderDao
import com.example.data.local.entity.BrewShotHistoryEntity
import com.example.data.local.entity.CoffeeBean
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CoffeeProcessEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.EspressoShotHistoryEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.local.entity.UserTokenAccountEntity

@Database(
    entities = [
        CoffeeEntity::class,
        RecipeEntity::class,
        RoasterEntity::class,
        CustomRegionEntity::class,
        CoffeeProcessEntity::class,
        CoffeeBean::class,
        EspressoShotHistoryEntity::class,
        GrinderLearningEntity::class,
        KnowledgeRoomEntryEntity::class,
        UserTokenAccountEntity::class,
        UserGrinderEntity::class,
        BrewShotHistoryEntity::class
    ],
    version = 27,
    exportSchema = false
)
abstract class CoffeeDatabase : RoomDatabase() {
    abstract fun coffeeDao(): CoffeeDao
    abstract fun coffeeBeanDao(): CoffeeBeanDao
    abstract fun roasterDao(): RoasterDao
    abstract fun customRegionDao(): CustomRegionDao
    abstract fun coffeeProcessDao(): CoffeeProcessDao
    abstract fun espressoShotHistoryDao(): EspressoShotHistoryDao
    abstract fun brewShotHistoryDao(): BrewShotHistoryDao
    abstract fun grinderLearningDao(): GrinderLearningDao
    abstract fun knowledgeRoomDao(): KnowledgeRoomDao
    abstract fun userGrinderDao(): UserGrinderDao

    companion object {
        @Volatile
        private var INSTANCE: CoffeeDatabase? = null

        val MIGRATION_1_5: Migration get() = CoffeeDatabaseMigrations.MIGRATION_1_5
        val MIGRATION_2_5: Migration get() = CoffeeDatabaseMigrations.MIGRATION_2_5
        val MIGRATION_3_5: Migration get() = CoffeeDatabaseMigrations.MIGRATION_3_5
        val MIGRATION_4_5: Migration get() = CoffeeDatabaseMigrations.MIGRATION_4_5
        val MIGRATION_5_6: Migration get() = CoffeeDatabaseMigrations.MIGRATION_5_6
        val MIGRATION_6_7: Migration get() = CoffeeDatabaseMigrations.MIGRATION_6_7
        val MIGRATION_7_8: Migration get() = CoffeeDatabaseMigrations.MIGRATION_7_8
        val MIGRATION_8_9: Migration get() = CoffeeDatabaseMigrations.MIGRATION_8_9
        val MIGRATION_9_10: Migration get() = CoffeeDatabaseMigrations.MIGRATION_9_10
        val MIGRATION_10_11: Migration get() = CoffeeDatabaseMigrations.MIGRATION_10_11
        val MIGRATION_11_12: Migration get() = CoffeeDatabaseMigrations.MIGRATION_11_12
        val MIGRATION_12_13: Migration get() = CoffeeDatabaseMigrations.MIGRATION_12_13
        val MIGRATION_13_14: Migration get() = CoffeeDatabaseMigrations.MIGRATION_13_14
        val MIGRATION_14_15: Migration get() = CoffeeDatabaseMigrations.MIGRATION_14_15
        val MIGRATION_15_16: Migration get() = CoffeeDatabaseMigrations.MIGRATION_15_16
        val MIGRATION_16_17: Migration get() = CoffeeDatabaseMigrations.MIGRATION_16_17
        val MIGRATION_17_18: Migration get() = CoffeeDatabaseMigrations.MIGRATION_17_18
        val MIGRATION_18_19: Migration get() = CoffeeDatabaseMigrations.MIGRATION_18_19
        val MIGRATION_19_20: Migration get() = CoffeeDatabaseMigrations.MIGRATION_19_20
        val MIGRATION_20_21: Migration get() = CoffeeDatabaseMigrations.MIGRATION_20_21
        val MIGRATION_21_22: Migration get() = CoffeeDatabaseMigrations.MIGRATION_21_22
        val MIGRATION_22_23: Migration get() = CoffeeDatabaseMigrations.MIGRATION_22_23
        val MIGRATION_23_24: Migration get() = CoffeeDatabaseMigrations.MIGRATION_23_24
        val MIGRATION_24_25: Migration get() = CoffeeDatabaseMigrations.MIGRATION_24_25
        val MIGRATION_25_26: Migration get() = CoffeeDatabaseMigrations.MIGRATION_25_26
        val MIGRATION_26_27: Migration get() = CoffeeDatabaseMigrations.MIGRATION_26_27

        val ALL_MIGRATIONS: Array<Migration>
            get() = CoffeeDatabaseMigrations.ALL_MIGRATIONS

        fun seedDefaultProcessesCallback(): Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoffeeDatabaseSchemaHelpers.seedDefaultCoffeeProcesses(db)
            }
        }

        fun getDatabase(context: Context): CoffeeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CoffeeDatabase::class.java,
                    "coffee_log.db"
                ).addMigrations(*ALL_MIGRATIONS)
                    .addCallback(seedDefaultProcessesCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
