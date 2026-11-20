package com.ruptr.app.services

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import com.ruptr.app.R
import com.ruptr.app.ui.settings.UninstallGuardActivity
import com.ruptr.app.data.BlocklistManager
import com.ruptr.app.ui.blockmode.BlockModeActivity
import com.ruptr.app.ui.overlay.OverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

/**
 * Layer 1 of RUPTR's protection. The service only observes the active window of
 * configured browser packages and sends an in-app interruption signal when a local
 * blocklist or keyword matches. It never stores page text. Screenshots are taken only when the
 * user has turned on the opt-in [ScreenGuard], which scores each frame on the device and
 * releases it immediately.
 */
class RuptrAccessibilityService : AccessibilityService() {
    private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val triggerGate = TriggerGate()
    private val inferenceGate = InferenceGate()
    private val blockModeGate = BlockModeBarrierGate()
    private val browserForegroundGate = BrowserForegroundGate()
    private val domainScanGate = DomainScanGate()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingDomainScans = ConcurrentHashMap.newKeySet<Runnable>()
    private val pendingBlockModeBarriers = ConcurrentHashMap<Runnable, String>()
    private lateinit var queryRiskClassifier: OnDeviceExplicitContentClassifier
    private var pendingInference: Job? = null
    private var screenGuard: ScreenGuard? = null

    private var pendingTamperScan: Runnable? = null

