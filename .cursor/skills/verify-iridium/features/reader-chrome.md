# Reader and chrome

Opening a book launches the Readium WebView reader, supports page turns and toggling the reader chrome (top bar and scrubber island), and persists reading progress back to Library.

## Sub-features

- `reader-open` opens a book card into the reader without blanking or crashing.
- `reader-page-turn` advances/retreats pages via tap zones or swipes.
- `reader-chrome-toggle` shows/hides the top bar, scrubber island, and bottom dock on center tap.
- `reader-resume-persistence` returns to Library and surfaces `ResumeButton` with saved progress.

## How to get to it (user POV)

- Tap any book card (`resource-id="libraryCard:<bookId>"`) in Library.
- Tap the floating `Resume` button (`content-desc="Resume <title>"` / `mainNavResume`) when available.

## Driving it with adb

Preconditions:

- Library has at least one readable EPUB (`libraryCard:*` present in `uiautomator dump`).

- **Open book.** Tap the center of a `libraryCard:*` node. The reader opens and renders chapter content (`readerPageReady` present, no `FATAL EXCEPTION` in logcat).
- **Page turn.** Tap the right third of the screen (`x = 0.85 * width, y = 0.5 * height`). Verify page progression when chrome is toggled.
- **Chrome toggle.** Tap the center of the screen (`x = 0.5 * width, y = 0.5 * height`). Top bar (`ReaderTopBar` + `More` overflow menu containing `readerMenuToc`, `readerMenuTheme`, `readerMenuSettings`) and scrubber island (`chromeScrubberIsland`) appear.
- **Return & Resume.** Press Back once (`adb shell input keyevent KEYCODE_BACK`, or tap top-bar back). Library returns and `ResumeButton` (`content-desc="Resume <title>"`) becomes visible.
- **Proof.** Capture `$EVIDENCE_DIR/reader-page.png`, `$EVIDENCE_DIR/reader-chrome.png`, `$EVIDENCE_DIR/library-resume.png`, and `logcat.txt`.

## Gotchas

- Reader chrome auto-hides after ~3 seconds of inactivity; dump/tap top-bar buttons promptly after toggling chrome, or re-tap center if it auto-hid.
- `KEYCODE_BACK` pops the reader in a single press even when chrome is open.
- Tapping near `x = 0.33 * width` sits on the PREV/MENU tap-zone boundary and may turn a page instead of toggling chrome; use `0.5 * width`.
