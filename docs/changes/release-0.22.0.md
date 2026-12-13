> Historical candidate only. No release was published. All publication plans and approvals below are superseded by [0.22.1](release-0.22.1.md).

# DexDroid 0.22.0 release scope

Version code 55 follows v0.21.0 (b18252f). This is a version and delivery
update for previously implemented features. No additional product changes
or data migration are intended during release preparation.

- [Split and launcher behavior](split-workflow.md) covers pane geometry,
  manual orientation, app settings and native hold lifetime.
- [Appearance and help](appearance-and-guide.md) covers the shared palette,
  system theme and shorter guide.
- [Display & Audio](session-audio.md) covers session dimming, route checks,
  explicit phone-wide media changes and independent output policy.

## Verification scope

The owner requested no additional test round. Reuse the linked development
evidence, with the [sizing](../../testresults/0.21.0-split-sizing/summary.md),
[hold](../../testresults/0.21.0-rotation-hold/summary.md) and
[appearance](../../testresults/0.21.0-appearance-physical/summary.md) records.
The prior host run covered the app before the version bump. Android 16 Levels
observations came from the companion build. The owner reported satisfactory
operation after the Android 11 installation. Neither is a full regression of
these versioned binaries. Bluetooth, OEM coverage, rapid unplug, full rotation
and Fit combinations, accessibility and power or latency measurements remain
incomplete. Personal captures remain local. Only current hosted outcomes
belong in the generated release reports and host evidence archive.

The seven local archive descriptors for the sizing, hold, rotation, appearance
and system-theme follow-ups were checked against their ZIP hashes. They remain
on the test host with no promised external retention. Current release assets
follow the [delivery contract](../RELEASING.md). Shared behavior will be
compared with the companion repository independently after merge.

## Initial architecture approval for the superseded candidate

Approved by /root/public_arch_final at 2026-12-13T15:04:38Z for 0.22.0 (55)
from v0.21.0 b18252f2a67df60135ab8421a1acdee4bc99ec05.
The reviewed tree before this record was a0be34f19206291b8f773cdcaa2ec0dc4e422658
with digest 4dceafed2ecf009adc5f0223d14e16b76b10d91da0ac72dd5721be48e70c3203.

The reviewer verified source consistency of system, component and feature
diagrams including the rendered scroll sequence. Shell priority, fitted
cursor targeting, owner guards, deferred launcher navigation and resize
rollback preserve existing ownership. SessionService keeps shared state.
Appearance repaints existing views and preferences remain compatible without
migration or new dependencies. Dimming ends on teardown. Volume uses normal
MODIFY_AUDIO_SETTINGS and bounded serial work with route checks, invalidation
and readback separate from the shell lease. Android cannot make comparison
and write atomic or cancel an executing Binder call. The existing general
session queue is unbounded with selective shedding. Split input is bounded at 64.

Review included the linked changes, JVM and device test sources, requirements,
privacy and delivery. Seven ZIP hashes matched. No raw device evidence or
private playback assets were staged. No blocking findings remain. Earlier
input timeouts, the phone focus retry, companion-only Levels evidence, canceled
instrumentation installs and the above gaps remain. The owner requested no
reruns. Keyboard and acoustic coverage are incomplete. No release or digest
exclusion changed. Final reviews and protected CI, signing, privacy, report
and archive gates remain required.

## Public CI wrapper correction

[Host lint](https://github.com/PhiLong-Ho/DexDroid/actions/runs/49125813742)
on d740efe reported one AndroidGradlePluginVersion error for Gradle 8.14.8.
Pin 8.14.9 and its [distribution checksum](https://services.gradle.org/distributions/gradle-8.14.9-bin.zip.sha256).
The existing wrapper JAR matches the [official digest](https://services.gradle.org/distributions/gradle-8.14.9-wrapper.jar.sha256).
Task-level runtime impact is nil. No changes to the app, plugins, lint baseline,
permissions, workflows, signing or evidence contract. The build tool update
requires renewed release reviews and current host checks. The initial approval
above covers the old snapshot only.

## Release architecture approval

Approved by /root/wrapper_arch at 2026-12-13T15:15:38Z for 0.22.0 (55)
from v0.21.0 b18252f2a67df60135ab8421a1acdee4bc99ec05.
Tree before this attestation 545238b966b162e14d066237cd0933a6627b3da6,
digest 5fa79daa732689be9254abc2c0b051c8550d0a7b0679086a7d3b435bfd96eb01.
No architecture blockers remain.

The reviewer inspected the cumulative diff, source, system, component and
feature diagrams, spec, requirements, JVM and device test sources, linked
evidence and workflows. Diagrams agree materially. SessionService retains
ownership. Split uses shell priority, fitted cursor targeting, display and
generation checks, cancellation and resize rollback. Deferred transitions
preserve native feedback. Shared repaint and field-specific preferences
preserve owners and legacy values without migration.

Split input is bounded at 64. The general executor remains unbounded with
selective shedding. Levels bounds serial audio work to one operation plus
one edit. Dimming resets on teardown. Media edits use MODIFY_AUDIO_SETTINGS,
route and range checks, invalidation and readback separate from shell policy.
Route comparison and write are not atomic. An executing Binder call cannot
be canceled. Interrupted slider gestures, disconnects and latency need
further coverage.

The reviewer confirmed both Gradle checksums and only the wrapper and two
documentation changes since d740efe. No plugin, lint baseline, signing,
workflow, digest exclusion or delivery contract changes. All seven local
archive hashes matched. No raw captures or private playback assets entered
the candidate. Earlier timeouts, focus retry, canceled attempts, companion
evidence and the hardware, accessibility, acoustic and performance gaps above
remain. No tests rerun at owner request. Fresh final reviewers, protected host,
privacy, signed asset, report and archive verification are required.
