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

## Release architecture approval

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
