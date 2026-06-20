package com.example.velox_livreur.ui.active

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.velox_livreur.core.utils.AppPreferences
import com.example.velox_livreur.core.utils.DeliveryStatus
import com.example.velox_livreur.core.utils.LocationHelper
import com.example.velox_livreur.core.utils.OrderStatus
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.domain.repository.AuthRepository
import com.example.velox_livreur.domain.repository.OrderRepository
import com.example.velox_livreur.domain.repository.StorageRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

enum class DeliveryPhase {
    GOING_TO_RESTAURANT,
    DELIVERING,
    COMPLETED,
}

data class DeliveryUiState(
    val order: Order? = null,
    val phase: DeliveryPhase = DeliveryPhase.GOING_TO_RESTAURANT,
    val isLoading: Boolean = true,
    val isUpdating: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val error: String? = null,
    val isCompleted: Boolean = false,
    val showCancelDialog: Boolean = false,
    val driverLocation: android.location.Location? = null,
    val routePoints: List<Pair<Double, Double>> = emptyList(),
)

@HiltViewModel
class DeliveryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val orderRepository: OrderRepository,
    private val storageRepository: StorageRepository,
    private val prefs: AppPreferences,
    private val locationHelper: LocationHelper,
) : ViewModel() {

    private val orderId: String = checkNotNull(savedStateHandle["orderId"])

    private val _uiState = MutableStateFlow(DeliveryUiState())
    val uiState: StateFlow<DeliveryUiState> = _uiState.asStateFlow()

    private val uid: String? get() = authRepository.currentUid

    private var routeJob: Job? = null
    private var lastRouteFetchMs = 0L

    init {
        observeOrder()
        startLocationLoop()
    }

    private fun observeOrder() {
        orderRepository.observeOrder(orderId)
            .distinctUntilChanged()
            .onEach { order ->
                if (order == null) {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    return@onEach
                }
                val prevPhase = _uiState.value.phase
                val phase = resolvePhase(order)
                _uiState.value = _uiState.value.copy(
                    order = order,
                    phase = phase,
                    isLoading = false,
                    isCompleted = phase == DeliveryPhase.COMPLETED,
                )
                if (phase == DeliveryPhase.COMPLETED) {
                    prefs.saveCurrentOrderId(null)
                }
                if (phase != prevPhase && phase != DeliveryPhase.COMPLETED) {
                    lastRouteFetchMs = 0L  // Force immediate refetch when destination changes
                    _uiState.value.driverLocation?.let { fetchRoute(it) }
                }
            }
            .launchIn(viewModelScope)
    }

    private fun startLocationLoop() {
        locationHelper.locationFlow()
            .debounce(2000)  // ← CORRECTION : attend 2 secondes sans changement avant d'émettre
            .onEach { loc ->
                _uiState.value = _uiState.value.copy(driverLocation = loc)
                if (_uiState.value.order != null && _uiState.value.phase != DeliveryPhase.COMPLETED) {
                    fetchRoute(loc)
                }
            }
            .launchIn(viewModelScope)
    }

    private fun fetchRoute(driverLoc: android.location.Location) {
        val now = System.currentTimeMillis()
        // CORRECTION : 15 secondes → 30 secondes pour réduire les appels réseau
        if (now - lastRouteFetchMs < 30_000L) return
        lastRouteFetchMs = now

        val order = _uiState.value.order ?: return
        val destLat: Double
        val destLng: Double
        when (_uiState.value.phase) {
            DeliveryPhase.GOING_TO_RESTAURANT -> {
                destLat = order.restaurantLocation?.latitude ?: return
                destLng = order.restaurantLocation?.longitude ?: return
            }
            DeliveryPhase.DELIVERING -> {
                destLat = order.deliveryLocation.latitude
                destLng = order.deliveryLocation.longitude
            }
            DeliveryPhase.COMPLETED -> return
        }

        routeJob?.cancel()
        routeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val urlStr = "https://router.project-osrm.org/route/v1/driving/" +
                        "${driverLoc.longitude},${driverLoc.latitude};" +
                        "${destLng},${destLat}" +
                        "?overview=full&geometries=geojson"
                val conn = URL(urlStr).openConnection() as HttpURLConnection
                conn.connectTimeout = 5_000
                conn.readTimeout = 10_000
                conn.setRequestProperty("User-Agent", "VeloxLivreur/1.0")
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()

                if (!isActive) return@runCatching

                val routes = JSONObject(body).getJSONArray("routes")
                if (routes.length() == 0) return@runCatching
                val coords = routes.getJSONObject(0)
                    .getJSONObject("geometry")
                    .getJSONArray("coordinates")
                val points = (0 until coords.length()).map { i ->
                    val c = coords.getJSONArray(i)
                    Pair(c.getDouble(1), c.getDouble(0)) // lat, lng
                }
                _uiState.value = _uiState.value.copy(routePoints = points)
            }
        }
    }

    private fun resolvePhase(order: Order): DeliveryPhase = when {
        order.status == OrderStatus.COMPLETED -> DeliveryPhase.COMPLETED
        order.deliveryStatus == DeliveryStatus.PICKED_UP ||
                order.deliveryStatus == DeliveryStatus.GOING_TO_CLIENT ||
                order.deliveryStatus == DeliveryStatus.AT_CLIENT -> DeliveryPhase.DELIVERING
        else -> DeliveryPhase.GOING_TO_RESTAURANT
    }

    fun markAsPickedUp() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUpdating = true)
            runCatching {
                orderRepository.markAsPickedUp(orderId)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(
                    isUpdating = false,
                    error = e.message ?: "Erreur lors de la mise à jour",
                )
                return@launch
            }
            _uiState.value = _uiState.value.copy(isUpdating = false)
        }
    }

    fun completeDelivery(photoFile: File? = null) {
        val uid = uid ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUpdating = true)

            var photoUrl: String? = null
            if (photoFile != null) {
                _uiState.value = _uiState.value.copy(isUploadingPhoto = true)
                photoUrl = runCatching { storageRepository.uploadDeliveryPhoto(orderId, photoFile) }
                    .onFailure { e ->
                        FirebaseCrashlytics.getInstance().recordException(e)
                        _uiState.value = _uiState.value.copy(
                            isUpdating = false,
                            isUploadingPhoto = false,
                            error = e.message ?: "Erreur lors de l'upload photo",
                        )
                        return@launch
                    }.getOrNull()
                _uiState.value = _uiState.value.copy(isUploadingPhoto = false)
            }

            runCatching {
                orderRepository.completeDelivery(orderId, uid, photoUrl)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                // Nettoyer la photo uploadée si la transaction Firestore a échoué
                photoUrl?.let { runCatching { storageRepository.deletePhoto(it) } }
                _uiState.value = _uiState.value.copy(
                    isUpdating = false,
                    error = e.message ?: "Erreur lors de la finalisation",
                )
            }
            _uiState.value = _uiState.value.copy(isUpdating = false)
        }
    }

    fun cancelDelivery(reason: String) {
        val uid = uid ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUpdating = true, showCancelDialog = false)
            runCatching {
                orderRepository.cancelDelivery(orderId, uid, reason)
                prefs.saveCurrentOrderId(null)
            }.onFailure { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                _uiState.value = _uiState.value.copy(
                    isUpdating = false,
                    error = e.message ?: "Erreur lors de l'annulation",
                )
                return@launch
            }
            // Le stream order va détecter le changement et mettre à jour l'état
            _uiState.value = _uiState.value.copy(isUpdating = false)
        }
    }

    fun showCancelDialog() {
        _uiState.value = _uiState.value.copy(showCancelDialog = true)
    }

    fun hideCancelDialog() {
        _uiState.value = _uiState.value.copy(showCancelDialog = false)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}