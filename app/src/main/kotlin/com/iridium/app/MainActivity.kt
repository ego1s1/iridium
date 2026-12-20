package com.iridium.app

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.iridium.feature.reader.api.ReaderKeyInterceptor
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    /**
     * Lazy on purpose: resolving this builds the whole library data graph
     * (Room, the DAOs, the EPUB engine) and injection happens before
     * `onCreate`, on the main thread, on every cold start - even for a
     * launcher intent with nothing to import.
     */
    @Inject
    lateinit var importHandler: Lazy<ImportDeepLinkHandler>

    @Inject
    lateinit var deepLinkNavigator: DeepLinkNavigator

    @Inject
    lateinit var keyInterceptor: ReaderKeyInterceptor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            IridiumApp()
        }
        // Recreation (theme, locale, multi-window) re-delivers the same
        // intent: only handle a fresh launch here, onNewIntent covers the rest.
        if (savedInstanceState == null) handleDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private var lastHandledDeepLink: String? = null

    /** Imports a shared/opened EPUB, then opens it in the reader. */
    private fun handleDeepLink(intent: Intent?) {
        // Ignore stale intents re-delivered from Recents or after an in-place
        // app update kills the process and restores the original task intent.
        if (intent == null || (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return
        }
        lifecycleScope.launch {
            // Resolve the handler only for an intent that is actually ours;
            // the check itself allocates nothing and touches no storage.
            val handler = importHandler.get()
            val request = handler.parseIntent(intent) ?: return@launch
            val key = request.uri.toString()
            // A redelivered intent (recreation, task restore) must never
            // import twice.
            if (key == lastHandledDeepLink) return@launch
            lastHandledDeepLink = key
            // Clear the consumed deep link from the task intent immediately so
            // a process kill / app update cannot re-import the same file.
            setIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
            val bookId = handler.handle(intent) ?: return@launch
            deepLinkNavigator.openBook(bookId)
        }
    }

    /**
     * Reader-owned keys (volume paging) are consumed before the system sees
     * them, so a handled press never also moves the system volume.
     */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyInterceptor.consume(event)) return true
        return super.dispatchKeyEvent(event)
    }
}
