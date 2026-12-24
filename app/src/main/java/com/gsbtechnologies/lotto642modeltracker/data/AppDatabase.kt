package com.gsbtechnologies.lotto642modeltracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities=[DrawEntity::class,BaselineFrequencyEntity::class,ModelRunEntity::class,TicketEntity::class,MatchEntity::class],
    version=3,
    exportSchema=true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lottoDao(): LottoDao
    companion object {
        const val BASELINE_CUTOFF_MIGRATION_SQL = "ALTER TABLE baseline_frequency ADD COLUMN cutoffDate TEXT NOT NULL DEFAULT '2026-09-10'"
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) { db.execSQL(BASELINE_CUTOFF_MIGRATION_SQL) }
        }
        const val DRAW_JACKPOT_MIGRATION_SQL = "ALTER TABLE draws ADD COLUMN jackpotCentavos INTEGER"
        const val DRAW_WINNERS_MIGRATION_SQL = "ALTER TABLE draws ADD COLUMN jackpotWinners INTEGER"
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(DRAW_JACKPOT_MIGRATION_SQL)
                db.execSQL(DRAW_WINNERS_MIGRATION_SQL)
            }
        }
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "lotto642.db")
                // Never add fallbackToDestructiveMigration() in production: prospective records must survive updates.
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { INSTANCE = it }
        }
    }
}
