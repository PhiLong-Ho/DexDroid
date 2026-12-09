# Split app orientation development verification

The tested Android 11 candidate ran in disposable AOSP emulator `DexDroid_API_30_AOSP`
with its 1920×1200 software monitor and Shizuku. The checkout is based on
`e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`. The two runs used product APK
`af50c1a09f46de52c64f69fb497ddf50e3b093ac080c41f7b922ff9bf8d52ecb`.
The raw run metadata includes companion APK hashes, source status and test commands.

| Suite | UTC run | Outcome |
| --- | --- | --- |
| Workspace | 20261207T161521.887616Z | Pass. Different orientation choices saved and restored to their own panes, with native input after restore. [Local archive](../pane-workspace/archive.json) |
| Split | 20261207T161659.415382Z | Suite failed on an old launcher hint assertion. It had already passed the new offline editing, independent native resize, flipped touch and one-time launch assertions. [Local archive](../pane-split-attempt/archive.json) |

Both suites used `tools/run_device_checks.py --serial emulator-5582 --version 0.20.0 --suite SUITE`.
Earlier short-press tests took screenshots while a real contact was held, exceeding
the new long-press threshold. The test now captures the visual pressed state
independently and exercises short cancellation and a timed hold separately.
The revised chooser assertion checks both actual row destinations and the hold hint.

Selective visual review found the destination text clipped in a long app title.
The latest source moves that text to a separate line and labels the accessibility
long-click action. Workspace selection now stays current during a pending pane
resize. The final candidate still needs host APK and emulator re-verification.
WAT blocked the combined final command under D12 with an unresolved session pane.

Host quality checks passed before the final accessibility change. The regenerated
coverage mapping, documentation checks and privacy guard were checked locally.
The independent tooling suite ran 211 cases, with 210 passes and one Windows
symlink privilege skip. The host fit tests cover both split directions and all
four output dimensions. Fault-injected pane rollback, physical monitor and Android 16
hardware acceptance remain unverified.

Archives contain synthetic fixtures and are local-only. Images were inspected as
development evidence. No screenshot was approved as a golden baseline or uploaded.

The updated candidate has a separate [Android 16 hardware report](../android16-smoke/summary.md).
