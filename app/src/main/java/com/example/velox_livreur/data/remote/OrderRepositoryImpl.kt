package com.example.velox_livreur.data.remote

import android.util.Log
import com.example.velox_livreur.core.utils.AppConfig
import com.example.velox_livreur.core.utils.DeliveryStatus
import com.example.velox_livreur.core.utils.FirebaseCollections
import com.example.velox_livreur.core.utils.FirebaseFields
import com.example.velox_livreur.core.utils.OrderStatus
import com.example.velox_livreur.core.utils.withRetry
import com.example.velox_livreur.data.local.dao.OrderDao
import com.example.velox_livreur.data.local.entity.OrderEntity
import com.example.velox_livreur.data.model.AcceptOrderResult
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.domain.repository.OrderRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OrderRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val orderDao: OrderDao,
) : OrderRepository {

    private fun orders() = firestore.collection(FirebaseCollections.ORDERS)
    private fun livreurs() = firestore.collection(FirebaseCollections.LIVREURS)
    private fun notifications() = firestore.collection(FirebaseCollections.LIVREUR_NOTIFICATIONS)

    override suspend fun getOrder(orderId: String): Order? {
        val doc = orders().document(orderId).get().await()
        return Order.fromDocument(doc)
    }

    override fun observeOrder(orderId: String): Flow<Order?> = callbackFlow {
        val listener = orders().document(orderId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e("OrderRepo", "observeOrder($orderId) error", error)
                    return@addSnapshotListener
                }
                trySend(snap?.let { Order.fromDocument(it) })
            }
        awaitClose { listener.remove() }
    }.distinctUntilChanged()

    override fun observeActiveOrder(driverId: String): Flow<Order?> = callbackFlow {
        val listener = orders()
            .whereEqualTo(FirebaseFields.DELIVERY_DRIVER_ID, driverId)
            .whereEqualTo(FirebaseFields.STATUS, OrderStatus.DELIVERING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e("OrderRepo", "observeActiveOrder($driverId) error", error)
                    return@addSnapshotListener
                }
                val order = snap?.documents?.firstOrNull()?.let { Order.fromDocument(it) }
                trySend(order)
            }
        awaitClose { listener.remove() }
    }.distinctUntilChanged()

    override fun observeOrderHistory(driverId: String): Flow<List<Order>> = callbackFlow {
        val listener = orders()
            .whereEqualTo(FirebaseFields.DELIVERY_DRIVER_ID, driverId)
            .whereEqualTo(FirebaseFields.STATUS, OrderStatus.COMPLETED)
            .orderBy(FirebaseFields.CREATED_AT, com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(AppConfig.HISTORY_LIMIT.toLong())
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e("OrderRepo", "observeOrderHistory($driverId) error", error)
                    return@addSnapshotListener
                }
                val orders = snap?.documents?.mapNotNull { Order.fromDocument(it) } ?: emptyList()
                trySend(orders)
            }
        awaitClose { listener.remove() }
    }.distinctUntilChanged()

    // Une commande "ready" a forcément deliveryDriverId == null : les deux seuls
    // chemins qui posent deliveryDriverId (self-assign ici, ou l'ancien flux via
    // notification) font passer le statut à "delivering" dans la même écriture
    // atomique. Filtrer sur le statut suffit donc, et évite l'écueil Firestore
    // où whereEqualTo(champ, null) ne matche pas les documents où le champ est
    // absent plutôt qu'explicitement null.
    override fun observeAvailableOrders(): Flow<List<Order>> = callbackFlow {
        val listener = orders()
            .whereEqualTo(FirebaseFields.STATUS, OrderStatus.READY)
            .orderBy(FirebaseFields.CREATED_AT, com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(AppConfig.NOTIFICATION_LIMIT.toLong())
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e("OrderRepo", "observeAvailableOrders error", error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { Order.fromDocument(it) } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }.distinctUntilChanged()

    override suspend fun acceptOrder(
        orderId: String,
        livreurId: String,
        livreurName: String,
        notificationId: String,
    ): AcceptOrderResult = withRetry {
        try {
            val committed = firestore.runTransaction { transaction ->
                val orderRef = orders().document(orderId)
                val livreurRef = livreurs().document(livreurId)

                val orderSnap = transaction.get(orderRef)
                val currentStatus = orderSnap.getString(FirebaseFields.STATUS)
                val currentDriverId = orderSnap.getString(FirebaseFields.DELIVERY_DRIVER_ID)

                if (currentStatus != OrderStatus.READY || currentDriverId != null) {
                    return@runTransaction false
                }

                transaction.update(orderRef, mapOf(
                    FirebaseFields.STATUS to OrderStatus.DELIVERING,
                    FirebaseFields.DELIVERY_DRIVER_ID to livreurId,
                    FirebaseFields.DELIVERY_DRIVER_NAME to livreurName,
                    FirebaseFields.DRIVER_EARNINGS to AppConfig.BASE_EARNINGS_PER_DELIVERY,
                    FirebaseFields.ASSIGNED_AT to FieldValue.serverTimestamp(),
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                ))

                // Commande récupérée par parcours libre (Commandes disponibles) :
                // aucune livreurNotifications n'a été créée pour ce livreur, rien à
                // marquer "accepted". Un update() sur un doc inexistant ferait
                // échouer toute la transaction.
                if (notificationId.isNotBlank()) {
                    transaction.update(notifications().document(notificationId), mapOf(
                        FirebaseFields.ACCEPTED to true,
                        FirebaseFields.READ to true,
                        FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                    ))
                }

                transaction.update(livreurRef, mapOf(
                    FirebaseFields.IS_AVAILABLE to false,
                    FirebaseFields.CURRENT_ORDER_ID to orderId,
                    FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
                ))

                true
            }.await()

            if (committed) AcceptOrderResult.Success(orderId) else AcceptOrderResult.AlreadyTaken
        } catch (e: FirebaseFirestoreException) {
            // La règle Firestore sur orders n'autorise la lecture d'une commande "ready"
            // qu'au livreur déjà assigné, OU tant que deliveryDriverId == null (parcours
            // libre) : dès qu'un autre livreur a accepté entre l'affichage de la carte et
            // ce clic, deliveryDriverId pointe vers quelqu'un d'autre et
            // transaction.get(orderRef) est refusé AVANT même d'atteindre le
            // "currentDriverId != null" ci-dessus. Sans ce catch, ce PERMISSION_DENIED
            // attendu remontait comme une erreur générique ET était bêtement retenté par
            // withRetry.
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                AcceptOrderResult.AlreadyTaken
            } else {
                throw e
            }
        }
    }

    override suspend fun markAsPickedUp(orderId: String): Boolean = withRetry {
        orders().document(orderId).update(mapOf(
            FirebaseFields.DELIVERY_STATUS to DeliveryStatus.PICKED_UP,
            FirebaseFields.PICKED_UP_AT to FieldValue.serverTimestamp(),
            FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
        )).await()
        true
    }

    override suspend fun completeDelivery(
        orderId: String,
        livreurId: String,
        photoUrl: String?,
    ): Boolean = withRetry {
        firestore.runTransaction { transaction ->
            val orderRef = orders().document(orderId)
            val currentStatus = transaction.get(orderRef).getString(FirebaseFields.STATUS)
            if (currentStatus != OrderStatus.DELIVERING) return@runTransaction false

            val orderUpdate = mutableMapOf<String, Any>(
                FirebaseFields.STATUS to OrderStatus.COMPLETED,
                FirebaseFields.DELIVERY_STATUS to DeliveryStatus.DELIVERED,
                FirebaseFields.DELIVERED_AT to FieldValue.serverTimestamp(),
                FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
            )
            photoUrl?.let { orderUpdate[FirebaseFields.DELIVERY_PHOTO_URL] = it }

            transaction.update(orderRef, orderUpdate)
            transaction.update(livreurs().document(livreurId), mapOf(
                FirebaseFields.IS_AVAILABLE to true,
                FirebaseFields.CURRENT_ORDER_ID to null,
                FirebaseFields.TOTAL_DELIVERIES to FieldValue.increment(1),
                FirebaseFields.TOTAL_EARNINGS to FieldValue.increment(AppConfig.BASE_EARNINGS_PER_DELIVERY),
                FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
            ))
            true
        }.await()
    }

    override suspend fun cancelDelivery(
        orderId: String,
        livreurId: String,
        reason: String,
    ): Boolean = withRetry {
        firestore.runTransaction { transaction ->
            val orderRef = orders().document(orderId)
            val snap = transaction.get(orderRef)
            val currentStatus = snap.getString(FirebaseFields.STATUS)
            val currentDriverId = snap.getString(FirebaseFields.DELIVERY_DRIVER_ID)
            if (currentStatus != OrderStatus.DELIVERING || currentDriverId != livreurId) {
                return@runTransaction false
            }

            transaction.update(orderRef, mapOf(
                FirebaseFields.STATUS to OrderStatus.READY,
                FirebaseFields.DELIVERY_DRIVER_ID to FieldValue.delete(),
                FirebaseFields.DELIVERY_DRIVER_NAME to FieldValue.delete(),
                FirebaseFields.CANCELLATION_REASON to reason,
                FirebaseFields.CANCELLED_BY to livreurId,
                FirebaseFields.CANCELLED_AT to FieldValue.serverTimestamp(),
                FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
            ))

            transaction.update(livreurs().document(livreurId), mapOf(
                FirebaseFields.IS_AVAILABLE to true,
                FirebaseFields.CURRENT_ORDER_ID to null,
                FirebaseFields.UPDATED_AT to FieldValue.serverTimestamp(),
            ))
            true
        }.await()
    }
}
