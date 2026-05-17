package com.example.velox_livreur.data.model

import kotlinx.serialization.Serializable

@Serializable
data class OrderItem(
    val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Int = 1,
    val imageUrl: String? = null,
    val notes: String? = null,
) {
    val total: Double get() = price * quantity
    val totalFormatted: String get() = "${total.toInt()} FDJ"

    companion object {
        fun fromMap(map: Map<String, Any?>): OrderItem = OrderItem(
            id = map["id"] as? String ?: "",
            name = map["name"] as? String ?: "",
            price = (map["price"] as? Double) ?: (map["price"] as? Long)?.toDouble() ?: 0.0,
            quantity = (map["quantity"] as? Long)?.toInt() ?: 1,
            imageUrl = map["imageUrl"] as? String,
            notes = map["notes"] as? String,
        )
    }
}
