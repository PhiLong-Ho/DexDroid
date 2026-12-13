# Xiaomi 14 appearance and guide verification

Android 16 with Shizuku and a 1920 × 1200 HDMI monitor, 13 December 2026
Singapore time. The checkout was the working tree over
`b18252f2a67df60135ab8421a1acdee4bc99ec05`. The previous
[emulator check](../0.21.0-appearance/summary.md) used the standard package.

Android rejected the normal debug APK update because the installed version
had a different signing certificate. Automatic review blocked local release-key
signing. The physical run therefore used a separate debug installation.
All 235 files under `app/src` were compared byte for byte after replacing
`dev.dexdroid` with `dev.dexcheck` and moving the corresponding AIDL path.
The package substitution also applied to the Gradle project and device runner.
This checks fresh-install behavior. Updates and migration of existing user
settings remain unverified.

| Suite | UTC run | Result | Seconds |
| --- | --- | --- | ---: |
| Appearance | 20261212T161941.804322Z | 283 checks passed | 21.437 |
| Protected screen | 20261212T162005.122326Z | 182 checks passed | 50.000 |
| Phone UI | 20261212T162056.486780Z | Failed before the first Settings swipe | 14.125 |
| Monitor | 20261212T162123.623283Z | 3,275 checks passed | 137.734 |
| Phone UI with one focus tap | 20261212T162405.799199Z | 593 checks passed | 45.265 |

The phone suite opened Settings programmatically. The dialog was visible but
lacked window focus for ten seconds. A repeat with one ADB touchscreen tap on
the Settings heading passed with the original assertions. Unassisted automation
still has a focus issue. A separate native input check opened Settings, swiped
once to Appearance, selected Light, stopped and relaunched the app, confirmed
Light, and switched to Dim dark. Android reported one checked choice each time.

Author inspection covered the settled phone selectors, Shizuku setup, guide,
protected-screen instructions, and monitor selector and guide in four rotations.
The monitor tests used injected input. No manual finger test or visual baseline
approval is claimed. The temporary packages were removed. The original APK hash
matched before and after, with the phone controller and 1200 × 1920 desktop back.

## Reproduction and evidence

The isolated copy used offline Gradle `:app:assembleDebug :app:assembleDebugAndroidTest`
and `tools/run_device_checks.py --serial <phone> --version 0.21.0-appearance-physical --suite <suite> --timeout 360`
after installation. The private [verified archive](archive.json) includes
captures, runner logs, the initial update rejection and the two native input
scripts. The original multi-display screencap warning bytes are retained with
the extracted PNGs. The archive is local only.

- App SHA-256 `9ec5405a0589084193ced40f3d26247c11670189c04541c2481597058e918fd4`
- Test SHA-256 `c6b8831d112d158919fba795c13552471da1f2885403802f149058f40b63c3e0`
