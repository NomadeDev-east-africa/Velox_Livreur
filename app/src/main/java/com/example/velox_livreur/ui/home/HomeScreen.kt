package com.example.velox_livreur.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.example.velox_livreur.data.model.AcceptOrderState
import com.example.velox_livreur.data.model.LivreurNotification
import com.example.velox_livreur.ui.history.HistoryTab
import com.example.velox_livreur.ui.home.tabs.HomeTab
import com.example.velox_livreur.ui.profile.ProfileTab
import com.example.velox_livreur.ui.theme.CockpitBackground
import com.example.velox_livreur.ui.theme.CockpitError
import com.example.velox_livreur.ui.theme.CockpitOnSurface
import com.example.velox_livreur.ui.theme.CockpitSubText
import com.example.velox_livreur.ui.theme.CockpitSurface
import com.example.velox_livreur.ui.theme.CockpitSurfaceHigh
import com.example.velox_livreur.ui.theme.NeonGreen
import com.example.velox_livreur.ui.theme.NeonOrange

@Composable
fun HomeScreen(
    onNavigateToAvailableOrders: () -> Unit,
    onNavigateToDelivery: (orderId: String) -> Unit,
    onLogout: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(uiState.restoredOrderId) {
        uiState.restoredOrderId?.let { orderId ->
            viewModel.consumeRestoredOrder()
            onNavigateToDelivery(orderId)
        }
    }

    LaunchedEffect(uiState.acceptedOrderId) {
        uiState.acceptedOrderId?.let { orderId ->
            viewModel.consumeAcceptedOrder()
            onNavigateToDelivery(orderId)
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        containerColor = CockpitBackground,
        topBar = {
            CockpitTopAppBar(
                photoUrl = uiState.livreur?.photoUrl,
                name = uiState.livreur?.name ?: "LIVREUR",
                isOnline = uiState.livreur?.isOnline ?: false,
            )
        },
        bottomBar = {
            CockpitBottomNav(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> HomeTab(
                    uiState = uiState,
                    onToggleOnline = viewModel::toggleOnline,
                    onToggleAvailable = viewModel::toggleAvailable,
                    onViewAvailableOrders = onNavigateToAvailableOrders,
                    onNavigateToDelivery = onNavigateToDelivery,
                )
                1 -> HistoryTab(livreur = uiState.livreur)
                2 -> ProfileTab(onLogout = { viewModel.signOut(onLogout) })
            }
        }
    }

    if (uiState.showLocationRequiredDialog) {
        LocationRequiredDialog(onDismiss = viewModel::dismissLocationRequiredDialog)
    }

    if (uiState.showAlreadyTakenDialog) {
        AlreadyTakenDialog(onDismiss = viewModel::dismissAlreadyTakenDialog)
    }

    uiState.pendingNewOrder?.let { notification ->
        NewOrderDialog(
            notification = notification,
            isAccepting = uiState.acceptState == AcceptOrderState.ACCEPTING,
            onAccept = viewModel::acceptNewOrder,
            onReject = viewModel::rejectNewOrder,
        )
    }
}

@Composable
private fun LocationRequiredDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CockpitSurface,
        icon = {
            Icon(Icons.Default.LocationOff, contentDescription = null, tint = CockpitError)
        },
        title = {
            Text(
                text = "Localisation désactivée",
                color = CockpitError,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "Vous devez activer la localisation de votre téléphone pour vous rendre disponible et recevoir des commandes.",
                color = CockpitOnSurface,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = CockpitError),
            ) {
                Text("Activer", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = CockpitSubText)
            }
        },
    )
}

@Composable
private fun AlreadyTakenDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CockpitSurface,
        icon = {
            Icon(Icons.Default.Block, contentDescription = null, tint = CockpitError)
        },
        title = {
            Text(
                text = "Course déjà prise",
                color = CockpitError,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "Un autre livreur a récupéré cette commande avant vous.",
                color = CockpitOnSurface,
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CockpitError),
            ) {
                Text("OK", color = Color.White)
            }
        },
    )
}

@Composable
private fun NewOrderDialog(
    notification: LivreurNotification,
    isAccepting: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    val data = notification.data
    AlertDialog(
        onDismissRequest = { if (!isAccepting) onReject() },
        containerColor = CockpitSurface,
        icon = {
            Icon(Icons.Default.Restaurant, contentDescription = null, tint = NeonOrange)
        },
        title = {
            Text(
                text = "Nouvelle commande",
                color = NeonGreen,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = data.restaurantName,
                    color = CockpitOnSurface,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
                DialogInfoRow(Icons.Default.LocationOn, "Départ : ${data.pickupAddress}", NeonOrange)
                DialogInfoRow(Icons.Default.LocationOn, "Arrivée : ${data.deliveryAddress}", NeonGreen)
                Text(
                    text = "Client : ${data.customerName}",
                    color = CockpitSubText,
                    fontSize = 13.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val meta = listOfNotNull(
                        data.distanceFormatted.takeIf { it.isNotEmpty() },
                        data.timeFormatted.takeIf { it.isNotEmpty() },
                    ).joinToString(" • ")
                    Text(text = meta, color = CockpitSubText, fontSize = 13.sp)
                    Text(
                        text = data.totalFormatted,
                        color = NeonOrange,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                enabled = !isAccepting,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
            ) {
                if (isAccepting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Accepter", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onReject, enabled = !isAccepting) {
                Text("Refuser", color = CockpitError)
            }
        },
    )
}

@Composable
private fun DialogInfoRow(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = CockpitSubText, fontSize = 13.sp)
    }
}

@Composable
private fun CockpitTopAppBar(
    photoUrl: String?,
    name: String,
    isOnline: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CockpitBackground.copy(alpha = 0.8f))
            .statusBarsPadding()
            .border(
                width = 1.dp,
                color = CockpitSurfaceHigh,
                shape = RoundedCornerShape(0.dp),
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "Photo profil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(2.dp, NeonGreen, CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CockpitSurfaceHigh)
                        .border(2.dp, NeonGreen, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = NeonGreen,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            NeonDot(modifier = Modifier.size(10.dp))
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PILOT_01",
                fontSize = 10.sp,
                letterSpacing = 1.5.sp,
                color = CockpitSubText,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = name.uppercase(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE4E2E1),
                letterSpacing = 0.5.sp,
            )
        }

        Icon(
            imageVector = Icons.Default.Wifi,
            contentDescription = "Connexion",
            tint = if (isOnline) NeonGreen else CockpitSubText,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun CockpitBottomNav(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
) {
    val tabs = listOf(
        Triple(Icons.Default.GridView, "Accueil", 0),
        Triple(Icons.Default.BarChart, "Stats", 1),
        Triple(Icons.Default.AccountCircle, "Profil", 2),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CockpitBackground)
            .border(
                width = 1.dp,
                color = CockpitSurfaceHigh,
                shape = RoundedCornerShape(0.dp),
            )
            .navigationBarsPadding()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tabs.forEach { (icon, label, index) ->
            CockpitNavTab(
                icon = icon,
                label = label,
                selected = selectedTab == index,
                onClick = { onTabSelected(index) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CockpitNavTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) NeonGreen.copy(alpha = 0.10f) else Color.Transparent
    val contentColor = if (selected) NeonGreen else CockpitSubText

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
private fun NeonDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(NeonGreen.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(NeonGreen, CircleShape),
        )
    }
}
