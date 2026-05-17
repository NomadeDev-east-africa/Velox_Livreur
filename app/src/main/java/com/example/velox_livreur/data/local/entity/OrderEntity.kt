package com.example.velox_livreur.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.data.model.OrderItem
import com.google.firebase.firestore.GeoPoint
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userName: String,
    val userPhone: String,
    val restaurantId: String,
    val restaurantName: String,
    val restaurantAddress: String,
    val restaurantLat: Double?,
    val restaurantLng: Double?,
    val deliveryAddress: String,
    val deliveryLat: Double,
    val deliveryLng: Double,
    val itemsJson: String,
    val subtotal: Double,
    val deliveryFee: Double,
    val total: Double,
    val status: String,
    val deliveryStatus: String?,
    val deliveryDriverId: String?,
    val deliveryDriverName: String?,
    val driverEarnings: Double,
    val notes: String?,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toDomain(): Order = Order(
        id = id,
        userId = userId,
        userName = userName,
        userPhone = userPhone,
        restaurantId = restaurantId,
        restaurantName = restaurantName,
        restaurantAddress = restaurantAddress,
        restaurantLocation = if (restaurantLat != null && restaurantLng != null)
            GeoPoint(restaurantLat, restaurantLng) else null,
        deliveryAddress = deliveryAddress,
        deliveryLocation = GeoPoint(deliveryLat, deliveryLng),
        items = Json.decodeFromString(itemsJson),
        subtotal = subtotal,
        deliveryFee = deliveryFee,
        total = total,
        status = status,
        deliveryStatus = deliveryStatus,
        deliveryDriverId = deliveryDriverId,
        deliveryDriverName = deliveryDriverName,
        driverEarnings = driverEarnings,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromDomain(order: Order): OrderEntity = OrderEntity(
            id = order.id,
            userId = order.userId,
            userName = order.userName,
            userPhone = order.userPhone,
            restaurantId = order.restaurantId,
            restaurantName = order.restaurantName,
            restaurantAddress = order.restaurantAddress,
            restaurantLat = order.restaurantLocation?.latitude,
            restaurantLng = order.restaurantLocation?.longitude,
            deliveryAddress = order.deliveryAddress,
            deliveryLat = order.deliveryLocation.latitude,
            deliveryLng = order.deliveryLocation.longitude,
            itemsJson = Json.encodeToString(order.items),
            subtotal = order.subtotal,
            deliveryFee = order.deliveryFee,
            total = order.total,
            status = order.status,
            deliveryStatus = order.deliveryStatus,
            deliveryDriverId = order.deliveryDriverId,
            deliveryDriverName = order.deliveryDriverName,
            driverEarnings = order.driverEarnings,
            notes = order.notes,
            createdAt = order.createdAt,
            updatedAt = order.updatedAt,
        )
    }
}
