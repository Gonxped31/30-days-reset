package com.thirtydayreset.core.data

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.File
import java.security.SecureRandom
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Encryption and wipe behaviour against real files and the Android Keystore. Needs a device or emulator. */
class EncryptionAndWipeTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun randomPassphrase() = ByteArray(32).also(SecureRandom()::nextBytes)

    @Test
    fun fileIsNotPlainSqliteAndCannotBeOpenedWithAnotherPassphrase() {
        val name = "enc-${System.nanoTime()}.db"
        try {
            val right = randomPassphrase()
            val wrong = randomPassphrase()

            // The factory clears the array it is given, so each open gets its own copy.
            val db = ResetDatabase.build(context, name, right.copyOf())
            runBlocking { RoomBlockedAppRepository(db.blockedAppDao(), java.time.Clock.systemUTC()).add("com.example.a", "A") }
            db.close()

            val header = File(context.getDatabasePath(name).path).inputStream().use { it.readNBytes(16) }
            assertFalse(header.decodeToString().startsWith("SQLite format 3"), "database must not be plain SQLite")

            val bad = ResetDatabase.build(context, name, wrong)
            assertFailsWith<Exception> { bad.openHelper.writableDatabase }
            runCatching { bad.close() }

            val good = ResetDatabase.build(context, name, right.copyOf())
            try {
                val rows =
                    runBlocking {
                        good.openHelper.writableDatabase.query("SELECT COUNT(*) FROM blocked_app").use {
                            it.moveToFirst()
                            it.getInt(0)
                        }
                    }
                assertEquals(1, rows)
            } finally {
                good.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun passphraseIsStableAcrossCalls() {
        try {
            val first = DatabasePassphrase(context).getOrCreate()
            val second = DatabasePassphrase(context).getOrCreate()
            assertEquals(32, first.size)
            assertTrue(first.contentEquals(second))
        } finally {
            DatabasePassphrase(context).delete()
        }
    }

    @Test
    fun wipeAllRemovesDatabaseFilesPassphraseAndKey() {
        val data = ResetData.create(context)
        runBlocking { data.reset.startPlan(LocalDate.of(2026, 12, 1), 15) }
        val dbFile = context.getDatabasePath(ResetDatabase.FILE_NAME)
        assertTrue(dbFile.exists(), "database file should exist after use")
        assertTrue(DatabasePassphrase(context).isStored(), "passphrase should be stored after use")

        LocalDataWiper.wipeAll(context)

        assertFalse(dbFile.exists())
        for (suffix in listOf("-journal", "-wal", "-shm")) {
            assertFalse(File(dbFile.path + suffix).exists(), "leftover $suffix file")
        }
        assertFalse(File(context.noBackupFilesDir, "db.passphrase.enc").exists())
        assertFalse(DatabasePassphrase(context).isStored())

        // A fresh holder starts empty with a new key.
        val fresh = ResetData.create(context)
        try {
            assertEquals(null, runBlocking { fresh.reset.getPlan() })
            assertNotNull(DatabasePassphrase(context).getOrCreate())
        } finally {
            LocalDataWiper.wipeAll(context)
        }
    }
}
