# Split sizing and controller follow-up verification

Development branch `fix/split-pane-sizing-and-controls` was tested with local
changes over `b18252f2a67df60135ab8421a1acdee4bc99ec05`. The private
[archive descriptor](archive.json) identifies the local bundle containing the
run metadata, logs, signed build receipts and author-inspected synthetic frames.

## Xiaomi 14 running Android 16

The HDMI display was 1920 × 1200 with a 50/50 left/right layout. Portrait,
Portrait flipped and Follow pane each gave the synthetic app the full left
958 × 1200 slot. A monitor tap at (25, 290), in the area previously covered by
a bar, appeared in the fixture's native input readout. Landscape centered a
958 × 599 image in that slot. The right slot stayed 958 × 1200 throughout.
All four captured frames were visually inspected. Phone App settings and Workspace
were manually inspected for their new grouping and navigation.

The manual captures used signed debug APK SHA-256
`95d1649540b563236d1aa081da28cbac9184b0e975b0cf6b2e95017ea0419397`.
The final development APK, SHA-256
`ca2ea86a4752e8f251221434365eebe1ffd85f255fb48aa0cd8b858d18852f09`,
installed in place and opened the phone controller. The connected display
again exposed two 958 × 1200 panes. The later build adds the short-touch
cancellation and guide wording. Android rejected installation of the separate
automation companion with `INSTALL_FAILED_USER_RESTRICTED`, so instrumented
results below apply to the emulator. The saved Workspace remained intact.

## Android 11 emulator

Suites ran sequentially against one 1920 × 1200 simulated secondary display
with Shizuku. Each run records its app and instrumentation APK hashes. The
product APK SHA-256 was
`aa8a23c2c1d83a3bbcdb16a23e53a3e4444917c41874c102ece5f6760be96109`.

| Suite | Run ID (UTC) | Passed assertions | Duration (s) |
| --- | --- | ---: | ---: |
| `split-follow-up` | `20261209T164014.461264Z` | 208 | 23.1 |
| `ui` | `20261209T164329.462941Z` | 560 | 44.6 |
| `workspace` | `20261209T164415.898226Z` | 558 | 206.1 |
| `monitor` | `20261209T165041.551522Z` | 3,235 | 137.3 |

The focused Split run checked real view bounds and input, the named draft
through Save, pointed Swipe and Wheel with distinct per-app speeds, selected
pane stability, cancellation and held-input invalidation. Phone UI checked the
Single launch and scrolling menus. Workspace covered matched restore, failed
launch recovery and the phone/monitor controls. Monitor verified the four
radio rows, the one-time launch and the saved preference across that operation.
Screen export from this
emulator was unavailable, so its instrumentation assertions carry no manual
visual approval.

The initial full Split attempt `20261209T163312.808506Z` ended in an Android
input-dispatch timeout for `ACTION_MOVE`. It stays unverified as a full suite.
Failed phone UI and monitor attempts expecting the preceding menu labels or
decorations are retained.

## Host checks

- `gradlew.bat --no-daemon --offline spotlessApply qualityCheck :app:assembleDebug :app:assembleDebugAndroidTest :app:compileReleaseKotlin` passed. The debug unit suite reported 326 passed tests.
- Tooling reported 211 passed and one skipped Windows symlink test. Requirements, coverage, documentation and privacy checks passed.
- The changed input and Split diagrams were rendered and reviewed locally. Raw captures and output remain in the private archive.
