package com.harrycodess.pills.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 1 -> 2: dose, stock, packSize and dose_logs.amount become REAL so halves and decimals work.
 *
 * SQLite can't change a column's type, so both tables are rebuilt. The dose logs are copied to a
 * plain backup table first, so they survive even if foreign keys were enforced while
 * `medications` is dropped.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE `dose_logs_backup` AS SELECT `id`, `medId`, `slotAt`, `takenAt`, `amount` FROM `dose_logs`")
        db.execSQL("DROP TABLE `dose_logs`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `medications_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                "`form` TEXT NOT NULL, `strength` TEXT NOT NULL, `dose` REAL NOT NULL, `frequency` TEXT NOT NULL, " +
                "`daysMask` INTEGER NOT NULL, `times` TEXT NOT NULL, `meal` TEXT NOT NULL, `stock` REAL NOT NULL, " +
                "`packSize` REAL NOT NULL, `refillReminder` INTEGER NOT NULL, `lowThreshold` INTEGER NOT NULL, " +
                "`lowStockNotified` INTEGER NOT NULL, `colorIndex` INTEGER NOT NULL, `notes` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
        val medColumns = "`id`, `name`, `kind`, `form`, `strength`, `dose`, `frequency`, `daysMask`, `times`, " +
            "`meal`, `stock`, `packSize`, `refillReminder`, `lowThreshold`, `lowStockNotified`, `colorIndex`, " +
            "`notes`, `createdAt`"
        db.execSQL(
            "INSERT INTO `medications_new` ($medColumns) SELECT `id`, `name`, `kind`, `form`, `strength`, " +
                "CAST(`dose` AS REAL), `frequency`, `daysMask`, `times`, `meal`, CAST(`stock` AS REAL), " +
                "CAST(`packSize` AS REAL), `refillReminder`, `lowThreshold`, `lowStockNotified`, `colorIndex`, " +
                "`notes`, `createdAt` FROM `medications`"
        )
        db.execSQL("DROP TABLE `medications`")
        db.execSQL("ALTER TABLE `medications_new` RENAME TO `medications`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dose_logs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `medId` INTEGER NOT NULL, " +
                "`slotAt` INTEGER NOT NULL, `takenAt` INTEGER NOT NULL, `amount` REAL NOT NULL, " +
                "FOREIGN KEY(`medId`) REFERENCES `medications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "INSERT INTO `dose_logs` (`id`, `medId`, `slotAt`, `takenAt`, `amount`) " +
                "SELECT `id`, `medId`, `slotAt`, `takenAt`, CAST(`amount` AS REAL) FROM `dose_logs_backup` " +
                "WHERE `medId` IN (SELECT `id` FROM `medications`)"
        )
        db.execSQL("DROP TABLE `dose_logs_backup`")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_dose_logs_medId_slotAt` ON `dose_logs` (`medId`, `slotAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_dose_logs_slotAt` ON `dose_logs` (`slotAt`)")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
