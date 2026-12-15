# Library and search

Library displays imported and linked EPUBs, supports title/author filtering, full-text in-book chapter search, quick filter chips, and sort/display options.

## Sub-features

- `library-browse` renders the book grid/list and bottom floating `MainNavigator`.
- `library-title-search` filters visible books by title.
- `library-fts-search` displays `In books (N)` chapter hits for matching body text.
- `library-search-clear` clears the search query and restores the full library.
- `library-sort-filter` opens the sort/filter sheet and updates display/order.

## How to get to it (user POV)

- Complete or skip Onboarding to land on the `Library` tab (`mainNavLibrary`).
- Tap `Library` in the bottom `MainNavigator` from any other main tab.

## Driving it with adb

Preconditions:

- `com.iridium.reader.foss` is on the Library tab (`mainNavLibrary` selected).
- At least one EPUB (e.g. `pg64317-images-3.epub`) is imported and indexed.

- **Search entry.** Locate `resource-id="libraryChromeSearchField"` in `uiautomator dump` and tap its center, then type a title keyword via `adb shell input text "<keyword>"`. The grid filters to matching books (and `libraryContentHitsHeader` shows `In book (1)` / `In books (N)` for body matches).
- **Clear search.** Tap `resource-id="libraryChromeSearchClear"`. The query clears and all books return.
- **Sort/Filter sheet.** Tap `content-desc="Sort and filter"` in the top bar. The sort/filter modal sheet opens with quick filters, sort, and column options.
- **Quick filters.** Inside the sort/filter sheet, tap a quick-filter chip by text (`All`, `In progress`, `Unread`, `Finished`, `Favorites`). Books filter accordingly.
- **Proof.** Capture `$EVIDENCE_DIR/library-loaded.png`, `$EVIDENCE_DIR/library-search.png`, and `.xml` dumps.

## Gotchas

- `MainScreen` switches from the bottom `MainNavigator` to `NavigationRail` on `>= 600dp` widths; match the `Library` tab by text/content-desc `"Library"` rather than `mainNavLibrary`.
- `LibrarySortFilterSheet` is a modal bottom sheet without `testTagsAsResourceId = true`; match quick-filter chips by their visible text.
- FTS indexing (`In books (N)`) runs asynchronously after book import; if `In books` is absent immediately after import, wait a moment and re-dump `uiautomator`.
