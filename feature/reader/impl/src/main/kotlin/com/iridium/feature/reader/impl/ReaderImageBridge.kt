package com.iridium.feature.reader.impl

import android.webkit.JavascriptInterface

/**
 * Image-showcase plumbing for the reader (tap-to-view).
 *
 * This detects taps on `<img>` not inside a link and calls `openImage`
 * into native. We replicate that with a tiny injected script that binds image
 * taps to the registered `IridiumReader` JS interface. Pure string + testable;
 * the on-device visual flow is verified separately.
 */
object ReaderImageBridge {

    /**
     * JS that wiretap every `<img>` not wrapped in a link and reports the tap
     * to `window.IridiumReader.onImageTap(src)`. Idempotent per element via a
     * data-attribute so re-running on a new resource never double-binds.
     */
    fun imageTapScript(): String = """
        (function() {
          var mark = '__iridiumImageDelegated';
          if (document[mark]) return;
          document[mark] = true;
          document.addEventListener('click', function(e) {
            var t = e.target;
            var img = (t && t.tagName === 'IMG') ? t : (t && t.closest ? t.closest('img') : null);
            if (!img) return;
            var a = img.closest ? img.closest('a[href]') : null;
            if (a) return;
            e.preventDefault();
            e.stopPropagation();
            var s = img.currentSrc || img.src || '';
            if (window.IridiumReader && window.IridiumReader.onImageTap) {
              window.IridiumReader.onImageTap(s);
            }
          }, false);
        })();
    """.trimIndent()
}

/**
 * Native side of the image bridge: pushed by the injected script's
 * `window.IridiumReader.onImageTap(src)` calls and handed to the reader store.
 */
internal class IridiumReaderJsInterface(
    private val onImageTap: (String) -> Unit,
) {
    @JavascriptInterface
    fun onImageTap(src: String?) {
        if (!src.isNullOrBlank()) onImageTap(src)
    }
}
