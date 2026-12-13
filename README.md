# DexDroid

<img src="assets/dexdroid-icon.png" alt="Android diving into a monitor" width="80" />

A non-root Android external desktop with independent monitor rotation, phone
touchpad, touchscreen navigation and remembered app settings.

## Requirements

- Android 11+, a working external-video connection and a monitor.
- Running [Shizuku](https://shizuku.rikka.app/) with DexDroid authorized.
- Initially tested on Black Shark 4 / JoyUI with a 1920x1200 touchscreen monitor.
- The Kotlin release is primarily verified on Android15 emulator/Xiaomi14.
  Other OS versions need community testing; see [verification limits](docs/changes/kotlin-migration-findings.md).
- Android 17 remains [experimental](docs/TROUBLESHOOTING.md#android-17-experimental-support).

## Build and install

Download the APK from [GitHub Releases](https://github.com/PhiLong-Ho/DexDroid/releases),
or build it locally:

Open this folder in Android Studio, configure Android SDK 36, and use JDK 17+.
The project uses Kotlin and Gradle Kotlin DSL; see the [migration record](docs/changes/kotlin-migration.md).
Connect an ADB-authorized phone, then run:

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `.\gradlew.bat` instead of `./gradlew`. This installs a debug build.
Diagnostic test screens are included only in debug builds; official releases omit them.
Developers: start with [onboarding](docs/ONBOARDING.md); use
[CONTRIBUTING.md](CONTRIBUTING.md) for commands and [coding practice](docs/CODING_PRACTICE.md) for the daily loop.
Device tests and supervisor-wrapped host commands print an attach command for the
[local status viewer](docs/LOCAL_MONITORING.md).

## Quick guide

1. Connect the monitor, start Shizuku, then open DexDroid. Authorize it on first use;
   the desktop starts automatically when the monitor and Shizuku are ready.
2. Choose **Rotate** for landscape, portrait or either flipped orientation.
   **Apps** launches an app; hold an app for a one-time orientation.
   Launch progress appears in status and a noninteractive monitor notice; failure
   details explain how to try again. The saved shortcut also acknowledges startup.
3. Use the phone pad: move/tap to point/click, two fingers to scroll or pinch,
   three fingers right for Back. The pad header has **Scroll** left, **Touchpad + Info**
   centered and **Back** right. Tap Info for an illustrated gesture quick reference.
   The touchpad arrow fades after five idle seconds and returns on pad input.
   Adjust it in **Settings → Input → Pointer size**.
   In Split, two-finger scroll targets the app under the pointer. Tap a pane to
   select it for typing and Back. **Settings → App settings → Choose an app**
   edits its launch orientation, scroll mode, and speed before it opens.
4. On the monitor, swipe inward from either side for Back, up from the bottom for
   Apps, or down from the top for Controls. On modern Android start just inside
   system-bar areas. Monitor search supports local keys and hardware editing
   without opening the phone keyboard. Back hides the keys
   first; the next Back returns or closes the menu.
5. **Settings** shows the installed version/build, resolution/UI DPI, input options,
   profiles, Shizuku setup and an offline **User guide** with illustrated gestures,
   rotation/split diagrams and step-by-step help.
   **Appearance** follows Android or sets a fixed theme on both screens.
   Choose Dim dark or Dark under **When system is dark**.
   **Diagnostic log** has current context and Copy/Share/Clear; sharing opens on the phone.
   **Device capabilities** explains current readiness and observed results; Refresh
   reads metadata without changing the desktop. Diagnostic log includes this report.
   Use Show details / Hide details in monitor status to expand or collapse it.
   Expansion is remembered; Start/Stop remains separate.
   The plain status Start/Stop icon controls the desktop. Stop returns to the
   existing phone controller after cleanup, including Chrome task handoff; normal
   phone backgrounding keeps the desktop running. Menu headers use plain icons: Up returns one level; X closes the whole menu flow.
   **Settings → Input → Android keyboard on monitor** requests the selected native
   keyboard for managed app fields on supported Android12+ devices. Status reports
   placement separately from typing. Off releases the override to Android's routing;
   Android11 retains its existing keyboard path. Local Apps search keeps its own keys.
   If status says **Applies on next desktop start**, finish your work, then Stop/Start.
   This optional feature starts Off unless you have already saved a choice.
   **Settings → Display → Monitor edge navigation** Off enables a reserved bottom
   Apps/Controls taskbar; **Show center Apps button** hides duplicate idle icons.
   The taskbar uses 4% of the output's shorter edge, independent of app DPI.
   **Settings → Display → Show phone screen button** adds a phone-screen icon
   before Settings. Turn the phone panel off explicitly, then restore it using
   the icon in monitor **Controls**. Power keeps its normal lock behavior;
   double-tap wake is not provided. Stop or lost ownership requests restoration.
6. **Settings > Monitor profiles** saves the current resolution/DPI/orientation.
   Apply a profile and **Keep** to remember it for that monitor; use **Update from
   current** to change a saved snapshot. Recognized monitors restore it on startup.

7. In **Apps** or **Layout**, select **Left/right**, **Up/down**, or **Single**.
   Global **Apps** offers both destinations beside each app. A named **Open**
   action in **Layout** goes straight to that pane's picker. Hold the app row
   or its destination button for a one-time orientation. **Layout** also has
   ratio, Swap, and fullscreen controls. Use **Rotate** to change monitor
   orientation or rotate an app in Split. Save launch preferences in **App settings**.

**Levels** (Settings → **Display & Audio**) dims the external desktop until Stop.
On supported Android 13+ routes, adjust Android media volume or mute. These
changes stay after Stop. Choose an output for this session or **System default** to
release the override. This changes the phone-wide default media route; calls and
app-specific outputs may differ. Availability depends on Android/OEM privileges.
If only System is shown with an unavailable explanation, use Android's or the
media app's output controls where available; DexDroid cannot override that limit.

**Settings → Workspace shortcut** saves the apps, split layout, pane orientations
and whole-monitor rotation.
Tap **Restore workspace** there on either screen to replace the current arrangement.
**Add to phone Home screen** also gives you a launcher shortcut. Resolution/DPI
follow the connected monitor profile. Use **Update saved workspace** after rearranging.
If no icon appears, see **User guide → Workspace shortcut** for permission checks.

**Settings > Turn off Developer Mode** separately confirms desktop shutdown and turns
  off wireless/USB debugging and Developer options using current Shizuku access.
  Pairing is kept; results continue on the phone. Check unknown/partial results
  manually. DexDroid never re-enables these switches or guarantees bank acceptance.
  **Open phone settings** supports manual checks; **Use the desktop again**
  explains deliberate setup for a later session when Developer options is hidden.

Use **Search settings** on either screen to find related options (for example,
`battery` or `scroll speed`). Clear restores all rows; returning from a child keeps
the query, while closing Settings clears it.

Monitor touch depends on Android's display association. App resizing/DRM support
varies. General Android keyboard mirroring is not included. Shizuku needs restarting
after a phone reboot; a one-time app grant cannot remove that startup requirement
or guarantee banking-app compatibility. See [Troubleshooting](docs/TROUBLESHOOTING.md) for protected
Chrome incognito output and the optional user-controlled Chrome flag.

[Specification](SPEC.md) · [Changelog](CHANGELOG.md) ·
[Code and feature atlas](docs/architecture/README.md) | [Feature specs](docs/specs/README.md) · [Run tests](docs/TESTING.md) ·
[Test results](testresults/README.md) · [Design](docs/DESIGN.md) ·
[Releasing](docs/RELEASING.md) · [Codex workflow](docs/CODEX.md)

Test evidence: [privacy policy](docs/PRIVACY.md). Personal app captures stay local;
public artifacts contain only guarded host results and reviewed synthetic fixtures.

Every version release requires an architecture expert and two final reviewers;
see [release procedure](docs/RELEASING.md#release-architecture-review).
