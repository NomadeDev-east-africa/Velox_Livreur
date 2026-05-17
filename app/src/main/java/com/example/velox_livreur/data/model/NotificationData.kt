package com.example.velox_livreur.data.model

import com.example.velox_livreur.core.utils.NotificationDataKeys
import com.google.firebase.firestore.GeoPoint

data class NotificationData(
    val orderType: String = "food",
    val restaurantName: String = "",
    val pickupAddress: String = "",
    val deliveryAddress: String = "",
    val deliveryLocation: GeoPoint = GeoPoint(11.5903, 43.1425),
    val customerName: String = "",
    val customerPhone: String = "",
    val total: Int = 0,
    val estimatedDistance: Int? = null,
    val estimatedTime: Int? = null,
) {
    val totalFormatted: String get() = "$total FDJ"
    val distanceFormatted: String get() = estimatedDistance?.let { "$it km" } ?: ""
    val timeFormatted: String get() = estimatedTime?.let { "$it min" } ?: ""

    companion object {
        fun fromMap(map: Map<String, Any?>): NotificationData = NotificationData(
            orderType = map[NotificationDataKeys.ORDER_TYPE] as? String ?: "food",
            restaurantName = map[NotificationDataKeys.RESTAURANT_NAME] as? String ?: "",
            pickupAddress = map[NotificationDataKeys.PICKUP_ADDRESS] as? String ?: "",
            deliveryAddress = map[NotificationDataKeys.DELIVERY_ADDRESS] as? String ?: "",
            deliveryLocation = map[NotificationDataKeys.DELIVERY_LOCATION] as? GeoPoint
                ?: GeoPoint(11.5903, 43.1425),
            customerName = map[NotificationDataKeys.CUSTOMER_NAME] as? String ?: "",
            customerPhone = map[NotificationDataKeys.CUSTOMER_PHONE] as? String ?: "",
            total = (map[NotificationDataKeys.TOTAL] as? Long)?.toInt()
                ?: (map[NotificationDataKeys.TOTAL] as? Int) ?: 0,
            estimatedDistance = (map[NotificationDataKeys.ESTIMATED_DISTANCE] as? Long)?.toInt(),
            estimatedTime = (map[NotificationDataKeys.ESTIMATED_TIME] as? Long)?.toInt(),
        )
    }
}
