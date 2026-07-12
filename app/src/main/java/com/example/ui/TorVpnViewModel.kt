package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.VpnService
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VpnSettings
import com.example.data.VpnSettingsRepository
import com.example.service.TorVpnService
import com.example.tor.TorConnectionState
import com.example.tor.TorEngine
import com.example.tor.TorNode
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AppItem(
    val name: String,
    val packageName: String,
    val icon: Drawable?,
    val isSystemApp: Boolean
)

data class TorVpnUiState(
    val connectionState: TorConnectionState = TorConnectionState.DISCONNECTED,
    val originalIp: String = "197.34.200.41",
    val currentIp: String = "Unassigned",
    val currentCountry: String = "Unknown",
    val currentCountryCode: String = "",
    val guardNode: TorNode? = null,
    val exitNode: TorNode? = null,
    val pingMs: Int = 0,
    val downloadSpeedBps: Long = 0,
    val uploadSpeedBps: Long = 0,
    val totalBytesSent: Long = 0,
    val totalBytesReceived: Long = 0,
    val isVpnServiceRunning: Boolean = false,
    val settings: VpnSettings = VpnSettings(),
    val installedApps: List<AppItem> = emptyList()
)

class TorVpnViewModel(application: Application) : AndroidViewModel(application) {

    private val TAG = "TorVpnViewModel"
    private val context = application.applicationContext
    private val torEngine = TorEngine(context)
    private val settingsRepository = VpnSettingsRepository(context)

    private val _uiState = MutableStateFlow(TorVpnUiState())
    val uiState: StateFlow<TorVpnUiState> = _uiState.asStateFlow()

    init {
        // Collect Tor Engine flows
        viewModelScope.launch {
            combine(
                torEngine.connectionState,
                torEngine.currentIp,
                torEngine.currentCountry,
                torEngine.currentCountryCode,
                torEngine.guardNode,
                torEngine.exitNode,
                torEngine.originalIp
            ) { arr ->
                val state = arr[0] as TorConnectionState
                val ip = arr[1] as String
                val country = arr[2] as String
                val code = arr[3] as String
                val guard = arr[4] as TorNode?
                val exit = arr[5] as TorNode?
                val origIp = arr[6] as String
                _uiState.update {
                    it.copy(
                        connectionState = state,
                        currentIp = ip,
                        currentCountry = country,
                        currentCountryCode = code,
                        guardNode = guard,
                        exitNode = exit,
                        originalIp = origIp
                    )
                }
            }.collect()
        }

        // Collect Speed Metrics
        viewModelScope.launch {
            combine(
                torEngine.pingMs,
                torEngine.downloadSpeedBps,
                torEngine.uploadSpeedBps,
                torEngine.totalBytesSent,
                torEngine.totalBytesReceived
            ) { ping, down, up, sent, recv ->
                _uiState.update {
                    it.copy(
                        pingMs = ping,
                        downloadSpeedBps = down,
                        uploadSpeedBps = up,
                        totalBytesSent = sent,
                        totalBytesReceived = recv
                    )
                }
            }.collect()
        }

        // Collect VpnService active state
        viewModelScope.launch {
            TorVpnService.isServiceRunning.collect { running ->
                _uiState.update { it.copy(isVpnServiceRunning = running) }
            }
        }

        // Collect settings state
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }

        // Load installed apps for Split Tunneling
        loadInstalledApps()
    }

    fun toggleConnection() {
        val currentState = _uiState.value.connectionState
        if (currentState == TorConnectionState.CONNECTED || currentState == TorConnectionState.CONNECTING) {
            disconnectVpn()
        } else {
            connectVpn()
        }
    }

    private fun connectVpn() {
        Log.i(TAG, "Requesting connect...")
        torEngine.startConnection()

        // Launch the system Android VpnService
        val intent = Intent(context, TorVpnService::class.java).apply {
            action = TorVpnService.ACTION_CONNECT
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    private fun disconnectVpn() {
        Log.i(TAG, "Requesting disconnect...")
        torEngine.stopConnection()

        val intent = Intent(context, TorVpnService::class.java).apply {
            action = TorVpnService.ACTION_DISCONNECT
        }
        context.startService(intent)
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            val pm = context.packageManager
            val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            val apps = mutableListOf<AppItem>()

            for (appInfo in packages) {
                // Ignore self application to prevent cyclic routing bugs
                if (appInfo.packageName == context.packageName) continue

                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = try {
                    pm.getApplicationIcon(appInfo)
                } catch (e: Exception) {
                    null
                }

                apps.add(AppItem(label, appInfo.packageName, icon, isSystem))
            }

            // Sort applications by name
            apps.sortBy { it.name.lowercase() }
            _uiState.update { it.copy(installedApps = apps) }
        }
    }

    fun setKillSwitch(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateKillSwitch(enabled)
        }
    }

    fun setDnsLeakProtection(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateDnsLeakProtection(enabled)
        }
    }

    fun setIpv6LeakProtection(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateIpv6LeakProtection(enabled)
        }
    }

    fun setSplitTunnelingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSplitTunnelingEnabled(enabled)
            // If running, restart VPN interface to instantly apply the split tunneling rule
            if (_uiState.value.isVpnServiceRunning) {
                restartVpnServiceOnly()
            }
        }
    }

    fun toggleAppInSplitTunnel(packageName: String) {
        viewModelScope.launch {
            val currentApps = _uiState.value.settings.splitTunnelApps.toMutableSet()
            if (currentApps.contains(packageName)) {
                currentApps.remove(packageName)
            } else {
                currentApps.add(packageName)
            }
            settingsRepository.updateSplitTunnelApps(currentApps)

            // If running, restart VPN interface to instantly apply the split tunneling rule
            if (_uiState.value.isVpnServiceRunning) {
                restartVpnServiceOnly()
            }
        }
    }

    private fun restartVpnServiceOnly() {
        val intent = Intent(context, TorVpnService::class.java).apply {
            action = TorVpnService.ACTION_CONNECT
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    override fun onCleared() {
        super.onCleared()
        torEngine.release()
    }
}
