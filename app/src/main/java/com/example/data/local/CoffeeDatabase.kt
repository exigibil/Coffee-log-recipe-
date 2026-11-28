package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.CoffeeBeanDao
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.CustomRegionDao
import com.example.data.local.dao.EspressoShotHistoryDao
import com.example.data.local.dao.GrinderLearningDao
import com.example.data.local.dao.KnowledgeRoomDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.CoffeeBean
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.EspressoShotHistoryEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.UserTokenAccountEntity

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CoffeeEntity::class,
        RecipeEntity::class,
        RoasterEntity::class,
        CustomRegionEntity::class,
        CoffeeBean::class,
        EspressoShotHistoryEntity::class,
        GrinderLearningEntity::class,
        KnowledgeRoomEntryEntity::class,
        UserTokenAccountEntity::class
    ],
    version = 18,
    exportSchema = false
)
abstract class CoffeeDatabase : RoomDatabase() {
    abstract fun coffeeDao(): CoffeeDao
    abstract fun coffeeBeanDao(): CoffeeBeanDao
    abstract fun roasterDao(): RoasterDao
    abstract fun customRegionDao(): CustomRegionDao
    abstract fun espressoShotHistoryDao(): EspressoShotHistoryDao
    abstract fun grinderLearningDao(): GrinderLearningDao
    abstract fun knowledgeRoomDao(): KnowledgeRoomDao

