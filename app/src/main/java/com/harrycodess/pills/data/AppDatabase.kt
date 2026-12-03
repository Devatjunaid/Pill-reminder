package com.harrycodess.pills.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Schema history is exported to app/schemas (commit it). Every version bump needs a migration in
 * Migrations.kt; without one, existing users' app would crash on update.
 */
@Database(entities = [Medication::class, DoseLog::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medications(): MedicationDao
    abstract fun doseLogs(): DoseLogDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "pills.db")
                .addMigrations(*ALL_MIGRATIONS)
                .build()
    }
}
