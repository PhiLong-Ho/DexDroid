# Changelog

Notable release changes are recorded here, newest first. Existing version labels
are preserved; historical release dates were not consistently recorded.
Verification details and raw evidence live in [testresults](testresults/README.md).

## [Unreleased]

### Added
- Protected `main` with required PRs, up-to-date host/agent-review CI, administrator
  enforcement, resolved conversations and blocked force pushes/deletion.

- Spec-driven contribution workflow, requirement-to-test map, shared design and
  architecture guidance, project Codex skill and bounded Goal examples.
- Formatting/lint/build/host-test gates, GitHub Actions, VS Code tasks, device
  evidence runner and optional screenshot comparison.
- Tagged/manual signed APK/AAB release workflow, persistent private signing key,
  verified artifacts/checksums and concise changelog-based release summaries.

### Changed
- Formatted Android sources/resources and tracked 34 existing lint findings as
  explicit debt; new findings fail checks.
- Shortened README to setup/install/quick use; consolidated the product spec using
  the GitHub Spec Kit structure and moved release history here.
- Organized historical logs and selected visual evidence under versioned
  `testresults/` folders; new device runs use version/timestamp directories.

## [0.22.1]

- Cancel a volume drag without changing Android media volume, including when monitor touch takes over.

- Open Levels on either controller to dim the monitor until Stop. Adjust media volume or mute on supported Android 13+ routes.
- Follow the system theme or choose Light, Dim dark or Dark. Find shorter instructions and illustrated gestures in the guide.
- Fill portrait-shaped split panes correctly and keep the other pane in place when rotating an app.
- Fix a crash when holding an app to choose its orientation and simplify rotation, app settings and workspace controls.

See the [release record](docs/changes/release-0.22.1.md) for scope and verification limits.

## [0.21.0]

- Rotate either split app independently with Follow pane, portrait, landscape and
  flipped options. Keep whole-monitor rotation in its own control.
- On Android 11, prepare the remaining app’s input window before forwarding the
  first monitor tap after another app moves to the phone.
- Use the same mode choices in Apps and Layout. A named pane opens its own
  picker, and Rotate keeps monitor choices in the same place across modes.
- Hold an app’s split destination for a one-time orientation, with keyboard and
  accessibility actions and retained launcher search on Back.
- Configure launch orientation and scrolling in App settings for any installed app,
  including when it has not been opened on the monitor.
- Restore saved workspaces from Settings on either screen and retain each pane’s
  orientation in the saved layout.
- Resize the touchpad’s black arrow with a white outline. See the
  [release scope and verification](docs/changes/release-0.21.0.md).
- Request the return to the existing phone window without animation on Android 11
  when stopping the desktop.
- Pin the Gradle wrapper to 8.14.8 and verify its distribution checksum.

## [0.20.0]

- Add optional true phone-screen off with explicit restoration from monitor Controls,
  shared state feedback, guarded phone input and an independent recovery lease.
- Add a centered icon-only Apps/Controls taskbar when monitor edge navigation is Off;
  resize native apps above the reserved strip, including both split panes.
- Keep the taskbar at 4% of the output's shorter edge, independent of app DPI,
  with proportional icons/targets and no size override.
- Add a remembered Show center Apps button setting for single and empty split desktops.
- Document compatibility, supported recovery and remaining verification limits in the
  [release scope](docs/changes/release-0.20.0.md).

## [0.19.0]

- Add Settings search on phone and monitor, including related keywords,
  Clear/no-results feedback and retained queries when returning from child pages.
- Hide DexDroid's pointer after five idle seconds, with a short fade, immediate
  wake and held-gesture protection; Android's hardware cursor remains system-owned.
- Add labeled monochrome menu icons and separate instructions, current status and
  recovery text, preserving existing controls and navigation.
- Illustrate the offline User guide and main-screen Touchpad Info with passive
  gesture sketches, short labels and separated tips.
