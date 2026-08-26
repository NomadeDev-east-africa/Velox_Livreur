package com.example.velox_livreur.core.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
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

        // Le son d'un channel est immuable une fois créé : pour appliquer new_order.mp3
        // aux installations existantes, il faut un nouvel ID et supprimer l'ancien.
        private const val CHANNEL_ORDERS_LEGACY = "velox_orders"

        const val NOTIF_ID_LOCATION = 1001
        const val NOTIF_ID_NEW_ORDER = 2001

        const val EXTRA_OPEN_ORDERS = "open_available_orders"
    }

    // Déclarés avant le bloc init : les propriétés sont initialisées dans l'ordre
    // de déclaration, et createChannels() en a besoin.
    private val channelOrders: String =
        context.getString(R.string.default_notification_channel_id)

    private val newOrderSound: Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.new_order}")

    init {
        ensureChannels()
    }

    /** Idempotent : recréer un channel existant ne réinitialise pas les réglages utilisateur. */
    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LOCATION,
                "Localisation active",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "Suivi GPS en arrière-plan" }
        )
        manager.deleteNotificationChannel(CHANNEL_ORDERS_LEGACY)
        manager.createNotificationChannel(
            NotificationChannel(
                channelOrders,
                "Nouvelles commandes",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifications de nouvelles commandes"
                enableVibration(true)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(
                    newOrderSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        )

        // Vérification sur appareil : `adb logcat -s VeloxNotif` doit afficher
        // sound=android.resource://<package>/<id>, pas null ni content://settings/...
        Log.d(
            "VeloxNotif",
            "channel=$channelOrders sound=${manager.getNotificationChannel(channelOrders)?.sound}",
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
        val notification = NotificationCompat.Builder(context, channelOrders)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Ignoré sur API 26+ (le channel fait foi), utile sur API 24-25.
            .setSound(newOrderSound)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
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