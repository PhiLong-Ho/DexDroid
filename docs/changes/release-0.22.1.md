# DexDroid 0.22.1 release scope

Version code 56 supersedes the unpublished 0.22.0 candidate. This public release follows v0.21.0 b18252f. The initial candidate d740efe encountered the wrapper lint failure explained in the preceding record. Gradle 8.14.9 is pinned with the verified distribution checksum.

The [earlier candidate record](release-0.22.0.md) retains the original
implementation scope, decisions, historical observations and gaps. All its
approvals and publication plans are superseded. The [volume cancellation
fix](session-audio.md) addresses a final review blocker in the shared panel.
Both repositories carry the same widget and regression checks.
The public package excludes all private artwork and playback code.

No device retests were requested. The canceled drag, subsequent input,
route transition and disable cases have new instrumentation assertions but
remain unverified on hardware. The hosted run is authoritative for current
host outcomes. The earlier records do not certify the new binaries.
The version change requires no settings migration. Review the actual source,
tests and linked evidence before publication.

## Release architecture approval

Approved by `/root/public221_arch` at 2026-12-13T15:30:21Z for public 0.22.1 (56).
No architecture blockers. The cumulative review from v0.21.0
`b18252f2a67df60135ab8421a1acdee4bc99ec05` included the delta after d740efe.
The pre-attestation index tree was `3ca83a06ee888b4e61470794193ca4fa8d1d62f2`
with canonical SHA-256 `b17edcf9302c22bdae8820ef8f2390f7fa5522b9966e56e58be3bca7106f5e7d`.
Unstaged tooling and promotion edits were excluded.

System, component and feature diagrams materially agree with the inspected
source. SessionService owns shared state. Split scrolling retains selection,
checks the shell, fitted geometry and app identity and retains cancellation
and resize rollback. Deferred launcher navigation checks both ends. Live theme
changes preserve existing preferences without migration. Dimming clears at teardown.
The shared slider cancels on takeover and restores the observed level, commits
only a valid handled release and keeps key and accessibility edits immediate.
Android 13+ app media edits use MODIFY_AUDIO_SETTINGS, one in flight and one
queued, route and epoch guards and readback, separate from shell policy.
Binder work in progress cannot be canceled and compare and write are separate.
The split queue holds 64 events. The general executor remains unbounded with
selective shedding.

The expert inspected the spec, requirements, JVM and instrumentation sources,
workflows and linked records above. Seven local ZIP hashes matched. No private
playback assets or raw captures entered this candidate. The Gradle 8.14.9 pin
addresses the prior lint failure. Signing, publication and digest rules are unchanged.
The owner requested no repeat tests. The recording sink covers synthetic cancellation
and disable/re-enable, leaving physical takeover, mid-drag route switching and
detach unverified. Prior input timeouts, focus retry, canceled installs, companion-only
Levels observations and incomplete OS, rotation/Fit, hotplug, Bluetooth, accessibility,
keyboard, acoustic and performance evidence remain gaps. Fresh final reviews and
protected CI, privacy, signing, current reports and archive checks are still required.
