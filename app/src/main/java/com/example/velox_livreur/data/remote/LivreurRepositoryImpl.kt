package com.example.velox_livreur.data.remote

import android.util.Log
import com.example.velox_livreur.core.utils.AppConfig
import com.example.velox_livreur.core.utils.FirebaseCollections
import com.example.velox_livreur.core.utils.FirebaseFields
import com.example.velox_livreur.core.utils.withRetry
import com.example.velox_livreur.data.model.Livreur
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LivreurRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
) : LivreurRepository {

    private fun collection() = firestore.collection(FirebaseCollections.LIVREURS)

    override suspend fun getLivreur(uid: String): Livreur? {
        val doc = collection().document(uid).get().await()
        return Livreur.fromDocument(doc)
    }

    override fun observeLivreur(uid: String): Flow<Livreur?> = callbackFlow {
        val listener = collection().document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e("LivreurRepo", "observeLivreur($uid) error", error)
                    return@addSnapshotListener
                }
                trySend(snap?.let { Livreur.fromDocument(it) })
            }
        awaitClose { listener.remove() }
    }.distinctUntilChanged()

    override suspend fun updateOnlineStatus(uid: String, isOnline: Boolean) {
        withRetry {
            collection().document(uid).update(
                mapOf(
                    FirebaseFields.IS_ONLINE to isOnline,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun updateAvailability(uid: String, isAvailable: Boolean) {
        withRetry {
            collection().document(uid).update(
                mapOf(
                    FirebaseFields.IS_AVAILABLE to isAvailable,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun updateLocation(uid: String, location: GeoPoint, accuracy: Float?) {
        val update = mutableMapOf<String, Any>(
            FirebaseFields.CURRENT_LOCATION to location,
            FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
        )
        accuracy?.let { update[FirebaseFields.LOCATION_ACCURACY] = it }
        // Pas de retry ici pour ne pas bloquer le tracking
        runCatching {
            collection().document(uid).update(update).await()
        }
    }

    override suspend fun updateFcmToken(uid: String, token: String) {
        val stored = collection().document(uid).get().await()
            .getString(FirebaseFields.FCM_TOKEN)
        if (stored == token) return
        withRetry {
            collection().document(uid).update(
                mapOf(
                    FirebaseFields.FCM_TOKEN to token,
                    FirebaseFields.FCM_TOKEN_UPDATED_AT to FieldValue.serverTimestamp(),
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun updateCurrentOrder(uid: String, orderId: String?) {
        withRetry {
            collection().document(uid).update(
                mapOf(
                    FirebaseFields.CURRENT_ORDER_ID to orderId,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun setOfflineOnLogout(uid: String) {
        runCatching {
            collection().document(uid).update(
                mapOf(
                    FirebaseFields.IS_ONLINE to false,
                    FirebaseFields.IS_AVAILABLE to false,
                    FirebaseFields.CURRENT_ORDER_ID to null,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun updateProfile(uid: String, updates: Map<String, Any>) {
        withRetry {
            val payload = updates + mapOf(FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp())
            collection().document(uid).update(payload).await()
        }
    }
}
