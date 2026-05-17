package com.example.velox_livreur.domain.repository

import com.example.velox_livreur.data.model.Livreur
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.flow.Flow

interface LivreurRepository {
    suspend fun getLivreur(uid: String): Livreur?
    fun observeLivreur(uid: String): Flow<Livreur?>
    suspend fun updateOnlineStatus(uid: String, isOnline: Boolean)
    suspend fun updateAvailability(uid: String, isAvailable: Boolean)
    suspend fun updateLocation(uid: String, location: GeoPoint, accuracy: Float?)
    suspend fun updateFcmToken(uid: String, token: String)
    suspend fun updateCurrentOrder(uid: String, orderId: String?)
    suspend fun setOfflineOnLogout(uid: String)
    suspend fun updateProfile(uid: String, updates: Map<String, Any>)
}
