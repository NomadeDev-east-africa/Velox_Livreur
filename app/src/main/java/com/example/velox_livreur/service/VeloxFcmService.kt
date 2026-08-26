package com.example.velox_livreur.service

import android.util.Log
import com.example.velox_livreur.core.utils.FcmTokenSynchronizer
import com.example.velox_livreur.core.utils.NotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class VeloxFcmService : FirebaseMessagingService() {

    @Inject lateinit var tokenSynchronizer: FcmTokenSynchronizer
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("VeloxFCM", "Nouveau token FCM reçu")
        // onNewToken s'exécute déjà hors du thread principal : on bloque volontairement
        // pour que le service ne soit pas détruit avant la fin de l'écriture.
        runBlocking { tokenSynchronizer.onTokenRefreshed(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d(
            "VeloxFCM",
            "Message reçu — data=${message.data}, notification=${message.notification != null}",
        )
        when (message.data["type"]) {
            "order_cancelled" -> handleOrderCancelled(message)
            // order_ready_for_delivery : type réellement envoyé par la Cloud Function
            // sendOrderReadyNotifications. Sans ce cas explicite, il ne tombait dans
            // handleNewOrder que par l'effet de bord du else (notification != null).
            "new_order", "order_ready_for_delivery" -> handleNewOrder(message)
            else -> {
                // Message "notification" sans data.type : au premier plan, Android
                // ne l'affiche pas automatiquement → on l'affiche nous-mêmes.
                if (message.notification != null) {
                    handleNewOrder(message)
                } else {
                    Log.d("VeloxFCM", "Message ignoré (ni new_order, ni notification)")
                }
            }
        }
    }

    private fun handleNewOrder(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Nouvelle commande"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Une commande est disponible"
        Log.d("VeloxFCM", "Nouvelle commande : ${message.data["orderId"]}")
        notificationHelper.showNewOrderNotification(title, body)
    }

    private fun handleOrderCancelled(message: RemoteMessage) {
        val orderId = message.data["orderId"] ?: return
        Log.d("VeloxFCM", "Commande annulée : $orderId")
        // Le stream Firestore détecte automatiquement le changement de statut
        // Pas besoin d'action supplémentaire ici
    }
}