- Rename the confirmed debugging shutdown action to Turn off Developer Mode,
  retaining its existing warnings and behavior. See the
  [release scope and verification limits](docs/changes/release-0.19.0.md).

## [0.18.0]

- Add optional native Android keyboard placement for managed apps through
  Settings → Input. Android 12+ is eligible; Xiaomi 14 / Android 16 with Gboard
  is verified. Other ROMs, keyboards and Android versions remain conditional.
- Coordinate keyboard focus across split panes and monitor menus, with honest
  pending/unavailable status, safe policy cleanup and no phone text-sync loop.
- Preserve Android 11 desktop input and local Apps-search keys, with an explicit
  unavailable explanation for native monitor keyboard placement.
- Verify Android 16 native typing across four rotations, Fit, split and lifecycle;
  verify Android 11 fallback, local keyboard, input and legacy navigation. See the
  [release scope](docs/changes/release-0.18.0.md) for evidence and exclusions.
- Update the Gradle 8.14 wrapper to 8.14.7 with its distribution checksum pinned.

## [0.17.0]

- Add Settings → Device capabilities on both screens: six read-only readiness and
  scoped observation sections, bounded Refresh, clear restrictions/unknowns and
  inclusion in the existing diagnostic export.
- Show app launch progress/results in phone status and a noninteractive monitor
  notice, plus saved-shortcut startup feedback, preserving existing navigation.
- Check every required audio-policy API before offering controls. Explain denied
  ROM privileges without implying that speaker/HDMI hardware is absent.

## [0.16.0]

### Added

- One saved workspace shortcut: capture monitor apps, empty panes, Single/Split
  layout and rotation in Settings, then restore them from the phone Home screen.
- Shared workspace summaries and explicit Save/Update/Clear, launcher pin requests,
  dependency recovery, cancellation and partial-failure feedback. Monitor profiles
  continue controlling resolution/DPI; app-internal contents are not captured.

## [0.15.0]

### Added

- Shared Diagnostic log with readable context and actions before history, explicit
  phone-side sharing, stable selection and bounded privacy-safe event reasons.
- Turn off debugging with explicit desktop shutdown confirmation, per-switch
  receipts, interrupted-result handling and generic manual recovery guidance.
  No persistent settings grant or automatic debugging re-enable is added.

### Verification limits

- Release acceptance targets Xiaomi 14 / Android 16 with a physical monitor.
  No new broad OS/OEM compatibility or hardware latency claim.
- Complete real debugging shutdown readback and HSBC/PayLah acceptance remain
  unverified; interrupted results require manual checks and bank acceptance is
  never guaranteed. Ordinary Stop does not change developer/debugging switches.

## [0.14.0]

### Added

- Session Audio output picker on both controllers, with capability-gated media
  destinations, System default and conflict-aware restoration of owned policy.
- Offline guidance explaining Shizuku startup/debugging and banking-app limits.

### Verification limits

- Focused hardware acceptance uses Xiaomi 14 / Android 15 and its physical HDMI
  monitor. Routing checks use a separate fixture and silent PCM; Bluetooth,
  acoustic playback, other OS/OEM routing and helper-crash recovery are not
  certified. See the [release record](docs/changes/session-audio-release.md).

## [0.13.0]

### Changed

- Convert all maintained Android app, debug and test sources to Kotlin and all
  three build scripts to Kotlin DSL, preserving native Views, package identity,
  preferences and the existing desktop contract.
- Preserve standalone test-fixture runtime loading and Kotlin-aware test mapping,
  production-code exclusion and strict shared build-version validation. See the
  [migration record](docs/changes/kotlin-migration.md) for verification and limits.

### Fixed

- Wait for native foreground-transition completion when restoring a confirmed
  background monitor task, preventing stale departed-app pixels in the tested
  Android 14/15 handoff scenario. Other launch paths retain their existing behavior.
- Recognize Android's combined protected-window visibility diagnostic and discard
  obsolete single-view launch results after Stop or session/layout replacement.

