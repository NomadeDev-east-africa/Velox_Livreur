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
                .whereEqualTo(FirebaseFields.REJECTED, false)
                .limit(AppConfig.NOTIFICATION_LIMIT.toLong())
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        Log.e("NotificationRepo", "observeAvailableNotifications error", error)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents
                        ?.mapNotNull { LivreurNotification.fromDocument(it) }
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
}
