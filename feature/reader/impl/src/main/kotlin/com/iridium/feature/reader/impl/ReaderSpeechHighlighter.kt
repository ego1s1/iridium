package com.iridium.feature.reader.impl

/**
 * Word-highlight plumbing for read-aloud narration.
 *
 * [wrapScript] splits the page text into per-word spans (`span.tts-w` with a
 * document-order `data-w` index), [setWordScript] moves the `.on` highlight
 * to the word currently spoken, and [clearScript] restores the original text
 * nodes. Pure string generation like [ReaderThemeOverride]: the only values
 * embedded in a script are the fixed CSS and an Int word index, so nothing
 * needs escaping.
 *
 * The `.on` rule repeats the class 16 times in its selector: the forced
 * page theme colors every element with a 15-class `!important` selector, so
 * only a more specific `!important` rule can win the highlight colors back.
 * `border-radius` plus `box-decoration-break: clone` renders the rounded
 * accent on inline spans (including across line breaks) in WebView.
 */
internal object ReaderSpeechHighlighter {

    private const val STYLE_ID = "iridiumTtsStyle"
    private const val WRAP_GUARD = "__iridiumTtsWrapped"
    private const val CURRENT_VAR = "__iridiumTtsCurrent"

    private val onSelector: String = buildString {
        repeat(16) { append(".tts-w") }
        append(".on")
    }

    private val css: String =
        ".tts-w{transition:background-color .18s ease,color .18s ease;" +
            "border-radius:.3em;-webkit-box-decoration-break:clone;box-decoration-break:clone;}" +
            "$onSelector{background-color:#f2b63d !important;color:#231a05 !important;}"

    /**
     * Wraps every word token in the page body in a `.tts-w` span numbered in
     * document order, preserving whitespace as plain text. Idempotent per
     * document via a guard flag; a fresh document (page turn) has no flag.
     */
    fun wrapScript(): String = """
        (function() {
          if (document.$WRAP_GUARD) return;
          document.$WRAP_GUARD = true;
          var style = document.getElementById('$STYLE_ID');
          if (!style) {
            style = document.createElement('style');
            style.id = '$STYLE_ID';
            (document.head || document.documentElement).appendChild(style);
          }
          style.textContent = '$css';
          var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
            acceptNode: function(node) {
              var parent = node.parentElement;
              if (!parent) return NodeFilter.FILTER_REJECT;
              var tag = parent.tagName;
              if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'TEXTAREA') {
                return NodeFilter.FILTER_REJECT;
              }
              if (parent.closest && parent.closest('.tts-w')) {
                return NodeFilter.FILTER_REJECT;
              }
              return NodeFilter.FILTER_ACCEPT;
            }
          });
          var nodes = [];
          var node = walker.nextNode();
          while (node) { nodes.push(node); node = walker.nextNode(); }
          var index = 0;
          nodes.forEach(function(textNode) {
            var text = textNode.nodeValue;
            if (!text || !textNode.parentNode) return;
            var fragment = document.createDocumentFragment();
            var tokens = text.match(/\s+|\S+/g) || [];
            tokens.forEach(function(token) {
              if (/^\s+$/.test(token)) {
                fragment.appendChild(document.createTextNode(token));
              } else {
                var span = document.createElement('span');
                span.className = 'tts-w';
                span.setAttribute('data-w', index);
                index += 1;
                span.appendChild(document.createTextNode(token));
                fragment.appendChild(span);
              }
            });
            textNode.parentNode.replaceChild(fragment, textNode);
          });
          window.$CURRENT_VAR = null;
        })();
    """.trimIndent()

    /**
     * Moves the highlight to the word with `data-w` [index] and smooth-scrolls
     * it into view only when it sits outside the viewport.
     */
    fun setWordScript(index: Int): String = """
        (function() {
          var previous = window.$CURRENT_VAR;
          if (previous) previous.classList.remove('on');
          var el = document.querySelector('span.tts-w[data-w="$index"]');
          window.$CURRENT_VAR = el;
          if (!el) return;
          el.classList.add('on');
          var rect = el.getBoundingClientRect();
          if (rect.bottom < 0 || rect.top > window.innerHeight ||
              rect.left < 0 || rect.right > window.innerWidth) {
            el.scrollIntoView({block: 'center', behavior: 'smooth'});
          }
        })();
    """.trimIndent()

    /** Unwraps every `.tts-w` span back to text, normalizes, drops the style. */
    fun clearScript(): String = """
        (function() {
          var previous = window.$CURRENT_VAR;
          if (previous) previous.classList.remove('on');
          window.$CURRENT_VAR = null;
          var parents = [];
          document.querySelectorAll('span.tts-w').forEach(function(span) {
            var parent = span.parentNode;
            if (!parent) return;
            if (parents.indexOf(parent) < 0) parents.push(parent);
            while (span.firstChild) parent.insertBefore(span.firstChild, span);
            parent.removeChild(span);
          });
          parents.forEach(function(parent) { parent.normalize(); });
          var style = document.getElementById('$STYLE_ID');
          if (style) style.remove();
          document.$WRAP_GUARD = false;
        })();
    """.trimIndent()
}
