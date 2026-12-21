package com.hesham.pos.core.sync

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.database.database
import com.hesham.pos.core.backup.BackupManager
import com.hesham.pos.core.backup.ItemImageStore
import java.io.ByteArrayInputStream
import com.hesham.pos.core.database.AppDatabase
import java.io.File
import kotlinx.coroutines.tasks.await

/**
 * Manual, whole-database push/pull to one shared Firebase Realtime Database node — deliberately
 * not per-record sync with automatic merge. "Push" uploads the live local database as-is
 * (base64-encoded, since RTDB stores JSON values, not raw binary), overwriting whatever was last
 * pushed; "pull" downloads that value and overwrites local data. There is no conflict detection —
 * the client explicitly asked for exactly this (two buttons, "user will be responsible for
 * actions"), not an automatic background sync.
 *
 * Realtime Database, not Cloud Storage: as of late 2024 Google requires a Blaze (billing-enabled)
 * plan to provision a new Cloud Storage bucket at all, even if usage never leaves the free quota —
 * Realtime Database (like Firestore) is still available on the free Spark plan with no billing
 * account required, which is what the client asked for ("use the free services only").
 *
 * The database URL is hardcoded rather than read from google-services.json's `firebase_url`
 * because that field is only populated if the RTDB instance already existed *when* the file was
 * downloaded from the Firebase console — ours didn't, so it's absent, and re-downloading just to
 * pick up that one field isn't worth it versus a constant here.
 */
object FirebaseSyncManager {

    private const val DATABASE_URL = "https://hesham-pos-default-rtdb.firebaseio.com"
    private const val RELEASE_PATH = "backups/hesham"

    // A debug build (emulator testing) must never overwrite the client's real backup, so it
    // syncs to its own node. The installed release APK keeps using the original path.
    private const val DEBUG_PATH = "backups/hesham-debug"

    private fun remotePath(context: Context): String =
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) DEBUG_PATH else RELEASE_PATH

    private suspend fun ensureSignedIn() {
        val auth = Firebase.auth
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
        }
    }

    /**
     * Uploads the live db file (base64-encoded) — overwriting whatever was last pushed — and then
     * every item/category photo it references that the server does not already have.
     *
     * Photos are stored one per child under `images/` (key = file name without extension; names
     * are random UUIDs, so a given name never changes content), with a tiny `imageIndex` node
     * listing which ones exist. Reading only the index lets a push skip photos already uploaded
     * and lets a pull fetch only the photos this device is missing, instead of moving every photo
     * on every sync.
     */
    suspend fun push(context: Context, database: AppDatabase) {
        ensureSignedIn()
        BackupManager.checkpoint(database)
        val dbFile = context.getDatabasePath(BackupManager.DB_NAME)
        val ref = Firebase.database(DATABASE_URL).getReference(remotePath(context))

        val images = ItemImageStore.referencedFiles(context, dbFile)
        val alreadyUploaded = ref.child(IMAGE_INDEX).get().await().children.mapNotNull { it.key }.toSet()
        images.forEach { (name, file) ->
            val key = keyFor(name)
            if (key !in alreadyUploaded) {
                val encoded = Base64.encodeToString(ItemImageStore.compressedForUpload(file), Base64.NO_WRAP)
                ref.child(IMAGES).child(key).setValue(encoded).await()
                ref.child(IMAGE_INDEX).child(key).setValue(name).await()
            }
        }

        // Database last: a pull that starts mid-push then still sees the previous, consistent
        // database, whose photos were all uploaded by an earlier push.
        val encodedDb = Base64.encodeToString(dbFile.readBytes(), Base64.NO_WRAP)
        ref.child("data").setValue(encodedDb).await()
        ref.child("updatedAt").setValue(System.currentTimeMillis()).await()
    }

    /** Downloads the last-pushed copy plus any photos missing here, and overwrites local data; caller must restart the app after (see [BackupManager.restartApp]). */
    suspend fun pull(context: Context, database: AppDatabase) {
        ensureSignedIn()
        val ref = Firebase.database(DATABASE_URL).getReference(remotePath(context))
        val snapshot = ref.child("data").get().await()
        val encoded = requireNotNull(snapshot.getValue(String::class.java)) { "No backup has been pushed yet" }

        // Photos first, into the images folder: they only add files, so if this step fails part
        // way the local database has not been touched yet.
        val imagesDir = ItemImageStore.dir(context)
        ref.child(IMAGE_INDEX).get().await().children.forEach { entry ->
            val key = entry.key ?: return@forEach
            val name = entry.getValue(String::class.java) ?: return@forEach
            val target = File(imagesDir, File(name).name)
            if (!target.exists()) {
                val data = ref.child(IMAGES).child(key).get().await().getValue(String::class.java) ?: return@forEach
                target.writeBytes(Base64.decode(data, Base64.NO_WRAP))
            }
        }

        BackupManager.importStream(context, database, ByteArrayInputStream(Base64.decode(encoded, Base64.NO_WRAP)))
    }

    /** Realtime Database keys may not contain . # $ [ ] / — file names are UUID.jpg. */
    private fun keyFor(fileName: String): String = fileName.substringBeforeLast('.').replace(Regex("[.#$\\[\\]/]"), "_")

    private const val IMAGES = "images"
    private const val IMAGE_INDEX = "imageIndex"
}
