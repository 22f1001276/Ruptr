package com.ruptr.app.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ruptr.app.MainActivity
import com.ruptr.app.R
import com.ruptr.app.data.BlocklistManager
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Inet6Address
import java.net.StandardProtocolFamily
import java.nio.channels.DatagramChannel
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A user-consented, DNS-only local VPN. Android is given RUPTR-owned IPv4 and IPv6 DNS endpoints
 * inside the tunnel; queries to those endpoints are inspected locally, then safe queries are
 * forwarded over the selected physical network. This deliberately avoids depending on the
 * device's advertised resolver, which can be replaced when Android Private DNS is configured.
 */
class RuptrVpnService : VpnService() {
    /**
     * DNS packets come from an untrusted network-facing interface. A fixed-size queue prevents a
     * burst of slow upstream requests from retaining an unbounded number of packet copies.
     * Rejected packets receive a local SERVFAIL response in [respondToOverloadedPacket], which
     * fails closed without making the client wait for a timeout.
     */
    private val requestExecutor = ThreadPoolExecutor(
        DNS_WORKER_COUNT,
        DNS_WORKER_COUNT,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(DNS_WORK_QUEUE_CAPACITY),
        ThreadPoolExecutor.AbortPolicy(),
    )
    private val startupExecutor = Executors.newSingleThreadExecutor()
    private val outputLock = Any()
    private val upstreamLock = Any()
    private val knownNetworks = ConcurrentHashMap.newKeySet<Network>()

    @Volatile
    private var isRunning = false
    private var tunnel: ParcelFileDescriptor? = null

    /** Safe apps left out of the current tunnel. */
    @Volatile
    private var excludedPackages: Set<String> = emptySet()

