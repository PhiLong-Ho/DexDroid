# Android 16 physical Split rotation retest

The Xiaomi 14 ran Android 16 with Shizuku and a 1920 × 1200 HDMI monitor.
The connected desktop was configured for 1200 × 1920 in Single mode.
The installed development APK matched the previous fixed build, SHA-256
`7bef7f068a8029e85ea2cdfc3aeebc10fce1af1afbb01eebddc8d0c26f0bce94`.
The test used the existing Rotate menu on the phone.

| State | Left, display 32 | Right, display 33 |
| --- | ---: | ---: |
| Left/right Split, Follow pane | 598 × 1920 | 598 × 1920 |
| Right fixture changed to Landscape flipped | 598 × 1920 | 598 × 374 |
| Left Calculator changed to Landscape | 598 × 374 | 598 × 374 |
| Right fixture changed to Portrait | 598 × 374 | 598 × 1920 |

Each live rotation changed only its intended display. The test fixture remained
task 58 across the right changes and Calculator remained task 59 after the left
change. DexDroid stayed in process 32119. The crash buffer contained the same
three entries as at the start, all from before the fixed build.

WezTerm Agent Dashboard gate D43 blocked a fresh simulated launcher hold.
The [previous hardware check](../../0.21.0-rotation-hold/summary.md) covers
both native holds on the same APK. No screenshots of the user's workspace
were captured in this rerun.

Gate D44 blocked automated cleanup. Gate D45 denied the same command after
the Codex pane was reopened. The user switched back to Single and dismissed
Calculator manually. ADB verified one 1200 × 1920 DexDroid display and neither
test task remained. DexDroid was still in process 32119 and the crash buffer
had no new entries. The [archive descriptor](archive.json) identifies the
private evidence bundle captured before the manual restore.
