package com.hesham.pos.core.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.hesham.pos.core.database.AppDatabase
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup = the raw SQLite file plus every item/category photo it references, packed in one zip:
 * `hesham.db` at the root and the photos under `images/`. The database file itself (not a JSON
 * dump) keeps Room's converters and future schema changes working with no parallel DTO layer.
 *
 * Older backups were the bare database file, with no photos; [import] still accepts those — it
 * tells the two apart by the file's first bytes, not by its name or extension.
 */
object BackupManager {

    const val DB_NAME = "hesham.db"
    private const val IMAGES_PREFIX = "images/"

    /** Checkpoints the WAL so the on-disk file is current, then writes the zip to [destination] (chosen via SAF). */
    suspend fun export(context: Context, database: AppDatabase, destination: Uri) {
        checkpoint(database)
        val dbFile = context.getDatabasePath(DB_NAME)
        val images = ItemImageStore.referencedFiles(context, dbFile)
        val out = context.contentResolver.openOutputStream(destination)
            ?: throw IllegalStateException("Could not open an output stream for $destination")
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(DB_NAME))
            dbFile.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            images.forEach { (name, file) ->
                zip.putNextEntry(ZipEntry(IMAGES_PREFIX + name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * Closes the live Room connection, replaces the on-disk database (and restores any photos in
     * the backup), deletes stale -wal/-shm siblings so nothing replays an old WAL against the new
     * file, and re-points photo paths at this device. The caller must restart the app (see
     * [restartApp]) immediately after — this process's [AppDatabase] singleton is now closed.
     */
    suspend fun import(context: Context, database: AppDatabase, source: Uri) {
        val input = context.contentResolver.openInputStream(source)
            ?: throw IllegalStateException("Could not open an input stream for $source")
        BufferedInputStream(input).use { importStream(context, database, it) }
    }

    /** Shared by [import] and the server pull, which hands over a downloaded database file. */
    fun importStream(context: Context, database: AppDatabase, stream: InputStream) {
        val buffered = if (stream is BufferedInputStream) stream else BufferedInputStream(stream)
        buffered.mark(4)
        val magic = ByteArray(4).also { buffered.read(it) }
        buffered.reset()
        val isZip = magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()

        // Unpack into a staging file first: if the backup turns out to be broken halfway through,
        // the live database is still intact and nothing has been closed yet.
        val staged = File(context.cacheDir, "import_$DB_NAME")
        val stagedImages = mutableMapOf<String, File>()
        try {
            if (isZip) {
                ZipInputStream(buffered).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = entry.name
                        when {
                            name == DB_NAME -> staged.outputStream().use { zip.copyTo(it) }
                            name.startsWith(IMAGES_PREFIX) && !entry.isDirectory -> {
                                // File name only — never trust a path from inside an archive.
                                val fileName = File(name).name
                                val temp = File(context.cacheDir, "import_img_$fileName")
                                temp.outputStream().use { zip.copyTo(it) }
                                stagedImages[fileName] = temp
                            }
                        }
                    }
                }
                require(staged.exists() && staged.length() > 0) { "Backup has no database inside" }
            } else {
                staged.outputStream().use { buffered.copyTo(it) }
            }

            database.close()
            val dbFile = context.getDatabasePath(DB_NAME)
            staged.copyTo(dbFile, overwrite = true)
            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()
            val imagesDir = ItemImageStore.dir(context)
            stagedImages.forEach { (name, temp) -> temp.copyTo(File(imagesDir, name), overwrite = true) }
            ItemImageStore.rebasePaths(context, dbFile)
        } finally {
            staged.delete()
            stagedImages.values.forEach { it.delete() }
        }
    }

    fun checkpoint(database: AppDatabase) {
        // Android's Cursor is lazily executed - the checkpoint only actually runs once the cursor is read.
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)", emptyArray()).use { it.moveToFirst() }
    }

    /** A full process restart, so a brand-new Room connection opens the just-imported file cleanly. */
    fun restartApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
