# Appearance and concise help verification

This candidate adds a shared Appearance setting for Dark, Dim dark, and Light.
The current Dark remains the default. Dim dark uses a Vimium-inspired charcoal
palette. The authored guide copy dropped from about 1,915 to 567 words, keeping
14 topics, four illustrated diagrams, and recovery steps.

## Candidate and host checks

- Development checkout `fix/split-pane-sizing-and-controls` over
  `b18252f2a67df60135ab8421a1acdee4bc99ec05`, with uncommitted appearance and
  prior split-workflow changes. No release candidate was published.
- Debug APK SHA-256
  `0fcf56f48abf8ccf10324ae1bcbd1211a70b989fd28e35e43a025b99161587b3`.
  Test APK SHA-256
  `0723dd9c7723ab503dfe8e9e658bbbdfd6ce9a26c5de5fd7ba683a19f7a8f8ac`.
- Gradle `spotlessApply qualityCheck :app:assembleDebug :app:assembleDebugAndroidTest`
  passed offline. JVM tests passed 328 of 328. The final Python tooling run
  passed 204 of 212 cases, with eight skips.
- Requirements, coverage, documentation, privacy and whitespace checks passed.
  The architecture overview and sequence diagrams were rendered and inspected.

## Android 16 emulator

The `appearance` suite passed 283 assertions in 22.66 seconds on API 36 in run
`20261212T152045.966668Z`. It used the emulator's dedicated 1920 × 1200 secondary
display. The suite opened Appearance through Settings search, applied each
palette, verified the checked state and return to the original query, and checked
that both views repaint while the monitor display, menu, and guide scroll remain
in place. It verified phone guide topics and diagrams and captured the monitor in
all four rotations. The suite invoked native widget actions and checked rendered
pixels. Physical touchscreen injection was outside its scope.

Author inspection covered the phone theme selector and guide panels and monitor
theme selector and Light guide at all four rotations. The [appearance reference
index](../../docs/ui-references/appearance.json) identifies the captures by hash.
No approved golden baselines or physical-device results were produced. Reconnect,
input dispatch, and real app and keyboard behavior remain outside this run.

The broader `ui`, `monitor`, and `protected` attempts stopped at emulator window
focus or physical touch readiness. The `protected` attempt reached the protected
screen notice before that block. Earlier startup and focused-fixture failures
were corrected and the attempts were retained. The focused pass leaves the
unreached cases in those broader suites open.

The [verified archive descriptor](archive.json) refers to private local evidence.
The ZIP holds host outcomes, emulator captures and diagnostics, and diagram renders.
