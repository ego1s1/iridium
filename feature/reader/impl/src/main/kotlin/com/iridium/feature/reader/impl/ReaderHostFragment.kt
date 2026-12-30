package com.iridium.feature.reader.impl

import android.os.Bundle
import android.view.ActionMode
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import androidx.lifecycle.lifecycleScope
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.readium.r2.navigator.HyperlinkNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.KeyEvent
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.data.ReadError

/**
 * Fragment host for the Readium [EpubNavigatorFragment], embedded in Compose
 * via a FragmentContainerView. Owns the fragment lifecycle; the publication
 * and factory come from the [ReaderSessionStore] published by the ViewModel.
 *
 * Uses [EntryPointAccessors] instead of @AndroidEntryPoint: Hilt's processor
 * doesn't support entry points in library modules under our KSP setup.
 */
class ReaderHostFragment : Fragment(), EpubNavigatorFragment.Listener {

    private lateinit var store: ReaderSessionStore

    private var navigator: EpubNavigatorFragment? = null
    private var locatorJob: Job? = null

    /**
     * True when this instance was restored by FragmentManager with no live
     * session (process death). The ViewModel reopens the book asynchronously,
     * so the fragment waits for that publish and swaps in a real navigator
     * instead of declaring the session lost on sight.
     */
    private var awaitingSessionRestore = false

    override fun onCreate(savedInstanceState: Bundle?) {
        store = EntryPointAccessors.fromApplication(
            requireContext().applicationContext,
            ReaderSessionEntryPoint::class.java,
        ).sessionStore()
        val factory = store.navigatorFactory
        if (factory == null) {
            // No factory: usually process death wiped the in-memory session
            // and FragmentManager restored this fragment before the ViewModel
            // began reopening. Park on a dummy factory and let
            // recoverRestoredSession swap in the real navigator once the
            // reopen publishes; only a wait that never sees an open (or sees
            // one end unpublished) is reported as a lost session.
            childFragmentManager.fragmentFactory = EpubNavigatorFragment.createDummyFactory()
            awaitingSessionRestore = true
            super.onCreate(savedInstanceState)
            return
        }
        childFragmentManager.fragmentFactory = navigatorFragmentFactory(factory)
        super.onCreate(savedInstanceState)
    }

