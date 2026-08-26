package com.example.velox_livreur.core.utils

object FirebaseCollections {
    const val LIVREURS = "livreurs"
    const val ORDERS = "orders"
    const val LIVREUR_NOTIFICATIONS = "livreurNotifications"
    const val USERS = "users"
    const val RESTAURANTS = "restaurants"
}

object FirebaseFields {
    // Livreur
    const val IS_AVAILABLE = "isAvailable"
    const val IS_ONLINE = "isOnline"
    const val IS_ACTIVE = "isActive"
    const val CURRENT_LOCATION = "currentLocation"
    const val LOCATION_ACCURACY = "locationAccuracy"
    const val CURRENT_ORDER_ID = "currentOrderId"
    const val NAME = "name"
    const val PHONE = "phone"
    const val EMAIL = "email"
    const val PHOTO_URL = "photoUrl"
    const val VEHICLE_TYPE = "vehicleType"
    const val LICENSE_PLATE = "licensePlate"
    const val FCM_TOKEN = "fcmToken"
    const val FCM_TOKEN_UPDATED_AT = "fcmTokenUpdatedAt"
    const val TOTAL_DELIVERIES = "totalDeliveries"
    const val TOTAL_EARNINGS = "totalEarnings"
    const val RATING = "rating"
    const val LAST_ACTIVE_AT = "lastActiveAt"

    // Commande
    const val STATUS = "status"
    const val DELIVERY_STATUS = "deliveryStatus"
    const val DELIVERY_DRIVER_ID = "deliveryDriverId"
    const val DELIVERY_DRIVER_NAME = "deliveryDriverName"
    const val DELIVERY_PHOTO_URL = "deliveryPhotoUrl"
    const val DRIVER_EARNINGS = "driverEarnings"
    const val ASSIGNED_AT = "assignedAt"
    const val PICKED_UP_AT = "pickedUpAt"
    const val DELIVERED_AT = "deliveredAt"
    const val CANCELLED_AT = "cancelledAt"
    const val CANCELLED_BY = "cancelledBy"
    const val CANCELLATION_REASON = "cancellationReason"
    const val CREATED_AT = "createdAt"
    const val UPDATED_AT = "updatedAt"

    // Notification
    const val USER_ID = "userId"
    const val ORDER_ID = "orderId"
    const val TYPE = "type"
    const val ACCEPTED = "accepted"
    const val REJECTED = "rejected"
    const val REJECTED_AT = "rejectedAt"
    const val READ = "read"
    const val DATA = "data"
}

// Statuts top-level de la commande (champ "status")
object OrderStatus {
    const val PENDING = "pending"
    const val ACCEPTED = "accepted"
    const val PREPARING = "preparing"
    const val READY = "ready"
    const val DELIVERING = "delivering"
    const val COMPLETED = "completed"
    const val CANCELLED = "cancelled"
}

// Statuts de suivi détaillé livreur (champ "deliveryStatus")
object DeliveryStatus {
    const val GOING_TO_RESTAURANT = "going_to_restaurant"
    const val AT_RESTAURANT = "at_restaurant"
    const val PICKED_UP = "picked_up"
    const val GOING_TO_CLIENT = "going_to_client"
    const val AT_CLIENT = "at_client"
    const val DELIVERED = "delivered"
    const val FAILED = "failed"
}

// Clés du data map dans livreurNotifications (snake_case — tel que stocké en Firestore)
object NotificationDataKeys {
    const val ORDER_TYPE = "order_type"
    const val RESTAURANT_NAME = "restaurant_name"
    const val PICKUP_ADDRESS = "pickup_address"
    const val DELIVERY_ADDRESS = "delivery_address"
    const val DELIVERY_LOCATION = "delivery_location"
    const val CUSTOMER_NAME = "customer_name"
    const val CUSTOMER_PHONE = "customer_phone"
    const val TOTAL = "total"
    const val ESTIMATED_DISTANCE = "estimated_distance"
    const val ESTIMATED_TIME = "estimated_time"
}

object VehicleType {
    const val MOTO = "moto"
    const val VELO = "velo"
}

object AppConfig {
    const val BASE_EARNINGS_PER_DELIVERY = 500.0  // FDJ
    const val GPS_UPDATE_INTERVAL_SECONDS = 10L
    const val GPS_DISTANCE_FILTER_METERS = 10f
    const val GPS_ARRIVAL_THRESHOLD_METERS = 50f
    const val RETRY_MAX_ATTEMPTS = 3
    const val RETRY_INITIAL_DELAY_MS = 500L
    const val NOTIFICATION_LIMIT = 20
    const val HISTORY_LIMIT = 50

    // Durée de vie d'une commande disponible : au-delà, elle disparaît de la liste
    // livreur et son document livreurNotifications est supprimé.
    const val NOTIFICATION_TTL_MILLIS = 5L * 60L * 60L * 1000L  // 5 heures
}

object StoragePaths {
    fun profilePhoto(livreurId: String, timestamp: Long) =
        "livreurs/$livreurId/profile_$timestamp.jpg"

    fun deliveryPhoto(orderId: String, timestamp: Long) =
        "delivery_photos/delivery_${orderId}_$timestamp.jpg"
}

object DataStoreKeys {
    const val CURRENT_ORDER_ID = "current_order_id"
    const val LIVREUR_ID = "livreur_id"

    // Token FCM reçu alors qu'aucune session n'était active (ou dont l'écriture
    // Firestore a échoué) : rejoué au prochain démarrage authentifié.
    const val PENDING_FCM_TOKEN = "pending_fcm_token"
}
