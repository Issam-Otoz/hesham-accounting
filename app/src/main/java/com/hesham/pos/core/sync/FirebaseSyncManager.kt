package com.hesham.pos.core.sync

import android.content.Context
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.storage
import com.hesham.pos.core.backup.BackupManager
import com.hesham.pos.core.database.AppDatabase
import java.io.File
import kotlinx.coroutines.tasks.await

/**
 * Manual, whole-database push/pull to one shared Firebase Storage blob — deliberately not
 * per-record sync with automatic merge. "Push" uploads the live local database as-is, overwriting
 * whatever was last pushed; "pull" downloads that blob and overwrites local data. There is no
 * conflict detection — the client explicitly asked for exactly this (two buttons, "user will be
 * responsible for actions"), not an automatic background sync.
 */
object FirebaseSyncManager {

    private const val REMOTE_PATH = "backups/hesham.db"
    private const val DB_NAME = "hesham.db"

    private suspend fun ensureSignedIn() {
        val auth = Firebase.auth
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
        }
    }

    /** Checkpoints the WAL so the on-disk file is current, then uploads it over whatever was last pushed. */
    suspend fun push(context: Context, database: AppDatabase) {
        ensureSignedIn()
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)", emptyArray()).use { it.moveToFirst() }
        val dbFile = context.getDatabasePath(DB_NAME)
        Firebase.storage.reference.child(REMOTE_PATH).putFile(Uri.fromFile(dbFile)).await()
    }

    /**
     * Downloads the last-pushed copy and overwrites local data via [BackupManager.import].
     * Caller must call [BackupManager.restartApp] immediately after this returns.
     */
    suspend fun pull(context: Context, database: AppDatabase) {
        ensureSignedIn()
        val tempFile = File(context.cacheDir, "pulled_$DB_NAME")
        try {
            Firebase.storage.reference.child(REMOTE_PATH).getFile(tempFile).await()
            BackupManager.import(context, database, Uri.fromFile(tempFile))
        } finally {
            tempFile.delete()
        }
    }
}
