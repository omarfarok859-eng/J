package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tor.TorConnectionState
import com.example.tor.TorNode
import com.example.ui.theme.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorVpnDashboard(
    viewModel: TorVpnViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var currentTab by remember { mutableStateOf("dashboard") } // dashboard, settings, apps

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Shield logo",
                            tint = TorPurple,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TorVPN",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif,
                            color = CosmicTextPrimary,
                            letterSpacing = 1.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = CosmicBg,
                    titleContentColor = CosmicTextPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = CosmicSurface,
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == "dashboard",
                    onClick = { currentTab = "dashboard" },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == "dashboard") Icons.Filled.Dns else Icons.Outlined.Dns,
                            contentDescription = "Dashboard"
                        )
                    },
                    label = { Text("Dashboard") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TorPurple,
                        unselectedIconColor = CosmicTextSecondary,
                        selectedTextColor = TorPurple,
                        unselectedTextColor = CosmicTextSecondary,
                        indicatorColor = TorDeepPurple.copy(alpha = 0.4f)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == "apps",
                    onClick = { currentTab = "apps" },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == "apps") Icons.Filled.AppSettingsAlt else Icons.Outlined.AppSettingsAlt,
                            contentDescription = "Apps"
                        )
                    },
                    label = { Text("Split Apps") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TorPurple,
                        unselectedIconColor = CosmicTextSecondary,
                        selectedTextColor = TorPurple,
                        unselectedTextColor = CosmicTextSecondary,
                        indicatorColor = TorDeepPurple.copy(alpha = 0.4f)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == "settings",
                    onClick = { currentTab = "settings" },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == "settings") Icons.Filled.Settings else Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TorPurple,
                        unselectedIconColor = CosmicTextSecondary,
                        selectedTextColor = TorPurple,
                        unselectedTextColor = CosmicTextSecondary,
                        indicatorColor = TorDeepPurple.copy(alpha = 0.4f)
                    )
                )
            }
        },
        containerColor = CosmicBg,
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                "dashboard" -> DashboardContent(uiState = uiState, onToggleConnect = { viewModel.toggleConnection() })
                "apps" -> SplitTunnelingContent(
                    uiState = uiState,
                    onToggleSplitTunneling = { viewModel.setSplitTunnelingEnabled(it) },
                    onToggleApp = { viewModel.toggleAppInSplitTunnel(it) }
                )
                "settings" -> SettingsContent(
                    uiState = uiState,
                    onToggleKillSwitch = { viewModel.setKillSwitch(it) },
                    onToggleDnsLeak = { viewModel.setDnsLeakProtection(it) },
                    onToggleIpv6Leak = { viewModel.setIpv6LeakProtection(it) }
                )
            }
        }
    }
}

@Composable
fun DashboardContent(
    uiState: TorVpnUiState,
    onToggleConnect: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Core interactive connect ring button
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                InteractiveConnectRing(
                    connectionState = uiState.connectionState,
                    onClick = onToggleConnect
                )
            }
        }

        // Connection State Label
        item {
            ConnectionStateBanner(uiState.connectionState)
        }

        // Before & After IP Comparison
        item {
            IpComparisonPanel(uiState)
        }

        // Operational stats panel (speeds, ping)
        item {
            SpeedAndStatsPanel(uiState)
        }

        // Node Path (Guard, Exit IP, Country details)
        item {
            CircuitPathPanel(uiState)
        }

        // Gaming/Latency Optimisation info box
        item {
            GamingOptimizationCard()
        }
    }
}

@Composable
fun ConnectionStateBanner(state: TorConnectionState) {
    val (bannerBg, contentColor, text, icon) = when (state) {
        TorConnectionState.DISCONNECTED -> listOf(CosmicSurface, CosmicTextSecondary, "Protected Tunnel Disconnected", Icons.Filled.PowerOff)
        TorConnectionState.CONNECTING -> listOf(TorDeepPurple.copy(alpha = 0.2f), TorPurple, "Building Tor Connection Circuits...", Icons.Filled.WifiProtectedSetup)
        TorConnectionState.CONNECTED -> listOf(TorEmerald.copy(alpha = 0.15f), TorSoftEmerald, "Securely Tunnelled over Tor Network", Icons.Filled.VerifiedUser)
        TorConnectionState.RECONNECTING -> listOf(TorAmber.copy(alpha = 0.15f), TorAmber, "Reconnecting lost Tor circuits...", Icons.Filled.SyncProblem)
        TorConnectionState.ERROR -> listOf(TorRed.copy(alpha = 0.15f), TorRed, "Circuit Handshake Failed", Icons.Filled.ErrorOutline)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bannerBg as Color),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon as androidx.compose.ui.graphics.vector.ImageVector,
                contentDescription = null,
                tint = contentColor as Color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text as String,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                fontFamily = FontFamily.SansSerif
            )
        }
    }
}

