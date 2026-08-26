package com.example.velox_livreur.domain.repository

import com.example.velox_livreur.data.model.AcceptOrderResult
import com.example.velox_livreur.data.model.Order
import kotlinx.coroutines.flow.Flow

interface OrderRepository {
    suspend fun getOrder(orderId: String): Order?
    fun observeOrder(orderId: String): Flow<Order?>
    fun observeActiveOrder(driverId: String): Flow<Order?>
    fun observeOrderHistory(driverId: String): Flow<List<Order>>
    // Commandes "ready" pas encore assignées, tous livreurs confondus — permet
    // de parcourir/s'auto-assigner une commande même sans notification personnelle
    // (notif ratée, expirée, ou jamais poussée).
    fun observeAvailableOrders(): Flow<List<Order>>
    suspend fun acceptOrder(
        orderId: String,
        livreurId: String,
        livreurName: String,
        // Vide == self-assign par parcours libre : aucune livreurNotifications
        // à marquer "accepted" puisqu'aucune n'a été créée pour ce livreur.
        notificationId: String = "",
    ): AcceptOrderResult
    suspend fun markAsPickedUp(orderId: String): Boolean
    suspend fun completeDelivery(orderId: String, livreurId: String, photoUrl: String?): Boolean
    suspend fun cancelDelivery(orderId: String, livreurId: String, reason: String): Boolean
}
