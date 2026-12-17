package com.iridium.feature.library.impl

import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-scoped gate ensuring the automatic post-launch folder check runs at
 * most once per app process, so configuration changes or returning from the
 * reader do not trigger redundant filesystem scans.
 */
@Singleton
class LaunchScanGate @Inject constructor() {
    private val checked = AtomicBoolean(false)

    /**
     * Atomically claims the single post-launch folder check.
     * Returns true on the first call for this process; false thereafter.
     */
    fun claim(): Boolean = checked.compareAndSet(false, true)
}
