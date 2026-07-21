package com.ruptr.app.services

/**
 * Tracks the selected browser that most recently owned the foreground window.
 *
 * Accessibility events can arrive after a user has already pressed Home. The service keeps this
 * tiny gate separate from matching so delayed model work can prove that its originating browser
 * is still the active one before it opens an intervention.
 */
internal class BrowserForegroundGate {
    private var activePackage: String? = null

    /** Returns true when work for a different selected browser should be discarded. */
    @Synchronized
    fun enter(packageName: String): Boolean {
        val changed = activePackage != null && activePackage != packageName
        activePackage = packageName
        return changed
    }

    /** Returns true if a selected browser was previously active. */
    @Synchronized
    fun leave(): Boolean {
        val wasActive = activePackage != null
        activePackage = null
        return wasActive
    }

    @Synchronized
    fun matches(packageName: String): Boolean = activePackage == packageName
}
