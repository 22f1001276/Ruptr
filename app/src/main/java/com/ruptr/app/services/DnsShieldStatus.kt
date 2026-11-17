package com.ruptr.app.services

import java.net.InetAddress

/** The actual forwarding state of the local DNS shield, not just whether its VPN exists. */
enum class DnsShieldConnectionState {
    OFF,
    STARTING,
    ACTIVE,
    WAITING_FOR_NETWORK,
    ERROR,
}

data class DnsShieldStatus(
    val state: DnsShieldConnectionState = DnsShieldConnectionState.OFF,
    val transport: String? = null,
    val resolverAddress: String? = null,
    /** Set while Android Private DNS names a provider, which sends lookups around the shield. */
    val privateDnsHost: String? = null,
) {
    /**
     * A named Private DNS provider receives the phone's lookups directly, so a running shield
     * is not filtering anything while one is set. The dashboard must not show green for that.
     */
    val isFiltering: Boolean get() = state == DnsShieldConnectionState.ACTIVE && privateDnsHost == null

    val privateDnsWarning: String? get() = privateDnsMessage(strictMode = false)

    /** What to tell the person while Private DNS names a provider, or null when it does not. */
    fun privateDnsMessage(strictMode: Boolean): String? = privateDnsHost
        ?.takeIf { state == DnsShieldConnectionState.ACTIVE || state == DnsShieldConnectionState.STARTING }
        ?.let { host ->
            if (strictMode) {
                "Android Private DNS is set to $host, and strict mode blocks it, so the internet " +
                    "will not work. Set Private DNS to Automatic in Android network settings, or " +
                    "turn strict mode off."
            } else {
                "Android Private DNS is set to $host, so lookups skip DNS Shield and blocked " +
                    "sites can still load. Set Private DNS to Automatic in Android network " +
                    "settings to let the shield filter."
            }
        }

    val detail: String
        get() = privateDnsWarning ?: when (state) {
            DnsShieldConnectionState.OFF -> "DNS Shield is off."
            DnsShieldConnectionState.STARTING -> "Connecting to the current network."
            DnsShieldConnectionState.ACTIVE -> listOfNotNull(transport, resolverAddress?.let { "resolver $it" })
                .joinToString(" · ")
                .ifBlank { "Filtering DNS on the current network." }
            DnsShieldConnectionState.WAITING_FOR_NETWORK ->
                "Paused until Android validates a network. Finish any Wi-Fi sign-in, then tap Retry."
            DnsShieldConnectionState.ERROR ->
                "DNS Shield could not reach a resolver. Check your network, then tap Retry."
        }
}

/**
 * Keeps resolver selection deterministic and independently testable. The generic network type
 * lets the selection logic be tested without Android framework objects.
 */
internal object DnsShieldNetworkSelector {
    sealed interface Selection<out N> {
        data object NoNetwork : Selection<Nothing>
        data object NoResolver : Selection<Nothing>
        data class Ready<N>(val network: N, val resolver: InetAddress) : Selection<N>
    }

    fun <N> select(
        network: N?,
        dnsServers: List<InetAddress>,
        tunnelDnsAddress: ByteArray? = null,
    ): Selection<N> {
        if (network == null) return Selection.NoNetwork
        val resolver = dnsServers
            .firstOrNull {
                    !it.isAnyLocalAddress &&
                    !it.isLoopbackAddress &&
                    (tunnelDnsAddress == null || !it.address.contentEquals(tunnelDnsAddress))
            }
            ?: return Selection.NoResolver
        return Selection.Ready(network, resolver)
    }
}
