package com.example.velox_livreur.ui.active

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.ui.components.StatusChip
import com.example.velox_livreur.ui.theme.BleuNomade
import com.example.velox_livreur.ui.theme.ColorError
import com.example.velox_livreur.ui.theme.ColorSuccess
import com.example.velox_livreur.ui.theme.OrangeNomade
import com.example.velox_livreur.ui.theme.TextSecondary
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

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

    Scaffold(
        topBar = {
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val driverIcon = remember(context) { createDriverMarker(context) }
    val clientIcon = remember(context) { createClientMarker(context) }

    val restaurantLat = order.restaurantLocation?.latitude ?: 11.5903
    val restaurantLng = order.restaurantLocation?.longitude ?: 43.1425
    val deliveryLat = order.deliveryLocation.latitude
    val deliveryLng = order.deliveryLocation.longitude

    val focusLat = if (phase == DeliveryPhase.GOING_TO_RESTAURANT) restaurantLat else deliveryLat
    val focusLng = if (phase == DeliveryPhase.GOING_TO_RESTAURANT) restaurantLng else deliveryLng

    // Garde la dernière version rendue pour éviter un rebuild complet à chaque recomposition
    val lastRenderedPhase = remember { mutableStateOf<DeliveryPhase?>(null) }
    val lastDriverLat = remember { mutableDoubleStateOf(Double.NaN) }
    val lastDriverLng = remember { mutableDoubleStateOf(Double.NaN) }
    val lastRouteSize = remember { mutableIntStateOf(-1) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(15.0)
                controller.setCenter(GeoPoint(focusLat, focusLng))
            }
        },
        update = { mapView ->
            val newLat = driverLocation?.latitude ?: Double.NaN
            val newLng = driverLocation?.longitude ?: Double.NaN
            val phaseChanged = lastRenderedPhase.value != phase
            val locationChanged = lastDriverLat.doubleValue != newLat || lastDriverLng.doubleValue != newLng
            val routeChanged = lastRouteSize.intValue != routePoints.size

            // Ne redessine que si quelque chose a vraiment changé
            if (!phaseChanged && !locationChanged && !routeChanged) return@AndroidView

            mapView.overlays.clear()

            // Tracé de route
            if (routePoints.isNotEmpty()) {
                val polyline = Polyline(mapView).apply {
                    setPoints(routePoints.map { (lat, lng) -> GeoPoint(lat, lng) })
                    outlinePaint.color = android.graphics.Color.parseColor("#1976D2")
                    outlinePaint.strokeWidth = 10f
                    outlinePaint.isAntiAlias = true
                    outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                    outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                }
                mapView.overlays.add(polyline)
            }

            // Marqueur destination (restaurant ou client selon la phase)
            when (phase) {
                DeliveryPhase.GOING_TO_RESTAURANT -> {
                    mapView.overlays.add(Marker(mapView).apply {
                        position = GeoPoint(restaurantLat, restaurantLng)
                        title = order.restaurantName
                        snippet = order.restaurantAddress
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    })
                }
                DeliveryPhase.DELIVERING -> {
                    mapView.overlays.add(Marker(mapView).apply {
                        position = GeoPoint(deliveryLat, deliveryLng)
                        title = order.userName
                        snippet = order.deliveryAddress
                        icon = clientIcon
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    })
                }
                DeliveryPhase.COMPLETED -> {}
            }

            // Marqueur livreur (pin vert)
            driverLocation?.let { loc ->
                mapView.overlays.add(Marker(mapView).apply {
                    position = GeoPoint(loc.latitude, loc.longitude)
                    title = "Votre position"
                    icon = driverIcon
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })
            }

            val center = driverLocation
                ?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(focusLat, focusLng)
            mapView.controller.setCenter(center)
            mapView.invalidate()

            lastRenderedPhase.value = phase
            lastDriverLat.doubleValue = newLat
            lastDriverLng.doubleValue = newLng
            lastRouteSize.intValue = routePoints.size
        },
    )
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${item.quantity}x ${item.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(item.totalFormatted, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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

private fun createDriverMarker(context: android.content.Context): android.graphics.drawable.BitmapDrawable {
    val dp = context.resources.displayMetrics.density
    val size = (48 * dp).toInt()
    val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    // Cercle vert neon (couleur livreur)
    p.color = android.graphics.Color.parseColor("#39FF14")
    p.style = android.graphics.Paint.Style.FILL
    c.drawCircle(size / 2f, size / 2f, size / 2f, p)

    // Bordure sombre
    p.color = android.graphics.Color.parseColor("#0A0A0A")
    p.style = android.graphics.Paint.Style.STROKE
    p.strokeWidth = 3f * dp
    c.drawCircle(size / 2f, size / 2f, size / 2f - p.strokeWidth / 2, p)

    // Petit cercle blanc au centre (point GPS)
    p.style = android.graphics.Paint.Style.FILL
    p.color = android.graphics.Color.WHITE
    c.drawCircle(size / 2f, size / 2f, size / 5.5f, p)

    // Petit cercle vert au centre
    p.color = android.graphics.Color.parseColor("#39FF14")
    c.drawCircle(size / 2f, size / 2f, size / 10f, p)

    return android.graphics.drawable.BitmapDrawable(context.resources, bmp)
}

private fun createClientMarker(context: android.content.Context): android.graphics.drawable.BitmapDrawable {
    val dp = context.resources.displayMetrics.density
    val size = (48 * dp).toInt()
    val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    // Cercle orange (couleur client)
    p.color = android.graphics.Color.parseColor("#FF8C00")
    p.style = android.graphics.Paint.Style.FILL
    c.drawCircle(size / 2f, size / 2f, size / 2f, p)

    // Bordure sombre
    p.color = android.graphics.Color.parseColor("#0A0A0A")
    p.style = android.graphics.Paint.Style.STROKE
    p.strokeWidth = 3f * dp
    c.drawCircle(size / 2f, size / 2f, size / 2f - p.strokeWidth / 2, p)

    // Tête (cercle blanc)
    p.style = android.graphics.Paint.Style.FILL
    p.color = android.graphics.Color.WHITE
    c.drawCircle(size / 2f, size * 0.33f, size * 0.14f, p)

    // Corps (demi-ellipse blanche)
    val oval = android.graphics.RectF(
        size * 0.20f, size * 0.50f,
        size * 0.80f, size * 0.90f,
    )
    c.drawArc(oval, 0f, -180f, false, p)

    return android.graphics.drawable.BitmapDrawable(context.resources, bmp)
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
