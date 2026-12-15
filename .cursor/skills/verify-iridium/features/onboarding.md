# Onboarding

First-run 4-screen onboarding wizard (`Welcome`, `Access`, `Reading`, `Appearance`) guides a new user through welcome, storage folder access, reader defaults, and appearance before entering the Library.

## Sub-features

- `onboarding-welcome` displays the welcome hero and advances on CTA tap.
- `onboarding-skip` skips remaining steps and lands in Library.
- `onboarding-appearance` switches theme mode, color scheme, and AMOLED toggle.
- `onboarding-complete` finishes the wizard and persists completion across app restarts.

## How to get to it (user POV)

- Cold-launch `com.iridium.reader.foss` after `pm clear com.iridium.reader.foss`.

## Driving it with adb

Preconditions:

- Fresh install or cleared app data (`adb shell pm clear com.iridium.reader.foss`).
- App launched via `adb shell am start -W -n com.iridium.reader.foss/com.iridium.app.MainActivity`.

- **Welcome screen.** Dump UI XML and verify `text="Get started"` exists (`OnboardingScreen` does not expose `testTagsAsResourceId`). Tap `text="Get started"` center. The wizard advances to step 1 (Storage access).
- **Skip to Library.** Locate `text="Skip"` and tap it. The onboarding screen exits and Library (`content-desc="Library"` / `text="Library"`) appears.
- **Persistence across restart.** Force-stop (`adb shell am force-stop com.iridium.reader.foss`) and relaunch (`am start -W -n com.iridium.reader.foss/com.iridium.app.MainActivity`). Library opens directly without showing `"Get started"`.
- **Proof.** Capture `$EVIDENCE_DIR/onboarding-welcome.png`, `$EVIDENCE_DIR/onboarding-library.png`, and their corresponding `.xml` dumps.

## Gotchas

- The system SAF folder picker launched from `onboarding_access_grant` cannot be reliably scripted across OEM/API levels via `adb`; use `Skip` for automated runs and note SAF linking as manual if unscripted.
- On the welcome step, the CTA animates in after a short staggered delay (~135ms); wait for `onboardingGetStarted` to appear in `uiautomator dump`.
