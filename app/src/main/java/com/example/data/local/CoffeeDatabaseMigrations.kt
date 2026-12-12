package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal object CoffeeDatabaseMigrations {
    val MIGRATION_1_5 = object : Migration(1, 5) {
        override fun migrate(db: SupportSQLiteDatabase) =
            CoffeeDatabaseSchemaHelpers.ensureCoffeeColumnDefaultsForLegacy(db)
    }
    val MIGRATION_2_5 = object : Migration(2, 5) {
        override fun migrate(db: SupportSQLiteDatabase) =
            CoffeeDatabaseSchemaHelpers.ensureCoffeeColumnDefaultsForLegacy(db)
    }
    val MIGRATION_3_5 = object : Migration(3, 5) {
        override fun migrate(db: SupportSQLiteDatabase) =
            CoffeeDatabaseSchemaHelpers.ensureCoffeeColumnDefaultsForLegacy(db)
    }
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) =
            CoffeeDatabaseSchemaHelpers.ensureCoffeeColumnDefaultsForLegacy(db)
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "coffees", "altitude", "TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "recipes", "waterTemp", "TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "coffees", "digitalPassportUrl", "TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "coffees", "roastLevel", "TEXT NOT NULL DEFAULT ''")
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "coffees", "roastDate", "TEXT NOT NULL DEFAULT ''")
            CoffeeDatabaseSchemaHelpers.ensureCustomRegionsTable(db)
        }
    }

    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.rebuildCoffeesAndRecipesToCurrentSchema(db)
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.rebuildCoffeesAndRecipesToCurrentSchema(db)
        }
    }

    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.rebuildCoffeesAndRecipesToCurrentSchema(db)
        }
    }

    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureCoffeeBeansTable(db)
        }
    }

    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureEspressoShotHistoryTable(db)
        }
    }

    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "recipes", "waterPpm", "TEXT NOT NULL DEFAULT ''")
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "espresso_shot_history", "waterPpm", "TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "espresso_shot_history", "grinder", "TEXT NOT NULL DEFAULT ''")
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "espresso_shot_history", "coffeeKey", "TEXT NOT NULL DEFAULT ''")
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "espresso_shot_history", "coffeeName", "TEXT NOT NULL DEFAULT ''")
            CoffeeDatabaseSchemaHelpers.ensureGrinderLearningTable(db)
        }
    }

    val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(db, "espresso_shot_history", "coffeeOrigin", "TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureKnowledgeRoomTables(db)
        }
    }

    val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureColumn(
                db,
                "espresso_shot_history",
                "excludedFromLearning",
                "INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.ensureUserGrindersTable(db)
        }
    }

    val MIGRATION_20_21 = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate20To21(db)
        }
    }

    val MIGRATION_21_22 = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate21To22(db)
        }
    }

    val MIGRATION_22_23 = object : Migration(22, 23) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate22To23(db)
        }
    }

    val MIGRATION_23_24 = object : Migration(23, 24) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate23To24(db)
        }
    }

    val MIGRATION_24_25 = object : Migration(24, 25) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate24To25(db)
        }
    }

    val MIGRATION_25_26 = object : Migration(25, 26) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate25To26(db)
        }
    }

    val MIGRATION_26_27 = object : Migration(26, 27) {
        override fun migrate(db: SupportSQLiteDatabase) {
            CoffeeDatabaseSchemaHelpers.migrate26To27(db)
        }
    }

    val ALL_MIGRATIONS: Array<Migration>
        get() = arrayOf(
            MIGRATION_1_5, MIGRATION_2_5, MIGRATION_3_5, MIGRATION_4_5,
            MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
            MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
            MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
            MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
            MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25,
            MIGRATION_25_26, MIGRATION_26_27
        )
}