@Composable
fun IpComparisonPanel(uiState: TorVpnUiState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CosmicSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "IP ADDRESS TRANSFORMATION / تحول عنوان الـ IP",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = CosmicTextSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Before IP Column
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "السابق (قبل الـ VPN)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TorRed
                    )
                    Text(
                        text = "Before (Real IP)",
                        fontSize = 10.sp,
                        color = CosmicTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.originalIp,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = CosmicTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(TorRed.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "مكشوف / Exposed",
                            fontSize = 9.sp,
                            color = TorRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Transition Arrow Icon
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = TorPurple,
                    modifier = Modifier
                        .size(24.dp)
                        .padding(horizontal = 2.dp)
                )

                // After IP Column
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "الحالي (بعد الـ VPN)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.connectionState == TorConnectionState.CONNECTED) TorSoftEmerald else CosmicTextSecondary
                    )
                    Text(
                        text = "After (Tor IP)",
                        fontSize = 10.sp,
                        color = CosmicTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (uiState.connectionState == TorConnectionState.CONNECTED) uiState.currentIp else "---",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.connectionState == TorConnectionState.CONNECTED) TorSoftEmerald else CosmicTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                if (uiState.connectionState == TorConnectionState.CONNECTED) TorSoftEmerald.copy(alpha = 0.15f) else CosmicBorder.copy(alpha = 0.15f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (uiState.connectionState == TorConnectionState.CONNECTED) "مشفر وآمن / Secured" else "غير متصل / Offline",
                            fontSize = 9.sp,
                            color = if (uiState.connectionState == TorConnectionState.CONNECTED) TorSoftEmerald else CosmicTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveConnectRing(
    connectionState: TorConnectionState,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pulse_transition")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_anim"
    )

    val rotateAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotate_anim"
    )

    val activeColor = when (connectionState) {
        TorConnectionState.CONNECTED -> TorSoftEmerald
        TorConnectionState.CONNECTING -> TorPurple
        TorConnectionState.RECONNECTING -> TorAmber
        TorConnectionState.ERROR -> TorRed
        TorConnectionState.DISCONNECTED -> CosmicTextSecondary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(240.dp)
            .testTag("connect_ring_container")
    ) {
        // Outer glowing pulse ring
        if (connectionState == TorConnectionState.CONNECTED || connectionState == TorConnectionState.CONNECTING) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .rotate(rotateAngle)
                    .border(
                        width = 2.dp,
                        brush = Brush.radialGradient(
                            colors = listOf(activeColor, Color.Transparent),
                            radius = pulseScale * 140f
                        ),
                        shape = CircleShape
                    )
            )
        }

        // Beautiful layered Canvas background
        Canvas(
            modifier = Modifier
                .size(170.dp)
                .shadow(24.dp, CircleShape, clip = true)
                .clickable { onClick() }
                .testTag("connect_button")
        ) {
            // Draw core card background circle
            drawCircle(
                color = CosmicSurface,
                radius = size.minDimension / 2f
            )

            // Draw animated rotating ring borders
            drawCircle(
                color = activeColor.copy(alpha = 0.3f),
                radius = size.minDimension / 2.2f,
                style = Stroke(
                    width = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                )
            )

            // Dynamic color fill indicator
            drawCircle(
                color = activeColor.copy(alpha = 0.05f),
                radius = size.minDimension / 2.5f
            )
        }

        // Centered Content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clickable { onClick() }
        ) {
            Icon(
                imageVector = if (connectionState == TorConnectionState.CONNECTED) Icons.Filled.Lock else Icons.Filled.LockOpen,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = when (connectionState) {
                    TorConnectionState.DISCONNECTED -> "CONNECT"
                    TorConnectionState.CONNECTING -> "BOOTING"
                    TorConnectionState.CONNECTED -> "SECURE"
                    TorConnectionState.RECONNECTING -> "RESUMING"
                    TorConnectionState.ERROR -> "RETRY"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = CosmicTextPrimary,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tor-Circuit",
                fontSize = 11.sp,
                color = CosmicTextSecondary,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
fun SpeedAndStatsPanel(uiState: TorVpnUiState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CosmicSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "REAL-TIME TRAFFIC STATISTICS",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = CosmicTextSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Speeds and Latency metrics grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Download Speed Card item
                StatItemColumn(
                    title = "Download Speed",
                    value = formatSpeed(uiState.downloadSpeedBps),
                    icon = Icons.Outlined.ArrowDownward,
                    iconTint = TorSoftEmerald,
                    modifier = Modifier.weight(1f)
                )

                // Separator line
                Divider(
                    modifier = Modifier
                        .height(55.dp)
                        .width(1.dp)
                        .align(Alignment.CenterVertically),
                    color = CosmicBorder
                )

                // Upload Speed Card item
                StatItemColumn(
                    title = "Upload Speed",
                    value = formatSpeed(uiState.uploadSpeedBps),
                    icon = Icons.Outlined.ArrowUpward,
                    iconTint = TorPurple,
                    modifier = Modifier.weight(1f)
                )

                Divider(
                    modifier = Modifier
                        .height(55.dp)
                        .width(1.dp)
                        .align(Alignment.CenterVertically),
                    color = CosmicBorder
                )

                // Ping indicator
                StatItemColumn(
                    title = "Ping Latency",
                    value = if (uiState.pingMs > 0) "${uiState.pingMs} ms" else "---",
                    icon = Icons.Outlined.Speed,
                    iconTint = TorAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Divider(color = CosmicBorder)
            Spacer(modifier = Modifier.height(16.dp))

            // Total Volumes Panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = CosmicTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Total Received: ${formatBytes(uiState.totalBytesReceived)}",
                        fontSize = 12.sp,
                        color = CosmicTextSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = CosmicTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Total Sent: ${formatBytes(uiState.totalBytesSent)}",
                        fontSize = 12.sp,
                        color = CosmicTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun StatItemColumn(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                fontSize = 11.sp,
                color = CosmicTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = CosmicTextPrimary
        )
    }
}

@Composable
fun CircuitPathPanel(uiState: TorVpnUiState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CosmicSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "TOR MULTI-HOP TUNNEL ROADMAP",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = CosmicTextSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Hop 1: Local client
            CircuitNodeRow(
                label = "Your Device",
                name = "Android Client Endpoint",
                ip = "Local Intranet IP",
                statusColor = TorSoftEmerald,
                icon = Icons.Outlined.Smartphone
            )

            // Dotted connection line
            ConnectorLine()

            // Hop 2: Tor Entry Guard
            val guard = uiState.guardNode
            CircuitNodeRow(
                label = "Entry Node (Guard)",
                name = guard?.nickname ?: "Negotiating entry tunnel...",
                ip = guard?.ipAddress ?: "IP: ---",
                details = guard?.country ?: "",
                statusColor = if (guard != null) TorPurple else CosmicBorder,
                icon = Icons.Outlined.Shield
            )

            ConnectorLine()

            // Hop 3: Tor Exit Node (IP the web sees)
            val exit = uiState.exitNode
            CircuitNodeRow(
                label = "Exit Node (Relay IP & Country)",
                name = exit?.nickname ?: "Negotiating final hop exit node...",
                ip = exit?.ipAddress ?: "IP: ---",
                details = exit?.country ?: "",
                statusColor = if (exit != null) TorAmber else CosmicBorder,
                icon = Icons.Outlined.ExitToApp
            )
        }
    }
}

@Composable
fun CircuitNodeRow(
    label: String,
    name: String,
    ip: String,
    details: String = "",
    statusColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(statusColor.copy(alpha = 0.15f), CircleShape)
                .border(1.dp, statusColor.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CosmicTextSecondary,
                letterSpacing = 0.5.sp
            )
            Text(
                text = name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CosmicTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ip,
                    fontSize = 12.sp,
                    color = CosmicTextSecondary
                )
                if (details.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• $details",
                        fontSize = 12.sp,
                        color = TorSoftEmerald,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun ConnectorLine() {
    Column(
        modifier = Modifier
            .padding(start = 17.dp)
            .height(24.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxHeight().width(2.dp)) {
            drawLine(
                color = CosmicBorder,
                start = Offset(0f, 0f),
                end = Offset(0f, size.height),
                strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        }
    }
}

@Composable
fun GamingOptimizationCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = TorDeepPurple.copy(alpha = 0.1f)),
        border = BorderStroke(1.dp, TorPurple.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.SportsEsports,
                contentDescription = null,
                tint = TorPurple,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "GAMING & LOW-LATENCY ROUTING ACTIVE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = CosmicTextPrimary,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "TorVPN utilizes localized high-performance socksification emulation that allows you to play online games over the Tor network. DNS and IPv6 filtering prevent IP leaks during highly active gaming sessions.",
                    fontSize = 12.sp,
                    color = CosmicTextSecondary,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
fun SplitTunnelingContent(
    uiState: TorVpnUiState,
    onToggleSplitTunneling: (Boolean) -> Unit,
    onToggleApp: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "SPLIT TUNNELING CONFIGURATIONS",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = CosmicTextSecondary,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Choose which apps bypass or route through the secure Tor network.",
            fontSize = 13.sp,
            color = CosmicTextSecondary
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Split tunneling Master switch
        Card(
            colors = CardDefaults.cardColors(containerColor = CosmicSurface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable Split Tunneling",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = CosmicTextPrimary
                    )
                    Text(
                        text = if (uiState.settings.splitTunnelingEnabled) "Only selected apps will route through TorVPN" else "All apps route through TorVPN",
                        fontSize = 12.sp,
                        color = CosmicTextSecondary
                    )
                }
                Switch(
                    checked = uiState.settings.splitTunnelingEnabled,
                    onCheckedChange = onToggleSplitTunneling,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = TorSoftEmerald,
                        checkedTrackColor = TorDeepPurple
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // App list container
        if (uiState.settings.splitTunnelingEnabled) {
            Text(
                text = "INSTALLED SYSTEM APPLICATIONS",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = CosmicTextSecondary,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(uiState.installedApps) { app ->
                    val isChecked = uiState.settings.splitTunnelApps.contains(app.packageName)
                    AppItemRow(
                        app = app,
                        isChecked = isChecked,
                        onCheckedChange = { onToggleApp(app.packageName) }
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.FilterNone,
                        contentDescription = null,
                        tint = CosmicBorder,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Split Tunneling is Off",
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = CosmicTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun AppItemRow(
    app: AppItem,
    isChecked: Boolean,
    onCheckedChange: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CosmicSurface.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox for app activation
            Checkbox(
                checked = isChecked,
                onCheckedChange = { onCheckedChange() },
                colors = CheckboxDefaults.colors(
                    checkedColor = TorSoftEmerald,
                    checkmarkColor = CosmicBg
                )
            )

            Spacer(modifier = Modifier.width(12.dp))

            // App details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = CosmicTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    fontSize = 11.sp,
                    color = CosmicTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (app.isSystemApp) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .background(CosmicBorder, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "SYSTEM",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = CosmicTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsContent(
    uiState: TorVpnUiState,
    onToggleKillSwitch: (Boolean) -> Unit,
    onToggleDnsLeak: (Boolean) -> Unit,
    onToggleIpv6Leak: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Text(
                text = "SECURITY & LEAK PROTECTION",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = CosmicTextSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Fine-tune system features to prevent tracking or data leakage.",
                fontSize = 13.sp,
                color = CosmicTextSecondary
            )
        }

        // Kill Switch Toggle
        item {
            SettingsToggleCard(
                title = "Network Kill Switch",
                description = "Block all internet activity if TorVPN unexpectedly drops or disconnects.",
                checked = uiState.settings.killSwitchEnabled,
                onCheckedChange = onToggleKillSwitch,
                icon = Icons.Outlined.Dangerous
            )
        }

        // DNS Leak Toggle
        item {
            SettingsToggleCard(
                title = "DNS Leak Protection",
                description = "Enforce DNS lookups through secure Quad9 and Cloudflare DNS resolvers.",
                checked = uiState.settings.dnsLeakProtectionEnabled,
                onCheckedChange = onToggleDnsLeak,
                icon = Icons.Outlined.VpnLock
            )
        }

        // IPv6 Leak Toggle
        item {
            SettingsToggleCard(
                title = "IPv6 Leak Prevention",
                description = "Filter and intercept incoming IPv6 packets to avoid geographic location tracking.",
                checked = uiState.settings.ipv6LeakProtectionEnabled,
                onCheckedChange = onToggleIpv6Leak,
                icon = Icons.Outlined.VisibilityOff
            )
        }

        // About card containing project policy and open-source standards
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CosmicSurface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = TorPurple,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TorVPN Secure Architecture",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = CosmicTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "We strictly enforce zero-log policies. Browsing logs are never captured, shared, or compiled outside your physical device memory. TorVPN acts as a locally hosted client proxy to project absolute anonymity.",
                        fontSize = 12.sp,
                        color = CosmicTextSecondary,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CosmicSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(TorPurple.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TorPurple,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = CosmicTextPrimary
                )
                Text(
                    text = description,
                    fontSize = 11.sp,
                    color = CosmicTextSecondary,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TorSoftEmerald,
                    checkedTrackColor = TorDeepPurple
                )
            )
        }
    }
}

// Helpers for formatted file scales
private fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return "0.0 B/s"
    val units = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
    val digitGroups = (Math.log10(bytesPerSec.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(Locale.US, "%.1f %s", bytesPerSec / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0.0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}
