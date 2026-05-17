package com.example.velox_livreur.service

import android.util.Log
import com.example.velox_livreur.core.utils.NotificationHelper
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class VeloxFcmService : FirebaseMessagingService() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var livreurRepository: LivreurRepository
    @Inject lateinit var notificationHelper: NotificationHelper

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("VeloxFCM", "Nouveau token FCM reçu")
        val uid = authRepository.currentUid ?: return
        serviceScope.launch {
            runCatching {
                livreurRepository.updateFcmToken(uid, token)
            }.onFailure { e ->
                Log.e("VeloxFCM", "Échec sauvegarde token : ${e.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"] ?: return
        when (type) {
            "new_order" -> handleNewOrder(message)
            "order_cancelled" -> handleOrderCancelled(message)
            else -> Log.d("VeloxFCM", "Type inconnu : $type")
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

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
