package com.example.data.local

import androidx.sqlite.db.SupportSQLiteDatabase

internal object CoffeeDatabaseSchemaHelpers {

    private fun tableExists(db: SupportSQLiteDatabase, tableName: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? LIMIT 1", arrayOf(tableName)).use {
            it.moveToFirst()
        }

    private fun getTableColumns(db: SupportSQLiteDatabase, tableName: String): Set<String> {
        if (!tableExists(db, tableName)) return emptySet()
        val columns = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) if (nameIdx >= 0) columns.add(cursor.getString(nameIdx))
        }
        return columns
    }

    fun ensureColumn(db: SupportSQLiteDatabase, tableName: String, columnName: String, columnDef: String) {
        val cols = getTableColumns(db, tableName)
        if (cols.isNotEmpty() && columnName !in cols) {
            db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$columnName` $columnDef")
        }
    }

    fun ensureCustomRegionsTable(db: SupportSQLiteDatabase) {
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

    fun ensureRoastersTable(db: SupportSQLiteDatabase) {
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

    fun rebuildCoffeesAndRecipesToCurrentSchema(db: SupportSQLiteDatabase) {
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

    fun ensureCoffeeColumnDefaultsForLegacy(db: SupportSQLiteDatabase) {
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

    fun ensureCoffeeBeansTable(db: SupportSQLiteDatabase) {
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

    fun ensureEspressoShotHistoryTable(db: SupportSQLiteDatabase) {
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

    fun ensureGrinderLearningTable(db: SupportSQLiteDatabase) {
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

    fun ensureKnowledgeRoomTables(db: SupportSQLiteDatabase) {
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

    fun ensureUserGrindersTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `user_grinders` (
                `grinderKey` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `stepSize` REAL NOT NULL,
                `totalWheelSteps` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`grinderKey`)
            )
            """.trimIndent()
        )
    }

    fun migrate20To21(db: SupportSQLiteDatabase) {
        ensureUserGrindersTable(db)
        ensureColumn(db, "user_grinders", "linesBetweenWholeNumbers", "INTEGER NOT NULL DEFAULT 3")
        ensureColumn(db, "user_grinders", "minGrind", "REAL NOT NULL DEFAULT 0.0")
        ensureColumn(db, "user_grinders", "maxGrind", "REAL NOT NULL DEFAULT 30.0")
        ensureColumn(db, "user_grinders", "directionOverride", "TEXT NOT NULL DEFAULT ''")

        ensureGrinderLearningTable(db)
        ensureColumn(db, "grinder_learning", "linesBetweenWholeNumbers", "INTEGER NOT NULL DEFAULT 3")
        ensureColumn(db, "grinder_learning", "numbersPerTurn", "INTEGER NOT NULL DEFAULT 20")
        ensureColumn(db, "grinder_learning", "maxGrind", "REAL NOT NULL DEFAULT 30.0")
        ensureColumn(db, "grinder_learning", "directionOverride", "TEXT NOT NULL DEFAULT ''")

        db.execSQL(
            """
            INSERT OR IGNORE INTO `user_grinders` (
                `grinderKey`, `name`, `stepSize`, `totalWheelSteps`, `updatedAt`,
                `linesBetweenWholeNumbers`, `minGrind`, `maxGrind`, `directionOverride`
            ) VALUES (
                'mignon specialita', 'Mignon Specialita', 0.25, 20, 0,
                3, 0.0, 30.0, ''
            )
            """.trimIndent()
        )
    }

    fun migrate21To22(db: SupportSQLiteDatabase) {
        ensureEspressoShotHistoryTable(db)
        ensureColumn(db, "espresso_shot_history", "coffeeVariety", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "espresso_shot_history", "coffeeProcess", "TEXT NOT NULL DEFAULT ''")
    }

    fun migrate22To23(db: SupportSQLiteDatabase) {
        ensureEspressoShotHistoryTable(db)
        ensureColumn(db, "espresso_shot_history", "waterTemp", "TEXT NOT NULL DEFAULT ''")
    }

    fun migrate23To24(db: SupportSQLiteDatabase) {
        ensureUserGrindersTable(db)
        ensureColumn(db, "user_grinders", "grinderType", "TEXT NOT NULL DEFAULT 'Original'")
        ensureColumn(db, "user_grinders", "grinderUpgrade", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "user_grinders", "zeroPointOffset", "REAL NOT NULL DEFAULT 0.0")

        ensureGrinderLearningTable(db)
        ensureColumn(db, "grinder_learning", "grinderType", "TEXT NOT NULL DEFAULT 'Original'")
        ensureColumn(db, "grinder_learning", "grinderUpgrade", "TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "grinder_learning", "zeroPointOffset", "REAL NOT NULL DEFAULT 0.0")
    }

    fun ensureBrewShotHistoryTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `brew_shot_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `brewNumber` INTEGER NOT NULL,
                `brewMethod` TEXT NOT NULL,
                `totalMs` INTEGER NOT NULL,
                `doseGrams` TEXT NOT NULL,
                `targetWaterMl` TEXT NOT NULL,
                `actualYieldMl` TEXT NOT NULL,
                `ratio` TEXT NOT NULL,
                `pourCount` INTEGER NOT NULL,
                `pourStagesJson` TEXT NOT NULL,
                `waterTemp` TEXT NOT NULL,
                `waterPpm` TEXT NOT NULL,
                `grinder` TEXT NOT NULL,
                `coffeeKey` TEXT NOT NULL,
                `coffeeName` TEXT NOT NULL,
                `coffeeOrigin` TEXT NOT NULL,
                `coffeeVariety` TEXT NOT NULL,
                `coffeeProcess` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    fun migrate24To25(db: SupportSQLiteDatabase) {
        ensureBrewShotHistoryTable(db)
    }

    fun ensureCoffeeProcessesTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `coffee_processes` (
                `processKey` TEXT NOT NULL,
                `canonicalName` TEXT NOT NULL,
                `isDefault` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`processKey`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_coffee_processes_canonicalName` ON `coffee_processes` (`canonicalName`)"
        )
    }

    fun seedDefaultCoffeeProcesses(db: SupportSQLiteDatabase) {
        ensureCoffeeProcessesTable(db)
        db.execSQL(
            """
            INSERT OR IGNORE INTO `coffee_processes` (`processKey`, `canonicalName`, `isDefault`, `createdAt`) VALUES
                ('anaerobic', 'Anaerobic', 1, 0),
                ('honey', 'Honey', 1, 1),
                ('natural', 'Natural', 1, 2),
                ('washed', 'Washed', 1, 3)
            """.trimIndent()
        )
    }

    fun migrate25To26(db: SupportSQLiteDatabase) {
        seedDefaultCoffeeProcesses(db)
    }

    fun migrate26To27(db: SupportSQLiteDatabase) {
        ensureBrewShotHistoryTable(db)
        ensureColumn(db, "brew_shot_history", "grindSize", "TEXT NOT NULL DEFAULT ''")
    }
}