    /** Home screen apps, whose own uninstall dialog some OEM launchers (Vivo, Xiaomi) show. */
    private val launcherPackages: Set<String> by lazy {
        runCatching {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName?.lowercase() }
                .filterNot { it == packageName.lowercase() }
                .toSet()
        }.getOrDefault(emptySet())
    }

    @Volatile
    private var pendingQuery = ""

    @Volatile
    private var blocklistReady = false

    @Volatile
    private var detectorBound = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Connected again, whether RUPTR resumed itself or the user switched it on: not paused.
        DetectorStepAside.onDetectorConnected(applicationContext)
        detectorBound = true
        blocklistReady = false
        publishDetectorActive(false)
        // Android owns this service's lifecycle. Re-start the coordinator when it reconnects so
        // an intervention can still appear after idle time or a process reclaim.
        runCatching { RuptrForegroundService.start(applicationContext) }
        queryRiskClassifier = OnDeviceExplicitContentClassifier()
        screenGuard?.stop()
        screenGuard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ScreenGuard(this) { launchInterruption() }
        } else {
            null
        }
        prepareBlocklist()
    }

    private fun prepareBlocklist(attempt: Int = 0) {
        workerScope.launch {
            runCatching { BlocklistManager.loadFromAssets(applicationContext) }
                .onSuccess {
                    blocklistReady = true
                    publishDetectorActive(true)
                }
                .onFailure { error ->
                    Log.e(TAG, "Could not prepare the accessibility blocklist", error)
                    publishDetectorActive(false)
                    if (detectorBound && attempt < BLOCKLIST_LOAD_MAX_RETRIES) {
                        delay(BLOCKLIST_RETRY_DELAY_MS)
                        if (detectorBound && !blocklistReady) prepareBlocklist(attempt + 1)
                    }
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString()?.lowercase().orEmpty()
        if (SafeApps.isSafe(this, packageName)) {
            onSafeAppEvent(event, packageName)
            return
        }
        screenGuard?.onScreenActivity()
        if (isGuardedSystemPackage(packageName)) scheduleTamperScan(event, packageName)
        val isMonitoredPackage = packageName in monitoredPackages()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !isMonitoredPackage) {
            // Do not let a query typed just before Home, Recents, or another app open an overlay
            // after the user has left its browser.
            browserForegroundGate.leave()
            cancelPendingDetectionWork()
        }
        if (
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            packageName.isNotBlank() &&
            BlockModePreferences.isEnabled(this) &&
            !BlockModePreferences.isAllowedPackage(this, packageName) &&
            blockModeGate.shouldSchedule(packageName)
        ) {
            scheduleBlockModeBarrier(packageName)
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !isMonitoredPackage) {
            return
        }
        if (!isMonitoredPackage) {
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
                checkInAppSearch(event, packageName)
            }
            return
        }

        if (browserForegroundGate.enter(packageName)) {
            // A delayed Chrome result must never be allowed to surface after the user has moved to
            // another selected browser.
            cancelPendingDetectionWork()
        }

        if (!blocklistReady || event.eventType !in OBSERVED_EVENT_TYPES) return

        // Search/keyword intent is taken only from the edited address field. Window-tree scans
        // are reserved for domain navigation below, so opening a private tab or updating page
        // chrome cannot be mistaken for a user-entered search.
        val eventAddressCandidates = addressCandidatesFromEvent(event)
        val match = findRuleMatch(eventAddressCandidates)

        if (match != null) {
            cancelPendingInference()
            if (
                isOriginStillForeground(packageName) &&
                triggerGate.shouldTrigger("$packageName:$match")
            ) {
                launchInterruption()
            }
            return
        }

        // Link navigation does not always produce an editable-field event. Re-read only the
        // address chrome after the browser settles; the gate avoids doing this for every layout
        // update while preserving a second pass for the final URL.
        if (
            event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
            eventAddressCandidates.isNotEmpty()
        ) {
            scheduleDelayedDomainScan(packageName)
        }

        if (!ProtectionPreferences.safeSearchEnabled(this)) {
            cancelPendingInference()
            return
        }

        val query = SearchQueryExtractor.firstSearchIntent(eventAddressCandidates)
        if (query == null) {
            cancelPendingInference()
            return
        }
        scheduleLocalInference(packageName, query)
    }

    /**
     * Search Guard for every other app. The typed text is matched first, with no window access;
     * the field is only looked at once the words already match, and only a field that calls
     * itself a search box can trigger. Nothing typed is stored or logged.
     */
    private fun checkInAppSearch(event: AccessibilityEvent, packageName: String) {
        if (event.isPassword || packageName.isBlank() || packageName == this.packageName) return
        if (!ProtectionPreferences.safeSearchEnabled(this)) return
        val typed = InAppSearchGuard.typedQuery(event.text) ?: return
        val candidates = listOf(typed)
        val match = BrowserContentMatcher.findKeyword(candidates, blockedKeywords())
            ?: BrowserContentMatcher.findExplicitStem(candidates)
            ?: "model".takeIf { queryRiskClassifier.isHighConfidenceRisk(typed) }
            ?: return

        val source = event.source ?: return
        try {
            if (!source.isEditable || source.isPassword) return
            val isSearchField = InAppSearchGuard.isSearchField(
                viewId = source.viewIdResourceName,
                hint = source.hintText?.toString(),
                description = source.contentDescription?.toString(),
            )
            if (!isSearchField || !triggerGate.shouldTrigger("$packageName:search:$match")) return
            // Empty the box so the same search is not one tap away when the reset ends.
            source.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
                },
            )
            launchInterruption()
        } finally {
            source.recycle()
        }
    }

    private fun scheduleLocalInference(packageName: String, query: String) {
        if (query == pendingQuery || !inferenceGate.shouldEvaluate(query)) return
        pendingInference?.cancel()
        pendingQuery = query
        pendingInference = workerScope.launch {
            // Browser accessibility fires on every keystroke; wait for a short pause so
            // each changing query costs at most one inference.
            delay(MODEL_INPUT_DEBOUNCE_MS)
            if (pendingQuery != query) return@launch
            val isRisk = queryRiskClassifier.isHighConfidenceRisk(query)
            if (pendingQuery != query || !isRisk) {
                if (pendingQuery == query) pendingQuery = ""
                return@launch
            }
            // The window tree is an Accessibility API and is read on its main thread. Re-check it
            // after the model debounce so a stale browser event cannot interrupt Home or another
            // app.
            mainHandler.post {
                if (
                    pendingQuery == query &&
                    isOriginStillForeground(packageName) &&
                    triggerGate.shouldTrigger("$packageName:model:$query")
                ) {
                    launchInterruption()
                }
                if (pendingQuery == query) {
                    pendingQuery = ""
                    pendingInference = null
                }
            }
        }
    }

    private fun cancelPendingInference() {
        pendingInference?.cancel()
        pendingInference = null
        pendingQuery = ""
    }

    private fun cancelPendingDetectionWork() {
        cancelPendingInference()
        pendingDomainScans.toList().forEach { scan ->
            mainHandler.removeCallbacks(scan)
            pendingDomainScans.remove(scan)
        }
    }

    private fun cancelPendingBlockModeBarriers() {
        pendingBlockModeBarriers.keys.toList().forEach { barrier ->
            val targetPackage = pendingBlockModeBarriers.remove(barrier)
            mainHandler.removeCallbacks(barrier)
            targetPackage?.let(blockModeGate::complete)
        }
    }

    private fun scheduleDelayedDomainScan(packageName: String) {
        if (!domainScanGate.shouldSchedule(packageName)) return

        // Chrome-family browsers can update their address node after the navigation event. A
        // quick scan keeps typed domains responsive; the follow-up catches the settled URL.
        ADDRESS_SETTLE_DELAYS_MS.forEach { delayMs ->
            lateinit var scan: Runnable
            scan = Runnable {
                pendingDomainScans.remove(scan)
                val root = activeBrowserRoot(packageName) ?: return@Runnable
                try {
                    val candidates = knownAddressCandidates(root, packageName)
                        .ifEmpty { readVisibleContent(root).addressCandidates }
                    // A search reached by tapping a suggestion, a link, voice input or the
                    // engine's own in-page box never produces an address-field edit, so the
                    // settled URL gets the same keyword and query checks as typed text.
                    val match = findRuleMatch(candidates)
                        ?: findSubmittedQueryRisk(candidates)
                        ?: findBlockedSearchVertical(candidates)
                    if (match != null && triggerGate.shouldTrigger("$packageName:$match")) {
                        cancelPendingInference()
                        // Leave the matched page first. Otherwise the same address is still on
                        // screen when the reset ends and immediately re-opens the interruption.
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        launchInterruption()
                    }
                } finally {
                    root.recycle()
                }
            }
            pendingDomainScans += scan
            mainHandler.postDelayed(scan, delayMs)
        }
    }

    /** Domain rules always apply; keyword and stem rules follow the Search Guard setting. */
    private fun findRuleMatch(candidates: List<String>): String? {
        if (candidates.isEmpty()) return null
        candidates.firstOrNull { candidate ->
            BlocklistManager.isBlocked(candidate) ||
                ProtectionPreferences.isUserBlockedDomain(this, candidate)
        }?.let { return "domain:$it" }
        if (!ProtectionPreferences.safeSearchEnabled(this)) return null
        val keyword = BrowserContentMatcher.findKeyword(candidates, blockedKeywords())
            ?: BrowserContentMatcher.findExplicitStem(candidates)
        return keyword?.let { "keyword:$it" }
    }

    /** Scores the search terms of an already-loaded results URL with the local model. */
    private fun findSubmittedQueryRisk(candidates: List<String>): String? {
        if (!ProtectionPreferences.safeSearchEnabled(this)) return null
        return candidates.asSequence()
            .mapNotNull(SearchQueryExtractor::submittedQuery)
            .firstOrNull(queryRiskClassifier::isHighConfidenceRisk)
            ?.let { "model:$it" }
    }

    /** An image or video results tab, when the user has chosen to block those. */
    private fun findBlockedSearchVertical(candidates: List<String>): String? {
        if (!ProtectionPreferences.imageSearchBlockEnabled(this)) return null
        return candidates.firstOrNull(SearchVerticalPolicy::isImageOrVideoSearch)?.let { "vertical:$it" }
    }

    /**
     * Banking, UPI and shopping apps: nothing in them is read, scored or acted on. For the apps the
     * user marked as refusing any accessibility service, the detector also switches itself off
     * with Android's ordinary disableSelf() and leaves a reminder to switch it back on.
     */
    private fun onSafeAppEvent(event: AccessibilityEvent, packageName: String) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Leaving a browser for a safe app must not let delayed browser work fire over it.
        browserForegroundGate.leave()
        cancelPendingDetectionWork()
        if (DetectorStepAside.appliesTo(this, packageName)) {
            // The reminder goes up first, so the user always has a way back.
            DetectorStepAside.onSwitchingOff(applicationContext, packageName)
            disableSelf()
        }
    }

    /** System screens that can remove or switch off RUPTR: settings, installers, store and launcher. */
    private fun isGuardedSystemPackage(packageName: String): Boolean =
        packageName in TamperGuardPolicy.GUARDED_PACKAGES ||
            packageName in TamperGuardPolicy.UNINSTALL_PROMPT_PACKAGES ||
            packageName in launcherPackages

    /**
     * Uninstall Guard (always on) and Tamper Guard (opt-in). Settings fires many content events
     * while a page builds, so they are coalesced into one read of the settled window. Only short
     * node labels are read, and only in the system apps that can remove RUPTR. The launcher is
     * read only when a window or dialog opens, not as its home screen scrolls.
     */
    private fun scheduleTamperScan(event: AccessibilityEvent, packageName: String) {
        val isLauncher = packageName in launcherPackages
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            (isLauncher || event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        ) return
        if (ProtectionPreferences.hasTamperPass(this)) return
        val tamperGuardApplies = ProtectionPreferences.tamperGuardEnabled(this) &&
            packageName in TamperGuardPolicy.GUARDED_PACKAGES
        val uninstallGuardApplies = packageName in TamperGuardPolicy.UNINSTALL_PROMPT_PACKAGES || isLauncher
        if (!tamperGuardApplies && !uninstallGuardApplies) return
        if (pendingTamperScan != null) return
        val scan = Runnable {
            pendingTamperScan = null
            if (detectorBound) checkTamperScreen(packageName)
        }
        pendingTamperScan = scan
        mainHandler.postDelayed(scan, TAMPER_SCAN_SETTLE_MS)
    }

    private fun checkTamperScreen(packageName: String) {
        val root = rootInActiveWindow ?: return
        try {
            if (root.packageName?.toString()?.lowercase() != packageName) return
            if (ProtectionPreferences.hasTamperPass(this)) return
            val labels = readScreenLabels(root)
            val appLabel = getString(R.string.app_name)

            if (TamperGuardPolicy.isUninstallPrompt(packageName, labels, appLabel, launcherPackages)) {
                if (!triggerGate.shouldTrigger("uninstall:$packageName")) return
                // Close the prompt first so it is not waiting behind the reflection, then offer the
                // deliberate route, which reopens it once every step is done.
                performGlobalAction(GLOBAL_ACTION_BACK)
                runCatching { startActivity(UninstallGuardActivity.intent(applicationContext)) }
                return
            }

            if (!ProtectionPreferences.tamperGuardEnabled(this)) return
            val isTamperScreen = TamperGuardPolicy.isTamperScreen(
                packageName = packageName,
                screenTexts = labels,
                appLabel = appLabel,
                serviceLabel = getString(R.string.accessibility_service_label),
                serviceDescription = getString(R.string.accessibility_service_description),
            )
            if (!isTamperScreen || !triggerGate.shouldTrigger("tamper:$packageName")) return
            // Back closes the uninstall dialog or leaves the page; the toast says how to get
            // there deliberately instead.
            performGlobalAction(GLOBAL_ACTION_BACK)
            Toast.makeText(this, R.string.tamper_guard_blocked, Toast.LENGTH_LONG).show()
        } finally {
            root.recycle()
        }
    }

    /** Short labels of the window's nodes. Long body text is skipped; nothing is kept. */
    private fun readScreenLabels(root: AccessibilityNodeInfo): List<String> {
        val labels = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_TAMPER_NODES) {
            val node = queue.removeFirst()
            try {
                listOfNotNull(node.text, node.contentDescription).forEach { value ->
                    val label = value.toString().trim()
                    if (label.isNotEmpty() && label.length <= MAX_TAMPER_LABEL_LENGTH) labels += label
                }
                repeat(node.childCount) { index -> node.getChild(index)?.let(queue::addLast) }
            } finally {
                if (node !== root) node.recycle()
            }
        }
        while (queue.isNotEmpty()) queue.removeFirst().recycle()
        return labels
    }

    /**
     * Asks the browser for its address view by ID. This is cheaper than walking the tree and is
     * not limited by [MAX_NODES], which a large page can exhaust before the toolbar is reached.
     * It also still answers while the toolbar is scrolled off screen.
     */
    private fun knownAddressCandidates(root: AccessibilityNodeInfo, packageName: String): List<String> {
        val candidates = mutableListOf<String>()
        for (viewId in KNOWN_ADDRESS_VIEW_IDS) {
            val nodes = runCatching {
                root.findAccessibilityNodeInfosByViewId("$packageName:id/$viewId")
            }.getOrNull().orEmpty()
            nodes.forEach { node ->
                try {
                    if (candidates.size < MAX_ADDRESS_CANDIDATES) {
                        node.text?.toString()?.trim()?.takeIf(String::isNotEmpty)?.let(candidates::add)
                        node.contentDescription?.toString()?.trim()?.takeIf(String::isNotEmpty)
                            ?.let(candidates::add)
                    }
                } finally {
                    node.recycle()
                }
            }
            if (candidates.isNotEmpty()) break
        }
        return candidates.distinct()
    }

    /** Returns an owned root only while the originating selected browser still owns the screen. */
    private fun activeBrowserRoot(packageName: String): AccessibilityNodeInfo? {
        if (
            !detectorBound ||
            !blocklistReady ||
            !browserForegroundGate.matches(packageName) ||
            packageName !in monitoredPackages()
        ) {
            return null
        }
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString()?.lowercase() == packageName) return root
        root.recycle()
        return null
    }

    private fun isOriginStillForeground(packageName: String): Boolean = activeBrowserRoot(packageName)
        ?.let { root ->
            root.recycle()
            true
        }
        ?: false

    /**
     * An enabled AccessibilityService can remain bound even if Android reclaims the optional
     * coordinator process. In that state, launch the interruption from the live detector rather
     * than dropping a trigger into a receiver that no longer exists.
     */
    private fun launchInterruption() {
        if (RuptrForegroundService.coordinatorActive.value) {
            RuptrForegroundService.sendTrigger(this, TRIGGER_LAYER)
            return
        }
        runCatching { startActivity(OverlayActivity.intent(applicationContext, TRIGGER_LAYER)) }
            .onFailure { RuptrForegroundService.sendTrigger(applicationContext, TRIGGER_LAYER) }
    }

    /**
     * A window event for the prior app can arrive just after the user has pressed Home or opened
     * RUPTR. Wait for Android to settle, then block only if that same unapproved app is still the
     * foreground window. This prevents a late barrier from covering Home or the dashboard.
     */
    private fun scheduleBlockModeBarrier(targetPackage: String) {
        lateinit var barrier: Runnable
        barrier = Runnable {
            pendingBlockModeBarriers.remove(barrier)
            try {
                if (!detectorBound) return@Runnable
                val foregroundRoot = rootInActiveWindow
                val foregroundPackage = try {
                    foregroundRoot
                        ?.packageName
                        ?.toString()
                        ?.lowercase()
                        .orEmpty()
                } finally {
                    foregroundRoot?.recycle()
                }
                val targetIsStillForeground = foregroundPackage == targetPackage
                if (
                    detectorBound &&
                    targetIsStillForeground &&
                    BlockModePreferences.isEnabled(this) &&
                    !BlockModePreferences.isAllowedPackage(this, targetPackage)
                ) {
                    runCatching { startActivity(BlockModeActivity.intent(applicationContext)) }
                }
            } finally {
                // The coalescing window ends when the settled foreground check completes. A new
                // entry into the same blocked app must schedule another barrier immediately.
                blockModeGate.complete(targetPackage)
            }
        }
        pendingBlockModeBarriers[barrier] = targetPackage
        mainHandler.postDelayed(barrier, BLOCK_MODE_FOREGROUND_SETTLE_MS)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        detectorBound = false
        blocklistReady = false
        browserForegroundGate.leave()
        cancelPendingDetectionWork()
        cancelPendingBlockModeBarriers()
        pendingTamperScan?.let(mainHandler::removeCallbacks)
        pendingTamperScan = null
        screenGuard?.stop()
        screenGuard = null
        publishDetectorActive(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detectorBound = false
        blocklistReady = false
        browserForegroundGate.leave()
        cancelPendingDetectionWork()
        cancelPendingBlockModeBarriers()
        mainHandler.removeCallbacksAndMessages(null)
        screenGuard?.stop()
        screenGuard = null
        publishDetectorActive(false)
        workerScope.cancel()
        super.onDestroy()
    }

    private fun monitoredPackages(): Set<String> = ProtectionPreferences.monitoredPackages(this)

    private fun blockedKeywords(): Set<String> = ProtectionPreferences.blockedKeywords(this)

    private fun addressCandidatesFromEvent(event: AccessibilityEvent): List<String> {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return emptyList()
        val source = event.source ?: return emptyList()
        try {
            if (!isAddressField(source)) return emptyList()

            return buildList {
                event.text.orEmpty().map(CharSequence::toString)
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .forEach(::add)
                source.text?.toString()?.trim()?.takeIf(String::isNotEmpty)?.let(::add)
            }.distinct().take(MAX_ADDRESS_CANDIDATES)
        } finally {
            source.recycle()
        }
    }

    private fun readVisibleContent(root: AccessibilityNodeInfo): VisibleContent {
        val addressCandidates = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var visited = 0

        while (queue.isNotEmpty() && visited++ < MAX_NODES) {
            val node = queue.removeFirst()
            try {
                if (node.isVisibleToUser) {
                    if (isAddressField(node) && addressCandidates.size < MAX_ADDRESS_CANDIDATES) {
                        node.text?.toString()?.trim()?.takeIf(String::isNotEmpty)?.let(addressCandidates::add)
                        node.contentDescription?.toString()?.trim()?.takeIf(String::isNotEmpty)
                            ?.let(addressCandidates::add)
                    }
                }

                repeat(node.childCount) { index ->
                    node.getChild(index)?.let(queue::addLast)
                }
            } finally {
                if (node !== root) node.recycle()
            }
        }

        while (queue.isNotEmpty()) queue.removeFirst().recycle()

        return VisibleContent(addressCandidates)
    }

    private fun isAddressField(node: AccessibilityNodeInfo): Boolean {
        val viewId = node.viewIdResourceName.orEmpty().lowercase()
        if (
            viewId.contains("url_bar") ||
            viewId.contains("address_bar") ||
            viewId.contains("omnibox") ||
            viewId.contains("location_bar") ||
            viewId.contains("toolbar_url") ||
            viewId.contains("url_view") ||
            viewId.contains("omnibar") ||
            viewId.contains("url_field") ||
            viewId.contains("addressbar") ||
            viewId.endsWith("/url")
        ) return true

        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.top > addressChromeBottom()) return false

        // Browser vendors do not all expose a stable resource ID. A labelled browser field is a
        // safe fallback, while an unlabelled editable field must already look like a URL. That
        // avoids inspecting an in-page search box in split-screen or landscape mode.
        val accessibilityLabel = listOfNotNull(
            node.contentDescription?.toString(),
            node.hintText?.toString(),
        ).joinToString(" ").lowercase()
        if (
            node.isEditable &&
            (accessibilityLabel.contains("address") || accessibilityLabel.contains("url") ||
                accessibilityLabel.contains("omnibox") || accessibilityLabel.contains("search or type"))
        ) {
            // Label-only nodes can otherwise be an in-page search box. A real omnibox accepts
            // text entry; non-editable browser chrome still reaches the URL-shaped fallback.
            return true
        }

        // Some Chromium builds expose the current host as an unlabelled TextView. Restrict every
        // unlabelled fallback, including editable fields, to a short URL-shaped value in the top
        // browser chrome; page body text is not collected or retained.
        val visibleValue = node.text?.toString()?.trim().orEmpty()
        return visibleValue.length <= MAX_BROWSER_ADDRESS_LENGTH &&
            visibleValue.none(Char::isWhitespace) &&
            visibleValue.contains('.') &&
            BlocklistManager.normalizeDomainInput(visibleValue) != null
    }

    private fun addressChromeBottom(): Int = (resources.displayMetrics.heightPixels * ADDRESS_CHROME_HEIGHT_FRACTION)
        .toInt()
        .coerceIn(ADDRESS_FIELD_MIN_TOP_PX, ADDRESS_FIELD_MAX_TOP_PX)

    private data class VisibleContent(
        val addressCandidates: List<String>,
    )

    private class TriggerGate {
        private var lastMatchKey = ""
        private var lastTriggeredAt = 0L

        @Synchronized
        fun shouldTrigger(matchKey: String): Boolean {
            val now = System.currentTimeMillis()
            if (matchKey == lastMatchKey && now - lastTriggeredAt < TRIGGER_COOLDOWN_MS) return false
            lastMatchKey = matchKey
            lastTriggeredAt = now
            return true
        }
    }

    private class InferenceGate {
        private var lastQuery = ""
        private var lastStartedAt = 0L

        @Synchronized
        fun shouldEvaluate(query: String): Boolean {
            val now = System.currentTimeMillis()
            if (query == lastQuery && now - lastStartedAt < REPEAT_INFERENCE_GUARD_MS) return false
            lastQuery = query
            lastStartedAt = now
            return true
        }
    }

    /** Keeps content-change storms from indefinitely postponing the settled-address read. */
    private class DomainScanGate {
        private var lastPackage = ""
        private var lastScheduledAt = 0L

        @Synchronized
        fun shouldSchedule(packageName: String): Boolean {
            val now = System.currentTimeMillis()
            if (packageName == lastPackage && now - lastScheduledAt < DOMAIN_SCAN_DEBOUNCE_MS) return false
            lastPackage = packageName
            lastScheduledAt = now
            return true
        }
    }

    companion object {
        const val TRIGGER_LAYER = "accessibility"

        private val _detectorActive = MutableStateFlow(false)
        /** True only while Android has RUPTR's service bound and its domain list is ready. */
        val detectorActive: StateFlow<Boolean> = _detectorActive.asStateFlow()

        private fun publishDetectorActive(active: Boolean) {
            _detectorActive.value = active
        }

        private val OBSERVED_EVENT_TYPES = setOf(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
        )
        /** Chromium family, Samsung Internet, Firefox/Focus, DuckDuckGo and Opera, in that order. */
        private val KNOWN_ADDRESS_VIEW_IDS = listOf(
            "url_bar",
            "location_bar_edit_text",
            "mozac_browser_toolbar_url_view",
            "omnibarTextInput",
            "url_field",
        )
        private const val MAX_NODES = 250
        private const val MAX_TAMPER_NODES = 400
        private const val MAX_TAMPER_LABEL_LENGTH = 400
        private const val TAMPER_SCAN_SETTLE_MS = 150L
        private const val MAX_ADDRESS_CANDIDATES = 4
        private const val ADDRESS_FIELD_MIN_TOP_PX = 420
        private const val ADDRESS_FIELD_MAX_TOP_PX = 720
        private const val ADDRESS_CHROME_HEIGHT_FRACTION = 0.24f
        private const val MAX_BROWSER_ADDRESS_LENGTH = 512
        private const val MODEL_INPUT_DEBOUNCE_MS = 350L
        private val ADDRESS_SETTLE_DELAYS_MS = longArrayOf(220L, 850L, 1_500L)
        private const val DOMAIN_SCAN_DEBOUNCE_MS = 800L
        private const val REPEAT_INFERENCE_GUARD_MS = 1_500L
        private const val TRIGGER_COOLDOWN_MS = 5_000L
        private const val BLOCK_MODE_FOREGROUND_SETTLE_MS = 180L
        private const val BLOCKLIST_RETRY_DELAY_MS = 15_000L
        private const val BLOCKLIST_LOAD_MAX_RETRIES = 3
        private const val TAG = "RuptrAccessibility"
    }
}
