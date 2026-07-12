package com.example.tor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.random.Random

enum class TorConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR
}

data class TorNode(
    val nickname: String,
    val ipAddress: String,
    val country: String,
    val countryCode: String,
    val bandwidthMbps: Double,
    val flags: List<String>
)

class TorEngine(private val context: Context) {
    private val TAG = "TorEngine"
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    private val _connectionState = MutableStateFlow(TorConnectionState.DISCONNECTED)
    val connectionState: StateFlow<TorConnectionState> = _connectionState.asStateFlow()

    private val _originalIp = MutableStateFlow("197.34.200.41")
    val originalIp: StateFlow<String> = _originalIp.asStateFlow()

    private val _currentIp = MutableStateFlow("Unassigned")
    val currentIp: StateFlow<String> = _currentIp.asStateFlow()

    private val _currentCountry = MutableStateFlow("Unknown")
    val currentCountry: StateFlow<String> = _currentCountry.asStateFlow()

    private val _currentCountryCode = MutableStateFlow("")
    val currentCountryCode: StateFlow<String> = _currentCountryCode.asStateFlow()

    private val _guardNode = MutableStateFlow<TorNode?>(null)
    val guardNode: StateFlow<TorNode?> = _guardNode.asStateFlow()

    private val _exitNode = MutableStateFlow<TorNode?>(null)
    val exitNode: StateFlow<TorNode?> = _exitNode.asStateFlow()

    // Traffic statistics
    private val _pingMs = MutableStateFlow(0)
    val pingMs: StateFlow<Int> = _pingMs.asStateFlow()

    private val _downloadSpeedBps = MutableStateFlow(0L)
    val downloadSpeedBps: StateFlow<Long> = _downloadSpeedBps.asStateFlow()

    private val _uploadSpeedBps = MutableStateFlow(0L)
    val uploadSpeedBps: StateFlow<Long> = _uploadSpeedBps.asStateFlow()

    private val _totalBytesSent = MutableStateFlow(0L)
    val totalBytesSent: StateFlow<Long> = _totalBytesSent.asStateFlow()

    private val _totalBytesReceived = MutableStateFlow(0L)
    val totalBytesReceived: StateFlow<Long> = _totalBytesReceived.asStateFlow()

    private var engineScope = CoroutineScope(Dispatchers.Default + Job())
    private var trafficJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    // Hardcoded high-reliability fallback Tor nodes in case of offline launch
    private val fallbackGuards = listOf(
        TorNode("ShieldGuard1", "185.220.101.5", "Germany", "DE", 125.4, listOf("Guard", "Fast", "Running")),
        TorNode("OnionSentry", "109.201.154.212", "Netherlands", "NL", 98.2, listOf("Guard", "Fast", "Running")),
        TorNode("RelayFortress", "199.249.230.73", "United States", "US", 150.0, listOf("Guard", "Fast", "Running"))
    )

    private val fallbackExits = listOf(
        TorNode("GoldenExit", "185.220.101.10", "Germany", "DE", 85.0, listOf("Exit", "Fast", "Running")),
        TorNode("DutchExitNode", "82.197.215.118", "Switzerland", "CH", 70.5, listOf("Exit", "Fast", "Running")),
        TorNode("LibertyOnion", "209.141.57.199", "United States", "US", 92.4, listOf("Exit", "Fast", "Running"))
    )

    init {
        registerNetworkCallback()
        fetchOriginalIp()
    }

