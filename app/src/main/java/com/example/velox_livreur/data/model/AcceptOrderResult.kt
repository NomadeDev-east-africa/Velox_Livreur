package com.example.velox_livreur.data.model

sealed class AcceptOrderResult {
    data class Success(val orderId: String) : AcceptOrderResult()
    data class Error(val message: String) : AcceptOrderResult()

    // Course déjà récupérée par un autre livreur entre l'affichage et le clic
    // (ou déjà passée à un statut ne correspondant plus à READY). Distingué de
    // Error : les règles Firestore refusent la lecture d'une commande dont
    // deliveryDriverId n'est plus le nôtre, donc ce cas remonte en
    // PERMISSION_DENIED plutôt qu'en échec "propre" de la transaction.
    data object AlreadyTaken : AcceptOrderResult()
}

enum class AcceptOrderState {
    IDLE,
    ACCEPTING,
    LOADING_ORDER,
    SUCCESS,
    ERROR,
}
