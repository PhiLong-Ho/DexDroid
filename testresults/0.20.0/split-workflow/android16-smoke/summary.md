# Android 16 split workflow hardware smoke test

## Scope and build

A Xiaomi 14 ran Android 16 (API 36) with Shizuku and a physical 1920×1200 HDMI
touch monitor. DexDroid used 320 UI DPI and the reserved monitor taskbar. The
development candidate reports 0.20.0, build 53, on the local
`feat/split-workflow` checkout based on
`e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`.

`gradlew.bat --offline spotlessApply qualityCheck :app:assembleDebug :app:assembleDebugAndroidTest`
passed, including 322 JVM tests. The installed development APK has SHA-256
`c9cfb82d78afb9f84943251880877b8a84958e47eb778865f3571ce39641cb9d`.
The existing private development signing helper verified that the signed APK
payload matched the built app apart from signatures. Installation kept the app
and its data in place.

## Direct hardware results

| Check | Observation |
| --- | --- |
| Configure an app before opening it | App settings found the synthetic input fixture and saved Portrait and Swipe. The fixture opened in a centered 691×1152 portrait pane. |
| Rotate one running app | The fixture changed to a flipped 958×575 landscape buffer. Calculator kept its own display and 958×1152 buffer. Its entered 7 remained and the next touch changed it to 78. |
| Flipped input | A touch on the right-side asymmetric target reached the fixture at local 97,143. A touch in the bar left that last-tap reading intact. |
| One-time launch | A real long-press opened the chooser with “Left pane” visible. Up kept the search. Portrait flipped applied when selected and appeared in the current workspace. |
| Restore a workspace from Settings | Saved Clock in Portrait flipped and Calculator in Landscape. Changed Clock to Landscape. Restore reopened both apps with their saved 691×1152 and 958×575 buffers. The panel showed “Workspace restored.” |
| Touchpad pointer | Large produced a black arrow with a white outline. The changed pixels fit a 22×31 rectangle. The capture after six idle seconds matched the no-pointer frame byte for byte. |

The first install attempt hit a debug-certificate mismatch. The compatible
APK installed on the next attempt. Xiaomi rejected installation of the
automated test companion with `INSTALL_FAILED_USER_RESTRICTED`. The split and
workspace instrumentation suites therefore did not run on this phone.
The table records direct ADB-driven hardware checks and inspected renders.

A first workspace smoke attempt rejected the synthetic fixture at Save and
kept the existing saved workspace. The normal launcher-entry test used Clock
and Calculator. The UI result is scrollable on the phone and was verified after
scrolling to the status line. Both original DexDroid preference files matched
their backups byte for byte after cleanup. The updated controller was reopened.

Monitor-side menu navigation, all output rotations and Fit combinations,
keyboard and mouse hardware, and fault injection were outside this physical
smoke scope. No release or golden screenshot approval was performed.
Selected private evidence and the exact run provenance are in the
[verified local archive](archive.json).
