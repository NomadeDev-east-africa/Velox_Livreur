package com.example.velox_livreur.ui.home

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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.example.velox_livreur.ui.history.HistoryTab
import com.example.velox_livreur.ui.home.tabs.HomeTab
import com.example.velox_livreur.ui.profile.ProfileTab
import com.example.velox_livreur.ui.theme.CockpitBackground
import com.example.velox_livreur.ui.theme.CockpitSubText
import com.example.velox_livreur.ui.theme.CockpitSurfaceHigh
import com.example.velox_livreur.ui.theme.NeonGreen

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