### Verification limits

- Release verification focuses on Android15 emulator and Xiaomi14 running
  Android15. Android12-14 testing ended at the maintainer's request; retained
  failures and unrun scenarios are documented for community verification.
- The final native Chrome Stop check is incomplete because the test harness
  cannot verify the app row as a clickable target; no Chrome/Stop action is sent.
- The earlier intermittent Xiaomi rejected-touch shutdown remains unexplained
  despite later successful navigation runs. Other OS/OEM/peripheral coverage is
  incomplete; see [findings and tested scope](docs/changes/kotlin-migration-findings.md).

## [0.12.5]

### Fixed

- Recover confirmed pending native touch windows on modern Android without
  stopping split view or replaying the touch; release rejected contact state
  before a fresh retry. Unknown errors still fail explicitly.
- Keep monitor Apps search independent of the phone IME while preserving native
  text editing; Back hides local keys first without a gray desktop focus overlay.
- Accept valid SurfaceFlinger metrics during Android 11 resize validation while
  retaining actual shell-error and output-detachment safety checks.
- Confirm display cleanup through the window service Binder, avoiding Android 17
  application-initialization assumptions in the Shizuku helper.

### Changed

- Establish the stable Java baseline before the separate Kotlin migration.
- Mark Android 17 experimental: the tested emulator image can crash its system
  process during display teardown; Android 11 hardware and Android 16 emulator
  regressions pass. See the platform troubleshooting note.

## [0.12.4]

### Fixed

- Keep the phone controller visible during Android 11 app navigation in split view;
  focus the existing monitor task without bringing phone Home forward through Recents.
  Keep targeted Back/keyboard input usable when legacy focus reporting names only the phone.

## [0.12.3]

### Changed

- Replace the status chevron with Show details / Hide details text beneath the monitor summary on phone and monitor, keeping Start/Stop separate.

## [0.12.2]

### Removed
- Development input-test screen and synthetic Apps entry from official builds; debug builds retain the diagnostic.

### Changed
- Release APK/AAB checks reject development components and defined classes before packaging.

## [0.12.1] - 2026-10-17

### Added

- Whole-app component and feature diagrams, developer onboarding, and mandatory
  architecture review for every release.
- Local command monitoring with live output/status, deadlines and owned-process
  cleanup, plus staged coding practice and private evidence archives.

### Changed

- Phone and monitor menu headers use plain icons with clear title spacing.
- Status Start/Stop uses a plain white icon with transparent resting background,
  retaining its accessible 48 dp target and ripple.
- Public release evidence is checked before archiving and again before publication;
  personal device captures stay private.
- Native Stop and split acceptance wait for the correct phone/input windows,
  preserve exact one-tap checks, and complete synthetic contact cleanup.

### Fixed

- Explicit Stop restores the existing phone controller after confirmed single/split
  cleanup, including native Chrome handoff; uncertain cleanup reports recovery.
- Left/right and Up/down immediately enable both panes, including restoration from
  fullscreen; Single returns to one pane.
- Phone Back defers navigation beyond old-window key dispatch and ignores closed
  or replaced dialog owners while preserving keyboard-first Back.
- Full device runs separate supervisor logs from monitor evidence; phone handoff
  tests use normal app launch and native screenshots select the phone explicitly.

## [0.12.0]

### Added

- Shared Shizuku install/open/authorize/reconnect guidance with explicit non-root
  startup instructions, and a concise offline User guide in both Settings menus.

- Split view with two managed apps, shared phone/monitor Layout settings,
  left/right or top/bottom arrangement, draggable divider, ratio presets,
  swap and selected-pane fullscreen/restore.
- Selected-pane app launch, Back and scroll preferences, native hardware key/mouse
  relay, empty-pane Apps and independent pane close; service-owned background lifetime.

### Changed

