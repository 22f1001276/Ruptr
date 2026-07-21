package com.ruptr.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Fast on-device domain matcher. RUPTR ships with a bundled list, then safely refreshes a cached
 * adult-domain supplement from the named community sources at most once a day. No browsing data
 * or lookup request is sent to those sources: the app only downloads their public list files.
 */
object BlocklistManager {
    private const val ASSET_NAME = "blocklist.txt"
    private const val CACHE_DIRECTORY = "ruptr-blocklists"
    // A versioned filename makes an existing device fetch the expanded source set once.
    private const val CACHE_FILE_NAME = "community-adult-domains-v5.txt"
    private const val UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1_000
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val MAX_SOURCE_BYTES = 24_000_000L
    private const val MAX_SOURCE_CHARS = 24_000_000
    private const val MAX_SOURCE_LINE_CHARS = 4_096
    private const val MAX_CACHE_BYTES = 32L * 1024 * 1024
    // This is large enough to add coverage for regional and lesser-known domains, without
    // making an entry-level phone retain an unnecessarily large Java heap after an idle wake.
    private const val MAX_COMMUNITY_DOMAINS = 700_000
    private const val MIN_VALID_UPDATE_DOMAINS = 50_000
    private const val MIN_SUCCESSFUL_UPDATE_SOURCES = 3

    /** Independently maintained adult-domain sources, combined only as whole-domain rules. */
    const val COMMUNITY_SOURCES_LABEL =
        "OISD NSFW + HaGeZi NSFW + Block List Project + StevenBlack + Porn Domains + EasyList Adult"

    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshInFlight = AtomicBoolean(false)

    /**
     * Domain strings are needed only while parsing. Retaining hundreds of thousands of String and
     * HashMap-node objects caused GC pauses during Enable All; a primitive hash set keeps the
     * hot-path lookup O(1) without keeping those allocations alive.
     */
    @Volatile
    private var domains: DomainHashSet? = null

    fun loadFromAssets(context: Context) {
        if (domains != null) return
        synchronized(this) {
            if (domains == null) domains = buildSet(context)
        }
    }

    /**
     * Starts a non-blocking refresh only on a validated, unmetered physical network. The bundled
     * list remains usable everywhere, so a background update never needs to spend mobile data or
     * make a third-party list request while a user is on a metered connection.
     */
    fun refreshCommunitySources(context: Context) {
        val appContext = context.applicationContext
        refreshScope.launch {
            refreshIfDueAutomatically(appContext, BlocklistRefreshCancellation())
        }
    }

    /** Used by Android's scheduled job; the bundled list remains available while it runs. */
    internal fun refreshIfDueForScheduler(
        context: Context,
        cancellation: BlocklistRefreshCancellation = BlocklistRefreshCancellation(),
    ): BlocklistRefreshResult = refreshIfDueAutomatically(context.applicationContext, cancellation)

    /** Returns false until [loadFromAssets] has completed. */
    fun isBlocked(domain: String): Boolean {
        var candidate = normalizeDomain(domain)
        val blocklist = domains ?: return false
        while (candidate.isNotEmpty()) {
            if (blocklist.contains(candidate)) return true
            candidate = candidate.substringAfter('.', missingDelimiterValue = "")
        }
        return false
    }

    internal fun isBlocked(domain: String, blocklist: Set<String>): Boolean {
        var candidate = normalizeDomain(domain)
        while (candidate.isNotEmpty()) {
            if (candidate in blocklist) return true
            candidate = candidate.substringAfter('.', missingDelimiterValue = "")
        }
        return false
    }

