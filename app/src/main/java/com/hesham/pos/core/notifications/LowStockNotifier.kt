package com.hesham.pos.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ItemEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Posted when a sale drops an item's quantity at or below its low-stock threshold (designer note 36:28). */
@Singleton
class LowStockNotifier @Inject constructor(@ApplicationContext private val context: Context) {

    private val channel = NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.low_stock_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
    )

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    fun notifyLowStock(item: ItemEntity) {
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(context.getString(R.string.low_stock_notification_title))
            .setContentText(context.getString(R.string.low_stock_notification_body, item.name, item.qtyOnHand))
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(item.id.toInt(), notification)
    }

    companion object {
        private const val CHANNEL_ID = "low_stock"
    }
}