- Removed the status triple-dot shortcut; App settings lives in Settings.
  Replaced the separate arrow row with a tappable status body and small bottom-center
  chevron to reduce collapsed height. Grouped Touchpad with Info
  between Scroll and Back. Clarify ambiguous design choices with the user.

- Status starts collapsed with main actions visible and a remembered expansion
  arrow. Preview confirmation, protected-content help and recovery stay reachable.

- Reduced phone and monitor controls to Apps, Rotate and Layout. Start/Stop is
  in status; App settings is in Settings and phone Scroll is in the touchpad header.
- Added consistent submenu Up navigation, preserved parent scroll/search state,
  keyboard-first Back and a separate Close-all action on both screens. Display
  preview Keep/Revert remains reachable when returning to the parent menu.

- Both app displays follow workspace rotation, resolution/DPI preview and rollback.
  Confirmed split on/off, direction, ratio and order survive reopening and Stop/Start;
  ending split keeps pane 1 and closes pane 2. Third-party
  resizing restrictions still apply; broad hardware/Android compatibility is unverified.

- Layout is directly available in the shared control grid; phone Back is at
  the touchpad top-right and Info accompanies the centered Touchpad label. Pane selection no longer outlines running app content.
- Layout offers one Open app target or two spatial Open left/right/up/down targets.
  Apps opens a combined searchable launcher with Single/Left-right/Up-down modes
  and spatial actions beside each app, keeping the touchpad size unchanged.
  Pressed actions gently highlight their destination; pickers opened from Layout
  navigate back there. The divider is thinner with a wider grab area; empty panes share the
  single-screen background, which follows direction/ratio/Swap/fullscreen transitions
  without retained bounds; short panes hide the decorative caption to clear the Apps icon.

### Fixed

- Prevented secondary-pane frame stretching by laying out both views before
  attaching fresh resize surfaces.

## [0.11.1]

### Added

- Protected-screen notices on the monitor and phone status card, with shared
  offline Help explaining Chrome's optional incognito flag, privacy consequence
  and undo steps. Settings retains manual access when detection is unavailable;
  JoyUI window metadata also clears the notice after protection ends.
- Minimal Apps loading/updating and retry states on both screens, backed by shared
  background discovery and cached results; search remains usable while loading.
- Installed version and build number in phone and monitor Settings, with debug
  builds identified so installations can be distinguished.

### Fixed

- Android 11 first-touch clicks lost during cross-display focus handoff, using a
  bounded asynchronous contact buffer and explicit relay diagnostics.
- Apps menu stalls from repeatedly scanning packages, labels and icons on the UI
  thread; cached icons also retain independent bounds for each display density.
- External apps hidden behind the idle desktop on modern Android: recognize
  RootTask placement reports and already-fullscreen tasks before confirming launch.
- Android 17 input initialization through the current input-manager singleton,
  retaining the Android 11 fallback.
- Monitor window survival after phone-task destruction on modern Android, owned
  task cleanup before virtual-display release, and helper-code refresh on upgrade.
- Presentation fallback for Samsung/OEM monitors that reject Activity hosting,
  and bounded recovery when Android silently blocks a monitor Activity launch
  or rejects foreground-service startup.
- Trusted shell desktops on Android 12+ so apps can open their own private reader/detail screens without moving to the phone; Android 14+ keeps independent display focus, and Android 11 retains its existing display flags.
- Restore the idle launcher when the last desktop task moves to the phone or exits, covering stale app frames without stealing the phone task.
- Reuse the phone controller on reopen, retry failed startup through the launcher,
  and keep its service listener attached across Activity replacement/resume.
  Restoring focus after Stop keeps the desktop stopped.
- Monitor hardware Back handling, phone recovery display selection, and phone
  menu padding around system bars, cutouts and the Android keyboard.

### Changed

- Target Android 16 (API 36), declare the foreground desktop service type, and
  request notification permission with desktop operation preserved when denied.
- Add Android 16/17 emulator acceptance and legacy regression evidence; emulator
  coverage does not certify vendor installer warnings or physical HDMI/touch.