    companion object {
        @Volatile
        private var INSTANCE: CoffeeDatabase? = null

        private fun tableExists(db: SupportSQLiteDatabase, tableName: String): Boolean {
            db.query(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? LIMIT 1",
                arrayOf(tableName)
            ).use { cursor ->
                return cursor.moveToFirst()
            }
        }

        private fun getTableColumns(db: SupportSQLiteDatabase, tableName: String): Set<String> {
            if (!tableExists(db, tableName)) return emptySet()
            val columns = mutableSetOf<String>()
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0) {
                        columns.add(cursor.getString(nameIdx))
                    }
                }
            }
            return columns
        }

        private fun ensureColumn(
            db: SupportSQLiteDatabase,
            tableName: String,
            columnName: String,
            columnDef: String
        ) {
            val cols = getTableColumns(db, tableName)
            if (cols.isNotEmpty() && columnName !in cols) {
                db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$columnName` $columnDef")
            }
        }

        private fun ensureCustomRegionsTable(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `custom_regions` (
                    `id` TEXT NOT NULL,
                    `countryCanonical` TEXT NOT NULL,
                    `regionCanonical` TEXT NOT NULL,
                    `isCustom` INTEGER NOT NULL DEFAULT 1,
                    `createdAt` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
        }

        private fun ensureRoastersTable(db: SupportSQLiteDatabase) {
            if (!tableExists(db, "roasters")) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `roasters` (
                        `name` TEXT NOT NULL,
                        `bgHex` TEXT NOT NULL,
                        `textHex` TEXT NOT NULL,
                        `chipHex` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
            } else {
                ensureColumn(db, "roasters", "bgHex", "TEXT NOT NULL DEFAULT '#261E1A'")
                ensureColumn(db, "roasters", "textHex", "TEXT NOT NULL DEFAULT '#F7F2EE'")
                ensureColumn(db, "roasters", "chipHex", "TEXT NOT NULL DEFAULT '#362E28'")
                ensureColumn(db, "roasters", "orderIndex", "INTEGER NOT NULL DEFAULT 0")
            }
        }

        private fun rebuildCoffeesAndRecipesToCurrentSchema(db: SupportSQLiteDatabase) {
            ensureRoastersTable(db)
            ensureCustomRegionsTable(db)

            val coffeeCols = getTableColumns(db, "coffees")
            val recipeCols = getTableColumns(db, "recipes")

            fun coffeeSelectExpr(col: String, fallbackSql: String): String =
                if (col in coffeeCols) "COALESCE(`$col`, $fallbackSql)" else fallbackSql

            fun recipeSelectExpr(col: String, fallbackSql: String): String =
                if (col in recipeCols) "COALESCE(`$col`, $fallbackSql)" else fallbackSql

            db.execSQL("DROP TABLE IF EXISTS `coffees_new`")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `coffees_new` (
                    `id` TEXT NOT NULL,
                    `roaster` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `originCountry` TEXT NOT NULL,
                    `originZone` TEXT NOT NULL,
                    `farm` TEXT NOT NULL,
                    `altitude` TEXT NOT NULL,
                    `origin` TEXT NOT NULL,
                    `process` TEXT NOT NULL,
                    `variety` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `digitalPassportUrl` TEXT NOT NULL,
                    `roastLevel` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            if (coffeeCols.isNotEmpty() && "id" in coffeeCols) {
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `coffees_new` (
                        `id`, `roaster`, `name`, `originCountry`, `originZone`, `farm`, `altitude`,
                        `origin`, `process`, `variety`, `notes`, `digitalPassportUrl`, `roastLevel`,
                        `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`,
                        ${coffeeSelectExpr("roaster", "''")},
                        ${coffeeSelectExpr("name", "''")},
                        ${coffeeSelectExpr("originCountry", "''")},
                        ${coffeeSelectExpr("originZone", "''")},
                        ${coffeeSelectExpr("farm", "''")},
                        ${coffeeSelectExpr("altitude", "''")},
                        ${coffeeSelectExpr("origin", "''")},
                        ${coffeeSelectExpr("process", "''")},
                        ${coffeeSelectExpr("variety", "''")},
                        ${coffeeSelectExpr("notes", "''")},
                        ${coffeeSelectExpr("digitalPassportUrl", "''")},
                        ${coffeeSelectExpr("roastLevel", "''")},
                        ${coffeeSelectExpr("createdAt", "0")},
                        ${coffeeSelectExpr("updatedAt", "0")}
                    FROM `coffees`
                    WHERE `id` IS NOT NULL
                    """.trimIndent()
                )
            }

            db.execSQL("DROP TABLE IF EXISTS `recipes_backup`")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `recipes_backup` (
                    `id` TEXT NOT NULL,
                    `coffeeId` TEXT NOT NULL,
                    `grinder` TEXT NOT NULL,
                    `grinderType` TEXT NOT NULL,
                    `grinderUpgrade` TEXT NOT NULL,
                    `machine` TEXT NOT NULL,
                    `dose` TEXT NOT NULL,
                    `yieldMl` TEXT NOT NULL,
                    `time` TEXT NOT NULL,
                    `grindSetting` TEXT NOT NULL,
                    `waterTemp` TEXT NOT NULL,
                    `roast` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `isPublic` INTEGER NOT NULL,
                    `orderIndex` INTEGER NOT NULL,
                    `recipeType` TEXT NOT NULL,
                    `brewMethod` TEXT NOT NULL,
                    `targetWaterMl` TEXT NOT NULL,
                    `pourStagesJson` TEXT NOT NULL,
                    `waterPpm` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            if (recipeCols.isNotEmpty() && "id" in recipeCols && "coffeeId" in recipeCols) {
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `recipes_backup` (
                        `id`, `coffeeId`, `grinder`, `grinderType`, `grinderUpgrade`, `machine`,
                        `dose`, `yieldMl`, `time`, `grindSetting`, `waterTemp`, `roast`, `notes`,
                        `isPublic`, `orderIndex`, `recipeType`, `brewMethod`, `targetWaterMl`, `pourStagesJson`, `waterPpm`
                    )
                    SELECT
                        `id`,
                        `coffeeId`,
                        ${recipeSelectExpr("grinder", "''")},
                        ${recipeSelectExpr("grinderType", "'Original'")},
                        ${recipeSelectExpr("grinderUpgrade", "''")},
                        ${recipeSelectExpr("machine", "''")},
                        ${recipeSelectExpr("dose", "''")},
                        ${recipeSelectExpr("yieldMl", "''")},
                        ${recipeSelectExpr("time", "''")},
                        ${recipeSelectExpr("grindSetting", "''")},
                        ${recipeSelectExpr("waterTemp", "''")},
                        ${recipeSelectExpr("roast", "''")},
                        ${recipeSelectExpr("notes", "''")},
                        ${recipeSelectExpr("isPublic", "0")},
                        ${recipeSelectExpr("orderIndex", "0")},
                        ${recipeSelectExpr("recipeType", "'ESPRESSO'")},
                        ${recipeSelectExpr("brewMethod", "''")},
                        ${recipeSelectExpr("targetWaterMl", "''")},
                        ${recipeSelectExpr("pourStagesJson", "''")},
                        ${recipeSelectExpr("waterPpm", "''")}
                    FROM `recipes`
                    WHERE `id` IS NOT NULL AND `coffeeId` IN (SELECT `id` FROM `coffees_new`)
                    """.trimIndent()
                )
            }

            db.execSQL("DROP TABLE IF EXISTS `recipes`")
            db.execSQL("DROP TABLE IF EXISTS `coffees`")
            db.execSQL("ALTER TABLE `coffees_new` RENAME TO `coffees`")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `recipes` (
                    `id` TEXT NOT NULL,
                    `coffeeId` TEXT NOT NULL,
                    `grinder` TEXT NOT NULL,
                    `grinderType` TEXT NOT NULL,
                    `grinderUpgrade` TEXT NOT NULL,
                    `machine` TEXT NOT NULL,
                    `dose` TEXT NOT NULL,
                    `yieldMl` TEXT NOT NULL,
                    `time` TEXT NOT NULL,
                    `grindSetting` TEXT NOT NULL,
                    `waterTemp` TEXT NOT NULL,
                    `roast` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `isPublic` INTEGER NOT NULL,
                    `orderIndex` INTEGER NOT NULL,
                    `recipeType` TEXT NOT NULL,
                    `brewMethod` TEXT NOT NULL,
                    `targetWaterMl` TEXT NOT NULL,
                    `pourStagesJson` TEXT NOT NULL,
                    `waterPpm` TEXT NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
            db.execSQL("INSERT INTO `recipes` SELECT `id`, `coffeeId`, `grinder`, `grinderType`, `grinderUpgrade`, `machine`, `dose`, `yieldMl`, `time`, `grindSetting`, `waterTemp`, `roast`, `notes`, `isPublic`, `orderIndex`, `recipeType`, `brewMethod`, `targetWaterMl`, `pourStagesJson`, `waterPpm` FROM `recipes_backup`")
            db.execSQL("DROP TABLE IF EXISTS `recipes_backup`")
        }

        private fun ensureCoffeeColumnDefaultsForLegacy(db: SupportSQLiteDatabase) {
            ensureColumn(db, "coffees", "originCountry", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "originZone", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "farm", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "altitude", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "origin", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "process", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "variety", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "notes", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "digitalPassportUrl", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "roastLevel", "TEXT NOT NULL DEFAULT ''")
            ensureColumn(db, "coffees", "createdAt", "INTEGER NOT NULL DEFAULT 0")
            ensureColumn(db, "coffees", "updatedAt", "INTEGER NOT NULL DEFAULT 0")
            ensureRoastersTable(db)
        }

        val MIGRATION_1_5 = object : Migration(1, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureCoffeeColumnDefaultsForLegacy(db)
        }
        val MIGRATION_2_5 = object : Migration(2, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureCoffeeColumnDefaultsForLegacy(db)
        }
        val MIGRATION_3_5 = object : Migration(3, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureCoffeeColumnDefaultsForLegacy(db)
        }
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = ensureCoffeeColumnDefaultsForLegacy(db)
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "coffees", "altitude", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "recipes", "waterTemp", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "coffees", "digitalPassportUrl", "TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "coffees", "roastLevel", "TEXT NOT NULL DEFAULT ''")
                ensureColumn(db, "coffees", "roastDate", "TEXT NOT NULL DEFAULT ''")
                ensureCustomRegionsTable(db)
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildCoffeesAndRecipesToCurrentSchema(db)
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildCoffeesAndRecipesToCurrentSchema(db)
            }
        }

        private fun ensureCoffeeBeansTable(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `coffee_beans` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `roaster` TEXT NOT NULL,
                    `roastLevel` TEXT NOT NULL,
                    `origin` TEXT NOT NULL,
                    `processingMethod` TEXT NOT NULL,
                    `variety` TEXT NOT NULL,
                    `altitude` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `coffeeId` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildCoffeesAndRecipesToCurrentSchema(db)
            }
        }

        private fun ensureEspressoShotHistoryTable(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `espresso_shot_history` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `shotNumber` INTEGER NOT NULL,
                    `totalMs` INTEGER NOT NULL,
                    `firstDripMs` INTEGER,
                    `doseGrams` TEXT NOT NULL,
                    `targetYieldGrams` TEXT NOT NULL,
                    `actualYieldGrams` TEXT NOT NULL,
                    `grindSize` TEXT NOT NULL,
                    `ratio` TEXT NOT NULL,
                    `targetTimeSec` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCoffeeBeansTable(db)
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureEspressoShotHistoryTable(db)
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "recipes", "waterPpm", "TEXT NOT NULL DEFAULT ''")
                ensureColumn(db, "espresso_shot_history", "waterPpm", "TEXT NOT NULL DEFAULT ''")
            }
        }

        private fun ensureGrinderLearningTable(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `grinder_learning` (
                    `grinderKey` TEXT NOT NULL,
                    `grinderName` TEXT NOT NULL,
                    `secondsPerGrindUnit` REAL,
                    `sampleCount` INTEGER NOT NULL,
                    `grindStep` REAL NOT NULL,
                    `minGrind` REAL NOT NULL,
                    `lastUpdated` INTEGER NOT NULL,
                    `baseSecondsPerGrindUnit` REAL,
                    `baseSampleCount` INTEGER NOT NULL,
                    `activeSessionKey` TEXT NOT NULL,
                    `activeSessionLastTimestamp` INTEGER NOT NULL,
                    PRIMARY KEY(`grinderKey`)
                )
                """.trimIndent()
            )
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "espresso_shot_history", "grinder", "TEXT NOT NULL DEFAULT ''")
                ensureColumn(db, "espresso_shot_history", "coffeeKey", "TEXT NOT NULL DEFAULT ''")
                ensureColumn(db, "espresso_shot_history", "coffeeName", "TEXT NOT NULL DEFAULT ''")
                ensureGrinderLearningTable(db)
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureColumn(db, "espresso_shot_history", "coffeeOrigin", "TEXT NOT NULL DEFAULT ''")
            }
        }

        private fun ensureKnowledgeRoomTables(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (
                    `id` TEXT NOT NULL,
                    `userEmail` TEXT NOT NULL,
                    `entryKey` TEXT NOT NULL,
                    `sourceType` TEXT NOT NULL,
                    `skillCategory` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `content` TEXT NOT NULL,
                    `tags` TEXT NOT NULL DEFAULT '',
                    `updatedAt` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `user_token_accounts` (
                    `userEmail` TEXT NOT NULL,
                    `userUid` TEXT NOT NULL DEFAULT '',
                    `displayName` TEXT NOT NULL DEFAULT '',
                    `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000,
                    `todayDateKey` TEXT NOT NULL DEFAULT '',
                    `todayPromptTokens` INTEGER NOT NULL DEFAULT 0,
                    `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0,
                    `todayTotalTokens` INTEGER NOT NULL DEFAULT 0,
                    `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0,
                    `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0,
                    `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0,
                    `requestsToday` INTEGER NOT NULL DEFAULT 0,
                    `lifetimeRequests` INTEGER NOT NULL DEFAULT 0,
                    `lastScanAt` INTEGER NOT NULL DEFAULT 0,
                    `updatedAt` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`userEmail`)
                )
                """.trimIndent()
            )
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureKnowledgeRoomTables(db)
            }
        }

        val ALL_MIGRATIONS: Array<Migration>
            get() = arrayOf(
                MIGRATION_1_5, MIGRATION_2_5, MIGRATION_3_5, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
                MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
                MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
                MIGRATION_17_18
            )

        fun getDatabase(context: Context): CoffeeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CoffeeDatabase::class.java,
                    "coffee_log.db"
                ).addMigrations(*ALL_MIGRATIONS).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
