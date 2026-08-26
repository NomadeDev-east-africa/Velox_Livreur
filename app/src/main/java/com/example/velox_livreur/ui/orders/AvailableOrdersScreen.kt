package com.example.velox_livreur.ui.orders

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.velox_livreur.data.model.AcceptOrderState
import com.example.velox_livreur.data.model.LivreurNotification
import com.example.velox_livreur.data.model.Order
import com.example.velox_livreur.ui.theme.ColorError
import com.example.velox_livreur.ui.theme.ColorSuccess
import com.example.velox_livreur.ui.theme.ColorWarning
import com.example.velox_livreur.ui.theme.OrangeNomade
import com.example.velox_livreur.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvailableOrdersScreen(
    onBack: () -> Unit,
    onOrderAccepted: (orderId: String) -> Unit,
    viewModel: NotificationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.acceptedOrderId) {
        uiState.acceptedOrderId?.let { orderId ->
            viewModel.consumeAcceptedOrder()
            onOrderAccepted(orderId)
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    if (uiState.showAlreadyTakenDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAlreadyTakenDialog,
            icon = {
                Icon(Icons.Default.Block, contentDescription = null, tint = ColorError)
            },
            title = {
                Text(text = "Course déjà prise", color = ColorError, fontWeight = FontWeight.Bold)
            },
            text = {
                Text("Un autre livreur a récupéré cette commande avant vous.")
            },
            confirmButton = {
                Button(
                    onClick = viewModel::dismissAlreadyTakenDialog,
                    colors = ButtonDefaults.buttonColors(containerColor = ColorError),
                ) {
                    Text("OK", color = Color.White)
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Commandes disponibles") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    if (uiState.notifications.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearStaleNotifications() },
                            enabled = !uiState.isClearingStale,
                        ) {
                            if (uiState.isClearingStale) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = OrangeNomade,
                                )
                            } else {
                                Icon(
                                    Icons.Default.ClearAll,
                                    contentDescription = "Supprimer les commandes obsolètes",
                                    tint = OrangeNomade,
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = OrangeNomade,
                    )
                }
                uiState.notifications.isEmpty() && uiState.availableOrders.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Default.DeliveryDining,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = TextSecondary,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Aucune commande disponible",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = "Restez en ligne pour recevoir des commandes",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.notifications.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Vos offres",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                )
                            }
                        }
                        items(
                            items = uiState.notifications,
                            key = { it.id },
                        ) { notification ->
                            NotificationCard(
                                notification = notification,
                                isAccepting = uiState.acceptState == AcceptOrderState.ACCEPTING,
                                onAccept = { viewModel.acceptOrder(notification) },
                                onReject = { viewModel.rejectOrder(notification) },
                            )
                        }
                        if (uiState.availableOrders.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Autres commandes disponibles",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                )
                            }
                        }
                        items(
                            items = uiState.availableOrders,
                            key = { it.id },
                        ) { order ->
                            AvailableOrderCard(
                                order = order,
                                isAccepting = uiState.acceptState == AcceptOrderState.ACCEPTING,
                                onAccept = { viewModel.acceptAvailableOrder(order) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    notification: LivreurNotification,
    isAccepting: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    val data = notification.data

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Restaurant
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = OrangeNomade, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = data.restaurantName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Adresses
            InfoRow(icon = Icons.Default.LocationOn, text = "Départ : ${data.pickupAddress}", tint = OrangeNomade)
            InfoRow(icon = Icons.Default.LocationOn, text = "Arrivée : ${data.deliveryAddress}", tint = ColorSuccess)

            // Client
            Text(
                text = "Client : ${data.customerName}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )

            // Distance / temps / montant
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (data.estimatedDistance != null) {
                    InfoChip(icon = Icons.Default.DeliveryDining, text = data.distanceFormatted)
                }
                if (data.estimatedTime != null) {
                    InfoChip(icon = Icons.Default.AccessTime, text = data.timeFormatted)
                }
                Text(
                    text = data.totalFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = OrangeNomade,
                )
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f),
                    enabled = !isAccepting,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(Icons.Default.Cancel, contentDescription = null, tint = ColorError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refuser", color = ColorError)
                }
                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f),
                    enabled = !isAccepting,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess),
                ) {
                    if (isAccepting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Accepter")
                    }
                }
            }
        }
    }
}

@Composable
private fun AvailableOrderCard(
    order: Order,
    isAccepting: Boolean,
    onAccept: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = OrangeNomade, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = order.restaurantName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            InfoRow(icon = Icons.Default.LocationOn, text = "Départ : ${order.restaurantAddress}", tint = OrangeNomade)
            InfoRow(icon = Icons.Default.LocationOn, text = "Arrivée : ${order.deliveryAddress}", tint = ColorSuccess)

            Text(
                text = "Client : ${order.userName}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = order.totalFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = OrangeNomade,
                )
            }

            Button(
                onClick = onAccept,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isAccepting,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess),
            ) {
                if (isAccepting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Accepter")
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun InfoChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
