# Reader themes and settings

The reader dock provides live-updating Reading Theme and Reader Settings sheets for surface colors, typography, line height, and tap-zone behavior.

## Sub-features

- `reader-theme-switch` switches between Light, Sepia, Grey, Dark, and Pitch black themes immediately.
- `reader-settings-adjust` adjusts font scale, line height, and tap-zone inversion (`tapZoneInvertSwitch`).

## How to get to it (user POV)

- Open any book in the reader, tap the center to reveal chrome, then tap `More` (`content-desc="More"`) and choose `Reading theme` (`readerMenuTheme`) or `Reading settings` (`readerMenuSettings`, or the direct `Reading settings` top-bar icon).

## Driving it with adb

Preconditions:

- A book is open in the reader and chrome is visible.

- **Open Theme sheet.** Tap `content-desc="More"`, then tap `resource-id="readerMenuTheme"`. The Reading Theme sheet opens with preset theme cards (`Light`, `Sepia`, `Grey`, `Dark`, `Pitch black`) and `New custom theme`.
- **Switch theme.** Tap `Sepia` or `Dark`. The active checkmark moves and the underlying WebView re-renders in the new theme. Dismiss with `KEYCODE_BACK`.
- **Open Settings sheet.** Re-toggle chrome if auto-hidden and tap `content-desc="Reading settings"` (or `More` -> `resource-id="readerMenuSettings"`). The Reader Settings sheet opens.
- **Toggle tap-zone invert.** Scroll if needed on compact screens and tap `resource-id="tapZoneInvertSwitch"`. Its checked state toggles.
- **Proof.** Capture `$EVIDENCE_DIR/reader-theme-sheet.png`, `$EVIDENCE_DIR/reader-theme-applied.png`, and `$EVIDENCE_DIR/reader-settings-sheet.png`.

## Gotchas

- If chrome auto-hides before tapping `readerMenuTheme` or `readerMenuSettings`, tap screen center (`0.5 * width, 0.5 * height`) again before reading bounds.
- `Pitch black` may require scrolling inside the Theme sheet on compact screens.
