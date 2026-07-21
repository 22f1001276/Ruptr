package com.ruptr.app.services

/**
 * Coalesces duplicate barrier posts only while a barrier for that package is pending.
 *
 * It intentionally does not use a time-based post-launch cooldown: a user can leave the barrier
 * and return to the same unapproved app immediately, and that re-entry must be blocked again.
 */
internal class BlockModeBarrierGate {
    private val pendingPackages = mutableSetOf<String>()

    @Synchronized
    fun shouldSchedule(packageName: String): Boolean = pendingPackages.add(packageName)

    @Synchronized
    fun complete(packageName: String) {
        pendingPackages.remove(packageName)
    }
}
