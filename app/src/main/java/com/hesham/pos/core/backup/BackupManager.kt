package com.hesham.pos.core.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.hesham.pos.core.database.AppDatabase
import java.io.File

/**
 * Backup = the raw SQLite file itself, not a JSON dump of every table (the plan's original
 * assumption). Room already transparently handles Money/Instant/enum TypeConverters and every
 * future schema change; copying the file is strictly simpler and fully lossless, and avoids
 * keeping a parallel DTO/serialization layer in sync with the schema forever. "Sync" in the
 * designer notes was already decided (§5) to mean export/import of this one file, no external
 * program — this *is* that file.
 */
object BackupManager {

    private const val DB_NAME = "hesham.db"

    /** Forces a WAL checkpoint so the on-disk file is current, then copies it to [destination] (chosen via SAF). */
    suspend fun export(context: Context, database: AppDatabase, destination: Uri) {
        // Android's Cursor is lazily executed - the checkpoint only actually runs once the cursor is read.
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)", emptyArray()).use { it.moveToFirst() }
        val dbFile = context.getDatabasePath(DB_NAME)
        context.contentResolver.openOutputStream(destination)?.use { out ->
            dbFile.inputStream().use { it.copyTo(out) }
        } ?: throw IllegalStateException("Could not open an output stream for $destination")
    }

    /**
     * Closes the live Room connection, overwrites the on-disk file with [source], and deletes any
     * stale -wal/-shm siblings so nothing tries to replay an old WAL against the new file. The
     * caller must restart the app (see [restartApp]) immediately after — this process's Hilt-
     * provided [AppDatabase] singleton is now closed and unusable.
     */
    suspend fun import(context: Context, database: AppDatabase, source: Uri) {
        database.close()
        val dbFile = context.getDatabasePath(DB_NAME)
        context.contentResolver.openInputStream(source)?.use { input ->
            dbFile.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Could not open an input stream for $source")
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
    }

    /** A full process restart, so a brand-new Room connection opens the just-imported file cleanly. */
    fun restartApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
