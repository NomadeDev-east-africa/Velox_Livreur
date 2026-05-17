package com.example.velox_livreur.data.model

import com.example.velox_livreur.core.utils.FirebaseFields
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.GeoPoint

data class Livreur(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val vehicleType: String = "moto",
    val licensePlate: String = "",
    val vehicleBrand: String? = null,
    val vehicleModel: String? = null,
    val vehicleYear: Int? = null,
    val vehicleColor: String? = null,
    val isActive: Boolean = true,
    val isOnline: Boolean = false,
    val isAvailable: Boolean = false,
    val currentLocation: GeoPoint? = null,
    val currentOrderId: String? = null,
    val totalDeliveries: Int = 0,
    val rating: Double = 5.0,
    val totalEarnings: Double = 0.0,
    val fcmToken: String = "",
    val createdAt: Long = 0L,
    val lastActiveAt: Long? = null,
    val updatedAt: Long = 0L,
) {
    val canAcceptOrders: Boolean
        get() = isActive && isOnline && isAvailable && currentOrderId == null

    val statusLabel: String
        get() = when {
            !isActive -> "Inactif"
            isOnline && isAvailable -> "Disponible"
            isOnline && currentOrderId != null -> "En livraison"
            isOnline -> "Occupé"
            else -> "Hors ligne"
        }

    val totalEarningsFormatted: String
        get() = "${totalEarnings.toInt()} FDJ"

    val ratingFormatted: String
        get() = "%.1f".format(rating)

    companion object {
        fun fromDocument(doc: DocumentSnapshot): Livreur? {
            val data = doc.data ?: return null
            return Livreur(
                id = doc.id,
                name = data[FirebaseFields.NAME] as? String ?: "",
                phone = data[FirebaseFields.PHONE] as? String ?: "",
                email = data[FirebaseFields.EMAIL] as? String,
                photoUrl = data[FirebaseFields.PHOTO_URL] as? String,
                vehicleType = data[FirebaseFields.VEHICLE_TYPE] as? String ?: "moto",
                licensePlate = data[FirebaseFields.LICENSE_PLATE] as? String ?: "",
                vehicleBrand = data["vehicleBrand"] as? String,
                vehicleModel = data["vehicleModel"] as? String,
                vehicleYear = (data["vehicleYear"] as? Long)?.toInt(),
                vehicleColor = data["vehicleColor"] as? String,
                isActive = data[FirebaseFields.IS_ACTIVE] as? Boolean ?: true,
                isOnline = data[FirebaseFields.IS_ONLINE] as? Boolean ?: false,
                isAvailable = data[FirebaseFields.IS_AVAILABLE] as? Boolean ?: false,
                currentLocation = data[FirebaseFields.CURRENT_LOCATION] as? GeoPoint,
                currentOrderId = data[FirebaseFields.CURRENT_ORDER_ID] as? String,
                totalDeliveries = (data[FirebaseFields.TOTAL_DELIVERIES] as? Long)?.toInt() ?: 0,
                rating = (data[FirebaseFields.RATING] as? Double) ?: 5.0,
                totalEarnings = (data[FirebaseFields.TOTAL_EARNINGS] as? Double) ?: 0.0,
                fcmToken = data[FirebaseFields.FCM_TOKEN] as? String ?: "",
                createdAt = (data[FirebaseFields.CREATED_AT] as? Timestamp)?.toDate()?.time ?: 0L,
                lastActiveAt = (data[FirebaseFields.LAST_ACTIVE_AT] as? Timestamp)?.toDate()?.time,
                updatedAt = (data[FirebaseFields.UPDATED_AT] as? Timestamp)?.toDate()?.time ?: 0L,
            )
        }
    }
}
