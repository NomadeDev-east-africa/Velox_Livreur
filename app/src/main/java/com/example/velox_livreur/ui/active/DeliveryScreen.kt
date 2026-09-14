package com.example.velox_livreur.ui.active

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.ui.components.StatusChip
import com.example.velox_livreur.ui.theme.BleuNomade
import com.example.velox_livreur.ui.theme.ColorError
import com.example.velox_livreur.ui.theme.ColorSuccess
import com.example.velox_livreur.ui.theme.OrangeNomade
import com.example.velox_livreur.ui.theme.TextSecondary
import com.example.velox_livreur.ui.map.LatLng
import com.example.velox_livreur.ui.map.VeloxMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryScreen(
    onDelivered: () -> Unit,
    onCancelled: () -> Unit,
    viewModel: DeliveryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.isCompleted) {
        if (uiState.isCompleted) onDelivered()
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    // Vérifier si la commande a été annulée (deliveryDriverId devient null)
    LaunchedEffect(uiState.order?.deliveryDriverId) {
        if (uiState.order != null && uiState.order!!.deliveryDriverId == null) {
            onCancelled()
        }
    }

    // Mode navigation plein écran (livreur → client). Réinitialisé hors phase de livraison.
    var isNavigating by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.phase) {
        if (uiState.phase != DeliveryPhase.DELIVERING) isNavigating = false
    }

    // Retour système intercepté : sans ce handler, Compose Navigation fait un popBackStack()
    // silencieux qui saute cancelDelivery()/completeDelivery() — la commande reste "delivering"
    // et le livreur "currentOrderId" en Firestore, ce qui masque indéfiniment les commandes
    // disponibles (Livreur.canAcceptOrders) sans qu'aucune annulation n'ait été faite.
    BackHandler {
        if (isNavigating) isNavigating = false else viewModel.showCancelDialog()
    }

    Scaffold(
        topBar = {
            if (!isNavigating) {
                TopAppBar(
                    title = {
                        Column {
                            Text("Livraison en cours", style = MaterialTheme.typography.titleMedium)
                            uiState.order?.let {
                                StatusChip(it.status, it.deliveryStatus)
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.showCancelDialog() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Annuler")
                        }
                    },
                    actions = {
                        // Appel client rapide
                        uiState.order?.userPhone?.let { phone ->
                            IconButton(onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                )
                            }) {
                                Icon(Icons.Default.Call, contentDescription = "Appeler le client", tint = ColorSuccess)
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = OrangeNomade)
            }
            return@Scaffold
        }

        val order = uiState.order ?: return@Scaffold

        if (isNavigating) {
            // Pas de .padding(innerPadding) ici : la carte doit rester vraiment plein écran
            // (sous les barres système), c'est tout l'intérêt du mode navigation. Les
            // contrôles (overlays haut/bas) appliquent leurs propres insets individuellement
            // à l'intérieur de FullScreenNavigationMap — cf. skill edge-to-edge.
            FullScreenNavigationMap(
                order = order,
                driverLocation = uiState.driverLocation,
                routePoints = uiState.routePoints,
                isUpdating = uiState.isUpdating,
                onStopNavigation = { isNavigating = false },
                onComplete = { viewModel.completeDelivery() },
                modifier = Modifier.fillMaxSize(),
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            // Barre de progression si upload en cours
            if (uiState.isUploadingPhoto) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = OrangeNomade,
                )
            }

            DeliveryMap(
                order = order,
                phase = uiState.phase,
                driverLocation = uiState.driverLocation,
                routePoints = uiState.routePoints,
                onStartNavigation = { isNavigating = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            )

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Info principale selon la phase
                when (uiState.phase) {
                    DeliveryPhase.GOING_TO_RESTAURANT -> {
                        RestaurantCard(order)
                        ClientInfoCard(order, context)
                    }
                    DeliveryPhase.DELIVERING -> CustomerCard(order, context)
                    DeliveryPhase.COMPLETED -> Unit
                }

                // Résumé commande (items)
                OrderSummaryCard(order)

                Spacer(Modifier.height(8.dp))

                // CTA principal
                when (uiState.phase) {
                    DeliveryPhase.GOING_TO_RESTAURANT -> {
                        Button(
                            onClick = { viewModel.markAsPickedUp() },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OrangeNomade),
                            enabled = !uiState.isUpdating,
                        ) {
                            if (uiState.isUpdating) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.ShoppingBag, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("J'ai récupéré la commande", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    DeliveryPhase.DELIVERING -> {
                        Button(
                            onClick = { viewModel.completeDelivery() },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess),
                            enabled = !uiState.isUpdating,
                        ) {
                            if (uiState.isUpdating) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Livraison terminée", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    DeliveryPhase.COMPLETED -> Unit
                }

                // Annuler
                if (uiState.phase != DeliveryPhase.COMPLETED) {
                    OutlinedButton(
                        onClick = { viewModel.showCancelDialog() },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !uiState.isUpdating,
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, tint = ColorError, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Annuler la livraison", color = ColorError)
                    }
                }
            }
        }
    }

    // Dialog annulation
    if (uiState.showCancelDialog) {
        CancelDeliveryDialog(
            onConfirm = { reason -> viewModel.cancelDelivery(reason) },
            onDismiss = { viewModel.hideCancelDialog() },
        )
    }
}

@Composable
private fun DeliveryMap(
    order: Order,
    phase: DeliveryPhase,
    driverLocation: android.location.Location?,
    routePoints: List<Pair<Double, Double>>,
    onStartNavigation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Destination selon la phase : restaurant tant qu'on va le chercher, puis client.
    val dest = when (phase) {
        DeliveryPhase.GOING_TO_RESTAURANT -> order.restaurantLocation ?: order.deliveryLocation
        else -> order.deliveryLocation
    }
    val destLatLng = LatLng(dest.latitude, dest.longitude)
    val driverLatLng = driverLocation?.let { LatLng(it.latitude, it.longitude) }
    val driverBearing = driverLocation?.takeIf { it.hasBearing() }?.bearing
    val routePolyline = remember(routePoints) {
        routePoints.map { (lat, lng) -> LatLng(lat, lng) }
    }

    Box(modifier) {
        VeloxMap(
            center = driverLatLng ?: destLatLng,
            routeStart = driverLatLng,
            routeEnd = destLatLng,
            routePolyline = routePolyline,
            navigating = false,
            bearing = driverBearing,
            zoom = 15.0,
            modifier = Modifier.fillMaxSize(),
        )

        // Bouton navigation : visible uniquement en phase de livraison (livreur → client).
        // Ouvre la carte en plein écran (FullScreenNavigationMap), pas de suivi inline ici.
        if (phase == DeliveryPhase.DELIVERING) {
            ExtendedFloatingActionButton(
                onClick = onStartNavigation,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                containerColor = BleuNomade,
                contentColor = Color.White,
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Naviguer", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Carte plein écran affichée pendant le suivi navigation (livreur → client) : remplace
 * entièrement la TopAppBar et les cartes d'info pour laisser le maximum d'espace à la carte,
 * avec les seules actions utiles en overlay (fermer, appeler, terminer la livraison).
 */
@Composable
private fun FullScreenNavigationMap(
    order: Order,
    driverLocation: android.location.Location?,
    routePoints: List<Pair<Double, Double>>,
    isUpdating: Boolean,
    onStopNavigation: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val destLatLng = LatLng(order.deliveryLocation.latitude, order.deliveryLocation.longitude)
    val driverLatLng = driverLocation?.let { LatLng(it.latitude, it.longitude) }
    val driverBearing = driverLocation?.takeIf { it.hasBearing() }?.bearing
    val routePolyline = remember(routePoints) {
        routePoints.map { (lat, lng) -> LatLng(lat, lng) }
    }

    Box(modifier.fillMaxSize()) {
        VeloxMap(
            center = driverLatLng ?: destLatLng,
            routeStart = driverLatLng,
            routeEnd = destLatLng,
            routePolyline = routePolyline,
            navigating = true,
            bearing = driverBearing,
            zoom = 15.0,
            modifier = Modifier.fillMaxSize(),
        )

        // Overlay haut : fermer la navigation + appeler le client.
        // windowInsetsPadding(systemBars) + zIndex : la carte est en plein écran sous les
        // barres système (cf. modifier de FullScreenNavigationMap plus haut), ces contrôles
        // doivent donc consommer eux-mêmes l'inset status bar pour rester tappables, et
        // passer explicitement devant la MapView (AndroidView) qui peut sinon se composer
        // par-dessus les overlays Compose selon le device.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(1f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onStopNavigation,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50)),
            ) {
                Icon(Icons.Default.Close, contentDescription = "Fermer la navigation", tint = Color.White)
            }
            IconButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.userPhone}"))
                    )
                },
                modifier = Modifier.background(ColorSuccess, RoundedCornerShape(50)),
            ) {
                Icon(Icons.Default.Call, contentDescription = "Appeler le client", tint = Color.White)
            }
        }

        // Overlay bas : adresse de livraison + bouton de fin de course. C'est ce bouton
        // "Livraison terminée" qui pouvait se retrouver masqué/inaccessible derrière la barre
        // de navigation système (3 boutons) faute d'inset explicite ici.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(1f)
                .background(Color.Black.copy(alpha = 0.55f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(order.deliveryAddress, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess),
                enabled = !isUpdating,
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Livraison terminée", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RestaurantCard(order: Order) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = OrangeNomade)
                Spacer(Modifier.width(8.dp))
                Text("Restaurant", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
            Text(order.restaurantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(order.restaurantAddress, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun CustomerCard(order: Order, context: android.content.Context) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ColorSuccess.copy(alpha = 0.08f)),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Client", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(order.userName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.userPhone}"))
                        )
                    },
                    modifier = Modifier
                        .background(ColorSuccess, RoundedCornerShape(12.dp))
                        .size(48.dp),
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Appeler", tint = Color.White)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Call, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(order.userPhone, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = ColorSuccess, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(order.deliveryAddress, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun ClientInfoCard(order: Order, context: android.content.Context) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(1.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Client",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = order.userName.ifBlank { "—" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Call,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = order.userPhone.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.userPhone}"))
                    )
                },
                modifier = Modifier
                    .background(BleuNomade, RoundedCornerShape(12.dp))
                    .size(44.dp),
            ) {
                Icon(Icons.Default.Call, contentDescription = "Appeler le client", tint = Color.White)
            }
        }
    }
}

@Composable
private fun OrderSummaryCard(order: Order) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Commande", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${order.totalItems} article${if (order.totalItems > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            order.items.forEach { item ->
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${item.quantity}x ${item.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(item.totalFormatted, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (item.sauces.isNotEmpty() || item.extras.isNotEmpty()) {
                        Text(
                            buildString {
                                if (item.sauces.isNotEmpty()) append("Sauce: ${item.sauces.joinToString(", ")}")
                                if (item.extras.isNotEmpty()) {
                                    if (isNotEmpty()) append("  •  ")
                                    append("Supplément: ${item.extras.joinToString(", ")}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total commande", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(order.totalFormatted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = OrangeNomade)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Vos gains", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(order.driverEarningsFormatted, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = ColorSuccess)
            }
        }
    }
}

@Composable
private fun CancelDeliveryDialog(
    onConfirm: (reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Annuler la livraison") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Êtes-vous sûr de vouloir annuler cette livraison ?")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Raison (optionnel)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason.ifBlank { "Annulé par le livreur" }) },
            ) {
                Text("Confirmer", color = ColorError, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Retour") }
        },
    )
}