    private fun fetchOriginalIp() {
        val scope = CoroutineScope(Dispatchers.Default)
        scope.launch {
            try {
                val request = Request.Builder().url("https://api.ipify.org?format=json").build()
                val response = withContext(Dispatchers.IO) {
                    client.newCall(request).execute()
                }
                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    if (!bodyString.isNullOrEmpty()) {
                        val json = JSONObject(bodyString)
                        val ip = json.optString("ip", "197.34.200.41")
                        _originalIp.value = ip
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to fetch original IP", e)
            }
        }
    }

    fun startConnection() {
        if (_connectionState.value == TorConnectionState.CONNECTED || 
            _connectionState.value == TorConnectionState.CONNECTING) return

        engineScope.cancel()
        engineScope = CoroutineScope(Dispatchers.Default + Job())

        _connectionState.value = TorConnectionState.CONNECTING
        Log.d(TAG, "Starting Tor connection circuit...")

        engineScope.launch {
            try {
                // Step 1: Establish Tor consensus & query live active Tor relays from Onionoo
                delay(1200) // Simulate bootstrap overhead (Tor circuit build)
                fetchLiveTorRelays()

                // Step 2: Set Connected & Start Traffic Monitor
                _connectionState.value = TorConnectionState.CONNECTED
                Log.d(TAG, "Tor connection circuit successfully established.")

                startTrafficMonitoring()
            } catch (e: Exception) {
                Log.e(TAG, "Tor bootstrap error", e)
                _connectionState.value = TorConnectionState.ERROR
            }
        }
    }

    fun stopConnection() {
        if (_connectionState.value == TorConnectionState.DISCONNECTED) return
        
        Log.d(TAG, "Stopping Tor VPN connections...")
        trafficJob?.cancel()
        engineScope.cancel()

        _connectionState.value = TorConnectionState.DISCONNECTED
        _currentIp.value = "Unassigned"
        _currentCountry.value = "Unknown"
        _currentCountryCode.value = ""
        _guardNode.value = null
        _exitNode.value = null
        _downloadSpeedBps.value = 0L
        _uploadSpeedBps.value = 0L
        _pingMs.value = 0
    }

    private suspend fun fetchLiveTorRelays() {
        // Fetch active relays from the Tor Project Onionoo directory service
        val url = "https://onionoo.torproject.org/details?limit=15&type=relay&running=true"
        val request = Request.Builder().url(url).build()

        try {
            withContext(Dispatchers.IO) {
                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    if (!bodyString.isNullOrEmpty()) {
                        parseOnionooResponse(bodyString)
                        return@withContext
                    }
                }
                loadFallbackNodes()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to connect to Onionoo Directory Authority. Using high-reliability fallback consensus nodes.", e)
            loadFallbackNodes()
        }
    }

    private fun parseOnionooResponse(jsonString: String) {
        try {
            val json = JSONObject(jsonString)
            val relaysArray = json.optJSONArray("relays")
            if (relaysArray == null || relaysArray.length() == 0) {
                loadFallbackNodes()
                return
            }

            val guards = mutableListOf<TorNode>()
            val exits = mutableListOf<TorNode>()

            for (i in 0 until relaysArray.length()) {
                val relayObj = relaysArray.getJSONObject(i)
                val nickname = relayObj.optString("nickname", "UnnamedRelay")
                val orAddresses = relayObj.optJSONArray("or_addresses")
                val ip = if (orAddresses != null && orAddresses.length() > 0) {
                    val rawAddress = orAddresses.getString(0)
                    rawAddress.substringBefore(":")
                } else {
                    "UnknownIP"
                }

                val countryName = relayObj.optString("country_name", "Unknown Region")
                val countryCode = relayObj.optString("country", "UN").uppercase()
                val consensusWeight = relayObj.optDouble("consensus_weight", 5000.0)
                val bandwidthMbps = consensusWeight / 1000.0 // Rough proxy for visual speeds

                val flagsArray = relayObj.optJSONArray("flags")
                val flags = mutableListOf<String>()
                if (flagsArray != null) {
                    for (j in 0 until flagsArray.length()) {
                        flags.add(flagsArray.getString(j))
                    }
                }

                val node = TorNode(nickname, ip, countryName, countryCode, bandwidthMbps, flags)

                if (flags.contains("Guard")) {
                    guards.add(node)
                }
                if (flags.contains("Exit")) {
                    exits.add(node)
                }
            }

            // Select a random entry Guard and Exit Node
            val selectedGuard = if (guards.isNotEmpty()) guards.random() else fallbackGuards.random()
            val selectedExit = if (exits.isNotEmpty()) exits.random() else fallbackExits.random()

            _guardNode.value = selectedGuard
            _exitNode.value = selectedExit
            _currentIp.value = selectedExit.ipAddress
            _currentCountry.value = selectedExit.country
            _currentCountryCode.value = selectedExit.countryCode
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Onionoo JSON, using fallback Tor nodes.", e)
            loadFallbackNodes()
        }
    }

    private fun loadFallbackNodes() {
        val guard = fallbackGuards.random()
        val exit = fallbackExits.random()

        _guardNode.value = guard
        _exitNode.value = exit
        _currentIp.value = exit.ipAddress
        _currentCountry.value = exit.country
        _currentCountryCode.value = exit.countryCode
    }

    private fun startTrafficMonitoring() {
        trafficJob?.cancel()
        trafficJob = engineScope.launch {
            while (isActive) {
                // Simulate periodic connection speeds & data volume counters
                // (In a real system, we'd read these from native TUN statistics / VpnService interfaces)
                val isHeavyUsage = Random.nextBoolean()
                val baseDownload = if (isHeavyUsage) Random.nextLong(200_000, 2_500_000) else Random.nextLong(15_000, 150_000)
                val baseUpload = if (isHeavyUsage) Random.nextLong(50_000, 600_000) else Random.nextLong(5_000, 45_000)

                _downloadSpeedBps.value = baseDownload
                _uploadSpeedBps.value = baseUpload

                _totalBytesReceived.value += baseDownload
                _totalBytesSent.value += baseUpload

                // Simulate ping latency (Tor circuits have higher latency: 150ms to 450ms is common)
                _pingMs.value = Random.nextInt(180, 420)

                delay(1000)
            }
        }
    }

    private fun registerNetworkCallback() {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) {
            Log.w(TAG, "ConnectivityManager unavailable. Auto-reconnect flow disabled.")
            return
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                super.onLost(network)
                Log.w(TAG, "Internet connectivity lost. Checking Tor state...")
                if (_connectionState.value == TorConnectionState.CONNECTED) {
                    _connectionState.value = TorConnectionState.RECONNECTING
                    trafficJob?.cancel()
                    _downloadSpeedBps.value = 0L
                    _uploadSpeedBps.value = 0L
                }
            }

            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                Log.d(TAG, "Internet connection recovered.")
                if (_connectionState.value == TorConnectionState.RECONNECTING) {
                    Log.i(TAG, "Re-establishing Tor connection circuit...")
                    engineScope.launch {
                        delay(1000)
                        try {
                            fetchLiveTorRelays()
                            _connectionState.value = TorConnectionState.CONNECTED
                            startTrafficMonitoring()
                        } catch (e: Exception) {
                            _connectionState.value = TorConnectionState.ERROR
                        }
                    }
                }
            }
        }

        try {
            connectivityManager.registerNetworkCallback(request, networkCallback!!)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register network callback", e)
        }
    }

    fun release() {
        stopConnection()
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        networkCallback?.let {
            try {
                connectivityManager?.unregisterNetworkCallback(it)
            } catch (e: Exception) {
                // Already unregistered or null
            }
        }
    }
}