    /** Tunnel rebuilds run here, never on the DNS packet pool, which rejects work when busy. */
    private val controlExecutor = Executors.newSingleThreadExecutor()
    private var tunnelInput: FileInputStream? = null
    private var tunnelOutput: FileOutputStream? = null
    private var connectivityManager: ConnectivityManager? = null
    private var upstream: UpstreamTarget? = null
    private var networkCallbackRegistered = false
    private var readerThread: Thread? = null
    private val startupInFlight = AtomicBoolean(false)
    private val shieldStartInFlight = AtomicBoolean(false)
    private val consecutiveUpstreamFailures = AtomicInteger(0)
    /** Invalidates replies that were still in flight when a TUN interface was replaced. */
    private val tunnelGeneration = AtomicInteger(0)
    @Volatile
    private var startupRequested = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            knownNetworks += network
            refreshUpstream()
        }

        override fun onLost(network: Network) {
            knownNetworks -= network
            refreshUpstream()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            knownNetworks += network
            refreshUpstream()
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
            knownNetworks += network
            refreshUpstream()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            startupRequested = false
            // The notification action is a user-initiated stop. Persist it so a later app open
            // or boot does not unexpectedly recreate the VPN the user explicitly turned off.
            ProtectionPreferences.setDnsShieldEnabled(applicationContext, false)
            stopShield()
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_RELOAD) {
            if (isRunning) controlExecutor.execute(::reloadTunnel)
            return START_STICKY
        }

        if (!startupRequested || connectivityManager == null) {
            startWhenBlocklistIsReady()
        } else if (intent?.action == ACTION_START) {
            // A user can retry after a resolver failure or captive-portal pause without tearing
            // down a healthy TUN first.
            consecutiveUpstreamFailures.set(0)
            refreshUpstream()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    override fun onRevoke() {
        startupRequested = false
        stopShield()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        startupRequested = false
        // A waiting shield has no TUN yet but still owns a network callback and foreground
        // notification, so it needs the same cleanup as an actively forwarding shield.
        stopShield()
        requestExecutor.shutdownNow()
        startupExecutor.shutdownNow()
        controlExecutor.shutdownNow()
        super.onDestroy()
    }

    /**
     * A community cache can be several megabytes. Android requires the foreground notification
     * almost immediately after the service starts, so the HashSet is prepared after that deadline
     * on a worker rather than blocking [onCreate] or [onStartCommand].
     */
    private fun startWhenBlocklistIsReady() {
        startupRequested = true
        startAsForeground()
        if (!startupInFlight.compareAndSet(false, true)) return
        try {
            startupExecutor.execute {
                try {
                    BlocklistManager.loadFromAssets(applicationContext)
                    requestShieldStart()
                } catch (error: Throwable) {
                    Log.e(TAG, "Could not prepare DNS Shield blocklist", error)
                    publishStatus(DnsShieldStatus(DnsShieldConnectionState.ERROR))
                    stopSelf()
                } finally {
                    startupInFlight.set(false)
                }
            }
        } catch (_: RejectedExecutionException) {
            startupInFlight.set(false)
            publishStatus(DnsShieldStatus(DnsShieldConnectionState.ERROR))
        }
    }

    /** Serialises TUN establishment with blocklist preparation and network callback changes. */
    private fun requestShieldStart(preferredUpstream: UpstreamTarget? = null) {
        if (!startupRequested || isRunning || !shieldStartInFlight.compareAndSet(false, true)) return
        try {
            startupExecutor.execute {
                try {
                    if (startupRequested && !isRunning) startShield(preferredUpstream)
                } finally {
                    shieldStartInFlight.set(false)
                }
            }
        } catch (_: RejectedExecutionException) {
            shieldStartInFlight.set(false)
        }
    }

    private fun startShield(preferredUpstream: UpstreamTarget? = null) {
        if (!startupRequested || isRunning) return
        Log.i(TAG, "Starting DNS Shield")
        // A foreground-service start has a strict deadline, including the early-exit case below
        // when Android needs the user to grant VPN consent again.
        startAsForeground()
        if (VpnService.prepare(this) != null) {
            Log.w(TAG, "VPN consent is not currently granted")
            publishStatus(DnsShieldStatus())
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        try {
            publishStatus(DnsShieldStatus(DnsShieldConnectionState.STARTING))
            val connectivity = getSystemService(ConnectivityManager::class.java)
            connectivityManager = connectivity
            connectivity.activeNetwork?.let(knownNetworks::add)
            registerNetworkCallback(connectivity)
            val initialUpstream = preferredUpstream ?: findUsableUpstream(connectivity)

            // Captive portals and offline networks can advertise DNS before Android validates the
            // connection. Do not establish a partial-route VPN in that state: keeping normal DNS
            // available lets the user complete the sign-in page, while the status remains honest.
            if (initialUpstream == null) {
                publishStatus(DnsShieldStatus(DnsShieldConnectionState.WAITING_FOR_NETWORK))
                return
            }

            val descriptor = tunnelBuilder().establish()
                ?: error("Android did not establish the local DNS interface.")

            tunnel = descriptor
            tunnelInput = FileInputStream(descriptor.fileDescriptor)
            tunnelOutput = FileOutputStream(descriptor.fileDescriptor)
            tunnelGeneration.incrementAndGet()
            isRunning = true
            shieldActive = true
            registerPackageReceiver()
            Log.i(TAG, "DNS tunnel established")
            applyUpstream(initialUpstream)
            refreshUpstream()
            if (isRunning) startPacketReader()
        } catch (error: Throwable) {
            Log.e(TAG, "DNS Shield could not start", error)
            stopShield()
            publishStatus(DnsShieldStatus(DnsShieldConnectionState.ERROR))
            stopSelf()
        }
    }

    private fun tunnelBuilder(): Builder {
        val builder = Builder()
            .setSession("RUPTR DNS Shield")
            .setMtu(MTU)
            .addAddress(TUN_CLIENT_ADDRESS, 32)
            .addAddress(TUN_CLIENT_IPV6_ADDRESS, 128)
            // The virtual endpoints are always inside the tunnel. Supplying the physical
            // resolver here was the old bypass: Private DNS could take a different path.
            .addDnsServer(RuptrDnsEndpoint.IPV4_ADDRESS)
            .addDnsServer(RuptrDnsEndpoint.IPV6_ADDRESS)
            .addRoute(RuptrDnsEndpoint.IPV4_ADDRESS, 32)
            .addRoute(RuptrDnsEndpoint.IPV6_ADDRESS, 128)
            .setBlocking(true)
        // Banking, UPI and shopping apps refuse to run behind a VPN. Safe apps use the phone's
        // own network and DNS and never see this one. Browsers can never be on the list.
        excludedPackages = SafeApps.effective(applicationContext).filterTo(mutableSetOf()) { pkg ->
            runCatching { builder.addDisallowedApplication(pkg) }.isSuccess
        }
        return builder
    }

    /**
     * Rebuilds the tunnel so its excluded apps match the current safe list. Android keeps the old
     * interface until the new one is established, so DNS is never left unfiltered in between.
     */
    private fun reloadTunnel() {
        if (!isRunning) return
        val upstreamTarget = currentUpstream() ?: return
        val descriptor = runCatching { tunnelBuilder().establish() }
            .onFailure { Log.w(TAG, "Could not rebuild the DNS tunnel", it) }
            .getOrNull() ?: return
        synchronized(outputLock) {
            runCatching { tunnelInput?.close() }
            runCatching { tunnelOutput?.close() }
            runCatching { tunnel?.close() }
            tunnel = descriptor
            tunnelInput = FileInputStream(descriptor.fileDescriptor)
            tunnelOutput = FileOutputStream(descriptor.fileDescriptor)
            // Replies still in flight for the old interface are discarded by generation.
            tunnelGeneration.incrementAndGet()
        }
        Log.i(TAG, "DNS tunnel rebuilt; ${excludedPackages.size} safe apps excluded")
        applyUpstream(upstreamTarget)
        startPacketReader()
    }

    /** An install, update or removal can change which installed apps are safe or are browsers. */
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pkg = intent.data?.schemeSpecificPart?.lowercase() ?: return
            controlExecutor.execute {
                SafeApps.invalidate()
                val stillExcluded = SafeApps.effective(applicationContext)
                if (stillExcluded != excludedPackages || pkg in excludedPackages || pkg in stillExcluded) {
                    reloadTunnel()
                }
            }
        }
    }
    private var packageReceiverRegistered = false

    private fun registerPackageReceiver() {
        if (packageReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        packageReceiverRegistered = runCatching {
            ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }.isSuccess
    }

    private fun unregisterPackageReceiver() {
        if (!packageReceiverRegistered) return
        runCatching { unregisterReceiver(packageReceiver) }
        packageReceiverRegistered = false
    }

    private fun startPacketReader() {
        readerThread = Thread(::readPackets, "ruptr-dns-tun-reader").apply { start() }
    }

    private fun readPackets() {
        val input = tunnelInput ?: return
        val readerGeneration = tunnelGeneration.get()
        val buffer = ByteArray(MAX_PACKET_BYTES)
        while (isRunning && readerGeneration == tunnelGeneration.get()) {
            val length = runCatching { input.read(buffer) }.getOrElse { -1 }
            if (length <= 0) break
            val packet = buffer.copyOf(length)
            try {
                requestExecutor.execute { handlePacket(packet, readerGeneration) }
            } catch (_: RejectedExecutionException) {
                // Queue saturation must never turn into an unbounded backlog or an implicit
                // allow. Reply locally so the DNS client can retry instead of waiting forever.
                respondToOverloadedPacket(packet, readerGeneration)
            }
        }
    }

    private fun handlePacket(packet: ByteArray, generation: Int) {
        DnsPackets.parseIpv4Udp(packet, packet.size)?.let { request ->
            if (RuptrDnsEndpoint.accepts(request.destinationAddress, request.destinationPort)) {
                resolveDnsQuery(request.payload)?.let { response ->
                    writeToTunnel(DnsPackets.buildIpv4UdpResponse(request, response), generation)
                }
            }
            return
        }
        DnsPackets.parseIpv6Udp(packet, packet.size)?.let { request ->
            if (RuptrDnsEndpoint.accepts(request.destinationAddress, request.destinationPort)) {
                resolveDnsQuery(request.payload)?.let { response ->
                    writeToTunnel(DnsPackets.buildIpv6UdpResponse(request, response), generation)
                }
            }
        }
    }

    private fun respondToOverloadedPacket(packet: ByteArray, generation: Int) {
        DnsOverloadResponder.busyResponse(packet)?.let { response ->
            writeToTunnel(response, generation)
        }
    }

    private fun resolveDnsQuery(query: ByteArray): ByteArray? {
        val question = DnsPackets.parseQuestion(query) ?: return null

        if (ProtectionPreferences.safeSearchEnabled(this)) {
            val safeSearchResponse = getSafeSearchResponse(query, question)
            if (safeSearchResponse != null) {
                return safeSearchResponse
            }
        }

        return if (isBlockedDomain(question.domain)) {
            // A DNS lookup has no reliable foreground-app or user-intent attribution: browsers
            // routinely prefetch third-party hosts in both regular and Incognito tabs. Enforce
            // this block silently; the accessibility layer opens an intervention only after it
            // confirms a blocked address or explicit search in the foreground browser.
            currentUpstream()?.let { markFilteringActive(it, it.resolver) }
            DnsPackets.nxdomainResponse(query, question)
        } else {
            forwardToUpstream(query) ?: DnsPackets.servfailResponse(query, question)
        }
    }

    private fun getSafeSearchResponse(query: ByteArray, question: DnsPackets.Question): ByteArray? {
        val engine = SafeSearchHosts.engineFor(
            question.domain,
            youTubeMode = ProtectionPreferences.youTubeRestrictedMode(this),
        ) ?: return null
        val encoded = question.encodedQuestion
        if (encoded.size < 4) return null
        val queryType = ((encoded[encoded.size - 4].toInt() and 0xFF) shl 8) or
            (encoded[encoded.size - 3].toInt() and 0xFF)
        return when (queryType) {
            DNS_TYPE_A, DNS_TYPE_AAAA -> {
                val alias = engine.alias
                val fixed = if (queryType == DNS_TYPE_A) engine.ipv4 else engine.ipv6
                when {
                    alias != null -> aliasedAddressResponse(query, question, alias, queryType)
                    fixed == null -> null
                    queryType == DNS_TYPE_A -> DnsPackets.ipv4AddressResponse(query, question, fixed)
                    else -> DnsPackets.ipv6AddressResponse(query, question, fixed)
                }
            }
            // HTTPS/SVCB records carry the engine's real address hints. Forwarding them would let
            // a browser connect around the SafeSearch address, so answer "no such record".
            DNS_TYPE_SVCB, DNS_TYPE_HTTPS -> DnsPackets.emptyResponse(query, question)
            else -> null
        }
    }

    /**
     * Answers a search engine's name with the current address of its filtered-results host.
     * If that host cannot be resolved the lookup fails, so the engine is unreachable instead of
     * quietly unfiltered.
     */
    private fun aliasedAddressResponse(
        query: ByteArray,
        question: DnsPackets.Question,
        alias: String,
        queryType: Int,
    ): ByteArray {
        val address = DnsPackets.buildQuery(query, alias, queryType)
            ?.let(::forwardToUpstream)
            ?.let { reply -> DnsPackets.parseAddressAnswers(reply, queryType).firstOrNull() }
        return when {
            address != null && queryType == DNS_TYPE_A -> DnsPackets.ipv4AddressResponse(query, question, address)
            address != null -> DnsPackets.ipv6AddressResponse(query, question, address)
            // No IPv6 address is normal; the browser then uses the filtered IPv4 answer.
            queryType == DNS_TYPE_AAAA -> DnsPackets.emptyResponse(query, question)
            else -> DnsPackets.servfailResponse(query, question)
        }
    }

    /**
     * Only in strict mode. Refusing these names on a phone whose Private DNS is set to a provider
     * leaves Android with no resolver at all, so by default the shield lets them through and
     * warns that it is being bypassed instead of cutting the connection.
     */
    private fun isBlockedSecureDnsProvider(domain: String): Boolean =
        ProtectionPreferences.strictDnsEnabled(this) &&
            EncryptedDnsHosts.isEncryptedDnsHost(domain, currentUpstream()?.privateDnsHost)

    private fun isBlockedDomain(domain: String): Boolean =
        domain == FIREFOX_DOH_CANARY_DOMAIN ||
            isBlockedSecureDnsProvider(domain) ||
            BlocklistManager.isBlocked(domain) ||
            ProtectionPreferences.isUserBlockedDomain(this, domain)

    private fun forwardToUpstream(query: ByteArray): ByteArray? {
        val upstream = currentUpstream() ?: run {
            refreshUpstream()
            currentUpstream()
        } ?: return null
        upstream.resolvers.forEach { resolver ->
            forwardToResolver(upstream, resolver, query)?.let { response ->
                markFilteringActive(upstream, resolver)
                return response
            }
        }
        recordUpstreamFailure(upstream)
        return null
    }

    private fun forwardToResolver(
        upstream: UpstreamTarget,
        resolver: InetAddress,
        query: ByteArray,
    ): ByteArray? = runCatching {
        openUpstreamSocket(resolver).use { socket ->
            if (!protect(socket)) return null
            upstream.network.bindSocket(socket)
            socket.soTimeout = UPSTREAM_TIMEOUT_MS
            socket.connect(resolver, DNS_PORT)
            socket.send(DatagramPacket(query, query.size))

            val responseBytes = ByteArray(MAX_DNS_MESSAGE_BYTES)
            val response = DatagramPacket(responseBytes, responseBytes.size)
            socket.receive(response)
            if (response.length < 2 || responseBytes[0] != query[0] || responseBytes[1] != query[1]) {
                return null
            }
            responseBytes.copyOf(response.length)
        }
    }.onFailure {
        Log.w(TAG, "Upstream DNS forwarding failed on ${upstream.transport}", it)
    }.getOrNull()

    private fun markFilteringActive(target: UpstreamTarget, resolver: InetAddress) {
        consecutiveUpstreamFailures.set(0)
        val preferredTarget = if (target.resolver == resolver) {
            target
        } else {
            target.copy(
                resolvers = listOf(resolver) + target.resolvers.filterNot { it == resolver },
            )
        }
        synchronized(upstreamLock) {
            if (upstream === target) upstream = preferredTarget
        }
        val activeStatus = DnsShieldStatus(
            state = DnsShieldConnectionState.ACTIVE,
            transport = preferredTarget.transport,
            resolverAddress = resolver.hostAddress,
            privateDnsHost = preferredTarget.privateDnsHost,
        )
        if (status.value != activeStatus) publishStatus(activeStatus)
    }

    private fun recordUpstreamFailure(target: UpstreamTarget) {
        if (consecutiveUpstreamFailures.incrementAndGet() >= MAX_CONSECUTIVE_UPSTREAM_FAILURES) {
            publishStatus(
                DnsShieldStatus(
                    state = DnsShieldConnectionState.ERROR,
                    transport = target.transport,
                    resolverAddress = target.resolver.hostAddress,
                ),
            )
        }
    }

    private fun openUpstreamSocket(resolver: InetAddress): DatagramSocket = if (resolver is Inet6Address) {
        DatagramChannel.open(StandardProtocolFamily.INET6).socket()
    } else {
        DatagramSocket()
    }

    private fun registerNetworkCallback(connectivity: ConnectivityManager) {
        if (networkCallbackRegistered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        connectivity.registerNetworkCallback(request, networkCallback)
        networkCallbackRegistered = true
    }

    /**
     * Selects a non-VPN, validated network every time Android reports a change. This keeps the
     * upstream socket pinned to a real network while the app's own VPN is the active network.
     */
    private fun refreshUpstream() {
        val connectivity = connectivityManager ?: return
        val selected = findUsableUpstream(connectivity)
        if (selected == null) {
            if (isRunning) {
                pauseTunnelForNoUpstream()
            } else {
                synchronized(upstreamLock) { upstream = null }
                if (startupRequested) {
                    publishStatus(DnsShieldStatus(DnsShieldConnectionState.WAITING_FOR_NETWORK))
                }
            }
        } else if (isRunning) {
            applyUpstream(selected)
        } else if (startupRequested) {
            // The callback may be the first indication that a captive portal has completed.
            // Re-establish the partial-route VPN only after Android validates the network.
            requestShieldStart(selected)
        }
    }

    /**
     * Removes the partial-route VPN while Android has no validated upstream. This keeps captive
     * portal and offline-network DNS usable instead of trapping every lookup behind SERVFAIL.
     * Network callbacks remain registered and rebuild the TUN after validation succeeds.
     */
    private fun pauseTunnelForNoUpstream() {
        isRunning = false
        tunnelGeneration.incrementAndGet()
        consecutiveUpstreamFailures.set(0)
        synchronized(upstreamLock) { upstream = null }
        runCatching { setUnderlyingNetworks(null) }
        closeTunnel()
        publishStatus(DnsShieldStatus(DnsShieldConnectionState.WAITING_FOR_NETWORK))
    }

    private fun findUsableUpstream(connectivity: ConnectivityManager): UpstreamTarget? {
        val candidates = linkedSetOf<Network>()
        connectivity.activeNetwork?.let(candidates::add)
        currentUpstream()?.network?.let(candidates::add)
        candidates += knownNetworks

        return candidates.firstNotNullOfOrNull { network ->
            val capabilities = connectivity.getNetworkCapabilities(network)
            if (
                capabilities == null ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            ) {
                null
            } else {
                val linkProperties = connectivity.getLinkProperties(network)
                val resolvers = linkProperties?.dnsServers.orEmpty()
                    .filter(::isUsableResolver)
                // A named Private DNS provider ("strict" mode) makes Android send lookups to
                // that provider over TLS instead of to this tunnel.
                val privateDnsHost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    linkProperties?.privateDnsServerName?.trim()?.trimEnd('.')?.lowercase()
                        ?.takeIf(String::isNotEmpty)
                } else {
                    null
                }
                when (
                    val selection = DnsShieldNetworkSelector.select(
                        network = network,
                        dnsServers = resolvers,
                    )
                ) {
                    is DnsShieldNetworkSelector.Selection.Ready -> UpstreamTarget(
                        network = selection.network,
                        resolvers = listOf(selection.resolver) + resolvers.filterNot { it == selection.resolver },
                        transport = transportLabel(capabilities),
                        privateDnsHost = privateDnsHost,
                    )
                    else -> null
                }
            }
        }
    }

    private fun applyUpstream(target: UpstreamTarget) {
        var privateDnsChanged = false
        val keepActiveStatus = synchronized(upstreamLock) {
            val previous = upstream
            upstream = target
            privateDnsChanged = previous?.privateDnsHost != target.privateDnsHost
            previous?.network == target.network &&
                previous.resolvers == target.resolvers &&
                !privateDnsChanged &&
                status.value.isFiltering
        }
        consecutiveUpstreamFailures.set(0)
        setUnderlyingNetworks(arrayOf(target.network))
        if (privateDnsChanged) {
            // Refresh the ongoing notification so the Private DNS warning appears and clears.
            runCatching {
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
            }
        }
        if (keepActiveStatus) return
        publishStatus(
            DnsShieldStatus(
                // The tunnel and resolver path are ready, but the dot turns green only after a
                // real query is filtered or successfully forwarded.
                state = DnsShieldConnectionState.STARTING,
                transport = target.transport,
                resolverAddress = target.resolver.hostAddress,
                privateDnsHost = target.privateDnsHost,
            ),
        )
    }

    private fun currentUpstream(): UpstreamTarget? = synchronized(upstreamLock) { upstream }

    private fun isUsableResolver(address: InetAddress): Boolean =
        !address.isAnyLocalAddress &&
            !address.isLoopbackAddress &&
            !RuptrDnsEndpoint.isEndpoint(address)

    private fun transportLabel(capabilities: NetworkCapabilities): String = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WI-FI"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "MOBILE DATA"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
        else -> "NETWORK"
    }

    private fun writeToTunnel(packet: ByteArray, generation: Int) {
        synchronized(outputLock) {
            if (!isRunning || generation != tunnelGeneration.get()) return
            val output = tunnelOutput ?: return
            runCatching {
                output.write(packet)
            }.onFailure {
                Log.w(TAG, "Could not write a DNS response to the tunnel", it)
            }
        }
    }

    private fun stopShield() {
        isRunning = false
        shieldActive = false
        unregisterPackageReceiver()
        tunnelGeneration.incrementAndGet()
        consecutiveUpstreamFailures.set(0)
        connectivityManager?.let { connectivity ->
            if (networkCallbackRegistered) {
                runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
            }
        }
        networkCallbackRegistered = false
        connectivityManager = null
        closeTunnel()
        synchronized(upstreamLock) { upstream = null }
        knownNetworks.clear()
        publishStatus(DnsShieldStatus())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun closeTunnel() {
        synchronized(outputLock) {
            runCatching { tunnelInput?.close() }
            runCatching { tunnelOutput?.close() }
            runCatching { tunnel?.close() }
            tunnelInput = null
            tunnelOutput = null
            tunnel = null
        }
        readerThread = null
    }

    private fun startAsForeground() {
        val notification = notification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val privateDnsHost = currentUpstream()?.privateDnsHost
        val strict = ProtectionPreferences.strictDnsEnabled(this)
        // There is deliberately no "Stop" action here. Turning the shield off from the shade in
        // one tap, at the moment of an urge, defeats it; stopping goes through the in-app pause.
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle(
                when {
                    privateDnsHost == null -> "RUPTR DNS Shield is active"
                    strict -> "Private DNS is blocked by strict mode"
                    else -> "Private DNS is bypassing DNS Shield"
                },
            )
            .setContentText(
                if (privateDnsHost == null) {
                    "Filtering DNS with your local blocklist"
                } else {
                    "Set Private DNS to Automatic in Android network settings."
                },
            )
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setContentIntent(openApp)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "RUPTR DNS Shield",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows when RUPTR's local DNS shield is active"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val ACTION_START = "com.ruptr.app.vpn.START"
        private const val ACTION_STOP = "com.ruptr.app.vpn.STOP"
        private const val ACTION_RELOAD = "com.ruptr.app.vpn.RELOAD"

        @Volatile
        private var shieldActive = false

        /** Rebuilds a running shield so its excluded apps match the safe list. */
        fun reload(context: Context) {
            if (!shieldActive) return
            runCatching {
                context.startService(Intent(context, RuptrVpnService::class.java).setAction(ACTION_RELOAD))
            }.onFailure { Log.w(TAG, "Could not ask DNS Shield to reload", it) }
        }
        private const val CHANNEL_ID = "ruptr_dns_shield"
        private const val NOTIFICATION_ID = 102
        private const val DNS_PORT = 53
        private const val DNS_TYPE_A = 1
        private const val DNS_TYPE_AAAA = 28
        private const val DNS_TYPE_SVCB = 64
        private const val DNS_TYPE_HTTPS = 65
        /**
         * Firefox turns off its default DNS-over-HTTPS when this name does not resolve, which
         * keeps its lookups on the filtered system path instead of going around the shield.
         */
        private const val FIREFOX_DOH_CANARY_DOMAIN = "use-application-dns.net"
        private const val MTU = 1500
        private const val MAX_PACKET_BYTES = 4096
        private const val MAX_DNS_MESSAGE_BYTES = 4096
        private const val DNS_WORKER_COUNT = 4
        private const val DNS_WORK_QUEUE_CAPACITY = 96
        private const val UPSTREAM_TIMEOUT_MS = 1_500
        private const val MAX_CONSECUTIVE_UPSTREAM_FAILURES = 3
        private const val TUN_CLIENT_ADDRESS = "10.42.0.2"
        private const val TUN_CLIENT_IPV6_ADDRESS = "fd42:7275:7074::2"
        private const val TAG = "RuptrVpnService"

        private val _status = MutableStateFlow(DnsShieldStatus())
        val status: StateFlow<DnsShieldStatus> = _status.asStateFlow()

        private val _connectionActive = MutableStateFlow(false)
        val connectionActive: StateFlow<Boolean> = _connectionActive.asStateFlow()

        private fun publishStatus(status: DnsShieldStatus) {
            _status.value = status
            _connectionActive.value = status.isFiltering
        }

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RuptrVpnService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, RuptrVpnService::class.java).setAction(ACTION_STOP),
            )
        }
    }

    private data class UpstreamTarget(
        val network: Network,
        val resolvers: List<InetAddress>,
        val transport: String,
        val privateDnsHost: String? = null,
    ) {
        val resolver: InetAddress get() = resolvers.first()
    }

}

