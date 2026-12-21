package com.hesham.pos.core.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Item/category photos live as plain files in `filesDir/images`, and the database only stores each
 * one's absolute path. Backup, restore and server sync all used to move just the database — so on
 * the receiving device every row pointed at a file that did not exist there (client: "وقت عم حط رفع
 * على السيرفر بيكون في صور للقطع بس وقت عم اعمل تنزيل ما عم تنزل حتى بالتصدير والاستيراد"). This is
 * the one place that knows how to collect those files and re-attach them after a restore.
 */
object ItemImageStore {

    /** Tables (and their path column) that reference a photo file. */
    private val IMAGE_TABLES = listOf("items", "categories")

    fun dir(context: Context): File = File(context.filesDir, "images").apply { mkdirs() }

    /**
     * Every photo file the database at [dbFile] still references and that exists on this device,
     * keyed by file name. Read straight from the file (not through Room) so it works whether or
     * not Room currently has it open.
     */
    fun referencedFiles(context: Context, dbFile: File): Map<String, File> {
        val result = linkedMapOf<String, File>()
        openDb(dbFile, SQLiteDatabase.OPEN_READONLY).use { db ->
            IMAGE_TABLES.forEach { table ->
                db.rawQuery("SELECT imagePath FROM $table WHERE imagePath IS NOT NULL", null).use { c ->
                    while (c.moveToNext()) {
                        val stored = File(c.getString(0))
                        val file = if (stored.exists()) stored else File(dir(context), stored.name)
                        if (file.exists()) result[file.name] = file
                    }
                }
            }
        }
        return result
    }

    /**
     * Points every stored photo path at this device's own images directory. Paths are absolute,
     * so a database written on another phone (or another Android user) names a folder that does
     * not exist here — the file name is the part that identifies the photo.
     */
    fun rebasePaths(context: Context, dbFile: File) {
        val imagesDir = dir(context)
        openDb(dbFile, SQLiteDatabase.OPEN_READWRITE).use { db ->
            IMAGE_TABLES.forEach { table ->
                val rows = buildList {
                    db.rawQuery("SELECT id, imagePath FROM $table WHERE imagePath IS NOT NULL", null).use { c ->
                        while (c.moveToNext()) add(c.getLong(0) to c.getString(1))
                    }
                }
                rows.forEach { (id, path) ->
                    val rebased = File(imagesDir, File(path).name).absolutePath
                    if (rebased != path) {
                        db.execSQL("UPDATE $table SET imagePath = ? WHERE id = ?", arrayOf<Any>(rebased, id))
                    }
                }
            }
        }
    }

    /**
     * The photo re-encoded small enough to sync: at most [MAX_DIMENSION] px on its long side,
     * JPEG [JPEG_QUALITY]. Phone-camera originals are several MB each — too much to push through
     * the free-tier database for every item. Already-small files are sent untouched.
     */
    fun compressedForUpload(file: File): ByteArray {
        if (file.length() <= SMALL_ENOUGH_BYTES) return file.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return file.readBytes() // not decodable — send as-is
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIMENSION) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return file.readBytes()
        val scale = MAX_DIMENSION.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
        } else {
            decoded
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
    }

    private fun openDb(file: File, flags: Int): SQLiteDatabase =
        SQLiteDatabase.openDatabase(file.path, null, flags or SQLiteDatabase.NO_LOCALIZED_COLLATORS)

    private const val MAX_DIMENSION = 1280
    private const val JPEG_QUALITY = 85
    private const val SMALL_ENOUGH_BYTES = 400 * 1024L
}
