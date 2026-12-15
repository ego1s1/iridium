# Iridium verification map

This directory is the maintained source for verifying the user-facing behavior of Iridium (`com.iridium.reader.foss`). Read this index before driving the app, then follow the matching feature file.

## Baseline preconditions

- Build and install `fossDebug` (`com.iridium.reader.foss`) with `JAVA_HOME=/opt/homebrew/opt/openjdk@17` and `ANDROID_HOME=$HOME/Library/Android/sdk`.
- Attach one Android emulator or physical device (`adb devices -l` shows `device`).
- Run the Doctor checks in `../SKILL.md` and confirm `pidof com.iridium.reader.foss` is non-empty and `AndroidRuntime:E` is clean.
- Set `EVIDENCE_DIR=/tmp/iridium-verify-$RUN_ID` and keep all proof artifacts there across cleanup.
- For Library/Reader/Theme features, complete or skip Onboarding and have at least one EPUB imported (e.g. `pg64317-images-3.epub`).

## Driving conventions

- Start every recipe from the baseline state unless its preconditions say otherwise.
- Resolve tap coordinates from `adb exec-out uiautomator dump /dev/tty` using `resource-id` (`testTag`), `content-desc`, or `text` — never hardcode device-specific pixel coordinates.
- Capture `screencap` + `uiautomator dump` before/during the action and on the resulting state, plus `adb logcat -d` for crash verification.
- Never weaken a journey if a precondition (such as SAF folder linking) cannot be scripted; report the unmet precondition in `Gotchas`.

## Proof and skip reporting

- UI proof includes a `screencap` PNG and `uiautomator` XML dump showing the app package and resulting state.
- Crash proof includes `adb logcat -d -s AndroidRuntime:E` with zero `FATAL EXCEPTION`s.
- Record the feature ID and entry point used with every artifact.
- Do not report a skipped entry point as verified through another path.

## Features

- [Onboarding](./onboarding.md) covers welcome, storage access, appearance, reader setup, and skip/finish into Library.
- [Library and search](./library-search.md) covers book cards, title filtering, FTS in-book search, quick filters, and sort/filter sheet.
- [Reader and chrome](./reader-chrome.md) covers opening a book, page turns, chrome toggle, scrubber island, and returning with `ResumeButton`.
- [Reader themes and settings](./reader-themes-settings.md) covers the reading theme sheet and typography/layout settings sheet.
