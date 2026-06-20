package com.example.velox_livreur.core.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.velox_livreur.MainActivity
import com.example.velox_livreur.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    companion object {
        const val CHANNEL_LOCATION = "velox_location"
        const val CHANNEL_ORDERS = "velox_orders"
        const val NOTIF_ID_LOCATION = 1001
        const val NOTIF_ID_NEW_ORDER = 2001

        const val EXTRA_OPEN_ORDERS = "open_available_orders"
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LOCATION,
                "Localisation active",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "Suivi GPS en arrière-plan" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ORDERS,
                "Nouvelles commandes",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifications de nouvelles commandes"
                enableVibration(true)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    fun buildLocationNotification(): Notification =
        NotificationCompat.Builder(context, CHANNEL_LOCATION)
            .setContentTitle("Velox Livreur")
            .setContentText("Localisation active — vous êtes en ligne")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(mainActivityIntent())
            .build()

    fun showNewOrderNotification(title: String, body: String) {
        wakeScreen()
        val notification = NotificationCompat.Builder(context, CHANNEL_ORDERS)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openOrdersIntent())
            .setFullScreenIntent(openOrdersIntent(), false)
            .build()
        manager.notify(NOTIF_ID_NEW_ORDER, notification)
    }

    private fun wakeScreen() {
        val pm = context.getSystemService(PowerManager::class.java)
        @Suppress("DEPRECATION")
        val wl = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "velox:new_order_wake",
        )
        wl.acquire(5_000L)
    }

    private fun mainActivityIntent(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun openOrdersIntent(): PendingIntent =
        PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_OPEN_ORDERS, true)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}