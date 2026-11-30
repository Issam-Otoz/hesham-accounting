package com.hesham.pos.core.sync

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.database.database
import com.hesham.pos.core.backup.BackupManager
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
    private const val REMOTE_PATH = "backups/hesham"
    private const val DB_NAME = "hesham.db"

    private suspend fun ensureSignedIn() {
        val auth = Firebase.auth
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
        }
    }

    /** Checkpoints the WAL, then uploads the live db file (base64-encoded) — overwrites whatever was last pushed. */
    suspend fun push(context: Context, database: AppDatabase) {
        ensureSignedIn()
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)", emptyArray()).use { it.moveToFirst() }
        val dbFile = context.getDatabasePath(DB_NAME)
        val encoded = Base64.encodeToString(dbFile.readBytes(), Base64.NO_WRAP)
        val ref = Firebase.database(DATABASE_URL).getReference(REMOTE_PATH)
        ref.child("data").setValue(encoded).await()
        ref.child("updatedAt").setValue(System.currentTimeMillis()).await()
    }

    /** Downloads the last-pushed copy and overwrites local data; caller must restart the app after (see [BackupManager.restartApp]). */
    suspend fun pull(context: Context, database: AppDatabase) {
        ensureSignedIn()
        val ref = Firebase.database(DATABASE_URL).getReference(REMOTE_PATH)
        val snapshot = ref.child("data").get().await()
        val encoded = requireNotNull(snapshot.getValue(String::class.java)) { "No backup has been pushed yet" }
        val tempFile = File(context.cacheDir, "pulled_$DB_NAME")
        try {
            tempFile.writeBytes(Base64.decode(encoded, Base64.NO_WRAP))
            BackupManager.import(context, database, Uri.fromFile(tempFile))
        } finally {
            tempFile.delete()
        }
    }
}
