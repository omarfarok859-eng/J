package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tor_vpn_settings")

data class VpnSettings(
    val killSwitchEnabled: Boolean = false,
    val dnsLeakProtectionEnabled: Boolean = true,
    val ipv6LeakProtectionEnabled: Boolean = true,
    val splitTunnelingEnabled: Boolean = false,
    val splitTunnelApps: Set<String> = emptySet(),
    val torBridgeType: String = "none", // none, obfs4_default, custom
    val customBridgeAddress: String = ""
)

class VpnSettingsRepository(private val context: Context) {

    companion object {
        private val KILL_SWITCH_KEY = booleanPreferencesKey("kill_switch_enabled")
        private val DNS_LEAK_KEY = booleanPreferencesKey("dns_leak_enabled")
        private val IPV6_LEAK_KEY = booleanPreferencesKey("ipv6_leak_enabled")
        private val SPLIT_TUNNEL_ENABLED_KEY = booleanPreferencesKey("split_tunnel_enabled")
        private val SPLIT_TUNNEL_APPS_KEY = stringSetPreferencesKey("split_tunnel_apps")
        private val TOR_BRIDGE_TYPE_KEY = stringPreferencesKey("tor_bridge_type")
        private val CUSTOM_BRIDGE_ADDRESS_KEY = stringPreferencesKey("custom_bridge_address")
    }

    val settingsFlow: Flow<VpnSettings> = context.dataStore.data.map { preferences ->
        VpnSettings(
            killSwitchEnabled = preferences[KILL_SWITCH_KEY] ?: false,
            dnsLeakProtectionEnabled = preferences[DNS_LEAK_KEY] ?: true,
            ipv6LeakProtectionEnabled = preferences[IPV6_LEAK_KEY] ?: true,
            splitTunnelingEnabled = preferences[SPLIT_TUNNEL_ENABLED_KEY] ?: false,
            splitTunnelApps = preferences[SPLIT_TUNNEL_APPS_KEY] ?: emptySet(),
            torBridgeType = preferences[TOR_BRIDGE_TYPE_KEY] ?: "none",
            customBridgeAddress = preferences[CUSTOM_BRIDGE_ADDRESS_KEY] ?: ""
        )
    }

    suspend fun updateKillSwitch(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KILL_SWITCH_KEY] = enabled
        }
    }

    suspend fun updateDnsLeakProtection(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DNS_LEAK_KEY] = enabled
        }
    }

    suspend fun updateIpv6LeakProtection(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IPV6_LEAK_KEY] = enabled
        }
    }

    suspend fun updateSplitTunnelingEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SPLIT_TUNNEL_ENABLED_KEY] = enabled
        }
    }

    suspend fun updateSplitTunnelApps(apps: Set<String>) {
        context.dataStore.edit { preferences ->
            preferences[SPLIT_TUNNEL_APPS_KEY] = apps
        }
    }

    suspend fun updateTorBridgeType(type: String) {
        context.dataStore.edit { preferences ->
            preferences[TOR_BRIDGE_TYPE_KEY] = type
        }
    }

    suspend fun updateCustomBridgeAddress(address: String) {
        context.dataStore.edit { preferences ->
            preferences[CUSTOM_BRIDGE_ADDRESS_KEY] = address
        }
    }
}