/** Builds a local fail-closed reply when DNS work cannot enter the bounded worker queue. */
internal object DnsOverloadResponder {
    fun busyResponse(packet: ByteArray): ByteArray? {
        DnsPackets.parseIpv4Udp(packet, packet.size)?.let { request ->
            if (!RuptrDnsEndpoint.accepts(request.destinationAddress, request.destinationPort)) return null
            val question = DnsPackets.parseQuestion(request.payload) ?: return null
            return DnsPackets.buildIpv4UdpResponse(
                request,
                DnsPackets.servfailResponse(request.payload, question),
            )
        }
        DnsPackets.parseIpv6Udp(packet, packet.size)?.let { request ->
            if (!RuptrDnsEndpoint.accepts(request.destinationAddress, request.destinationPort)) return null
            val question = DnsPackets.parseQuestion(request.payload) ?: return null
            return DnsPackets.buildIpv6UdpResponse(
                request,
                DnsPackets.servfailResponse(request.payload, question),
            )
        }
        return null
    }
}

/**
 * The DNS server addresses advertised by RUPTR's partial-route VPN. They are virtual endpoints,
 * never upstream destinations, so both Wi-Fi and cellular use the same interception path.
 */
internal object RuptrDnsEndpoint {
    const val IPV4_ADDRESS = "10.42.0.1"
    const val IPV6_ADDRESS = "fd42:7275:7074::1"

    private val ipv4Bytes = byteArrayOf(10, 42, 0, 1)
    private val ipv6Bytes = byteArrayOf(
        0xFD.toByte(), 0x42, 0x72, 0x75, 0x70, 0x74, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 1,
    )

    fun accepts(destinationAddress: ByteArray, destinationPort: Int): Boolean =
        destinationPort == DNS_PORT &&
            (destinationAddress.contentEquals(ipv4Bytes) || destinationAddress.contentEquals(ipv6Bytes))

    fun isEndpoint(address: InetAddress): Boolean =
        address.address.contentEquals(ipv4Bytes) || address.address.contentEquals(ipv6Bytes)

    private const val DNS_PORT = 53
}
