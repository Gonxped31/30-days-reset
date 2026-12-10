package com.thirtydayreset.core.data

import android.content.Context
import java.io.File

/** Removes everything the app stores on the device, for "Delete my data". */
object LocalDataWiper {
    /**
     * Closes the database, deletes its files (including journal and WAL files), the encrypted
     * passphrase file and the Keystore wrapping key. Blocking disk work: call off the main thread,
     * then discard any [ResetData] instance.
     */
    fun wipeAll(context: Context) {
        wipe(context, ResetDatabase.FILE_NAME)
    }

    internal fun wipe(
        context: Context,
        databaseName: String,
    ) {
        val app = context.applicationContext
        ResetDatabase.openInstance?.let {
            if (it.isOpen) it.close()
            ResetDatabase.openInstance = null
        }
        app.deleteDatabase(databaseName)
        // Belt and braces: remove any sidecar file the platform call left behind.
        val main = app.getDatabasePath(databaseName)
        for (suffix in listOf("", "-journal", "-wal", "-shm")) {
            File(main.path + suffix).delete()
        }
        DatabasePassphrase(app).delete()
    }
}
