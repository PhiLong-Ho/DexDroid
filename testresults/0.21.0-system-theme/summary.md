# Follow system and Skadi verification

Development checkout over `b18252f2a67df60135ab8421a1acdee4bc99ec05`, including
the previous appearance and split changes. Both devices received the signed
development APK for manual testing. The version remains 0.21.0, build 54.

## Automated checks

- Offline Gradle `spotlessApply qualityCheck :app:assembleDebug :app:assembleDebugAndroidTest`
  passed, including 329 JVM tests. Tooling passed 204 cases with eight skipped.
- Android 16 emulator run `20261212T170025.566676Z` used the dedicated 1920 × 1200
  second display. The `appearance` suite passed 377 checks in 29.83 seconds.
  Native view callbacks exercised search, saved selection, manual overrides,
  guide position and four monitor rotations. Android night switches at 0°
  exercised Light, Dim dark, Dark, Skadi and an explicitly fixed Skadi while
  preserving both hosts and the current desktop. The emulator returned to its
  original night and overlay settings.
- Author inspection covered the controller diagrams and [theme references](../../docs/ui-references/system-theme.json).
  The monitor list scrolls for lower options at limited heights. Physical
  touch scrolling, accessibility, manual acceptance and OEM night switching
  remain open. The suite used widget actions for the monitor picker.

## In-place installation

Android 11 Black Shark and Android 16 Xiaomi 14 both accepted the same verified
APK. The app started on each with its original UID and Shizuku authorization.
The Black Shark had no external display attached and retained its fixed Skadi
choice. Xiaomi showed the controller and monitor with a 1200 × 1920 desktop.
Its earlier separate preview package was stopped. The device checks cover
installation and startup. The automated color transitions ran on the emulator.

- Debug APK SHA-256 `fcfe35693efd774047234da77a2558ecc90e85c73b610cb6b4ab156a1ecd9c3e`
- Test APK SHA-256 `c004bf5bc68d1dd02697577f81b6f501890cd413c1aa6e241885c06db2de8945`
- Installed APK SHA-256 `b1e987be7ffb1482b04f4ab7bcdc349e903791f8486c0184fcf2788dcfa5ce22`

The app payload matched across signing, excluding signature entries. The
[verified local archive](archive.json) retains emulator runs, captures, diagrams
and host results. Automated evidence and visual references stay private.