    private fun refreshIfDueAutomatically(
        context: Context,
        cancellation: BlocklistRefreshCancellation,
    ): BlocklistRefreshResult {
        if (cancellation.isCancelled()) return BlocklistRefreshResult.CANCELLED
        if (!hasEligibleRefreshNetwork(context)) return BlocklistRefreshResult.SKIPPED_NETWORK
        if (!refreshInFlight.compareAndSet(false, true)) return BlocklistRefreshResult.SKIPPED_IN_FLIGHT

        return try {
            refreshIfDue(context, cancellation)
        } catch (error: Throwable) {
            if (cancellation.isCancelled()) {
                BlocklistRefreshResult.CANCELLED
            } else {
                Log.w(TAG, "Community blocklist refresh failed", error)
                BlocklistRefreshResult.FAILED
            }
        } finally {
            refreshInFlight.set(false)
        }
    }

    private fun refreshIfDue(
        context: Context,
        cancellation: BlocklistRefreshCancellation,
    ): BlocklistRefreshResult {
        if (cancellation.isCancelled()) return BlocklistRefreshResult.CANCELLED
        val cacheFile = cacheFile(context)
        if (cacheFile.exists() && System.currentTimeMillis() - cacheFile.lastModified() < UPDATE_INTERVAL_MS) {
            return BlocklistRefreshResult.NOT_DUE
        }

        val refreshed = HashSet<String>(MAX_COMMUNITY_DOMAINS)
        var successfulSources = 0
        COMMUNITY_SOURCES.forEach { source ->
            if (refreshed.size >= MAX_COMMUNITY_DOMAINS) return@forEach
            when (fetchDomains(source, refreshed, cancellation)) {
                SourceFetchResult.SUCCESS -> successfulSources++
                SourceFetchResult.CANCELLED -> return BlocklistRefreshResult.CANCELLED
                SourceFetchResult.FAILED -> Unit
            }
        }
        val previousCount = cacheFile.takeIf(File::exists)
            ?.let { countCachedDomains(it, cancellation) }
        if (cancellation.isCancelled()) return BlocklistRefreshResult.CANCELLED
        // A malformed or oversized old cache is not a safe baseline to compare against. Keep it
        // intact and wait for a later refresh rather than replacing it blindly.
        if (cacheFile.exists() && previousCount == null) return BlocklistRefreshResult.FAILED
        val previousDomainCount = previousCount ?: 0
        val isTooSmallComparedWithCache = previousDomainCount > 0 &&
            refreshed.size < (previousDomainCount * MIN_REFRESH_RETENTION_FRACTION)
        if (
            successfulSources < MIN_SUCCESSFUL_UPDATE_SOURCES ||
            refreshed.size < MIN_VALID_UPDATE_DOMAINS ||
            isTooSmallComparedWithCache
        ) {
            Log.w(
                TAG,
                "Keeping the existing adult-domain cache; refresh was incomplete " +
                    "(sources=$successfulSources, domains=${refreshed.size}, previous=$previousDomainCount).",
            )
            return BlocklistRefreshResult.FAILED
        }

        cacheFile.parentFile?.mkdirs()
        val temporary = File(cacheFile.parentFile, "${cacheFile.name}.${UUID.randomUUID()}.new")
        try {
            if (!writeRefreshedCache(temporary, refreshed, cancellation)) {
                return if (cancellation.isCancelled()) {
                    BlocklistRefreshResult.CANCELLED
                } else {
                    BlocklistRefreshResult.FAILED
                }
            }
            if (cancellation.isCancelled()) return BlocklistRefreshResult.CANCELLED
            if (!replaceFileAtomically(temporary, cacheFile)) return BlocklistRefreshResult.FAILED

            // If neither protection service is live yet, keep this refresh as a compact file only.
            // The first live detector/VPN load will build the HashSet off the UI path.
            if (!cancellation.isCancelled() && cacheFile.exists() && domains != null) {
                runCatching { buildSet(context) }
                    .onSuccess { domains = it }
                    .onFailure { error -> Log.w(TAG, "Updated cache will load on the next protection start", error) }
            }
            return if (cancellation.isCancelled()) {
                BlocklistRefreshResult.CANCELLED
            } else {
                BlocklistRefreshResult.UPDATED
            }
        } finally {
            // Never delete the established cache here. A failed replacement must leave the last
            // known-good list available for both the VPN and accessibility detector.
            temporary.delete()
        }
    }

