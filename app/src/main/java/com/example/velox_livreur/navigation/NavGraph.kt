package com.example.velox_livreur.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.velox_livreur.ui.active.DeliveryScreen
import com.example.velox_livreur.ui.auth.LoginScreen
import com.example.velox_livreur.ui.home.HomeScreen
import com.example.velox_livreur.ui.orders.AvailableOrdersScreen

@Composable
fun VeloxNavGraph(
    startDestination: String,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController = navController, startDestination = startDestination) {

        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToAvailableOrders = {
                    navController.navigate(Routes.AVAILABLE_ORDERS)
                },
                onNavigateToDelivery = { orderId ->
                    navController.navigate(Routes.delivery(orderId)) {
                        launchSingleTop = true
                    }
                },
                onLogout = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.AVAILABLE_ORDERS) {
            AvailableOrdersScreen(
                onBack = { navController.popBackStack() },
                onOrderAccepted = { orderId ->
                    navController.navigate(Routes.delivery(orderId)) {
                        popUpTo(Routes.HOME)
                    }
                },
            )
        }

        composable(
            route = Routes.DELIVERY,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType }),
        ) {
            DeliveryScreen(
                onDelivered = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                    }
                },
                onCancelled = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                    }
                },
            )
        }
    }
}
