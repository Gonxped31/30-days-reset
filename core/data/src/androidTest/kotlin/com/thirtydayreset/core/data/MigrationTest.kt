package com.thirtydayreset.core.data

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import kotlin.test.assertEquals

/** Needs a device or emulator: SQLCipher is native. */
class MigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun version1LetterSurvivesAndASecondOneFits() =
        runBlocking {
            val name = "migration-${System.nanoTime()}.db"
            val passphrase = ByteArray(32) { 7 }
            val date = LocalDate.of(2027, 1, 31)

            // The factory clears the array it is given, so each open gets its own copy.
            fun open() = ResetDatabase.build(context, name, passphrase.copyOf())

            try {
                val old = open()
                RoomLetterRepository(old.letterDao(), Clock.systemUTC()).save(LetterKind.DAY1, "first", date, listOf("line"))
                // Version 2 differs from version 1 only by this index, so adding it back rebuilds version 1.
                old.openHelper.writableDatabase.execSQL("CREATE UNIQUE INDEX `index_letter_kind` ON `letter` (`kind`)")
                old.openHelper.writableDatabase.execSQL("PRAGMA user_version = 1")
                old.close()

                val migrated = open()
                try {
                    val letters = RoomLetterRepository(migrated.letterDao(), Clock.systemUTC())
                    letters.save(LetterKind.DAY1, "second", date, listOf("line"))
                    assertEquals(listOf("second", "first"), letters.observeAll().first().map { it.body })
                } finally {
                    migrated.close()
                }
            } finally {
                context.deleteDatabase(name)
            }
        }
}