    private fun navigatorFragmentFactory(factory: EpubNavigatorFactory) =
        factory.createFragmentFactory(
            initialLocator = store.initialLocator,
            initialPreferences = store.initialPreferences ?: EpubPreferences(),
            listener = this,
            // The only honest "the page is on screen" signal: currentLocator is
            // seeded at construction, so it fires before anything is painted.
            paginationListener = object : EpubNavigatorFragment.PaginationListener {
                override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
                    // Page numbers use the fixed publication position table
                    // driven by currentLocator, not per-chapter rendered counts.
                }

                override fun onPageLoaded() {
                    store.tryEmit(ReaderSessionEvent.PageLoaded)
                }
            },
            configuration = EpubNavigatorFragment.Configuration(
                selectionActionModeCallback = selectionActionModeCallback,
                shouldApplyInsetsPadding = false,
            ).also { cfg ->
                cfg.registerJavascriptInterface("IridiumReader") { _ ->
                    IridiumReaderJsInterface { src -> store.showImage(src) }
                }
            },
        )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val root = FrameLayout(requireContext()).apply {
            id = R.id.reader_navigator_container
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        if (savedInstanceState == null && store.navigatorFactory != null) {
            childFragmentManager.commitNow {
                add(root.id, EpubNavigatorFragment::class.java, null, NAVIGATOR_TAG)
            }
        }
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (awaitingSessionRestore) {
            viewLifecycleOwner.lifecycleScope.launch { recoverRestoredSession(view) }
            return
        }
        attachNavigator()
    }

    /**
     * Replaces the dummy navigator FragmentManager restored after process
     * death with a fresh one built from the reopened session, at the saved
     * locator. The host refuses to re-add itself when a restored fragment is
     * found, so this fragment must heal its own child or the reader would
     * park on the dummy forever.
     */
    private suspend fun recoverRestoredSession(root: View) {
        val recovered = store.awaitRestoredSession(RESTORE_GRACE_MS)
        if (!isAdded) return
        val factory = store.navigatorFactory
        if (!recovered || factory == null) {
            store.emit(ReaderSessionEvent.SessionLost)
            return
        }
        awaitingSessionRestore = false
        childFragmentManager.fragmentFactory = navigatorFragmentFactory(factory)
        val existing = childFragmentManager.findFragmentByTag(NAVIGATOR_TAG)
        childFragmentManager.beginTransaction().apply {
            existing?.let { remove(it) }
            add(root.id, EpubNavigatorFragment::class.java, null, NAVIGATOR_TAG)
        }.commitAllowingStateLoss()
        childFragmentManager.executePendingTransactions()
        attachNavigator()
    }

    private fun attachNavigator() {
        val nav = childFragmentManager.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment
            ?: return
        if (navigator === nav) return
        navigator?.removeInputListener(chromeTapListener)
        navigator = nav
        store.navigator = nav
        nav.addInputListener(chromeTapListener)
        viewLifecycleOwner.lifecycleScope.launch {
            store.emit(ReaderSessionEvent.NavigatorAttached)
        }
        locatorJob?.cancel()
        locatorJob = viewLifecycleOwner.lifecycleScope.launch {
            nav.currentLocator.collect { store.onLocator(it) }
        }
    }

    override fun onDestroyView() {
        selectionMode?.finish()
        selectionMode = null
        locatorJob?.cancel()
        locatorJob = null
        navigator?.let {
            it.removeInputListener(chromeTapListener)
        }
        if (store.navigator === navigator) store.navigator = null
        navigator = null
        super.onDestroyView()
    }

    // EpubNavigatorFragment.Listener (via Navigator/Hyperlink contracts).

    override fun onResourceLoadFailed(href: Url, error: ReadError) {
        store.tryEmit(ReaderSessionEvent.ResourceFailed)
    }

    override fun onJumpToLocator(locator: Locator) {
        // TOC-internal jumps are handled by the navigator itself.
    }

    override fun shouldFollowInternalLink(link: Link, context: HyperlinkNavigator.LinkContext?): Boolean = true

    override fun onExternalLinkActivated(url: AbsoluteUrl) {
        store.tryEmit(ReaderSessionEvent.ExternalLink(url.toString()))
    }

    /** Content taps route through the tap-zone map; links keep working. */
    private val chromeTapListener = object : InputListener {
        override fun onTap(event: TapEvent): Boolean {
            // Snapshot before clearing: a tap that dismisses an active
            // selection is consumed by the dismiss and must not also turn
            // pages or toggle chrome.
            val dismissedPopup = store.clearSelection()
            val view = navigator?.view
            val width = view?.width ?: 0
            val height = view?.height ?: 0
            if (width > 0 && height > 0) {
                store.tryEmit(
                    ReaderSessionEvent.ContentTappedAt(
                        fractionX = event.point.x / width,
                        fractionY = event.point.y / height,
                        dismissedPopup = dismissedPopup,
                    ),
                )
            } else {
                store.tryEmit(ReaderSessionEvent.ContentTapped)
            }
            return false
        }

        override fun onDrag(event: DragEvent): Boolean = false
        override fun onKey(event: KeyEvent): Boolean = false
    }

    /**
     * The WebView's own selection bar, carrying Iridium's two actions.
     *
     * This replaces the old approach of publishing the selection and then
     * finishing the mode: finishing it tore down the selection handles while
     * the user was still dragging, and a modal popup then stole focus, so
     * extending a selection was impossible. Keeping the mode alive leaves the
     * gesture entirely to the platform, which owns handle dragging, positioning
     * and selection lifetime.
     *
     * Selecting text no longer opens the dictionary by itself; both actions are
     * explicit, and each reads the selection fresh when tapped.
     */
    private var selectionMode: ActionMode? = null
    private var lastSelectionTickMs: Long = 0L

    private val selectionActionModeCallback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            // Returning false aborts the nascent selection.
            selectionMode = mode
            lastSelectionTickMs = android.os.SystemClock.uptimeMillis()
            store.tryEmit(ReaderSessionEvent.SelectionStarted)
            menu?.clear()
            menu?.add(Menu.NONE, ACTION_DICTIONARY, 0, R.string.reader_selection_dictionary)
            menu?.add(Menu.NONE, ACTION_WEB_SEARCH, 1, R.string.reader_selection_web_search)
            viewLifecycleOwner.lifecycleScope.launch {
                kotlinx.coroutines.delay(SELECTION_PUBLISH_DELAY_MS)
                fetchSelection()
            }
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastSelectionTickMs >= SELECTION_ADJUST_THROTTLE_MS) {
                lastSelectionTickMs = now
                store.tryEmit(ReaderSessionEvent.SelectionAdjusted)
            }
            return false
        }

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            val action = when (item?.itemId) {
                ACTION_DICTIONARY -> ReaderAction.LookupSelection
                ACTION_WEB_SEARCH -> ReaderAction.WebSearchSelection
                else -> return false
            }
            // Read at click time: one delayed read was captured mid-drag.
            viewLifecycleOwner.lifecycleScope.launch {
                fetchSelection(retry = false)
                viewModelAction(action)
                mode?.finish()
            }
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            if (selectionMode === mode) selectionMode = null
        }
    }

    /** Reads the navigator's current selection into the session store. */
    private suspend fun fetchSelection(retry: Boolean = true) {
        val nav = navigator ?: return
        val highlight = com.iridium.core.common.safeCatching { nav.currentSelection() }
            .getOrNull()
            ?.locator?.text?.highlight
        if (highlight.isNullOrBlank()) {
            // Selection may trail the mode start; one retry before giving up.
            if (retry) {
                kotlinx.coroutines.delay(300)
                fetchSelection(retry = false)
            }
        } else {
            store.onSelection(highlight)
        }
    }

    /** Routes an action back through the ViewModel that owns the reader. */
    private fun viewModelAction(action: ReaderAction) {
        store.tryEmit(ReaderSessionEvent.ActionRequested(action))
    }

    companion object {
        const val NAVIGATOR_TAG = "iridium_epub_navigator"

        /** Grace for the restored ViewModel to begin reopening before the session counts as lost. */
        const val RESTORE_GRACE_MS = 15_000L
        private const val ACTION_DICTIONARY = 1
        private const val ACTION_WEB_SEARCH = 2
        private const val SELECTION_PUBLISH_DELAY_MS = 250L
        private const val SELECTION_ADJUST_THROTTLE_MS = 60L

        fun newInstance() = ReaderHostFragment()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReaderSessionEntryPoint {
    fun sessionStore(): ReaderSessionStore
}