    private fun fetchDomains(
        source: CommunitySource,
        into: MutableSet<String>,
        cancellation: BlocklistRefreshCancellation,
    ): SourceFetchResult {
        val resolvedUrl = when (source.format) {
            SourceFormat.DOMAIN_LIST -> source.url
            SourceFormat.BON_APPETIT_META -> when (val discovery = discoverBonAppetitListUrl(source.url, cancellation)) {
                is UrlDiscovery.Ready -> discovery.url
                UrlDiscovery.CANCELLED -> return SourceFetchResult.CANCELLED
                UrlDiscovery.FAILED -> return SourceFetchResult.FAILED
            }
        }
        if (cancellation.isCancelled()) return SourceFetchResult.CANCELLED

        val connection = runCatching { openConnection(resolvedUrl) }
            .getOrElse { error ->
                Log.w(TAG, "Could not open ${source.name} blocklist source", error)
                return SourceFetchResult.FAILED
            }
        if (!cancellation.attach(connection)) return SourceFetchResult.CANCELLED

        return try {
            val stream = verifiedInputStream(
                connection = connection,
                requestedUrl = resolvedUrl,
                maxBytes = MAX_SOURCE_BYTES,
                cancellation = cancellation,
            ) ?: return if (cancellation.isCancelled()) SourceFetchResult.CANCELLED else SourceFetchResult.FAILED
            val sourceDomains = HashSet<String>()
            var parsedForSource = 0
            val readStatus = stream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                readBoundedLines(
                    reader = reader,
                    maxCharacters = MAX_SOURCE_CHARS,
                    maxLineCharacters = MAX_SOURCE_LINE_CHARS,
                    isCancelled = cancellation::isCancelled,
                ) { line ->
                    parseDomainLine(line)?.let { domain ->
                        parsedForSource++
                        sourceDomains.add(domain)
                    }
                    sourceDomains.size < source.maxDomains
                }
            }
            when (readStatus) {
                BoundedReadStatus.CANCELLED -> SourceFetchResult.CANCELLED
                BoundedReadStatus.TOO_LARGE,
                BoundedReadStatus.LINE_TOO_LONG,
                -> {
                    Log.w(TAG, "Ignoring oversized ${source.name} blocklist source ($readStatus)")
                    SourceFetchResult.FAILED
                }
                BoundedReadStatus.COMPLETE -> {
                    if (parsedForSource == 0) {
                        SourceFetchResult.FAILED
                    } else {
                        sourceDomains.forEach { domain ->
                            if (into.size < MAX_COMMUNITY_DOMAINS) into.add(domain)
                        }
                        SourceFetchResult.SUCCESS
                    }
                }
            }
        } catch (error: Throwable) {
            if (cancellation.isCancelled()) {
                SourceFetchResult.CANCELLED
            } else {
                Log.w(TAG, "Could not refresh ${source.name}", error)
                SourceFetchResult.FAILED
            }
        } finally {
            cancellation.detach(connection)
            connection.disconnect()
        }
    }

    /** Bon-Appetit rotates its generated filename; its tiny metadata document supplies it. */
    private fun discoverBonAppetitListUrl(
        metadataUrl: String,
        cancellation: BlocklistRefreshCancellation,
    ): UrlDiscovery {
        if (cancellation.isCancelled()) return UrlDiscovery.CANCELLED
        val connection = runCatching { openConnection(metadataUrl) }
            .getOrElse { error ->
                Log.w(TAG, "Could not open Porn Domains metadata", error)
                return UrlDiscovery.FAILED
            }
        if (!cancellation.attach(connection)) return UrlDiscovery.CANCELLED

        return try {
            val stream = verifiedInputStream(
                connection = connection,
                requestedUrl = metadataUrl,
                maxBytes = MAX_METADATA_BYTES.toLong(),
                cancellation = cancellation,
            ) ?: return if (cancellation.isCancelled()) UrlDiscovery.CANCELLED else UrlDiscovery.FAILED
            val metadata = stream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                readBoundedText(reader, MAX_METADATA_CHARS, cancellation::isCancelled)
            }
            when (metadata.status) {
                BoundedReadStatus.CANCELLED -> UrlDiscovery.CANCELLED
                BoundedReadStatus.TOO_LARGE,
                BoundedReadStatus.LINE_TOO_LONG,
                -> {
                    Log.w(TAG, "Ignoring oversized Porn Domains metadata (${metadata.status})")
                    UrlDiscovery.FAILED
                }
                BoundedReadStatus.COMPLETE -> {
                    val rawUrl = runCatching {
                        JSONObject(metadata.value)
                            .getJSONObject("blocklist")
                            .getString("raw_url")
                    }.getOrNull()
                    rawUrl?.takeIf(::isApprovedBonAppetitUrl)
                        ?.let(UrlDiscovery::Ready)
                        ?: UrlDiscovery.FAILED
                }
            }
        } catch (error: Throwable) {
            if (cancellation.isCancelled()) {
                UrlDiscovery.CANCELLED
            } else {
                Log.w(TAG, "Could not refresh Porn Domains metadata", error)
                UrlDiscovery.FAILED
            }
        } finally {
            cancellation.detach(connection)
            connection.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            // Source URLs are explicit, trusted HTTPS origins. A redirect can silently change the
            // publisher or downgrade transport, so refuse it instead of following it.
            instanceFollowRedirects = false
            requestMethod = "GET"
            setRequestProperty("User-Agent", "RUPTR-Android-Blocklist-Refresh/1.0")
        }

    private fun hasEligibleRefreshNetwork(context: Context): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return connectivity.allNetworks.any { network ->
            val capabilities = connectivity.getNetworkCapabilities(network) ?: return@any false
            automaticRefreshNetworkAllowed(
                hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                isUnmetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                isVpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
            )
        }
    }

    /** Small pure policy seam so the network-cost guarantee stays unit-testable. */
    internal fun automaticRefreshNetworkAllowed(
        hasInternet: Boolean,
        isValidated: Boolean,
        isUnmetered: Boolean,
        isVpn: Boolean,
    ): Boolean = hasInternet && isValidated && isUnmetered && !isVpn

    /**
     * Opens only the exact HTTPS origin that was configured in source. Redirects are disabled, but
     * the final URL is still checked defensively in case a platform implementation changes that
     * behavior. Content-Length is only an early rejection; streaming readers enforce the real cap.
     */
    private fun verifiedInputStream(
        connection: HttpURLConnection,
        requestedUrl: String,
        maxBytes: Long,
        cancellation: BlocklistRefreshCancellation,
    ): InputStream? {
        if (cancellation.isCancelled()) return null
        val responseCode = connection.responseCode
        if (cancellation.isCancelled()) return null
        val requested = URL(requestedUrl)
        val actual = connection.url
        val hasTrustedOrigin = actual.protocol.equals("https", ignoreCase = true) &&
            actual.host.equals(requested.host, ignoreCase = true) &&
            actual.port == requested.port
        if (responseCode !in HTTP_SUCCESS_RANGE || !hasTrustedOrigin) {
            Log.w(TAG, "Ignoring unexpected blocklist response from ${requested.host} (status=$responseCode)")
            return null
        }
        if (connection.contentLengthLong > maxBytes) {
            Log.w(TAG, "Ignoring oversized blocklist response from ${requested.host}")
            return null
        }
        return connection.inputStream
    }

    private fun isApprovedBonAppetitUrl(value: String): Boolean = runCatching {
        val url = URL(value)
        url.protocol.equals("https", ignoreCase = true) &&
            url.host.equals("raw.githubusercontent.com", ignoreCase = true) &&
            url.path.startsWith("/Bon-Appetit/porn-domains/")
    }.getOrDefault(false)

    /**
     * Counts a previously accepted cache with the same limits as a refresh. A null return means
     * the old cache should be preserved rather than used as a comparison baseline.
     */
    private fun countCachedDomains(
        cache: File,
        cancellation: BlocklistRefreshCancellation,
    ): Int? {
        if (cache.length() > MAX_CACHE_BYTES) return null
        return runCatching {
        var count = 0
        val status = cache.bufferedReader(StandardCharsets.UTF_8).use { reader ->
            readBoundedLines(
                reader = reader,
                maxCharacters = MAX_CACHE_BYTES.toInt(),
                maxLineCharacters = MAX_SOURCE_LINE_CHARS,
                isCancelled = cancellation::isCancelled,
            ) { line ->
                if (parseDomainLine(line) != null) count++
                true
            }
        }
        if (status == BoundedReadStatus.COMPLETE) count else null
        }.getOrNull()
    }

    /** Writes a fully bounded temporary file and syncs it before its atomic replacement. */
    private fun writeRefreshedCache(
        temporary: File,
        refreshed: Set<String>,
        cancellation: BlocklistRefreshCancellation,
    ): Boolean = runCatching {
        FileOutputStream(temporary).use outputUse@ { output ->
            output.bufferedWriter(StandardCharsets.UTF_8).use writerUse@ { writer ->
                var writtenBytes = 0L
                refreshed.forEach { domain ->
                    if (cancellation.isCancelled()) return@writerUse false
                    val entryBytes = domain.toByteArray(StandardCharsets.UTF_8).size + 1L
                    if (writtenBytes + entryBytes > MAX_CACHE_BYTES) {
                        Log.w(TAG, "Refusing community blocklist cache larger than $MAX_CACHE_BYTES bytes")
                        return@writerUse false
                    }
                    writer.appendLine(domain)
                    writtenBytes += entryBytes
                }
                writer.flush()
                output.fd.sync()
                true
            }
        }
    }.onFailure { error ->
        if (!cancellation.isCancelled()) Log.w(TAG, "Could not write refreshed community blocklist", error)
    }.getOrDefault(false)

    /**
     * Replaces only after a complete temporary cache exists. There is intentionally no delete-old
     * fallback: a failed move must leave the previous cache untouched.
     */
    internal fun replaceFileAtomically(temporary: File, destination: File): Boolean {
        val sourcePath = temporary.toPath()
        val destinationPath = destination.toPath()
        return runCatching {
            Files.move(
                sourcePath,
                destinationPath,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            true
        }.recoverCatching {
            // Some filesystems do not support ATOMIC_MOVE with replacement. The fallback still
            // asks the filesystem to replace in one move and never deletes the old file itself.
            Files.move(sourcePath, destinationPath, StandardCopyOption.REPLACE_EXISTING)
            true
        }.onFailure { error ->
            Log.w(TAG, "Could not replace community blocklist cache", error)
        }.getOrDefault(false)
    }

    /** Reads bounded metadata without allocating beyond the advertised character cap. */
    internal fun readBoundedText(
        reader: Reader,
        maxCharacters: Int,
        isCancelled: () -> Boolean,
    ): BoundedTextRead {
        require(maxCharacters >= 0)
        val value = StringBuilder(minOf(maxCharacters, READ_BUFFER_CHARS))
        val buffer = CharArray(READ_BUFFER_CHARS)
        while (true) {
            if (isCancelled()) return BoundedTextRead(BoundedReadStatus.CANCELLED)
            val remaining = maxCharacters - value.length
            if (remaining == 0) {
                return if (reader.read() == -1) {
                    BoundedTextRead(BoundedReadStatus.COMPLETE, value.toString())
                } else {
                    BoundedTextRead(BoundedReadStatus.TOO_LARGE)
                }
            }
            val read = reader.read(buffer, 0, minOf(buffer.size, remaining))
            if (read < 0) return BoundedTextRead(BoundedReadStatus.COMPLETE, value.toString())
            if (read == 0) continue
            value.append(buffer, 0, read)
        }
    }

    /**
     * Streams source files in fixed buffers. Unlike BufferedReader.readLine(), a malformed single
     * line can never allocate an unbounded String before limits are enforced.
     */
    internal fun readBoundedLines(
        reader: Reader,
        maxCharacters: Int,
        maxLineCharacters: Int,
        isCancelled: () -> Boolean,
        onLine: (String) -> Boolean,
    ): BoundedReadStatus {
        require(maxCharacters >= 0)
        require(maxLineCharacters > 0)
        val buffer = CharArray(READ_BUFFER_CHARS)
        val line = StringBuilder(minOf(maxLineCharacters, READ_BUFFER_CHARS))
        var consumedCharacters = 0

        fun emitLine(): Boolean {
            if (line.isEmpty()) return true
            val continueReading = onLine(line.toString())
            line.setLength(0)
            return continueReading
        }

        while (true) {
            if (isCancelled()) return BoundedReadStatus.CANCELLED
            val read = reader.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            for (index in 0 until read) {
                if (isCancelled()) return BoundedReadStatus.CANCELLED
                if (++consumedCharacters > maxCharacters) return BoundedReadStatus.TOO_LARGE
                when (val character = buffer[index]) {
                    '\n' -> if (!emitLine()) return BoundedReadStatus.COMPLETE
                    '\r' -> Unit
                    else -> {
                        if (line.length >= maxLineCharacters) return BoundedReadStatus.LINE_TOO_LONG
                        line.append(character)
                    }
                }
            }
        }
        if (isCancelled()) return BoundedReadStatus.CANCELLED
        emitLine()
        return BoundedReadStatus.COMPLETE
    }

    private fun buildSet(context: Context): DomainHashSet {
        val cache = cacheFile(context).takeIf { it.exists() && it.length() <= MAX_CACHE_BYTES }
        val expectedDomains = ESTIMATED_BUNDLED_DOMAINS + ((cache?.length() ?: 0L) / ESTIMATED_CACHE_BYTES_PER_DOMAIN)
            .toInt()
            .coerceAtMost(MAX_COMMUNITY_DOMAINS)
        return DomainHashSet(expectedDomains).apply {
            addBundledDomains(context)
            if (cache != null) {
                cache.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                    readBoundedLines(
                        reader = reader,
                        maxCharacters = MAX_CACHE_BYTES.toInt(),
                        maxLineCharacters = MAX_SOURCE_LINE_CHARS,
                        isCancelled = { false },
                    ) { line ->
                        parseDomainLine(line)?.let(::add)
                        true
                    }
                }
            } else if (cacheFile(context).exists()) {
                Log.w(TAG, "Ignoring oversized cached community blocklist")
            }
        }
    }

    private fun DomainHashSet.addBundledDomains(context: Context) {
        context.assets.open(ASSET_NAME).bufferedReader().useLines { lines ->
            lines.mapNotNull(::parseDomainLine).forEach(::add)
        }
    }

    private fun cacheFile(context: Context): File = File(
        File(context.filesDir, CACHE_DIRECTORY),
        CACHE_FILE_NAME,
    )

    internal fun parseDomainLine(line: String): String? {
        val value = line.substringBefore('#').trim()
        if (value.isEmpty()) return null
        val candidate = when {
            value.startsWith("||") -> parseWholeDomainAdblockRule(value) ?: return null
            value.startsWith("*.") -> value.removePrefix("*.")
            value.startsWith("server=/") -> value.removePrefix("server=/").substringBefore('/')
            else -> {
                val tokens = value.split(WHITESPACE)
                if (tokens.size > 1 && tokens.first() in HOSTS_REDIRECTS) tokens[1] else tokens.first()
            }
        }
        val normalized = normalizeDomain(candidate)
        return normalized.takeIf(::isValidDomain)
    }

    private fun normalizeDomain(value: String): String = value
        .trim()
        .lowercase(Locale.ROOT)
        .removePrefix("http://")
        .removePrefix("https://")
        .removePrefix("www.")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringBefore(':')
        .trimEnd('.')

    /** Accept only rules a DNS matcher can represent exactly; path/option rules are ignored. */
    private fun parseWholeDomainAdblockRule(value: String): String? {
        val rule = value.removePrefix("||")
        val separator = rule.indexOf('^')
        val domain = if (separator >= 0) rule.substring(0, separator) else rule
        val modifiers = if (separator >= 0) rule.substring(separator + 1) else ""
        if (modifiers.isNotEmpty() || domain.any { it == '/' || it == '?' || it == '*' || it == '$' }) {
            return null
        }
        return domain
    }

    /** Turns a friendly user entry (domain or URL) into a safe whole-domain rule. */
    internal fun normalizeDomainInput(value: String): String? =
        normalizeDomain(value).takeIf(::isValidDomain)

    private fun isValidDomain(value: String): Boolean =
        value.length in 3..253 &&
            '.' in value &&
            value !in HOSTS_REDIRECTS &&
            value.all { it.isLetterOrDigit() || it == '.' || it == '-' } &&
            value.split('.').all { label -> label.isNotEmpty() && label.length <= 63 && !label.startsWith('-') && !label.endsWith('-') }

    internal fun resetForTests() {
        domains = null
    }

    /** Compact primitive hash set: ~8–16 MB for the full cache instead of retaining 50+ MB of strings. */
    private class DomainHashSet(expectedSize: Int) {
        private var table = LongArray(capacityFor(expectedSize))
        private var threshold = (table.size * LOAD_FACTOR).toInt()
        private var size = 0

        fun add(domain: String) {
            addHash(hash(domain))
        }

        fun contains(domain: String): Boolean {
            val hash = hash(domain)
            var index = indexFor(hash)
            while (true) {
                val stored = table[index]
                if (stored == EMPTY) return false
                if (stored == hash) return true
                index = (index + 1) and (table.size - 1)
            }
        }

        private fun addHash(hash: Long) {
            if (size >= threshold) grow()
            var index = indexFor(hash)
            while (true) {
                val stored = table[index]
                if (stored == hash) return
                if (stored == EMPTY) {
                    table[index] = hash
                    size++
                    return
                }
                index = (index + 1) and (table.size - 1)
            }
        }

        private fun grow() {
            val previous = table
            table = LongArray(previous.size shl 1)
            threshold = (table.size * LOAD_FACTOR).toInt()
            size = 0
            previous.filter { it != EMPTY }.forEach(::addHash)
        }

        private fun indexFor(hash: Long): Int {
            var mixed = hash
            mixed = mixed xor (mixed ushr 33)
            mixed *= -49064778989728563L
            mixed = mixed xor (mixed ushr 33)
            return mixed.toInt() and (table.size - 1)
        }

        private fun hash(value: String): Long {
            var hash = FNV_OFFSET_BASIS
            value.forEach { character ->
                hash = (hash xor character.code.toLong()) * FNV_PRIME
            }
            return if (hash == EMPTY) Long.MIN_VALUE else hash
        }

        private companion object {
            private const val EMPTY = 0L
            private const val LOAD_FACTOR = 0.68
            private const val FNV_OFFSET_BASIS = -3750763034362895579L
            private const val FNV_PRIME = 1099511628211L

            private fun capacityFor(expectedSize: Int): Int {
                var capacity = 1
                val required = (expectedSize / LOAD_FACTOR).toInt().coerceAtLeast(16)
                while (capacity < required) capacity = capacity shl 1
                return capacity
            }
        }
    }

    private data class CommunitySource(
        val name: String,
        val url: String,
        val format: SourceFormat = SourceFormat.DOMAIN_LIST,
        val maxDomains: Int,
    )

    private enum class SourceFormat { DOMAIN_LIST, BON_APPETIT_META }

    private enum class SourceFetchResult { SUCCESS, FAILED, CANCELLED }

    private sealed interface UrlDiscovery {
        data class Ready(val url: String) : UrlDiscovery
        data object FAILED : UrlDiscovery
        data object CANCELLED : UrlDiscovery
    }

    private val COMMUNITY_SOURCES = listOf(
        CommunitySource(
            name = "OISD NSFW",
            url = "https://nsfw.oisd.nl/",
            maxDomains = 220_000,
        ),
        CommunitySource(
            name = "HaGeZi NSFW",
            url = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/nsfw.txt",
            maxDomains = 120_000,
        ),
        CommunitySource(
            name = "Block List Project",
            url = "https://blocklistproject.github.io/Lists/porn.txt",
            maxDomains = 120_000,
        ),
        CommunitySource(
            name = "StevenBlack porn",
            url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/alternates/porn-only/hosts",
            maxDomains = 80_000,
        ),
        CommunitySource(
            name = "Porn Domains",
            url = "https://raw.githubusercontent.com/Bon-Appetit/porn-domains/main/meta.json",
            format = SourceFormat.BON_APPETIT_META,
            maxDomains = 120_000,
        ),
        CommunitySource(
            name = "EasyList Adult",
            url = "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/easylist_adult/adult_specific_block.txt",
            maxDomains = 40_000,
        ),
    )

    private const val MAX_METADATA_CHARS = 64_000
    private const val MAX_METADATA_BYTES = 128_000
    private const val ESTIMATED_BUNDLED_DOMAINS = 170_000
    private const val ESTIMATED_CACHE_BYTES_PER_DOMAIN = 16L
    private const val MIN_REFRESH_RETENTION_FRACTION = 0.70
    private const val READ_BUFFER_CHARS = 8_192
    private val HTTP_SUCCESS_RANGE = 200..299
    private val WHITESPACE = Regex("\\s+")
    private val HOSTS_REDIRECTS = setOf("0.0.0.0", "127.0.0.1", "::1", "::")
    private const val TAG = "BlocklistManager"
}

