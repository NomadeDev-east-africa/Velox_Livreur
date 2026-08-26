package com.example.velox_livreur

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.example.velox_livreur.core.utils.FcmTokenSynchronizer
import com.example.velox_livreur.core.utils.NotificationHelper
import com.example.velox_livreur.core.utils.PermissionHelper
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.navigation.Routes
import com.example.velox_livreur.navigation.VeloxNavGraph
import com.example.velox_livreur.ui.theme.VeloxTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var tokenSynchronizer: FcmTokenSynchronizer

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Results handled by PermissionHelper checks at point of use */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Évite le voile translucide que le système ajoute par défaut derrière une barre de
        // navigation personnalisée (CockpitBottomNav) en edge-to-edge.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        // Permet à l'app d'apparaître sur l'écran de verrouillage et d'allumer l'écran
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val isLoggedIn = authRepository.currentUid != null
        val openOrders = intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_ORDERS, false)

        val startDestination = when {
            !isLoggedIn -> Routes.LOGIN
            openOrders -> Routes.AVAILABLE_ORDERS
            else -> Routes.HOME
        }

        setContent {
            VeloxTheme {
                VeloxNavGraph(startDestination = startDestination)
            }
        }

        requestMissingPermissions()

        // Le token FCM peut avoir changé sans que onNewToken nous parvienne
        // (données effacées, restauration, expiration…) : on le réaligne à chaque
        // démarrage, sinon seule une reconnexion manuelle le corrige.
        lifecycleScope.launch { tokenSynchronizer.syncCurrentToken() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // Géré par NavGraph via launchSingleTop
    }

    private fun requestMissingPermissions() {
        val missing = PermissionHelper.allRequired.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
