package app.safeguard.guard

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import app.safeguard.core.SafeSearch

/**
 * The phone's Private DNS setting, which safe search rests on. An app can't change it,
 * but it can see what it is set to.
 */
internal object Dns {

    /**
     * SAFE: set to the filter that forces safe results. OTHER: set to some other server.
     * OFF: off, or left to the network. UNKNOWN: can't be told just now. MISSING: the
     * phone is older than the setting, which came with Android 9.
     */
    enum class State { SAFE, OTHER, OFF, UNKNOWN, MISSING }

    /** What the setting is, and the server it names when it names one. */
    data class Reading(val state: State, val host: String? = null)

    /** Stands in for the phone in a test. */
    internal var probe: ((Context) -> Reading)? = null

    fun read(context: Context): Reading {
        probe?.let { return it(context) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return Reading(State.MISSING)
        return setting(context) ?: inUse(context) ?: Reading(State.UNKNOWN)
    }

    // The setting itself, where the phone lets an app read it: it is the same on every network.
    private fun setting(context: Context): Reading? = try {
        val resolver = context.contentResolver
        when (Settings.Global.getString(resolver, "private_dns_mode")) {
            "hostname" -> named(Settings.Global.getString(resolver, "private_dns_specifier"))
            "off", "opportunistic" -> Reading(State.OFF)
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    // Otherwise what the network in use has been given, which needs a network.
    private fun inUse(context: Context): Reading? = try {
        val net = context.getSystemService(ConnectivityManager::class.java)
        net?.activeNetwork?.let(net::getLinkProperties)?.let { named(it.privateDnsServerName) }
    } catch (_: Exception) {
        null
    }

    private fun named(host: String?): Reading = when {
        host.isNullOrBlank() -> Reading(State.OFF)
        SafeSearch.safe(host) -> Reading(State.SAFE, host)
        else -> Reading(State.OTHER, host)
    }
}
