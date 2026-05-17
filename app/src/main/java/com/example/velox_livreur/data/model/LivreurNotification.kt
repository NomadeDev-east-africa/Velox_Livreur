package com.example.velox_livreur.data.model

import com.example.velox_livreur.core.utils.FirebaseFields
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

data class LivreurNotification(
    val id: String = "",
    val userId: String = "",
    val type: String = "food_delivery",
    val orderId: String = "",
    val title: String = "",
    val body: String = "",
    val data: NotificationData = NotificationData(),
    val read: Boolean = false,
    val accepted: Boolean = false,
    val rejected: Boolean = false,
    val rejectedAt: Long? = null,
    val createdAt: Long = 0L,
) {
    companion object {
        fun fromDocument(doc: DocumentSnapshot): LivreurNotification? {
            val raw = doc.data ?: return null
            @Suppress("UNCHECKED_CAST")
            val dataMap = raw[FirebaseFields.DATA] as? Map<String, Any?> ?: emptyMap()
            return LivreurNotification(
                id = doc.id,
                userId = raw[FirebaseFields.USER_ID] as? String ?: "",
                type = raw[FirebaseFields.TYPE] as? String ?: "food_delivery",
                orderId = raw[FirebaseFields.ORDER_ID] as? String ?: "",
                title = raw["title"] as? String ?: "",
                body = raw["body"] as? String ?: "",
                data = NotificationData.fromMap(dataMap),
                read = raw[FirebaseFields.READ] as? Boolean ?: false,
                accepted = raw[FirebaseFields.ACCEPTED] as? Boolean ?: false,
                rejected = raw[FirebaseFields.REJECTED] as? Boolean ?: false,
                rejectedAt = (raw[FirebaseFields.REJECTED_AT] as? Timestamp)?.toDate()?.time,
                createdAt = (raw[FirebaseFields.CREATED_AT] as? Timestamp)?.toDate()?.time ?: 0L,
            )
        }
    }
}
