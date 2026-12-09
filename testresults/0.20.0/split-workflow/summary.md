# Split workflow development verification

This development build adds Restore workspace to phone and monitor Settings and
a resizable touchpad arrow. Per-pane rotation and configuring an unopened app
were still design work in this build. See the [subsequent pane orientation results](pane-orientation/summary.md).

## Host checks

Windows checkout based on `e3abae6d5e38f483dc86ea34c82aac17f2e1c73f`, with local
changes on `feat/split-workflow`. WAT `digest` ran
`gradlew.bat --offline spotlessKotlinApply qualityCheck`. The final check passed
formatting, lint and both debug APK builds. The 35 JVM reports contain 318 passes.
`tools/run_tool_tests.py` recorded 210 passes and one skipped Windows symlink
privilege test. Requirement, coverage, documentation and privacy validation are
separate host checks. Logs, XML, structured results and app source fingerprints
are available in the [final local host archive](host-final/archive.json). The
[prior host run](host/archive.json) is retained with its own test sources.

## Android 11 emulator

The disposable read-only `DexDroid_API_30_AOSP` instance used ordinary shell UID
2000 Shizuku 13.6.0 and the installed debug app/test pair. The app APK stayed
`fe98837d4c4078c10f565f88ddf9302ed1529ac6172e838e9af9ef97461a6a0c` throughout.
The monitor pass and third workspace attempt used test APK
`b45315a2c2b47dd49ab21364f004f063c3ef644399bc5009dd26e5729877a1f4`.
The final workspace pass used test APK
`27c3b197b8385402036ba0c03b095a4821777c773459e92d945a98e6fd155e58`.
Earlier tests used `ff426ee948d83a93ff3d34dcbdfd6a40d8c20b88fd457303f9c3b32286a90132`.
Input, phone UI and monitor outcomes reuse the same app binary and unaffected
suite code after the workspace capture correction.

The worker ran `tools/run_device_checks.py --serial emulator-5582 --version 0.20.0
--suite SUITE --timeout SECONDS` using the installed SDK ADB. Timeouts were
240 seconds for input, 180 for the last workspace run and 300 for the others.
Input used an additional
simulated overlay alongside the 1920×1200/160 dpi emulator display. Final UI,
monitor and workspace runs used that one software monitor.

| Suite | UTC run | Outcome | Archive |
| --- | --- | --- | --- |
| Input | 20261207T151320.254317Z | Pass, 308 assertions, 59.578 s | [Archive](input/archive.json) |
| Phone UI | 20261207T151830.861633Z | Pass, 556 assertions, 38.156 s | [Archive](ui/archive.json) |
| Monitor | 20261207T152243.677628Z | Pass, 3231 assertions, 136.812 s | [Archive](monitor/archive.json) |
| Workspace | 20261207T152805.461120Z | Pass, 532 assertions, 73.406 s | [Archive](workspace/archive.json) |

The input run verified the black fill and white outline on the composed image,
size change, unchanged hit coordinates, idle fade and the first wake tap. The
phone and monitor UI runs verified the actual size setting, persistence and
preview. The monitor size panel ran at four output rotations. The workspace run
verified both Restore actions, actual app placement and input, the disabled
action without a snapshot and the final Clear. Assertion counts
describe instrumentation output and do not count independent scenarios.

The first [phone UI](ui-first/archive.json) and [monitor](monitor-first/archive.json)
runs failed earlier keyboard and focus checks with an extra simulated overlay.
The one-monitor [monitor rerun](monitor-search/archive.json) reached the updated
search result and found that its assertion still expected the two old rows. The
final test now expects Pointer size as a third result. Both in-app Restore paths
completed before each retained workspace failure. The first [workspace run](workspace-first/archive.json)
and its [one-monitor rerun](workspace-capture/archive.json) failed the final
post-Clear screenshot because the old phone Window lacked a backing surface.
The [third workspace attempt](workspace-focus/archive.json) brought the phone
controller forward but verified focus on the Activity rather than its current
dialog. The final fixture checks the actual dialog after opening it, before
pressing Clear and taking that single capture. These fixture changes did not
alter app source.

ADB capture pull failed due to Android 11 scoped storage. Selected synthetic
PNG files were retrieved separately using read-only `su 0` on the disposable
emulator. Retrieval manifests retain capture timestamps and hashes. Native test
execution used the ordinary app and shell identities. Review scope includes
phone and monitor Restore layouts, Fit preview, the pointer shape on the synthetic
fixture, and the phone and monitor Pointer size panels. The four changed Mermaid
diagrams were rendered and checked. Selected current frames are indexed in the
[private UI references](../../../docs/ui-references/split-workflow.json). There
was no human screenshot baseline approval.

Bundles are local-only under ignored `artifacts/evidence/`. Each descriptor was
verified against its ZIP and member hashes. Physical monitor, real peripherals,
other Android versions, TalkBack and sustained performance are unverified.
