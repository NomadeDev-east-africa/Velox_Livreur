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
    val sauces: List<String> = emptyList(),
    val extras: List<String> = emptyList(),
) {
    val total: Double get() = price * quantity
    val totalFormatted: String get() = "${total.toInt()} FDJ"

    companion object {
        private fun extractStringList(map: Map<String, Any?>, key: String): List<String> {
            val raw = map[key] as? List<*> ?: return emptyList()
            return raw.mapNotNull { entry ->
                when (entry) {
                    is String -> entry
                    is Map<*, *> -> entry["name"] as? String
                    else -> null
                }
            }
        }

        fun fromMap(map: Map<String, Any?>): OrderItem = OrderItem(
            id = map["id"] as? String ?: "",
            name = map["name"] as? String ?: "",
            price = (map["price"] as? Double) ?: (map["price"] as? Long)?.toDouble() ?: 0.0,
            quantity = (map["quantity"] as? Long)?.toInt() ?: 1,
            imageUrl = map["imageUrl"] as? String,
            notes = map["notes"] as? String,
            sauces = extractStringList(map, "sauces"),
            extras = extractStringList(map, "extras"),
        )
    }
}
