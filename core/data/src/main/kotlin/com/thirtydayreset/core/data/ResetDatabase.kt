package com.thirtydayreset.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** The encrypted on-device database. Everything personal lives here and never leaves the phone. */
@Database(
    entities = [
        ResetPlanEntity::class,
        EndRequestEntity::class,
        BlockedAppEntity::class,
        PairedKeyEntity::class,
        LetterEntity::class,
        CheckInEntity::class,
        UnlockEventEntity::class,
        EmergencyRequestEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
internal abstract class ResetDatabase : RoomDatabase() {
    abstract fun resetPlanDao(): ResetPlanDao

    abstract fun blockedAppDao(): BlockedAppDao

    abstract fun pairedKeyDao(): PairedKeyDao

    abstract fun letterDao(): LetterDao

    abstract fun checkInDao(): CheckInDao

    abstract fun unlockDao(): UnlockDao

    internal companion object {
        const val FILE_NAME = "reset.db"

        /** Version 1 allowed one letter per kind; a second reset needs its own. */
        private val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("DROP INDEX `index_letter_kind`")
            }

        /** The database opened through [open], so the wiper can close it before deleting files. */
        @Volatile
        var openInstance: ResetDatabase? = null

        /** Opens the production database with the Keystore-wrapped passphrase. */
        fun open(context: Context): ResetDatabase {
            val app = context.applicationContext
            val db = build(app, FILE_NAME, DatabasePassphrase(app).getOrCreate())
            openInstance = db
            return db
        }

        /** Builds a database file named [name] encrypted with [passphrase] (the factory wipes the array after use). */
        fun build(
            context: Context,
            name: String,
            passphrase: ByteArray,
        ): ResetDatabase {
            System.loadLibrary("sqlcipher")
            return Room
                .databaseBuilder(context.applicationContext, ResetDatabase::class.java, name)
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
