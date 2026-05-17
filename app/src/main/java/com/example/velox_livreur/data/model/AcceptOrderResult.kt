package com.example.velox_livreur.data.model

sealed class AcceptOrderResult {
    data class Success(val orderId: String) : AcceptOrderResult()
    data class Error(val message: String) : AcceptOrderResult()
}

enum class AcceptOrderState {
    IDLE,
    ACCEPTING,
    LOADING_ORDER,
    SUCCESS,
    ERROR,
}