## [0.11]

### Added

- Named monitor profiles for resolution, UI DPI and orientation, with matching
  phone/monitor Settings menus to create, rename, update, apply and delete them.
- Per-monitor profile associations that restore automatically on desktop startup
  or reconnect, with stable identity matching where available and a disclosed
  name/capability fallback for indistinguishable monitors.
- Keep/Revert profile previews, safe legacy-setting import and Forget monitor
  without deleting saved profiles or changing app-specific overrides.
- Host persistence/matching tests and a dedicated native profile acceptance suite;
  remaining device, visual and multi-monitor verification gaps are reported.

## [0.10.2]

### Added

- A Markdown release report and structured JSON for every release, attached with
  checksums and linked from release notes to the changelog, release and workflow.
- Per-suite and combined host pass rates from actual case outcomes, alongside
  requirement coverage, explicit gaps and unrun device/visual/performance checks.
- Structured tooling test outcomes and publication gates for missing, mismatched
  or invalid release reports.

## [0.10.1]

### Added

- Generated requirement coverage with concrete test entries, scenario dimensions,
  explicit gaps and a freshness check for every test source change.
- Two fresh independent agent reviews required before push/release, with candidate
  digests, recorded approvals, a local pre-push hook and CI/release gates.

### Changed

- Updated the project skill and contribution flow to maintain coverage alongside
  tests and invalidate review approvals whenever candidate contents change.

## [0.10]

### Changed

- Unified Apps, Rotate, Scroll and one-time orientation menus with Settings on
  phone and monitor, including rounded rows, subtitles and icon Close actions.
- Made phone Settings/submenus full height with fixed headers, scrolling and
  keyboard-safe app results. Resolution, pointer and diagnostic pages use the frame.
- Kept the phone controller portrait and protected touchpad input from page scrolling.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.9.2]

### Fixed

- Repaired corrupted monitor-menu/session punctuation and enforced UTF-8 Java
  compilation with displayed-text/glyph checks.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.9.1]

### Changed

- Replaced the launcher icon with a monochrome Android robot diving into a monitor;
  aligned adaptive/themed layers and transparent eye cutouts.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.9]

### Added

- Minimal monitor idle background and centered Apps icon before a successful launch.

### Removed

- Delayed Android-keyboard mirroring prototype; responsive local launcher keys remain.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.8.2]

### Added

- Local monitor search keyboard, selection-aware editing, hardware text/Back handling
  and real input/lifecycle acceptance coverage.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.8.1]

### Changed

- Matched monitor Controls/Apps to the phone's monochrome icon menus, removed the
  persistent dock and Resume footer, and added outside dismissal.
- Added animated edge feedback/menu transitions and maintained input isolation.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.8]

### Added

- Monitor edge navigation, app launcher, control panel and settings.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.7.1]

### Changed

- Placed Stop/Start on the left and Back on the right of the second control row.
- Added focused layout, Stop/Start/focus and Back acceptance checks.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.7]

### Changed

- Introduced a monochrome controller, equal two-row controls, combined Scroll panel,
  grouped live Settings and on-demand touchpad help.
- Preserved phone-controller focus after Stop.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.6]

### Added

- Automatic Shizuku/desktop connection, queued app launching, recovery actions
  and gesture/connection diagnostics.

[Verification (evidence withdrawn)](testresults/README.md)

## [0.5.1]

### Added

- Adaptive launcher icon and Android 13+ monochrome themed layer.

## [0.5]

### Added

- Per-app rotation/scroll-mode/speed saving and reset; Tachiyomi defaults to Swipe.
- Compact current-app status panel.

## [0.4]

### Changed

- Hid the cursor during monitor touch and restored it for phone-pad input.
- Added per-app scroll speed and reduced reader scrolling sensitivity.

## [0.3]

### Added

- External monitor touchscreen forwarding with four-way rotation/Fit mapping.
- Background desktop session ownership independent of the phone controller.
