package com.example.velox_livreur.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.core.utils.AppConfig
import com.example.velox_livreur.core.utils.AppPreferences
import com.example.velox_livreur.core.utils.LocationServiceManager
import com.example.velox_livreur.core.utils.LocationStateProvider
import com.example.velox_livreur.data.model.AcceptOrderResult
import com.example.velox_livreur.data.model.AcceptOrderState
import com.example.velox_livreur.data.model.Livreur
import com.example.velox_livreur.data.model.LivreurNotification
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.LivreurRepository
import com.example.velox_livreur.domain.repository.NotificationRepository
import com.example.velox_livreur.domain.repository.OrderRepository
import androidx.compose.runtime.Stable
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@Stable
data class HomeUiState(
    val livreur: Livreur? = null,
    val activeOrder: Order? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val restoredOrderId: String? = null,
    val isLocationEnabled: Boolean = true,
    val showLocationRequiredDialog: Boolean = false,
    val pendingNewOrder: LivreurNotification? = null,
    val acceptState: AcceptOrderState = AcceptOrderState.IDLE,
    val acceptedOrderId: String? = null,
    val showAlreadyTakenDialog: Boolean = false,
) {
    /** Bandeau affiché quand le livreur est en ligne mais que le GPS du téléphone est coupé. */
    val showLocationDisabledBanner: Boolean
        get() = (livreur?.isOnline == true) && !isLocationEnabled
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val livreurRepository: LivreurRepository,
    private val orderRepository: OrderRepository,
    private val notificationRepository: NotificationRepository,
    private val prefs: AppPreferences,
    private val locationServiceManager: LocationServiceManager,
    private val locationStateProvider: LocationStateProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val uid: String? get() = authRepository.currentUid

    // null = pas encore observé (permet de réagir à l'état initial)
    private var lastOnlineState: Boolean? = null

    // Dernière liste de commandes disponibles reçue (pour recalculer la pop-up).
    private var availableNotifications: List<LivreurNotification> = emptyList()
    // Notifications déjà écartées localement (refus) pour éviter tout re-affichage.
    private val dismissedNotificationIds = mutableSetOf<String>()

    init {
        observeLivreur()
        observeActiveOrder()
        observeLocationEnabled()
        observeNewOrders()
        checkCrashRecovery()
    }

    private fun observeLivreur() {
        val uid = uid ?: return
        livreurRepository.observeLivreur(uid)
            .distinctUntilChanged()
            .onEach { livreur ->
                _uiState.value = _uiState.value.copy(livreur = livreur, isLoading = false)
                reactToOnlineChange(livreur?.isOnline == true)
                refreshPendingNewOrder()
            }
            .launchIn(viewModelScope)
    }

    private fun observeActiveOrder() {
        val uid = uid ?: return
        orderRepository.observeActiveOrder(uid)
            .distinctUntilChanged()
            .onEach { order ->
                _uiState.value = _uiState.value.copy(activeOrder = order)
                prefs.saveCurrentOrderId(order?.id)
            }
            .launchIn(viewModelScope)
    }

    private fun observeLocationEnabled() {
        locationStateProvider.locationEnabledFlow
            .distinctUntilChanged()
            .onEach { enabled ->
                _uiState.value = _uiState.value.copy(isLocationEnabled = enabled)
                if (!enabled) onLocationDisabled()
            }
            .launchIn(viewModelScope)
    }

    /** GPS coupé : si le livreur était disponible, on le retire automatiquement. */
    private fun onLocationDisabled() {
        val uid = uid ?: return
        val current = _uiState.value.livreur ?: return
        if (!current.isAvailable) return
        viewModelScope.launch {
            runCatching { livreurRepository.updateAvailability(uid, false) }
                .onFailure { e -> FirebaseCrashlytics.getInstance().recordException(e) }
        }
    }

    private fun observeNewOrders() {
        val uid = uid ?: return
        notificationRepository.observeAvailableNotifications(uid)
            .distinctUntilChanged()
            .onEach { list ->
                availableNotifications = list
                refreshPendingNewOrder()
            }
            .launchIn(viewModelScope)
    }

    /**
     * Choisit la commande à présenter en pop-up : la plus récente, non expirée (TTL 5h),
     * non écartée localement, uniquement si le livreur peut accepter des commandes.
     */
    private fun refreshPendingNewOrder() {
        val canAccept = _uiState.value.livreur?.canAcceptOrders == true
        if (!canAccept) {
            if (_uiState.value.pendingNewOrder != null) {
                _uiState.value = _uiState.value.copy(pendingNewOrder = null)
            }
            return
        }
        val cutoff = System.currentTimeMillis() - AppConfig.NOTIFICATION_TTL_MILLIS
        val next = availableNotifications
            .filter { it.id !in dismissedNotificationIds }
            .filter { it.createdAt == 0L || it.createdAt >= cutoff }
            .maxByOrNull { it.createdAt }
        if (_uiState.value.pendingNewOrder?.id != next?.id) {
            _uiState.value = _uiState.value.copy(pendingNewOrder = next)
        }
    }

    private fun reactToOnlineChange(isNowOnline: Boolean) {
        if (lastOnlineState == isNowOnline) return
        lastOnlineState = isNowOnline
        if (isNowOnline) locationServiceManager.start()
        else locationServiceManager.stop()
    }

    private fun checkCrashRecovery() {
        viewModelScope.launch {
            val savedOrderId = prefs.currentOrderId.first()
            if (savedOrderId != null) {
                _uiState.value = _uiState.value.copy(restoredOrderId = savedOrderId)
            }
        }
    }

    fun consumeRestoredOrder() {
        _uiState.value = _uiState.value.copy(restoredOrderId = null)
    }

    fun toggleOnline() {
        val uid = uid ?: return
        val current = _uiState.value.livreur ?: return
        viewModelScope.launch {
            runCatching {
                val goingOnline = !current.isOnline
                livreurRepository.updateOnlineStatus(uid, goingOnline)
                if (!goingOnline && current.isAvailable) {
                    livreurRepository.updateAvailability(uid, false)
                }
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun toggleAvailable() {
        val uid = uid ?: return
        val current = _uiState.value.livreur ?: return
        if (!current.isOnline) return
        // Passage à "disponible" bloqué si le GPS du téléphone est éteint.
        if (!current.isAvailable && !locationStateProvider.isLocationEnabled()) {
            _uiState.value = _uiState.value.copy(showLocationRequiredDialog = true)
            return
        }
        viewModelScope.launch {
            runCatching {
                livreurRepository.updateAvailability(uid, !current.isAvailable)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun dismissLocationRequiredDialog() {
        _uiState.value = _uiState.value.copy(showLocationRequiredDialog = false)
    }

    fun acceptNewOrder() {
        val uid = uid ?: return
        val notification = _uiState.value.pendingNewOrder ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(acceptState = AcceptOrderState.ACCEPTING)

            val livreur = livreurRepository.getLivreur(uid)
            if (livreur == null || !livreur.canAcceptOrders) {
                _uiState.value = _uiState.value.copy(
                    acceptState = AcceptOrderState.ERROR,
                    error = "Vous n'êtes pas disponible pour accepter des commandes",
                )
                return@launch
            }

            val result = runCatching {
                orderRepository.acceptOrder(
                    orderId = notification.orderId,
                    livreurId = uid,
                    livreurName = livreur.name,
                    notificationId = notification.id,
                )
            }.getOrElse { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(
                    acceptState = AcceptOrderState.ERROR,
                    error = e.message ?: "Erreur lors de l'acceptation",
                )
                return@launch
            }

            when (result) {
                is AcceptOrderResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        acceptState = AcceptOrderState.SUCCESS,
                        acceptedOrderId = result.orderId,
                        pendingNewOrder = null,
                    )
                }
                is AcceptOrderResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        acceptState = AcceptOrderState.ERROR,
                        error = result.message,
                    )
                }
                is AcceptOrderResult.AlreadyTaken -> {
                    dismissedNotificationIds += notification.id
                    _uiState.value = _uiState.value.copy(
                        acceptState = AcceptOrderState.ERROR,
                        pendingNewOrder = null,
                        showAlreadyTakenDialog = true,
                    )
                    refreshPendingNewOrder()
                }
            }
        }
    }

    fun dismissAlreadyTakenDialog() {
        _uiState.value = _uiState.value.copy(showAlreadyTakenDialog = false)
    }

    fun rejectNewOrder() {
        val notification = _uiState.value.pendingNewOrder ?: return
        dismissedNotificationIds += notification.id
        _uiState.value = _uiState.value.copy(pendingNewOrder = null)
        viewModelScope.launch {
            runCatching {
                notificationRepository.rejectNotification(notification.id)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
            }
        }
        refreshPendingNewOrder()
    }

    fun consumeAcceptedOrder() {
        _uiState.value = _uiState.value.copy(
            acceptState = AcceptOrderState.IDLE,
            acceptedOrderId = null,
        )
    }

    fun signOut(onDone: () -> Unit) {
        val uid = uid ?: return
        viewModelScope.launch {
            locationServiceManager.stop()
            authRepository.signOut(uid)
            prefs.clearAll()
            FirebaseCrashlytics.getInstance().setUserId("")
            onDone()
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null, acceptState = AcceptOrderState.IDLE)
    }
}
