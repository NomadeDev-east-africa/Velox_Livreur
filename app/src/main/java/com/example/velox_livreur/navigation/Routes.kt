package com.example.velox_livreur.navigation

object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val AVAILABLE_ORDERS = "available_orders"
    const val DELIVERY = "delivery/{orderId}"

    fun delivery(orderId: String) = "delivery/$orderId"
}