/** Result of a best-effort automatic public-list refresh. */
internal enum class BlocklistRefreshResult {
    UPDATED,
    NOT_DUE,
    SKIPPED_NETWORK,
    SKIPPED_IN_FLIGHT,
    CANCELLED,
    FAILED,
    ;

    val shouldRetry: Boolean get() = this == FAILED
}

/**
 * Lets JobService stop a refresh without waiting for a network read timeout. The connection is
 * owned by the active source fetch and is disconnected exactly once when Android stops the job.
 */
internal class BlocklistRefreshCancellation {
    private val cancelled = AtomicBoolean(false)
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    fun cancel() {
        cancelled.set(true)
        activeConnection.getAndSet(null)?.disconnect()
    }

    fun isCancelled(): Boolean = cancelled.get()

    fun attach(connection: HttpURLConnection): Boolean {
        if (cancelled.get()) {
            connection.disconnect()
            return false
        }
        activeConnection.set(connection)
        if (cancelled.get()) {
            activeConnection.compareAndSet(connection, null)
            connection.disconnect()
            return false
        }
        return true
    }

    fun detach(connection: HttpURLConnection) {
        activeConnection.compareAndSet(connection, null)
    }
}

/** The bounded reader never returns partially accepted data after a limit violation. */
internal enum class BoundedReadStatus { COMPLETE, TOO_LARGE, LINE_TOO_LONG, CANCELLED }

internal data class BoundedTextRead(
    val status: BoundedReadStatus,
    val value: String = "",
)
