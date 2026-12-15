---
name: verify-iridium
description: "Verify the Iridium Android EPUB reader app (com.iridium.reader.foss) on an Android emulator or device using adb and android CLI: build, install, drive Onboarding, Library, Search, Reader, and Settings, and capture screenshots, uiautomator XML, and logcat proof."
disable-model-invocation: true
---

# Verify Iridium

Scripted end-to-end verification of the **Iridium** Android app (`com.iridium.reader.foss` for `fossDebug`, `com.iridium.reader` for `playDebug`).

## Environment

- **JDK & SDK:** `JAVA_HOME=/opt/homebrew/opt/openjdk@17`, `ANDROID_HOME=$HOME/Library/Android/sdk` (`java` is not on default `PATH`).
- **Package ID:** `com.iridium.reader.foss` (`fossDebug` requires no Play Services and is the default verification variant).
- **Seed EPUB:** `pg64317-images-3.epub` in the repository root.
- **Isolation:** Android runs one instance per `applicationId` on a given device/emulator. Before driving, check `adb devices -l` and refuse to run if no target is attached or if an unrelated user session is active without `IRIDIUM_VERIFY_SERIAL` / explicit confirmation.

## Launch

1. **Build the APK** (from the repo root):
   ```bash
   JAVA_HOME=/opt/homebrew/opt/openjdk@17 ANDROID_HOME=$HOME/Library/Android/sdk \
     ./gradlew :app:assembleFossDebug --console=plain -q
   ```
   Artifact: `app/build/outputs/apk/foss/debug/app-foss-debug.apk`.

2. **Prepare evidence directory & clear logcat**:
   ```bash
   RUN_ID="$(date +%Y%m%d-%H%M%S)"
   EVIDENCE_DIR="/tmp/iridium-verify-$RUN_ID"
   mkdir -p "$EVIDENCE_DIR"
   adb logcat -c
   ```

3. **Install from a clean state & launch**:
   ```bash
   adb install -r app/build/outputs/apk/foss/debug/app-foss-debug.apk
   adb shell pm clear com.iridium.reader.foss
   adb shell am start -W -n com.iridium.reader.foss/com.iridium.app.MainActivity
   ```
   **Ready check:** `am start -W` prints `Status: ok` and `Complete`, and `adb exec-out uiautomator dump /dev/tty` contains `package="com.iridium.reader.foss"` with either `onboarding_welcome` (fresh install) or `mainNavLibrary` (returning user).

## Doctor

Run this read-only check before driving or whenever anything looks off:

```bash
adb devices -l
adb shell pidof com.iridium.reader.foss
adb shell dumpsys package com.iridium.reader.foss | grep -E "versionCode|versionName"
adb logcat -d -s AndroidRuntime:E
```

Healthy output:
- Exactly one target device/emulator in `device` state (or `ANDROID_SERIAL` set).
- `pidof` returns a non-empty PID.
- `versionName` matches `0.1.<commitCount>` from the current checkout.
- `AndroidRuntime:E` has zero `FATAL EXCEPTION` entries.

## Drive

Prefer stable Compose `testTag`s (`resource-id` in `uiautomator dump`), `content-desc`, and visible text labels over hardcoded screen coordinates:

1. **Dump hierarchy & parse bounds** (never guess coordinates):
   ```bash
   adb shell uiautomator dump /sdcard/iridium-ui.xml >/dev/null
   adb pull /sdcard/iridium-ui.xml "$EVIDENCE_DIR/ui.xml" >/dev/null
   ```
   (Avoid `/dev/tty` directly when parsing with XML tools, as `uiautomator` appends a trailing status line.)
   Locate the node by `resource-id` (e.g. `mainNavLibrary`, `mainNavSettings`, `librarySearchField`, `readerMenuTheme`) or `text` / `content-desc`, compute the center `(x, y)` of its `bounds="[x1,y1][x2,y2]"`, and tap with:
   ```bash
   adb shell input tap <x> <y>
   ```
   Or use `android input` / `android layout` when driving via the `android` CLI.

2. **Seed a book via deep link** (when no SAF folder is linked):
   Push `pg64317-images-3.epub` to `/sdcard/Download/pg64317.epub` and open it via a `content://` `ACTION_VIEW` intent (e.g., from a file manager or `MediaStore` content URI), or link a folder via Onboarding / Settings. Note: `ImportDeepLinkHandler` rejects `file://` URIs by design (`uri.scheme != "content"`).

## Evidence

Capture **both** the action/before state and the resulting state, plus logs:

- **Screenshots:** `adb exec-out screencap -p > "$EVIDENCE_DIR/<step>.png"`
- **UI hierarchy:** `adb exec-out uiautomator dump /dev/tty > "$EVIDENCE_DIR/<step>.xml"`
- **Crash/error log:** `adb logcat -d -v time > "$EVIDENCE_DIR/logcat.txt"` (assert zero `FATAL EXCEPTION` for `com.iridium.reader.foss`)

Proof standards:
- Drive real user paths (UI taps, intents, gestures); never call test-only endpoints or mutate DataStore/Room files directly.
- Verify persistence across navigation or cold restart where applicable (e.g. `ResumeButton` appearing after reading and returning to Library).
- Record the feature ID and entry point alongside each artifact in `$EVIDENCE_DIR`.

## Cleanup

Stop only the app process started for verification; **never** delete `$EVIDENCE_DIR` or kill unrelated user emulators/processes:

```bash
adb shell am force-stop com.iridium.reader.foss
# Optional if resetting device state after a run:
# adb shell pm clear com.iridium.reader.foss
```

Confirm `$EVIDENCE_DIR` still contains your `.png`, `.xml`, and `logcat.txt` proof files after cleanup.
