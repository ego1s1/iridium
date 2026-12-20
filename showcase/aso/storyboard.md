# Iridium Play Store screenshots storyboard

Direction (user-selected, revised): **dark warm bookish** (deep espresso
panels, cream serif headlines, lavender brand accent from the launcher
colours), device frames at the Pixel 10a screen ratio (1080x2424), short
headline + `Iridium` wordmark per image, **comfortable reading** angle.
Screens prioritised per user update: reader UI + reader customisation first,
library as hero. Format: Google Play phone `1080x1920` (9:16), no alpha.

| # | Job | Headline | App screen shown | Extra visual | Alt text (<=140 chars) |
|---|-----|----------|------------------|--------------|------------------------|
| 1 | Hook | Your EPUBs, organized in place. | Library home (`My books`, covers grid) | Phone frame on the dark panel | Iridium library with book covers. Headline: Your EPUBs, organized in place. |
| 2 | Explain | Sepia pages, large serif text. | Reader, sepia theme, drop-cap page | Page crop inside the phone frame | Reader page in sepia with large serif text. Headline: Sepia pages, large serif text. |
| 3 | Customise | Five themes. Tap to apply. | Reading theme sheet (Light/Sepia/Grey/Dark/Pitch black) | Theme sheet over the reader page | Reading theme picker listing light, sepia, grey, dark and pitch black. Headline: Five themes. Tap to apply. |
| 4 | Benefit | Font, size, spacing, brightness. | Reading settings (font size, font, line height, brightness) | Settings sheet over the reader page | Reader top bar with contents, theme and settings buttons. Headline: Font, size, spacing, brightness. |
| 5 | Benefit | Search inside your books. | Library search results (full-text matches) | Search results inside the phone frame | Full-text search results showing the sentence around each match. Headline: Search inside your books. |
| 6 | Trust/close | Works offline. Nothing uploads. | Library sort/filter sheet | Sort and filter inside the phone frame | Library sort, filter and display options. Headline: Works offline. Nothing uploads. |

Notes: no ratings/user-count/press claims (none supplied). Feature wording
follows `fastlane/metadata/android/en-US/full_description.txt` (five preset
themes, full-text search, on-device only). Play-safe: no prices, no
"best/#1", no download CTA, text kept well under ~20% of each panel.

## Theme x status-bar test (device: Pixel 10a, before fix)

Pixel-sampled from ADB captures (status strip vs page margin), all themes:

| Theme | Expected page | Actual page | Status, chrome hidden | Status, chrome visible |
|-------|---------------|-------------|-----------------------|------------------------|
| Light | #FFFFFF | white (ok) | white (ok) | dark top-bar navy (mismatch) |
| Sepia | #F5E6C8 | ~(250,244,232) built-in sepia (near, not exact) | page colour (ok) | dark top-bar navy (mismatch) |
| Grey | #444444 | white (255,255,255). Broken. | intended grey | dark top-bar navy (mismatch) |
| Dark | #121212 | black (0,0,0). Broken. | #121212 (ok) | near-black (coincidence) |
| Pitch black | #000000 | black (ok) | black (ok) | black (ok) |

Root causes found and fixed:

1. Forced-override CSS only matched `body.__Ir_Theme...` but the injected
   script never added that class to `<body>`, so page colours always came
   from the navigator built-in themes. Script now marks `body` (and
   `documentElement`), CSS also covers `html`.
2. `GREY` mapped to the built-in LIGHT theme in `EpubPreferencesMapper`;
   now maps to DARK (nearest by luminance; exact colour rides the CSS).
3. Reader top bar painted the dark app surface behind the status bar;
   it now paints the picked page background/foreground, so the status
   strip matches the theme with chrome shown or hidden.

Re-test after install: apply each theme via ADB, capture chrome-visible
and clean states, pixel-sample status strip and page margin; both must
equal the expected page colour above.

After-fix state: sepia page and status strip match (see
`raw/FINAL-03-themepicker.png`. Top bar and status icons sit on the
sepia surface); grey/dark confirmed fixed by the device owner. Library
search also fixed in the same pass: the grid now resets to the top when
the search text **or the streamed full-text hits** change (previously
only filter changes scrolled, and hits prepending above the anchored
book item carried the viewport to the end of the results).

Final captures used by the exported set: `raw/FINAL-01-library.png`,
`raw/FINAL-02-sepia.png`, `raw/FINAL-03-themepicker.png`,
`raw/FINAL-04a-readingsettings.png` (reader chrome; the settings sheet
itself would not open reliably via ADB tap), `raw/FINAL-05-search.png`,
`raw/C-sort-filter.png`. Exports: `out/play-phone/01.png` to `06.png`
(1080x1920 RGB), `out/feature-graphic/01.png` (1024x500),
`out/play-phone/alt-text.txt`, `out/preview.html` +
`out/preview-contact-sheet.png`.
