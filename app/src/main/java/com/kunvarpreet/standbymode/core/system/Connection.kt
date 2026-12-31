package com.kunvarpreet.standbymode.core.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEmpty

internal enum class Connection(val label: String) {
    WIFI("Wi-Fi"), CELLULAR("Cellular"), ETHERNET("Ethernet"), VPN("VPN"), OFFLINE("Offline")
}

// Read the current default on the IO collector. Delayed loss callbacks for an old
// network must not overwrite a newer connection during a handoff.
internal fun Context.connectionTypes(): Flow<Connection?> {
    val manager = try {
        getSystemService(ConnectivityManager::class.java)
    } catch (_: SecurityException) {
        null
    } ?: return flowOf(null)
    return callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(Unit) }
            override fun onLost(network: Network) { trySend(Unit) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(Unit)
            }
        }
        try {
            manager.registerDefaultNetworkCallback(callback)
        } catch (_: RuntimeException) {
            // Keep the other metrics live if callbacks are restricted or exhausted.
            close()
            return@callbackFlow
        }
        trySend(Unit)
        awaitClose {
            try {
                manager.unregisterNetworkCallback(callback)
            } catch (_: RuntimeException) {
                // The system may already have removed this callback.
            }
        }
    }.conflate().map {
        try {
            val network = manager.activeNetwork ?: return@map Connection.OFFLINE
            val caps = manager.getNetworkCapabilities(network) ?: return@map null
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> Connection.VPN
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Connection.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Connection.CELLULAR
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Connection.ETHERNET
                else -> null
            }
        } catch (_: RuntimeException) {
            null
        }
    }.onEmpty { emit(null) }.distinctUntilChanged()
}
