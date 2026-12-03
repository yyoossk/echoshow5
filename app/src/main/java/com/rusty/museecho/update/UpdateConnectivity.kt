package com.rusty.museecho.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Round-9 lightweighting (item 15): update checks only run on
 * VALIDATED connectivity. The launch / 6-hourly check used to
 * fire its HTTPS request whenever a network merely existed —
 * behind a captive portal or on a link that was still coming up
 * that bought a doomed request (and, on the metered side, a
 * wasted wake-up) every cycle. Now the automatic check waits
 * until the system reports the active network validated (it can
 * actually reach the internet), and manual checks skip the HTTP
 * attempt entirely while unvalidated, surfacing the existing
 * failure presentation instead. The update mechanism itself —
 * tag comparison, download, install — is untouched; only WHEN
 * a check is attempted changes. The policy is pure and
 * unit-tested; the platform reads are thin wrappers.
 */
object UpdateGatePolicy {
    fun shouldAttempt(validated: Boolean): Boolean = validated
}

/** True when the active network is validated (API 23+ capability; older: connected info). */
fun isValidated(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } else {
        @Suppress("DEPRECATION")
        cm.activeNetworkInfo?.isConnected == true
    }
}

/**
 * Run [onReady] once connectivity is validated: immediately when
 * it already is, otherwise from a one-shot network callback that
 * unregisters itself when it fires. If validation never comes,
 * nothing runs — the next scheduled cycle tries again.
 */
fun awaitValidated(context: Context, onReady: () -> Unit) {
    if (isValidated(context)) {
        onReady()
        return
    }
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
    val fired = AtomicBoolean(false)
    val callback = object : ConnectivityManager.NetworkCallback() {
        private fun fire() {
            if (!fired.compareAndSet(false, true)) return
            runCatching { cm.unregisterNetworkCallback(this) }
            onReady()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) fire()
        }

        override fun onAvailable(network: Network) {
            if (isValidated(context)) fire()
        }
    }
    runCatching {
        cm.registerNetworkCallback(
            NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build(),
            callback,
        )
    }
    // Registration itself can surface an already-validated network
    // before any callback lands; don't wait for the next change.
    if (isValidated(context)) {
        if (fired.compareAndSet(false, true)) {
            runCatching { cm.unregisterNetworkCallback(callback) }
            onReady()
        }
    }
}
