package com.example.velox_livreur.data.model

import com.example.velox_livreur.core.utils.FirebaseFields
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.GeoPoint

data class Order(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhone: String = "",
    val restaurantId: String = "",
    val restaurantName: String = "",
    val restaurantAddress: String = "",
    val restaurantLocation: GeoPoint? = null,
    val deliveryAddress: String = "",
    val deliveryLocation: GeoPoint = GeoPoint(11.5903, 43.1425),
    val items: List<OrderItem> = emptyList(),
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val total: Double = 0.0,
    // Statut top-level (pending/accepted/preparing/ready/delivering/completed/cancelled)
    val status: String = "",
    // Statut détaillé livreur (going_to_restaurant/picked_up/delivered/…)
    val deliveryStatus: String? = null,
    val deliveryDriverId: String? = null,
    val deliveryDriverName: String? = null,
    val deliveryPhotoUrl: String? = null,
    val driverEarnings: Double = 0.0,
    val notes: String? = null,
    val assignedAt: Long? = null,
    val pickedUpAt: Long? = null,
    val deliveredAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val totalFormatted: String get() = "${total.toInt()} FDJ"
    val driverEarningsFormatted: String get() = "${driverEarnings.toInt()} FDJ"
    val totalItems: Int get() = items.sumOf { it.quantity }

    companion object {
        fun fromDocument(doc: DocumentSnapshot): Order? {
            val data = doc.data ?: return null
            @Suppress("UNCHECKED_CAST")
            val rawItems = data["items"] as? List<Map<String, Any?>> ?: emptyList()
            return Order(
                id = doc.id,
                userId = data["userId"] as? String ?: "",
                userName = (data["userName"] as? String).takeIf { !it.isNullOrBlank() }
                    ?: (data["customerName"] as? String) ?: "",
                userPhone = (data["userPhone"] as? String).takeIf { !it.isNullOrBlank() }
                    ?: (data["customerPhone"] as? String) ?: "",
                restaurantId = data["restaurantId"] as? String ?: "",
                restaurantName = data["restaurantName"] as? String ?: "",
                restaurantAddress = data["restaurantAddress"] as? String ?: "",
                restaurantLocation = data["restaurantLocation"] as? GeoPoint,
                deliveryAddress = data["deliveryAddress"] as? String ?: "",
                deliveryLocation = data["deliveryLocation"] as? GeoPoint
                    ?: GeoPoint(11.5903, 43.1425),
                items = rawItems.map { OrderItem.fromMap(it) },
                subtotal = (data["subtotal"] as? Double) ?: (data["subtotal"] as? Long)?.toDouble() ?: 0.0,
                deliveryFee = (data["deliveryFee"] as? Double) ?: (data["deliveryFee"] as? Long)?.toDouble() ?: 0.0,
                total = (data["total"] as? Double) ?: (data["total"] as? Long)?.toDouble() ?: 0.0,
                status = data[FirebaseFields.STATUS] as? String ?: "",
                deliveryStatus = data[FirebaseFields.DELIVERY_STATUS] as? String,
                deliveryDriverId = data[FirebaseFields.DELIVERY_DRIVER_ID] as? String,
                deliveryDriverName = data[FirebaseFields.DELIVERY_DRIVER_NAME] as? String,
                deliveryPhotoUrl = data[FirebaseFields.DELIVERY_PHOTO_URL] as? String,
                driverEarnings = (data["driverEarnings"] as? Double) ?: (data["driverEarnings"] as? Long)?.toDouble() ?: 0.0,
                notes = data["notes"] as? String,
                assignedAt = (data[FirebaseFields.ASSIGNED_AT] as? Timestamp)?.toDate()?.time,
                pickedUpAt = (data[FirebaseFields.PICKED_UP_AT] as? Timestamp)?.toDate()?.time,
                deliveredAt = (data[FirebaseFields.DELIVERED_AT] as? Timestamp)?.toDate()?.time,
                createdAt = (data[FirebaseFields.CREATED_AT] as? Timestamp)?.toDate()?.time ?: 0L,
                updatedAt = (data[FirebaseFields.UPDATED_AT] as? Timestamp)?.toDate()?.time ?: 0L,
            )
        }
    }
}
