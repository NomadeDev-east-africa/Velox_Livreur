package com.example.velox_livreur.data.remote

import android.util.Log
import com.example.velox_livreur.core.utils.AppConfig
import com.example.velox_livreur.core.utils.FirebaseCollections
import com.example.velox_livreur.core.utils.FirebaseFields
import com.example.velox_livreur.core.utils.withRetry
import com.example.velox_livreur.data.model.LivreurNotification
import com.example.velox_livreur.domain.repository.NotificationRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
) : NotificationRepository {

    private fun collection() = firestore.collection(FirebaseCollections.LIVREUR_NOTIFICATIONS)

    override fun observeAvailableNotifications(livreurId: String): Flow<List<LivreurNotification>> =
        callbackFlow {
            val listener = collection()
                .whereEqualTo(FirebaseFields.USER_ID, livreurId)
                .whereEqualTo(FirebaseFields.ACCEPTED, false)
                // Trier AVANT de limiter : sans ça, Firestore renvoie ses 20
                // premiers résultats dans un ordre non garanti, et de vieux
                // documents jamais nettoyés peuvent noyer les commandes du jour.
                .orderBy(FirebaseFields.CREATED_AT, Query.Direction.DESCENDING)
                .limit(AppConfig.NOTIFICATION_LIMIT.toLong())
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        // Ne jamais close() le flow ici : une erreur Firestore (ex.
                        // PERMISSION_DENIED transitoire suite à expiration/révocation
                        // du token pendant que le listener est encore actif) fermerait
                        // le callbackFlow avec l'exception, qui remonterait alors non
                        // catchée dans la coroutine du ViewModel (.onEach{}.launchIn())
                        // et ferait planter l'app. Même pattern défensif que les
                        // listeners d'OrderRepositoryImpl : on logue et on ignore.
                        Log.e("NotificationRepo", "observeAvailableNotifications error", error)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents
                        ?.mapNotNull { LivreurNotification.fromDocument(it) }
                        ?.filter { !it.rejected }
                        ?.sortedByDescending { it.createdAt }
                        ?.distinctBy { it.orderId }
                        ?: emptyList()
                    trySend(list)
                }
            awaitClose { listener.remove() }
        }.distinctUntilChanged()

    override suspend fun markAsRead(notificationId: String) {
        withRetry {
            collection().document(notificationId).update(
                mapOf(
                    FirebaseFields.READ to true,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun markAsAccepted(notificationId: String) {
        withRetry {
            collection().document(notificationId).update(
                mapOf(
                    FirebaseFields.ACCEPTED to true,
                    FirebaseFields.READ to true,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun rejectNotification(notificationId: String) {
        withRetry {
            collection().document(notificationId).update(
                mapOf(
                    FirebaseFields.REJECTED to true,
                    FirebaseFields.REJECTED_AT to FieldValue.serverTimestamp(),
                    FirebaseFields.READ to true,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun deleteNotification(notificationId: String) {
        withRetry {
            collection().document(notificationId).delete().await()
        }
    }
}
