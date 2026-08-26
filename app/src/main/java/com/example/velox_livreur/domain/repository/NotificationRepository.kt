package com.example.velox_livreur.domain.repository

import com.example.velox_livreur.data.model.LivreurNotification
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun observeAvailableNotifications(livreurId: String): Flow<List<LivreurNotification>>
    suspend fun markAsRead(notificationId: String)
    suspend fun markAsAccepted(notificationId: String)
    suspend fun rejectNotification(notificationId: String)
    suspend fun deleteNotification(notificationId: String)
}
