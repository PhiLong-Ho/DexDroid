# Launcher rotation hold crash verification

The Xiaomi 14 Android 16 crash log had three entries ending in
`ViewRootImpl.performHapticFeedback` on the application's main thread. The
phone picker could dismiss its source dialog before Android finished a native
long press. The fix waits for the callback to finish and rechecks the current
picker, row and destination before opening the chooser.

## Xiaomi 14 and 1920 × 1200 HDMI monitor

The in-place update installed development APK SHA-256
`7bef7f068a8029e85ea2cdfc3aeebc10fce1af1afbb01eebddc8d0c26f0bce94`.
System haptic feedback was enabled. Native ADB touchscreen DOWN and UP actions
held the synthetic input fixture's Left button and Calculator's Right button.
Both choosers named the intended destination and DexDroid stayed in process
32119. The fixture's chooser capture was inspected locally. The synthetic
fixture launched in Portrait at 958 × 1200. Calculator launched in Landscape
at 958 × 599 while the left pane stayed 958 × 1200.

From the phone Rotate menu, right Portrait flipped restored the right pane to
958 × 1200, then left Landscape flipped resized only the left pane to
958 × 599. Both app tasks kept the same IDs and stayed visible throughout
these two live rotations. The test tasks were closed and the phone controller
returned to the foreground. The post-test crash buffer contained the same three
original entries. No personal app screenshots were collected.

## Android 11 emulator and host

The Split follow-up passed 214 assertions in `20261209T170752.286258Z`.
The old dialog and launch row were still attached when `performLongClick()`
returned. Dismissing that dialog before the deferred action left it closed with
no highlight. A separate hold opened the intended chooser. The emulator
Monitor suite passed 3,235 assertions in `20261209T170845.371405Z`, including
Single and Split orientation paths. The preceding broad Monitor run hit an
Android input-dispatch timeout. The failed attempt was retained.

Phone UI passed 571 assertions in `20261209T171632.192697Z`, including the
Single picker staying attached through the long-click callback and showing
the selected angle afterward. Earlier attempts hit an already-selected
pointer speed and inspected a newly posted dialog before its layout. The
final test chooses a different speed and waits for the chooser's actual layout
before running the same geometry checks. All three passes used product APK
SHA-256 `0317d75bd0fc4e174b57d90a5b1d8a37b8d42e7c373b10e14ff516738823f49b`.

Host quality, lint, JVM and Release Kotlin compilation passed. Tooling
reported 204 passed and eight skipped cases. The architecture sequence was
rendered and inspected locally. The [archive descriptor](archive.json) gives
the private local bundle location and its verified hash.
