package com.iridium.feature.reader.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Chrome + sheet visibility for the reader. Owns the visibility flows
 * and the auto-hide timer.
 */
internal class ReaderChromeController(private val scope: CoroutineScope) {

    // Exposed read-only: only this controller may change chrome state.
    private val _chromeVisible = MutableStateFlow(false)
    val chromeVisible: StateFlow<Boolean> = _chromeVisible.asStateFlow()
    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()
    private val _themeSheetOpen = MutableStateFlow(false)
    val themeSheetOpen: StateFlow<Boolean> = _themeSheetOpen.asStateFlow()
    private val _tocOpen = MutableStateFlow(false)
    val tocOpen: StateFlow<Boolean> = _tocOpen.asStateFlow()

    private var chromeJob: Job? = null

    fun anySheetOpen(): Boolean =
        _settingsOpen.value || _themeSheetOpen.value || _tocOpen.value

    fun openSettings() = openSheet(_settingsOpen, pinChrome = true)
    fun closeSettings() = closeSheet(_settingsOpen)

    fun openThemeSheet() = openSheet(_themeSheetOpen, pinChrome = true)
    fun closeThemeSheet() = closeSheet(_themeSheetOpen)

    fun openToc() = openSheet(_tocOpen, pinChrome = false)

    /** Opens a sheet and holds chrome; TOC only cancels auto-hide. */
    private fun openSheet(sheet: MutableStateFlow<Boolean>, pinChrome: Boolean) {
        sheet.value = true
        if (pinChrome) _chromeVisible.value = true
        chromeJob?.cancel()
    }

    /** Closes a sheet and resumes auto-hide. */
    private fun closeSheet(sheet: MutableStateFlow<Boolean>) {
        sheet.value = false
        scheduleHide()
    }

    fun toggle() {
        _chromeVisible.update { !it }
        if (_chromeVisible.value) scheduleHide() else chromeJob?.cancel()
    }

    fun closeToc() = closeSheet(_tocOpen)

    /** User page turns hide the chrome immediately. */
    fun hideForPageTurn() {
        _chromeVisible.value = false
        chromeJob?.cancel()
    }

    fun scheduleHide() {
        chromeJob?.cancel()
        chromeJob = scope.launch {
            delay(CHROME_AUTO_HIDE_MS)
            if (!anySheetOpen()) {
                _chromeVisible.value = false
            }
        }
    }

    /** Holds chrome open while the scrubber is dragged (cancels auto-hide). */
    fun pinForScrub() {
        chromeJob?.cancel()
        _chromeVisible.value = true
    }

    private companion object {
        const val CHROME_AUTO_HIDE_MS = 3000L
    }
}
